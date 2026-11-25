package com.seamusic

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.request.crossfade
import com.seamusic.core.di.appModule
import com.seamusic.data.cache.CacheController
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class SeaMusicApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@SeaMusicApp)
            modules(appModule)
        }
    }

    /**
     * Coil keeps decoded covers in memory and originals on disk. The disk cache
     * lives alongside the artwork the repository downloads, and it is generously
     * sized because a large library can reference thousands of covers.
     *
     * Crossfade is intentionally left off: a fade would draw the placeholder (the
     * initials tile) for the whole fade on every row that scrolls into view, which
     * reads as a flicker. Without it a cover paints in the frame it is ready.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve(CacheController.IMAGE_CACHE_DIR))
                    .maxSizeBytes(ARTWORK_DISK_CACHE_BYTES)
                    .build()
            }
            .crossfade(false)
            .build()

    private companion object {
        const val ARTWORK_DISK_CACHE_BYTES = 128L * 1024L * 1024L
    }
}
