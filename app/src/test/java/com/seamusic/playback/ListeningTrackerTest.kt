package com.seamusic.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.seamusic.data.local.db.dao.StatsDao
import com.seamusic.data.local.db.entity.ListeningSessionEntity
import com.seamusic.data.local.db.model.AlbumRecapRow
import com.seamusic.data.local.db.model.ArtistRecapRow
import com.seamusic.data.local.db.model.DailyListeningRow
import com.seamusic.data.local.db.model.SongRecapRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FakeClock(
    var currentEpochMs: Long = 1_700_000_000_000L,
    var elapsedRealtimeMs: Long = 50_000L,
) : Clock {
    override fun currentTimeMillis(): Long = currentEpochMs
    override fun elapsedRealtime(): Long = elapsedRealtimeMs

    fun advance(ms: Long) {
        currentEpochMs += ms
        elapsedRealtimeMs += ms
    }
}

class FakeSessionStore : ActiveSessionStore {
    private var activeId: Long? = null
    override fun getActiveSessionId(): Long? = activeId
    override fun setActiveSessionId(id: Long) {
        activeId = id
    }
    override fun clear() {
        activeId = null
    }
}

class FakeStatsDao : StatsDao {
    val sessions = mutableListOf<ListeningSessionEntity>()
    private var nextId = 1L

    override suspend fun insert(session: ListeningSessionEntity): Long {
        val id = nextId++
        val entity = session.copy(id = id)
        sessions.add(entity)
        return id
    }

    override suspend fun update(session: ListeningSessionEntity) {
        val index = sessions.indexOfFirst { it.id == session.id }
        if (index >= 0) {
            sessions[index] = session
        }
    }

    override suspend fun updateSession(id: Long, listenedMs: Long, countedAsPlay: Boolean) {
        val index = sessions.indexOfFirst { it.id == id }
        if (index >= 0) {
            val old = sessions[index]
            sessions[index] = old.copy(listenedMs = listenedMs, countedAsPlay = countedAsPlay)
        }
    }

    override suspend fun getSession(id: Long): ListeningSessionEntity? {
        return sessions.firstOrNull { it.id == id }
    }

    override suspend fun clearAllSessions() {
        sessions.clear()
    }

    override fun recentlyPlayedSongIds(limit: Int): Flow<List<Long>> {
        val list = sessions.filter { it.countedAsPlay }
            .groupBy { it.songId }
            .entries
            .sortedByDescending { it.value.maxOf { s -> s.startedAtEpochMs } }
            .map { it.key }
            .take(limit)
        return flowOf(list)
    }

    override fun mostPlayedSongIds(limit: Int): Flow<List<Long>> {
        val list = sessions.filter { it.countedAsPlay }
            .groupBy { it.songId }
            .entries
            .sortedByDescending { it.value.sumOf { s -> s.listenedMs } }
            .map { it.key }
            .take(limit)
        return flowOf(list)
    }

    override fun totalListenedMs(since: Long): Flow<Long?> {
        val sum = sessions.filter { it.startedAtEpochMs >= since }.sumOf { it.listenedMs }
        return flowOf(sum)
    }

    override fun playCountSince(since: Long): Flow<Int> {
        val count = sessions.count { it.startedAtEpochMs >= since && it.countedAsPlay }
        return flowOf(count)
    }

    override fun songCountSince(since: Long): Flow<Int> {
        val count = sessions.filter { it.startedAtEpochMs >= since }.map { it.songId }.distinct().size
        return flowOf(count)
    }

    override fun artistCountSince(since: Long): Flow<Int> {
        val count = sessions.filter { it.startedAtEpochMs >= since }
            .map { if (it.artist.isBlank()) "Artis tidak dikenal" else it.artist }
            .distinct().size
        return flowOf(count)
    }

    override fun albumCountSince(since: Long): Flow<Int> {
        val count = sessions.filter { it.startedAtEpochMs >= since && it.albumId != 0L }
            .map { it.albumId }.distinct().size
        return flowOf(count)
    }

