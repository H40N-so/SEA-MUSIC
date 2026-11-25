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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.seamusic.domain.model.Song
import com.seamusic.ui.theme.SeaSpacing

/**
 * A picker for choosing several songs at once. It lists the whole library, a
 * search box narrows it down, and every row toggles a checkbox. Songs that are
 * already in the destination playlist are shown checked and locked, so the user
 * can see at a glance what would be new.
 *
 * Confirm hands back only the songs that were actually selected, so the caller
 * never has to filter the library itself.
 *
 * @param songs every song that can be added.
 * @param unavailableIds ids already in the destination, rendered locked.
 */
@Composable
fun SongPickerSheet(
    songs: List<Song>,
    unavailableIds: Set<Long>,
    onConfirm: (List<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<Long>()) }

    val filtered = remember(query, songs) {
        val q = query.trim()
        if (q.isEmpty()) {
            songs
        } else {
            songs.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        }
    }

    SeaBottomSheet(onDismiss = onDismiss, fillHeightFraction = 0.9f) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.action_add_songs),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.song_picker_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = stringResource(R.string.search_clear),
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SeaSpacing.gutter),
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.song_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(vertical = SeaSpacing.sm),
                ) {
                    items(items = filtered, key = { it.id }) { song ->
                        val locked = song.id in unavailableIds
                        PickerRow(
                            song = song,
                            checked = locked || song.id in selected,
                            enabled = !locked,
                            locked = locked,
                            onToggle = {
                                selected = if (song.id in selected) {
                                    selected - song.id
                                } else {
                                    selected + song.id
                                }
                            },
                        )
                    }
                }
            }

            Button(
                onClick = { onConfirm(selected.toList()) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.md),
            ) {
                Text(stringResource(R.string.song_picker_confirm, selected.size))
            }
        }
    }
}

/** One selectable track: checkbox, cover, title and artist (or the lock note). */
@Composable
private fun PickerRow(
    song: Song,
    checked: Boolean,
    enabled: Boolean,
    locked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onToggle)
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = if (enabled) ({ onToggle() }) else null)
        CoverArt(
            label = song.album.ifBlank { song.title },
            modifier = Modifier.size(44.dp),
            url = rememberAlbumArt(song),
            shape = CircleShape,
        )
        Spacer(Modifier.width(SeaSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (locked) {
                    stringResource(R.string.song_picker_already)
                } else {
                    song.artist.ifBlank { stringResource(R.string.unknown_artist) }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
