package com.seamusic.domain.model

/**
 * A curated "expensive DAC" voicing. The enum only carries identity and
 * persistence; the actual signal recipe lives in the playback layer so the
 * domain never depends on Media3 or on DSP internals.
 *
 * [Off] is the honest bypass: nothing is applied and the stream reaches the
 * device exactly as the decoder produced it.
 *
 * [requiresDac] marks the presets that only make sense on an external converter:
 * they model what a premium (or an over-driven budget) DAC does to the signal, so
 * the playback layer keeps them bypassed until a USB DAC is actually attached.
 */
enum class DacPreset(val requiresDac: Boolean = false) {
    Off,
    R2rWarm,
    TubeGlow,
    AnalogTape,
    WarmV,
    Headphone,
    Flagship(requiresDac = true),
    Overclock(requiresDac = true),
    ;

    companion object {
        fun fromKey(key: String?): DacPreset =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: Off
    }
}
