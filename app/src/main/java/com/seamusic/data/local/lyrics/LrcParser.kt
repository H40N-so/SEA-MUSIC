package com.seamusic.data.local.lyrics

import com.seamusic.domain.model.LyricLine
import com.seamusic.domain.model.LyricWord

/**
 * A shared `mm:ss`, `mm:ss.xx`, `mm:ss:xx` or `hh:mm:ss.xx` pattern. The
 * optional third group plus the optional fraction lets us distinguish the two
 * three-part forms: `[01:02:03]` is `mm:ss:frac`, while `[01:02:03.45]` is
 * `hh:mm:ss.frac`.
 */
private const val TIME_CORE = """(\d{1,3}):(\d{1,2})(?::(\d{1,2}))?(?:[.:](\d{1,3}))?"""

/** A line tag such as `[00:29.89]`. */
private val LINE_TAG = Regex("""\[$TIME_CORE]""")

/** An enhanced-LRC word tag such as `<00:29.89>`. */
private val WORD_TAG = Regex("""<$TIME_CORE>""")

/** The `[offset:+/-ms]` header LRC files use to nudge every timestamp. */
private val OFFSET_TAG = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

/** Any timing tag that might still survive in a string, used by the sanitizer. */
private val ANY_LINE_TAG = Regex("""\[\s*\d{1,3}:\d{1,2}(?::\d{1,2})?(?:[.:]\d{1,3})?\s*]""")
private val ANY_WORD_TAG = Regex("""<\s*\d{1,3}:\d{1,2}(?::\d{1,2})?(?:[.:]\d{1,3})?\s*>""")

/**
 * Parses LRC text into ordered, timestamped lines.
 *
 * Supports plain LRC (`[mm:ss.xx]line`), multiple timestamps per line and the
 * enhanced LRC word format (`<mm:ss.xx>word`). Word tags never leak into the
 * returned text: [LyricLine.text] is the clean concatenation of its words.
 *
 * @param trackDurationMs when known, the last line ends at the track end
 *   instead of `start + 5 s`.
 * @param syncOffsetMs a per-song manual offset applied on top of `[offset:]`.
 */
fun parseLrc(
    raw: String,
    trackDurationMs: Long? = null,
    syncOffsetMs: Long = 0L,
): List<LyricLine> {
    if (raw.isBlank()) return emptyList()
    val normalized = raw.removePrefix("\uFEFF")
    val headerOffset = OFFSET_TAG.find(normalized)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    val totalOffset = headerOffset + syncOffsetMs

    val entries = mutableListOf<Entry>()
    normalized.lineSequence().forEach { rawLine ->
        val line = rawLine.trimEnd('\r')
        val tags = LINE_TAG.findAll(line).toList()
        if (tags.isEmpty()) return@forEach

        val body = line.substring(tags.last().range.last + 1)
        val words = parseWords(body, totalOffset)
        val lineText = if (words != null) {
            words.joinToString(" ") { it.text }
        } else {
            sanitizeLyricText(body)
        }

        val starts = tags.mapNotNull { tag ->
            parseTimeMs(tag)?.let { ms -> (ms - totalOffset).coerceAtLeast(0L) }
        }
        if (starts.isEmpty()) return@forEach
        for (start in starts) {
            entries += Entry(start, lineText, words)
        }
    }
    if (entries.isEmpty()) return emptyList()

    // Duplicate timestamps are collapsed when they carry identical text; the
    // remaining lines are sorted so out-of-order sources still sync correctly.
    val unique = mutableListOf<Entry>()
    entries.sortedBy { it.startMs }.forEach { entry ->
        val previous = unique.lastOrNull()
        if (previous != null && previous.startMs == entry.startMs && previous.text == entry.text) {
            return@forEach
        }
        unique += entry
    }

    return unique.mapIndexed { index, entry ->
        val nextStart = unique.getOrNull(index + 1)?.startMs
        val lineEnd = nextStart
            ?: trackDurationMs?.takeIf { it > entry.startMs }
            ?: (entry.startMs + DEFAULT_LINE_TAIL_MS)
        val words = entry.words?.mapIndexed { wordIndex, word ->
            val nextWordStart = entry.words.getOrNull(wordIndex + 1)?.startMs
            val end = word.endMs ?: nextWordStart ?: lineEnd
            LyricWord(word.startMs, end.coerceAtLeast(word.startMs), word.text)
        }
        LyricLine(
            startMs = entry.startMs,
            endMs = lineEnd.coerceAtLeast(entry.startMs),
            text = entry.text,
            words = words,
        )
    }
}

