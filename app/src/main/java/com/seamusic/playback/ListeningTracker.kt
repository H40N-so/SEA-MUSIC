package com.seamusic.playback

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.seamusic.data.local.db.dao.SongDao
import com.seamusic.data.local.db.dao.StatsDao
import com.seamusic.data.local.db.entity.ListeningSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId

/**
 * Tracks real listening time during playback and writes sessions to Room.
 *
 * It is attached to the player in [PlaybackService] as a [Player.Listener],
 * so it measures playback even when the screen is off or the app is in the background.
 *
 * Rules:
 * - Only counts real time while `player.isPlaying` is true (buffering, pausing, focus loss do not count).
 * - Seeks and skips close the current segment before the position jump and open a new one after;
 *   the skipped part never counts as listened time.
 * - Crossing local midnight splits the segment at 00:00:00 into two separate rows.
 * - Counts as a "play" (`countedAsPlay = true`) when accumulated time in that track occurrence
 *   reaches min(30 seconds, 50% of track duration). At most one play is awarded per occurrence.
 * - Periodically updates the database every ~10s and on pause/transition/task removed.
 * - Recovers crashed sessions on start by closing any open segment using its last recorded value.
 */
class ListeningTracker(
    private val statsDao: StatsDao,
    private val clock: Clock = SystemClock(),
    private val sessionStore: ActiveSessionStore,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val scope: CoroutineScope,
    private val songDao: SongDao? = null,
    private val tickerIntervalMs: Long = TICKER_INTERVAL_MS,
) : Player.Listener {

    private val mutex = Mutex()
    private var player: Player? = null
    private var tickerJob: Job? = null

    // Track occurrence state (persists across pause/resume/seek within the same track play)
    private var currentSongId: Long? = null
    private var currentTitle: String = ""
    private var currentArtist: String = ""
    private var currentAlbum: String = ""
    private var currentAlbumId: Long = 0L
    private var trackDurationMs: Long = 0L
    private var occurrenceAccumulatedMs: Long = 0L
    private var occurrencePlayAwarded: Boolean = false

    // Segment state (open while actively playing)
    private var currentSegmentId: Long? = null
    private var segmentStartEpochMs: Long = 0L
    private var segmentListenedMs: Long = 0L
    private var lastCheckRealtimeMs: Long = 0L
    private var segmentCountedAsPlay: Boolean = false

    fun attachPlayer(player: Player) {
        this.player = player
        player.addListener(this)
        recoverOnStart()
        if (player.isPlaying) {
            scope.launch {
                mutex.withLock {
                    startOccurrenceAndSegmentLocked(player)
                }
            }
        }
    }

    fun detachPlayer() {
        player?.removeListener(this)
        player = null
        scope.launch {
            mutex.withLock {
                closeCurrentSegmentLocked()
            }
        }
    }

    fun recoverOnStart() {
        scope.launch {
            mutex.withLock {
                val openId = sessionStore.getActiveSessionId()
                if (openId != null) {
                    sessionStore.clear()
                    currentSegmentId = null
                }
            }
        }
    }

    suspend fun flushNow() {
        mutex.withLock {
            if (currentSegmentId != null && player?.isPlaying == true) {
                updateCurrentSegmentLocked(isClosing = false)
            }
        }
    }

    // ---- Player.Listener Callbacks ---------------------------------------

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        val p = player ?: return
        scope.launch {
            mutex.withLock {
                if (isPlaying) {
                    if (currentSegmentId == null) {
                        startOccurrenceAndSegmentLocked(p)
                    }
                } else {
                    closeCurrentSegmentLocked()
                }
            }
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val p = player ?: return
        scope.launch {
            mutex.withLock {
                closeCurrentSegmentLocked()
                resetOccurrenceLocked()
                if (p.isPlaying) {
                    startOccurrenceAndSegmentLocked(p)
                }
            }
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        val p = player ?: return
        scope.launch {
            mutex.withLock {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    // Close segment before discontinuity so skipped part does not count
                    closeCurrentSegmentLocked()
                    // If rewound to start (restart), start fresh occurrence
                    if (newPosition.positionMs <= 0L) {
                        resetOccurrenceLocked()
                    }
                    if (p.isPlaying) {
                        startOccurrenceAndSegmentLocked(p)
                    }
                } else if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                    oldPosition.mediaItemIndex == newPosition.mediaItemIndex &&
                    newPosition.positionMs < oldPosition.positionMs
                ) {
                    // Auto repeat-one loop
                    closeCurrentSegmentLocked()
                    resetOccurrenceLocked()
                    if (p.isPlaying) {
                        startOccurrenceAndSegmentLocked(p)
                    }
                }
            }
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        val p = player ?: return
        if (playbackState == Player.STATE_ENDED) {
            scope.launch {
                mutex.withLock {
                    closeCurrentSegmentLocked()
                }
            }
        } else if (playbackState == Player.STATE_READY && trackDurationMs <= 0L) {
            val dur = p.duration
            if (dur != C.TIME_UNSET && dur > 0L) {
                trackDurationMs = dur
            }
        }
    }

    // ---- Internal State Management ---------------------------------------

    private suspend fun startOccurrenceAndSegmentLocked(player: Player) {
        val item = player.currentMediaItem ?: return
        val songId = item.mediaId.toLongOrNull() ?: return

        if (currentSongId != songId) {
            currentSongId = songId
            occurrenceAccumulatedMs = 0L
            occurrencePlayAwarded = false
        }

        currentTitle = item.mediaMetadata.title?.toString().orEmpty()
        currentArtist = item.mediaMetadata.artist?.toString().orEmpty()
        currentAlbum = item.mediaMetadata.albumTitle?.toString().orEmpty()
        currentAlbumId = item.mediaMetadata.extras?.getLong("album_id") ?: 0L

        var dur = player.duration
        if (dur == C.TIME_UNSET || dur <= 0L) {
            dur = songDao?.song(songId)?.durationMs ?: 0L
        }
        trackDurationMs = dur.coerceAtLeast(0L)

        // Open new segment
        segmentStartEpochMs = clock.currentTimeMillis()
        lastCheckRealtimeMs = clock.elapsedRealtime()
        segmentListenedMs = 0L
        segmentCountedAsPlay = false

        val entity = ListeningSessionEntity(
            songId = songId,
            title = currentTitle,
            artist = currentArtist,
            album = currentAlbum,
            albumId = currentAlbumId,
            trackDurationMs = trackDurationMs,
            startedAtEpochMs = segmentStartEpochMs,
            listenedMs = 0L,
            countedAsPlay = false,
        )
        val id = statsDao.insert(entity)
        currentSegmentId = id
        sessionStore.setActiveSessionId(id)

        startTickerLocked()
    }

    private suspend fun updateCurrentSegmentLocked(isClosing: Boolean) {
        val segmentId = currentSegmentId ?: return
        val nowRealtime = clock.elapsedRealtime()
        val deltaRealtime = (nowRealtime - lastCheckRealtimeMs).coerceAtLeast(0L)
        lastCheckRealtimeMs = nowRealtime

        if (deltaRealtime > 0L) {
            applyListenedDeltaLocked(segmentId, deltaRealtime)
        }

        if (isClosing) {
            tickerJob?.cancel()
            tickerJob = null
            currentSegmentId = null
            sessionStore.clear()
        }
    }

    private suspend fun applyListenedDeltaLocked(segmentId: Long, deltaMs: Long) {
        var remainingDelta = deltaMs
        var activeSegmentId = segmentId

        while (remainingDelta > 0L) {
            val nextMidnight = nextMidnightEpochMs(segmentStartEpochMs, zoneId)
            val currentSegmentEndEpoch = segmentStartEpochMs + segmentListenedMs
            val timeUntilMidnight = (nextMidnight - currentSegmentEndEpoch).coerceAtLeast(0L)

            if (remainingDelta >= timeUntilMidnight && timeUntilMidnight > 0L) {
                // Crosses midnight!
                val beforeMidnight = timeUntilMidnight
                segmentListenedMs += beforeMidnight
                occurrenceAccumulatedMs += beforeMidnight

                val threshold = playThresholdMs(trackDurationMs)
                if (!occurrencePlayAwarded && occurrenceAccumulatedMs >= threshold) {
                    occurrencePlayAwarded = true
                    segmentCountedAsPlay = true
                }

                statsDao.updateSession(activeSegmentId, segmentListenedMs, segmentCountedAsPlay)

                // Open new row for next day starting at midnight
                remainingDelta -= beforeMidnight
                segmentStartEpochMs = nextMidnight
                segmentListenedMs = 0L
                segmentCountedAsPlay = false

                val newEntity = ListeningSessionEntity(
                    songId = currentSongId ?: 0L,
                    title = currentTitle,
                    artist = currentArtist,
                    album = currentAlbum,
                    albumId = currentAlbumId,
                    trackDurationMs = trackDurationMs,
                    startedAtEpochMs = segmentStartEpochMs,
                    listenedMs = 0L,
                    countedAsPlay = false,
                )
                activeSegmentId = statsDao.insert(newEntity)
                currentSegmentId = activeSegmentId
                sessionStore.setActiveSessionId(activeSegmentId)
            } else {
                // Stays in same day
                segmentListenedMs += remainingDelta
                occurrenceAccumulatedMs += remainingDelta
                remainingDelta = 0L

                val threshold = playThresholdMs(trackDurationMs)
                if (!occurrencePlayAwarded && occurrenceAccumulatedMs >= threshold) {
                    occurrencePlayAwarded = true
                    segmentCountedAsPlay = true
                }

                statsDao.updateSession(activeSegmentId, segmentListenedMs, segmentCountedAsPlay)
            }
        }
    }

    private suspend fun closeCurrentSegmentLocked() {
        if (currentSegmentId != null) {
            updateCurrentSegmentLocked(isClosing = true)
        }
    }

    private fun resetOccurrenceLocked() {
        currentSongId = null
        occurrenceAccumulatedMs = 0L
        occurrencePlayAwarded = false
        trackDurationMs = 0L
    }

    private fun startTickerLocked() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(tickerIntervalMs)
                mutex.withLock {
                    if (currentSegmentId != null && player?.isPlaying == true) {
                        updateCurrentSegmentLocked(isClosing = false)
                    }
                }
            }
        }
    }

    private fun playThresholdMs(durationMs: Long): Long {
        return if (durationMs > 0L) {
            minOf(PLAY_THRESHOLD_MAX_MS, durationMs / 2)
        } else {
            PLAY_THRESHOLD_MAX_MS
        }
    }

    companion object {
        const val PLAY_THRESHOLD_MAX_MS = 30_000L
        const val TICKER_INTERVAL_MS = 10_000L

        fun nextMidnightEpochMs(epochMs: Long, zoneId: ZoneId): Long {
            val zdt = Instant.ofEpochMilli(epochMs).atZone(zoneId)
            return zdt.toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        }
    }
}
