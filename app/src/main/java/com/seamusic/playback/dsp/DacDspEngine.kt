package com.seamusic.playback.dsp

import androidx.media3.common.C
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The sample math behind the DAC presets.
 *
 * It runs on the playback thread, **in place**, on the decoded PCM the sink has
 * just been handed, and it is strictly format preserving: it reads the stream at
 * whatever bit depth the decoder produced (16-bit, 24-bit, 32-bit or 32-bit
 * float) and writes the same encoding back. That is deliberate — Media3's own
 * `DefaultAudioSink` skips the user audio-processor chain entirely on the 32-bit
 * float path, so doing the work here instead is the only way to keep the DSP on
 * hi-res material *and* keep float output.
 *
 * Once [prepare] has run the engine is allocation free: all buffers and filter
 * state are pre-sized.
 */
internal class DacDspEngine {

    private var sampleRate = 0
    private var channelCount = 0
    private var encoding = C.ENCODING_INVALID
    private var bytesPerSample = 0
    private var frameSize = 0
    private var channels = 2

    /**
     * [profile] is the recipe the audio thread is running; [requestedProfile] is
     * the one the UI asked for. Only the audio thread ever reads [profile] and
     * swaps it, so all the filter state stays single threaded; [requestedProfile]
     * is written from the main thread and is therefore volatile. Null means
     * "pass the signal straight through".
     */
    private var profile: DacProfile? = null
    @Volatile private var requestedProfile: DacProfile? = null

    private var coefficients = emptyArray<Biquad>()
    private var states = emptyArray<BiquadState>()

    private var drive = 1f
    private var saturationMix = 0f
    private var crossfeed = 0f
    private var width = 1f
    private var outputGain = 1f
    private var limiterCeiling = 1f

    private var dcPole = 0f
    private var crossPole = 0f
    private var attack = 0f
    private var release = 0f

    private var frame = FloatArray(2)
    private var envelope = FloatArray(2)
    private var dcX = FloatArray(2)
    private var dcY = FloatArray(2)
    private var crossL = 0f
    private var crossR = 0f

    fun prepare(sampleRate: Int, channelCount: Int, encoding: Int): Boolean {
        val bytes = bytesPerSample(encoding)
        if (bytes == null || sampleRate <= 0 || channelCount <= 0) {
            // An encoded or otherwise unsupported stream. Drop any format we
            // were holding so the engine stops touching buffers until it is
            // configured again.
            frameSize = 0
            return false
        }
        this.sampleRate = sampleRate
        this.channelCount = channelCount
        this.channels = maxOf(channelCount, 2)
        this.encoding = encoding
        this.bytesPerSample = bytes
        this.frameSize = bytes * channelCount

        frame = FloatArray(channels)
        envelope = FloatArray(channels)
        dcX = FloatArray(channels)
        dcY = FloatArray(channels)
        crossL = 0f
        crossR = 0f

        dcPole = 1f - (TWO_PI * 10f / sampleRate)
        attack = 1f - exp(-1f / (sampleRate * 0.001f))
        release = 1f - exp(-1f / (sampleRate * 0.080f))

        profile = requestedProfile
        applyProfile()
        return true
    }

    /**
     * Installs a new recipe. Called from the main thread; the swap itself is
     * picked up on the audio thread at the top of the next [process], so the
     * filter state is never rebuilt underneath a frame in flight.
     */
    fun setProfile(next: DacProfile?) {
        requestedProfile = next
    }

    fun reset() {
        states.forEach { it.reset() }
        envelope.fill(0f)
        dcX.fill(0f)
        dcY.fill(0f)
        crossL = 0f
        crossR = 0f
    }

