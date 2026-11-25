package com.seamusic.data.remote.artwork

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Deezer API — useful for both album art and artist images.
 * Base URL: https://api.deezer.com/
 */
interface DeezerApi {
    @GET("search/album")
    suspend fun searchAlbum(
        @Query("q") query: String,
        @Query("limit") limit: Int = 5,
    ): Response<DeezerAlbumResponse>

    @GET("search/artist")
    suspend fun searchArtist(
        @Query("q") query: String,
        @Query("limit") limit: Int = 5,
    ): Response<DeezerArtistResponse>
}

@Serializable
data class DeezerAlbumResponse(val data: List<DeezerAlbum>)

@Serializable
data class DeezerAlbum(
    val title: String? = null,
    val cover_xl: String? = null,
    val artist: DeezerAlbumArtist? = null,
)

@Serializable
data class DeezerAlbumArtist(val name: String? = null)

@Serializable
data class DeezerArtistResponse(val data: List<DeezerArtist>)

@Serializable
data class DeezerArtist(
    val name: String? = null,
    val picture_xl: String? = null,
)
