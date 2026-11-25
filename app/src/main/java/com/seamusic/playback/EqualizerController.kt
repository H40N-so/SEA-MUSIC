package com.seamusic.playback

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A single frequency band the device exposes, in the platform's millibel units. */
data class EqualizerBand(
    val index: Int,
    val label: String,
    val minLevelMb: Int,
    val maxLevelMb: Int,
    val levelMb: Int,
)

data class EqualizerState(
    val supported: Boolean = false,
    val enabled: Boolean = false,
    val bands: List<EqualizerBand> = emptyList(),
)

/**
 * Wraps the platform equalizer. The audio session id is generated up front and
 * handed to ExoPlayer, so the effect can be built once and stays attached for
 * the lifetime of the app process. Devices that do not expose an equalizer fall
 * back to [EqualizerState.supported] = false and the entry point hides itself.
 */
class EqualizerController(context: Context) {

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(AudioManager::class.java)

    /** The session ExoPlayer renders on; the equalizer is bound to the same one. */
    val audioSessionId: Int = audioManager?.generateAudioSessionId() ?: 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private val equalizer: Equalizer? = create()

    private fun create(): Equalizer? = try {
        val fx = Equalizer(0, audioSessionId)
        fx.enabled = false
        val range = fx.bandLevelRange
        val count = fx.numberOfBands.toInt()
        val bands = (0 until count).map { band ->
            val index = band.toShort()
            EqualizerBand(
                index = band,
                label = formatCenterFrequency(fx.getCenterFreq(index)),
                minLevelMb = range[0].toInt(),
                maxLevelMb = range[1].toInt(),
                levelMb = fx.getBandLevel(index).toInt(),
            )
        }
        _state.value = EqualizerState(supported = true, enabled = false, bands = bands)
        if (bands.isEmpty()) {
            runCatching { fx.release() }
            _state.value = EqualizerState(supported = false)
            null
        } else {
            fx
        }
    } catch (_: Throwable) {
        _state.value = EqualizerState(supported = false)
        null
    }

    fun setEnabled(enabled: Boolean) {
        val fx = equalizer ?: return
        try {
            fx.enabled = enabled
            _state.value = _state.value.copy(enabled = enabled)
        } catch (_: Throwable) {
            // Some devices refuse the change; leave the reported state as-is.
        }
    }

    fun setBandLevel(index: Int, levelMb: Int) {
        val fx = equalizer ?: return
        val current = _state.value.bands.firstOrNull { it.index == index } ?: return
        val clamped = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)
        try {
            fx.setBandLevel(index.toShort(), clamped.toShort())
        } catch (_: Throwable) {
            return
        }
        _state.value = _state.value.copy(
            bands = _state.value.bands.map {
                if (it.index == index) it.copy(levelMb = clamped) else it
            },
        )
    }

    fun resetBands() {
        _state.value.bands.forEach { setBandLevel(it.index, 0) }
    }

    /** Platform reports centre frequencies in millihertz. */
    private fun formatCenterFrequency(milliHz: Int): String {
        val hz = milliHz / 1000
        return if (hz >= 1000) "${hz / 1000}.${(hz % 1000) / 100} kHz" else "$hz Hz"
    }
}
