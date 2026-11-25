package com.seamusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.seamusic.domain.model.Song
import com.seamusic.domain.repository.PlaylistRepository
import com.seamusic.ui.theme.ArtworkPlaceholder
import org.koin.compose.koinInject

/**
 * Reusable playlist cover: 2x2 collage when 4+ unique album covers are
 * available, otherwise the first cover, otherwise a placeholder with initials.
 */
@Composable
fun PlaylistCover(
    playlistId: Long,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    placeholderLabel: String = "",
) {
    val repository: PlaylistRepository = koinInject()
    val songs by remember(playlistId) {
        repository.songsInPlaylist(playlistId)
    }.collectAsState(initial = emptyList())

    PlaylistCoverFromSongs(
        songs = songs,
        size = size,
        modifier = modifier,
        shape = shape,
        placeholderLabel = placeholderLabel,
    )
}

@Composable
fun PlaylistCoverFromSongs(
    songs: List<Song>,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    placeholderLabel: String = "",
) {
    // Unique songs by albumKey, preserving order
    val uniqueSongs = remember(songs) {
        val seen = mutableSetOf<String>()
        songs.filter { seen.add(it.albumKey) }
    }
    val coverUrls = uniqueSongs.map { rememberAlbumArt(it) }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        when {
            coverUrls.size >= 4 && coverUrls.take(4).all { it != null } -> {
                val urls = coverUrls.take(4).filterNotNull()
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.weight(1f)) {
                        CoverTile(url = urls[0], modifier = Modifier.weight(1f))
                        CoverTile(url = urls[1], modifier = Modifier.weight(1f))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        CoverTile(url = urls[2], modifier = Modifier.weight(1f))
                        CoverTile(url = urls[3], modifier = Modifier.weight(1f))
                    }
                }
            }
            coverUrls.any { it != null } -> {
                AsyncImage(
                    model = coverUrls.firstOrNull { it != null },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                // placeholder with initials
                ArtworkPlaceholder(
                    label = placeholderLabel,
                    shape = shape,
                    modifier = Modifier.fillMaxSize(),
                    showInitials = true,
                )
            }
        }
    }
}

@Composable
private fun CoverTile(url: String, modifier: Modifier = Modifier) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize(),
    )
}
