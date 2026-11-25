package com.seamusic.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class RecapFormatTest {

    @Test
    fun formatsZero() {
        assertEquals("0 dtk", formatRecapDuration(0L))
        assertEquals("0 dtk", formatRecapDuration(-100L))
    }

    @Test
    fun formatsSeconds() {
        assertEquals("42 dtk", formatRecapDuration(42_000L))
        assertEquals("59 dtk", formatRecapDuration(59_999L))
    }

    @Test
    fun formatsMinutes() {
        assertEquals("34 mnt", formatRecapDuration(34 * 60_000L))
        assertEquals("1 mnt", formatRecapDuration(60_000L))
        assertEquals("59 mnt", formatRecapDuration(59 * 60_000L))
    }

    @Test
    fun formatsHoursAndMinutesWithPadding() {
        assertEquals("2 j 15 mnt", formatRecapDuration((2 * 60 + 15) * 60_000L))
        assertEquals("13 j 05 mnt", formatRecapDuration((13 * 60 + 5) * 60_000L))
        assertEquals("1 j 00 mnt", formatRecapDuration(60 * 60_000L))
    }
}
