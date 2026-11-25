package com.seamusic.data.repository

import android.content.Context
import com.seamusic.core.util.Network
import com.seamusic.data.local.artwork.ArtworkStore
import com.seamusic.data.local.artwork.EmbeddedArtwork
import com.seamusic.data.local.db.dao.CacheDao
import com.seamusic.data.local.db.dao.SongDao
import com.seamusic.data.local.db.entity.AlbumArtEntity
import com.seamusic.data.local.db.entity.ArtistImageEntity
import com.seamusic.data.remote.artwork.DeezerApi
import com.seamusic.data.remote.artwork.ItunesApi
import com.seamusic.domain.model.albumKeyOf
import com.seamusic.domain.repository.ArtworkRepository
import com.seamusic.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves cover artwork through a short, high-quality chain: art embedded in
 * the file, then the on-disk cache, then Apple's iTunes Search API (the primary
 * source — HD covers and the broadest catalogue), with Deezer as the only
 * fallback. Nothing else is tried, so a vague title can never win a cover from
 * a low-confidence provider.
 *
 * Covers are matched conservatively: an exact title+artist hit is preferred,
 * and otherwise the tags must line up closely, so a wrong cover is never
 * preferred over no cover. Only successful lookups are persisted, so being
 * offline can never poison the cache with a permanent "no artwork" answer.
 */
