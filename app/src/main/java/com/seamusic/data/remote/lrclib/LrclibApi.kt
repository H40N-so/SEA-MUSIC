package com.seamusic.data.remote.lrclib

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * LRCLIB — a free, key-less lyrics database. `/get` is the exact-match lookup
 * and returns 404 when a track has no entry; `/search` is the fuzzy fallback.
 */
interface LrclibApi {

    @GET("api/get")
    suspend fun get(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String,
        @Query("album_name") albumName: String?,
        @Query("duration") durationSeconds: Int?,
    ): Response<LrclibTrack>

    @GET("api/search")
    suspend fun search(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String?,
    ): Response<List<LrclibTrack>>

    @GET("api/get/{id}")
    suspend fun getById(@Path("id") id: Long): Response<LrclibTrack>
}

@Serializable
data class LrclibTrack(
    val id: Long? = null,
    @SerialName("trackName") val trackName: String? = null,
    @SerialName("artistName") val artistName: String? = null,
    @SerialName("albumName") val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean = false,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
) {
    /** An entry only counts when it actually carries something to show. */
    val hasContent: Boolean
        get() = instrumental || !plainLyrics.isNullOrBlank() || !syncedLyrics.isNullOrBlank()
}
