package com.seamusic.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.R
import com.seamusic.domain.model.Song
import com.seamusic.domain.model.artistKeyOf
import com.seamusic.ui.components.BackButton
import com.seamusic.ui.components.CoverArt
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.components.StaticSongList
import com.seamusic.ui.components.rememberArtistImage
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/** One artist: a portrait header followed by every track they are credited on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
    artistId: Long,
    onBack: () -> Unit,
    onPlay: (queue: List<Song>, start: Song) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ArtistDetailViewModel = koinViewModel(),
) {
    LaunchedEffect(artistId) { viewModel.load(artistId) }
    val songsState by viewModel.songs.collectAsStateWithLifecycle()
    // Nothing is drawn until the first read lands, so the empty state can never
    // flash over the screen while it is still sliding in.
    val loaded = songsState != null
    val songs = songsState.orEmpty()

    val unknownArtist = stringResource(R.string.unknown_artist)
    val unknownAlbum = stringResource(R.string.unknown_album)

    val artistName = if (loaded) {
        songs.firstOrNull()?.artist?.takeIf { it.isNotBlank() } ?: unknownArtist
    } else {
        ""
    }
    val artistKey = songs.firstOrNull()?.artistKey ?: artistKeyOf(artistId, artistName)
    val artistImage = rememberArtistImage(artistKey, artistName)

    Column(modifier = modifier.fillMaxSize()) {
        SeaTopAppBar(title = artistName, navigationIcon = { BackButton(onClick = onBack) })
        if (!loaded) {
            // Still loading; leave the content area blank rather than flashing.
        } else if (songs.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.artists_empty_title),
            )
        } else {
            StaticSongList(
                songs = songs,
                onSongClick = { song -> onPlay(songs, song) },
                onOpenAlbum = onOpenAlbum,
                subtitleOf = { song -> song.album.takeIf { it.isNotBlank() } ?: unknownAlbum },
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current),
                header = {
                    item(key = "artist-header") {
                        ArtistHeader(
                            artistName = artistName,
                            albumCount = songs.map { it.albumKey }.distinct().size,
                            songCount = songs.size,
                            totalMs = songs.sumOf { it.durationMs },
                            imageUrl = artistImage,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun ArtistHeader(
    artistName: String,
    albumCount: Int,
    songCount: Int,
    totalMs: Long,
    imageUrl: String?,
) {
    val separator = stringResource(R.string.meta_separator)
    val meta = listOf(
        pluralStringResource(R.plurals.album_count, albumCount, albumCount),
        pluralStringResource(R.plurals.song_count, songCount, songCount),
        totalDurationLabel(totalMs),
    ).joinToString(separator)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CoverArt(
            label = artistName,
            modifier = Modifier.size(160.dp),
            url = imageUrl,
            shape = CircleShape,
        )
        Text(
            text = artistName,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = SeaSpacing.lg),
        )
        Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = SeaSpacing.sm),
        )
    }
}
