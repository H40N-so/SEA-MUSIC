package com.seamusic.data.local.media

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import android.provider.MediaStore
import com.seamusic.core.util.audioContentUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Container and codec details of a single track, read straight from the file
 * header. Every field is zero/blank when the media framework could not report
 * it, so the UI can simply skip whatever is missing.
 */
data class AudioProperties(
    val codec: String = "",
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val channels: Int = 0,
    val bitsPerSample: Int = 0,
)

/**
 * Reads format information for a MediaStore audio row through [MediaExtractor],
 * which parses just the header rather than decoding the whole file, so it stays
 * cheap even for long, hi-res albums.
 */
class AudioPropertiesReader(private val context: Context) {

    // One genre lookup per track for the life of the process. An empty string
    // marks a track already checked and found to have none, so a reopened info
    // sheet never pays for the same failed query again.
    private val genreCache = ConcurrentHashMap<Long, String>()

    suspend fun readGenre(songId: Long): String? = withContext(Dispatchers.IO) {
        genreCache[songId]?.let { return@withContext it.ifBlank { null } }
        val raw = genreFromMediaStore(songId) ?: genreFromRetriever(songId)
        val cleaned = cleanGenre(raw).orEmpty()
        genreCache[songId] = cleaned
        cleaned.ifBlank { null }
    }

    /**
     * MediaStore first: it already holds the genre the system indexed. Android
     * 11 exposes it straight on the audio row; older releases keep it in the
     * per-track genres table instead.
     */
    private fun genreFromMediaStore(songId: Long): String? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Media.GENRE),
                "${MediaStore.Audio.Media._ID} = ?",
                arrayOf(songId.toString()),
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        } else {
            val uri = MediaStore.Audio.Genres.getContentUriForAudioId("external", songId.toInt())
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Audio.Genres.NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                buildList { while (cursor.moveToNext()) cursor.getString(0)?.let(::add) }
                    .joinToString(";")
                    .ifBlank { null }
            }
        }
    } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
        null
    }

    /** Second chance: the tags in the file itself, parsed by the platform. */
    private fun genreFromRetriever(songId: Long): String? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, audioContentUri(songId))
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
        } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun read(songId: Long): AudioProperties? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, audioContentUri(songId), null)
            val audioTrack = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)
                    ?.startsWith(AUDIO_PREFIX) == true
            } ?: return@withContext null

            val format = extractor.getTrackFormat(audioTrack)
            val (displayName, mimeType) = mediaStoreRow(songId)
            AudioProperties(
                codec = audioCodecLabel(displayName, format.getString(MediaFormat.KEY_MIME) ?: mimeType),
                bitrateKbps = format.intOrZero(MediaFormat.KEY_BIT_RATE) / 1_000,
                sampleRateHz = format.intOrZero(MediaFormat.KEY_SAMPLE_RATE),
                channels = format.intOrZero(MediaFormat.KEY_CHANNEL_COUNT),
                bitsPerSample = format.intOrZero(KEY_BITS_PER_SAMPLE),
            )
        } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
            null
        } finally {
            extractor.release()
        }
    }

    /**
     * The row's file name and MIME, used to name the codec by extension when the
     * extractor only reports the generic "audio/raw" for a compressed file.
     * Best-effort: any failure just leaves both null.
     */
    private fun mediaStoreRow(songId: Long): Pair<String?, String?> = try {
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.MIME_TYPE),
            "${MediaStore.Audio.Media._ID} = ?",
            arrayOf(songId.toString()),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) to cursor.getString(1) else null
        } ?: (null to null)
    } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
        null to null
    }

    private companion object {
        const val AUDIO_PREFIX = "audio/"

        // MediaFormat exposes no public constant for this key.
        const val KEY_BITS_PER_SAMPLE = "bits-per-sample"
    }
}

private fun MediaFormat.intOrZero(key: String): Int =
    if (containsKey(key)) getInteger(key) else 0

/**
 * Turns whatever the tags reported into the single line the info sheet shows:
 * trims, drops empty and "<unknown>" entries, resolves bare ID3v1 numbers to
 * their names and keeps at most three genres joined with a middle dot.
 */
internal fun cleanGenre(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    val genres = value.split(';', '/', ',', '\u0000')
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals(UNKNOWN_GENRE, ignoreCase = true) }
        .map(::genreName)
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(MAX_GENRES)
    return genres.takeIf { it.isNotEmpty() }?.joinToString(GENRE_SEPARATOR)
}

private fun genreName(raw: String): String {
    val unwrapped = raw.removeSurrounding("(", ")").trim()
    if (unwrapped.isNotEmpty() && unwrapped.all(Char::isDigit)) {
        val index = unwrapped.toIntOrNull()
        if (index != null && index in ID3V1_GENRES.indices) return ID3V1_GENRES[index]
    }
    return tidyCase(raw.trim())
}

/**
 * Only touches a tag that is uniformly cased, so "rock" and "ROCK" become
 * "Rock" while an already tidy "R&B" or "K-Pop" is left exactly as it is.
 */
private fun tidyCase(genre: String): String {
    val letters = genre.filter(Char::isLetter)
    if (letters.isEmpty()) return genre
    val uniform = letters.all(Char::isUpperCase) || letters.all(Char::isLowerCase)
    if (!uniform) return genre
    return genre.split(' ').joinToString(" ") { word -> tidyWord(word) }
}

private fun tidyWord(word: String): String {
    ACRONYMS[word.lowercase()]?.let { return it }
    val builder = StringBuilder(word.length)
    var startOfWord = true
    for (character in word) {
        if (character.isLetter()) {
            builder.append(if (startOfWord) character.uppercaseChar() else character.lowercaseChar())
            startOfWord = false
        } else {
            builder.append(character)
            startOfWord = true
        }
    }
    return builder.toString()
}

