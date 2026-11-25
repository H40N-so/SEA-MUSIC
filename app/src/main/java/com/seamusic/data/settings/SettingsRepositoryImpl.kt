package com.seamusic.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.seamusic.domain.model.AccentKey
import com.seamusic.domain.model.AppLanguage
import com.seamusic.domain.model.AppSettings
import com.seamusic.domain.model.DacPreset
import com.seamusic.domain.model.RepeatPreference
import com.seamusic.domain.model.SongSort
import com.seamusic.domain.model.ThemePreference
import com.seamusic.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * Preferences persisted with DataStore. Enums are stored by name so adding or
 * removing a value never corrupts existing preferences: an unknown name simply
 * falls back to the default through the `fromKey` helpers.
 */
class SettingsRepositoryImpl(private val context: Context) : SettingsRepository {

    override val settings: Flow<AppSettings> = context.settingsDataStore.data.map(::toSettings)

    override suspend fun current(): AppSettings = toSettings(context.settingsDataStore.data.first())

    override suspend fun setLanguage(value: AppLanguage) = put(Keys.LANGUAGE, value.name)
    override suspend fun setTheme(value: ThemePreference) = put(Keys.THEME, value.name)
    override suspend fun setDynamicColor(enabled: Boolean) = put(Keys.DYNAMIC_COLOR, enabled)
    override suspend fun setAccent(value: AccentKey) = put(Keys.ACCENT, value.name)
    override suspend fun setTintedPlayer(enabled: Boolean) = put(Keys.TINTED_PLAYER, enabled)
override suspend fun setAccentFollowsAlbumArt(enabled: Boolean) = put(Keys.ACCENT_FOLLOWS_ALBUM_ART, enabled)
    override suspend fun setGapless(enabled: Boolean) = put(Keys.GAPLESS, enabled)
    override suspend fun setCrossfadeSeconds(seconds: Int) =
        put(Keys.CROSSFADE_SECONDS, seconds.coerceIn(0, MAX_CROSSFADE_SECONDS))
    override suspend fun setResumeOnHeadset(enabled: Boolean) = put(Keys.RESUME_ON_HEADSET, enabled)
    override suspend fun setDefaultShuffle(enabled: Boolean) = put(Keys.DEFAULT_SHUFFLE, enabled)
    override suspend fun setDefaultRepeat(value: RepeatPreference) =
        put(Keys.DEFAULT_REPEAT, value.name)
    override suspend fun setDacPreset(value: DacPreset) = put(Keys.DAC_PRESET, value.name)
    override suspend fun setDacSimulatorEnabled(enabled: Boolean) =
        put(Keys.DAC_SIMULATOR_ENABLED, enabled)
    override suspend fun setDacOutputRateHz(hz: Int?) {
        if (hz == null) {
            context.settingsDataStore.edit { it.remove(Keys.DAC_OUTPUT_RATE_HZ) }
        } else {
            put(Keys.DAC_OUTPUT_RATE_HZ, hz)
        }
    }

    override suspend fun setIncludedFolders(folders: Set<String>) =
        put(Keys.INCLUDED_FOLDERS, folders)
    override suspend fun setExcludedFolders(folders: Set<String>) =
        put(Keys.EXCLUDED_FOLDERS, folders)
    override suspend fun setMinTrackLengthSeconds(seconds: Int) =
        put(Keys.MIN_TRACK_SECONDS, seconds.coerceIn(0, MAX_MIN_TRACK_SECONDS))
    override suspend fun setShowHiddenFolders(enabled: Boolean) = put(Keys.SHOW_HIDDEN, enabled)
    override suspend fun setDefaultSort(value: SongSort) = put(Keys.DEFAULT_SORT, value.name)

    override suspend fun setOnlineLyrics(enabled: Boolean) = put(Keys.ONLINE_LYRICS, enabled)
    override suspend fun setPreferSyncedLyrics(enabled: Boolean) = put(Keys.PREFER_SYNCED, enabled)
    override suspend fun setLyricsTextScale(scale: Float) =
        put(Keys.LYRICS_TEXT_SCALE, scale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE))

    override suspend fun setOnlineArtwork(enabled: Boolean) = put(Keys.ONLINE_ARTWORK, enabled)
    override suspend fun setArtworkWifiOnly(enabled: Boolean) = put(Keys.ARTWORK_WIFI_ONLY, enabled)

    private suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        context.settingsDataStore.edit { it[key] = value }
    }

    private fun toSettings(prefs: Preferences): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            language = AppLanguage.fromKey(prefs[Keys.LANGUAGE]),
            theme = ThemePreference.fromKey(prefs[Keys.THEME]),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: defaults.dynamicColor,
            accent = AccentKey.fromKey(prefs[Keys.ACCENT]),
            tintedPlayer = prefs[Keys.TINTED_PLAYER] ?: defaults.tintedPlayer,
