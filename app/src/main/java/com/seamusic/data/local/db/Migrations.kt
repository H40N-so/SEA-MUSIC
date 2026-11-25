package com.seamusic.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Adds the listening log. Hand-written rather than left to the destructive
 * fallback so that favourites, playlists, lyrics and cached artwork all survive
 * the upgrade — the new log simply starts empty.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `play_events` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`songId` INTEGER NOT NULL, " +
                "`playedAt` INTEGER NOT NULL, " +
                "`listenedMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_play_events_songId` " +
                "ON `play_events` (`songId`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_play_events_playedAt` " +
                "ON `play_events` (`playedAt`)",
        )
    }
}

/**
 * Replaces the old play_events table with listening_session. The old counters
 * cannot be made accurate, so they are dropped completely and the new session
 * log starts clean.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS `play_events`")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `listening_session` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`songId` INTEGER NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`artist` TEXT NOT NULL, " +
                "`album` TEXT NOT NULL, " +
                "`albumId` INTEGER NOT NULL, " +
                "`trackDurationMs` INTEGER NOT NULL, " +
                "`startedAtEpochMs` INTEGER NOT NULL, " +
                "`listenedMs` INTEGER NOT NULL, " +
                "`countedAsPlay` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_listening_session_startedAtEpochMs` " +
                "ON `listening_session` (`startedAtEpochMs`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_listening_session_songId` " +
                "ON `listening_session` (`songId`)",
        )
    }
}

/**
 * Adds the lyrics parser generation, per-song sync offset and the LRCLIB
 * version ids. Existing cached rows keep their raw LRC text; the repository
 * re-parses them when [parserVersion] is behind the current parser.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `lyrics` ADD COLUMN `parserVersion` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `lyrics` ADD COLUMN `syncOffsetMs` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `lyrics` ADD COLUMN `lrclibId` INTEGER")
        db.execSQL("ALTER TABLE `lyrics` ADD COLUMN `pickedLrclibId` INTEGER")
    }
}
