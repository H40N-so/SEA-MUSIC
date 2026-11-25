package com.seamusic.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.seamusic.data.sync.LibrarySyncCoordinator
import com.seamusic.domain.model.Album
import com.seamusic.domain.model.Artist
import com.seamusic.domain.model.Song
import com.seamusic.domain.model.SongSort
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.domain.repository.StatsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Backs the Home, Songs, Albums, Artists and Liked screens. The Songs listing
 * keeps the whole sorted library in memory so the fast scroller can jump to any
 * row; the favourite listing stays paged.
 */
class LibraryViewModel(
    private val library: LibraryRepository,
    private val sync: LibrarySyncCoordinator,
    private val stats: StatsRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val syncState: StateFlow<LibrarySyncCoordinator.State> = sync.state

    val songCount: StateFlow<Int> = library.songCount.observing(0)
    val favoriteCount: StateFlow<Int> = library.favoriteCount.observing(0)
    val albums: StateFlow<List<Album>> = library.albums.observing(emptyList())
    val artists: StateFlow<List<Artist>> = library.artists.observing(emptyList())
    val recentlyAdded: StateFlow<List<Song>> =
        library.recentlyAdded(RECENT_LIMIT).observing(emptyList())

    /** "Continue listening": tracks played recently, newest listen first. */
    val recentlyPlayed: StateFlow<List<Song>> =
        stats.recentlyPlayed(HISTORY_LIMIT).observing(emptyList())

    /** "On repeat": the tracks with the most logged listening time. */
    val mostPlayed: StateFlow<List<Song>> =
        stats.mostPlayed(HISTORY_LIMIT).observing(emptyList())

    private val sort = MutableStateFlow(SongSort.Title)
    val songSort: StateFlow<SongSort> = sort.asStateFlow()

    init {
        // Seed the listing with the configured default; the user can still
        // change it per session from the Songs screen.
        viewModelScope.launch { sort.value = settings.current().defaultSort }
    }

    val songs: StateFlow<List<Song>> =
        sort.flatMapLatest { library.sortedSongs(it) }.observing(emptyList())

    val likedSongs: Flow<PagingData<Song>> =
        library.pagedFavorites().cachedIn(viewModelScope)

    fun setSort(value: SongSort) {
        sort.value = value
    }

    fun rescan() {
        viewModelScope.launch { sync.rescan() }
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch { library.setFavorite(song.id, !song.isFavorite) }
    }

    private fun <T> Flow<T>.observing(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    private companion object {
        const val RECENT_LIMIT = 20
        const val HISTORY_LIMIT = 10
    }
}
