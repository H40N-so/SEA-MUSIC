package com.seamusic.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.BitmapImage
import coil3.Image
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.seamusic.domain.model.Album
import com.seamusic.domain.model.AppSettings
import com.seamusic.domain.model.Artist
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.ArtworkRepository
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.ui.theme.AccentOption
import com.seamusic.ui.theme.toAccentOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Resolves the cover for an album and keeps the result for as long as the row
 * exists, so scrolling neither repeats a database read nor a network call. The
 * value is null until something is found, which lets callers show the generated
 * placeholder in the meantime.
 */
@Composable
fun rememberAlbumArt(song: Song): String? =
    rememberAlbumArt(song.albumKey, song.album, song.artist, song.albumId)

@Composable
fun rememberAlbumArt(album: Album): String? =
    rememberAlbumArt(album.key, album.title, album.artist, album.id)

@Composable
fun rememberAlbumArt(
    albumKey: String,
    albumTitle: String,
    artist: String,
    albumId: Long,
): String? {
    val repository: ArtworkRepository = koinInject()
    // A cover already resolved this session comes straight from the in-memory
    // map, so a row scrolling into view starts no coroutine and no query at all.
    // Only genuinely unresolved covers fall through to collecting the flow.
    val cached = remember(albumKey, albumTitle, artist) {
        repository.peekAlbumArt(albumKey, albumTitle, artist)
    }
    if (cached != null) return cached
    val flow = remember(albumKey, albumTitle, artist, albumId) {
        repository.albumArt(albumKey, albumTitle, artist, albumId)
    }
    val art by flow.collectAsStateWithLifecycle(initialValue = null)
    return art
}

/** The portrait for an artist, resolved the same way as album covers. */
@Composable
fun rememberArtistImage(artist: Artist): String? = rememberArtistImage(artist.key, artist.name)

@Composable
fun rememberArtistImage(artistKey: String, artistName: String): String? {
    val repository: ArtworkRepository = koinInject()
    val cached = remember(artistKey) { repository.peekArtistImage(artistKey) }
    if (cached != null) return cached
    val flow = remember(artistKey, artistName) { repository.artistImage(artistKey, artistName) }
    val image by flow.collectAsStateWithLifecycle(initialValue = null)
    return image
}

/** Whether the user wants the player surfaces tinted from the current cover. */
@Composable
fun rememberTintedPlayer(): Boolean {
    val settings: SettingsRepository = koinInject()
    val current by settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    return current.tintedPlayer
}

/** Whether the player's accent colour should follow the cover (only meaningful
 *  when [rememberTintedPlayer] is on). */
@Composable
fun rememberAccentFollowsAlbumArt(): Boolean {
    val settings: SettingsRepository = koinInject()
    val current by settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    return current.accentFollowsAlbumArt
}
/** The accent the user picked in Settings, as the UI-layer palette option. */
@Composable
fun rememberAccentOption(): AccentOption {
    val settings: SettingsRepository = koinInject()
    val current by settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    return current.accent.toAccentOption()
}

/**
 * The dominant colour of the cover at [url] for the song [mediaId], sampled from
 * a tiny thumbnail so the player can tint its background without paying for a
 * full decode. The result is cached per media id, so swiping the carousel or
 * reopening the player never repeats the work. Returns null while the image is
 * loading, when the song has no cover, or when tinting is off.
 */
@Composable
fun rememberArtworkTint(mediaId: Long?, url: String?, enabled: Boolean): Color? {
    if (!enabled || mediaId == null || url.isNullOrBlank()) return null
    val key = mediaId.toString()
    // A cover already sampled this session comes straight from the cache, so the
    // player never re-decodes an image it has already read. A changed URL for the
    // same media id (e.g. online artwork arriving later) invalidates the entry.
    val cached = remember(key, url) {
        artworkTintCache.get(key)?.takeIf { it.url == url }
    }
    if (cached != null) return cached.color

    val context = LocalContext.current
    var tint by remember(key, url) { mutableStateOf<Color?>(null) }

    LaunchedEffect(key, url) {
        val computed = withContext(Dispatchers.Default) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(SAMPLE_SIZE, SAMPLE_SIZE)
                    // Palette/histogram reads pixels, which a HARDWARE bitmap
                    // forbids. Ask Coil for a software bitmap up front; the
                    // copy below is a second line of defence.
                    .allowHardware(false)
                    .build()
                val image = (loader.execute(request) as? SuccessResult)?.image
                    ?: return@runCatching null
                dominantColour(image)
            }.getOrNull()
        }
        artworkTintCache.put(key, TintEntry(url, computed))
        tint = computed
    }
    return tint
}

