package com.seamusic.domain.model

/**
 * A single audio track discovered on the device. [id] is the MediaStore audio
 * row id and the app-wide identity for the track.
 */
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val artistId: Long,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int,
    val year: Int,
    val dateAddedSeconds: Long,
    val sizeBytes: Long,
    val relativePath: String,
    val displayName: String,
    val mimeType: String,
    val isFavorite: Boolean = false,
) {
    /** Stable key for the album a track belongs to, including untagged albums. */
    val albumKey: String get() = albumKeyOf(albumId, album)

    /** Stable key for the artist a track belongs to, including untagged artists. */
    val artistKey: String get() = artistKeyOf(artistId, artist)
}
