package com.seamusic.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Cached lyrics for one track. Keyed by the MediaStore id so a track is only
 * ever fetched once, and the cache keeps working offline afterwards.
 */
@Entity(
    tableName = "lyrics",
    indices = [Index("artistName"), Index("trackName")],
)
data class LyricsEntity(
    @PrimaryKey val songId: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSeconds: Int,
    val plainLyrics: String?,
    val syncedLyrics: String?,
    val instrumental: Boolean,
    val source: String,
    val fetchedAt: Long,
    /** Parser generation that produced [syncedLyrics]; older rows are re-parsed. */
    val parserVersion: Int = 0,
    /** Per-song manual sync nudge in milliseconds. */
    val syncOffsetMs: Long = 0L,
    /** LRCLIB id that supplied the cached lyrics, when known. */
    val lrclibId: Long? = null,
    /** LRCLIB id explicitly chosen by the user. */
    val pickedLrclibId: Long? = null,
)

/** Resolved cover art for an album. [url] may be null when the lookup failed. */
@Entity(tableName = "album_art")
data class AlbumArtEntity(
    @PrimaryKey val albumKey: String,
    val url: String?,
    val source: String,
    val updatedAt: Long,
)

/** Resolved image for an artist. [url] may be null when no source had one. */
@Entity(tableName = "artist_image")
data class ArtistImageEntity(
    @PrimaryKey val artistKey: String,
    val url: String?,
    val source: String,
    val updatedAt: Long,
)
