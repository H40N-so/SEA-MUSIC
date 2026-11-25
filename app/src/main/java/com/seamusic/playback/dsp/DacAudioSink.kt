package com.seamusic.playback.dsp

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Voices every decoded buffer on its way to the real sink, and (when the user asked
 * for it) resamples it to a different output rate first.
 *
 * Decorating the sink — rather than installing an [androidx.media3.common.audio.AudioProcessor]
 * — is deliberate. With float output enabled, `DefaultAudioSink` skips the whole
 * user audio-processor chain, so this is the only seam that still sees 24-bit /
 * 96 kHz material. The voicing itself is format preserving: whatever the decoder
 * produced is what leaves, just shaped. Resampling is opt-in and only changes the
 * sample rate reported downstream, so the real AudioTrack opens at the chosen rate.
 *
 * The decoder's buffer is **read-only** (`MediaCodec.getOutputBuffer` hands back
 * a read-only view), so the work cannot happen in place. Each buffer is copied
 * into a reusable direct buffer, voiced there, (optionally) resampled, and that
 * copy is what the delegate reads. Reusing the scratch buffers keeps the audio
 * thread allocation free once it has seen the largest chunk.
 */
internal class DacAudioSink(
    delegate: AudioSink,
    private val engine: DacDspEngine,
    private val rateController: OutputRateController,
) : ForwardingAudioSink(delegate) {

    /** Writable stand-in for the decoder's read-only view; grown, then reused. */
    private var scratch: ByteBuffer? = null

    /** Resampled bytes handed to the delegate when conversion is active. */
    private var resampled: ByteBuffer? = null

    /** Interleaved float scratch feeding the resampler. */
    private var floatIn = FloatArray(0)

    private val resampler = AudioResampler()
    private var resampling = false
    private var outputRate = 0

    private var channels = 2
    private var encoding = C.ENCODING_PCM_16BIT
    private var bytesPerSample = 2

    /**
     * The copy currently with the delegate, and the decoder buffer it came
     * from. The sink is allowed to accept a buffer only partially and then be
     * handed the same buffer again; the audio in it has already been processed by
     * then, so it must not be processed twice.
     */
    private var pending: ByteBuffer? = null
    private var pendingSource: ByteBuffer? = null

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        pending = null
        pendingSource = null
        val format = audioSinkConfig.format
        val sourceRate = format.sampleRate
        channels = format.channelCount
        encoding = format.pcmEncoding
        bytesPerSample = bytesPerSample(encoding)

        // Voicing always runs at the decoder's own rate, exactly as before.
        engine.prepare(sourceRate, channels, encoding)

        val target = rateController.targetRateHz
        resampling = target != null &&
            target != sourceRate &&
            bytesPerSample > 0 &&
            resampler.configure(sourceRate, target, channels)
        outputRate = if (resampling) target!! else sourceRate

        val forwarded = if (resampling) {
            val newFormat = format.buildUpon().setSampleRate(outputRate).build()
            buildConfig(audioSinkConfig, newFormat)
        } else {
            audioSinkConfig
        }
        super.configure(forwarded)
    }

    /** Rebuilds the sink config around a new format, copying the fields we cannot set. */
    private fun buildConfig(
        source: AudioSink.AudioSinkConfig,
        format: Format,
    ): AudioSink.AudioSinkConfig {
        val builder = AudioSink.AudioSinkConfig.Builder(format)
            .setPreferredBufferSizeOverride(source.preferredBufferSizeOverride)
        val channelMapping = source.outputChannelMapping
        if (channelMapping != null && !channelMapping.isEmpty) {
            builder.setOutputChannelMapping(channelMapping)
        }
        source.timeline?.let { builder.setTimeline(it) }
        source.mediaPeriodId?.let { builder.setMediaPeriodId(it) }
        return builder.build()
    }

    override fun handleBuffer(
        buffer: ByteBuffer,
        presentationTimeUs: Long,
        encodedAccessUnitCount: Int,
    ): Boolean {
        val voiced = if (buffer === pendingSource && pending != null) {
            pending!!
        } else {
            val copy = copyOf(buffer)
            engine.process(copy, copy.position(), copy.limit())
            val out = if (resampling) resample(copy) else copy
            pending = out
            pendingSource = buffer
            out
        }
        val consumed = super.handleBuffer(voiced, presentationTimeUs, encodedAccessUnitCount)
        if (consumed) {
            pending = null
            pendingSource = null
        }
        return consumed
    }

    /** Converts the voiced buffer to float, resamples it, and packs it back. */
    private fun resample(source: ByteBuffer): ByteBuffer {
        val frameSize = bytesPerSample * channels
        val sourceFrames = source.remaining() / frameSize
        val floatCount = sourceFrames * channels
        if (floatIn.size < floatCount) floatIn = FloatArray(floatCount)

        val view = source.duplicate().order(ByteOrder.nativeOrder())
        view.position(source.position())
        for (i in 0 until floatCount) {
            floatIn[i] = readSample(view, view.position() + i * bytesPerSample)
        }

        val produced = resampler.process(floatIn, sourceFrames)
        val outBytes = produced * frameSize
        var target = resampled
        if (target == null || target.capacity() < outBytes) {
            target = ByteBuffer.allocateDirect(outBytes).order(ByteOrder.nativeOrder())
            resampled = target
        }
        target.clear()
        val out = target.duplicate().order(ByteOrder.nativeOrder())
        val samples = resampler.outputBuffer
        for (i in 0 until produced * channels) {
            writeSample(out, i * bytesPerSample, samples[i])
        }
        target.limit(outBytes)
        target.position(0)
        return target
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

    private fun bytesPerSample(encoding: Int): Int = when (encoding) {
        C.ENCODING_PCM_8BIT -> 1
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT -> 3
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
        else -> 0
    }

    /** Copies the decoder's read-only view into a writable, reusable direct buffer. */
    private fun copyOf(buffer: ByteBuffer): ByteBuffer {
        val size = buffer.remaining()
        var target = scratch
        if (target == null || target.capacity() < size) {
            target = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
            scratch = target
        }
        target.clear()
        target.put(buffer.duplicate())
        target.flip()
        return target
    }

    override fun flush() {
        pending = null
        pendingSource = null
        engine.reset()
        resampler.reset()
        super.flush()
    }

    override fun reset() {
        pending = null
        pendingSource = null
        engine.reset()
        resampler.reset()
        super.reset()
    }
}

/**
 * Hands the audio renderer a voiced [AudioSink]. [buildAudioSink] is the single
 * seam Media3 exposes here, and overriding it keeps the rest of the default
 * renderer wiring untouched.
 */
internal class DacRenderersFactory(
    context: Context,
    private val engine: DacDspEngine,
    private val rateController: OutputRateController,
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink? {
        val sink = super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams)
            ?: return null
        return DacAudioSink(sink, engine, rateController)
    }
}
