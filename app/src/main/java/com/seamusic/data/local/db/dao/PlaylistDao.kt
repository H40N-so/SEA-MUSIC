package com.seamusic.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.seamusic.data.local.db.entity.PlaylistEntity
import com.seamusic.data.local.db.entity.PlaylistTrackEntity
import com.seamusic.data.local.db.entity.SongEntity
import com.seamusic.data.local.db.model.PlaylistSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Query(
        """
        SELECT p.id AS id,
               p.name AS name,
               p.createdAt AS createdAt,
               p.updatedAt AS updatedAt,
               COUNT(pt.songId) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON pt.playlistId = p.id
        GROUP BY p.id
        ORDER BY p.name COLLATE NOCASE ASC
        """,
    )
    fun playlists(): Flow<List<PlaylistSummary>>

    @Query(
        """
        SELECT p.id AS id,
               p.name AS name,
               p.createdAt AS createdAt,
               p.updatedAt AS updatedAt,
               COUNT(pt.songId) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON pt.playlistId = p.id
        WHERE p.id = :playlistId
        GROUP BY p.id
        """,
    )
    fun playlist(playlistId: Long): Flow<PlaylistSummary?>

    @Insert
    suspend fun insert(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun rename(playlistId: Long, name: String, updatedAt: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun delete(playlistId: Long)

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun touch(playlistId: Long, updatedAt: Long)

    @Query(
        """
        SELECT s.* FROM playlist_tracks pt
        INNER JOIN songs s ON s.id = pt.songId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """,
    )
    fun songsInPlaylist(playlistId: Long): Flow<List<SongEntity>>

    @Query("SELECT songId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun orderedSongIds(playlistId: Long): List<Long>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun contains(playlistId: Long, songId: Long): Int

    @Query("SELECT playlistId FROM playlist_tracks WHERE songId = :songId")
    fun playlistIdsContaining(songId: Long): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrack(track: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeTrack(playlistId: Long, songId: Long)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun setPosition(playlistId: Long, songId: Long, position: Int)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearTracks(playlistId: Long)
}
