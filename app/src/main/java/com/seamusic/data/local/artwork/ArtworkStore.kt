package com.seamusic.data.local.artwork

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * The permanent half of the artwork cache. A cover that came from an online
 * provider is downloaded once and written under the app's private files, so
 * every later visit is a plain local read instead of a network fetch. Unlike the
 * extracted embedded art it does not live in the cache directory, so a
 * low-storage sweep cannot evict it and force the cover to be downloaded again.
 */
class ArtworkStore(
    private val context: Context,
    private val client: OkHttpClient,
) {

    /**
     * Returns the stored `file://` ref for [key], downloading [url] first when it
     * is not on disk yet. Returns null when the download fails, so the caller can
     * fall back to the remote URL rather than losing the cover.
     */
    suspend fun store(url: String, key: String): String? = withContext(Dispatchers.IO) {
        val file = file(key)
        if (file.length() > 0L) return@withContext file.toUriString()

        val saved = runCatching {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return@use false
                file.parentFile?.mkdirs()
                response.body.byteStream().use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                true
            }
        }.getOrDefault(false)

        if (saved && file.length() > 0L) {
            file.toUriString()
        } else {
            // Drop a partial file so a half-written cover is never served.
            file.delete()
            null
        }
    }

    /** The directory holding downloaded covers, kept across restarts. */
    fun directory(): File = context.filesDir.resolve(DIR)

    private fun file(key: String): File =
        File(directory(), "${Integer.toHexString(key.hashCode())}.img")

    private fun File.toUriString(): String = "file://$absolutePath"

    companion object {
        const val DIR = "artwork"
    }
}
