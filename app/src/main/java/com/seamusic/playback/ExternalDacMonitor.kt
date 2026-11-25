package com.seamusic.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.seamusic.domain.model.DacState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** One-off things the UI may want to surface as a snackbar. */
enum class DacEvent { UnpluggedWhileActive, OutputRateReset, ResamplerDisabled }

/**
 * Watches output devices for a real external USB DAC.
 *
 * It lives in the playback graph so the callback keeps running with the screen
 * off. Built-in speaker, wired jack and Bluetooth are deliberately *not* DACs:
 * only USB audio devices count. No permission is needed because the monitor
 * only identifies the path; it never opens or claims the device.
 */
class ExternalDacMonitor(context: Context) {

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(AudioManager::class.java)

    private val _state = MutableStateFlow(snapshot())
    val state: StateFlow<DacState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<DacEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<DacEvent> = _events.asSharedFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
    }

    init {
        audioManager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
    }

    fun refresh() {
        _state.value = snapshot()
    }

    /** Called by the service when an active simulator lost its DAC. */
    fun notifyUnpluggedWhileActive() {
        _events.tryEmit(DacEvent.UnpluggedWhileActive)
    }

    /** Called when the chosen output rate is no longer supported, so it fell back. */
    fun notifyOutputRateReset() {
        _events.tryEmit(DacEvent.OutputRateReset)
    }

    /** Called when repeat underruns forced resampling back off. */
    fun notifyResamplerDisabled() {
        _events.tryEmit(DacEvent.ResamplerDisabled)
    }

    /** Sample rates the attached USB DAC reports, or empty when it reports none. */
    fun supportedOutputRates(): List<Int> = runCatching {
        audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.firstOrNull { device -> device.isSink && device.type in DAC_TYPES }
            ?.sampleRates
            ?.filter { it > 0 }
            ?.toList()
    }.getOrNull().orEmpty()

    private fun snapshot(): DacState {
        val outputs = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull().orEmpty()

        val dac = outputs.firstOrNull { device ->
            device.isSink && device.type in DAC_TYPES
        }
        return DacState(
            connected = dac != null,
            productName = dac?.productName?.toString()?.takeIf { it.isNotBlank() },
        )
    }

    private companion object {
        val DAC_TYPES = setOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
        )
    }
}
