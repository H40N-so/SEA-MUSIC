package com.seamusic.ui.screens.nowplaying

import com.seamusic.data.local.media.AudioProperties

/** The quality tier a track earns from its codec, bit depth and sample rate. */
internal enum class AudioQuality {
    HiRes,
    Lossless,
    Lossy,
    None,
}

private val LOSSLESS_CODECS = setOf("FLAC", "ALAC", "WAV", "AIFF")

private val LOSSY_CODECS = setOf(
    "MP3",
    "MPEG",
    "AAC",
    "OGG VORBIS",
    "VORBIS",
    "OPUS",
    "WMA",
    "AMR",
)

/**
 * Pure mapping from the parsed stream properties to a quality tier. Lossless
 * codecs at 24-bit or above 48 kHz are Hi-Res; other lossless files are merely
 * Lossless; the common lossy codecs are Lossy. Unknown data earns no tier.
 *
 * This is the single source of truth for both the Now Playing badge and the
 * quality card in the song info sheet, so the two can never disagree.
 */
internal fun AudioProperties?.qualityBadge(): AudioQuality {
    val props = this ?: return AudioQuality.None
    val codec = props.codec.trim().uppercase()
    return when {
        codec in LOSSLESS_CODECS -> {
            val hiRes = props.bitsPerSample >= 24 || props.sampleRateHz > 48_000
            if (hiRes) AudioQuality.HiRes else AudioQuality.Lossless
        }

        codec in LOSSY_CODECS -> AudioQuality.Lossy
        else -> AudioQuality.None
    }
}
