package com.seamusic.domain.model

/** An artist as derived from the tracks that credit them. */
data class Artist(
    val id: Long,
    val name: String,
    val albumCount: Int,
    val trackCount: Int,
) {
    val key: String get() = artistKeyOf(id, name)
}
