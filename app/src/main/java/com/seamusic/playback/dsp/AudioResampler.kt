package com.seamusic.playback.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Streaming rational-ratio sample-rate converter (polyphase windowed-sinc, Kaiser
 * window), pure Kotlin on purpose: no android imports, so it can be unit-tested
 * on the JVM.
 *
 * One instance is reused for the whole playback session. [configure] rebuilds the
 * phase table whenever the source/target rates change, [process] streams interleaved
 * float frames through a short history buffer, and [reset] re-primes that buffer so
 * a seek starts clean. The converter is allocation-free once the buffers have grown.
 *
 * The ratio is reduced to L/M (output/input) and expressed as L polyphase branches;
 * each output sample reads [TAPS] input taps around its fractional position. The
 * prototype low-pass is normalised per phase so every branch has unity DC gain.
 */
class AudioResampler {

    /** True once [configure] has set up a real conversion (in != out). */
    var isActive: Boolean = false
        private set

    /** Interleaved output produced by the last [process] call. */
    var outputBuffer: FloatArray = FloatArray(0)
        private set

    private var channels = 2
    private var phases = 1
    private var step = 1
    private var taps = 0
    private var weights = FloatArray(0)

    private var history = FloatArray(0)
    private var historyFrames = 0
    private var historyStartAbs = 0L
    private var nextOut = 0L

    /**
     * Sets up the converter for [inputRate] -> [outputRate] on [channelCount] interleaved
     * channels. Returns true when a conversion will actually run; equal rates (or an
     * unreasonable ratio) leave it in passthrough and return false.
     */
    fun configure(inputRate: Int, outputRate: Int, channelCount: Int): Boolean {
        channels = channelCount.coerceAtLeast(1)
        if (inputRate <= 0 || outputRate <= 0 || inputRate == outputRate) {
            isActive = false
            taps = 0
            historyFrames = 0
            historyStartAbs = 0L
            nextOut = 0L
            return false
        }
        val g = gcd(inputRate, outputRate)
        val l = outputRate / g
        val m = inputRate / g
        if (l > MAX_PHASES) {
            isActive = false
            taps = 0
            return false
        }
        phases = l
        step = m
        taps = TAPS
        buildWeights()
        isActive = true
        reset()
        return true
    }

    /** Re-primes the history with silence so the next [process] starts a fresh stream. */
    fun reset() {
        if (taps == 0) {
            historyFrames = 0
            historyStartAbs = 0L
            nextOut = 0L
            return
        }
        val prime = taps / 2
        ensureHistory(prime)
        java.util.Arrays.fill(history, 0, prime * channels, 0f)
        historyFrames = prime
        historyStartAbs = -prime.toLong()
        nextOut = 0L
    }

    /**
     * Feeds [inputFrames] interleaved frames from [input] and returns how many output
     * frames landed in [outputBuffer]. Only whole output frames that have all their
     * taps available are produced; the tail is kept for the next call.
     */
    fun process(input: FloatArray, inputFrames: Int): Int {
        if (!isActive || inputFrames <= 0) return 0
        append(input, inputFrames)

        val half = taps / 2
        val lastAbs = historyStartAbs + historyFrames - 1
        var produced = 0
        while (true) {
            val posNum = nextOut * step
            val center = posNum / phases
            val phase = (posNum - center * phases).toInt()
            if (center + half > lastAbs) break
            val base = center - (half - 1)
            val wBase = phase * taps
            val localBase = (base - historyStartAbs).toInt()
            ensureOutput(produced + 1)
            for (c in 0 until channels) {
                var acc = 0f
                for (j in 0 until taps) {
                    acc += history[(localBase + j) * channels + c] * weights[wBase + j]
                }
                outputBuffer[produced * channels + c] = acc
            }
            produced++
            nextOut++
        }
        trim()
        return produced
    }

    private fun append(input: FloatArray, frames: Int) {
        val needed = (historyFrames + frames) * channels
        if (history.size < needed) {
            history = history.copyOf(maxOf(needed, history.size * 2, 1024))
        }
        System.arraycopy(input, 0, history, historyFrames * channels, frames * channels)
        historyFrames += frames
    }

    private fun trim() {
        val half = taps / 2
        val posNum = nextOut * step
        val center = posNum / phases
        val minNeeded = center - (half - 1)
        val drop = (minNeeded - historyStartAbs).toInt()
        if (drop > 0 && drop <= historyFrames) {
            val remaining = historyFrames - drop
            if (remaining > 0) {
                System.arraycopy(
                    history, drop * channels, history, 0, remaining * channels,
                )
            }
            historyFrames = remaining
            historyStartAbs += drop
        }
    }

    private fun ensureHistory(frames: Int) {
        val needed = frames * channels
        if (history.size < needed) {
            history = FloatArray(maxOf(needed, 1024))
        }
    }

    private fun ensureOutput(frames: Int) {
        val needed = frames * channels
        if (outputBuffer.size < needed) {
            outputBuffer = outputBuffer.copyOf(maxOf(needed, outputBuffer.size * 2, 1024))
        }
    }

    private fun buildWeights() {
        val table = FloatArray(phases * taps)
        // Interpolation kernel cutoff, in cycles per *input* sample: the input
        // Nyquist (0.5) when upsampling, the lower output Nyquist when downsampling.
        val fc = 0.5 * min(1.0, phases.toDouble() / step)
        val beta = KAISER_BETA
        val i0Beta = besselI0(beta)
        val half = taps / 2
        var total = 0.0
        for (p in 0 until phases) {
            val frac = p.toDouble() / phases
            for (j in 0 until taps) {
                val d = frac + (half - 1) - j
                val x = 2.0 * fc * d
                val sinc = if (abs(x) < 1e-9) 1.0 else sin(PI * x) / (PI * x)
                val r = d / half.toDouble()
                val window = if (abs(r) >= 1.0) {
                    0.0
                } else {
                    besselI0(beta * sqrt(1.0 - r * r)) / i0Beta
                }
                val v = 2.0 * fc * sinc * window
                table[p * taps + j] = v.toFloat()
                total += v
            }
        }
        // One global scale so the average branch has unity DC gain; per-branch
        // sums must stay unequal or the phase variation (and so the response)
        // would be flattened.
        if (abs(total) > 1e-9) {
            val scale = phases / total
            for (i in table.indices) table[i] = (table[i] * scale).toFloat()
        }
        weights = table
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = a
        var y = b
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return if (x == 0) 1 else abs(x)
    }

    /** Modified Bessel function of the first kind, order 0 (series expansion). */
    private fun besselI0(x: Double): Double {
        var sum = 1.0
        var term = 1.0
        val half = x / 2.0
        var k = 1
        while (k < 64) {
            term *= (half / k) * (half / k)
            sum += term
            if (term < 1e-12) break
            k++
        }
        return sum
    }

    private companion object {
        const val TAPS = 32
        const val KAISER_BETA = 8.6
        const val MAX_PHASES = 4096
    }
}
