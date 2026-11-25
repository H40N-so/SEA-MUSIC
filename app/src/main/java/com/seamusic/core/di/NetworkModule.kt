package com.seamusic.core.di

import com.seamusic.BuildConfig
import com.seamusic.data.remote.artwork.DeezerApi
import com.seamusic.data.remote.artwork.ItunesApi
import com.seamusic.data.remote.lrclib.LrclibApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.core.module.Module
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Shared HTTP stack. Timeouts are generous enough for slow mobile data. */
val networkModule: Module = module {

    single {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build(),
                )
            }
            .addInterceptor(logging)
            .build()
    }

    single {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }

    single {
        Retrofit.Builder()
            .baseUrl(LRCLIB_BASE_URL)
            .client(get())
            .addConverterFactory(get<Json>().asConverterFactory("application/json".toMediaType()))
            .build()
    }

    single { get<Retrofit>().create(LrclibApi::class.java) }

    // Artwork providers. iTunes is the primary cover source and Deezer the
    // fallback; both are keyless. They have their own base URLs and share the
    // common HTTP client.
    single { artworkRetrofit(ITUNES_BASE_URL, get(), get()).create(ItunesApi::class.java) }
    single { artworkRetrofit(DEEZER_BASE_URL, get(), get()).create(DeezerApi::class.java) }
}

private fun artworkRetrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
    Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

private const val LRCLIB_BASE_URL = "https://lrclib.net/"
private const val ITUNES_BASE_URL = "https://itunes.apple.com/"
private const val DEEZER_BASE_URL = "https://api.deezer.com/"
private const val USER_AGENT = "SEA MUSIC/${BuildConfig.VERSION_NAME} (com.seamusic)"
