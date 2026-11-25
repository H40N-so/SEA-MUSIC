package com.seamusic.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * The local mirror of the device's audio library. Rows are owned by the
 * MediaStore sync; the favourite columns and the `*Override` columns are the
 * only user-authored state here and are preserved across rescans by the
 * repository. An override lets a user fix a bad tag so artwork and lyrics can
 * be looked up by the corrected values.
 */
@Entity(
    tableName = "songs",
    indices = [
        Index("albumId"),
        Index("artistId"),
        Index("title"),
        Index("isFavorite"),
    ],
)
data class SongEntity(
    @PrimaryKey val id: Long,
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
    val favoritedAt: Long = 0L,
    val titleOverride: String? = null,
    val artistOverride: String? = null,
    val albumOverride: String? = null,
)
