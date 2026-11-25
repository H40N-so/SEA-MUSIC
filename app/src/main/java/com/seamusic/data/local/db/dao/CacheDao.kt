package com.seamusic.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.seamusic.data.local.db.entity.AlbumArtEntity
import com.seamusic.data.local.db.entity.ArtistImageEntity
import com.seamusic.data.local.db.entity.LyricsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LyricsDao {

    @Query("SELECT * FROM lyrics WHERE songId = :songId")
    fun observe(songId: Long): Flow<LyricsEntity?>

    @Query("SELECT * FROM lyrics WHERE songId = :songId")
    suspend fun get(songId: Long): LyricsEntity?

    @Upsert
    suspend fun upsert(lyrics: LyricsEntity)

    @Query("DELETE FROM lyrics")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM lyrics")
    fun count(): Flow<Int>

    @Query("UPDATE lyrics SET syncOffsetMs = :offsetMs WHERE songId = :songId")
    suspend fun updateSyncOffset(songId: Long, offsetMs: Long)

    @Query("UPDATE lyrics SET pickedLrclibId = :lrclibId WHERE songId = :songId")
    suspend fun updatePickedLrclibId(songId: Long, lrclibId: Long?)
}

@Dao
interface CacheDao {

    @Query("SELECT * FROM album_art WHERE albumKey = :albumKey")
    suspend fun albumArt(albumKey: String): AlbumArtEntity?

    @Query("SELECT * FROM album_art")
    suspend fun allAlbumArt(): List<AlbumArtEntity>

    @Upsert
    suspend fun upsertAlbumArt(entry: AlbumArtEntity)

    @Query("DELETE FROM album_art")
    suspend fun clearAlbumArt()

    @Query("SELECT * FROM artist_image WHERE artistKey = :artistKey")
    suspend fun artistImage(artistKey: String): ArtistImageEntity?

    @Query("SELECT * FROM artist_image")
    suspend fun allArtistImages(): List<ArtistImageEntity>

    @Upsert
    suspend fun upsertArtistImage(entry: ArtistImageEntity)

    @Query("DELETE FROM artist_image")
    suspend fun clearArtistImages()
}