    override fun topSongsSince(since: Long, limit: Int): Flow<List<SongRecapRow>> {
        val list = sessions.filter { it.startedAtEpochMs >= since }
            .groupBy { it.songId }
            .map { (songId, group) ->
                val sample = group.last()
                SongRecapRow(
                    songId = songId,
                    title = sample.title,
                    artist = sample.artist,
                    album = sample.album,
                    albumId = sample.albumId,
                    trackDurationMs = sample.trackDurationMs,
                    listenedMs = group.sumOf { it.listenedMs },
                    plays = group.count { it.countedAsPlay },
                    lastListenedEpochMs = group.maxOf { it.startedAtEpochMs },
                )
            }
            .sortedWith(
                compareByDescending<SongRecapRow> { it.listenedMs }
                    .thenByDescending { it.plays }
                    .thenByDescending { it.lastListenedEpochMs }
            )
            .take(limit)
        return flowOf(list)
    }

    override fun topArtistsSince(since: Long, limit: Int): Flow<List<ArtistRecapRow>> {
        val list = sessions.filter { it.startedAtEpochMs >= since }
            .groupBy { if (it.artist.isBlank()) "Artis tidak dikenal" else it.artist }
            .map { (name, group) ->
                ArtistRecapRow(
                    name = name,
                    albumCount = group.map { it.albumId }.filter { it != 0L }.distinct().size,
                    songCount = group.map { it.songId }.distinct().size,
                    plays = group.count { it.countedAsPlay },
                    listenedMs = group.sumOf { it.listenedMs },
                    lastListenedEpochMs = group.maxOf { it.startedAtEpochMs },
                )
            }
            .sortedWith(
                compareByDescending<ArtistRecapRow> { it.listenedMs }
                    .thenByDescending { it.plays }
                    .thenByDescending { it.lastListenedEpochMs }
            )
            .take(limit)
        return flowOf(list)
    }

    override fun topAlbumsSince(since: Long, limit: Int): Flow<List<AlbumRecapRow>> {
        val list = sessions.filter { it.startedAtEpochMs >= since && it.albumId != 0L && it.album.isNotBlank() }
            .groupBy { it.albumId }
            .map { (albumId, group) ->
                val sample = group.last()
                AlbumRecapRow(
                    albumId = albumId,
                    title = sample.album,
                    artist = sample.artist,
                    trackCount = group.map { it.songId }.distinct().size,
                    plays = group.count { it.countedAsPlay },
                    listenedMs = group.sumOf { it.listenedMs },
                    lastListenedEpochMs = group.maxOf { it.startedAtEpochMs },
                )
            }
            .sortedWith(
                compareByDescending<AlbumRecapRow> { it.listenedMs }
                    .thenByDescending { it.plays }
                    .thenByDescending { it.lastListenedEpochMs }
            )
            .take(limit)
        return flowOf(list)
    }

    override fun leastListenedSongsSince(
        since: Long,
        minListenedMs: Long,
        limit: Int,
    ): Flow<List<SongRecapRow>> {
        val list = sessions.filter { it.startedAtEpochMs >= since }
            .groupBy { it.songId }
            .map { (songId, group) ->
                val sample = group.last()
                SongRecapRow(
                    songId = songId,
                    title = sample.title,
                    artist = sample.artist,
                    album = sample.album,
                    albumId = sample.albumId,
                    trackDurationMs = sample.trackDurationMs,
                    listenedMs = group.sumOf { it.listenedMs },
                    plays = group.count { it.countedAsPlay },
                    lastListenedEpochMs = group.maxOf { it.startedAtEpochMs },
                )
            }
            .filter { it.listenedMs >= minListenedMs }
            .sortedWith(
                compareBy<SongRecapRow> { it.listenedMs }
                    .thenBy { it.plays }
                    .thenBy { it.lastListenedEpochMs }
            )
            .take(limit)
        return flowOf(list)
    }

    override fun dailyListeningSince(since: Long): Flow<List<DailyListeningRow>> = flowOf(emptyList())

    override fun sessionsSince(since: Long): Flow<List<ListeningSessionEntity>> {
        val list = sessions.filter { it.startedAtEpochMs >= since }.sortedBy { it.startedAtEpochMs }
        return flowOf(list)
    }
}

