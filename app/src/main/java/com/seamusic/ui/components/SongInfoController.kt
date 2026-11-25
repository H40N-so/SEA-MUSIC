package com.seamusic.ui.components

import com.seamusic.domain.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the track whose Song Info sheet is open. Because the sheet must float
 * above the whole app — not be trapped inside a list row — a single instance
 * lives in the graph and one host in the navigation shell renders it.
 */
class SongInfoController {

    private val _song = MutableStateFlow<Song?>(null)
    val song: StateFlow<Song?> = _song.asStateFlow()

    fun show(song: Song) {
        _song.value = song
    }

    fun hide() {
        _song.value = null
    }
}
