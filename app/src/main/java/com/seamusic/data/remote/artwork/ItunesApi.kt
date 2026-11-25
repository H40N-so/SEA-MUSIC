package com.seamusic.data.remote.artwork

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * iTunes Search API — excellent for high-resolution album artwork.
 * Base URL: https://itunes.apple.com/
 */
interface ItunesApi {
    @GET("search")
    suspend fun search(
        @Query("term") term: String,
        @Query("media") media: String = "music",
        @Query("entity") entity: String = "album",
        @Query("limit") limit: Int = 5,
        @Query("country") country: String = "ID",
    ): Response<ItunesResponse>
}

@Serializable
data class ItunesResponse(val results: List<ItunesAlbum>)

@Serializable
data class ItunesAlbum(
    val collectionName: String? = null,
    val artistName: String? = null,
    val artworkUrl100: String? = null,
) {
    /** Upscales the 100x100 URL to 600x600 for premium quality. */
    val artworkUrl600: String? get() = artworkUrl100?.replace("100x100bb", "600x600bb")
}
