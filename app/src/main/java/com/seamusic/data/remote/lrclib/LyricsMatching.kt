package com.seamusic.data.remote.lrclib

import com.seamusic.domain.model.Song
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/** Junk commonly baked into file names that must not reach the search query. */
private val JUNK_PATTERNS = listOf(
    Regex("""\s*[\(\[]\s*(official\s*)?(music\s*)?video\s*[\)\]]""", RegexOption.IGNORE_CASE),
    Regex("""\s*[\(\[]\s*official\s*lyric\s*video\s*[\)\]]""", RegexOption.IGNORE_CASE),
    Regex("""\s*[\(\[]\s*lyric\s*video\s*[\)\]]""", RegexOption.IGNORE_CASE),
    Regex("""\s*[\(\[]\s*audio\s*[\)\]]""", RegexOption.IGNORE_CASE),
    Regex("""\s*[\(\[]\s*remaster(ed)?(\s+\d{4})?\s*[\)\]]""", RegexOption.IGNORE_CASE),
    Regex("""\s*-\s*remaster(ed)?(\s+\d{4})?""", RegexOption.IGNORE_CASE),
    Regex("""\s*[\(\[]\s*(feat|ft)\.?\s[^\)\]]*[\)\]]""", RegexOption.IGNORE_CASE),
    Regex("""\s*[\(\[]\s*(hd|hq|320\s*kbps|official)\s*[\)\]]""", RegexOption.IGNORE_CASE),
)

private val TRACK_NUMBER_PREFIX = Regex("""^\s*\d{1,3}[\s._)\]-]+""")
private val FILE_EXTENSION = Regex("""\.(mp3|flac|m4a|aac|ogg|opus|wav|wma)$""", RegexOption.IGNORE_CASE)

/**
 * A usable title for LRCLIB. Embedded tags win; when they look like a file name
 * (underscores, extension, track-number prefix) we derive a cleaned title from
 * the file name instead.
 */
fun cleanTitle(song: Song): String {
    val tagged = song.title.trim()
    val fromFile = FILE_EXTENSION
        .replace(song.displayName.substringBeforeLast('.', song.displayName), " ")
    val source = if (tagged.isBlank() || looksLikeFileName(tagged)) fromFile else tagged
    return stripJunk(source)
}

/** Normalises text for comparison: lower-case, no diacritics, no punctuation. */
fun normalizeForMatch(value: String): String {
    val withoutDiacritics = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    return withoutDiacritics
        .lowercase(Locale.ROOT)
        .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
        .trim()
}

/**
 * Scores one search candidate. Higher is better. Returns null when the entry
 * cannot be used at all (instrumental or a title that does not match).
 */
fun scoreCandidate(song: Song, candidate: LrclibTrack): Int? {
    if (candidate.instrumental) return null
    if (candidate.syncedLyrics.isNullOrBlank() && candidate.plainLyrics.isNullOrBlank()) return null

    val title = normalizeForMatch(cleanTitle(song))
    val candidateTitle = normalizeForMatch(candidate.trackName.orEmpty())
    if (title.isBlank() || candidateTitle.isBlank()) return null

    val titleScore = when {
        candidateTitle == title -> 60
        candidateTitle.contains(title) || title.contains(candidateTitle) -> 25
        else -> return null
    }

    val artist = normalizeForMatch(song.artist)
    val candidateArtist = normalizeForMatch(candidate.artistName.orEmpty())
    val artistScore = when {
        artist.isBlank() || candidateArtist.isBlank() -> 0
        candidateArtist == artist -> 35
        candidateArtist.contains(artist) || artist.contains(candidateArtist) -> 15
        else -> -25
    }

    val albumScore = if (
        song.album.isNotBlank() &&
        normalizeForMatch(song.album) == normalizeForMatch(candidate.albumName.orEmpty())
    ) {
        10
    } else {
        0
    }

    val durationScore = when (val diff = durationDifferenceSeconds(song, candidate)) {
        null -> 0
        in 0.0..2.0 -> 25
        in 2.0..5.0 -> 10
        else -> -30
    }

    val syncedScore = when {
        candidate.syncedLyrics?.contains('<') == true -> 20
        !candidate.syncedLyrics.isNullOrBlank() -> 15
        else -> 0
    }

    return titleScore + artistScore + albumScore + durationScore + syncedScore
}

/** Difference between the local track length and the candidate's, in seconds. */
fun durationDifferenceSeconds(song: Song, candidate: LrclibTrack): Double? {
    val candidateDuration = candidate.duration ?: return null
    if (song.durationMs <= 0L) return null
    return abs(candidateDuration - song.durationMs / 1_000.0)
}

/**
 * Picks the best candidate. Entries more than 5 s off are only used when no
 * closer entry exists, and synced/enhanced lyrics win ties.
 */
fun pickBestCandidate(song: Song, candidates: List<LrclibTrack>): LrclibTrack? {
    val scored = candidates.mapNotNull { candidate ->
        scoreCandidate(song, candidate)?.let { candidate to it }
    }
    if (scored.isEmpty()) return null
    val close = scored.filter { (candidate, _) ->
        val diff = durationDifferenceSeconds(song, candidate)
        diff == null || diff <= 5.0
    }
    val pool = close.ifEmpty { scored }
    return pool.maxByOrNull { (_, score) -> score }?.first
}

private fun looksLikeFileName(value: String): Boolean =
    value.contains('_') ||
        FILE_EXTENSION.containsMatchIn(value) ||
        TRACK_NUMBER_PREFIX.containsMatchIn(value)

private fun stripJunk(value: String): String {
    var cleaned = value
    JUNK_PATTERNS.forEach { pattern -> cleaned = pattern.replace(cleaned, " ") }
    cleaned = TRACK_NUMBER_PREFIX.replace(cleaned, "")
    cleaned = cleaned.replace('_', ' ')
    return cleaned.replace(Regex("\\s+"), " ").trim()
}
