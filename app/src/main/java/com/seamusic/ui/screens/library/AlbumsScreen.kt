package com.seamusic.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.R
import com.seamusic.data.sync.LibrarySyncCoordinator
import com.seamusic.ui.components.AlbumCard
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.components.LibraryEmptyState
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/** Album grid. One square tile per album, keyed by the album's stable key. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    onAlbumClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Column(modifier = modifier.fillMaxSize()) {
        SeaTopAppBar(
            title = stringResource(R.string.nav_albums),
            scrollBehavior = scrollBehavior,
            actions = {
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
        when {
            albums.isNotEmpty() -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = SeaSpacing.gutter,
                    end = SeaSpacing.gutter,
                    top = SeaSpacing.sm,
                    bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current,
                ),
                horizontalArrangement = Arrangement.spacedBy(SeaSpacing.gutter),
                verticalArrangement = Arrangement.spacedBy(SeaSpacing.lg),
            ) {
                items(items = albums, key = { it.key }, contentType = { "album" }) { album ->
                    AlbumCard(
                        album = album,
                        onClick = { onAlbumClick(album.id) },
                    )
                }
            }

            songCount == 0 -> LibraryEmptyState(onRescan = viewModel::rescan)

            else -> EmptyState(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.albums_empty_title),
                body = stringResource(R.string.albums_empty_body),
            )
        }
    }
}
