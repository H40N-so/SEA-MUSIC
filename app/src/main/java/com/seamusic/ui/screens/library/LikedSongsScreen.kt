package com.seamusic.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.seamusic.R
import com.seamusic.domain.model.Song
import com.seamusic.ui.components.BackButton
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.components.SongList
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/** The "Liked songs" collection, backed by the favourite flag on each track. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LikedSongsScreen(
    onBack: () -> Unit,
    onPlay: (queue: List<Song>, start: Song) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val songs = viewModel.likedSongs.collectAsLazyPagingItems()
    val favoriteCount by viewModel.favoriteCount.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        SeaTopAppBar(
            title = stringResource(R.string.title_liked_songs),
            navigationIcon = { BackButton(onClick = onBack) },
        )
        if (favoriteCount == 0) {
            EmptyState(
                icon = Icons.Rounded.FavoriteBorder,
                title = stringResource(R.string.liked_empty_title),
                body = stringResource(R.string.liked_empty_body),
            )
        } else {
            SongList(
                songs = songs,
                onSongClick = { song -> onPlay(songs.itemSnapshotList.items, song) },
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current),
            )
        }
    }
}
