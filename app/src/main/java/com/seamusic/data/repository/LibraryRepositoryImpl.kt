package com.seamusic.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.seamusic.data.local.db.dao.SongDao
import com.seamusic.data.local.db.entity.SongEntity
import com.seamusic.data.local.db.toDomain
import com.seamusic.data.local.mediastore.MediaStoreScanner
import com.seamusic.domain.model.Album
import com.seamusic.domain.model.AppSettings
import com.seamusic.domain.model.Artist
import com.seamusic.domain.model.Song
import com.seamusic.domain.model.SongSort
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LibraryRepositoryImpl(
    private val songDao: SongDao,
    private val scanner: MediaStoreScanner,
    private val settings: SettingsRepository,
) : LibraryRepository {

    override val songCount: Flow<Int> = songDao.songCount()
    override val favoriteCount: Flow<Int> = songDao.favoriteCount()

    override val albums: Flow<List<Album>> =
        songDao.albums().map { rows -> rows.map { it.toDomain() } }.offMain()

    override val artists: Flow<List<Artist>> =
        songDao.artists().map { rows -> rows.map { it.toDomain() } }.offMain()

    override fun sortedSongs(sort: SongSort): Flow<List<Song>> =
        when (sort) {
            SongSort.Title -> songDao.songsByTitle()
            SongSort.Artist -> songDao.songsByArtist()
            SongSort.Album -> songDao.songsByAlbum()
            SongSort.DateAdded -> songDao.songsByDateAdded()
            SongSort.Duration -> songDao.songsByDuration()
        }.map { rows -> rows.map(SongEntity::toDomain) }.offMain()

    override fun pagedFavorites(): Flow<PagingData<Song>> =
        Pager(config = PAGE_CONFIG, pagingSourceFactory = { songDao.pagingFavorites() })
            .flow.map { page -> page.map(SongEntity::toDomain) }

    override fun pagedSearch(query: String): Flow<PagingData<Song>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return flowOf(PagingData.empty())
        return Pager(config = PAGE_CONFIG, pagingSourceFactory = { songDao.pagingSearch(trimmed) })
            .flow.map { page -> page.map(SongEntity::toDomain) }
    }

    override fun recentlyAdded(limit: Int): Flow<List<Song>> =
        songDao.recentlyAdded(limit).map { rows -> rows.map { it.toDomain() } }.offMain()

    override fun songsInAlbum(albumId: Long): Flow<List<Song>> =
        songDao.songsForAlbum(albumId).map { rows -> rows.map { it.toDomain() } }.offMain()

    override fun songsByArtist(artistId: Long): Flow<List<Song>> =
        songDao.songsForArtist(artistId).map { rows -> rows.map { it.toDomain() } }.offMain()

    override fun songsByIds(ids: List<Long>): Flow<List<Song>> =
        if (ids.isEmpty()) flowOf(emptyList())
        else songDao.observeSongsByIds(ids).map { rows ->
            // Keep the caller's ordering rather than the table's.
            val byId = rows.associateBy { it.id }
            ids.mapNotNull { byId[it]?.toDomain() }
        }.offMain()

    override fun observeSong(id: Long): Flow<Song?> =
        songDao.observeSong(id).map { it?.toDomain() }.offMain()

    override suspend fun song(id: Long): Song? = songDao.song(id)?.toDomain()

    override suspend fun folders(): List<String> =
        songDao.knownFolders().filter { it.isNotBlank() }.sorted()

    override suspend fun allSongs(): List<Song> = songDao.allSongs().map(SongEntity::toDomain)

    /**
     * The merge/diff below is pure CPU over the whole library and the callers
     * (the launch coordinator) run it from the main dispatcher, so it is moved
     * to [Dispatchers.Default] to keep startup frames free. The MediaStore read
     * and the Room writes already dispatch themselves.
     */
    override suspend fun refresh(): Result<Int> = runCatching {
        withContext(Dispatchers.Default) {
            val preferences = settings.current()
            val scanned = scanner.scan().filter { it.included(preferences) }
            val existing = songDao.allSongs().associateBy { it.id }

            // Metadata comes from MediaStore; the favourite flag and the user's
            // metadata overrides are ours to keep across a rescan.
            val merged = scanned.map { fresh ->
                existing[fresh.id]?.let { previous ->
                    fresh.copy(
                        isFavorite = previous.isFavorite,
                        favoritedAt = previous.favoritedAt,
                        titleOverride = previous.titleOverride,
                        artistOverride = previous.artistOverride,
                        albumOverride = previous.albumOverride,
                    )
                } ?: fresh
            }
            // A launch that finds the library unchanged performs no write at
            // all: skipping the upsert avoids a needless Room invalidation,
            // which would otherwise re-run every listing query and recompose
            // the screen right as the opening animation plays.
            val unchanged = merged.size == existing.size && merged.all { existing[it.id] == it }
            if (!unchanged) {
                songDao.upsertAll(merged)

                val presentIds = scanned.mapTo(HashSet(scanned.size)) { it.id }
                existing.keys
                    .filterNot { it in presentIds }
                    .chunked(SQLITE_CHUNK)
                    .forEach { stale -> songDao.deleteByIds(stale) }
            }

            merged.size
        }
    }

    /**
     * Applies the Library filters. A track is kept when its folder is allowed
     * ([AppSettings.includedFolders], if set, must contain it), it is not
     * excluded, it is long enough, and — unless hidden folders are shown — no
     * segment of its path is hidden.
     */
    private fun SongEntity.included(preferences: AppSettings): Boolean {
        if (preferences.minTrackLengthSeconds > 0 &&
            durationMs < preferences.minTrackLengthSeconds * 1_000L
        ) {
            return false
        }
        val folder = relativePath
        val included = preferences.includedFolders
        if (included.isNotEmpty() && included.none { folder.isWithin(it) }) return false
        if (preferences.excludedFolders.any { folder.startsWith(it) }) return false
        if (!preferences.showHiddenFolders && folder.isHidden()) return false
        return true
    }

    /**
     * True when a song's [folder] sits in [base] or one of its descendants.
     * Matching on the shared path prefix keeps "Music" from also swallowing
     * "Music Videos", and the contains/endsWith checks also cover the absolute
     * file paths MediaStore reports before Android 10.
     */
    private fun String.isWithin(base: String): Boolean {
        val target = base.trim('/')
        if (target.isEmpty()) return true
        val path = trim('/')
        return path == target ||
            path.startsWith("$target/") ||
            path.endsWith("/$target") ||
            path.contains("/$target/")
    }

    private fun String.isHidden(): Boolean =
        split('/').any { segment -> segment.startsWith('.') && segment.length > 1 }

    override suspend fun setFavorite(songId: Long, favorite: Boolean) {
        songDao.setFavorite(songId, favorite, System.currentTimeMillis())
    }

    override suspend fun setMetadata(songId: Long, title: String?, artist: String?, album: String?) {
        songDao.setMetadataOverrides(
            songId = songId,
            title = title?.trim()?.ifBlank { null },
            artist = artist?.trim()?.ifBlank { null },
            album = album?.trim()?.ifBlank { null },
        )
    }

    private companion object {
        const val SQLITE_CHUNK = 900

        val PAGE_CONFIG = PagingConfig(
            pageSize = 60,
            initialLoadSize = 120,
            enablePlaceholders = false,
        )
    }
}

/**
 * Every listing maps a whole table's worth of rows to domain models. Room
 * delivers its result on the collector's dispatcher, which for a UI subscription
 * is the main thread, so the mapping is shifted to [Dispatchers.Default]. That
 * keeps a cold first load — and every later invalidation — off the frame.
 */
private fun <T> Flow<T>.offMain(): Flow<T> = flowOn(Dispatchers.Default)
