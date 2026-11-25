package com.seamusic.domain.repository

import com.seamusic.domain.model.AccentKey
import com.seamusic.domain.model.AppLanguage
import com.seamusic.domain.model.AppSettings
import com.seamusic.domain.model.DacPreset
import com.seamusic.domain.model.RepeatPreference
import com.seamusic.domain.model.SongSort
import com.seamusic.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth for user preferences. Every setter writes straight
 * through to DataStore and echoes back on [settings], so the UI, the theme and
 * the playback layer all react to the same stream with no manual refresh.
 */
interface SettingsRepository {

    val settings: Flow<AppSettings>

    /** The current snapshot, for code paths that cannot observe a flow. */
    suspend fun current(): AppSettings

    suspend fun setLanguage(value: AppLanguage)
    suspend fun setTheme(value: ThemePreference)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setAccent(value: AccentKey)
    suspend fun setTintedPlayer(enabled: Boolean)
suspend fun setAccentFollowsAlbumArt(enabled: Boolean)
    suspend fun setGapless(enabled: Boolean)
    suspend fun setCrossfadeSeconds(seconds: Int)
    suspend fun setResumeOnHeadset(enabled: Boolean)
    suspend fun setDefaultShuffle(enabled: Boolean)
    suspend fun setDefaultRepeat(value: RepeatPreference)
    suspend fun setDacPreset(value: DacPreset)
    suspend fun setDacSimulatorEnabled(enabled: Boolean)
    suspend fun setDacOutputRateHz(hz: Int?)

    suspend fun setIncludedFolders(folders: Set<String>)
    suspend fun setExcludedFolders(folders: Set<String>)
    suspend fun setMinTrackLengthSeconds(seconds: Int)
    suspend fun setShowHiddenFolders(enabled: Boolean)
    suspend fun setDefaultSort(value: SongSort)

    suspend fun setOnlineLyrics(enabled: Boolean)
    suspend fun setPreferSyncedLyrics(enabled: Boolean)
    suspend fun setLyricsTextScale(scale: Float)

    suspend fun setOnlineArtwork(enabled: Boolean)
    suspend fun setArtworkWifiOnly(enabled: Boolean)
}
