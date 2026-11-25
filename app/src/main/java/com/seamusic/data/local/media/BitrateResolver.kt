package com.seamusic.data.local.media

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import androidx.media3.common.C
import androidx.media3.common.Format
import com.seamusic.core.util.audioContentUri
import com.seamusic.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Single source of truth for a track's bitrate. Every screen (Output Audio,
 * Song info, quality card) goes through [resolve] so the number can never
 * disagree between them.
 */
class BitrateResolver(private val context: Context) {

    data class Result(val kbps: Int, val isAverage: Boolean)

    private data class CacheEntry(val durationMs: Long, val result: Result?, val priority: Int)

    private val cache = ConcurrentHashMap<Long, CacheEntry>()

    suspend fun resolve(
        mediaId: Long? = null,
        song: Song? = null,
        formatAverageBitrateKbps: Int? = null,
        formatBitrateKbps: Int? = null,
        formatPeakBitrateKbps: Int? = null,
        extractorBitrateKbps: Int = 0,
        playerDurationMs: Long? = null,
        force: Boolean = false,
    ): Result? = withContext(Dispatchers.IO) {
        val durationInput = when {
            playerDurationMs != null && playerDurationMs > 0L && playerDurationMs != C.TIME_UNSET ->
                playerDurationMs
            (song?.durationMs ?: 0L) > 0L -> song!!.durationMs
            else -> 0L
        }

        val availablePriority = when {
            (formatAverageBitrateKbps ?: 0) > 0 || (formatBitrateKbps ?: 0) > 0 || (formatPeakBitrateKbps ?: 0) > 0 -> 1
            extractorBitrateKbps > 0 -> 2
            else -> 4
        }
        if (!force && mediaId != null) {
            val entry = cache[mediaId]
            if (entry != null && entry.result != null) {
                val durationOk = !entry.result.isAverage || durationInput <= 0L || entry.durationMs == durationInput
                if (entry.priority <= availablePriority && durationOk) {
                    return@withContext entry.result
                }
            }
        }

        val (result, priority) = compute(
            mediaId = mediaId,
            song = song,
            formatAverageBitrateKbps = formatAverageBitrateKbps,
            formatBitrateKbps = formatBitrateKbps,
            formatPeakBitrateKbps = formatPeakBitrateKbps,
            extractorBitrateKbps = extractorBitrateKbps,
            durationInput = durationInput,
            availablePriority = availablePriority,
        )

        if (mediaId != null) {
            cache[mediaId] = CacheEntry(durationMs = durationInput, result = result, priority = priority)
        }
        result
    }

    private fun compute(
        mediaId: Long?,
        song: Song?,
        formatAverageBitrateKbps: Int?,
        formatBitrateKbps: Int?,
        formatPeakBitrateKbps: Int?,
        extractorBitrateKbps: Int,
        durationInput: Long,
        availablePriority: Int,
    ): Pair<Result?, Int> {
        // a. Format.averageBitrate
        formatAverageBitrateKbps?.takeIf { it > 0 }?.let {
            return Result(it, false) to 1
        }
        // b. Format.bitrate / peakBitrate
        formatBitrateKbps?.takeIf { it > 0 }?.let {
            return Result(it, false) to 1
        }
        formatPeakBitrateKbps?.takeIf { it > 0 }?.let {
            return Result(it, false) to 1
        }
        // c. MediaExtractor / MediaMetadataRetriever KEY_BIT_RATE
        if (extractorBitrateKbps > 0) {
            return Result(extractorBitrateKbps, false) to 2
        }
        if (mediaId != null) {
            val uri = audioContentUri(mediaId)
            // MediaExtractor
            runCatching {
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(context, uri, null)
                    val audioTrack = (0 until extractor.trackCount).firstOrNull { index ->
                        extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)
                            ?.startsWith("audio/") == true
                    }
                    if (audioTrack != null) {
                        val format = extractor.getTrackFormat(audioTrack)
                        if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            val v = format.getInteger(MediaFormat.KEY_BIT_RATE) / 1_000
                            if (v > 0) return Result(v, false) to 2
                        }
                    }
                } finally {
                    extractor.release()
                }
            }
            // MediaMetadataRetriever
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val raw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    val v = raw?.toIntOrNull()
                    if (v != null && v > 0) return Result(v / 1_000, false) to 2
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }

        // d. average: file size * 8 / duration
        val size = song?.sizeBytes?.takeIf { it > 0L }
            ?: mediaId?.let { sizeOf(it) }
            ?: 0L
        val durationMs = durationInput.takeIf { it > 0L }
            ?: mediaId?.let { durationOf(it) }
            ?: 0L
        if (size > 0L && durationMs > 0L) {
            val kbps = (size.toDouble() * 8.0 / durationMs).roundToInt()
            if (kbps > 0) return Result(kbps, true) to 4
        }
        return null to availablePriority
    }

    private fun sizeOf(mediaId: Long): Long {
        val uri = audioContentUri(mediaId)
        // MediaStore SIZE
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Audio.Media.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                    if (idx >= 0) {
                        val v = cursor.getLong(idx)
                        if (v > 0L) return v
                    }
                }
            }
        }
        // AssetFileDescriptor
        runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                val len = afd.length
                if (len > 0L) return len
            }
        }
        return 0L
    }

    private fun durationOf(mediaId: Long): Long {
        val uri = audioContentUri(mediaId)
        // MediaStore DURATION
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Audio.Media.DURATION),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                    if (idx >= 0) {
                        val v = cursor.getLong(idx)
                        if (v > 0L) return v
                    }
                }
            }
        }
        // MediaMetadataRetriever
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val raw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                val v = raw?.toLongOrNull()
                if (v != null && v > 0L) return v
            } finally {
                runCatching { retriever.release() }
            }
        }
        return 0L
    }

    companion object {
        // Expose Format.NO_VALUE equivalent for callers that only have raw ints.
        val NO_VALUE: Int = Format.NO_VALUE
    }
}
