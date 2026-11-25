package com.seamusic.domain.repository

import androidx.paging.PagingData
import com.seamusic.domain.model.Album
import com.seamusic.domain.model.Artist
import com.seamusic.domain.model.Song
import com.seamusic.domain.model.SongSort
import kotlinx.coroutines.flow.Flow

/**
 * Read access to the on-device music library plus the MediaStore sync that
 * keeps it current.
 */
interface LibraryRepository {

    val songCount: Flow<Int>
    val favoriteCount: Flow<Int>
    val albums: Flow<List<Album>>
    val artists: Flow<List<Artist>>

    /**
     * Every track in [sort] order. The Songs screen holds the whole list so the
     * fast scroller can map a row index to a position; the favourite and search
     * listings stay paged.
     */
    fun sortedSongs(sort: SongSort): Flow<List<Song>>
    fun pagedFavorites(): Flow<PagingData<Song>>
    fun pagedSearch(query: String): Flow<PagingData<Song>>

    fun recentlyAdded(limit: Int): Flow<List<Song>>
    fun songsInAlbum(albumId: Long): Flow<List<Song>>
    fun songsByArtist(artistId: Long): Flow<List<Song>>
    fun songsByIds(ids: List<Long>): Flow<List<Song>>
    fun observeSong(id: Long): Flow<Song?>

    suspend fun song(id: Long): Song?
    suspend fun folders(): List<String>

    /** Every track in the library. Only used by bulk operations such as imports. */
    suspend fun allSongs(): List<Song>

    /** Re-reads MediaStore and reconciles the local mirror. Returns the count. */
    suspend fun refresh(): Result<Int>

    suspend fun setFavorite(songId: Long, favorite: Boolean)

    /**
     * Stores the user's corrected title/artist/album for a track (null clears an
     * override). The MediaStore values stay untouched, but artwork and lyrics
     * lookups use these corrected tags.
     */
    suspend fun setMetadata(songId: Long, title: String?, artist: String?, album: String?)
}
