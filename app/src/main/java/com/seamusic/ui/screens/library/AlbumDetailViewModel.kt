package com.seamusic.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** Tracks for one album. The header is derived from the tracks themselves. */
class AlbumDetailViewModel(
    private val library: LibraryRepository,
) : ViewModel() {

    private val albumId = MutableStateFlow<Long?>(null)

    /**
     * `null` until the first read lands, so the screen can tell "still loading"
     * apart from "genuinely empty" and never flashes the empty state while it is
     * still sliding in.
     */
    val songs: StateFlow<List<Song>?> = albumId
        .filterNotNull()
        .flatMapLatest { library.songsInAlbum(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun load(id: Long) {
        albumId.value = id
    }
}
