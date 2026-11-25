package com.seamusic.domain.model

/** An album as derived from the tracks that reference it. */
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int,
    val trackCount: Int,
) {
    val key: String get() = albumKeyOf(id, title)
}