/** Removes any remaining `[mm:ss]` / `<mm:ss>` timing tag from display text. */
fun sanitizeLyricText(text: String): String =
    text.lineSequence()
        .map { line ->
            ANY_WORD_TAG.replace(ANY_LINE_TAG.replace(line, ""), "")
                .replace('\uFEFF', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
        }
        .joinToString("\n")
        .trim()

/**
 * Local synced lyrics are rejected when their timestamps clearly do not belong
 * to the track, so the repository can fall back to the next source.
 */
fun isValidSyncedLyrics(lines: List<LyricLine>, trackDurationMs: Long?): Boolean {
    if (lines.isEmpty()) return false
    if (trackDurationMs != null && trackDurationMs > 0L) {
        if (lines.any { it.startMs > trackDurationMs + MAX_TIMESTAMP_OVERSHOOT_MS }) return false
    }
    var previous = 0L
    var first = true
    for (line in lines) {
        if (!first && line.startMs < previous - MAX_BACKWARD_TOLERANCE_MS) return false
        previous = line.startMs
        first = false
    }
    return true
}

private data class Entry(
    val startMs: Long,
    val text: String,
    val words: List<RawWord>?,
)

private data class RawWord(
    val startMs: Long,
    var text: String,
    var endMs: Long? = null,
)

private data class Segment(val startMs: Long, val text: String)

private fun parseWords(body: String, offset: Long): List<RawWord>? {
    val matches = WORD_TAG.findAll(body).toList()
    if (matches.isEmpty()) return null

    val segments = mutableListOf<Segment>()
    matches.forEachIndexed { index, match ->
        val start = parseTimeMs(match)?.let { (it - offset).coerceAtLeast(0L) }
            ?: return@forEachIndexed
        val endIndex = matches.getOrNull(index + 1)?.range?.first ?: body.length
        segments += Segment(start, body.substring(match.range.last + 1, endIndex))
    }

    val words = mutableListOf<RawWord>()
    for (segment in segments) {
        if (segment.text.isBlank()) continue // consecutive/empty tags are ignored
        val previous = words.lastOrNull()
        val previousEndsWithSpace = previous == null ||
            previous.text.lastOrNull()?.isWhitespace() == true
        val nextStartsWithSpace = segment.text.firstOrNull()?.isWhitespace() == true
        if (previous != null && !previousEndsWithSpace && !nextStartsWithSpace) {
            // Syllables not separated by whitespace are one word.
            previous.text += segment.text
        } else {
            words += RawWord(segment.startMs, segment.text)
        }
    }

    // A trailing tag after the last word is that word's end time.
    val trailing = segments.lastOrNull()
    if (trailing != null && trailing.text.isBlank() && words.isNotEmpty()) {
        words.last().endMs = trailing.startMs
    }

    words.forEach { it.text = it.text.replace(WHITESPACE, " ").trim() }
    return words.filter { it.text.isNotEmpty() }
}

private fun parseTimeMs(match: MatchResult): Long? {
    val first = match.groupValues[1].toLongOrNull() ?: return null
    val second = match.groupValues[2].toLongOrNull() ?: return null
    val thirdRaw = match.groupValues[3]
    val fractionRaw = match.groupValues[4]
    val third = thirdRaw.toLongOrNull()
    val hasFraction = fractionRaw.isNotEmpty()

    return when {
        third != null && hasFraction ->
            ((first * 3_600L + second * 60L + third) * 1_000L) + fractionMillis(fractionRaw)

        third != null ->
            ((first * 60L + second) * 1_000L) + fractionMillis(thirdRaw)

        else ->
            ((first * 60L + second) * 1_000L) + fractionMillis(fractionRaw)
    }
}

private fun fractionMillis(fraction: String): Long = when (fraction.length) {
    0 -> 0L
    1 -> (fraction.toLongOrNull() ?: 0L) * 100L
    2 -> (fraction.toLongOrNull() ?: 0L) * 10L
    else -> fraction.take(3).toLongOrNull() ?: 0L
}

private val WHITESPACE = Regex("\\s+")
private const val DEFAULT_LINE_TAIL_MS = 5_000L
private const val MAX_TIMESTAMP_OVERSHOOT_MS = 5_000L
private const val MAX_BACKWARD_TOLERANCE_MS = 250L
