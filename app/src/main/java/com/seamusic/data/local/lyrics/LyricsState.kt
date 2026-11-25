package com.seamusic.data.local.lyrics

import com.seamusic.domain.model.LyricLine

/**
 * Pure, testable helpers for the lyrics panel state machine.
 *
 * Keeping these out of Compose lets the "current line", "gap insertion" and
 * "seek target" rules be verified on the JVM without a device.
 */
object LyricsState {

    /** Last line index whose startMs <= positionMs, or -1 before the first line. */
    fun currentLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    /** Insert a ♪ marker before any line whose gap from the previous line exceeds the threshold. */
    fun needsGapMarker(previousEndMs: Long?, currentStartMs: Long, thresholdMs: Long = 5_000L): Boolean {
        if (previousEndMs == null) return false
        return (currentStartMs - previousEndMs) > thresholdMs
    }

    /** Seek target = line start + sync offset, clamped to >= 0. */
    fun seekTargetMs(lineStartMs: Long, syncOffsetMs: Long): Long =
        (lineStartMs + syncOffsetMs).coerceAtLeast(0L)

    /**
     * State after a tap: the tapped index becomes the current index immediately,
     * so the previous line never flashes.
     */
    fun tappedLineBecomesCurrent(tappedIndex: Int, currentIndex: Int): Int =
        if (tappedIndex >= 0) tappedIndex else currentIndex
}
