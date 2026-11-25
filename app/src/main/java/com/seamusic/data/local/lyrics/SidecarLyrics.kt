package com.seamusic.data.local.lyrics

import android.content.Context
import android.provider.MediaStore
import com.seamusic.core.util.audioContentUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Best-effort reader for a `.lrc` file sitting beside the audio file. Shared
 * storage rules mean the read can legitimately fail, so nothing here throws:
 * a null simply moves the lookup on to the online sources.
 */
class SidecarLyrics(private val context: Context) {

    suspend fun read(songId: Long): String? = withContext(Dispatchers.IO) {
        val path = dataPath(songId) ?: return@withContext null
        val base = path.substringBeforeLast('.', path)
        val candidate = listOf("$base.lrc", "$base.LRC", "$base.Lrc")
            .map(::File)
            .firstOrNull { it.isFile }
            ?: return@withContext null
        runCatching { candidate.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun dataPath(songId: Long): String? = runCatching {
        val projection = arrayOf(MediaStore.Audio.Media.DATA)
        context.contentResolver.query(audioContentUri(songId), projection, null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()
}
