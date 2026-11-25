package com.seamusic.ui.screens.nowplaying

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import com.seamusic.R
import com.seamusic.domain.model.DacPreset
import com.seamusic.domain.model.DacSimulator
import com.seamusic.domain.model.DacState
import com.seamusic.playback.DacEvent
import com.seamusic.playback.EqualizerBand
import com.seamusic.playback.EqualizerState
import com.seamusic.ui.components.SeaBottomSheet
import com.seamusic.ui.theme.SeaSpacing
import kotlin.math.roundToInt

/**
 * A flat, honest equalizer: one switch and one slider per band the device
 * exposes. Millibel values are converted to decibels only for display.
 *
 * Underneath it sits the DAC voicing picker. The two are independent — the
 * platform equalizer is a blunt 5-band effect bound to the audio session, while
 * the DAC presets reshape the output in the sink — so both are offered here
 * without either switching the other on.
 */
@Composable
fun EqualizerSheet(
    state: EqualizerState,
    dacPreset: DacPreset,
    dacEnabled: Boolean,
    dacState: DacState,
    outputRateOptions: OutputRateOptions,
    dacEvents: Flow<DacEvent>,
    onToggle: (Boolean) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onReset: () -> Unit,
    onDacEnabledChange: (Boolean) -> Unit,
    onDacPresetChange: (DacPreset) -> Unit,
    onOutputRateChange: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val connected = dacState.connected
    val effective = DacSimulator.isEffectActive(dacEnabled, connected)
    val noDacMessage = stringResource(R.string.dac_snackbar_no_dac)
    val unpluggedMessage = stringResource(R.string.dac_snackbar_unplugged)
    val rateResetMessage = stringResource(R.string.dac_snackbar_rate_reset)
    val resamplerOffMessage = stringResource(R.string.dac_snackbar_resampler_off)

    LaunchedEffect(dacEvents) {
        dacEvents.collect { event ->
            when (event) {
                DacEvent.UnpluggedWhileActive ->
                    snackbarHostState.showSnackbar(unpluggedMessage)
                DacEvent.OutputRateReset ->
                    snackbarHostState.showSnackbar(rateResetMessage)
                DacEvent.ResamplerDisabled ->
                    snackbarHostState.showSnackbar(resamplerOffMessage)
            }
        }
    }

    SeaBottomSheet(onDismiss = onDismiss) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = SeaSpacing.xxl),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.equalizer_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onReset, enabled = state.enabled) {
                        Text(stringResource(R.string.equalizer_reset))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.equalizer_active),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.equalizer_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = state.enabled, onCheckedChange = onToggle)
                }

                state.bands.forEach { band ->
                    BandSlider(
                        band = band,
                        enabled = state.enabled,
                        onChange = { onBandChange(band.index, it) },
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(
                        horizontal = SeaSpacing.gutter,
                        vertical = SeaSpacing.lg,
                    ),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                DacSection(
                    preset = dacPreset,
                    switchEnabled = dacEnabled,
                    connected = connected,
                    productName = dacState.productName,
                    effective = effective,
                    rateOptions = outputRateOptions,
                    onSwitchChange = onDacEnabledChange,
                    onPresetChange = onDacPresetChange,
                    onOutputRateChange = onOutputRateChange,
                    onDisabledTap = {
                        scope.launch { snackbarHostState.showSnackbar(noDacMessage) }
                    },
                )

            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(SeaSpacing.gutter),
            )
        }
    }
}

@Composable
private fun DacSection(
    preset: DacPreset,
    switchEnabled: Boolean,
    connected: Boolean,
    productName: String?,
    effective: Boolean,
    rateOptions: OutputRateOptions,
    onSwitchChange: (Boolean) -> Unit,
    onPresetChange: (DacPreset) -> Unit,
    onOutputRateChange: (Int?) -> Unit,
    onDisabledTap: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dac_preset_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            // A disabled Switch does not emit clicks itself, so the wrapper
            // catches taps while no DAC is attached and shows the snackbar.
            Box(
                modifier = Modifier.clickable(
                    enabled = !connected,
                    onClick = onDisabledTap,
                ),
            ) {
                Switch(
                    checked = effective,
                    onCheckedChange = onSwitchChange,
                    enabled = connected,
                    colors = dacSwitchColors(),
                )
            }
        }

        Text(
            text = stringResource(R.string.dac_simulator_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = SeaSpacing.gutter),
        )

        Text(
            text = if (connected) {
                stringResource(
                    R.string.dac_status_connected,
                    productName ?: stringResource(R.string.dac_device_usb_dac),
                )
            } else {
                stringResource(R.string.dac_status_none)
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (connected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(
                horizontal = SeaSpacing.gutter,
                vertical = SeaSpacing.sm,
            ),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(SeaSpacing.sm),
        ) {
            DacPreset.entries
                .filter { it != DacPreset.Off }
                .forEach { entry ->
                    FilterChip(
                        selected = entry == preset,
                        onClick = { onPresetChange(entry) },
                        enabled = effective,
                        label = { Text(stringResource(entry.labelRes)) },
                        colors = dacChipColors(),
                    )
                }
        }

        if (preset != DacPreset.Off) {
            Crossfade(
                targetState = preset,
                animationSpec = tween(durationMillis = 220),
                label = "dacPresetDescription",
            ) { current ->
                Text(
                    text = stringResource(current.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        horizontal = SeaSpacing.gutter,
                        vertical = SeaSpacing.xs,
                    ),
                )
            }
        }

        OutputRateSection(
            options = rateOptions,
            enabled = effective,
            onChange = onOutputRateChange,
        )

        Text(
            text = stringResource(R.string.dac_simulator_footnote),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                horizontal = SeaSpacing.gutter,
                vertical = SeaSpacing.sm,
            ),
        )
    }
}

