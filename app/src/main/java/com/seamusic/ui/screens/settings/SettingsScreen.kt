package com.seamusic.ui.screens.settings

import android.content.Context
import android.os.Build
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.BuildConfig
import com.seamusic.R
import com.seamusic.domain.model.AccentKey
import com.seamusic.domain.model.AppLanguage
import com.seamusic.domain.model.RepeatPreference
import com.seamusic.domain.model.SongSort
import com.seamusic.domain.model.ThemePreference
import com.seamusic.ui.components.BackButton
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.theme.AccentOption
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import com.seamusic.ui.theme.toAccentOption
import com.seamusic.ui.theme.toKey
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/**
 * Every preference in one place. Each row writes straight to DataStore, so the
 * change lands everywhere in the app immediately — there is nothing to "apply".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }

    var showLanguage by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }
    var showRepeat by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var showMinLength by remember { mutableStateOf(false) }
    var showFolders by remember { mutableStateOf(false) }
    var showMusicFolders by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showClearRecapDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(viewModel::exportPlaylists) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::importPlaylists) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> uri?.let { picked -> treeFolderPath(picked)?.let(viewModel::addIncludedFolder) } }

    LaunchedEventCollector(viewModel) { event ->
        val message = context.settingsEventMessage(event)
        snackbarHost.showSnackbar(message)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SeaTopAppBar(
                title = stringResource(R.string.title_settings),
                navigationIcon = { BackButton(onClick = onBack) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = SeaSpacing.xxxl + LocalBottomOverlayPadding.current),
        ) {
            item(key = "general") {
                SettingsGroup(title = stringResource(R.string.settings_general)) {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_language),
                        trailing = stringResource(settings.language.labelRes()),
                        onClick = { showLanguage = true },
                    )
                }
            }

            item(key = "appearance") {
                SettingsGroup(title = stringResource(R.string.settings_appearance)) {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_theme),
                        subtitle = stringResource(R.string.settings_theme_subtitle),
                        trailing = stringResource(settings.theme.labelRes()),
                        onClick = { showTheme = true },
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                        checked = settings.dynamicColor,
                        onCheckedChange = viewModel::setDynamicColor,
                    )
                    AccentRow(
                        selected = settings.accent,
                        enabled = !settings.dynamicColor,
                        onSelect = viewModel::setAccent,
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_tinted_player),
                        subtitle = stringResource(R.string.settings_tinted_player_subtitle),
                        checked = settings.tintedPlayer,
                        onCheckedChange = viewModel::setTintedPlayer,
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_accent_follows_album_art),
                        subtitle = stringResource(R.string.settings_accent_follows_album_art_subtitle),
                        checked = settings.accentFollowsAlbumArt,
                        onCheckedChange = viewModel::setAccentFollowsAlbumArt,
                        enabled = settings.tintedPlayer,
                    )                }
            }

            item(key = "playback") {
                SettingsGroup(title = stringResource(R.string.settings_playback)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_gapless),
                        subtitle = stringResource(R.string.settings_gapless_subtitle),
                        checked = settings.gapless,
                        onCheckedChange = viewModel::setGapless,
                    )
                    SettingsSliderRow(
                        title = stringResource(R.string.settings_crossfade),
                        subtitle = stringResource(R.string.settings_crossfade_subtitle),
                        valueLabel = if (settings.crossfadeSeconds == 0) {
                            stringResource(R.string.settings_crossfade_off)
                        } else {
                            stringResource(R.string.settings_seconds, settings.crossfadeSeconds)
                        },
                        value = settings.crossfadeSeconds.toFloat(),
                        valueRange = 0f..12f,
                        steps = 11,
                        onValueChange = { viewModel.setCrossfadeSeconds(it.toInt()) },
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_resume_headset),
                        subtitle = stringResource(R.string.settings_resume_headset_subtitle),
                        checked = settings.resumeOnHeadset,
                        onCheckedChange = viewModel::setResumeOnHeadset,
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_default_shuffle),
                        subtitle = stringResource(R.string.settings_default_shuffle_subtitle),
                        checked = settings.defaultShuffle,
                        onCheckedChange = viewModel::setDefaultShuffle,
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_default_repeat),
                        trailing = stringResource(settings.defaultRepeat.labelRes()),
                        onClick = { showRepeat = true },
                    )
                }
            }

            item(key = "library") {
                SettingsGroup(title = stringResource(R.string.settings_library)) {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_music_folders),
                        subtitle = if (settings.includedFolders.isEmpty()) {
                            stringResource(R.string.settings_music_folders_all)
                        } else {
                            stringResource(
                                R.string.settings_music_folders_count,
                                settings.includedFolders.size,
                            )
                        },
                        onClick = { showMusicFolders = true },
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_folders),
                        subtitle = if (settings.excludedFolders.isEmpty()) {
                            stringResource(R.string.settings_folders_all)
                        } else {
                            stringResource(
                                R.string.settings_folders_excluded,
                                settings.excludedFolders.size,
                            )
                        },
                        onClick = { showFolders = true },
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_min_length),
                        subtitle = stringResource(R.string.settings_min_length_subtitle),
                        trailing = context.minLengthLabel(settings.minTrackLengthSeconds),
                        onClick = { showMinLength = true },
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_hidden_folders),
                        subtitle = stringResource(R.string.settings_hidden_folders_subtitle),
                        checked = settings.showHiddenFolders,
                        onCheckedChange = viewModel::setShowHiddenFolders,
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_default_sort),
                        trailing = stringResource(settings.defaultSort.labelRes()),
                        onClick = { showSort = true },
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_rescan),
                        subtitle = stringResource(R.string.settings_rescan_subtitle),
                        onClick = viewModel::rescan,
                    )
                }
            }

            item(key = "lyrics") {
                SettingsGroup(title = stringResource(R.string.settings_lyrics)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_online_lyrics),
                        subtitle = stringResource(R.string.settings_online_lyrics_subtitle),
                        checked = settings.onlineLyrics,
                        onCheckedChange = viewModel::setOnlineLyrics,
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_prefer_synced),
                        subtitle = stringResource(R.string.settings_prefer_synced_subtitle),
                        checked = settings.preferSyncedLyrics,
                        onCheckedChange = viewModel::setPreferSyncedLyrics,
                    )
                    SettingsSliderRow(
                        title = stringResource(R.string.settings_lyrics_text_size),
                        valueLabel = "${(settings.lyricsTextScale * 100).toInt()}%",
                        value = settings.lyricsTextScale,
                        valueRange = 0.8f..1.6f,
                        steps = 7,
                        onValueChange = viewModel::setLyricsTextScale,
                    )
                }
            }

            item(key = "artwork") {
                SettingsGroup(title = stringResource(R.string.settings_artwork)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_online_artwork),
                        subtitle = stringResource(R.string.settings_online_artwork_subtitle),
                        checked = settings.onlineArtwork,
                        onCheckedChange = viewModel::setOnlineArtwork,
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_wifi_only),
                        subtitle = stringResource(R.string.settings_wifi_only_subtitle),
                        checked = settings.artworkWifiOnly,
                        onCheckedChange = viewModel::setArtworkWifiOnly,
                    )
                }
            }

            item(key = "storage") {
                SettingsGroup(title = stringResource(R.string.settings_storage)) {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_export),
                        subtitle = stringResource(R.string.settings_export_subtitle),
                        onClick = {
                            exportLauncher.launch(
                                context.getString(R.string.settings_export_filename),
                            )
                        },
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_import),
                        subtitle = stringResource(R.string.settings_import_subtitle),
                        onClick = { importLauncher.launch(arrayOf("application/json")) },
                    )
                }
            }

            item(key = "data") {
                SettingsGroup(title = stringResource(R.string.settings_data)) {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_clear_recap),
                        subtitle = stringResource(R.string.settings_clear_recap_subtitle),
                        onClick = { showClearRecapDialog = true },
                    )
                }
            }

            item(key = "about") {
                SettingsGroup(title = stringResource(R.string.settings_about)) {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_version),
                        trailing = BuildConfig.VERSION_NAME,
                    )
                    SettingsActionRow(
                        title = stringResource(R.string.settings_licenses),
                        subtitle = stringResource(R.string.settings_licenses_subtitle),
                        onClick = { showLicenses = true },
                    )
                    Text(
                        text = stringResource(R.string.settings_about_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            horizontal = SeaSpacing.gutter,
                            vertical = SeaSpacing.md,
                        ),
                    )
                }
            }
        }
    }

    if (showLanguage) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_language),
            options = AppLanguage.entries.map { context.getString(it.labelRes()) },
            selectedIndex = AppLanguage.entries.indexOf(settings.language),
            onSelect = { index ->
                viewModel.setLanguage(AppLanguage.entries[index])
                showLanguage = false
            },
            onDismiss = { showLanguage = false },
        )
    }

    if (showTheme) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemePreference.entries.map { context.getString(it.labelRes()) },
            selectedIndex = ThemePreference.entries.indexOf(settings.theme),
            onSelect = { index ->
                viewModel.setTheme(ThemePreference.entries[index])
                showTheme = false
            },
            onDismiss = { showTheme = false },
        )
    }

    if (showRepeat) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_default_repeat),
            options = RepeatPreference.entries.map { context.getString(it.labelRes()) },
            selectedIndex = RepeatPreference.entries.indexOf(settings.defaultRepeat),
            onSelect = { index ->
                viewModel.setDefaultRepeat(RepeatPreference.entries[index])
                showRepeat = false
            },
            onDismiss = { showRepeat = false },
        )
    }

    if (showSort) {
        SingleChoiceDialog(
            title = stringResource(R.string.settings_default_sort),
            options = SongSort.entries.map { context.getString(it.labelRes()) },
            selectedIndex = SongSort.entries.indexOf(settings.defaultSort),
            onSelect = { index ->
                viewModel.setDefaultSort(SongSort.entries[index])
                showSort = false
            },
            onDismiss = { showSort = false },
        )
    }

    if (showMinLength) {
        val options = MIN_LENGTH_OPTIONS
        val labels = options.map { seconds -> context.minLengthLabel(seconds) }
        SingleChoiceDialog(
            title = stringResource(R.string.settings_min_length),
            options = labels,
            selectedIndex = options.indexOf(settings.minTrackLengthSeconds).coerceAtLeast(0),
            onSelect = { index ->
                viewModel.setMinTrackLengthSeconds(options[index])
                showMinLength = false
            },
            onDismiss = { showMinLength = false },
        )
    }

    if (showFolders) {
        MultiChoiceDialog(
            title = stringResource(R.string.settings_folders),
            options = folders,
            selected = settings.excludedFolders,
            onConfirm = { selected ->
                viewModel.setExcludedFolders(selected)
                showFolders = false
            },
            onDismiss = { showFolders = false },
        )
    }

    if (showMusicFolders) {
        IncludedFoldersDialog(
            folders = settings.includedFolders.sorted(),
            onAdd = { folderPickerLauncher.launch(null) },
            onRemove = viewModel::removeIncludedFolder,
            onDismiss = { showMusicFolders = false },
        )
    }

    if (showLicenses) {
        LicensesDialog(onDismiss = { showLicenses = false })
    }

    if (showClearRecapDialog) {
        AlertDialog(
            onDismissRequest = { showClearRecapDialog = false },
            title = { Text(stringResource(R.string.settings_clear_recap_confirm_title)) },
            text = { Text(stringResource(R.string.settings_clear_recap_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearRecapDialog = false
                        viewModel.clearRecapHistory()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearRecapDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

/**
 * Turns a folder chosen in the system picker into the relative path MediaStore
 * reports, so it can be stored as a Library filter. Null means the storage root
 * was picked, which is the same as "all folders".
 */
