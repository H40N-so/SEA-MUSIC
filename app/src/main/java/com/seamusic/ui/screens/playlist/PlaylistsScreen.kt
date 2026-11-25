package com.seamusic.ui.screens.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.R
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.components.NameDialog
import com.seamusic.ui.components.PlaylistCover
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/** The user's playlists, with creation from the app bar or the empty state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    onPlaylistClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlaylistsViewModel = koinViewModel(),
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Column(modifier = modifier.fillMaxSize()) {
        SeaTopAppBar(
            title = stringResource(R.string.nav_playlists),
            scrollBehavior = scrollBehavior,
            actions = {
                IconButton(onClick = { creating = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_create_playlist),
                    )
                }
            },
        )
        if (playlists.isEmpty()) {
            EmptyState(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.playlists_empty_title),
                body = stringResource(R.string.playlists_empty_body),
                action = {
                    Button(onClick = { creating = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(SeaSpacing.sm))
                        Text(stringResource(R.string.action_create_playlist))
                    }
                },
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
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
                items(items = playlists, key = { it.id }, contentType = { "playlist" }) { playlist ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlaylistClick(playlist.id) },
                    ) {
                        PlaylistCover(
                            playlistId = playlist.id,
                            size = 160.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            placeholderLabel = playlist.name,
                        )
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = SeaSpacing.sm),
                        )
                        Text(
                            text = pluralStringResource(
                                R.plurals.song_count,
                                playlist.trackCount,
                                playlist.trackCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = stringResource(R.string.action_create_playlist),
            confirmLabel = stringResource(R.string.action_create),
            initialValue = "",
            onConfirm = { name ->
                viewModel.create(name)
                creating = false
            },
            onDismiss = { creating = false },
        )
    }
}
