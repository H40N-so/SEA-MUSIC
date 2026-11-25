package com.seamusic.data.local.artwork

import android.content.Context
import android.media.MediaMetadataRetriever
import com.seamusic.core.util.audioContentUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Pulls the picture baked into an audio file, the first stop in the artwork
 * chain. The bytes are written under the app cache so a cover is only decoded
 * once; the returned `file://` URI is understood by the image loader. Anything
 * unreadable — a missing file, no embedded picture, a corrupt frame — is simply
 * reported as "no artwork".
 */
class EmbeddedArtwork(private val context: Context) {

    suspend fun extract(songId: Long, key: String): String? = withContext(Dispatchers.IO) {
        val file = file(key)
        if (file.length() > 0L) return@withContext file.toUriString()

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, audioContentUri(songId))
            val picture = retriever.embeddedPicture ?: return@withContext null
            file.parentFile?.mkdirs()
            file.writeBytes(picture)
            file.toUriString()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun file(key: String): File =
        File(context.cacheDir, "$DIR/${Integer.toHexString(key.hashCode())}.img")

    private fun File.toUriString(): String = "file://$absolutePath"

    companion object {
        /** Cache directory holding extracted embedded artwork, wiped with the cache. */
        const val DIR = "embedded_art"
    }
}
