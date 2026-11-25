package com.seamusic.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.seamusic.ui.components.CoverArt
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.components.StaticSongList
import com.seamusic.ui.components.rememberAlbumArt
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/** One album: a centred header followed by its tracks in album order. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    albumId: Long,
    onBack: () -> Unit,
    onPlay: (queue: List<Song>, start: Song) -> Unit,
    onOpenArtist: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AlbumDetailViewModel = koinViewModel(),
) {
    LaunchedEffect(albumId) { viewModel.load(albumId) }

    val songsState by viewModel.songs.collectAsStateWithLifecycle()
    // Nothing is drawn until the first read lands, so the empty state can never
    // flash over the screen while it is still sliding in.
    val loaded = songsState != null
    val songs = songsState.orEmpty()

    val unknownAlbum = stringResource(R.string.unknown_album)
    val unknownArtist = stringResource(R.string.unknown_artist)
    val separator = stringResource(R.string.meta_separator)

    val first = songs.firstOrNull()
    val albumName = if (loaded) {
        first?.album?.takeIf { it.isNotBlank() } ?: unknownAlbum
    } else {
        ""
    }
    val artistName = first?.artist?.takeIf { it.isNotBlank() } ?: unknownArtist
    val artUrl = rememberAlbumArt(
        albumKey = first?.albumKey ?: "",
        albumTitle = first?.album.orEmpty(),
        artist = first?.artist.orEmpty(),
        albumId = first?.albumId ?: albumId,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SeaTopAppBar(
            title = albumName,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
        )
        if (!loaded) {
            // Still loading; leave the content area blank rather than flashing.
        } else if (songs.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.album_empty_title),
            )
        } else {
            StaticSongList(
                songs = songs,
                onSongClick = { song -> onPlay(songs, song) },
                onOpenArtist = onOpenArtist,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current),
                header = {
                    item(key = "album-header") {
                        AlbumHeader(
                            albumName = albumName,
                            artistName = artistName,
                            year = first?.year ?: 0,
                            songCount = songs.size,
                            totalMs = songs.sumOf { it.durationMs },
                            separator = separator,
                            artUrl = artUrl,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun AlbumHeader(
    albumName: String,
    artistName: String,
    year: Int,
    songCount: Int,
    totalMs: Long,
    separator: String,
    artUrl: String?,
) {
    val songLabel = pluralStringResource(R.plurals.song_count, songCount, songCount)
    val meta = listOfNotNull(
        year.takeIf { it > 0 }?.toString(),
        songLabel,
        totalDurationLabel(totalMs),
    ).joinToString(separator)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CoverArt(
            label = albumName,
            modifier = Modifier.size(180.dp),
            url = artUrl,
            shape = MaterialTheme.shapes.medium,
        )
        Text(
            text = albumName,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = SeaSpacing.lg),
        )
        Text(
            text = artistName,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = SeaSpacing.xs),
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

/** `1 hr 12 min` / `45 min`, localised. Shared with the artist detail header. */
@Composable
internal fun totalDurationLabel(totalMs: Long): String {
    val totalMinutes = (totalMs / 60_000).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> {
            val h = pluralStringResource(R.plurals.duration_hours, hours, hours)
            val m = pluralStringResource(R.plurals.duration_minutes, minutes, minutes)
            "$h $m"
        }

        hours > 0 -> pluralStringResource(R.plurals.duration_hours, hours, hours)
        else -> pluralStringResource(R.plurals.duration_minutes, minutes, minutes)
    }
}
