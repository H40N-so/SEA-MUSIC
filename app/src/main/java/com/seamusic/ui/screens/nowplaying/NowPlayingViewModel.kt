package com.seamusic.ui.screens.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seamusic.data.local.media.AudioProperties
import com.seamusic.data.local.media.AudioPropertiesReader
import com.seamusic.domain.model.DacPreset
import com.seamusic.domain.model.DacState
import com.seamusic.domain.model.Lyrics
import com.seamusic.domain.model.Playlist
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.LyricsRepository
import com.seamusic.domain.repository.PlaylistRepository
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.playback.ExternalDacMonitor
import com.seamusic.playback.AudioPathInfo
import com.seamusic.playback.AudioPathMonitor
import com.seamusic.playback.EqualizerController
import com.seamusic.playback.EqualizerState
import com.seamusic.playback.OutputKind
import com.seamusic.playback.PlaybackConnection
import com.seamusic.playback.PlaybackUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the lyrics sheet should render for the current track. */
sealed interface LyricsUiState {
    data object Loading : LyricsUiState
    data object Instrumental : LyricsUiState
    data object Unavailable : LyricsUiState
    data class Content(val lyrics: Lyrics) : LyricsUiState
}

/**
 * The output-rate choices for the current device: which of the four presets are
 * offered, which one is chosen, and the reason when a choice is unavailable.
 */
data class OutputRateOptions(
    val availableRates: Set<Int> = emptySet(),
    val selectedRate: Int? = null,
    val deviceSampleRateHz: Int? = null,
    val dacReported: Boolean = true,
    val isUsb: Boolean = false,
)

