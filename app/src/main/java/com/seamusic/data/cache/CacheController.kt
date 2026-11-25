package com.seamusic.data.cache

import android.content.Context
import coil3.SingletonImageLoader
import com.seamusic.data.local.artwork.ArtworkStore
import com.seamusic.data.local.artwork.EmbeddedArtwork
import com.seamusic.data.local.db.dao.CacheDao
import com.seamusic.domain.repository.ArtworkRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Owns the artwork cache on disk and in Room. Deleting files is best-effort —
 * the player may be holding one open, in which case it is simply skipped.
 */
class CacheController(
    private val context: Context,
    private val cacheDao: CacheDao,
    private val artwork: ArtworkRepository,
) {

    suspend fun clearArtwork() {
        artwork.invalidate()
        SingletonImageLoader.get(context).memoryCache?.clear()
        withContext(Dispatchers.IO) {
            cacheDao.clearAlbumArt()
            cacheDao.clearArtistImages()
            imageCacheDir().deleteRecursively()
            context.cacheDir.resolve(EmbeddedArtwork.DIR).deleteRecursively()
            context.filesDir.resolve(ArtworkStore.DIR).deleteRecursively()
        }
    }

    /**
     * Purges cached artwork once whenever the cover-resolution logic changes
     * (bump [ARTWORK_VERSION]). Covers matched by an older version are dropped so
     * they are re-fetched, instead of lingering as wrong covers in the cache.
     * Runs on [Dispatchers.IO]: it is called on launch and reading the version
     * preference is a (blocking) disk hit.
     */
    suspend fun ensureArtworkFresh() = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt(KEY_ARTWORK_VERSION, 0) == ARTWORK_VERSION) return@withContext
        clearArtwork()
        prefs.edit().putInt(KEY_ARTWORK_VERSION, ARTWORK_VERSION).apply()
    }

    private fun imageCacheDir(): File = context.cacheDir.resolve(IMAGE_CACHE_DIR)

    companion object {
        const val IMAGE_CACHE_DIR = "image_cache"

        private const val PREFS = "seamusic_cache"
        private const val KEY_ARTWORK_VERSION = "artwork_version"

        /** Bump when cover matching changes, to drop covers matched the old way. */
        private const val ARTWORK_VERSION = 3
    }
}
