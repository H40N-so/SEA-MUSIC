package com.seamusic.ui.screens.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seamusic.domain.model.Playlist
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One playlist: its contents plus the edit actions the detail screen offers. */
class PlaylistDetailViewModel(
    private val repository: PlaylistRepository,
    private val library: LibraryRepository,
) : ViewModel() {

    private val playlistId = MutableStateFlow<Long?>(null)

    val playlist: StateFlow<Playlist?> = playlistId
        .filterNotNull()
        .flatMapLatest { repository.playlist(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * `null` until the first read lands, so the screen can tell "still loading"
     * apart from "genuinely empty" and never flashes the empty state while it is
     * still sliding in.
     */
    val songs: StateFlow<List<Song>?> = playlistId
        .filterNotNull()
        .flatMapLatest { repository.songsInPlaylist(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    /**
     * The whole library, kept for the "add songs" picker only. `null` until the
     * picker is opened, so opening a playlist never pays for a full read.
     */
    private val _librarySongs = MutableStateFlow<List<Song>?>(null)
    val librarySongs: StateFlow<List<Song>?> = _librarySongs.asStateFlow()

    fun load(id: Long) {
        playlistId.value = id
    }

    /** Loads the library on first use so the picker has something to show. */
    fun loadLibrarySongs() {
        if (_librarySongs.value != null) return
        viewModelScope.launch { _librarySongs.value = library.allSongs() }
    }

    /** Adds the picked songs, skipping the ones the playlist already holds. */
    fun addSongs(songIds: List<Long>) {
        val id = playlistId.value ?: return
        if (songIds.isEmpty()) return
        viewModelScope.launch { repository.addSongs(id, songIds) }
    }

    fun rename(name: String) {
        val id = playlistId.value ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.rename(id, trimmed) }
    }

    fun delete() {
        val id = playlistId.value ?: return
        viewModelScope.launch {
            repository.delete(id)
            _deleted.value = true
        }
    }

    fun removeSong(songId: Long) {
        val id = playlistId.value ?: return
        viewModelScope.launch { repository.removeSong(id, songId) }
    }
}