/**
 * Blends [tint] into [base] so artwork colours read as a wash rather than a
 * block of paint, keeping text on top legible in both light and dark themes.
 */
@Composable
fun tintedSurface(base: Color = MaterialTheme.colorScheme.surfaceContainer, tint: Color?): Color =
    if (tint == null) base else androidx.compose.ui.graphics.lerp(base, tint, TINT_STRENGTH)

/**
 * Finds the cover's most representative colour with a tiny weighted histogram:
 * near-black, near-white and grey pixels are skipped, and mid-saturation,
 * mid-brightness pixels weigh the most so a colourful detail wins over a large
 * neutral background. No external palette library is involved.
 */
private fun dominantColour(image: Image): Color? {
    val source = when (image) {
        is BitmapImage -> image.bitmap
        else -> image.toBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888)
    }
    val software = source.toSoftwareBitmap() ?: return null
    val sample = if (software.width == SAMPLE_SIZE && software.height == SAMPLE_SIZE) {
        software
    } else {
        Bitmap.createScaledBitmap(software, SAMPLE_SIZE, SAMPLE_SIZE, true)
    }
    return weightedDominantColour(sample)
}

private fun Bitmap.toSoftwareBitmap(): Bitmap? {
    if (config == Bitmap.Config.ARGB_8888 || config == Bitmap.Config.RGB_565) return this
    return runCatching { copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
}

private fun weightedDominantColour(bitmap: Bitmap): Color? {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    val buckets = HashMap<Int, ColourBucket>(64)
    for (pixel in pixels) {
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha < 0x80) continue
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val luminance = (r * 299 + g * 587 + b * 114) / 1000
        if (luminance < MIN_LUMINANCE || luminance > MAX_LUMINANCE) continue
        val saturation = if (max == 0) 0 else (max - min) * 255 / max
        if (saturation < MIN_SATURATION) continue

        val saturationWeight = 1f - abs(saturation - MID_SATURATION) / MID_SATURATION.toFloat()
        val luminanceWeight = 1f - abs(luminance - MID_LUMINANCE) / MID_LUMINANCE.toFloat()
        val weight = (0.2f + 0.8f * saturationWeight.coerceIn(0f, 1f)) *
            (0.2f + 0.8f * luminanceWeight.coerceIn(0f, 1f))

        val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
        val bucket = buckets.getOrPut(key) { ColourBucket() }
        bucket.weight += weight
        bucket.red += r * weight
        bucket.green += g * weight
        bucket.blue += b * weight
    }

    val best = buckets.values.maxByOrNull { it.weight } ?: return null
    if (best.weight <= 0f) return null
    return Color(
        red = (best.red / best.weight).roundToInt().coerceIn(0, 255),
        green = (best.green / best.weight).roundToInt().coerceIn(0, 255),
        blue = (best.blue / best.weight).roundToInt().coerceIn(0, 255),
    )
}

private class ColourBucket {
    var weight = 0f
    var red = 0f
    var green = 0f
    var blue = 0f
}

private class TintEntry(val url: String, val color: Color?)

private val artworkTintCache = LruCache<String, TintEntry>(TINT_CACHE_SIZE)

private const val SAMPLE_SIZE = 32
private const val TINT_CACHE_SIZE = 24
private const val TINT_STRENGTH = 0.18f
private const val MIN_LUMINANCE = 24
private const val MAX_LUMINANCE = 232
private const val MIN_SATURATION = 24
private const val MID_SATURATION = 150
private const val MID_LUMINANCE = 128
