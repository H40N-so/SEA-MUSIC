package com.seamusic.domain.model

/** One word (or syllable group) inside an enhanced LRC line. */
data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

/** One timestamped line of a synced lyric. */
data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<LyricWord>? = null,
) {
    /** Backwards-compatible alias used by the existing scroll/tap logic. */
    val timeMs: Long get() = startMs
}

/** Where a track's lyrics ultimately came from. */
enum class LyricsSource { Sidecar, Embedded, Lrclib, None }

/**
 * Lyrics for a track. [lines] is populated only for synced lyrics; [plain]
 * carries unsynced text. Both empty means nothing was found.
 */
data class Lyrics(
    val lines: List<LyricLine> = emptyList(),
    val plain: String? = null,
    val instrumental: Boolean = false,
    val source: LyricsSource = LyricsSource.None,
) {
    val hasSynced: Boolean get() = lines.isNotEmpty()

    val isEmpty: Boolean get() = !hasSynced && plain.isNullOrBlank()
}
