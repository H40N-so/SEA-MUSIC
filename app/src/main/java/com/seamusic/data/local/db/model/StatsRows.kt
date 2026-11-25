package com.seamusic.data.local.db.model

/** Result row for top or least-listened tracks in listening recap. */
data class SongRecapRow(
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val trackDurationMs: Long,
    val listenedMs: Long,
    val plays: Int,
    val lastListenedEpochMs: Long,
)

/** Result row for top artists in listening recap. */
data class ArtistRecapRow(
    val name: String,
    val albumCount: Int,
    val songCount: Int,
    val plays: Int,
    val listenedMs: Long,
    val lastListenedEpochMs: Long,
)

/** Result row for top albums in listening recap. */
data class AlbumRecapRow(
    val albumId: Long,
    val title: String,
    val artist: String,
    val trackCount: Int,
    val plays: Int,
    val listenedMs: Long,
    val lastListenedEpochMs: Long,
)

/** Result row for daily aggregated listening time. */
data class DailyListeningRow(
    val dayDate: String,
    val listenedMs: Long,
)