    /** Processes the frames fully contained in `[from, to)` of the little-endian view. */
    fun process(view: ByteBuffer, from: Int, to: Int) {
        if (requestedProfile !== profile) {
            profile = requestedProfile
            if (frameSize > 0) applyProfile()
        }
        val active = profile
        if (active == null || frameSize == 0) return

        var index = from
        while (index + frameSize <= to) {
            var c = 0
            while (c < channelCount) {
                frame[c] = readSample(view, index + c * bytesPerSample)
                c++
            }

            if (coefficients.isNotEmpty()) {
                for (b in coefficients.indices) {
                    val biquad = coefficients[b]
                    for (c in 0 until channelCount) {
                        frame[c] = states[b * channels + c].process(frame[c], biquad)
                    }
                }
            }

            if (saturationMix > 0f) {
                for (c in 0 until channelCount) {
                    val x = frame[c]
                    val wet = saturate(x * drive) / drive
                    val mixed = x + (wet - x) * saturationMix
                    // Asymmetric clipping adds a DC offset; take it back out.
                    val blocked = mixed - dcX[c] + dcPole * dcY[c]
                    dcX[c] = mixed
                    dcY[c] = blocked
                    frame[c] = blocked
                }
            }

            if (width != 1f && channelCount == 2) {
                // Mono-safe stereo spread: only the difference is scaled, so a
                // centred vocal stays put while the sides move out.
                val mid = (frame[0] + frame[1]) * 0.5f
                val side = (frame[0] - frame[1]) * 0.5f * width
                frame[0] = mid + side
                frame[1] = mid - side
            }

            if (crossfeed > 0f && channelCount == 2) {
                // A one-pole low pass of the *opposite* channel, folded back in:
                // crossL tracks the right channel (feeding the left) and crossR
                // tracks the left channel (feeding the right). Both are read
                // before either channel is overwritten.
                crossL += crossPole * (frame[1] - crossL)
                crossR += crossPole * (frame[0] - crossR)
                val left = frame[0] + crossfeed * crossL
                val right = frame[1] + crossfeed * crossR
                frame[0] = left
                frame[1] = right
            }

            for (c in 0 until channelCount) {
                var x = frame[c] * outputGain
                val magnitude = abs(x)
                val coefficient = if (magnitude > envelope[c]) attack else release
                envelope[c] = coefficient * envelope[c] + (1f - coefficient) * magnitude
                if (envelope[c] > limiterCeiling) x *= limiterCeiling / envelope[c]
                frame[c] = x
            }

            c = 0
            while (c < channelCount) {
                writeSample(view, index + c * bytesPerSample, frame[c])
                c++
            }
            index += frameSize
        }
    }

    private fun applyProfile() {
        val active = profile
        if (active == null) {
            coefficients = emptyArray()
            states = emptyArray()
            drive = 1f
            saturationMix = 0f
            crossfeed = 0f
            width = 1f
            outputGain = 1f
            limiterCeiling = 1f
            return
        }
        coefficients = Array(active.bands.size) { coefficientsFor(active.bands[it]) }
        states = Array(active.bands.size * channels) { BiquadState() }
        drive = active.drive.coerceAtLeast(1f)
        saturationMix = active.saturationMix.coerceIn(0f, 1f)
        crossfeed = active.crossfeed.coerceIn(0f, 1f)
        width = active.width.coerceIn(0f, 2f)
        outputGain = 10f.pow(active.outputGainDb / 20f)
        limiterCeiling = 10f.pow(active.limiterCeilingDb / 20f)
        val cutoff = active.crossfeedCutoffHz.coerceIn(120f, 2000f)
        crossPole = 1f - exp(-TWO_PI * cutoff / sampleRate)
        reset()
    }

    /** RBJ audio-EQ-cookbook coefficients, normalised so `a0 == 1`. */
    private fun coefficientsFor(band: DacBand): Biquad {
        // Keep the corner below Nyquist, but never let the clamp itself turn
        // into an empty range on an unusually low sample rate.
        val nyquistLimit = maxOf(20f, sampleRate / 2f - 100f)
        val w0 = TWO_PI * band.frequencyHz.coerceIn(10f, nyquistLimit) / sampleRate
        val cosW = cos(w0)
        val sinW = sin(w0)
        val a = 10f.pow(band.gainDb / 40f)

        return when (band.type) {
            DacBandType.Peaking -> {
                val alpha = sinW / (2f * band.q.coerceAtLeast(0.1f))
                normalize(
                    b0 = 1f + alpha * a,
                    b1 = -2f * cosW,
                    b2 = 1f - alpha * a,
                    a0 = 1f + alpha / a,
                    a1 = -2f * cosW,
                    a2 = 1f - alpha / a,
                )
            }

            DacBandType.LowShelf -> {
                val slope = band.slope.coerceAtLeast(0.1f)
                val alpha = sinW / 2f * sqrt((a + 1f / a) * (1f / slope - 1f) + 2f)
                val beta = 2f * sqrt(a) * alpha
                normalize(
                    b0 = a * ((a + 1f) - (a - 1f) * cosW + beta),
                    b1 = 2f * a * ((a - 1f) - (a + 1f) * cosW),
                    b2 = a * ((a + 1f) - (a - 1f) * cosW - beta),
                    a0 = (a + 1f) + (a - 1f) * cosW + beta,
                    a1 = -2f * ((a - 1f) + (a + 1f) * cosW),
                    a2 = (a + 1f) + (a - 1f) * cosW - beta,
                )
            }

            DacBandType.HighShelf -> {
                val slope = band.slope.coerceAtLeast(0.1f)
                val alpha = sinW / 2f * sqrt((a + 1f / a) * (1f / slope - 1f) + 2f)
                val beta = 2f * sqrt(a) * alpha
                normalize(
                    b0 = a * ((a + 1f) + (a - 1f) * cosW + beta),
                    b1 = -2f * a * ((a - 1f) + (a + 1f) * cosW),
                    b2 = a * ((a + 1f) + (a - 1f) * cosW - beta),
                    a0 = (a + 1f) - (a - 1f) * cosW + beta,
                    a1 = 2f * ((a - 1f) - (a + 1f) * cosW),
                    a2 = (a + 1f) - (a - 1f) * cosW - beta,
                )
            }
        }
    }

