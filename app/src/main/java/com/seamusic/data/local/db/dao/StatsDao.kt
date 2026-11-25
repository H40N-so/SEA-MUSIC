package com.seamusic.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.seamusic.data.local.db.entity.ListeningSessionEntity
import com.seamusic.data.local.db.model.AlbumRecapRow
import com.seamusic.data.local.db.model.ArtistRecapRow
import com.seamusic.data.local.db.model.DailyListeningRow
import com.seamusic.data.local.db.model.SongRecapRow
import kotlinx.coroutines.flow.Flow

/**
 * Reads and writes listening sessions.
 *
 * Each session is a continuous listening segment of a track with real listened time.
 * All totals, rankings and daily metrics are aggregated directly via SQL.
 */
@Dao
interface StatsDao {

    // ---- Recording -------------------------------------------------------

    @Insert
    suspend fun insert(session: ListeningSessionEntity): Long

    @Update
    suspend fun update(session: ListeningSessionEntity)

    @Query("UPDATE listening_session SET listenedMs = :listenedMs, countedAsPlay = :countedAsPlay WHERE id = :id")
    suspend fun updateSession(id: Long, listenedMs: Long, countedAsPlay: Boolean)

    @Query("SELECT * FROM listening_session WHERE id = :id")
    suspend fun getSession(id: Long): ListeningSessionEntity?

    @Query("DELETE FROM listening_session")
    suspend fun clearAllSessions()

    // ---- Home strips -----------------------------------------------------

    @Query(
        """
        SELECT songId FROM listening_session
        WHERE countedAsPlay = 1
        GROUP BY songId
        ORDER BY MAX(startedAtEpochMs) DESC
        LIMIT :limit
        """,
    )
    fun recentlyPlayedSongIds(limit: Int): Flow<List<Long>>

    @Query(
        """
        SELECT songId FROM listening_session
        WHERE countedAsPlay = 1
        GROUP BY songId
        ORDER BY SUM(listenedMs) DESC
        LIMIT :limit
        """,
    )
    fun mostPlayedSongIds(limit: Int): Flow<List<Long>>

    // ---- Recap Aggregates ------------------------------------------------

    @Query("SELECT SUM(listenedMs) FROM listening_session WHERE startedAtEpochMs >= :since")
    fun totalListenedMs(since: Long): Flow<Long?>

    @Query("SELECT COUNT(*) FROM listening_session WHERE startedAtEpochMs >= :since AND countedAsPlay = 1")
    fun playCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(DISTINCT songId) FROM listening_session WHERE startedAtEpochMs >= :since")
    fun songCountSince(since: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(DISTINCT CASE WHEN TRIM(artist) = '' OR artist IS NULL THEN 'Artis tidak dikenal' ELSE artist END)
        FROM listening_session
        WHERE startedAtEpochMs >= :since
        """,
    )
    fun artistCountSince(since: Long): Flow<Int>

    @Query(
        """
        SELECT COUNT(DISTINCT albumId)
        FROM listening_session
        WHERE startedAtEpochMs >= :since AND albumId != 0
        """,
    )
    fun albumCountSince(since: Long): Flow<Int>

    @Query(
        """
        SELECT
            songId,
            title,
            artist,
            album,
            albumId,
            trackDurationMs,
            SUM(listenedMs) AS listenedMs,
            SUM(CASE WHEN countedAsPlay = 1 THEN 1 ELSE 0 END) AS plays,
            MAX(startedAtEpochMs) AS lastListenedEpochMs
        FROM listening_session
        WHERE startedAtEpochMs >= :since
        GROUP BY songId
        ORDER BY SUM(listenedMs) DESC, plays DESC, lastListenedEpochMs DESC
        LIMIT :limit
        """,
    )
    fun topSongsSince(since: Long, limit: Int): Flow<List<SongRecapRow>>

    @Query(
        """
        SELECT
            CASE WHEN TRIM(artist) = '' OR artist IS NULL THEN 'Artis tidak dikenal' ELSE artist END AS name,
            COUNT(DISTINCT albumId) AS albumCount,
            COUNT(DISTINCT songId) AS songCount,
            SUM(CASE WHEN countedAsPlay = 1 THEN 1 ELSE 0 END) AS plays,
            SUM(listenedMs) AS listenedMs,
            MAX(startedAtEpochMs) AS lastListenedEpochMs
        FROM listening_session
        WHERE startedAtEpochMs >= :since
        GROUP BY name
        ORDER BY SUM(listenedMs) DESC, plays DESC, lastListenedEpochMs DESC
        LIMIT :limit
        """,
    )
    fun topArtistsSince(since: Long, limit: Int): Flow<List<ArtistRecapRow>>

    @Query(
        """
        SELECT
            albumId,
            album AS title,
            artist,
            COUNT(DISTINCT songId) AS trackCount,
            SUM(CASE WHEN countedAsPlay = 1 THEN 1 ELSE 0 END) AS plays,
            SUM(listenedMs) AS listenedMs,
            MAX(startedAtEpochMs) AS lastListenedEpochMs
        FROM listening_session
        WHERE startedAtEpochMs >= :since AND albumId != 0 AND TRIM(album) != ''
        GROUP BY albumId
        ORDER BY SUM(listenedMs) DESC, plays DESC, lastListenedEpochMs DESC
        LIMIT :limit
        """,
    )
    fun topAlbumsSince(since: Long, limit: Int): Flow<List<AlbumRecapRow>>

    @Query(
        """
        SELECT
            songId,
            title,
            artist,
            album,
            albumId,
            trackDurationMs,
            SUM(listenedMs) AS listenedMs,
            SUM(CASE WHEN countedAsPlay = 1 THEN 1 ELSE 0 END) AS plays,
            MAX(startedAtEpochMs) AS lastListenedEpochMs
        FROM listening_session
        WHERE startedAtEpochMs >= :since
        GROUP BY songId
        HAVING SUM(listenedMs) >= :minListenedMs
        ORDER BY SUM(listenedMs) ASC, plays ASC, lastListenedEpochMs ASC
        LIMIT :limit
        """,
    )
    fun leastListenedSongsSince(
        since: Long,
        minListenedMs: Long = 5000L,
        limit: Int = 5,
    ): Flow<List<SongRecapRow>>

    @Query(
        """
        SELECT
            strftime('%Y-%m-%d', startedAtEpochMs / 1000, 'unixepoch', 'localtime') AS dayDate,
            SUM(listenedMs) AS listenedMs
        FROM listening_session
        WHERE startedAtEpochMs >= :since
        GROUP BY dayDate
        ORDER BY dayDate ASC
        """,
    )
    fun dailyListeningSince(since: Long): Flow<List<DailyListeningRow>>

    @Query(
        """
        SELECT * FROM listening_session
        WHERE startedAtEpochMs >= :since
        ORDER BY startedAtEpochMs ASC
        """,
    )
    fun sessionsSince(since: Long): Flow<List<ListeningSessionEntity>>
}
