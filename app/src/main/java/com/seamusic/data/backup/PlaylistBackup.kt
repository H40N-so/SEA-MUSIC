package com.seamusic.data.backup

import android.content.Context
import android.net.Uri
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.PlaylistRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BACKUP_VERSION = 1

/** A portable snapshot of the user's playlists, keyed by track tags, not ids. */
@Serializable
data class PlaylistBackup(
    val version: Int = BACKUP_VERSION,
    val playlists: List<BackupPlaylist> = emptyList(),
)

@Serializable
data class BackupPlaylist(val name: String, val tracks: List<BackupTrack> = emptyList())

@Serializable
data class BackupTrack(val title: String, val artist: String, val album: String)

/**
 * Exports playlists to and imports them from a JSON document. Tracks are matched
 * on normalised title + artist so the file survives a library rescan and can be
 * moved between devices that hold the same music.
 */
class PlaylistBackupManager(
    private val context: Context,
    private val library: LibraryRepository,
    private val playlists: PlaylistRepository,
) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    /** Writes every playlist to [uri]; returns the number written. */
    suspend fun export(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val all = playlists.playlists.first()
            val document = PlaylistBackup(
                playlists = all.map { playlist ->
                    BackupPlaylist(
                        name = playlist.name,
                        tracks = playlists.songsInPlaylist(playlist.id).first().map { song ->
                            BackupTrack(title = song.title, artist = song.artist, album = song.album)
                        },
                    )
                },
            )
            val output = context.contentResolver.openOutputStream(uri)
                ?: error("Could not open the selected file")
            output.use { it.write(json.encodeToString(document).toByteArray()) }
            document.playlists.size
        }
    }

    /**
     * Creates playlists from [uri] and adds every track that matches the local
     * library. Returns a pair of (playlists created, tracks matched).
     */
    suspend fun import(uri: Uri): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Could not read the selected file")
            val document = json.decodeFromString<PlaylistBackup>(String(bytes))

            val index = library.allSongs().associateBy { key(it.title, it.artist) }
            var created = 0
            var matched = 0
            document.playlists.forEach { entry ->
                val name = entry.name.trim().ifBlank { return@forEach }
                val songIds = entry.tracks.mapNotNull { index[key(it.title, it.artist)]?.id }
                val playlistId = playlists.create(name)
                created++
                if (songIds.isNotEmpty()) {
                    playlists.addSongs(playlistId, songIds)
                    matched += songIds.size
                }
            }
            created to matched
        }
    }

    private fun key(title: String, artist: String): String =
        "${title.trim().lowercase()}\u0000${artist.trim().lowercase()}"
}
