package com.seamusic.ui.screens.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import com.seamusic.R
import com.seamusic.data.local.media.AudioProperties
import com.seamusic.data.local.media.BitrateResolver
import com.seamusic.data.local.media.audioCodecLabel
import com.seamusic.domain.model.DacPreset
import com.seamusic.domain.model.Song
import com.seamusic.playback.AudioPathInfo
import com.seamusic.playback.EqualizerState
import com.seamusic.playback.OutputKind
import com.seamusic.ui.components.SeaBottomSheet
import org.koin.compose.koinInject
import com.seamusic.ui.theme.SeaSpacing

/**
 * The signal path from the file on disk to the speaker, as a vertical timeline.
 *
 * Everything shown is what the system actually reported through the analytics
 * listener and the audio-device list; anything the app cannot verify (the USB
 * DAC's internal rate, Bluetooth codec) is labelled as an estimate rather than
 * guessed. The screen is strictly read-only.
 */
@Composable
fun AudioPathSheet(
    info: AudioPathInfo,
    song: Song?,
    properties: AudioProperties?,
    durationMs: Long = 0L,
    equalizer: EqualizerState,
    dacPreset: DacPreset,
    dacEnabled: Boolean,
    dacConnected: Boolean,
    crossfadeSeconds: Int,
    onDismiss: () -> Unit,
) {
    val unknown = stringResource(R.string.audio_path_unknown)
    val resolver = koinInject<BitrateResolver>()
    val resolvedBitrate by produceState<BitrateResolver.Result?>(initialValue = null, song?.id, properties, info, durationMs) {
        value = resolver.resolve(
            mediaId = song?.id,
            song = song,
            formatAverageBitrateKbps = info.source?.averageBitrateKbps,
            formatBitrateKbps = info.source?.bitrateKbps,
            formatPeakBitrateKbps = info.source?.peakBitrateKbps,
            extractorBitrateKbps = properties?.bitrateKbps ?: 0,
            playerDurationMs = durationMs.takeIf { it > 0L },
        )
    }

    SeaBottomSheet(onDismiss = onDismiss, fillHeightFraction = 0.9f) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SeaSpacing.gutter)
                .padding(bottom = SeaSpacing.xxl),
        ) {
            Text(
                text = stringResource(R.string.audio_path_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(SeaSpacing.lg))

            if (!info.hasAudioTrack && info.source == null) {
                Text(
                    text = stringResource(R.string.audio_path_not_playing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(SeaSpacing.lg))
            }

            val sourceRate = info.source?.sampleRateHz ?: properties?.sampleRateHz
            val sourceBits = info.source?.bitsPerSample ?: properties?.bitsPerSample
            val sourceChannels = info.source?.channelCount ?: properties?.channels
            val sourceBitrate = resolvedBitrate?.kbps
            val sourceBitrateAverage = resolvedBitrate?.isAverage == true
            val codec = properties?.codec?.takeIf { it.isNotBlank() }
                ?: song?.let { audioCodecLabel(it.displayName, it.mimeType) }?.takeIf { it.isNotBlank() }

            val outBits = bitsOf(info.output?.encoding)
            val outFormat = formatOf(info.output?.encoding)
            val device = info.device
            val kind = device?.kind
            val isUsb = kind == OutputKind.Usb
            val isBluetooth = kind == OutputKind.Bluetooth
            val nativeRate = info.nativeSampleRateHz
            val sendRate = info.output?.sampleRateHz

            val resampling = !isUsb && !isBluetooth &&
                sendRate != null && nativeRate != null && sendRate != nativeRate
            val bitReduced = sourceBits != null && outBits != null && outBits < sourceBits

            val appResampling = sourceRate != null && sendRate != null && sendRate != sourceRate
            val dspActive = crossfadeSeconds > 0 ||
                (dacEnabled && dacConnected && dacPreset != DacPreset.Off) ||
                appResampling

            val sections = buildList<@Composable () -> Unit> {
                add {
                    PathSection(
                        icon = Icons.Rounded.MusicNote,
                        title = stringResource(R.string.audio_path_source),
                        isLast = false,
                    ) {
                        PathRow(stringResource(R.string.audio_path_file), song?.displayName ?: unknown)
                        song?.relativePath?.trim('/')?.takeIf { it.isNotBlank() }?.let {
                            PathRow(stringResource(R.string.audio_path_folder), it)
                        }
                        PathRow(
                            stringResource(R.string.audio_path_format),
                            codec ?: unknown,
                        )
                        PathRow(
                            stringResource(R.string.audio_path_sample_rate),
                            sourceRate?.let(::hzLabel) ?: unknown,
                        )
                        PathRow(
                            stringResource(R.string.audio_path_bit),
                            sourceBits?.let { "$it-bit" } ?: unknown,
                        )
                        PathRow(
                            stringResource(R.string.audio_path_channels),
                            sourceChannels?.let(::channelsLabel) ?: unknown,
                        )
                        PathRow(
                            stringResource(R.string.song_info_bitrate),
                            sourceBitrate?.takeIf { it > 0 }?.let { value ->
                                value.toString() + " kbps" + if (sourceBitrateAverage) stringResource(R.string.song_info_average_suffix) else ""
                            } ?: unknown,
                        )
                    }
                }

                add {
                    PathSection(
                        icon = Icons.Rounded.Memory,
                        title = stringResource(R.string.audio_path_engine),
                        isLast = false,
                    ) {
                        PathRow(
                            stringResource(R.string.audio_path_player),
                            stringResource(R.string.audio_path_engine_player),
                        )
                        PathRow(
                            stringResource(R.string.audio_path_decoder),
                            info.decoderName ?: unknown,
                        )
                        PathRow(
                            stringResource(R.string.audio_path_float_output),
                            stringResource(R.string.audio_path_enabled),
                        )
                        if (info.hasAudioTrack) {
                            PathRow(
                                stringResource(R.string.audio_path_offload),
                                stringResource(
                                    if (info.offload) R.string.audio_path_enabled
                                    else R.string.audio_path_disabled,
                                ),
                            )
                        }
                    }
                }

                if (equalizer.supported) {
                    add {
                        PathSection(
                            icon = Icons.Rounded.Equalizer,
                            title = stringResource(R.string.audio_path_eq),
                            isLast = false,
                        ) {
                            Text(
                                text = if (equalizer.enabled) {
                                    stringResource(R.string.audio_path_eq_active)
                                } else {
                                    stringResource(R.string.audio_path_disabled)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                add {
                    PathSection(
                        icon = Icons.Rounded.Tune,
                        title = stringResource(R.string.audio_path_dsp),
                        isLast = false,
                    ) {
                        if (!dspActive) {
                            Text(
                                text = stringResource(R.string.audio_path_none_active),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (dacEnabled && dacConnected) {
                            val preset = if (dacPreset == DacPreset.Off) {
                                stringResource(R.string.audio_path_disabled)
                            } else {
                                stringResource(R.string.audio_path_enabled) + " · " +
                                    stringResource(presetLabel(dacPreset))
                            }
                            PathRow(stringResource(R.string.audio_path_dac_sim), preset)
                        }
                        // Real resampling the app performed: the track arrives at
                        // one rate and the sink opens AudioTrack at another.
                        if (sourceRate != null && sendRate != null && sendRate != sourceRate) {
                            PathRow(
                                stringResource(R.string.audio_path_rate_label),
                                stringResource(
                                    R.string.audio_path_resample_summary,
                                    hzLabel(sourceRate),
                                    hzLabel(sendRate),
                                ),
                                badge = stringResource(R.string.audio_path_verified),
                            )
                        }
                        if (crossfadeSeconds > 0) {
                            PathRow(
                                stringResource(R.string.audio_path_crossfade),
                                stringResource(R.string.audio_path_enabled) +
                                    " · ${crossfadeSeconds}s",
                            )
                        }
                    }
                }

                add {
                    PathSection(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.audio_path_mixer),
                        isLast = false,
                    ) {
                        PathRow(
                            stringResource(R.string.audio_path_sample_rate),
                            sendRate?.let(::hzLabel) ?: unknown,
                        )
                        if (!isUsb && nativeRate != null) {
                            PathRow(
                                stringResource(R.string.audio_path_native_rate),
                                nativeRate.let(::hzLabel),
                                badge = stringResource(R.string.audio_path_verified),
                            )
                        }
                        if (resampling) {
                            PathWarning(
                                stringResource(
                                    R.string.audio_resample_warning,
                                    sendRate?.let(::hzLabel).orEmpty(),
                                    nativeRate?.let(::hzLabel).orEmpty(),
                                ),
                            )
                            PathRow(
                                stringResource(R.string.audio_path_native_rate),
                                nativeRate?.let(::hzLabel) ?: unknown,
                            )
                        }
                        if (isUsb) {
                            val rates = device?.supportedSampleRates.orEmpty().distinct().sorted()
                            PathRow(
                                label = stringResource(R.string.audio_path_usb_rates),
                                value = if (rates.isEmpty()) {
                                    stringResource(R.string.audio_path_usb_rates_empty)
                                } else {
                                    rates.map(::rateNumber).joinToString(" · ") + " kHz"
                                },
                                badge = stringResource(R.string.audio_path_estimate),
                                stacked = true,
                            )
                            if (rates.isNotEmpty() && sendRate != null) {                                if (sendRate in rates) {
                                    PathNote(stringResource(R.string.audio_path_usb_no_resample))
                                } else {
                                    PathWarning(stringResource(R.string.audio_path_usb_resample_warning))
                                }
                            }
                        }
                        if (isBluetooth) {
                            PathNote(stringResource(R.string.audio_path_bluetooth_note))
                        }
                    }
                }

                add {
                    PathSection(
                        icon = if (kind == OutputKind.Usb || kind == OutputKind.Wired) {
                            Icons.Rounded.Headphones
                        } else {
                            Icons.Rounded.Speaker
                        },
                        title = stringResource(R.string.audio_path_output),
                        isLast = true,
                    ) {
                        PathRow(
                            stringResource(R.string.audio_path_device),
                            device?.name ?: unknown,
                        )
                        PathRow(
                            stringResource(R.string.audio_path_device_type),
                            stringResource(kindLabel(kind)),
                        )
                        PathRow(
                            stringResource(R.string.audio_path_sample_rate),
                            sendRate?.let(::hzLabel) ?: unknown,
                        )
                        PathRow(
                            stringResource(R.string.audio_path_bit),
                            outBits?.let { "$it-bit" } ?: unknown,
                        )
                        PathRow(
                            stringResource(R.string.audio_path_format),
                            outFormat ?: unknown,
                        )
                        if (bitReduced) {
                            PathWarning(
                                stringResource(
                                    R.string.audio_bit_reduction_warning,
                                    "${sourceBits}-bit",
                                    "${outBits}-bit",
                                ),
                            )
                        }
                    }
                }
            }

            val lineColor = MaterialTheme.colorScheme.outlineVariant
            Column(
                modifier = Modifier.drawBehind {
                    val x = 18.dp.toPx()
                    drawLine(
                        color = lineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                },
            ) {
                sections.forEach { it() }
            }

            Spacer(Modifier.height(SeaSpacing.lg))
            Text(
                text = stringResource(R.string.audio_path_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PathSection(
    icon: ImageVector,
    title: String,
    isLast: Boolean,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (isLast) 0.dp else SeaSpacing.lg),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(SeaSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(SeaSpacing.xs))
            content()
        }
    }
}

@Composable
private fun PathRow(
    label: String,
    value: String,
    badge: String? = null,
    stacked: Boolean = false,
) {
    val useStacked = stacked || value.length > 24 ||
        value.contains(',') || value.contains('·') || value.contains('\n')

    @Composable
    fun BadgePill(text: String) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f))
                .padding(horizontal = SeaSpacing.xs, vertical = 2.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (useStacked) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = SeaSpacing.xxs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                badge?.let {
                    Spacer(Modifier.width(SeaSpacing.xs))
                    BadgePill(it)
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = SeaSpacing.xxs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                modifier = Modifier
                    .weight(0.4f)
                    .widthIn(min = 110.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                badge?.let {
                    Spacer(Modifier.width(SeaSpacing.xs))
                    BadgePill(it)
                }
            }
            Spacer(Modifier.width(SeaSpacing.md))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.6f),
            )
        }
    }
}

@Composable
private fun PathWarning(text: String) {
    val accent = warningColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SeaSpacing.xs)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.12f))
            .padding(horizontal = SeaSpacing.sm, vertical = SeaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Warning,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(SeaSpacing.xs))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = accent,
        )
    }
}

