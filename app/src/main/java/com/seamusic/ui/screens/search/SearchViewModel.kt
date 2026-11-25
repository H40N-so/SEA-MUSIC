package com.seamusic.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest

/** Debounced full-library search across title, artist and album. */
class SearchViewModel(
    private val library: LibraryRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val results: Flow<PagingData<Song>> = _query
        .debounce { if (it.isBlank()) 0L else DEBOUNCE_MS }
        .flatMapLatest { library.pagedSearch(it) }
        .cachedIn(viewModelScope)

    fun onQueryChange(value: String) {
        _query.value = value
    }

    private companion object {
        const val DEBOUNCE_MS = 250L
    }
}
