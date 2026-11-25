package com.seamusic.data.local.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesAndOrdersLines() {
        val lines = parseLrc(
            """
            [00:12.00]Second line
            [00:05.50]First line
            [01:02.25]Third line
            """.trimIndent(),
        )

        assertEquals(3, lines.size)
        assertEquals(5_500L, lines[0].timeMs)
        assertEquals("First line", lines[0].text)
        assertEquals(12_000L, lines[1].timeMs)
        assertEquals(62_250L, lines[2].timeMs)
        assertEquals("Third line", lines[2].text)
    }

    @Test
    fun expandsMultipleTimestampsOnOneLine() {
        val lines = parseLrc("[00:10.00][00:20.00]Chorus")

        assertEquals(2, lines.size)
        assertEquals(10_000L, lines[0].timeMs)
        assertEquals(20_000L, lines[1].timeMs)
        assertEquals("Chorus", lines[1].text)
    }

    @Test
    fun ignoresMetadataAndMalformedLines() {
        val lines = parseLrc(
            """
            [ar:Some Artist]
            [ti:Some Title]
            [by:Somebody]
            not a timed line
            [00:03.00]Real line
            """.trimIndent(),
        )

        assertEquals(1, lines.size)
        assertEquals("Real line", lines[0].text)
    }

    @Test
    fun appliesOffsetHeader() {
        // A positive offset pulls lyrics earlier, a negative one pushes them later.
        assertEquals(9_500L, parseLrc("[offset:500]\n[00:10.00]Earlier")[0].timeMs)
        assertEquals(10_500L, parseLrc("[offset:-500]\n[00:10.00]Later")[0].timeMs)
    }

    @Test
    fun toleratesFractionVariantsAndBlankInput() {
        assertEquals(1_200L, parseLrc("[00:01.2]x")[0].timeMs)
        assertEquals(1_230L, parseLrc("[00:01.23]x")[0].timeMs)
        assertEquals(1_234L, parseLrc("[00:01.234]x")[0].timeMs)
        assertTrue(parseLrc("").isEmpty())
        assertTrue(parseLrc("   ").isEmpty())
    }
}

// ---- Enhanced LRC / sanitizer ------------------------------------------------

class EnhancedLrcTest {

    @Test
    fun wordTimingsNeverLeakIntoText() {
        val raw = "[00:29.89]<00:29.89> Watch <00:30.13> <00:30.17> the " +
            "<00:30.41>   <00:30.59> sunrise <00:31.38>   <00:31.43> along <00:32.03>"
        val lines = parseLrc(raw, trackDurationMs = 200_000L)

        assertEquals(1, lines.size)
        val line = lines[0]
        assertEquals("Watch the sunrise along", line.text)
        assertTrue(!line.text.contains('<') && !line.text.contains('['))

        val words = line.words.orEmpty()
        assertEquals(listOf("Watch", "the", "sunrise", "along"), words.map { it.text })
        assertEquals(29_890L, words[0].startMs)
        assertEquals(30_170L, words[0].endMs)
        assertEquals(30_170L, words[1].startMs)
        assertEquals(30_590L, words[1].endMs)
        assertEquals(32_030L, words.last().endMs)
    }

    @Test
    fun syllableSegmentsWithoutWhitespaceAreJoined() {
        val line = parseLrc("[00:01.00]<00:01.00>Hel<00:01.20>lo <00:01.50>world")[0]
        assertEquals("Hello world", line.text)
        assertEquals(listOf("Hello", "world"), line.words.orEmpty().map { it.text })
    }

    @Test
    fun handlesCrLfAndBom() {
        val raw = "\uFEFF[00:01.00]One\r\n[00:02.00]Two\r\n"
        val lines = parseLrc(raw)
        assertEquals(listOf("One", "Two"), lines.map { it.text })
    }

    @Test
    fun multipleLineTagsExpandWithWordTimings() {
        val lines = parseLrc("[00:10.00][00:20.00]<00:10.00>Hello <00:10.50>world")
        assertEquals(2, lines.size)
        assertEquals("Hello world", lines[0].text)
        assertEquals("Hello world", lines[1].text)
        assertEquals(10_000L, lines[0].startMs)
        assertEquals(20_000L, lines[1].startMs)
    }

    @Test
    fun sanitizerRemovesAnyRemainingTimingTags() {
        assertEquals(
            "Watch the sunrise",
            sanitizeLyricText("<00:29.89> Watch [00:30.13]the <00:30.59>sunrise"),
        )
    }

    @Test
    fun plainLyricsStillParse() {
        val lines = parseLrc("[00:05.00]Just a plain line")
        assertEquals("Just a plain line", lines[0].text)
        assertTrue(lines[0].words.isNullOrEmpty())
    }
}
