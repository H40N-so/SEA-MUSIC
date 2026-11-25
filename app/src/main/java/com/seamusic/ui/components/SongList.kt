package com.seamusic.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.seamusic.domain.model.Song
import com.seamusic.playback.PlaybackConnection
import com.seamusic.ui.theme.SeaSpacing
import org.koin.compose.koinInject

/**
 * Paged song listing. Keys are the MediaStore ids, so the list stays stable
 * while it grows and never rebuilds a row it already has.
 */
@Composable
fun SongList(
    songs: LazyPagingItems<Song>,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(vertical = SeaSpacing.sm),
    subtitleOf: ((Song) -> String?)? = null,
    onToggleFavorite: ((Song) -> Unit)? = null,
    onOpenAlbum: ((Long) -> Unit)? = null,
    onOpenArtist: ((Long) -> Unit)? = null,
    onRemove: ((Song) -> Unit)? = null,
    header: (LazyListScope.() -> Unit)? = null,
    playback: PlaybackConnection = koinInject(),
) {
    LazyColumn(modifier = modifier, contentPadding = contentPadding) {
        header?.invoke(this)
        items(count = songs.itemCount, key = songs.itemKey { it.id }, contentType = { "song" }) { index ->
            val song = songs[index] ?: return@items
            SongRow(
                song = song,
                onClick = { onSongClick(song) },
                subtitle = subtitleOf?.invoke(song),
                onToggleFavorite = onToggleFavorite?.let { toggle -> { toggle(song) } },
                onPlayNext = { playback.playNext(song) },
                onAddToQueue = { playback.addToQueue(song) },
                onOpenAlbum = onOpenAlbum
                    ?.takeIf { song.albumId != 0L }
                    ?.let { open -> { open(song.albumId) } },
                onOpenArtist = onOpenArtist
                    ?.takeIf { song.artistId != 0L }
                    ?.let { open -> { open(song.artistId) } },
                onRemove = onRemove?.let { remove -> { remove(song) } },
            )
        }
    }
}

/** Non-paged variant for lists that come from a single query (album, playlist). */
@Composable
fun StaticSongList(
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(vertical = SeaSpacing.sm),
    subtitleOf: ((Song) -> String?)? = null,
    onToggleFavorite: ((Song) -> Unit)? = null,
    onOpenAlbum: ((Long) -> Unit)? = null,
    onOpenArtist: ((Long) -> Unit)? = null,
    onRemove: ((Song) -> Unit)? = null,
    header: (LazyListScope.() -> Unit)? = null,
    playback: PlaybackConnection = koinInject(),
) {
    LazyColumn(modifier = modifier, state = listState, contentPadding = contentPadding) {
        header?.invoke(this)
        items(items = songs, key = { it.id }, contentType = { "song" }) { song ->
            SongRow(
                song = song,
                onClick = { onSongClick(song) },
                subtitle = subtitleOf?.invoke(song),
                onToggleFavorite = onToggleFavorite?.let { toggle -> { toggle(song) } },
                onPlayNext = { playback.playNext(song) },
                onAddToQueue = { playback.addToQueue(song) },
                onOpenAlbum = onOpenAlbum
                    ?.takeIf { song.albumId != 0L }
                    ?.let { open -> { open(song.albumId) } },
                onOpenArtist = onOpenArtist
                    ?.takeIf { song.artistId != 0L }
                    ?.let { open -> { open(song.artistId) } },
                onRemove = onRemove?.let { remove -> { remove(song) } },
            )
        }
    }
}
