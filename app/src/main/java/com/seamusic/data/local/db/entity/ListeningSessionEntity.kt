package com.seamusic.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One continuous listening segment of a track.
 *
 * Each row records real time listened while playback was active. Snapshotted track
 * metadata ensures the recap continues to work even if a file is retagged or deleted.
 */
@Entity(
    tableName = "listening_session",
    indices = [
        Index("startedAtEpochMs"),
        Index("songId"),
    ],
)
data class ListeningSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val trackDurationMs: Long,
    val startedAtEpochMs: Long,
    val listenedMs: Long,
    val countedAsPlay: Boolean,
)
