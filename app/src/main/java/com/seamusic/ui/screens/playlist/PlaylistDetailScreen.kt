package com.seamusic.ui.screens.playlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.R
import com.seamusic.domain.model.Song
import com.seamusic.ui.components.BackButton
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.components.NameDialog
import com.seamusic.ui.components.PlaylistCover
import com.seamusic.ui.components.SongPickerSheet
import com.seamusic.ui.components.StaticSongList
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/** One playlist: its tracks plus add-songs, rename, delete and remove. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    onBack: () -> Unit,
    onPlay: (queue: List<Song>, start: Song) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    onSheetOpenChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PlaylistDetailViewModel = koinViewModel(),
) {
    LaunchedEffect(playlistId) { viewModel.load(playlistId) }
    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val songsState by viewModel.songs.collectAsStateWithLifecycle()
    val songsLoaded = songsState != null
    val songs = songsState.orEmpty()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    val librarySongs by viewModel.librarySongs.collectAsStateWithLifecycle()

    var menuExpanded by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var addingSongs by remember { mutableStateOf(false) }

    LaunchedEffect(deleted) { if (deleted) onBack() }

    LaunchedEffect(addingSongs) { onSheetOpenChange(addingSongs) }
    DisposableEffect(Unit) { onDispose { onSheetOpenChange(false) } }

    val name = playlist?.name.orEmpty()
    val totalDurationMs = songs.sumOf { it.durationMs }

    val listState = rememberLazyListState()
    val firstIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    val firstOffset by remember { derivedStateOf { listState.firstVisibleItemScrollOffset } }

    val density = LocalDensity.current
    val titleThresholdPx = remember(density) { with(density) { 260.dp.toPx() } }
    val buttonThresholdPx = remember(density) { with(density) { 320.dp.toPx() } }
    val bgThresholdPx = remember(density) { with(density) { 96.dp.toPx() } }
    val coverThresholdPx = remember(density) { with(density) { 220.dp.toPx() } }

    val titleAlpha by remember {
        derivedStateOf {
            if (firstIndex > 0) 1f else (firstOffset / titleThresholdPx).coerceIn(0f, 1f)
        }
    }
    val topBarBgAlpha by remember {
        derivedStateOf {
            if (firstIndex > 0) 1f else (firstOffset / bgThresholdPx).coerceIn(0f, 1f)
        }
    }
    val showFloatingPlay by remember {
        derivedStateOf {
            firstIndex > 0 || firstOffset > buttonThresholdPx
        }
    }

    val openPicker: () -> Unit = {
        addingSongs = true
        viewModel.loadLibrarySongs()
    }
    val playAll: () -> Unit = { if (songs.isNotEmpty()) onPlay(songs, songs.first()) }
    val shuffleAll: () -> Unit = {
        if (songs.isNotEmpty()) {
            val shuffled = songs.shuffled()
            onPlay(shuffled, shuffled.first())
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!songsLoaded) {
            // Still loading
        } else if (songs.isEmpty()) {
            EmptyState(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.playlist_empty_title),
                body = stringResource(R.string.playlist_empty_body),
                action = {
                    Button(onClick = openPicker) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(SeaSpacing.sm))
                        Text(stringResource(R.string.action_add_songs))
                    }
                },
            )
        } else {
            StaticSongList(
                songs = songs,
                onSongClick = { song -> onPlay(songs, song) },
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onRemove = { song -> viewModel.removeSong(song.id) },
                modifier = Modifier.fillMaxSize(),
                listState = listState,
                contentPadding = PaddingValues(bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current),
                header = {
                    item(key = "playlist-header") {
                        PlaylistHeader(
                            playlistId = playlistId,
                            name = name,
                            songCount = songs.size,
                            totalDurationMs = totalDurationMs,
                            coverThresholdPx = coverThresholdPx,
                            listState = listState,
                            onPlay = playAll,
                            onShuffle = shuffleAll,
                            onAdd = openPicker,
                        )
                    }
                },
            )
        }

        // Fixed top bar overlay
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(2f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = topBarBgAlpha))
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = SeaSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton(onClick = onBack)
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(titleAlpha),
                )
                IconButton(onClick = shuffleAll) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.playback_shuffle_on),
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.action_more),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_rename)) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                renaming = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_delete)) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                confirmingDelete = true
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showFloatingPlay,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = SeaSpacing.gutter, bottom = LocalBottomOverlayPadding.current + SeaSpacing.lg),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = playAll),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.playback_play),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        val catalog = librarySongs
        if (addingSongs && catalog != null) {
            SongPickerSheet(
                songs = catalog,
                unavailableIds = remember(songs) { songs.map { it.id }.toSet() },
                onConfirm = { ids ->
                    viewModel.addSongs(ids)
                    addingSongs = false
                },
                onDismiss = { addingSongs = false },
            )
        }

        if (renaming) {
            NameDialog(
                title = stringResource(R.string.action_rename),
                confirmLabel = stringResource(R.string.action_save),
                initialValue = name,
                onConfirm = { newName ->
                    viewModel.rename(newName)
                    renaming = false
                },
                onDismiss = { renaming = false },
            )
        }
        if (confirmingDelete) {
            AlertDialog(
                onDismissRequest = { confirmingDelete = false },
                title = { Text(stringResource(R.string.playlist_delete_title)) },
                text = { Text(stringResource(R.string.playlist_delete_body, name)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmingDelete = false
                            viewModel.delete()
                        },
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmingDelete = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun PlaylistHeader(
    playlistId: Long,
    name: String,
    songCount: Int,
    totalDurationMs: Long,
    coverThresholdPx: Float,
    listState: LazyListState,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = SeaSpacing.gutter,
                end = SeaSpacing.gutter,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 56.dp + SeaSpacing.md,
                bottom = SeaSpacing.lg,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlaylistCover(
            playlistId = playlistId,
            size = 220.dp,
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .aspectRatio(1f)
                .shadow(8.dp, MaterialTheme.shapes.large)
                .graphicsLayer {
                    val progress = (listState.firstVisibleItemScrollOffset / coverThresholdPx)
                        .coerceIn(0f, 1f)
                    alpha = 1f - 0.3f * progress
                    scaleX = 1f - 0.05f * progress
                    scaleY = 1f - 0.05f * progress
                },
            placeholderLabel = name,
        )
        Spacer(Modifier.height(SeaSpacing.lg))
        Text(
            text = name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(SeaSpacing.xs))
        Text(
            text = "$songCount lagu • ${formatDuration(totalDurationMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(SeaSpacing.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SeaSpacing.xl, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(
                onClick = onPlay,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.playback_play))
            }
            IconButton(onClick = onShuffle) {
                Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.playback_shuffle_on))
            }
            IconButton(onClick = onAdd) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = stringResource(R.string.action_add_songs))
            }
        }
        Spacer(Modifier.height(SeaSpacing.md))
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}
