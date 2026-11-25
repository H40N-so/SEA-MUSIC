package com.seamusic.data.repository

import com.seamusic.data.local.db.dao.LyricsDao
import com.seamusic.data.local.db.entity.LyricsEntity
import com.seamusic.data.local.lyrics.SidecarLyrics
import com.seamusic.data.local.lyrics.isValidSyncedLyrics
import com.seamusic.data.local.lyrics.parseLrc
import com.seamusic.data.local.lyrics.sanitizeLyricText
import com.seamusic.data.remote.lrclib.LrclibApi
import com.seamusic.data.remote.lrclib.LrclibTrack
import com.seamusic.data.remote.lrclib.cleanTitle
import com.seamusic.data.remote.lrclib.pickBestCandidate
import com.seamusic.data.remote.lrclib.scoreCandidate
import com.seamusic.domain.model.LyricLine
import com.seamusic.domain.model.Lyrics
import com.seamusic.domain.model.LyricsSource
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.LyricsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.Response

class LyricsRepositoryImpl(
    private val dao: LyricsDao,
    private val sidecar: SidecarLyrics,
    private val api: LrclibApi,
) : LyricsRepository {

    override fun observe(songId: Long): Flow<Lyrics?> =
        dao.observe(songId).map { it?.toDomain(trackDurationMs = null) }

    override suspend fun resolve(song: Song, allowOnline: Boolean): Lyrics {
        // 1. Cache
        dao.get(song.id)?.let { cached ->
            val lyrics = cached.toDomain(song.durationMs)
            if (lyrics.hasSynced) return lyrics
            // No synced in cache; if offline return plain/empty
            if (!allowOnline) return lyrics
            // Online: invalidate stale synced payload
            if (cached.syncedLyrics != null) {
                dao.upsert(cached.copy(syncedLyrics = null, parserVersion = CURRENT_PARSER_VERSION))
            }
        }

        // 2. Sidecar
        sidecar.read(song.id)?.let { raw ->
            val lines = parseLrc(raw, song.durationMs)
            if (lines.isNotEmpty() && isValidSyncedLyrics(lines, song.durationMs)) {
                val lr = Lyrics(lines = lines, source = LyricsSource.Sidecar)
                store(song, RemoteLyrics(lr, raw, null), 0L)
                return lr
            }
        }

        if (!allowOnline) {
            val cached = dao.get(song.id)
            return cached?.toDomain(song.durationMs) ?: Lyrics()
        }

        // 3. LRCLIB
        val remote = fetchRemote(song)
        if (remote != null) {
            store(song, remote, 0L)
            return remote.lyrics
        }

        // 4. Fallback
        val cached = dao.get(song.id)
        return cached?.toDomain(song.durationMs) ?: Lyrics()
    }

    override suspend fun adjustSyncOffset(songId: Long, deltaMs: Long): Long {
        val entity = dao.get(songId) ?: return 0L
        val updated = (entity.syncOffsetMs + deltaMs).coerceIn(-MAX_SYNC_OFFSET_MS, MAX_SYNC_OFFSET_MS)
        dao.updateSyncOffset(songId, updated)
        return updated
    }

    override suspend fun setSyncOffset(songId: Long, offsetMs: Long) {
        dao.updateSyncOffset(songId, offsetMs.coerceIn(-MAX_SYNC_OFFSET_MS, MAX_SYNC_OFFSET_MS))
    }

    override suspend fun selectLrclibVersion(songId: Long, lrclibId: Long?) {
        dao.updatePickedLrclibId(songId, lrclibId)
    }

    override suspend fun clearCache() = dao.clear()

    private suspend fun readSidecar(song: Song): RemoteLyrics? {
        val raw = sidecar.read(song.id) ?: return null
        val lines = parseLrc(raw, song.durationMs)
        if (lines.isNotEmpty() && !isValidSyncedLyrics(lines, song.durationMs)) return null
        val plain = if (lines.isEmpty()) sanitizeLyricText(raw).takeIf { it.isNotBlank() } else null
        if (lines.isEmpty() && plain == null) return null
        return RemoteLyrics(
            lyrics = Lyrics(lines = lines, plain = plain, source = LyricsSource.Sidecar),
            rawSynced = raw.takeIf { lines.isNotEmpty() },
            lrclibId = null,
        )
    }

    /** Returns null when the network could not be reached; empty when there is no match. */
    private suspend fun fetchRemote(song: Song): RemoteLyrics? {
        val title = cleanTitle(song)
        val artist = song.artist.trim()
        val album = song.album.trim().ifBlank { null }
        val duration = (song.durationMs / 1_000L).toInt().takeIf { it > 0 }

        val exact = withRetry {
            api.get(
                trackName = title,
                artistName = artist,
                albumName = album,
                durationSeconds = duration,
            )
        }
        val exactTrack = exact?.body()?.takeIf { it.hasContent && !it.instrumental }
        // Prefer a synced result: if /api/get only has plain lyrics, keep looking
        // in /api/search for a version that carries syncedLyrics.
        if (exactTrack != null && scoreCandidate(song, exactTrack) != null &&
            !exactTrack.syncedLyrics.isNullOrBlank()) {
            return exactTrack.toRemote(song.durationMs)
        }

        val search = withRetry {
            api.search(trackName = title, artistName = artist.ifBlank { null })
        }
        val searchBest = search?.body()?.let { pickBestCandidate(song, it) }
        if (searchBest != null) {
            return searchBest.toRemote(song.durationMs)
        }
        // Fall back to the exact match even if it only has plain lyrics
        if (exactTrack != null && scoreCandidate(song, exactTrack) != null) {
            return exactTrack.toRemote(song.durationMs)
        }
        return exact?.let { RemoteLyrics(Lyrics(), null, null) }
    }

    private suspend fun fetchById(song: Song, id: Long): RemoteLyrics? {
        val response = withRetry { api.getById(id) }
        val track = response?.body()?.takeIf { it.hasContent } ?: return null
        return track.toRemote(song.durationMs)
    }

    /**
     * Retries transient failures with a linear backoff. Client errors (4xx) are
     * returned as-is — they are answers, not failures. Null means we gave up.
     */
    private suspend fun <T> withRetry(call: suspend () -> Response<T>): Response<T>? {
        var attempt = 0
        while (attempt < MAX_ATTEMPTS) {
            val response = try {
                call()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                null
            }
            response?.let { if (it.code() < 500) return it }
            attempt++
            if (attempt < MAX_ATTEMPTS) delay(RETRY_BACKOFF_MS * attempt)
        }
        return null
    }

    private suspend fun store(song: Song, remote: RemoteLyrics, syncOffsetMs: Long) {
        val existing = dao.get(song.id)
        dao.upsert(
            LyricsEntity(
                songId = song.id,
                trackName = song.title,
                artistName = song.artist,
                albumName = song.album,
                durationSeconds = (song.durationMs / 1_000L).toInt(),
                plainLyrics = remote.lyrics.plain,
                syncedLyrics = remote.rawSynced,
                instrumental = remote.lyrics.instrumental,
                source = remote.lyrics.source.name,
                fetchedAt = System.currentTimeMillis(),
                parserVersion = CURRENT_PARSER_VERSION,
                syncOffsetMs = syncOffsetMs,
                lrclibId = remote.lrclibId,
                pickedLrclibId = existing?.pickedLrclibId,
            ),
        )
    }

    private fun LyricsEntity.toDomain(trackDurationMs: Long?): Lyrics {
        val parsed = syncedLyrics?.let { parseLrc(it, trackDurationMs, syncOffsetMs) }.orEmpty()
        val lines = if (isValidSyncedLyrics(parsed, trackDurationMs)) parsed else emptyList()
        val plain = plainLyrics?.let(::sanitizeLyricText)?.takeIf { it.isNotBlank() }
        return Lyrics(
            lines = lines,
            plain = plain,
            instrumental = instrumental,
            source = LyricsSource.entries.firstOrNull { it.name == source } ?: LyricsSource.None,
        )
    }

    private fun LrclibTrack.toRemote(trackDurationMs: Long): RemoteLyrics {
        val parsed = syncedLyrics?.let { parseLrc(it, trackDurationMs) }.orEmpty()
        val lines = if (isValidSyncedLyrics(parsed, trackDurationMs)) parsed else emptyList()
        val plain = plainLyrics?.let(::sanitizeLyricText)?.takeIf { it.isNotBlank() }
        return RemoteLyrics(
            lyrics = Lyrics(
                lines = lines,
                plain = plain,
                instrumental = instrumental,
                source = LyricsSource.Lrclib,
            ),
            rawSynced = syncedLyrics?.takeIf { lines.isNotEmpty() },
            lrclibId = id,
        )
    }

    private data class RemoteLyrics(
        val lyrics: Lyrics,
        val rawSynced: String?,
        val lrclibId: Long?,
    )

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val RETRY_BACKOFF_MS = 400L
        const val CURRENT_PARSER_VERSION = 2
        const val MAX_SYNC_OFFSET_MS = 5_000L
    }
}

/** Re-serialises cached lines. Kept for callers that still build an LRC string. */
internal fun List<LyricLine>.toLrc(): String = joinToString("\n") { line ->
    val minutes = line.startMs / 60_000L
    val seconds = (line.startMs % 60_000L) / 1_000L
    val centis = (line.startMs % 1_000L) / 10L
    "[%02d:%02d.%02d]%s".format(minutes, seconds, centis, line.text)
}
