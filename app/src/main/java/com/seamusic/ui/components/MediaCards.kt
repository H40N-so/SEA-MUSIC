package com.seamusic.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seamusic.R
import com.seamusic.domain.model.Album
import com.seamusic.domain.model.Artist
import com.seamusic.domain.model.Playlist
import com.seamusic.ui.theme.SeaSpacing

/** Album tile for the albums grid. Square artwork keeps the grid tidy. */
@Composable
fun AlbumCard(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.clickable(onClick = onClick)) {
        CoverArt(
            label = album.title.ifBlank { stringResource(R.string.unknown_album) },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            url = rememberAlbumArt(album),
            shape = MaterialTheme.shapes.medium,
        )
        Text(
            text = album.title.ifBlank { stringResource(R.string.unknown_album) },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = SeaSpacing.sm),
        )
        Text(
            text = album.artist.ifBlank { stringResource(R.string.unknown_artist) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Artist entry in the artists list. Circular portrait distinguishes it. */
@Composable
fun ArtistRow(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            label = artist.name.ifBlank { stringResource(R.string.unknown_artist) },
            modifier = Modifier.size(56.dp),
            url = rememberArtistImage(artist),
            shape = CircleShape,
        )
        Spacer(Modifier.width(SeaSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name.ifBlank { stringResource(R.string.unknown_artist) },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.album_count, artist.albumCount, artist.albumCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Playlist entry in the playlists list. */
@Composable
fun PlaylistRow(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            label = playlist.name,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.width(SeaSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
