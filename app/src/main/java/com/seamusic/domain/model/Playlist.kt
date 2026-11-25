package com.seamusic.domain.model

/** A user-created playlist. [trackCount] is derived, not stored. */
data class Playlist(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
)