private const val UNKNOWN_GENRE = "<unknown>"
private const val MAX_GENRES = 3
private const val GENRE_SEPARATOR = " \u00B7 "

private val ACRONYMS = mapOf(
    "edm" to "EDM",
    "idm" to "IDM",
    "rnb" to "R&B",
    "r&b" to "R&B",
    "uk" to "UK",
    "us" to "US",
)

/** The ID3v1 genre table, in index order (0-79). */
private val ID3V1_GENRES = listOf(
    "Blues", "Classic Rock", "Country", "Dance", "Disco", "Funk", "Grunge",
    "Hip-Hop", "Jazz", "Metal", "New Age", "Oldies", "Other", "Pop", "R&B",
    "Rap", "Reggae", "Rock", "Techno", "Industrial", "Alternative", "Ska",
    "Death Metal", "Pranks", "Soundtrack", "Euro-Techno", "Ambient", "Trip-Hop",
    "Vocal", "Jazz+Funk", "Fusion", "Trance", "Classical", "Instrumental",
    "Acid", "House", "Game", "Sound Clip", "Gospel", "Noise", "AlternRock",
    "Bass", "Soul", "Punk", "Space", "Meditative", "Instrumental Pop",
    "Instrumental Rock", "Ethnic", "Gothic", "Darkwave", "Techno-Industrial",
    "Electronic", "Pop-Folk", "Eurodance", "Dream", "Southern Rock", "Comedy",
    "Cult", "Gangsta", "Top 40", "Christian Rap", "Pop/Funk", "Jungle",
    "Native American", "Cabaret", "New Wave", "Psychadelic", "Rave", "Showtunes",
    "Trailer", "Lo-Fi", "Tribal", "Acid Punk", "Acid Jazz", "Polka", "Retro",
    "Musical", "Rock & Roll", "Hard Rock",
)

/**
 * Format names keyed by file extension. Checked before the MIME type because
 * plenty of devices hand back "audio/raw" from the extractor for any compressed
 * container, and the extension is what actually names the format.
 */
private val CODEC_BY_EXTENSION = mapOf(
    "mp3" to "MP3",
    "flac" to "FLAC",
    "m4a" to "AAC",
    "mp4" to "AAC",
    "aac" to "AAC",
    "alac" to "ALAC",
    "wav" to "WAV",
    "wave" to "WAV",
    "ogg" to "OGG Vorbis",
    "oga" to "OGG Vorbis",
    "opus" to "Opus",
    "wma" to "WMA",
    "aif" to "AIFF",
    "aiff" to "AIFF",
    "ape" to "Monkey's Audio",
    "dsf" to "DSD",
    "dff" to "DSD",
    "amr" to "AMR",
    "3gp" to "AMR",
    "mka" to "Matroska",
)

/**
 * A short, human-friendly format name ("MP3", "FLAC", …) for a track, taken
 * from the file extension first and the MIME type second. Returns an empty
 * string when neither can name it, so callers can drop the line instead of
 * printing something meaningless like "RAW".
 */
fun audioCodecLabel(displayName: String?, mimeType: String?): String {
    val extension = displayName?.substringAfterLast('.', "")?.lowercase().orEmpty()
    CODEC_BY_EXTENSION[extension]?.let { return it }
    return codecFromMime(mimeType)
}

/**
 * The container/format name taken from the file extension only ("FLAC", "MP3"),
 * so the Format row can describe the file even when the extractor reports the
 * decoded stream instead of the container.
 */
fun audioFormatLabel(displayName: String?): String {
    val extension = displayName?.substringAfterLast('.', "")?.lowercase().orEmpty()
    return CODEC_BY_EXTENSION[extension].orEmpty()
}

/**
 * A friendly codec name straight from the MIME type, as the Audio Quality group
 * asks for: audio/flac → FLAC, audio/mpeg → MP3, audio/mp4a-latm → AAC,
 * audio/vorbis → Vorbis, audio/opus → Opus, audio/alac → ALAC, PCM → PCM/WAV.
 * Returns an empty string when the MIME cannot name the codec.
 */
fun audioCodecLabelFromMime(mimeType: String?): String {
    val subtype = mimeType?.substringAfter('/', "")?.lowercase().orEmpty()
    return when (subtype) {
        "", "unknown" -> ""
        "flac", "x-flac" -> "FLAC"
        "mpeg" -> "MP3"
        "mp4", "mp4a-latm", "aac" -> "AAC"
        "vorbis", "ogg" -> "Vorbis"
        "opus" -> "Opus"
        "alac", "x-alac" -> "ALAC"
        "raw", "pcm", "wav", "x-wav", "vnd.wave" -> "PCM/WAV"
        "amr", "3gpp" -> "AMR"
        "x-ms-wma" -> "WMA"
        "x-aiff", "aiff" -> "AIFF"
        else -> subtype.uppercase()
    }
}

private fun codecFromMime(mime: String?): String {
    val subtype = mime?.substringAfter('/', "")?.lowercase().orEmpty()
    return when (subtype) {
        // "raw" and "pcm" name the decoded stream, not the file, so they are
        // never a useful label.
        "", "raw", "pcm", "unknown" -> ""
        "mpeg" -> "MP3"
        "mp4", "mp4a-latm", "aac" -> "AAC"
        "flac", "x-flac" -> "FLAC"
        "ogg", "vorbis" -> "OGG Vorbis"
        "opus" -> "Opus"
        "wav", "x-wav", "vnd.wave" -> "WAV"
        "amr", "3gpp" -> "AMR"
        "x-ms-wma" -> "WMA"
        "x-aiff", "aiff" -> "AIFF"
        else -> subtype.uppercase()
    }
}
