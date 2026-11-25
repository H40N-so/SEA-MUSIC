package com.seamusic.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seamusic.data.backup.PlaylistBackupManager
import com.seamusic.data.sync.LibrarySyncCoordinator
import com.seamusic.domain.model.AccentKey
import com.seamusic.domain.model.AppLanguage
import com.seamusic.domain.model.AppSettings
import com.seamusic.domain.model.RepeatPreference
import com.seamusic.domain.model.SongSort
import com.seamusic.domain.model.ThemePreference
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.domain.repository.StatsRepository

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One-shot feedback for a settings action, surfaced to the user as a snackbar. */
sealed interface SettingsEvent {
    data class Exported(val playlists: Int) : SettingsEvent
    data class Imported(val playlists: Int, val tracks: Int) : SettingsEvent
    data object Failed : SettingsEvent
    data object RescanStarted : SettingsEvent
    data object RecapCleared : SettingsEvent
}

/**
 * Backs the settings screen. Every control writes through the repository, and
 * the whole app reacts to the same [SettingsRepository.settings] stream, so a
 * change here is visible everywhere without any manual refresh.
 */
class SettingsViewModel(
    private val settingsRepo: SettingsRepository,
    private val library: LibraryRepository,
    private val sync: LibrarySyncCoordinator,
    private val backup: PlaylistBackupManager,
    private val statsRepo: StatsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val folders: StateFlow<List<String>> = MutableStateFlow<List<String>>(emptyList())
        .also { state ->
            viewModelScope.launch { state.value = library.folders() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _events = MutableSharedFlow<SettingsEvent>(
        replay = 0,
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    fun setLanguage(value: AppLanguage) = update { settingsRepo.setLanguage(value) }
    fun setTheme(value: ThemePreference) = update { settingsRepo.setTheme(value) }
    fun setDynamicColor(enabled: Boolean) = update { settingsRepo.setDynamicColor(enabled) }
    fun setAccent(value: AccentKey) = update { settingsRepo.setAccent(value) }
    fun setTintedPlayer(enabled: Boolean) = update { settingsRepo.setTintedPlayer(enabled) }
fun setAccentFollowsAlbumArt(enabled: Boolean) = update { settingsRepo.setAccentFollowsAlbumArt(enabled) }
    fun setGapless(enabled: Boolean) = update { settingsRepo.setGapless(enabled) }
    fun setCrossfadeSeconds(seconds: Int) = update { settingsRepo.setCrossfadeSeconds(seconds) }
    fun setResumeOnHeadset(enabled: Boolean) = update { settingsRepo.setResumeOnHeadset(enabled) }
    fun setDefaultShuffle(enabled: Boolean) = update { settingsRepo.setDefaultShuffle(enabled) }
    fun setDefaultRepeat(value: RepeatPreference) = update { settingsRepo.setDefaultRepeat(value) }

    fun setExcludedFolders(folders: Set<String>) = update { settingsRepo.setExcludedFolders(folders) }

    fun addIncludedFolder(path: String) {
        val trimmed = path.trim('/')
        if (trimmed.isEmpty() || trimmed in settings.value.includedFolders) return
        update {
            settingsRepo.setIncludedFolders(settings.value.includedFolders + trimmed)
            sync.rescan()
        }
    }

    fun removeIncludedFolder(path: String) = update {
        settingsRepo.setIncludedFolders(settings.value.includedFolders - path)
        sync.rescan()
    }

    fun setMinTrackLengthSeconds(seconds: Int) =
        update { settingsRepo.setMinTrackLengthSeconds(seconds) }

    fun setShowHiddenFolders(enabled: Boolean) = update { settingsRepo.setShowHiddenFolders(enabled) }
    fun setDefaultSort(value: SongSort) = update { settingsRepo.setDefaultSort(value) }

    fun setOnlineLyrics(enabled: Boolean) = update { settingsRepo.setOnlineLyrics(enabled) }
    fun setPreferSyncedLyrics(enabled: Boolean) =
        update { settingsRepo.setPreferSyncedLyrics(enabled) }

    fun setLyricsTextScale(scale: Float) = update { settingsRepo.setLyricsTextScale(scale) }

    fun setOnlineArtwork(enabled: Boolean) = update { settingsRepo.setOnlineArtwork(enabled) }
    fun setArtworkWifiOnly(enabled: Boolean) = update { settingsRepo.setArtworkWifiOnly(enabled) }

    fun rescan() {
        viewModelScope.launch {
            sync.rescan()
            _events.tryEmit(SettingsEvent.RescanStarted)
        }
    }

    fun exportPlaylists(uri: Uri) {
        viewModelScope.launch {
            val result = backup.export(uri)
            _events.tryEmit(
                result.fold(
                    onSuccess = { SettingsEvent.Exported(it) },
                    onFailure = { SettingsEvent.Failed },
                ),
            )
        }
    }

    fun importPlaylists(uri: Uri) {
        viewModelScope.launch {
            val result = backup.import(uri)
            _events.tryEmit(
                result.fold(
                    onSuccess = { (created, tracks) -> SettingsEvent.Imported(created, tracks) },
                    onFailure = { SettingsEvent.Failed },
                ),
            )
        }
    }

    fun clearRecapHistory() {
        viewModelScope.launch {
            statsRepo.clearAllHistory()
            _events.tryEmit(SettingsEvent.RecapCleared)
        }
    }

    private fun update(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() } }
    }
}