/**
 * The output-rate picker. "As recorded" is always offered; the three fixed rates
 * are only selectable when the current device actually accepts them, with a plain
 * explanation when they are not. Nothing here is guessed — the options come from
 * the live device list.
 */
@Composable
private fun OutputRateSection(
    options: OutputRateOptions,
    enabled: Boolean,
    onChange: (Int?) -> Unit,
) {
    val rates = listOf(null, 48_000, 96_000, 192_000)
    val native = options.deviceSampleRateHz
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.dac_output_rate_title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(
                horizontal = SeaSpacing.gutter,
                vertical = SeaSpacing.sm,
            ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(SeaSpacing.sm),
        ) {
            rates.forEach { rate ->
                val selectable = rate == null || rate in options.availableRates
                FilterChip(
                    selected = options.selectedRate == rate,
                    onClick = { onChange(rate) },
                    enabled = enabled && selectable,
                    label = {
                        Text(
                            text = rate?.let(::rateChipLabel)
                                ?: stringResource(R.string.dac_output_rate_original),
                        )
                    },
                    colors = dacChipColors(),
                )
            }
        }
        Text(
            text = stringResource(R.string.dac_output_rate_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                horizontal = SeaSpacing.gutter,
                vertical = SeaSpacing.xs,
            ),
        )
        if (!options.isUsb && native != null) {
            Text(
                text = stringResource(
                    R.string.dac_output_rate_device_only,
                    rateChipLabel(native),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = SeaSpacing.gutter),
            )
        } else if (options.isUsb && !options.dacReported) {
            Text(
                text = stringResource(R.string.dac_output_rate_unreported),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = SeaSpacing.gutter),
            )
        }
    }
}

private fun rateChipLabel(hz: Int): String {
    val khz = hz / 1000f
    val text = if (khz % 1f == 0f) khz.toInt().toString() else khz.toString()
    return "$text kHz"
}

@Composable
private fun dacChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Color.Transparent,
    labelColor = MaterialTheme.colorScheme.onSurface,
    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
    disabledLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
)

@Composable
private fun dacSwitchColors() = SwitchDefaults.colors(
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline,
    disabledUncheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
    disabledUncheckedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
    disabledUncheckedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
    disabledCheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
    disabledCheckedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
)

private val DacPreset.labelRes: Int
    @StringRes get() = when (this) {
        DacPreset.Off -> R.string.dac_preset_off
        DacPreset.R2rWarm -> R.string.dac_preset_r2r
        DacPreset.TubeGlow -> R.string.dac_preset_tube
        DacPreset.AnalogTape -> R.string.dac_preset_tape
        DacPreset.WarmV -> R.string.dac_preset_warm_v
        DacPreset.Headphone -> R.string.dac_preset_headphone
        DacPreset.Flagship -> R.string.dac_preset_flagship
        DacPreset.Overclock -> R.string.dac_preset_overclock
    }

private val DacPreset.descriptionRes: Int
    @StringRes get() = when (this) {
        DacPreset.Off -> R.string.dac_preset_off_desc
        DacPreset.R2rWarm -> R.string.dac_preset_r2r_desc
        DacPreset.TubeGlow -> R.string.dac_preset_tube_desc
        DacPreset.AnalogTape -> R.string.dac_preset_tape_desc
        DacPreset.WarmV -> R.string.dac_preset_warm_v_desc
        DacPreset.Headphone -> R.string.dac_preset_headphone_desc
        DacPreset.Flagship -> R.string.dac_preset_flagship_desc
        DacPreset.Overclock -> R.string.dac_preset_overclock_desc
    }

@Composable
private fun BandSlider(
    band: EqualizerBand,
    enabled: Boolean,
    onChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = band.label, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "${(band.levelMb / 100f).roundToInt().coerceIn(-15, 15)} dB",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
        Slider(
            value = band.levelMb.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
            steps = ((band.maxLevelMb - band.minLevelMb) / 100 - 1).coerceAtLeast(0),
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
