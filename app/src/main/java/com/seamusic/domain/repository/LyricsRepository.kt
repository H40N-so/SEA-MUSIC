package com.seamusic.domain.repository

import com.seamusic.domain.model.Lyrics
import com.seamusic.domain.model.Song
import kotlinx.coroutines.flow.Flow

/**
 * Lyrics lookup with a local-first chain: user-picked version, sidecar `.lrc`,
 * embedded lyrics, then LRCLIB. Every definitive outcome is cached in Room so
 * the result survives offline.
 */
interface LyricsRepository {

    /** Cached lyrics for a track, or null when they have never been resolved. */
    fun observe(songId: Long): Flow<Lyrics?>

    /**
     * Resolves [song] through the chain and caches the outcome. [allowOnline]
     * gates the LRCLIB lookup; transient failures (offline, timeouts) are left
     * uncached so a later attempt can succeed.
     */
    suspend fun resolve(song: Song, allowOnline: Boolean = true): Lyrics

    /** Adds [deltaMs] to the per-song sync offset and returns the new value. */
    suspend fun adjustSyncOffset(songId: Long, deltaMs: Long): Long

    /** Replaces the per-song sync offset. */
    suspend fun setSyncOffset(songId: Long, offsetMs: Long)

    /** Remembers the LRCLIB version the user picked for [songId]. */
    suspend fun selectLrclibVersion(songId: Long, lrclibId: Long?)

    suspend fun clearCache()
}