class FakePlayer(
    var isPlaying: Boolean = false,
    var duration: Long = 0L,
    var currentPosition: Long = 0L,
    var currentMediaItem: MediaItem? = null,
) {
    val listeners = mutableListOf<Player.Listener>()

    fun asPlayer(): Player {
        val handler = InvocationHandler { _, method, args ->
            when (method.name) {
                "isPlaying" -> isPlaying
                "getDuration" -> duration
                "getCurrentPosition" -> currentPosition
                "getCurrentMediaItem" -> currentMediaItem
                "addListener" -> {
                    listeners.add(args[0] as Player.Listener)
                    null
                }
                "removeListener" -> {
                    listeners.remove(args[0] as Player.Listener)
                    null
                }
                "hashCode" -> System.identityHashCode(this)
                "equals" -> args[0] === this
                "toString" -> "FakePlayer"
                else -> {
                    when (method.returnType) {
                        java.lang.Boolean.TYPE -> false
                        java.lang.Integer.TYPE -> 0
                        java.lang.Long.TYPE -> 0L
                        java.lang.Float.TYPE -> 0f
                        java.lang.Double.TYPE -> 0.0
                        else -> null
                    }
                }
            }
        }
        return Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
            handler,
        ) as Player
    }

    fun notifyIsPlaying(playing: Boolean) {
        isPlaying = playing
        listeners.toList().forEach { it.onIsPlayingChanged(playing) }
    }

    fun notifyMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        currentMediaItem = mediaItem
        listeners.toList().forEach { it.onMediaItemTransition(mediaItem, reason) }
    }

    fun notifyPositionDiscontinuity(oldPosMs: Long, newPosMs: Long, reason: Int) {
        currentPosition = newPosMs
        val oldInfo = Player.PositionInfo(null, 0, null, 0, oldPosMs, oldPosMs, -1, -1)
        val newInfo = Player.PositionInfo(null, 0, null, 0, newPosMs, newPosMs, -1, -1)
        listeners.toList().forEach { it.onPositionDiscontinuity(oldInfo, newInfo, reason) }
    }
}

fun testMediaItem(id: Long, title: String, artist: String): MediaItem {
    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle("Test Album")
                .build(),
        )
        .build()
}

/** Create a tracker wired for tests: ticker interval = MAX so it never fires automatically. */
private fun makeTracker(
    dao: FakeStatsDao,
    clock: FakeClock,
    store: FakeSessionStore,
    zone: ZoneId,
    scope: kotlinx.coroutines.CoroutineScope,
) = ListeningTracker(
    statsDao = dao,
    clock = clock,
    sessionStore = store,
    zoneId = zone,
    scope = scope,
    songDao = null,
    tickerIntervalMs = Long.MAX_VALUE / 2, // effectively never fires
)

class ListeningTrackerTest {