/**
 * Bridges the playback connection to Now Playing. Transport goes straight
 * through to the connection; [song] is the *live* row from the library, so the
 * favourite heart and the tags stay correct even when the queue was started
 * from stale metadata.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NowPlayingViewModel(
    private val library: LibraryRepository,
    private val connection: PlaybackConnection,
    private val lyrics: LyricsRepository,
    private val equalizer: EqualizerController,
    private val properties: AudioPropertiesReader,
    private val playlists: PlaylistRepository,
    private val settings: SettingsRepository,
    private val dacMonitor: ExternalDacMonitor,
    private val audioPath: AudioPathMonitor,
) : ViewModel() {

    val state: StateFlow<PlaybackUiState> = connection.state

    /** The live signal path, read-only, for the "Audio output" info screen. */
    val audioPathInfo: StateFlow<AudioPathInfo> = audioPath.info

    val sleepTimerRemainingMs: StateFlow<Long?> = connection.sleepTimerRemainingMs
    val sleepTimerMinutes: StateFlow<Int?> = connection.sleepTimerMinutes
    val sleepTimerEndMs: StateFlow<Long?> = connection.sleepTimerEndMs

    val equalizerState: StateFlow<EqualizerState> = equalizer.state

    /** Live external-DAC presence for the simulator header. */
    val dacState: StateFlow<DacState> = dacMonitor.state

    /** One-off unplug notices for the snackbar. */
    val dacEvents = dacMonitor.events

    private val preferences = settings.settings

    init {
        // A switch left on from a previous session must never wait for a DAC
        // and then turn itself on when one is plugged back in.
        viewModelScope.launch {
            dacMonitor.state.collect { dac ->
                if (!dac.connected && settings.settings.first().dacSimulatorEnabled) {
                    settings.setDacSimulatorEnabled(false)
                }
            }
        }
        // A chosen output rate that the current device no longer accepts (DAC
        // unplugged, or a different DAC) falls back to "as recorded".
        // NOTE: registered after outputRateOptions is declared (see below), since
        // a property read here would still be null during construction.
    }

    val dacPreset: StateFlow<DacPreset> = preferences
        .map { it.dacPreset }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DacPreset.Off)

    val dacEnabled: StateFlow<Boolean> = preferences
        .map { it.dacSimulatorEnabled }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    /** The output rate the user picked for the simulator, or null for "as recorded". */
    val outputRateHz: StateFlow<Int?> = preferences
        .map { it.dacOutputRateHz }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /**
     * Which rates the current output device actually accepts. Built from the live
     * device list: the built-in speaker/jack only offers its native rate, a USB DAC
     * offers what it reports (or a safe 48/96 pair when it reports nothing).
     */
    val outputRateOptions: StateFlow<OutputRateOptions> = combine(
        audioPathInfo,
        outputRateHz,
    ) { info, selected -> buildRateOptions(info, selected) }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            OutputRateOptions(),
        )

    init {
        // A chosen output rate that the current device no longer accepts (DAC
        // unplugged, or a different DAC) falls back to "as recorded". Registered
        // here (not in the first init block) because outputRateOptions must be
        // fully constructed before it can be collected.
        viewModelScope.launch {
            outputRateOptions.collect { options ->
                val selected = options.selectedRate
                if (selected != null && options.availableRates.isNotEmpty() &&
                    selected !in options.availableRates
                ) {
                    settings.setDacOutputRateHz(null)
                    dacMonitor.notifyOutputRateReset()
                }
            }
        }
    }

    val preferSyncedLyrics: StateFlow<Boolean> = preferences
        .map { it.preferSyncedLyrics }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val lyricsTextScale: StateFlow<Float> = preferences
        .map { it.lyricsTextScale }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 1f)

    /** Crossfade length in seconds, so the signal-path screen can report it. */
    val crossfadeSeconds: StateFlow<Int> = preferences
        .map { it.crossfadeSeconds }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val song: StateFlow<Song?> = connection.state
        .map { it.currentId }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(null) else library.observeSong(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /**
     * Format details for the current track, parsed from the file header. Resolves
     * lazily and only while the player is on screen, budgeted like the lyrics.
     */
    val trackInfo: StateFlow<AudioProperties?> = connection.state
        .map { it.currentId }
        .distinctUntilChanged()
        .flatMapLatest { id ->
            if (id == null) {
                flowOf<AudioProperties?>(null)
            } else {
                flow { emit(properties.read(id)) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val reload = MutableStateFlow(0)

    /**
     * Cold until the sheet subscribes, so lyrics are only looked up while they
     * are actually on screen.
     */
    val lyricsState: StateFlow<LyricsUiState> =
        combine(song, reload, preferences) { current, attempt, prefs ->
            LyricsRequest(current, prefs.onlineLyrics, attempt)
        }
            .distinctUntilChanged()
            .flatMapLatest { request -> loadLyrics(request) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LyricsUiState.Loading)

    fun togglePlayPause() = connection.togglePlayPause()
    fun next() = connection.next()
    fun previous() = connection.previous()
    fun seekTo(positionMs: Long) = connection.seekTo(positionMs)
    fun toggleShuffle() = connection.toggleShuffle()
    fun cycleRepeat() = connection.cycleRepeat()

    fun jumpToQueue(index: Int) = connection.jumpToQueue(index)
    fun removeFromQueue(index: Int) = connection.removeFromQueue(index)
    fun removeCurrentFromQueue() = connection.removeCurrentFromQueue()
    fun moveInQueue(from: Int, to: Int) = connection.moveInQueue(from, to)

    fun toggleFavorite() {
        val current = song.value ?: return
        viewModelScope.launch { library.setFavorite(current.id, !current.isFavorite) }
    }

    /** The user's playlists, so the player can offer them as destinations. */
    val playlistTargets: StateFlow<List<Playlist>> = playlists.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * The playlists that already hold the current track. The picker marks these
     * rows, and because it is a live query the row lights up the instant a song
     * lands in a playlist — no need to close and reopen the sheet to see it.
     */
    val containingPlaylists: StateFlow<Set<Long>> = song
        .flatMapLatest { current ->
            if (current == null) flowOf(emptySet()) else playlists.playlistIdsContaining(current.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    /** Adds the current track to an existing playlist. */
    fun addCurrentToPlaylist(playlistId: Long) {
        val current = song.value ?: return
        viewModelScope.launch { playlists.addSong(playlistId, current.id) }
    }

    /** Creates a playlist from the player and drops the current track into it. */
    fun createPlaylistWithCurrent(name: String) {
        val trimmed = name.trim()
        val current = song.value ?: return
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = playlists.create(trimmed)
            playlists.addSong(id, current.id)
        }
    }

    fun startSleepTimer(minutes: Int) = connection.startSleepTimer(minutes)

    fun cancelSleepTimer() = connection.cancelSleepTimer()

    fun setEqualizerEnabled(enabled: Boolean) = equalizer.setEnabled(enabled)

    fun setEqualizerBand(index: Int, levelMb: Int) = equalizer.setBandLevel(index, levelMb)

    fun resetEqualizerBands() = equalizer.resetBands()

    fun setDacPreset(value: DacPreset) {
        viewModelScope.launch { settings.setDacPreset(value) }
    }

    fun setDacSimulatorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && dacPreset.value == DacPreset.Off) {
                settings.setDacPreset(DacPreset.R2rWarm)
            }
            settings.setDacSimulatorEnabled(enabled)
        }
    }

    /** Picks the output rate for the simulator; null means "as recorded". */
    fun setOutputRate(hz: Int?) {
        viewModelScope.launch { settings.setDacOutputRateHz(hz) }
    }

    private fun buildRateOptions(info: AudioPathInfo, selected: Int?): OutputRateOptions {
        val device = info.device
        val isUsb = device?.kind == OutputKind.Usb
        val native = info.nativeSampleRateHz
        val reported = device?.supportedSampleRates.orEmpty()
        val available: Set<Int> = when {
            isUsb && reported.isNotEmpty() -> reported.toSet()
            isUsb -> setOf(48_000, 96_000)
            native != null -> setOf(native)
            else -> emptySet()
        }
        return OutputRateOptions(
            availableRates = available,
            selectedRate = selected,
            deviceSampleRateHz = native,
            dacReported = !isUsb || reported.isNotEmpty(),
            isUsb = isUsb,
        )
    }

    fun retryLyrics() {
        reload.value += 1
    }

    private fun loadLyrics(request: LyricsRequest): Flow<LyricsUiState> =
        if (request.song == null) {
            flowOf(LyricsUiState.Unavailable)
        } else {
            flow {
                emit(LyricsUiState.Loading)
                emit(lyrics.resolve(request.song, request.allowOnline).toUiState())
            }
        }

    private fun Lyrics.toUiState(): LyricsUiState = when {
        instrumental -> LyricsUiState.Instrumental
        isEmpty -> LyricsUiState.Unavailable
        else -> LyricsUiState.Content(this)
    }

    /** Identity of a lyrics lookup: the track, whether online is allowed, and the retry count. */
    private data class LyricsRequest(
        val song: Song?,
        val allowOnline: Boolean,
        val attempt: Int,
    )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
