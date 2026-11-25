package com.seamusic.playback

/**
 * A single entry of the live play queue, projected out of the player's media
 * items. Only what a queue row renders is kept here, so the UI never holds the
 * whole [androidx.media3.common.MediaItem] graph.
 */
data class QueueItem(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long = 0L,
)

/**
 * Media-item extra carrying the MediaStore album id, so the queue and the mini
 * player can resolve the same cover the library already cached.
 */
const val EXTRA_ALBUM_ID = "com.seamusic.albumId"