    @Test
    fun play10sPauseResume10sEquals20s() = runTest {
        val clock = FakeClock()
        val dao = FakeStatsDao()
        val store = FakeSessionStore()
        val tracker = makeTracker(dao, clock, store, ZoneId.of("UTC"), this)
        val fakePlayer = FakePlayer(duration = 200_000L, currentMediaItem = testMediaItem(1L, "Song 1", "Artist 1"))
        tracker.attachPlayer(fakePlayer.asPlayer())

        // Start playing
        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play 10s
        clock.advance(10_000L)
        fakePlayer.currentPosition = 10_000L

        // Pause
        fakePlayer.notifyIsPlaying(false)
        testScheduler.advanceUntilIdle()

        assertEquals(1, dao.sessions.size)
        assertEquals(10_000L, dao.sessions[0].listenedMs)

        // Advance clock while paused (should not count)
        clock.advance(15_000L)

        // Resume
        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play another 10s
        clock.advance(10_000L)
        fakePlayer.currentPosition = 20_000L

        // Pause
        fakePlayer.notifyIsPlaying(false)
        testScheduler.advanceUntilIdle()

        assertEquals(2, dao.sessions.size)
        assertEquals(10_000L, dao.sessions[0].listenedMs)
        assertEquals(10_000L, dao.sessions[1].listenedMs)
        val total = dao.sessions.sumOf { it.listenedMs }
        assertEquals(20_000L, total)

        tracker.detachPlayer()
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun seekingForward60sAddsNothing() = runTest {
        val clock = FakeClock()
        val dao = FakeStatsDao()
        val store = FakeSessionStore()
        val tracker = makeTracker(dao, clock, store, ZoneId.of("UTC"), this)
        val fakePlayer = FakePlayer(duration = 200_000L, currentMediaItem = testMediaItem(1L, "Song 1", "Artist 1"))
        tracker.attachPlayer(fakePlayer.asPlayer())

        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play 10s
        clock.advance(10_000L)
        fakePlayer.currentPosition = 10_000L

        // Seek forward 60s (from 10s to 70s)
        fakePlayer.notifyPositionDiscontinuity(oldPosMs = 10_000L, newPosMs = 70_000L, reason = Player.DISCONTINUITY_REASON_SEEK)
        testScheduler.advanceUntilIdle()

        // Play another 10s
        clock.advance(10_000L)
        fakePlayer.currentPosition = 80_000L

        // Pause
        fakePlayer.notifyIsPlaying(false)
        testScheduler.advanceUntilIdle()

        // Total listened time must be 20s (10s + 10s, 60s seek jump added nothing)
        val total = dao.sessions.sumOf { it.listenedMs }
        assertEquals(20_000L, total)

        tracker.detachPlayer()
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun skipAfter3sRecords3sAndNoPlay() = runTest {
        val clock = FakeClock()
        val dao = FakeStatsDao()
        val store = FakeSessionStore()
        val tracker = makeTracker(dao, clock, store, ZoneId.of("UTC"), this)
        val fakePlayer = FakePlayer(duration = 180_000L, currentMediaItem = testMediaItem(1L, "Song 1", "Artist 1"))
        tracker.attachPlayer(fakePlayer.asPlayer())

        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play 3s
        clock.advance(3_000L)
        fakePlayer.currentPosition = 3_000L

        // Skip to next track
        val nextItem = testMediaItem(2L, "Song 2", "Artist 2")
        fakePlayer.notifyMediaItemTransition(nextItem, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        testScheduler.advanceUntilIdle()

        val firstSession = dao.sessions.first { it.songId == 1L }
        assertEquals(3_000L, firstSession.listenedMs)
        assertFalse(firstSession.countedAsPlay)

        tracker.detachPlayer()
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun trackOf20sWith11sListenedCountsAsPlay() = runTest {
        val clock = FakeClock()
        val dao = FakeStatsDao()
        val store = FakeSessionStore()
        val tracker = makeTracker(dao, clock, store, ZoneId.of("UTC"), this)
        // Duration 20s: threshold = min(30s, 20s / 2) = 10s
        val fakePlayer = FakePlayer(duration = 20_000L, currentMediaItem = testMediaItem(1L, "Short Track", "Artist 1"))
        tracker.attachPlayer(fakePlayer.asPlayer())

        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play 11s (>= 10s threshold)
        clock.advance(11_000L)
        fakePlayer.currentPosition = 11_000L

        fakePlayer.notifyIsPlaying(false)
        testScheduler.advanceUntilIdle()

        assertEquals(1, dao.sessions.size)
        assertEquals(11_000L, dao.sessions[0].listenedMs)
        assertTrue(dao.sessions[0].countedAsPlay)

        tracker.detachPlayer()
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun repeatOneCountsNewSessions() = runTest {
        val clock = FakeClock()
        val dao = FakeStatsDao()
        val store = FakeSessionStore()
        val tracker = makeTracker(dao, clock, store, ZoneId.of("UTC"), this)
        val item = testMediaItem(1L, "Song 1", "Artist 1")
        val fakePlayer = FakePlayer(duration = 20_000L, currentMediaItem = item)
        tracker.attachPlayer(fakePlayer.asPlayer())

        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play full track (20s)
        clock.advance(20_000L)
        fakePlayer.currentPosition = 20_000L

        // Repeat loops to start
        fakePlayer.notifyMediaItemTransition(item, Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
        testScheduler.advanceUntilIdle()

        // Play again for 20s
        clock.advance(20_000L)
        fakePlayer.currentPosition = 20_000L

        fakePlayer.notifyIsPlaying(false)
        testScheduler.advanceUntilIdle()

        assertEquals(2, dao.sessions.size)
        assertEquals(20_000L, dao.sessions[0].listenedMs)
        assertEquals(20_000L, dao.sessions[1].listenedMs)
        assertTrue(dao.sessions[0].countedAsPlay)
        assertTrue(dao.sessions[1].countedAsPlay)

        tracker.detachPlayer()
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun crashRecoveryWithOpenSegment() = runTest {
        val clock = FakeClock()
        val dao = FakeStatsDao()
        val store = FakeSessionStore()
        val tracker = makeTracker(dao, clock, store, ZoneId.of("UTC"), this)
        val fakePlayer = FakePlayer(duration = 180_000L, currentMediaItem = testMediaItem(1L, "Song 1", "Artist 1"))
        tracker.attachPlayer(fakePlayer.asPlayer())

        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play 15s and flush
        clock.advance(15_000L)
        tracker.flushNow()
        testScheduler.advanceUntilIdle()

        assertEquals(1, dao.sessions.size)
        assertEquals(15_000L, dao.sessions[0].listenedMs)
        assertNotNull(store.getActiveSessionId())

        // Simulate process crash & restart without closing segment
        val newTracker = makeTracker(dao, clock, store, ZoneId.of("UTC"), this)
        newTracker.recoverOnStart()
        testScheduler.advanceUntilIdle()

        // Open segment closed with last saved value, no unrecorded time added
        assertNull(store.getActiveSessionId())
        assertEquals(15_000L, dao.sessions[0].listenedMs)

        tracker.detachPlayer()
        newTracker.detachPlayer()
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun sessionCrossingMidnightSplitsIntoTwoDays() = runTest {
        val zone = ZoneId.of("Asia/Jakarta")
        // Start 10s before midnight (23:59:50)
        val startEpoch = LocalDate.of(2026, 11, 20).atTime(23, 59, 50).atZone(zone).toInstant().toEpochMilli()
        val clock = FakeClock(currentEpochMs = startEpoch, elapsedRealtimeMs = 10_000L)
        val dao = FakeStatsDao()
        val store = FakeSessionStore()
        val tracker = makeTracker(dao, clock, store, zone, this)
        val fakePlayer = FakePlayer(duration = 180_000L, currentMediaItem = testMediaItem(1L, "Song 1", "Artist 1"))
        tracker.attachPlayer(fakePlayer.asPlayer())

        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play for 30s (10s before midnight, 20s after midnight)
        clock.advance(30_000L)
        fakePlayer.currentPosition = 30_000L

        fakePlayer.notifyIsPlaying(false)
        testScheduler.advanceUntilIdle()

        assertEquals(2, dao.sessions.size)
        val day1Session = dao.sessions[0]
        val day2Session = dao.sessions[1]

        assertEquals(10_000L, day1Session.listenedMs)
        assertEquals(20_000L, day2Session.listenedMs)
        assertEquals(30_000L, day1Session.listenedMs + day2Session.listenedMs)

        val day1Date = Instant.ofEpochMilli(day1Session.startedAtEpochMs).atZone(zone).toLocalDate()
        val day2Date = Instant.ofEpochMilli(day2Session.startedAtEpochMs).atZone(zone).toLocalDate()
        assertEquals(LocalDate.of(2026, 11, 20), day1Date)
        assertEquals(LocalDate.of(2026, 11, 21), day2Date)

        // Play reached 30s threshold on day 2, counted once for the occurrence
        assertFalse(day1Session.countedAsPlay)
        assertTrue(day2Session.countedAsPlay)

        tracker.detachPlayer()
        testScheduler.advanceUntilIdle()
    }

    @Test
    fun audioFocusPauseStopsTheClock() = runTest {
        val clock = FakeClock()
        val dao = FakeStatsDao()
        val store = FakeSessionStore()
        val tracker = makeTracker(dao, clock, store, ZoneId.of("UTC"), this)
        val fakePlayer = FakePlayer(duration = 180_000L, currentMediaItem = testMediaItem(1L, "Song 1", "Artist 1"))
        tracker.attachPlayer(fakePlayer.asPlayer())

        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play 10s
        clock.advance(10_000L)
        fakePlayer.currentPosition = 10_000L

        // Audio focus lost: player paused
        fakePlayer.notifyIsPlaying(false)
        testScheduler.advanceUntilIdle()

        // 45s pass while paused
        clock.advance(45_000L)

        // Audio focus restored: player resumes
        fakePlayer.notifyIsPlaying(true)
        testScheduler.advanceUntilIdle()

        // Play another 5s
        clock.advance(5_000L)
        fakePlayer.currentPosition = 15_000L

        fakePlayer.notifyIsPlaying(false)
        testScheduler.advanceUntilIdle()

        // Only 10s + 5s = 15s recorded
        val total = dao.sessions.sumOf { it.listenedMs }
        assertEquals(15_000L, total)

        tracker.detachPlayer()
        testScheduler.advanceUntilIdle()
    }
}
