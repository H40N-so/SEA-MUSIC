package com.seamusic.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seamusic.R
import com.seamusic.core.util.formatDuration
import com.seamusic.domain.model.Song
import com.seamusic.ui.theme.SeaSpacing
import org.koin.compose.koinInject

/**
 * The single list row used by every song listing in the app: cover, title,
 * artist, duration and an overflow menu. [subtitle] lets a caller replace the
 * artist line with something more useful in context.
 */
@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            label = song.album.ifBlank { song.title },
            modifier = Modifier.size(48.dp),
            url = rememberAlbumArt(song),
        )
        Spacer(Modifier.width(SeaSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle ?: song.artist.ifBlank { stringResource(R.string.unknown_artist) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(SeaSpacing.md))
        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SongOverflowMenu(
            song = song,
            onToggleFavorite = onToggleFavorite,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            onRemove = onRemove,
        )
    }
}

@Composable
private fun SongOverflowMenu(
    song: Song,
    onToggleFavorite: (() -> Unit)?,
    onPlayNext: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
    onOpenAlbum: (() -> Unit)?,
    onOpenArtist: (() -> Unit)?,
    onRemove: (() -> Unit)?,
) {
    var expanded by remember { mutableStateOf(false) }
    val songInfo = koinInject<SongInfoController>()

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.action_more),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (onPlayNext != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_play_next)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onPlayNext()
                    },
                )
            }
            if (onAddToQueue != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_add_to_queue)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onAddToQueue()
                    },
                )
            }
            if (onToggleFavorite != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (song.isFavorite) R.string.action_unlike else R.string.action_like,
                            ),
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (song.isFavorite) {
                                Icons.Rounded.Favorite
                            } else {
                                Icons.Rounded.FavoriteBorder
                            },
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        expanded = false
                        onToggleFavorite()
                    },
                )
            }
            if (onOpenAlbum != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_go_to_album)) },
                    leadingIcon = { Icon(Icons.Rounded.Album, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onOpenAlbum()
                    },
                )
            }
            if (onOpenArtist != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_go_to_artist)) },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onOpenArtist()
                    },
                )
            }
            if (onRemove != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_remove_from_playlist)) },
                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onRemove()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.song_info_title)) },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                onClick = {
                    expanded = false
                    songInfo.show(song)
                },
            )
        }
    }
}
