package com.seamusic.domain.repository

import com.seamusic.domain.model.Playlist
import com.seamusic.domain.model.Song
import kotlinx.coroutines.flow.Flow

/** Local, user-authored playlists. */
interface PlaylistRepository {

    val playlists: Flow<List<Playlist>>

    /** Ids of the playlists that already hold [songId]. */
    fun playlistIdsContaining(songId: Long): Flow<Set<Long>>

    fun playlist(id: Long): Flow<Playlist?>
    fun songsInPlaylist(id: Long): Flow<List<Song>>

    suspend fun create(name: String): Long
    suspend fun rename(id: Long, name: String)
    suspend fun delete(id: Long)

    suspend fun addSong(playlistId: Long, songId: Long)
    suspend fun addSongs(playlistId: Long, songIds: List<Long>)
    suspend fun removeSong(playlistId: Long, songId: Long)

    /** Moves the entry at [fromIndex] so that it lands at [toIndex]. */
    suspend fun move(playlistId: Long, fromIndex: Int, toIndex: Int)
}
