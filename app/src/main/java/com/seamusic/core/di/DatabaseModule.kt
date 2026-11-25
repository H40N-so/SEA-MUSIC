package com.seamusic.core.di

import androidx.room.Room
import com.seamusic.data.local.db.MIGRATION_2_3
import com.seamusic.data.local.db.MIGRATION_3_4
import com.seamusic.data.local.db.MIGRATION_4_5
import com.seamusic.data.local.db.SeaMusicDatabase
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

val databaseModule: Module = module {
    single {
        Room.databaseBuilder(androidContext(), SeaMusicDatabase::class.java, SeaMusicDatabase.NAME)
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .build()
    }
    single { get<SeaMusicDatabase>().songDao() }
    single { get<SeaMusicDatabase>().playlistDao() }
    single { get<SeaMusicDatabase>().lyricsDao() }
    single { get<SeaMusicDatabase>().cacheDao() }
    single { get<SeaMusicDatabase>().statsDao() }
}
