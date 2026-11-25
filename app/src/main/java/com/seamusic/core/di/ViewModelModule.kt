package com.seamusic.core.di

import com.seamusic.ui.screens.library.AlbumDetailViewModel
import com.seamusic.ui.screens.library.ArtistDetailViewModel
import com.seamusic.ui.screens.library.LibraryViewModel
import com.seamusic.ui.screens.nowplaying.NowPlayingViewModel
import com.seamusic.ui.screens.playlist.PlaylistDetailViewModel
import com.seamusic.ui.screens.playlist.PlaylistsViewModel
import com.seamusic.ui.screens.recap.RecapViewModel
import com.seamusic.ui.screens.search.SearchViewModel
import com.seamusic.ui.screens.settings.SettingsViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.module.Module
import org.koin.dsl.module

val viewModelModule: Module = module {
    viewModel { LibraryViewModel(get(), get(), get(), get()) }
    viewModel { RecapViewModel(get()) }
    viewModel { AlbumDetailViewModel(get()) }
    viewModel { ArtistDetailViewModel(get()) }
    viewModel { PlaylistsViewModel(get()) }
    viewModel { PlaylistDetailViewModel(get(), get()) }
    viewModel { SearchViewModel(get()) }
    viewModel { NowPlayingViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get(), get()) }
}