private fun treeFolderPath(uri: Uri): String? = runCatching {
    DocumentsContract.getTreeDocumentId(uri)
        .substringAfter(':', "")
        .trim('/')
        .ifBlank { null }
}.getOrNull()

/** A horizontally scrolling row of accent swatches. */
@Composable
private fun AccentRow(
    selected: AccentKey,
    enabled: Boolean,
    onSelect: (AccentKey) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = SeaSpacing.sm)) {
        Text(
            text = stringResource(R.string.settings_accent),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = SeaSpacing.gutter),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(SeaSpacing.md),
        ) {
            AccentOption.entries.forEach { option ->
                AccentSwatch(
                    color = option.seed,
                    selected = option.toKey() == selected,
                    enabled = enabled,
                    contentDescription = option.label,
                    onClick = { onSelect(option.toKey()) },
                )
            }
        }
    }
}

@Composable
private fun AccentSwatch(
    color: Color,
    selected: Boolean,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val ring = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (enabled) color else color.copy(alpha = 0.4f))
            .border(width = if (selected) 2.dp else 1.dp, color = ring, shape = CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = contentDescription,
                tint = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_licenses)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.settings_licenses_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LICENSES.forEach { entry ->
                    Column(modifier = Modifier.padding(top = SeaSpacing.md)) {
                        Text(text = entry.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = stringResource(entry.descriptionRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = entry.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}

@Composable
private fun LaunchedEventCollector(
    viewModel: SettingsViewModel,
    onEvent: suspend (SettingsEvent) -> Unit,
) {
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.events.collect { onEvent(it) }
    }
}

private fun Context.minLengthLabel(seconds: Int): String = when {
    seconds <= 0 -> getString(R.string.settings_min_length_off)
    seconds < 60 -> getString(R.string.settings_seconds, seconds)
    else -> getString(R.string.settings_minutes, seconds / 60)
}

private fun Context.settingsEventMessage(event: SettingsEvent): String = when (event) {
    is SettingsEvent.Exported -> getString(R.string.settings_export_done, event.playlists)
    is SettingsEvent.Imported ->
        getString(R.string.settings_import_done, event.playlists, event.tracks)
    SettingsEvent.Failed -> getString(R.string.settings_action_failed)
    SettingsEvent.RescanStarted -> getString(R.string.settings_rescan_started)
    SettingsEvent.RecapCleared -> getString(R.string.settings_clear_recap_done)
}

private fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.System -> R.string.language_system
    AppLanguage.English -> R.string.language_english
    AppLanguage.Indonesian -> R.string.language_indonesian
}

private fun ThemePreference.labelRes(): Int = when (this) {
    ThemePreference.System -> R.string.theme_system
    ThemePreference.Light -> R.string.theme_light
    ThemePreference.Dark -> R.string.theme_dark
    ThemePreference.Amoled -> R.string.theme_amoled
}

private fun RepeatPreference.labelRes(): Int = when (this) {
    RepeatPreference.Off -> R.string.repeat_off
    RepeatPreference.All -> R.string.repeat_all
    RepeatPreference.One -> R.string.repeat_one
}

private fun SongSort.labelRes(): Int = when (this) {
    SongSort.Title -> R.string.sort_title
    SongSort.Artist -> R.string.sort_artist
    SongSort.Album -> R.string.sort_album
    SongSort.DateAdded -> R.string.sort_date_added
    SongSort.Duration -> R.string.sort_duration
}

private val MIN_LENGTH_OPTIONS = listOf(0, 30, 60, 90, 120, 180, 300)

private data class License(val name: String, val descriptionRes: Int, val url: String)

private val LICENSES = listOf(
    License(
        name = "LRCLIB",
        descriptionRes = R.string.license_lrclib,
        url = "https://lrclib.net",
    ),
    License(
        name = "iTunes Search API",
        descriptionRes = R.string.license_itunes,
        url = "https://performance-partners.apple.com/search-api",
    ),
    License(
        name = "Deezer API",
        descriptionRes = R.string.license_deezer,
        url = "https://developers.deezer.com/api",
    ),
    License(
        name = "Inter & Manrope",
        descriptionRes = R.string.license_fonts,
        url = "https://fonts.google.com",
    ),
)
