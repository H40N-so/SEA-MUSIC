package com.seamusic.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seamusic.R
import com.seamusic.core.util.formatDuration
import com.seamusic.data.local.media.AudioProperties
import com.seamusic.data.local.media.AudioPropertiesReader
import com.seamusic.data.local.media.BitrateResolver
import com.seamusic.data.local.media.audioCodecLabel
import com.seamusic.data.local.media.audioCodecLabelFromMime
import com.seamusic.data.local.media.audioFormatLabel
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.ui.screens.nowplaying.AudioQuality
import com.seamusic.ui.screens.nowplaying.qualityBadge
import org.koin.compose.koinInject
import com.seamusic.ui.theme.SeaSpacing
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Everything the app knows about one track — where it lives, how it is encoded
 * and the tags it was found with — plus an inline editor for the tags so a badly
 * titled file can be corrected and its artwork / lyrics found again.
 */
@Composable
fun SongInfoSheet(song: Song, onDismiss: () -> Unit) {
    val reader = koinInject<AudioPropertiesReader>()
    val bitrateResolver = koinInject<BitrateResolver>()
    val library = koinInject<LibraryRepository>()
    val scope = rememberCoroutineScope()

    val properties by produceState<AudioProperties?>(initialValue = null, song.id) {
        value = reader.read(song.id)
    }
    val resolvedBitrate by produceState<BitrateResolver.Result?>(initialValue = null, song.id, properties) {
        value = bitrateResolver.resolve(
            mediaId = song.id,
            song = song,
            extractorBitrateKbps = properties?.bitrateKbps ?: 0,
            playerDurationMs = song.durationMs.takeIf { it > 0L },
        )
    }
    // Read in the background so the sheet opens immediately; the row appears on
    // its own once the tags have been consulted.
    val genre by produceState<String?>(initialValue = null, song.id) {
        value = reader.readGenre(song.id)
    }

    var editing by remember { mutableStateOf(false) }
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }

    val snackbar = remember { SnackbarHostState() }
    val copiedMessage = stringResource(R.string.song_info_location_copied)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    Box(modifier = Modifier.fillMaxSize()) {
        SeaBottomSheet(onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SeaSpacing.gutter)
                    .padding(bottom = SeaSpacing.xxl),
            ) {
                Text(
                    text = stringResource(R.string.song_info_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(SeaSpacing.lg))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverArt(
                        label = song.album.ifBlank { song.title },
                        modifier = Modifier.size(56.dp),
                        url = rememberAlbumArt(song),
                    )
                    Spacer(Modifier.width(SeaSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.artist.ifBlank { stringResource(R.string.unknown_artist) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.height(SeaSpacing.lg))

                if (editing) {
                    TagEditor(
                        title = title,
                        artist = artist,
                        album = album,
                        onTitleChange = { title = it },
                        onArtistChange = { artist = it },
                        onAlbumChange = { album = it },
                        onCancel = { editing = false },
                        onSave = {
                            scope.launch {
                                library.setMetadata(song.id, title, artist, album)
                                editing = false
                            }
                        },
                    )
                } else {
                    val quality = properties.qualityBadge()
                    QualityCard(
                        quality = quality,
                        bitrate = resolvedBitrate?.let { it.kbps.toString() + " kbps" + if (it.isAverage) stringResource(R.string.song_info_average_suffix) else "" },
                        sampleRate = properties?.sampleRateHz?.takeIf { it > 0 }
                            ?.let(::sampleRateLabel),
                    )

                    Spacer(Modifier.height(SeaSpacing.lg))
                    SectionTitle(stringResource(R.string.song_info_section_details))
                    InfoRow(stringResource(R.string.song_info_field_title), song.title)
                    InfoRow(
                        stringResource(R.string.song_info_field_artist),
                        song.artist.ifBlank { stringResource(R.string.unknown_artist) },
                    )
                    InfoRow(
                        stringResource(R.string.song_info_field_album),
                        song.album.ifBlank { stringResource(R.string.unknown_album) },
                    )
                    genre?.let { InfoRow(stringResource(R.string.song_info_genre), it) }
                    InfoRow(
                        stringResource(R.string.song_info_duration),
                        formatDuration(song.durationMs),
                    )
                    if (song.year > 0) {
                        InfoRow(stringResource(R.string.song_info_year), song.year.toString())
                    }
                    if (song.trackNumber > 0) {
                        InfoRow(
                            stringResource(R.string.song_info_track),
                            song.trackNumber.toString(),
                        )
                    }

                    Spacer(Modifier.height(SeaSpacing.lg))
                    SectionTitle(stringResource(R.string.song_info_section_quality))
                    QualityRows(properties, song, quality, resolvedBitrate)

                    Spacer(Modifier.height(SeaSpacing.lg))
                    SectionTitle(stringResource(R.string.song_info_section_location))
                    LocationBox(path = songFilePath(song)) {
                        copyToClipboard(
                            context = context,
                            label = song.displayName,
                            text = songFilePath(song),
                        )
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch { snackbar.showSnackbar(copiedMessage) }
                    }

                    Spacer(Modifier.height(SeaSpacing.lg))
                    Text(
                        text = stringResource(R.string.song_info_edit_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(SeaSpacing.sm))
                    Button(onClick = { editing = true }) {
                        Text(stringResource(R.string.song_info_edit))
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = SeaSpacing.gutter)
                .padding(bottom = SeaSpacing.lg),
        )
    }
}

/**
 * The headline card under the track header. It reads the same [qualityBadge]
 * mapping as the Now Playing pill so both always agree on the tier.
 */
@Composable
private fun QualityCard(quality: AudioQuality, bitrate: String?, sampleRate: String?) {
    val lightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val container: Color
    val content: Color
    when (quality) {
        AudioQuality.HiRes -> {
            container = Color(0xFFF5C542).copy(alpha = 0.18f)
            content = if (lightSurface) Color(0xFF6A4A00) else Color(0xFFF7D774)
        }

        AudioQuality.Lossless -> {
            container = Color(0xFF5B8DEF).copy(alpha = 0.14f)
            content = MaterialTheme.colorScheme.onSurface
        }

        AudioQuality.Lossy -> {
            container = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            content = MaterialTheme.colorScheme.onSurfaceVariant
        }

        AudioQuality.None -> {
            container = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            content = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }
    val label = when (quality) {
        AudioQuality.HiRes -> stringResource(R.string.song_info_quality_hires)
        AudioQuality.Lossless -> stringResource(R.string.quality_lossless)
        AudioQuality.Lossy -> stringResource(R.string.quality_lossy)
        AudioQuality.None -> stringResource(R.string.song_info_unknown)
    }
    val subtitle = listOfNotNull(bitrate, sampleRate).joinToString(" • ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(container, RoundedCornerShape(14.dp))
            .padding(horizontal = SeaSpacing.lg, vertical = SeaSpacing.md),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = content,
        )
        if (subtitle.isNotEmpty()) {
            Spacer(Modifier.height(SeaSpacing.xxs))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = content.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        modifier = Modifier.padding(bottom = SeaSpacing.xs),
    )
}

@Composable
private fun QualityRows(properties: AudioProperties?, song: Song, quality: AudioQuality, resolvedBitrate: BitrateResolver.Result? = null) {
    val unknown = stringResource(R.string.song_info_unknown)
    val format = audioFormatLabel(song.displayName)
        .ifBlank { properties?.codec.orEmpty() }
        .ifBlank { audioCodecLabel(song.displayName, song.mimeType) }
    if (format.isNotBlank()) {
        InfoRow(stringResource(R.string.song_info_format), format)
    }
    val codec = audioCodecLabelFromMime(song.mimeType)
        .ifBlank { properties?.codec.orEmpty() }
    if (codec.isNotBlank()) {
        InfoRow(stringResource(R.string.song_info_codec), codec)
    }
    resolvedBitrate?.kbps?.takeIf { it > 0 }?.let { kbps ->
        InfoRow(
            stringResource(R.string.song_info_bitrate),
            kbps.toString() + " kbps" + if (resolvedBitrate?.isAverage == true) stringResource(R.string.song_info_average_suffix) else "",
        )
    }
    properties?.sampleRateHz?.takeIf { it > 0 }?.let {
        InfoRow(stringResource(R.string.song_info_sample_rate), sampleRateLabel(it))
    }
    // Bit depth only means something for a lossless stream; a lossy encode has
    // none to report, so the row is dropped instead of printing a fake value.
    when {
        quality == AudioQuality.Lossy || quality == AudioQuality.None -> Unit
        properties != null && properties.bitsPerSample > 0 ->
            InfoRow(
                stringResource(R.string.song_info_bit_depth),
                "${properties.bitsPerSample}-bit",
            )

        else -> InfoRow(stringResource(R.string.song_info_bit_depth), unknown)
    }
    properties?.channels?.takeIf { it > 0 }?.let {
        InfoRow(stringResource(R.string.song_info_channels), channelLabel(it))
    }
    if (song.sizeBytes > 0) {
        InfoRow(stringResource(R.string.song_info_size), formatSize(song.sizeBytes))
    }
}

@Composable
private fun LocationBox(path: String, onCopy: () -> Unit) {
    Text(
        text = path,
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                RoundedCornerShape(10.dp),
            )
            .combinedClickable(onClick = onCopy, onLongClick = onCopy)
            .padding(horizontal = SeaSpacing.md, vertical = SeaSpacing.sm),
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = SeaSpacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(SeaSpacing.lg))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun TagEditor(
    title: String,
    artist: String,
    album: String,
    onTitleChange: (String) -> Unit,
    onArtistChange: (String) -> Unit,
    onAlbumChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    OutlinedTextField(
        value = title,
        onValueChange = onTitleChange,
        label = { Text(stringResource(R.string.song_info_field_title)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(SeaSpacing.sm))
    OutlinedTextField(
        value = artist,
        onValueChange = onArtistChange,
        label = { Text(stringResource(R.string.song_info_field_artist)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(SeaSpacing.sm))
    OutlinedTextField(
        value = album,
        onValueChange = onAlbumChange,
        label = { Text(stringResource(R.string.song_info_field_album)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(SeaSpacing.lg))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        Spacer(Modifier.width(SeaSpacing.sm))
        Button(onClick = onSave) { Text(stringResource(R.string.action_save)) }
    }
}

private fun sampleRateLabel(hz: Int): String {
    val khz = hz / 1_000.0
    val rounded = kotlin.math.round(khz * 10) / 10
    val text = if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    return "$text kHz"
}

@Composable
private fun channelLabel(count: Int): String = when (count) {
    1 -> stringResource(R.string.song_info_channels_mono)
    2 -> stringResource(R.string.song_info_channels_stereo)
    else -> stringResource(R.string.song_info_channels_n, count)
}

/** "83,93 MB" in the Indonesian locale, "83.93 MB" elsewhere. */
private fun formatSize(bytes: Long): String = when {
    bytes <= 0L -> "—"
    bytes >= 1L shl 30 -> String.format(Locale.getDefault(), "%.2f GB", bytes.toDouble() / (1L shl 30))
    bytes >= 1L shl 20 -> String.format(Locale.getDefault(), "%.2f MB", bytes.toDouble() / (1L shl 20))
    bytes >= 1L shl 10 -> String.format(Locale.getDefault(), "%.0f KB", bytes.toDouble() / (1L shl 10))
    else -> "$bytes B"
}

/**
 * The absolute path shown in the location box. MediaStore hands back a relative
 * folder on Android 10+ and an absolute path before that; both are turned into
 * a full path so the copied text is useful straight from a file manager.
 */
private fun songFilePath(song: Song): String {
    val relative = song.relativePath.trim()
    if (relative.startsWith("/")) {
        return when {
            relative.endsWith("/") -> relative + song.displayName
            relative.endsWith(song.displayName) -> relative
            else -> "$relative/${song.displayName}"
        }
    }
    val directory = relative.trim('/')
    return if (directory.isEmpty()) {
        PRIMARY_STORAGE + song.displayName
    } else {
        PRIMARY_STORAGE + directory + "/" + song.displayName
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private const val PRIMARY_STORAGE = "/storage/emulated/0/"
