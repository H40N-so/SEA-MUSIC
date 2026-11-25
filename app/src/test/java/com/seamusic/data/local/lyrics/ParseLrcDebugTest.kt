package com.seamusic.data.local.lyrics

import com.seamusic.domain.model.LyricLine
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseLrcDebugTest {
    @Test
    fun parseRealLrc() {
        val raw = """[00:26.30] Before the story begins, is it such a sin
[00:31.15] For me to take what's mine, until the end of time"""
        val lines = parseLrc(raw, 480000L)
        println("PARSED ${lines.size} lines")
        lines.forEach { println("  ${it.startMs}ms: ${it.text}") }
        assertTrue("Should have synced lines", lines.isNotEmpty())
    }
}
