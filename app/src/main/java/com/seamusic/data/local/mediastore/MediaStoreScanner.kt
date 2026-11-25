package com.seamusic.data.local.mediastore

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.seamusic.data.local.db.entity.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads the device audio library straight from MediaStore. No file picker is
 * involved: everything the system indexes as music is reported here.
 */
class MediaStoreScanner(private val context: Context) {

    suspend fun scan(): List<SongEntity> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val projection = projection()
        val results = ArrayList<SongEntity>()

        resolver.query(collection(), projection, selection(), null, null)?.use { cursor ->
            val idColumn = cursor.column(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.column(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.column(MediaStore.Audio.Media.ARTIST)
            val artistIdColumn = cursor.column(MediaStore.Audio.Media.ARTIST_ID)
            val albumColumn = cursor.column(MediaStore.Audio.Media.ALBUM)
            val albumIdColumn = cursor.column(MediaStore.Audio.Media.ALBUM_ID)
            val durationColumn = cursor.column(MediaStore.Audio.Media.DURATION)
            val trackColumn = cursor.column(MediaStore.Audio.Media.TRACK)
            val yearColumn = cursor.column(MediaStore.Audio.Media.YEAR)
            val dateAddedColumn = cursor.column(MediaStore.Audio.Media.DATE_ADDED)
            val sizeColumn = cursor.column(MediaStore.Audio.Media.SIZE)
            val displayNameColumn = cursor.column(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeColumn = cursor.column(MediaStore.Audio.Media.MIME_TYPE)
            val folderColumn = cursor.column(folderColumnName())

            while (cursor.moveToNext()) {
                val id = cursor.long(idColumn) ?: continue
                val displayName = cursor.text(displayNameColumn).orEmpty()
                val rawTitle = cursor.text(titleColumn)
                val title = rawTitle
                    ?.takeIf { it.isNotBlank() && it != UNKNOWN }
                    ?: displayName.substringBeforeLast('.', displayName).ifBlank { "#$id" }

                results += SongEntity(
                    id = id,
                    title = title,
                    artist = cursor.text(artistColumn).cleanUnknown(),
                    artistId = cursor.long(artistIdColumn) ?: 0L,
                    album = cursor.text(albumColumn).cleanUnknown(),
                    albumId = cursor.long(albumIdColumn) ?: 0L,
                    durationMs = cursor.long(durationColumn) ?: 0L,
                    trackNumber = cursor.int(trackColumn) ?: 0,
                    year = cursor.int(yearColumn) ?: 0,
                    dateAddedSeconds = cursor.long(dateAddedColumn) ?: 0L,
                    sizeBytes = cursor.long(sizeColumn) ?: 0L,
                    relativePath = cursor.text(folderColumn).orEmpty(),
                    displayName = displayName,
                    mimeType = cursor.text(mimeColumn).orEmpty(),
                )
            }
        }
        results
    }

    private fun collection(): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

    private fun folderColumnName(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }

    private fun projection(): Array<String> = buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.TITLE)
        add(MediaStore.Audio.Media.ARTIST)
        add(MediaStore.Audio.Media.ARTIST_ID)
        add(MediaStore.Audio.Media.ALBUM)
        add(MediaStore.Audio.Media.ALBUM_ID)
        add(MediaStore.Audio.Media.DURATION)
        add(MediaStore.Audio.Media.TRACK)
        add(MediaStore.Audio.Media.YEAR)
        add(MediaStore.Audio.Media.DATE_ADDED)
        add(MediaStore.Audio.Media.SIZE)
        add(MediaStore.Audio.Media.DISPLAY_NAME)
        add(MediaStore.Audio.Media.MIME_TYPE)
        add(folderColumnName())
    }.toTypedArray()

    private fun selection(): String = buildString {
        append(MediaStore.Audio.Media.IS_MUSIC).append(" != 0")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            append(" AND ").append(MediaStore.Audio.Media.IS_PENDING).append(" = 0")
        }
    }

    private companion object {
        const val UNKNOWN = "<unknown>"
    }
}

private fun String?.cleanUnknown(): String =
    if (this == null || this == MediaStore.UNKNOWN_STRING) "" else this

private fun Cursor.column(name: String): Int = getColumnIndex(name)

private fun Cursor.text(index: Int): String? =
    if (index < 0 || isNull(index)) null else getString(index)

private fun Cursor.long(index: Int): Long? =
    if (index < 0 || isNull(index)) null else getLong(index)

private fun Cursor.int(index: Int): Int? =
    if (index < 0 || isNull(index)) null else getInt(index)
