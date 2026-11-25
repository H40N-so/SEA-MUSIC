package com.seamusic.playback

/** What kind of physical output the signal is heading to. */
enum class OutputKind { Speaker, Wired, Usb, Bluetooth, Other }

/**
 * The encoded stream the decoder is being fed, as reported by ExoPlayer's
 * [androidx.media3.exoplayer.analytics.AnalyticsListener.onAudioInputFormatChanged].
 * Every field is what the platform actually handed the decoder, so this section
 * is verified; a null bit depth simply means the container did not report one.
 */
data class SourceFormat(
    val sampleRateHz: Int? = null,
    val channelCount: Int? = null,
    val bitsPerSample: Int? = null,
    val bitrateKbps: Int? = null,
    val averageBitrateKbps: Int? = null,
    val peakBitrateKbps: Int? = null,
    val mime: String? = null,
)

/**
 * The AudioTrack the sink opened, from
 * [androidx.media3.exoplayer.analytics.AnalyticsListener.onAudioTrackInitialized].
 * [encoding] is a `C.ENCODING_PCM_*` value, so the UI can say PCM 16-bit vs
 * 32-bit float. This is the format the app is actually sending to the mixer.
 */
data class TrackFormat(
    val sampleRateHz: Int? = null,
    val encoding: Int? = null,
    val channelCount: Int? = null,
    val offload: Boolean = false,
)

/**
 * A connected output device as [android.media.AudioManager.getDevices] reports
 * it. [supportedSampleRates] is often empty on USB DACs — the platform does not
 * always expose the converter's rates — which is exactly why the UI marks that
 * section as an estimate rather than a verified fact.
 */
data class OutputDevice(
    val name: String? = null,
    val kind: OutputKind = OutputKind.Other,
    val supportedSampleRates: List<Int> = emptyList(),
    val supportedEncodings: List<Int> = emptyList(),
    val supportedChannelCounts: List<Int> = emptyList(),
)

/**
 * A snapshot of the live signal path, rebuilt by [AudioPathMonitor] whenever the
 * decoder, the AudioTrack or the output device list changes. It is read-only
 * data for the info screen; nothing here alters playback.
 */
data class AudioPathInfo(
    val hasAudioTrack: Boolean = false,
    val source: SourceFormat? = null,
    val decoderName: String? = null,
    val output: TrackFormat? = null,
    val device: OutputDevice? = null,
    val nativeSampleRateHz: Int? = null,
    val offload: Boolean = false,
)
