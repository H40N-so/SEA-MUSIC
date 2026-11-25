package com.seamusic.data.local.db.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.seamusic.data.local.db.entity.SongEntity
import com.seamusic.data.local.db.model.AlbumSummary
import com.seamusic.data.local.db.model.ArtistSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {

    // ---- MediaStore sync -------------------------------------------------

    @Query("SELECT * FROM songs")
    suspend fun allSongs(): List<SongEntity>

    @Upsert
    suspend fun upsertAll(songs: List<SongEntity>)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    // ---- Single track ----------------------------------------------------

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun song(id: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE id = :id")
    fun observeSong(id: Long): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    fun observeSongsByIds(ids: List<Long>): Flow<List<SongEntity>>

    // ---- Counts ----------------------------------------------------------

    @Query("SELECT COUNT(*) FROM songs")
    fun songCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM songs WHERE isFavorite = 1")
    fun favoriteCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM songs WHERE albumId = :albumId")
    suspend fun songCountForAlbum(albumId: Long): Int

    /** One track of an album, used as the source for its embedded artwork. */
    @Query("SELECT id FROM songs WHERE albumId = :albumId ORDER BY trackNumber ASC, title COLLATE NOCASE ASC LIMIT 1")
    suspend fun representativeSongId(albumId: Long): Long?

    // ---- Sorted listings -------------------------------------------------
    // The Songs screen keeps the whole sorted list, not a page at a time: the
    // fast scroller needs an index for every row it can jump to.

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun songsByTitle(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY artist COLLATE NOCASE ASC, title COLLATE NOCASE ASC")
    fun songsByArtist(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY album COLLATE NOCASE ASC, trackNumber ASC, title COLLATE NOCASE ASC")
    fun songsByAlbum(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY dateAddedSeconds DESC, title COLLATE NOCASE ASC")
    fun songsByDateAdded(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY durationMs ASC, title COLLATE NOCASE ASC")
    fun songsByDuration(): Flow<List<SongEntity>>

    // ---- Paged listings --------------------------------------------------

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY favoritedAt DESC")
    fun pagingFavorites(): PagingSource<Int, SongEntity>

    @Query(
        """
        SELECT * FROM songs
        WHERE title LIKE '%' || :query || '%'
           OR artist LIKE '%' || :query || '%'
           OR album LIKE '%' || :query || '%'
        ORDER BY title COLLATE NOCASE ASC
        """,
    )
    fun pagingSearch(query: String): PagingSource<Int, SongEntity>

    // ---- Aggregates ------------------------------------------------------

    @Query(
        """
        SELECT albumId AS id,
               COALESCE(MAX(albumOverride), MAX(album)) AS title,
               COALESCE(MIN(artistOverride), MIN(artist)) AS artist,
               MAX(year) AS year,
               COUNT(*) AS trackCount
        FROM songs
        WHERE albumId != 0
        GROUP BY albumId
        ORDER BY title COLLATE NOCASE ASC
        """,
    )
    fun albums(): Flow<List<AlbumSummary>>

    /** One-shot album list, used to pre-fetch covers after a library scan. */
    @Query(
        """
        SELECT albumId AS id,
               COALESCE(MAX(albumOverride), MAX(album)) AS title,
               COALESCE(MIN(artistOverride), MIN(artist)) AS artist,
               MAX(year) AS year,
               COUNT(*) AS trackCount
        FROM songs
        WHERE albumId != 0
        GROUP BY albumId
        ORDER BY title COLLATE NOCASE ASC
        """,
    )
    suspend fun albumsForArtwork(): List<AlbumSummary>

    @Query(
        """
        SELECT artistId AS id,
               artist AS name,
               COUNT(DISTINCT albumId) AS albumCount,
               COUNT(*) AS trackCount
        FROM songs
        GROUP BY artistId
        ORDER BY artist COLLATE NOCASE ASC
        """,
    )
    fun artists(): Flow<List<ArtistSummary>>

    @Query("SELECT * FROM songs ORDER BY dateAddedSeconds DESC LIMIT :limit")
    fun recentlyAdded(limit: Int): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY trackNumber ASC, title COLLATE NOCASE ASC")
    fun songsForAlbum(albumId: Long): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE artistId = :artistId ORDER BY album COLLATE NOCASE ASC, trackNumber ASC")
    fun songsForArtist(artistId: Long): Flow<List<SongEntity>>

    @Query("SELECT DISTINCT relativePath FROM songs")
    suspend fun knownFolders(): List<String>

    // ---- Favourites ------------------------------------------------------

    @Query("UPDATE songs SET isFavorite = :favorite, favoritedAt = :timestamp WHERE id = :songId")
    suspend fun setFavorite(songId: Long, favorite: Boolean, timestamp: Long)

    // ---- Metadata overrides ---------------------------------------------

    @Query(
        """
        UPDATE songs
        SET titleOverride = :title, artistOverride = :artist, albumOverride = :album
        WHERE id = :songId
        """,
    )
    suspend fun setMetadataOverrides(songId: Long, title: String?, artist: String?, album: String?)
}
