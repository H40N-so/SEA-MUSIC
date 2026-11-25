package com.seamusic.data.repository

import androidx.room.withTransaction
import com.seamusic.data.local.db.SeaMusicDatabase
import com.seamusic.data.local.db.dao.PlaylistDao
import com.seamusic.data.local.db.entity.PlaylistEntity
import com.seamusic.data.local.db.entity.PlaylistTrackEntity
import com.seamusic.data.local.db.entity.SongEntity
import com.seamusic.data.local.db.model.PlaylistSummary
import com.seamusic.data.local.db.toDomain
import com.seamusic.domain.model.Playlist
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlaylistRepositoryImpl(
    private val database: SeaMusicDatabase,
    private val dao: PlaylistDao,
) : PlaylistRepository {

    override val playlists: Flow<List<Playlist>> =
        dao.playlists().map { rows -> rows.map(PlaylistSummary::toDomain) }

    override fun playlistIdsContaining(songId: Long): Flow<Set<Long>> =
        dao.playlistIdsContaining(songId).map { it.toSet() }

    override fun playlist(id: Long): Flow<Playlist?> =
        dao.playlist(id).map { it?.toDomain() }

    override fun songsInPlaylist(id: Long): Flow<List<Song>> =
        dao.songsInPlaylist(id).map { rows -> rows.map(SongEntity::toDomain) }

    override suspend fun create(name: String): Long {
        val now = System.currentTimeMillis()
        return dao.insert(PlaylistEntity(name = name.trim(), createdAt = now, updatedAt = now))
    }

    override suspend fun rename(id: Long, name: String) {
        dao.rename(id, name.trim(), System.currentTimeMillis())
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }

    override suspend fun addSong(playlistId: Long, songId: Long) {
        addSongs(playlistId, listOf(songId))
    }

    override suspend fun addSongs(playlistId: Long, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        database.withTransaction {
            var position = dao.nextPosition(playlistId)
            val now = System.currentTimeMillis()
            songIds.distinct().forEach { songId ->
                if (dao.contains(playlistId, songId) == 0) {
                    dao.insertTrack(
                        PlaylistTrackEntity(
                            playlistId = playlistId,
                            songId = songId,
                            position = position++,
                            addedAt = now,
                        ),
                    )
                }
            }
            dao.touch(playlistId, now)
        }
    }

    override suspend fun removeSong(playlistId: Long, songId: Long) {
        database.withTransaction {
            dao.removeTrack(playlistId, songId)
            rewritePositions(playlistId)
            dao.touch(playlistId, System.currentTimeMillis())
        }
    }

    override suspend fun move(playlistId: Long, fromIndex: Int, toIndex: Int) {
        database.withTransaction {
            val order = dao.orderedSongIds(playlistId).toMutableList()
            if (fromIndex !in order.indices) return@withTransaction
            val moved = order.removeAt(fromIndex)
            order.add(toIndex.coerceIn(0, order.size), moved)
            order.forEachIndexed { index, songId -> dao.setPosition(playlistId, songId, index) }
            dao.touch(playlistId, System.currentTimeMillis())
        }
    }

    /** Closes the gaps a removal leaves so positions stay dense and 0-based. */
    private suspend fun rewritePositions(playlistId: Long) {
        dao.orderedSongIds(playlistId).forEachIndexed { index, songId ->
            dao.setPosition(playlistId, songId, index)
        }
    }
}