class ArtworkRepositoryImpl(
    private val context: Context,
    private val cacheDao: CacheDao,
    private val songDao: SongDao,
    private val embedded: EmbeddedArtwork,
    private val store: ArtworkStore,
    private val itunes: ItunesApi,
    private val deezer: DeezerApi,
    private val settings: SettingsRepository,
) : ArtworkRepository {

    /** Resolved refs for this process, so scrolling never repeats a lookup. */
    private val hits = ConcurrentHashMap<String, String>()

    /** Keys whose online lookup already ran and came back empty this session. */
    private val misses: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /**
     * Resolves a cover and reports it back on the collector's dispatcher. The
     * upstream work — checking that a cached `file://` cover still exists, asking
     * the connectivity manager, extracting the embedded picture and hitting the
     * providers — is all I/O and is pushed onto [Dispatchers.IO]. Without that,
     * a UI collector would run it on the main thread: every row scrolling into
     * view with an unresolved cover would then cost a disk check, a binder call
     * and a database read inside a frame.
     */
    override fun albumArt(
        albumKey: String,
        albumTitle: String,
        artist: String,
        albumId: Long,
    ): Flow<String?> = flow {
        // Covers are cached against the tags as well as the album id, so
        // correcting a wrong album/artist resolves a fresh cover instead of
        // reusing the one that was found before the edit.
        val key = artworkKey(albumKey, albumTitle, artist)
        hits[key]?.let { emit(it); return@flow }
        cachedAlbumArt(key)?.let { emit(it); return@flow }
        if (key in misses) {
            emit(null)
            return@flow
        }

        // Fall back to the placeholder while the real lookup runs.
        emit(null)

        embeddedArt(albumKey, albumId)?.let { ref ->
            hits[key] = ref
            cacheDao.upsertAlbumArt(AlbumArtEntity(key, ref, SOURCE_EMBEDDED, now()))
            emit(ref)
            return@flow
        }

        if (!onlineAllowed()) return@flow

        val match = itunesAlbum(albumTitle, artist)
            ?: deezerAlbum(albumTitle, artist)
            ?: run {
                misses += key
                return@flow
            }

        // Keep the cover on disk for good, so it is a local read from now on
        // instead of a fresh network fetch every time. A failed download still
        // falls back to the remote URL rather than losing the cover.
        val ref = store.store(match.url, key) ?: match.url
        hits[key] = ref
        cacheDao.upsertAlbumArt(AlbumArtEntity(key, ref, match.source, now()))
        emit(ref)
    }.flowOn(Dispatchers.IO)

    override fun peekAlbumArt(albumKey: String, albumTitle: String, artist: String): String? =
        hits[artworkKey(albumKey, albumTitle, artist)]

    override fun peekArtistImage(artistKey: String): String? = hits[artistKey]

    /**
     * Runs on [Dispatchers.IO] on purpose: verifying that a cached `file://`
     * cover still exists touches the filesystem per entry, and this is started
     * on launch, so doing it on the caller's (main) thread would stall the
     * opening frames on a library with many covers.
     */
    override suspend fun warmCache() = withContext(Dispatchers.IO) {
        cacheDao.allAlbumArt().forEach { entry ->
            val url = entry.url?.takeIf { it.isNotBlank() && it.isStillReadable() } ?: return@forEach
            hits[entry.albumKey] = url
        }
        cacheDao.allArtistImages().forEach { entry ->
            val url = entry.url?.takeIf { it.isNotBlank() && it.isStillReadable() } ?: return@forEach
            hits[entry.artistKey] = url
        }
    }

    /** Sequentially resolves and stores missing covers; kept off the main thread. */
    override suspend fun prefetchAlbumArt() = withContext(Dispatchers.IO) {
        if (!onlineAllowed()) return@withContext
        songDao.albumsForArtwork().forEach { album ->
            val albumKey = albumKeyOf(album.id, album.title)
            val key = artworkKey(albumKey, album.title, album.artist)
            if (hits.containsKey(key) || cachedAlbumArt(key) != null) return@forEach
            // Running the flow resolves the match, stores the cover on disk and
            // records it in the cache; the emitted values are not needed here.
            albumArt(albumKey, album.title, album.artist, album.id).collect { }
        }
    }

    /** Resolves a portrait the same way as a cover, and off the main thread too. */
    override fun artistImage(artistKey: String, artistName: String): Flow<String?> = flow {
        hits[artistKey]?.let { emit(it); return@flow }
        cachedArtistImage(artistKey)?.let { emit(it); return@flow }
        if (artistKey in misses) {
            emit(null)
            return@flow
        }

        emit(null)

        if (!onlineAllowed()) return@flow

        val url = deezerArtist(artistName) ?: run {
            misses += artistKey
            return@flow
        }
        hits[artistKey] = url
        cacheDao.upsertArtistImage(ArtistImageEntity(artistKey, url, SOURCE_DEEZER, now()))
        emit(url)
    }.flowOn(Dispatchers.IO)

    override fun invalidate() {
        hits.clear()
        misses.clear()
    }

    // ---- Local sources ---------------------------------------------------

    private suspend fun cachedAlbumArt(key: String): String? =
        cacheDao.albumArt(key)?.url
            ?.takeIf { it.isNotBlank() && it.isStillReadable() }
            ?.also { hits[key] = it }

    private suspend fun cachedArtistImage(key: String): String? =
        cacheDao.artistImage(key)?.url
            ?.takeIf { it.isNotBlank() && it.isStillReadable() }
            ?.also { hits[key] = it }

    /**
     * A cached ref is only served while it can still be read. Extracted embedded
     * artwork lives in the app cache as a `file://` path, so a cleared or evicted
     * cache would otherwise leave an album stuck on the placeholder forever.
     * Treating a missing file as "no entry" lets the chain re-extract it and heal
     * itself. Online refs carry no such risk, so they always pass.
     */
    private fun String.isStillReadable(): Boolean {
        if (!startsWith(FILE_SCHEME)) return true
        val file = File(removePrefix(FILE_SCHEME))
        return file.exists() && file.length() > 0L
    }

    /**
     * The cache key for a cover: the album's identity plus the tags the lookup
     * actually runs with. Adding the tags means an edited album or artist moves
     * to its own cache entry and is resolved again, instead of silently serving
     * the cover that was matched from the old tags.
     */
    private fun artworkKey(albumKey: String, albumTitle: String, artist: String): String =
        "$albumKey|${albumTitle.trim().lowercase()}|${artist.trim().lowercase()}"

    private suspend fun embeddedArt(albumKey: String, albumId: Long): String? {
        if (albumId == 0L) return null
        val songId = songDao.representativeSongId(albumId) ?: return null
        return embedded.extract(songId, albumKey)
    }

    // ---- Online sources --------------------------------------------------

    private suspend fun itunesAlbum(album: String, artist: String): ArtworkMatch? {
        if (album.isBlank()) return null
        val response = withRetry { itunes.search(term = searchTerm(artist, album)) } ?: return null
        val candidate = pickBest(
            candidates = response.body()?.results.orEmpty(),
            album = album,
            artist = artist,
            titleOf = { it.collectionName },
            artistOf = { it.artistName },
        ) ?: return null
        val url = candidate.artworkUrl600 ?: return null
        return ArtworkMatch(url, SOURCE_ITUNES)
    }

    private suspend fun deezerAlbum(album: String, artist: String): ArtworkMatch? {
        if (album.isBlank()) return null
        val response = withRetry { deezer.searchAlbum(searchTerm(artist, album)) } ?: return null
        val candidate = pickBest(
            candidates = response.body()?.data.orEmpty(),
            album = album,
            artist = artist,
            titleOf = { it.title },
            artistOf = { it.artist?.name },
        ) ?: return null
        val url = candidate.cover_xl ?: return null
        return ArtworkMatch(url, SOURCE_DEEZER)
    }

    private suspend fun deezerArtist(artist: String): String? {
        if (artist.isBlank()) return null
        val response = withRetry { deezer.searchArtist(artist) } ?: return null
        val candidate = response.body()?.data.orEmpty().firstOrNull { similar(it.name, artist) }
            ?: return null
        return candidate.picture_xl
    }

    /** Online lookups only happen when the user allows them and a network is up. */
    private suspend fun onlineAllowed(): Boolean {
        val prefs = settings.current()
        if (!prefs.onlineArtwork) return false
        return if (prefs.artworkWifiOnly) Network.isUnmetered(context) else Network.isOnline(context)
    }

    // ---- Helpers ---------------------------------------------------------

    /**
     * Retries transient failures with a linear backoff. Client errors (4xx) are
     * answers, not failures, so they are returned as-is. Null means we gave up.
     */
    private suspend fun <T> withRetry(call: suspend () -> Response<T>): Response<T>? {
        var attempt = 0
        while (attempt < MAX_ATTEMPTS) {
            val response = try {
                call()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
            response?.let { if (it.code() < 500) return it }
            attempt++
            if (attempt < MAX_ATTEMPTS) delay(RETRY_BACKOFF_MS * attempt)
        }
        return null
    }

    private fun now(): Long = System.currentTimeMillis()

    private fun searchTerm(artist: String, album: String): String =
        listOf(artist, album).filter { it.isNotBlank() }.joinToString(" ")

    private data class ArtworkMatch(val url: String, val source: String)

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val RETRY_BACKOFF_MS = 400L

        const val FILE_SCHEME = "file://"

        const val SOURCE_EMBEDDED = "embedded"
        const val SOURCE_ITUNES = "itunes"
        const val SOURCE_DEEZER = "deezer"
    }
}

