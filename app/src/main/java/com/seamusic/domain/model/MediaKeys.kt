package com.seamusic.domain.model

/**
 * Stable identity for the album a set of tags belongs to, including untagged
 * albums. Shared by the library, the playback snapshot and the artwork cache so
 * every layer keys an album the exact same way.
 */
fun albumKeyOf(albumId: Long, album: String): String =
    if (albumId != 0L) "id:$albumId" else "name:${album.lowercase()}"

/** Stable identity for the artist a set of tags belongs to. */
fun artistKeyOf(artistId: Long, artist: String): String =
    if (artistId != 0L) "id:$artistId" else "name:${artist.lowercase()}"
