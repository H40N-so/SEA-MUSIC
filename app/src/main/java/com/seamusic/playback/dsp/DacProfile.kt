package com.seamusic.playback.dsp

import com.seamusic.domain.model.DacPreset

/** Which biquad shape a band uses. */
enum class DacBandType { Peaking, LowShelf, HighShelf }

/**
 * One band of a profile. Frequencies are in Hz, gains in dB and [q] is the
 * quality factor (only meaningful for [DacBandType.Peaking]; shelves use [slope]).
 */
data class DacBand(
    val type: DacBandType,
    val frequencyHz: Float,
    val gainDb: Float,
    val q: Float = 0.707f,
    val slope: Float = 1f,
)

/**
 * The complete recipe a preset hands to the engine. Every value is expressed in
 * musical, hardware-neutral terms so the engine can build it in float:
 *
 * - [bands] shape the tone before the non-linearity, so a bass lift also
 *   saturates a little more, exactly like a real analogue stage.
 * - [drive] is the pre-gain into the soft clipper and [saturationMix] how much
 *   of the clipped signal is blended back, which is what gives the even
 *   harmonics their "tube/R2R" colour instead of a hard edge.
 * - [crossfeed] folds a little of each channel into the other, the way a
 *   discrete ladder stage bleeds; it widens the centre and tames hard panning.
 * - [width] scales the stereo difference. Above 1 it opens the stage out
 *   without touching the centre, which is what reads as reach and depth on a
 *   converter that images well. It is mono-safe: a centred signal has no
 *   difference to scale, so vocals stay put while the sides move out.
 * - [limiterCeilingDb] and [outputGainDb] keep the result level and clip free.
 */
data class DacProfile(
    val bands: List<DacBand> = emptyList(),
    val drive: Float = 1f,
    val saturationMix: Float = 0f,
    val crossfeed: Float = 0f,
    val crossfeedCutoffHz: Float = 700f,
    val width: Float = 1f,
    val limiterCeilingDb: Float = -1f,
    val outputGainDb: Float = 0f,
)

/** The recipe for a preset, or null for the honest [DacPreset.Off] bypass. */
fun DacPreset.toProfile(): DacProfile? = when (this) {
    DacPreset.Off -> null

    // Ladder DAC warmth: a gentle low shelf, a whisper of top-end roll-off and
    // mostly second-order harmonics. The "expensive" part is what it does *not*
    // do — it never shouts.
    DacPreset.R2rWarm -> DacProfile(
        bands = listOf(
            DacBand(DacBandType.LowShelf, 120f, 1.5f),
            DacBand(DacBandType.Peaking, 3200f, -1.2f, q = 0.9f),
            DacBand(DacBandType.HighShelf, 11000f, -1.0f),
        ),
        drive = 1.35f,
        saturationMix = 0.35f,
        limiterCeilingDb = -1f,
        outputGainDb = -0.4f,
    )

    // Tube bloom: fuller low-mids, a soft upper-mid dip so vocals sit back, and
    // the most even-harmonic content of the lot.
    DacPreset.TubeGlow -> DacProfile(
        bands = listOf(
            DacBand(DacBandType.LowShelf, 100f, 2.0f),
            DacBand(DacBandType.Peaking, 700f, 1.0f, q = 0.8f),
            DacBand(DacBandType.Peaking, 2800f, -0.8f, q = 1.0f),
            DacBand(DacBandType.HighShelf, 10000f, -1.5f),
        ),
        drive = 1.7f,
        saturationMix = 0.45f,
        limiterCeilingDb = -1f,
        outputGainDb = -1.0f,
    )

    // Tape: the classic head-bump low end, a little mid scoop and a relaxed top.
    DacPreset.AnalogTape -> DacProfile(
        bands = listOf(
            DacBand(DacBandType.LowShelf, 90f, 1.2f),
            DacBand(DacBandType.Peaking, 420f, -0.6f, q = 0.7f),
            DacBand(DacBandType.HighShelf, 9000f, -2.5f),
        ),
        drive = 1.9f,
        saturationMix = 0.4f,
        limiterCeilingDb = -1.5f,
        outputGainDb = -0.8f,
    )

    // Easy "smiley" with the warmth left in, for loud, thin masters.
    DacPreset.WarmV -> DacProfile(
        bands = listOf(
            DacBand(DacBandType.LowShelf, 100f, 3.0f),
            DacBand(DacBandType.Peaking, 1000f, -2.0f, q = 0.8f),
            DacBand(DacBandType.HighShelf, 10000f, 2.0f),
        ),
        drive = 1.25f,
        saturationMix = 0.3f,
        limiterCeilingDb = -1f,
        outputGainDb = -0.5f,
    )

    // Headphone-only: the same warm lift, but with a proper crossfeed so hard
    // panning stops living inside your skull.
    DacPreset.Headphone -> DacProfile(
        bands = listOf(
            DacBand(DacBandType.LowShelf, 110f, 1.2f),
            DacBand(DacBandType.HighShelf, 12000f, -0.8f),
        ),
        drive = 1.3f,
        saturationMix = 0.3f,
        crossfeed = 0.35f,
        crossfeedCutoffHz = 650f,
        limiterCeilingDb = -1f,
        outputGainDb = -0.5f,
    )

    // Flagship: the reference-converter story. It stays clean — the harmonics
    // are a whisper so the background reads as black — but it reaches lower and
    // opens the stage wider, because that reach and that width are the two
    // things a listener actually notices when a converter steps up a class. A
    // touch of mud comes out of the bottom and a little harshness off the top,
    // so it sounds effortless rather than bright.
    DacPreset.Flagship -> DacProfile(
        bands = listOf(
            DacBand(DacBandType.LowShelf, 45f, 1.3f),
            DacBand(DacBandType.Peaking, 220f, -0.9f, q = 0.6f),
            DacBand(DacBandType.Peaking, 3200f, -0.6f, q = 1.0f),
            DacBand(DacBandType.HighShelf, 11000f, 1.5f),
        ),
        drive = 1.08f,
        saturationMix = 0.1f,
        crossfeed = 0.12f,
        crossfeedCutoffHz = 700f,
        width = 1.2f,
        limiterCeilingDb = -0.6f,
        outputGainDb = 0.0f,
    )

    // Overclock: a budget dongle pushed well past its comfort zone. A real
    // sub-bass shelf for punch, the boom at 250 Hz scooped so the low end reads
    // tight rather than cheap, presence lifted so detail sounds "resolved", the
    // glare budget converters show around 5 kHz tamed, and extra air on top.
    // Enough even-order harmonics to feel analogue, and a wider stage to fake
    // the separation the little box never had.
    DacPreset.Overclock -> DacProfile(
        bands = listOf(
            DacBand(DacBandType.LowShelf, 55f, 2.5f),
            DacBand(DacBandType.Peaking, 250f, -1.5f, q = 0.7f),
            DacBand(DacBandType.Peaking, 900f, -0.8f, q = 0.8f),
            DacBand(DacBandType.Peaking, 2600f, 1.5f, q = 0.9f),
            DacBand(DacBandType.Peaking, 5000f, -1.0f, q = 1.2f),
            DacBand(DacBandType.HighShelf, 12000f, 2.0f),
        ),
        drive = 1.5f,
        saturationMix = 0.35f,
        crossfeed = 0.2f,
        crossfeedCutoffHz = 650f,
        width = 1.25f,
        limiterCeilingDb = -1f,
        outputGainDb = -0.5f,
    )
}
