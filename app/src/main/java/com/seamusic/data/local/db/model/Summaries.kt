package com.seamusic.data.local.db.model

/** Result row for the albums grid: one row per distinct album. */
data class AlbumSummary(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int,
    val trackCount: Int,
)

/** Result row for the artists list: one row per distinct artist. */
data class ArtistSummary(
    val id: Long,
    val name: String,
    val albumCount: Int,
    val trackCount: Int,
)

/** Result row for the playlists list: the playlist plus its derived size. */
data class PlaylistSummary(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val trackCount: Int,
)
