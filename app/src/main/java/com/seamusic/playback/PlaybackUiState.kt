package com.seamusic.playback

import androidx.media3.common.Player

/**
 * Everything the mini player and Now Playing need to render, projected out of
 * the [Player] so the UI never talks to the media session directly.
 */
data class PlaybackUiState(
    val currentId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumId: Long = 0L,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queueSize: Int = 0,
    val queueIndex: Int = 0,
    val queue: List<QueueItem> = emptyList(),
) {
    val hasCurrent: Boolean get() = currentId != null
    val repeatOne: Boolean get() = repeatMode == Player.REPEAT_MODE_ONE
    val repeatOn: Boolean get() = repeatMode != Player.REPEAT_MODE_OFF
}
