package com.seamusic.ui.screens.recap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seamusic.domain.model.ListeningRecap
import com.seamusic.domain.model.RecapRange
import com.seamusic.domain.model.RecapSongSort
import com.seamusic.domain.model.SongStat
import com.seamusic.domain.repository.StatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Backs the recap screen.
 * Rebuilds the recap whenever the user switches between Week, Month, or All-time view,
 * or switches between Time and Plays ranking sort.
 * Flushes active playback listening time when created.
 */
class RecapViewModel(
    private val stats: StatsRepository,
) : ViewModel() {

    private val range = MutableStateFlow(RecapRange.Week)
    val selectedRange: StateFlow<RecapRange> = range.asStateFlow()

    private val songSort = MutableStateFlow(RecapSongSort.Time)
    val selectedSongSort: StateFlow<RecapSongSort> = songSort.asStateFlow()

    init {
        flushNow()
    }

    fun flushNow() {
        viewModelScope.launch {
            stats.flushNow()
        }
    }

    val recap: StateFlow<ListeningRecap?> = combine(
        range.flatMapLatest { chosen -> stats.recap(chosen) },
        songSort,
    ) { rawRecap, sort ->
        val sortedSongs = when (sort) {
            RecapSongSort.Time -> rawRecap.topSongs.sortedWith(
                compareByDescending<SongStat> { it.listenedMs }
                    .thenByDescending { it.plays }
                    .thenByDescending { it.lastListenedEpochMs }
            )
            RecapSongSort.Plays -> rawRecap.topSongs.sortedWith(
                compareByDescending<SongStat> { it.plays }
                    .thenByDescending { it.listenedMs }
                    .thenByDescending { it.lastListenedEpochMs }
            )
        }
        rawRecap.copy(topSongs = sortedSongs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setRange(value: RecapRange) {
        range.value = value
    }

    fun setSongSort(value: RecapSongSort) {
        songSort.value = value
    }
}
