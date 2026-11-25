package com.seamusic.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.seamusic.data.local.db.dao.CacheDao
import com.seamusic.data.local.db.dao.LyricsDao
import com.seamusic.data.local.db.dao.PlaylistDao
import com.seamusic.data.local.db.dao.SongDao
import com.seamusic.data.local.db.dao.StatsDao
import com.seamusic.data.local.db.entity.AlbumArtEntity
import com.seamusic.data.local.db.entity.ArtistImageEntity
import com.seamusic.data.local.db.entity.ListeningSessionEntity
import com.seamusic.data.local.db.entity.LyricsEntity
import com.seamusic.data.local.db.entity.PlaylistEntity
import com.seamusic.data.local.db.entity.PlaylistTrackEntity
import com.seamusic.data.local.db.entity.SongEntity

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        LyricsEntity::class,
        AlbumArtEntity::class,
        ArtistImageEntity::class,
        ListeningSessionEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class SeaMusicDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun cacheDao(): CacheDao
    abstract fun statsDao(): StatsDao

    companion object {
        const val NAME = "sea_music.db"
    }
}
