package com.seamusic.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seamusic.R
import com.seamusic.domain.model.Playlist
import com.seamusic.ui.theme.SeaSpacing

/**
 * The destination picker for "add to playlist": it lists every playlist the user
 * owns and offers a shortcut to make a new one on the spot. Picking a row hands
 * its id back; creating one hands back the typed name.
 *
 * @param containingIds target playlists that already hold the song. Those rows
 *   say so in the accent colour instead of a track count and stop responding to
 *   taps, so the sheet doubles as a "where is this already?" answer.
 * @param onCreate called with the new name; the caller is expected to create the
 *   playlist and add the song to it, so the sheet can simply close.
 */
@Composable
fun AddToPlaylistSheet(
    playlists: List<Playlist>,
    containingIds: Set<Long>,
    onPick: (Long) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var naming by remember { mutableStateOf(false) }

    SeaBottomSheet(onDismiss = onDismiss, fillHeightFraction = 0.9f) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.action_add_to_playlist),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { naming = true }
                    .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.action_create_playlist),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = SeaSpacing.md),
                )
            }

            if (playlists.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.playlist_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = SeaSpacing.xxl),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = SeaSpacing.md),
                ) {
                    items(items = playlists, key = { it.id }) { playlist ->
                        val added = playlist.id in containingIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !added) { onPick(playlist.id) }
                                .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CoverArt(
                                label = playlist.name,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.width(SeaSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                // Once the song is in, the count gives way to a
                                // short accent-coloured note: the same "it's on"
                                // signal the like chip gives, in the same colour.
                                Text(
                                    text = if (added) {
                                        stringResource(R.string.playlist_added)
                                    } else {
                                        pluralStringResource(
                                            R.plurals.song_count,
                                            playlist.trackCount,
                                            playlist.trackCount,
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (added) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (naming) {
        NameDialog(
            title = stringResource(R.string.action_create_playlist),
            confirmLabel = stringResource(R.string.action_create),
            initialValue = "",
            onConfirm = { name ->
                naming = false
                onCreate(name)
            },
            onDismiss = { naming = false },
        )
    }
}