@Composable
private fun PathNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = SeaSpacing.xs),
    )
}

@Composable
private fun warningColor(): Color {
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    return if (light) Color(0xFF8A5A00) else Color(0xFFF5C542)
}

private fun bitsOf(encoding: Int?): Int? = when (encoding) {
    C.ENCODING_PCM_8BIT -> 8
    C.ENCODING_PCM_16BIT -> 16
    C.ENCODING_PCM_24BIT -> 24
    C.ENCODING_PCM_32BIT -> 32
    C.ENCODING_PCM_FLOAT -> 32
    else -> null
}

@Composable
private fun formatOf(encoding: Int?): String? = when (encoding) {
    C.ENCODING_PCM_FLOAT -> stringResource(R.string.audio_path_format_float)
    C.ENCODING_PCM_8BIT, C.ENCODING_PCM_16BIT, C.ENCODING_PCM_24BIT, C.ENCODING_PCM_32BIT ->
        stringResource(R.string.audio_path_format_pcm)
    else -> null
}

private fun hzLabel(hz: Int): String {
    val khz = kotlin.math.round(hz / 100.0) / 10
    val text = if (khz % 1.0 == 0.0) khz.toInt().toString() else khz.toString()
    return "$text kHz"
}

private fun rateNumber(hz: Int): String {
    val khz = kotlin.math.round(hz / 100.0) / 10
    return if (khz % 1.0 == 0.0) khz.toInt().toString() else khz.toString()
}

private fun channelsLabel(count: Int): String = when (count) {
    1 -> "Mono"
    2 -> "Stereo"
    else -> "$count ch"
}

private fun kindLabel(kind: OutputKind?): Int = when (kind) {
    OutputKind.Speaker -> R.string.audio_path_kind_speaker
    OutputKind.Wired -> R.string.audio_path_kind_wired
    OutputKind.Usb -> R.string.audio_path_kind_usb
    OutputKind.Bluetooth -> R.string.audio_path_kind_bluetooth
    else -> R.string.audio_path_kind_other
}

private fun presetLabel(preset: DacPreset): Int = when (preset) {
    DacPreset.Off -> R.string.dac_preset_off
    DacPreset.R2rWarm -> R.string.dac_preset_r2r
    DacPreset.TubeGlow -> R.string.dac_preset_tube
    DacPreset.AnalogTape -> R.string.dac_preset_tape
    DacPreset.WarmV -> R.string.dac_preset_warm_v
    DacPreset.Headphone -> R.string.dac_preset_headphone
    DacPreset.Flagship -> R.string.dac_preset_flagship
    DacPreset.Overclock -> R.string.dac_preset_overclock
}
