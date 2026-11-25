package com.seamusic.data.local.lyrics

import com.seamusic.domain.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsStateTest {

    private fun line(start: Long, end: Long = start + 3000L, text: String = "x") =
        LyricLine(startMs = start, endMs = end, text = text)

    @Test
    fun currentLineIndexBinarySearch() {
        val lines = listOf(line(0), line(5000), line(10000), line(15000))
        assertEquals(-1, LyricsState.currentLineIndex(lines, -1))
        assertEquals(0, LyricsState.currentLineIndex(lines, 0))
        assertEquals(0, LyricsState.currentLineIndex(lines, 2500))
        assertEquals(1, LyricsState.currentLineIndex(lines, 5000))
        assertEquals(2, LyricsState.currentLineIndex(lines, 12000))
        assertEquals(3, LyricsState.currentLineIndex(lines, 20000))
    }

    @Test
    fun gapMarkerInsertedForLongInstrumentalGaps() {
        assertEquals(false, LyricsState.needsGapMarker(null, 1000L))
        assertEquals(false, LyricsState.needsGapMarker(1000L, 3000L))
        assertEquals(true, LyricsState.needsGapMarker(1000L, 7000L))
        assertEquals(false, LyricsState.needsGapMarker(1000L, 5001L, 5000L))
        assertEquals(true, LyricsState.needsGapMarker(1000L, 6001L, 5000L))
    }

    @Test
    fun seekTargetIncludesOffset() {
        assertEquals(5000L, LyricsState.seekTargetMs(5000L, 0L))
        assertEquals(5150L, LyricsState.seekTargetMs(5000L, 150L))
        assertEquals(4850L, LyricsState.seekTargetMs(5000L, -150L))
        assertEquals(0L, LyricsState.seekTargetMs(100L, -500L))
    }

    @Test
    fun tappedLineBecomesCurrentImmediately() {
        assertEquals(3, LyricsState.tappedLineBecomesCurrent(3, 1))
        assertEquals(1, LyricsState.tappedLineBecomesCurrent(-1, 1))
        assertEquals(0, LyricsState.tappedLineBecomesCurrent(0, 5))
    }
}
