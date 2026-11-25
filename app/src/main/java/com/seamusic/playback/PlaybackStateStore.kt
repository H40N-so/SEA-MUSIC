package com.seamusic.playback

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.media3.common.Player
import kotlinx.coroutines.flow.first

private val Context.playbackStateDataStore by preferencesDataStore(name = "playback_state")

/** The slice of player state that should survive the process being killed. */
data class RestorablePlayback(
    val songIds: List<Long>,
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: Int,
)

/**
 * Persists the queue and the playhead to DataStore so the app reopens on the
 * track that was last playing instead of an empty player.
 */
class PlaybackStateStore(private val context: Context) {

    suspend fun save(state: RestorablePlayback) {
        context.playbackStateDataStore.edit { prefs ->
            prefs[QUEUE] = state.songIds.joinToString(separator = ",")
            prefs[INDEX] = state.index
            prefs[POSITION] = state.positionMs
            prefs[SHUFFLE] = state.shuffle
            prefs[REPEAT] = state.repeatMode
        }
    }

    suspend fun load(): RestorablePlayback? {
        val prefs = context.playbackStateDataStore.data.first()
        val ids = prefs[QUEUE]
            ?.split(',')
            ?.mapNotNull { it.toLongOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return RestorablePlayback(
            songIds = ids,
            index = (prefs[INDEX] ?: 0).coerceIn(0, ids.lastIndex),
            positionMs = (prefs[POSITION] ?: 0L).coerceAtLeast(0L),
            shuffle = prefs[SHUFFLE] ?: false,
            repeatMode = prefs[REPEAT] ?: Player.REPEAT_MODE_OFF,
        )
    }

    suspend fun clear() {
        context.playbackStateDataStore.edit { it.clear() }
    }

    private companion object {
        val QUEUE = stringPreferencesKey("queue_ids")
        val INDEX = intPreferencesKey("index")
        val POSITION = longPreferencesKey("position_ms")
        val SHUFFLE = booleanPreferencesKey("shuffle")
        val REPEAT = intPreferencesKey("repeat_mode")
    }
}
