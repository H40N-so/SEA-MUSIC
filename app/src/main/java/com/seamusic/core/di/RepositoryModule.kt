package com.seamusic.core.di

import com.seamusic.data.backup.PlaylistBackupManager
import com.seamusic.data.cache.CacheController
import com.seamusic.data.local.artwork.ArtworkStore
import com.seamusic.data.local.artwork.EmbeddedArtwork
import com.seamusic.data.local.lyrics.SidecarLyrics
import com.seamusic.data.local.media.AudioPropertiesReader
import com.seamusic.data.local.media.BitrateResolver
import com.seamusic.data.local.mediastore.MediaStoreScanner
import com.seamusic.data.repository.ArtworkRepositoryImpl
import com.seamusic.data.repository.LibraryRepositoryImpl
import com.seamusic.data.repository.LyricsRepositoryImpl
import com.seamusic.data.repository.PlaylistRepositoryImpl
import com.seamusic.data.repository.StatsRepositoryImpl
import com.seamusic.data.settings.SettingsRepositoryImpl
import com.seamusic.data.sync.LibrarySyncCoordinator
import com.seamusic.domain.repository.ArtworkRepository
import com.seamusic.domain.repository.LibraryRepository
import com.seamusic.domain.repository.LyricsRepository
import com.seamusic.domain.repository.PlaylistRepository
import com.seamusic.domain.repository.SettingsRepository
import com.seamusic.domain.repository.StatsRepository
import com.seamusic.ui.components.SongInfoController
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

val repositoryModule: Module = module {
    single<SettingsRepository> { SettingsRepositoryImpl(androidContext()) }

    single { MediaStoreScanner(androidContext()) }
    single { AudioPropertiesReader(androidContext()) }
    single { BitrateResolver(androidContext()) }

    single<LibraryRepository> { LibraryRepositoryImpl(songDao = get(), scanner = get(), settings = get()) }
    single<PlaylistRepository> { PlaylistRepositoryImpl(database = get(), dao = get()) }
    single<StatsRepository> { StatsRepositoryImpl(statsDao = get(), songDao = get(), listeningTracker = getOrNull()) }

    single { SidecarLyrics(androidContext()) }
    single<LyricsRepository> { LyricsRepositoryImpl(dao = get(), sidecar = get(), api = get()) }

    single { EmbeddedArtwork(androidContext()) }
    single { ArtworkStore(androidContext(), get()) }
    single<ArtworkRepository> {
        ArtworkRepositoryImpl(
            context = androidContext(),
            cacheDao = get(),
            songDao = get(),
            embedded = get(),
            store = get(),
            itunes = get(),
            deezer = get(),
            settings = get(),
        )
    }

    single { LibrarySyncCoordinator(context = androidContext(), library = get(), artwork = get()) }

    single { CacheController(context = androidContext(), cacheDao = get(), artwork = get()) }
    single { PlaylistBackupManager(context = androidContext(), library = get(), playlists = get()) }

    single { SongInfoController() }
}
