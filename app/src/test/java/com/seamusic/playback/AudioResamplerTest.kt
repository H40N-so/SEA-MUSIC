package com.seamusic.playback

import com.seamusic.playback.dsp.AudioResampler
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Correctness of the app-side resampler: a 1 kHz tone captured at 44.1 kHz must
 * come out of a 44.1 -> 96 kHz conversion still at 1 kHz, with no obvious alias
 * or image left behind. The checks are plain Kotlin (a Goertzel filter), so the
 * test needs no new dependency and runs on the JVM like the other unit tests.
 */
class AudioResamplerTest {

    private val inputRate = 44_100
    private val outputRate = 96_000
    private val toneHz = 1_000.0

    @Test
    fun `one kilohertz tone survives 44_1 to 96 kHz conversion`() {
        val seconds = 0.5
        val inputFrames = (inputRate * seconds).toInt()
        val input = FloatArray(inputFrames)
        for (i in 0 until inputFrames) {
            input[i] = sin(2.0 * PI * toneHz * i / inputRate).toFloat()
        }

        val resampler = AudioResampler()
        assertTrue(resampler.configure(inputRate, outputRate, channelCount = 1))
        assertTrue(resampler.isActive)

        val produced = resampler.process(input, inputFrames)
        val output = resampler.outputBuffer
        // A rational 320/147 ratio over ~0.5 s: the tail is held back, so allow slack.
        val expected = (inputFrames.toLong() * outputRate / inputRate).toInt()
        assertTrue("produced $produced, expected about $expected", produced > expected - 64)

        // A 24000-sample slice at 96 kHz holds exactly 250 cycles of 1 kHz, so a
        // plain rectangular DFT has the tone on bin 250 and zero leakage elsewhere.
        val signal = FloatArray(24000) { output[produced / 4 + it] }
        val toneBin = 250

        val peakBin = peakBinAround(signal, toneBin, radius = 50)
        assertEquals(
            "peak bin was $peakBin (${peakBin * outputRate.toDouble() / signal.size} Hz)",
            toneBin,
            peakBin,
        )

        val rms = kotlin.math.sqrt(signal.sumOf { (it * it).toDouble() } / signal.size)
        assertTrue("rms was $rms", abs(rms - 0.7071) < 0.02)

        val aliasRatio = aliasEnergyRatio(signal, toneBin)
        assertTrue("alias energy ratio was $aliasRatio", aliasRatio < 0.01)
    }

    @Test
    fun `equal rates stay in passthrough`() {
        val resampler = AudioResampler()
        assertEquals(false, resampler.configure(48_000, 48_000, channelCount = 2))
        assertEquals(false, resampler.isActive)
        assertEquals(0, resampler.process(FloatArray(16), 8))
    }

    /** Energy at a single DFT bin (rectangular window; exact when on-bin). */
    private fun binPower(signal: FloatArray, bin: Int): Double {
        val n = signal.size
        val omega = 2.0 * PI * bin / n
        var re = 0.0
        var im = 0.0
        for (i in 0 until n) {
            val a = omega * i
            re += signal[i] * kotlin.math.cos(a)
            im += signal[i] * sin(a)
        }
        return sqrt(re * re + im * im) / n
    }

    private fun peakBinAround(signal: FloatArray, center: Int, radius: Int): Int {
        var best = center
        var bestPower = -1.0
        for (bin in (center - radius)..(center + radius)) {
            if (bin <= 0 || bin >= signal.size / 2) continue
            val power = binPower(signal, bin)
            if (power > bestPower) {
                bestPower = power
                best = bin
            }
        }
        return best
    }

    /** Energy at every other bin, relative to the tone's own bin. */
    private fun aliasEnergyRatio(signal: FloatArray, toneBin: Int): Double {
        val tonePower = binPower(signal, toneBin)
        var elsewhere = 0.0
        for (bin in 1 until signal.size / 2) {
            if (abs(bin - toneBin) <= 1) continue
            elsewhere += binPower(signal, bin)
        }
        return if (tonePower <= 0.0) Double.MAX_VALUE else elsewhere / tonePower
    }
}