    private fun normalize(
        b0: Float,
        b1: Float,
        b2: Float,
        a0: Float,
        a1: Float,
        a2: Float,
    ) = Biquad(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)

    /**
     * Asymmetric soft clipper: the negative half compresses a touch earlier, so
     * the output carries even harmonics (the "warmth") alongside the odd ones.
     * The normalisation by [drive] keeps the perceived level roughly constant as
     * the preset's drive rises.
     */
    private fun saturate(s: Float): Float =
        if (s >= 0f) fastTanh(s) else 0.8f * fastTanh(s * 1.25f)

    private fun fastTanh(x: Float): Float {
        if (x <= -3f) return -1f
        if (x >= 3f) return 1f
        val squared = x * x
        return x * (27f + squared) / (27f + 9f * squared)
    }

    private fun readSample(view: ByteBuffer, index: Int): Float = when (encoding) {
        C.ENCODING_PCM_FLOAT -> view.getFloat(index)
        C.ENCODING_PCM_16BIT -> view.getShort(index) / 32768f
        C.ENCODING_PCM_32BIT -> view.getInt(index) / 2147483648f
        C.ENCODING_PCM_24BIT ->
            (((view.get(index + 2).toInt() shl 16) or
                ((view.get(index + 1).toInt() and 0xFF) shl 8) or
                (view.get(index).toInt() and 0xFF))) / 8388608f
        C.ENCODING_PCM_8BIT -> (view.get(index).toInt() and 0xFF) / 128f - 1f
        else -> 0f
    }

    private fun writeSample(view: ByteBuffer, index: Int, value: Float) {
        val x = value.coerceIn(-1f, 1f)
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> view.putFloat(index, x)
            C.ENCODING_PCM_16BIT -> view.putShort(index, (x * 32767f).toInt().toShort())
            C.ENCODING_PCM_32BIT -> view.putInt(index, (x * 2147483647f).toLong().toInt())
            C.ENCODING_PCM_24BIT -> {
                val packed = (x * 8388607f).toInt()
                view.put(index, (packed and 0xFF).toByte())
                view.put(index + 1, ((packed shr 8) and 0xFF).toByte())
                view.put(index + 2, ((packed shr 16) and 0xFF).toByte())
            }
            C.ENCODING_PCM_8BIT -> view.put(index, ((x * 127f).toInt() + 128).toByte())
        }
    }

    private fun bytesPerSample(encoding: Int): Int? = when (encoding) {
        C.ENCODING_PCM_8BIT -> 1
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT -> 3
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
        else -> null
    }

    private class Biquad(
        val b0: Float,
        val b1: Float,
        val b2: Float,
        val a1: Float,
        val a2: Float,
    )

    private class BiquadState {
        private var x1 = 0f
        private var x2 = 0f
        private var y1 = 0f
        private var y2 = 0f

        fun process(x: Float, c: Biquad): Float {
            val y = c.b0 * x + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }

        fun reset() {
            x1 = 0f
            x2 = 0f
            y1 = 0f
            y2 = 0f
        }
    }

    private companion object {
        const val TWO_PI = 6.2831855f
    }
}
