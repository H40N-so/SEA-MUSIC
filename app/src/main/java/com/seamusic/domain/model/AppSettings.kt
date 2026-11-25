package com.seamusic.domain.model

/**
 * The language the app's own interface is shown in. [System] follows whatever
 * the device is set to, the other two pin it regardless of the device.
 */
enum class AppLanguage {
    System,
    English,
    Indonesian,
    ;

    companion object {
        fun fromKey(key: String?): AppLanguage =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: System
    }
}

/** Which palette the app follows. */
enum class ThemePreference {
    System,
    Light,
    Dark,
    Amoled,
    ;

    companion object {
        fun fromKey(key: String?): ThemePreference =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: System
    }
}

/**
 * The accent is stored as a stable key so the colour seeds themselves can stay
 * in the UI layer where they belong.
 */
enum class AccentKey {
    Sea,
    Lagoon,
    Indigo,
    Orchid,
    Coral,
    Amber,
    Moss,
    Slate,
    ;

    companion object {
        fun fromKey(key: String?): AccentKey =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: Sea
    }
}

/** Default repeat behaviour applied whenever a new queue starts. */
enum class RepeatPreference {
    Off,
    All,
    One,
    ;

    companion object {
        fun fromKey(key: String?): RepeatPreference =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: Off
    }
}

/**
 * Every user preference in one immutable snapshot. The defaults are the
 * out-of-the-box behaviour of the app, so a fresh install needs no migration.
 */
data class AppSettings(
    // Language
    val language: AppLanguage = AppLanguage.System,

    // Appearance
    val theme: ThemePreference = ThemePreference.System,
    val dynamicColor: Boolean = false,
    val accent: AccentKey = AccentKey.Sea,
    val tintedPlayer: Boolean = true,
val accentFollowsAlbumArt: Boolean = false,
    // Playback
    val gapless: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val resumeOnHeadset: Boolean = true,
    val defaultShuffle: Boolean = false,
    val defaultRepeat: RepeatPreference = RepeatPreference.Off,
    val dacPreset: DacPreset = DacPreset.Off,
    val dacSimulatorEnabled: Boolean = false,
    val dacOutputRateHz: Int? = null,

    // Library
    val includedFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val minTrackLengthSeconds: Int = 0,
    val showHiddenFolders: Boolean = false,
    val defaultSort: SongSort = SongSort.Title,

    // Lyrics
    val onlineLyrics: Boolean = true,
    val preferSyncedLyrics: Boolean = true,
    val lyricsTextScale: Float = 1f,

    // Artwork
    val onlineArtwork: Boolean = true,
    val artworkWifiOnly: Boolean = false,
)
