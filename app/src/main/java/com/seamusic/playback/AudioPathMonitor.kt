package com.seamusic.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Watches the live audio path and publishes it as [AudioPathInfo].
 *
 * It listens to two sources only: ExoPlayer's analytics (decoder + AudioTrack
 * allocation) and the platform output-device list. It never touches the stream,
 * so attaching it cannot change what is heard.
 *
 * [attach] must be paired with [detach]; the service does both around the life
 * of its player so nothing leaks across a service recreation.
 */
@UnstableApi
class AudioPathMonitor(private val context: Context) {

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(AudioManager::class.java)

    private val _info = MutableStateFlow(AudioPathInfo())
    val info: StateFlow<AudioPathInfo> = _info.asStateFlow()

    private var source: SourceFormat? = null
    private var decoderName: String? = null
    private var output: TrackFormat? = null

    private var attached = false

    private val analytics = object : AnalyticsListener {
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
        ) {
            source = SourceFormat(
                sampleRateHz = format.sampleRate.takeIf { it > 0 },
                channelCount = format.channelCount.takeIf { it > 0 },
                bitsPerSample = bitsFor(format.pcmEncoding),
                bitrateKbps = format.bitrate.takeIf { it != Format.NO_VALUE && it > 0 }?.div(1_000),
                averageBitrateKbps = format.averageBitrate.takeIf { it != Format.NO_VALUE && it > 0 }?.div(1_000),
                peakBitrateKbps = format.peakBitrate.takeIf { it != Format.NO_VALUE && it > 0 }?.div(1_000),
                mime = format.sampleMimeType,
            )
            publish()
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            this@AudioPathMonitor.decoderName = decoderName
            publish()
        }

        override fun onAudioTrackInitialized(
            eventTime: AnalyticsListener.EventTime,
            audioTrackConfig: AudioSink.AudioTrackConfig,
        ) {
            output = TrackFormat(
                sampleRateHz = audioTrackConfig.sampleRate.takeIf { it > 0 },
                encoding = audioTrackConfig.encoding,
                channelCount = channelCountOf(audioTrackConfig.channelConfig),
                offload = audioTrackConfig.offload,
            )
            publish()
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = publish()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = publish()
    }

    fun attach(player: Player) {
        if (attached) return
        attached = true
        if (player is androidx.media3.exoplayer.ExoPlayer) {
            player.addAnalyticsListener(analytics)
        }
        audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        publish()
    }

    fun detach(player: Player) {
        if (!attached) return
        attached = false
        if (player is androidx.media3.exoplayer.ExoPlayer) {
            player.removeAnalyticsListener(analytics)
        }
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
        source = null
        decoderName = null
        output = null
        _info.value = AudioPathInfo()
    }

    private fun publish() {
        val device = activeDevice()
        _info.value = AudioPathInfo(
            hasAudioTrack = output != null,
            source = source,
            decoderName = decoderName,
            output = output,
            device = device,
            nativeSampleRateHz = nativeSampleRate(),
            offload = output?.offload == true,
        )
    }

    /**
     * The device the signal most likely lands on, by the same precedence the
     * DAC detector uses: an external converter wins, then wired, then Bluetooth,
     * then the built-in speaker.
     */
    private fun activeDevice(): OutputDevice? {
        val outputs = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull().orEmpty().filter { it.isSink }
        if (outputs.isEmpty()) return null
        val device = outputs.firstOrNull { it.type in USB_TYPES }
            ?: outputs.firstOrNull { it.type in WIRED_TYPES }
            ?: outputs.firstOrNull { it.type in BLUETOOTH_TYPES }
            ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            ?: outputs.first()
        return OutputDevice(
            name = device.productName?.toString()?.takeIf { it.isNotBlank() },
            kind = kindOf(device.type),
            supportedSampleRates = device.sampleRates?.toList().orEmpty(),
            supportedEncodings = device.encodings?.toList().orEmpty(),
            supportedChannelCounts = device.channelCounts?.toList().orEmpty(),
        )
    }

    /** The platform's own output rate, the one the mixer runs at for wired/speaker. */
    private fun nativeSampleRate(): Int? = audioManager
        ?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
        ?.toIntOrNull()
        ?.takeIf { it > 0 }

    private fun bitsFor(encoding: Int): Int? = when (encoding) {
        C.ENCODING_PCM_8BIT -> 8
        C.ENCODING_PCM_16BIT -> 16
        C.ENCODING_PCM_24BIT -> 24
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
        else -> null
    }

    private fun channelCountOf(channelConfig: Int): Int? =
        channelConfig.takeIf { it > 0 }?.let { Integer.bitCount(it) }

    private fun kindOf(type: Int): OutputKind = when (type) {
        in USB_TYPES -> OutputKind.Usb
        in WIRED_TYPES -> OutputKind.Wired
        in BLUETOOTH_TYPES -> OutputKind.Bluetooth
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputKind.Speaker
        else -> OutputKind.Other
    }

    private companion object {
        val USB_TYPES = setOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
        )
        val WIRED_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
        )
        val BLUETOOTH_TYPES = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        )
    }
}
