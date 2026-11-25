package com.seamusic.playback

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.seamusic.core.util.audioContentUri
import com.seamusic.domain.model.AppSettings
import com.seamusic.domain.model.RepeatPreference
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.domain.repository.StatsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The app's one handle on the playback service. It connects a [MediaController]
 * on first use, mirrors the player into [state] for the UI, and is the single
 * place that issues transport and queue commands. Holding it as an application
 * singleton means the mini player, the queue sheet and Now Playing always agree
 * on what is playing.
 */
class PlaybackConnection(
    private val context: Context,
    private val library: LibraryRepository,
    private val store: PlaybackStateStore,
    private val settings: SettingsRepository,
    private val stats: StatsRepository,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** The live preferences this connection reacts to (crossfade, defaults…). */
    private val preferences: StateFlow<AppSettings> =
        settings.settings.stateIn(scope, SharingStarted.Eagerly, AppSettings())

    // Transport state and the queue are tracked separately and merged, because
    // the queue only changes when the timeline does while transport changes far
    // more often.
    private val _transport = MutableStateFlow(PlaybackUiState())
    private val _queue = MutableStateFlow<List<QueueItem>>(emptyList())

    val state: StateFlow<PlaybackUiState> =
        combine(_transport, _queue) { transport, queue -> transport.copy(queue = queue) }
            .stateIn(scope, SharingStarted.Eagerly, PlaybackUiState())

    // ---- Sleep timer -----------------------------------------------------

    private val _sleepRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepRemainingMs.asStateFlow()

    /** The preset the timer was started with, so the UI can name it. */
    private val _sleepTimerMinutes = MutableStateFlow<Int?>(null)
    val sleepTimerMinutes: StateFlow<Int?> = _sleepTimerMinutes.asStateFlow()

    /**
     * The absolute end of the running timer on the monotonic clock. The UI reads
     * this instead of the decremented counter so a countdown stays exact while
     * the app is backgrounded or the screen is off.
     */
    private val _sleepTimerEndMs = MutableStateFlow<Long?>(null)
    val sleepTimerEndMs: StateFlow<Long?> = _sleepTimerEndMs.asStateFlow()
    private var sleepJob: Job? = null

    private var controller: MediaController? = null
    private var ticker: Job? = null
    private var saveJob: Job? = null
    private var restoreAttempted = false
    private var restoring = false


    /**
     * A play request that arrived before the controller finished connecting —
     * e.g. the app was launched straight from a file the user tapped. Replayed
     * as soon as the connection is up.
     */
    private var pendingPlay: Pair<List<Song>, Song>? = null

    private val audioManager: AudioManager? =
        context.getSystemService(AudioManager::class.java)

    /**
     * Honours "resume on headset connect" by watching the audio device list
     * rather than a broadcast, which survives the platform's receiver-export
     * restrictions and also covers Bluetooth.
     */
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            if (!preferences.value.resumeOnHeadset) return
            if (addedDevices.none { it.isSink && it.type in HEADSET_TYPES }) return
            val active = controller ?: return
            if (active.mediaItemCount > 0 && !active.isPlaying) active.play()
        }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
            scheduleSave()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            controller?.let { _queue.value = it.snapshotQueue() }
        }
    }

    init {
        audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        scope.launch {
            // Keep the player in sync with playback preferences as they change.
            preferences.collect { applyPlaybackSettings() }
        }
        scope.launch {
            connect()
            restore()
        }
    }

    private suspend fun connect() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val connected = suspendCancellableCoroutine<MediaController> { continuation ->
            val future = MediaController.Builder(context, token).buildAsync()
            future.addListener(
                {
                    try {
                        continuation.resume(future.get())
                    } catch (error: Throwable) {
                        continuation.resumeWithException(error)
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
            continuation.invokeOnCancellation { future.cancel(false) }
        }
        connected.addListener(listener)
        controller = connected
        _queue.value = connected.snapshotQueue()
        applyPlaybackSettings()
        publish(connected)
        pendingPlay?.let { (queue, start) ->
            pendingPlay = null
            play(queue, start)
        }
    }

    /** Keeps the player volume consistent with the crossfade preference. */
    private fun applyPlaybackSettings() {
        val active = controller ?: return
        if (preferences.value.crossfadeSeconds <= 0) active.volume = 1f
    }

    /**
     * Rebuilds the last queue once per process, but only when nothing has been
     * started yet, so reopening the app lands back on the previous track.
     *
     * The queue is restored *without* preparing the player: preparing spins up
     * the audio sink (a `AudioTrack` allocation and a reflection lookup that
     * costs several hundred milliseconds on the main thread), and doing that
     * during startup freezes the app right as the home screen appears. Leaving
     * the player idle defers that cost until the listener actually asks to play
     * — `ExoPlayer.play()` prepares implicitly.
     */
    private suspend fun restore() {
        if (restoreAttempted) return
        restoreAttempted = true
        val snapshot = store.load() ?: return
        val active = controller ?: return
        if (active.mediaItemCount > 0) return

        val songs = library.songsByIds(snapshot.songIds).first()
        if (songs.isEmpty()) return
        // Re-check after the database read: the user may have tapped a song
        // while this was in flight, and writing the restored queue then would
        // silently replace the track they just chose.
        if (active.mediaItemCount > 0) {
            Log.d("SyncPlayer", "restore skipped reason=queue_already_started")
            return
        }

        restoring = true
        try {
            val index = snapshot.index.coerceIn(0, songs.lastIndex)
            Log.d("SyncPlayer", "restore index=$index of=${songs.size}")
            active.setMediaItems(songs.map { it.toMediaItem() }, index, snapshot.positionMs)
            active.repeatMode = snapshot.repeatMode
            active.shuffleModeEnabled = snapshot.shuffle
        } finally {
            restoring = false
        }
    }

    // ---- Queue construction ---------------------------------------------

    /** Replaces the queue with [queue] and starts at [start]. */
    fun play(queue: List<Song>, start: Song) {
        if (queue.isEmpty()) return
        val active = controller
        if (active == null) {
            pendingPlay = queue to start
            return
        }
        val index = queue.indexOfFirst { it.id == start.id }.coerceAtLeast(0)
        val prefs = preferences.value
        Log.d("SyncPlayer", "play reason=user_tap_list index=$index of=${queue.size} song=${start.id}")
        active.setMediaItems(queue.map { it.toMediaItem() }, index, 0L)
        active.shuffleModeEnabled = prefs.defaultShuffle
        active.repeatMode = prefs.defaultRepeat.toPlayerRepeat()
        active.volume = if (prefs.crossfadeSeconds > 0) {
            0f
        } else {
            1f
        }
        active.prepare()
        active.play()
    }

    /** Inserts [song] right after the current track. */
    fun playNext(song: Song) {
        val active = controller ?: return
        if (active.mediaItemCount == 0) {
            Log.d("SyncPlayer", "playNext reason=user_action empty_queue song=${song.id}")
            active.setMediaItem(song.toMediaItem())
            active.prepare()
            active.play()
            return
        }
        val at = (active.currentMediaItemIndex + 1).coerceAtMost(active.mediaItemCount)
        Log.d("SyncPlayer", "playNext reason=user_action index=$at song=${song.id}")
        active.addMediaItem(at, song.toMediaItem())
        if (active.playbackState == Player.STATE_IDLE) active.prepare()
    }

    /** Appends [song] to the end of the queue. */
    fun addToQueue(song: Song) {
        val active = controller ?: return
        Log.d("SyncPlayer", "addToQueue reason=user_action at=${active.mediaItemCount} song=${song.id}")
        active.addMediaItem(song.toMediaItem())
        if (active.playbackState == Player.STATE_IDLE) active.prepare()
    }

    fun moveInQueue(from: Int, to: Int) {
        val active = controller ?: return
        if (from !in 0 until active.mediaItemCount) return
        if (to !in 0 until active.mediaItemCount) return
        active.moveMediaItem(from, to)
    }

    fun removeFromQueue(index: Int) {
        val active = controller ?: return
        if (index !in 0 until active.mediaItemCount) return
        active.removeMediaItem(index)
    }

    fun removeCurrentFromQueue() {
        val active = controller ?: return
        val index = active.currentMediaItemIndex
        if (index !in 0 until active.mediaItemCount) return
        val count = active.mediaItemCount
        if (count == 1) {
            active.stop()
            active.clearMediaItems()
        } else if (index == count - 1) {
            if (active.repeatMode != Player.REPEAT_MODE_ALL && index > 0) {
                active.seekTo(index - 1, 0L)
            }
            active.removeMediaItem(index)
            if (active.repeatMode != Player.REPEAT_MODE_ALL) {
                active.pause()
            }
        } else {
            active.removeMediaItem(index)
        }
    }

    /** Jumps straight to a queue position and starts playing it. */
    fun jumpToQueue(index: Int) {
        val active = controller ?: return
        if (index !in 0 until active.mediaItemCount) return
        Log.d("SyncPlayer", "jumpToQueue reason=pager_user_swipe index=$index")
        active.seekTo(index, 0L)
        active.play()
    }

    // ---- Transport -------------------------------------------------------

    fun togglePlayPause() {
        val active = controller ?: return
        if (active.isPlaying) {
            active.pause()
        } else {
            Log.d("SyncPlayer", "play reason=user_toggle_pause index=${active.currentMediaItemIndex}")
            if (active.playbackState == Player.STATE_ENDED) active.seekTo(0, 0L)
            active.play()
        }
    }

    fun next() {
        val active = controller ?: return
        if (!active.hasNextMediaItem()) return
        Log.d("SyncPlayer", "next reason=user_button from=${active.currentMediaItemIndex}")
        active.seekToNextMediaItem()
    }

    /** Restarts the current track unless we are already near its start. */
    fun previous() {
        val active = controller ?: return
        if (active.currentPosition > RESTART_THRESHOLD_MS || !active.hasPreviousMediaItem()) {
            Log.d("SyncPlayer", "previous reason=user_button restart=true index=${active.currentMediaItemIndex}")
            active.seekTo(0L)
        } else {
            Log.d("SyncPlayer", "previous reason=user_button restart=false index=${active.currentMediaItemIndex}")
            active.seekToPreviousMediaItem()
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.let {
            Log.d("SyncPlayer", "seekTo reason=user_scrub position=$positionMs")
            it.seekTo(positionMs.coerceAtLeast(0L))
        }
    }

    fun toggleShuffle() {
        val active = controller ?: return
        val next = !active.shuffleModeEnabled
        active.shuffleModeEnabled = next
        // Remember the choice as the queue default. `play()` re-applies this
        // default every time a new queue starts, so without persisting it the
        // toggle would be silently reverted the next time the user hits a song.
        scope.launch { settings.setDefaultShuffle(next) }
    }

    fun cycleRepeat() {
        controller?.let { player ->
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    // ---- Sleep timer -----------------------------------------------------

    /** Starts (or replaces) a timer that pauses playback when it elapses. */
    fun startSleepTimer(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        val total = minutes * 60_000L
        _sleepTimerMinutes.value = minutes
        _sleepTimerEndMs.value = SystemClock.elapsedRealtime() + total
        _sleepRemainingMs.value = total
        sleepJob = scope.launch {
            var remaining = total
            while (remaining > 0 && isActive) {
                delay(SLEEP_TICK_MS)
                remaining -= SLEEP_TICK_MS
                _sleepRemainingMs.value = remaining.coerceAtLeast(0L)
            }
            controller?.pause()
            _sleepTimerMinutes.value = null
            _sleepTimerEndMs.value = null
            _sleepRemainingMs.value = null
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _sleepTimerMinutes.value = null
        _sleepTimerEndMs.value = null
        _sleepRemainingMs.value = null
    }

    private fun publish(player: Player) {
        val item = player.currentMediaItem
        _transport.value = PlaybackUiState(
            currentId = item?.mediaId?.toLongOrNull(),
            title = item?.mediaMetadata?.title?.toString().orEmpty(),
            artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
            album = item?.mediaMetadata?.albumTitle?.toString().orEmpty(),
            albumId = item?.mediaMetadata?.extras?.getLong(EXTRA_ALBUM_ID) ?: 0L,
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L,
            hasNext = player.hasNextMediaItem(),
            hasPrevious = player.hasPreviousMediaItem(),
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            queueSize = player.mediaItemCount,
            queueIndex = player.currentMediaItemIndex,
        )
        if (player.isPlaying) startTicker() else stopTicker()
    }

    // MediaController does not push position updates, so we poll while playing.
    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            var ticks = 0
            while (isActive) {
                val active = controller ?: break
                val position = active.currentPosition.coerceAtLeast(0L)
                _transport.update { it.copy(positionMs = position) }
                // Periodically flush the playhead so a process kill does not
                // lose the position even when nothing else fires an event.
                if (++ticks >= TICKS_PER_SAVE) {
                    ticks = 0
                    persist()
                }
                delay(TICK_MS)
            }
        }
    }

    private fun stopTicker() {
        if (ticker == null) return
        ticker?.cancel()
        ticker = null
    }

    fun flushNow() {
        scope.launch { stats.flushNow() }
    }

    // ---- Persistence -----------------------------------------------------

    private fun scheduleSave() {
        if (restoring) return
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(SAVE_DEBOUNCE_MS)
            persist()
        }
    }

    private suspend fun persist() {
        if (restoring) return
        val active = controller ?: return
        if (active.mediaItemCount == 0) {
            store.clear()
            return
        }
        store.save(
            RestorablePlayback(
                songIds = (0 until active.mediaItemCount)
                    .mapNotNull { active.getMediaItemAt(it).mediaId.toLongOrNull() },
                index = active.currentMediaItemIndex,
                positionMs = active.currentPosition.coerceAtLeast(0L),
                shuffle = active.shuffleModeEnabled,
                repeatMode = active.repeatMode,
            ),
        )
    }

    private fun Player.snapshotQueue(): List<QueueItem> =
        (0 until mediaItemCount).map { index ->
            val item = getMediaItemAt(index)
            QueueItem(
                id = item.mediaId.toLongOrNull() ?: -1L,
                title = item.mediaMetadata.title?.toString().orEmpty(),
                artist = item.mediaMetadata.artist?.toString().orEmpty(),
                album = item.mediaMetadata.albumTitle?.toString().orEmpty(),
                albumId = item.mediaMetadata.extras?.getLong(EXTRA_ALBUM_ID) ?: 0L,
            )
        }

    private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(audioContentUri(id))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist.takeIf { it.isNotBlank() })
                .setAlbumTitle(album.takeIf { it.isNotBlank() })
                .setExtras(Bundle().apply { putLong(EXTRA_ALBUM_ID, albumId) })
                .build(),
        )
        .build()

    private fun RepeatPreference.toPlayerRepeat(): Int = when (this) {
        RepeatPreference.Off -> Player.REPEAT_MODE_OFF
        RepeatPreference.All -> Player.REPEAT_MODE_ALL
        RepeatPreference.One -> Player.REPEAT_MODE_ONE
    }

    private companion object {
        const val TICK_MS = 100L
        const val TICKS_PER_SAVE = 10
        const val SAVE_DEBOUNCE_MS = 800L
        const val RESTART_THRESHOLD_MS = 3_000L
        const val SLEEP_TICK_MS = 1_000L

        /** Device types that count as "headphones" for resume-on-connect. */
        val HEADSET_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_HEARING_AID,
        )
    }
}