accentFollowsAlbumArt = prefs[Keys.ACCENT_FOLLOWS_ALBUM_ART] ?: defaults.accentFollowsAlbumArt,            gapless = prefs[Keys.GAPLESS] ?: defaults.gapless,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: defaults.crossfadeSeconds,
            resumeOnHeadset = prefs[Keys.RESUME_ON_HEADSET] ?: defaults.resumeOnHeadset,
            defaultShuffle = prefs[Keys.DEFAULT_SHUFFLE] ?: defaults.defaultShuffle,
            defaultRepeat = RepeatPreference.fromKey(prefs[Keys.DEFAULT_REPEAT]),
            dacPreset = DacPreset.fromKey(prefs[Keys.DAC_PRESET]),
            dacSimulatorEnabled = prefs[Keys.DAC_SIMULATOR_ENABLED] ?: defaults.dacSimulatorEnabled,
            dacOutputRateHz = prefs[Keys.DAC_OUTPUT_RATE_HZ],
            includedFolders = prefs[Keys.INCLUDED_FOLDERS] ?: defaults.includedFolders,
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: defaults.excludedFolders,
            minTrackLengthSeconds = prefs[Keys.MIN_TRACK_SECONDS] ?: defaults.minTrackLengthSeconds,
            showHiddenFolders = prefs[Keys.SHOW_HIDDEN] ?: defaults.showHiddenFolders,
            defaultSort = SongSort.fromKey(prefs[Keys.DEFAULT_SORT]),
            onlineLyrics = prefs[Keys.ONLINE_LYRICS] ?: defaults.onlineLyrics,
            preferSyncedLyrics = prefs[Keys.PREFER_SYNCED] ?: defaults.preferSyncedLyrics,
            lyricsTextScale = prefs[Keys.LYRICS_TEXT_SCALE] ?: defaults.lyricsTextScale,
            onlineArtwork = prefs[Keys.ONLINE_ARTWORK] ?: defaults.onlineArtwork,
            artworkWifiOnly = prefs[Keys.ARTWORK_WIFI_ONLY] ?: defaults.artworkWifiOnly,
        )
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ACCENT = stringPreferencesKey("accent")
        val TINTED_PLAYER = booleanPreferencesKey("tinted_player")
val ACCENT_FOLLOWS_ALBUM_ART = booleanPreferencesKey("accent_follows_album_art")
        val GAPLESS = booleanPreferencesKey("gapless")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val RESUME_ON_HEADSET = booleanPreferencesKey("resume_on_headset")
        val DEFAULT_SHUFFLE = booleanPreferencesKey("default_shuffle")
        val DEFAULT_REPEAT = stringPreferencesKey("default_repeat")
        val DAC_PRESET = stringPreferencesKey("dac_preset")
        val DAC_SIMULATOR_ENABLED = booleanPreferencesKey("dac_simulator_enabled")
        val DAC_OUTPUT_RATE_HZ = intPreferencesKey("dac_output_rate_hz")

        val INCLUDED_FOLDERS = stringSetPreferencesKey("included_folders")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val MIN_TRACK_SECONDS = intPreferencesKey("min_track_seconds")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden_folders")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")

        val ONLINE_LYRICS = booleanPreferencesKey("online_lyrics")
        val PREFER_SYNCED = booleanPreferencesKey("prefer_synced_lyrics")
        val LYRICS_TEXT_SCALE = floatPreferencesKey("lyrics_text_scale")

        val ONLINE_ARTWORK = booleanPreferencesKey("online_artwork")
        val ARTWORK_WIFI_ONLY = booleanPreferencesKey("artwork_wifi_only")
    }

    companion object {
        const val MAX_CROSSFADE_SECONDS = 12
        const val MAX_MIN_TRACK_SECONDS = 300
        const val MIN_TEXT_SCALE = 0.8f
        const val MAX_TEXT_SCALE = 1.6f
    }
}