/** Case- and punctuation-insensitive comparison key for tag matching. */
private fun normalise(value: String?): String =
    value.orEmpty().lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

/** Whether two tags normalise to exactly the same text. */
private fun same(a: String?, b: String): Boolean {
    val left = normalise(a)
    return left.isNotEmpty() && left == normalise(b)
}

/**
 * Whether tags and a provider result describe the same thing. An exact match
 * always wins; otherwise the shorter string may be contained in the longer, so
 * editions such as "Album (Deluxe)" still match "Album". The containment branch
 * needs a minimum length so a tiny tag cannot match almost anything.
 */
private fun similar(a: String?, b: String): Boolean {
    val left = normalise(a)
    val right = normalise(b)
    if (left.isEmpty() || right.isEmpty()) return false
    if (left == right) return true
    val shorter = if (left.length <= right.length) left else right
    val longer = if (left.length <= right.length) right else left
    return shorter.length >= MIN_SIMILAR_LENGTH && longer.contains(shorter)
}

/**
 * Picks the best result for an album: an exact title+artist hit first, then a
 * close match. Preferring the exact hit keeps a near-duplicate from stealing
 * the cover when the provider also returns a vaguely similar album.
 */
private fun <T> pickBest(
    candidates: List<T>,
    album: String,
    artist: String,
    titleOf: (T) -> String?,
    artistOf: (T) -> String?,
): T? {
    val exact = candidates.firstOrNull {
        same(titleOf(it), album) && (artist.isBlank() || same(artistOf(it), artist))
    }
    return exact ?: candidates.firstOrNull {
        similar(titleOf(it), album) && (artist.isBlank() || similar(artistOf(it), artist))
    }
}

/** Shortest string that may win a containment match, to avoid false positives. */
private const val MIN_SIMILAR_LENGTH = 4
