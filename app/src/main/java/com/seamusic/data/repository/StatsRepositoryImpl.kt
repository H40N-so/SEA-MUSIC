package com.seamusic.data.repository

import com.seamusic.data.local.db.dao.SongDao
import com.seamusic.data.local.db.dao.StatsDao
import com.seamusic.data.local.db.model.AlbumRecapRow
import com.seamusic.data.local.db.model.ArtistRecapRow
import com.seamusic.data.local.db.model.SongRecapRow
import com.seamusic.data.local.db.toDomain
import com.seamusic.domain.model.AlbumStat
import com.seamusic.domain.model.ArtistStat
import com.seamusic.domain.model.DailyStat
import com.seamusic.domain.model.ListeningRecap
import com.seamusic.domain.model.RecapRange
import com.seamusic.domain.model.RecapTotals
import com.seamusic.domain.model.Song
import com.seamusic.domain.model.SongStat
import com.seamusic.domain.repository.StatsRepository
import com.seamusic.playback.ListeningTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

class StatsRepositoryImpl(
    private val statsDao: StatsDao,
    private val songDao: SongDao,
    private val listeningTracker: ListeningTracker? = null,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : StatsRepository {

    override fun recentlyPlayed(limit: Int): Flow<List<Song>> =
        idsToSongs(statsDao.recentlyPlayedSongIds(limit))

    override fun mostPlayed(limit: Int): Flow<List<Song>> =
        idsToSongs(statsDao.mostPlayedSongIds(limit))

    override fun recap(range: RecapRange): Flow<ListeningRecap> {
        val since = rangeToSince(range, zoneId)
        return recap(since, range)
    }

    override fun recap(since: Long, range: RecapRange): Flow<ListeningRecap> {
        val totalsFlow = combine(
            statsDao.totalListenedMs(since),
            statsDao.playCountSince(since),
            statsDao.songCountSince(since),
            statsDao.artistCountSince(since),
            statsDao.albumCountSince(since),
        ) { listened, plays, songs, artists, albums ->
            RecapTotals(
                totalListenedMs = listened ?: 0L,
                totalPlays = plays,
                distinctSongs = songs,
                distinctArtists = artists,
                distinctAlbums = albums,
            )
        }

        val topSongsFlow = statsDao.topSongsSince(since, TOP_SONGS_LIMIT).flatMapLatest { rows ->
            mapSongRowsToStats(rows)
        }

        val topArtistsFlow = statsDao.topArtistsSince(since, TOP_ARTISTS_LIMIT)
            .map { rows -> rows.map { it.toStat() } }

        val topAlbumsFlow = statsDao.topAlbumsSince(since, TOP_ALBUMS_LIMIT)
            .map { rows -> rows.map { it.toStat() } }

        val leastListenedFlow = statsDao.leastListenedSongsSince(since, MIN_LEAST_LISTENED_MS, LEAST_SONGS_LIMIT)
            .flatMapLatest { rows -> mapSongRowsToStats(rows) }

        val dailyFlow = statsDao.sessionsSince(since).map { sessions ->
            val daysCount = range.days ?: 30
            val today = LocalDate.now(zoneId)
            val daysList = (daysCount - 1 downTo 0).map { today.minusDays(it.toLong()) }
            val sessionsByDate = sessions.groupBy { session ->
                Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zoneId).toLocalDate()
            }
            val dailyMinutes = daysList.map { date ->
                val dateSessions = sessionsByDate[date].orEmpty()
                val totalMs = dateSessions.sumOf { it.listenedMs }
                date to (totalMs / 60_000L)
            }
            val maxMinutes = dailyMinutes.maxOfOrNull { it.second } ?: 0L
            dailyMinutes.map { (date, minutes) ->
                val label = if (range == RecapRange.Week) {
                    date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("id-ID"))
                } else {
                    date.dayOfMonth.toString()
                }
                DailyStat(
                    date = date,
                    dayLabel = label,
                    minutes = minutes,
                    isBusiest = minutes == maxMinutes && maxMinutes > 0L,
                )
            }
        }

        val contentFlow = combine(
            topSongsFlow,
            topArtistsFlow,
            topAlbumsFlow,
            leastListenedFlow,
            dailyFlow,
        ) { songs, artists, albums, least, daily ->
            RecapContent(songs, artists, albums, least, daily)
        }

        return combine(totalsFlow, contentFlow) { totals, content ->
            ListeningRecap(
                totals = totals,
                topSongs = content.songs,
                topArtists = content.artists,
                topAlbums = content.albums,
                leastListenedSongs = content.least,
                dailyStats = content.daily,
            )
        }.offMain()
    }

    override suspend fun flushNow() {
        listeningTracker?.flushNow()
    }

    override suspend fun clearAllHistory() {
        statsDao.clearAllSessions()
    }

    private fun mapSongRowsToStats(rows: List<SongRecapRow>): Flow<List<SongStat>> {
        if (rows.isEmpty()) return flowOf(emptyList())
        val ids = rows.map { it.songId }
        return songDao.observeSongsByIds(ids).map { entities ->
            val byId = entities.associateBy { it.id }
            rows.map { row ->
                val song = byId[row.songId]?.toDomain() ?: Song(
                    id = row.songId,
                    title = row.title,
                    artist = row.artist,
                    artistId = 0L,
                    album = row.album,
                    albumId = row.albumId,
                    durationMs = row.trackDurationMs,
                    trackNumber = 0,
                    year = 0,
                    dateAddedSeconds = 0L,
                    sizeBytes = 0L,
                    relativePath = "",
                    displayName = row.title,
                    mimeType = "audio/*",
                )
                SongStat(
                    songId = row.songId,
                    title = row.title,
                    artist = row.artist,
                    album = row.album,
                    albumId = row.albumId,
                    trackDurationMs = row.trackDurationMs,
                    plays = row.plays,
                    listenedMs = row.listenedMs,
                    lastListenedEpochMs = row.lastListenedEpochMs,
                    song = song,
                )
            }
        }
    }

    private fun idsToSongs(ids: Flow<List<Long>>): Flow<List<Song>> = ids.flatMapLatest { list ->
        if (list.isEmpty()) {
            flowOf(emptyList())
        } else {
            songDao.observeSongsByIds(list).map { entities ->
                val byId = entities.associateBy { it.id }
                list.mapNotNull { byId[it]?.toDomain() }
            }
        }
    }.offMain()

    private fun ArtistRecapRow.toStat() = ArtistStat(
        name = name,
        plays = plays,
        listenedMs = listenedMs,
        songCount = songCount,
        albumCount = albumCount,
        lastListenedEpochMs = lastListenedEpochMs,
    )

    private fun AlbumRecapRow.toStat() = AlbumStat(
        albumId = albumId,
        title = title,
        artist = artist,
        plays = plays,
        listenedMs = listenedMs,
        trackCount = trackCount,
        lastListenedEpochMs = lastListenedEpochMs,
    )

    companion object {
        const val TOP_SONGS_LIMIT = 10
        const val TOP_ARTISTS_LIMIT = 10
        const val TOP_ALBUMS_LIMIT = 5
        const val LEAST_SONGS_LIMIT = 5
        const val MIN_LEAST_LISTENED_MS = 5_000L

        fun rangeToSince(range: RecapRange, zoneId: ZoneId): Long {
            val days = range.days ?: return 0L
            val today = LocalDate.now(zoneId)
            return today.minusDays((days - 1).toLong()).atStartOfDay(zoneId).toInstant().toEpochMilli()
        }
    }

    private data class RecapContent(
        val songs: List<SongStat>,
        val artists: List<ArtistStat>,
        val albums: List<AlbumStat>,
        val least: List<SongStat>,
        val daily: List<DailyStat>,
    )
}

private fun <T> Flow<T>.offMain(): Flow<T> = flowOn(Dispatchers.Default)
