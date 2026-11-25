package com.seamusic.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Resolves cover artwork for albums and artists through a fixed chain:
 * artwork embedded in the file, then the on-disk cache, then keyless online
 * providers. When nothing is found the flow ends on `null` and the UI draws its
 * own generated placeholder.
 *
 * The returned value is an image reference a loader understands: an `http(s)`
 * URL for online matches, or a `file://` URI for artwork extracted locally.
 */
interface ArtworkRepository {

    /**
     * Emits the artwork for an album. Emits the cached value immediately when one
     * exists, otherwise emits `null` (placeholder) followed by the resolved value.
     */
    fun albumArt(
        albumKey: String,
        albumTitle: String,
        artist: String,
        albumId: Long,
    ): Flow<String?>

    /** Emits the image for an artist, following the same rules as [albumArt]. */
    fun artistImage(artistKey: String, artistName: String): Flow<String?>

    /**
     * The cover already resolved this session, read straight from memory without
     * starting any work. A list row seeds its state with this so a cover that was
     * seen before paints on the first frame instead of flashing the placeholder
     * while the flow warms up.
     */
    fun peekAlbumArt(albumKey: String, albumTitle: String, artist: String): String?

    /** The artist image already resolved this session, following [peekAlbumArt]. */
    fun peekArtistImage(artistKey: String): String?

    /**
     * Loads every cover and artist image already stored in the database into
     * memory, so scrolling a long list resolves from a map instead of running a
     * query for every row that scrolls into view.
     */
    suspend fun warmCache()

    /**
     * Resolves and stores a cover for every album that does not have one yet, so
     * a newly added album is fetched (and kept on disk) up front instead of on
     * its first appearance in the UI. Already-resolved albums are skipped, so
     * this only ever does work for what is genuinely missing.
     */
    suspend fun prefetchAlbumArt()

    /**
     * Forgets everything resolved this session so the next read starts again
     * from the stored cache. Called whenever the artwork cache is purged.
     */
    fun invalidate()
}
