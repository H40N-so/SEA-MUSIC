package com.seamusic.domain.repository

import com.seamusic.domain.model.ListeningRecap
import com.seamusic.domain.model.RecapRange
import com.seamusic.domain.model.Song
import kotlinx.coroutines.flow.Flow

/**
 * The listening log: tracks real listening sessions and aggregates recap statistics.
 */
interface StatsRepository {

    /** Distinct tracks, most recently played first. */
    fun recentlyPlayed(limit: Int): Flow<List<Song>>

    /** Distinct tracks, most played first. */
    fun mostPlayed(limit: Int): Flow<List<Song>>

    /** Totals and rankings for the specified recap range. */
    fun recap(range: RecapRange): Flow<ListeningRecap>

    /** Totals and rankings for everything played since [since] epoch millis. */
    fun recap(since: Long, range: RecapRange = RecapRange.Week): Flow<ListeningRecap>

    /** Tells the playback tracker to immediately write in-progress listening time to the database. */
    suspend fun flushNow()

    /** Clears all listening history permanently. */
    suspend fun clearAllHistory()
}
