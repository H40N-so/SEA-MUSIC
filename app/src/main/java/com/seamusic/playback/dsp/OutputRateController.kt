package com.seamusic.playback.dsp

/**
 * Shared, thread-safe hand-off between the settings layer and the audio thread:
 * the sample rate the user asked the app to resample to before the sink, or null
 * for "as recorded" (no resampling).
 *
 * The sink reads it on every [DacAudioSink.configure]; the service writes it from
 * the settings collector. Volatile is enough — a single reference read per configure.
 */
class OutputRateController {
    @Volatile
    var targetRateHz: Int? = null
}
