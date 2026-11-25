package com.seamusic.domain.model

import java.time.LocalDate

/** Summary totals for the chosen time window. */
data class RecapTotals(
    val totalListenedMs: Long = 0L,
    val totalPlays: Int = 0,
    val distinctSongs: Int = 0,
    val distinctArtists: Int = 0,
    val distinctAlbums: Int = 0,
)

/** A track on the recap's top or least-listened list. */
data class SongStat(
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val trackDurationMs: Long,
    val plays: Int,
    val listenedMs: Long,
    val lastListenedEpochMs: Long = 0L,
    val song: Song? = null,
)

/** An artist on the recap's top list. */
data class ArtistStat(
    val name: String,
    val plays: Int,
    val listenedMs: Long,
    val songCount: Int,
    val albumCount: Int = 0,
    val lastListenedEpochMs: Long = 0L,
)

/** An album on the recap's top list. */
data class AlbumStat(
    val albumId: Long,
    val title: String,
    val artist: String,
    val plays: Int,
    val listenedMs: Long,
    val trackCount: Int,
    val lastListenedEpochMs: Long = 0L,
)

/** Daily listening statistics for the bar chart. */
data class DailyStat(
    val date: LocalDate,
    val dayLabel: String,
    val minutes: Long,
    val isBusiest: Boolean,
)

/** Everything the recap screen displays for a given time window. */
data class ListeningRecap(
    val totals: RecapTotals,
    val topSongs: List<SongStat>,
    val topArtists: List<ArtistStat>,
    val topAlbums: List<AlbumStat>,
    val leastListenedSongs: List<SongStat>,
    val dailyStats: List<DailyStat>,
) {
    val totalListenedMs: Long get() = totals.totalListenedMs
    val totalPlays: Int get() = totals.totalPlays
    val trackCount: Int get() = totals.distinctSongs
    val artistCount: Int get() = totals.distinctArtists
    val albumCount: Int get() = totals.distinctAlbums
}

/** The time windows the recap can be computed over. */
enum class RecapRange(val days: Int?) {
    Week(7),
    Month(30),
    AllTime(null),
}

/** Ranking sort option for the top songs list. */
enum class RecapSongSort {
    Time,
    Plays,
}

