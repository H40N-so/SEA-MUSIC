package com.seamusic.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.R
import com.seamusic.data.sync.LibrarySyncCoordinator
import com.seamusic.ui.components.ArtistRow
import com.seamusic.ui.components.BackButton
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.components.LibraryEmptyState
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/** Every artist credited by at least one track. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistsScreen(
    onArtistClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Column(modifier = modifier.fillMaxSize()) {
        SeaTopAppBar(
            title = stringResource(R.string.title_artists),
            navigationIcon = { BackButton(onClick = onBack) },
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
            artists.isNotEmpty() -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current),
            ) {
                items(items = artists, key = { it.key }) { artist ->
                    ArtistRow(artist = artist, onClick = { onArtistClick(artist.id) })
                }
            }

            songCount == 0 -> LibraryEmptyState(onRescan = viewModel::rescan)

            else -> EmptyState(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.artists_empty_title),
                body = stringResource(R.string.artists_empty_body),
            )
        }
    }
}
