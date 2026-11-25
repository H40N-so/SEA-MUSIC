package com.seamusic.ui.screens.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.R
import com.seamusic.data.sync.LibrarySyncCoordinator
import com.seamusic.domain.model.Song
import com.seamusic.domain.model.SongSort
import com.seamusic.ui.components.LibraryEmptyState
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.components.StaticSongList
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/** The flat song list, with sort and rescan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsScreen(
    onPlay: (queue: List<Song>, start: Song) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val sort by viewModel.songSort.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    var sortExpanded by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Column(modifier = modifier.fillMaxSize()) {
        SeaTopAppBar(
            title = stringResource(R.string.nav_songs),
            scrollBehavior = scrollBehavior,
            actions = {
                Box {
                    IconButton(onClick = { sortExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = stringResource(R.string.action_sort),
                        )
                    }
                    DropdownMenu(
                        expanded = sortExpanded,
                        onDismissRequest = { sortExpanded = false },
                    ) {
                        SongSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(stringResource(option.labelRes())) },
                                trailingIcon = {
                                    if (option == sort) {
                                        Icon(Icons.Rounded.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    viewModel.setSort(option)
                                    sortExpanded = false
                                },
                            )
                        }
                    }
                }
                IconButton(onClick = viewModel::rescan) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_rescan),
                    )
                }
            },
        )
        if (syncState is LibrarySyncCoordinator.State.Scanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (songCount == 0) {
            LibraryEmptyState(onRescan = viewModel::rescan)
        } else {
            StaticSongList(
                songs = songs,
                onSongClick = { song -> onPlay(songs, song) },
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current,
                ),
            )
        }
    }
}

@StringRes
internal fun SongSort.labelRes(): Int = when (this) {
    SongSort.Title -> R.string.sort_title
    SongSort.Artist -> R.string.sort_artist
    SongSort.Album -> R.string.sort_album
    SongSort.DateAdded -> R.string.sort_date_added
    SongSort.Duration -> R.string.sort_duration
}
