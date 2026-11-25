package com.seamusic.ui.screens.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Surface

import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.R
import com.seamusic.data.sync.LibrarySyncCoordinator
import com.seamusic.domain.model.Album
import com.seamusic.domain.model.Artist
import com.seamusic.domain.model.Song
import com.seamusic.ui.components.AlbumCard
import com.seamusic.ui.components.CoverArt
import com.seamusic.ui.components.LibraryEmptyState
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.components.SectionHeader
import com.seamusic.ui.components.StaticSongList
import com.seamusic.ui.components.rememberAlbumArt
import com.seamusic.ui.components.rememberArtistImage
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaMotion
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel
import java.time.LocalTime

/**
 * The landing screen: a time-aware greeting, a spotlight on the newest arrival,
 * quick access to the curated pages, a carousel of recent covers and the most
 * recently added tracks. Everything lives in one scrollable list so long
 * libraries stay smooth.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenLikedSongs: () -> Unit,
    onOpenArtists: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecap: () -> Unit,
    onPlay: (queue: List<Song>, start: Song) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val favoriteCount by viewModel.favoriteCount.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val recentlyAddedLabel = stringResource(R.string.label_recently_added)
    val summary = listOf(
        pluralStringResource(R.plurals.song_count, songCount, songCount),
        pluralStringResource(R.plurals.album_count, albums.size, albums.size),
        pluralStringResource(R.plurals.artist_count, artists.size, artists.size),
    ).joinToString(stringResource(R.string.meta_separator))

    val spotlit = recentlyAdded.firstOrNull()
    // The albums the newest tracks belong to, most recent first, so the carousel
    // mirrors what actually just landed on the device.
    val recentAlbums = remember(recentlyAdded, albums) {
        val byId = albums.associateBy { it.id }
        val seen = mutableSetOf<String>()
        recentlyAdded.mapNotNull { byId[it.albumId] }.filter { seen.add(it.key) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SeaTopAppBar(
            title = stringResource(R.string.app_name),
            titleContent = { HomeWordmark() },
            scrollBehavior = scrollBehavior,
            actions = {
                IconButton(onClick = viewModel::rescan) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_rescan),
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.settings_open),
                    )
                }
            },
        )
        if (syncState is LibrarySyncCoordinator.State.Scanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        // The empty state is only surfaced once the scan has actually finished,
        // so a cold start never flashes it before the library has answered.
        val libraryReady = syncState is LibrarySyncCoordinator.State.Complete ||
            syncState is LibrarySyncCoordinator.State.Failed ||
            syncState is LibrarySyncCoordinator.State.PermissionRequired
        // One entrance for the whole page, played once per launch. It is a
        // slide (not a fade): the page is a full-screen layer, and animating its
        // alpha forces Android to render the entire window into an offscreen
        // buffer every frame (a 1080x2400 saveLayer), which is far more
        // expensive than the transform itself. A translation is a pure RenderNode
        // transform, so it stays cheap.
        //
        // It also starts only once the first content frame has been laid out and
        // drawn. Composing the home page for the very first time is the single
        // most expensive frame of a cold start; starting the tween on top of it
        // is what made the entrance look like a freeze. The two frame waits push
        // the tween past that frame, so it runs over a page that is already up.
        val entrance = remember { Animatable(if (homeEntranceSeen) 1f else 0f) }
        val contentReady = libraryReady && songCount > 0
        LaunchedEffect(contentReady) {
            if (homeEntranceSeen || !contentReady) return@LaunchedEffect
            homeEntranceSeen = true
            withFrameNanos { }
            withFrameNanos { }
            entrance.animateTo(1f, tween(ENTRANCE_MS, easing = FastOutSlowInEasing))
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = (1f - entrance.value) * ENTRANCE_RISE.toPx()
                },
        ) {
            if (songCount == 0) {
                if (libraryReady) {
                    LibraryEmptyState(onRescan = viewModel::rescan)
                }
            } else {
                StaticSongList(
                    songs = recentlyAdded,
                    onSongClick = { song -> onPlay(recentlyAdded, song) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current,
                    ),
                    header = {
                        item(key = "home-greeting") {
                            HomeHeader(
                                greeting = greetingText(),
                                summary = summary,
                                onPlayAll = songs.firstOrNull()?.let { first ->
                                    { onPlay(songs, first) }
                                },
                            )
                        }
                        if (spotlit != null) {
                            item(key = "home-spotlight") {
                                SpotlightCard(
                                    song = spotlit,
                                    label = stringResource(R.string.home_spotlight),
                                    onClick = { onPlay(recentlyAdded, spotlit) },
                                )
                            }
                        }
                        if (recentlyPlayed.isNotEmpty()) {
                            item(key = "home-continue-header") {
                                SectionHeader(title = stringResource(R.string.label_continue_listening))
                            }
                            item(key = "home-continue") {
                                SongStrip(
                                    songs = recentlyPlayed,
                                    onPlay = { onPlay(recentlyPlayed, it) },
                                )
                            }
                        }
                        item(key = "home-quick-header") {
                            SectionHeader(title = stringResource(R.string.label_quick_access))
                        }
                        item(key = "home-quick") {
                            QuickAccess(
                                favoriteCount = favoriteCount,
                                artistCount = artists.size,
                                onOpenLikedSongs = onOpenLikedSongs,
                                onOpenArtists = onOpenArtists,
                                modifier = Modifier.padding(top = SeaSpacing.sm),
                            )
                        }
                        item(key = "home-recap") {
                            RecapBanner(onClick = onOpenRecap)
                        }
                        if (mostPlayed.isNotEmpty()) {
                            item(key = "home-repeat-header") {
                                SectionHeader(title = stringResource(R.string.label_on_repeat))
                            }
                            item(key = "home-repeat") {
                                SongStrip(
                                    songs = mostPlayed,
                                    onPlay = { onPlay(mostPlayed, it) },
                                )
                            }
                        }
                        if (artists.isNotEmpty()) {
                            item(key = "home-artists-header") {
                                SectionHeader(title = stringResource(R.string.title_artists))
                            }
                            item(key = "home-artists") {
                                ArtistsStrip(
                                    artists = artists.take(ARTIST_STRIP_LIMIT),
                                    onOpenArtist = onOpenArtist,
                                )
                            }
                        }
                        if (recentAlbums.isNotEmpty()) {
                            item(key = "home-albums-header") {
                                SectionHeader(title = stringResource(R.string.label_recent_albums))
                            }
                            item(key = "home-albums") {
                                RecentAlbumsRow(albums = recentAlbums, onOpenAlbum = onOpenAlbum)
                            }
                        }
                        if (recentlyAdded.isNotEmpty()) {
                            item(key = "home-recent-header") {
                                SectionHeader(title = recentlyAddedLabel)
                            }
                        }
                    },
                )
            }
        }
    }
}

/** Greets the listener according to the hour, so the page always feels current. */
@Composable
private fun greetingText(): String {
    val hour = remember { LocalTime.now().hour }
    return stringResource(
        when (hour) {
            in 5..11 -> R.string.greeting_morning
            in 12..16 -> R.string.greeting_afternoon
            in 17..20 -> R.string.greeting_evening
            else -> R.string.greeting_night
        },
    )
}

/**
 * The page's banner. A soft gradient card greets the listener, restates the size
 * of the library and offers a one-tap "play all", so the top of the page reads
 * as a designed header rather than a block of empty background before the
 * covers begin.
 */
@Composable
private fun HomeHeader(
    greeting: String,
    summary: String,
    onPlayAll: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = SeaSpacing.gutter,
                end = SeaSpacing.gutter,
                top = SeaSpacing.xs,
                bottom = SeaSpacing.md,
            )
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), MaterialTheme.shapes.extraLarge)
            .padding(SeaSpacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs)) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
            )
            if (onPlayAll != null) {
                FilledTonalButton(
                    onClick = onPlayAll,
                    modifier = Modifier.padding(top = SeaSpacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(SeaSpacing.sm))
                    Text(text = stringResource(R.string.home_play_all))
                }
            }
        }
    }
}

/** Horizontal strip of artist portraits, so familiar names are one tap away. */
@Composable
private fun ArtistsStrip(
    artists: List<Artist>,
    onOpenArtist: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(SeaSpacing.lg),
    ) {
        items(items = artists, key = { it.key }) { artist ->
            ArtistBubble(artist = artist, onClick = { onOpenArtist(artist.id) })
        }
    }
}

/** A round portrait with the name underneath, the way artists read at a glance. */
@Composable
private fun ArtistBubble(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = artist.name.ifBlank { stringResource(R.string.unknown_artist) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) PRESS_SCALE else 1f,
        animationSpec = SeaMotion.press(),
        label = "artist-press",
    )
    Column(
        modifier = modifier
            .width(ARTIST_ITEM_WIDTH)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SeaSpacing.sm),
    ) {
        CoverArt(
            label = name,
            modifier = Modifier.size(ARTIST_BUBBLE_SIZE),
            url = rememberArtistImage(artist),
            shape = CircleShape,
        )
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The page's hero: the newest track's cover blown up to a wide card, darkened so
 * the title stays legible, with a slow highlight sweeping across it so the card
 * feels alive. Tapping anywhere plays the recent queue from that track.
 */
@Composable
private fun SpotlightCard(
    song: Song,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = song.album.ifBlank { song.title }
    val artist = song.artist.ifBlank { stringResource(R.string.unknown_artist) }
    val art = rememberAlbumArt(song)
    val shape = MaterialTheme.shapes.large
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) PRESS_SCALE else 1f,
        animationSpec = SeaMotion.press(),
        label = "spotlight-press",
    )

    // One highlight that sweeps across as the card arrives and then rests. It is
    // read only in the draw phase, so it never recomposes, and because it runs
    // once instead of forever the app can drop back to idle when nothing else
    // is moving (an infinite transition would keep every frame on the clock).
    // It is also a once-per-launch flourish: coming back to the page from
    // another tab must not replay it.
    val sweep = remember { Animatable(if (spotlightSweepSeen) SWEEP_END else SWEEP_START) }
    LaunchedEffect(Unit) {
        if (spotlightSweepSeen) return@LaunchedEffect
        spotlightSweepSeen = true
        withFrameNanos { }
        sweep.animateTo(SWEEP_END, tween(SWEEP_MS, easing = LinearEasing))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SeaSpacing.gutter)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
    ) {
        CoverArt(
            label = title,
            url = art,
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.10f),
                            Color.Black.copy(alpha = 0.48f),
                            Color.Black.copy(alpha = 0.84f),
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    onDrawBehind {
                        val width = size.width
                        if (width <= 0f) return@onDrawBehind
                        val x = sweep.value * width
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.10f),
                                    Color.Transparent,
                                ),
                                start = Offset(x - width * 0.25f, 0f),
                                end = Offset(x + width * 0.25f, size.height),
                            ),
                        )
                    }
                },
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(SeaSpacing.lg),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = SeaSpacing.xxs),
                )
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(SeaSpacing.md))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickAccess(
    favoriteCount: Int,
    artistCount: Int,
    onOpenLikedSongs: () -> Unit,
    onOpenArtists: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SeaSpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(SeaSpacing.md),
    ) {
        QuickAccessTile(
            title = stringResource(R.string.title_liked_songs),
            subtitle = pluralStringResource(R.plurals.song_count, favoriteCount, favoriteCount),
            icon = Icons.Rounded.Favorite,
            onClick = onOpenLikedSongs,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconContainerColor = MaterialTheme.colorScheme.primary,
            iconTint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.weight(1f),
        )
        QuickAccessTile(
            title = stringResource(R.string.title_artists),
            subtitle = pluralStringResource(R.plurals.artist_count, artistCount, artistCount),
            icon = Icons.Rounded.Person,
            onClick = onOpenArtists,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconContainerColor = MaterialTheme.colorScheme.secondary,
            iconTint = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun QuickAccessTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) PRESS_SCALE else 1f,
        animationSpec = SeaMotion.press(),
        label = "quick-press",
    )
    Surface(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        },
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        interactionSource = interaction,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SeaSpacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(SeaSpacing.md)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(iconContainerColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * The personal "continue listening" / "on repeat" strips: a horizontal row of
 * compact song cards. Tapping a card plays it in the context of the strip, so
 * the queue matches exactly what the row is showing.
 */
@Composable
private fun SongStrip(
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(SeaSpacing.md),
    ) {
        items(items = songs, key = { it.id }) { song ->
            SongStripCard(song = song, onClick = { onPlay(song) })
        }
    }
}

@Composable
private fun SongStripCard(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(STRIP_CARD_WIDTH)
            .graphicsLayer {
                scaleX = 1f
                scaleY = 1f
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.spacedBy(SeaSpacing.xs),
    ) {
        CoverArt(
            label = song.title.ifBlank { stringResource(R.string.unknown_album) },
            url = rememberAlbumArt(song),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .size(STRIP_CARD_WIDTH)
                .shadow(
                    elevation = 8.dp,
                    shape = MaterialTheme.shapes.large,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.15f),
                    spotColor = Color.Black.copy(alpha = 0.25f),
                ),
        )
        Text(
            text = song.title.ifBlank { stringResource(R.string.unknown_album) },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = SeaSpacing.xs),
        )
        Text(
            text = song.artist.ifBlank { stringResource(R.string.unknown_artist) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A full-width invitation into the weekly listening recap screen. */
@Composable
private fun RecapBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) PRESS_SCALE else 1f,
        animationSpec = SeaMotion.press(),
        label = "recap-press",
    )
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = SeaSpacing.gutter, end = SeaSpacing.gutter, top = SeaSpacing.md, bottom = SeaSpacing.xs)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        interactionSource = interaction,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SeaSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SeaSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs),
            ) {
                Text(
                    text = stringResource(R.string.title_recap),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.recap_range_week),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Horizontal strip of the covers behind the newest tracks, for a quick browse. */
@Composable
private fun RecentAlbumsRow(
    albums: List<Album>,
    onOpenAlbum: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = SeaSpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(SeaSpacing.md),
    ) {
        items(items = albums, key = { it.key }) { album ->
            AlbumCard(
                album = album,
                onClick = { onOpenAlbum(album.id) },
                modifier = Modifier.width(148.dp),
            )
        }
    }
}

/**
 * The home page's decorated title: the app name set bold with wide tracking and
 * a gradient flowing between the scheme's two accent tones.
 */
@Composable
private fun HomeWordmark(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp,
            brush = Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)),
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** How many artists the home strip shows before the carousel is left to scroll. */
private const val ARTIST_STRIP_LIMIT = 15

/** The circular portrait size. Only the photo is clipped to a circle. */
private val ARTIST_BUBBLE_SIZE = 84.dp

/** The bubble's width: a little wider than the portrait so the name has room. */
private val ARTIST_ITEM_WIDTH = 112.dp

/** The width (and cover size) of a card in the personal song strips. */
private val STRIP_CARD_WIDTH = 132.dp

/** How far the page rises as it arrives, and how long that takes. */
private val ENTRANCE_RISE = 18.dp
private const val ENTRANCE_MS = 260

/** The spotlight highlight's travel, from off the left edge to past the right. */
private const val SWEEP_START = -0.35f
private const val SWEEP_END = 1.5f
private const val SWEEP_MS = 1200

/** How far a card dips under the finger, for a touch of tactile feedback. */
private const val PRESS_SCALE = 0.97f

/**
 * Whether the home page has already played its entrance this app session. Kept
 * at process scope so it plays only on the first open of the app; leaving to
 * another screen and coming back never replays it. A real relaunch starts a
 * fresh process, which is exactly the "once per launch" this is meant to be.
 */
private var homeEntranceSeen = false

/** Same idea for the spotlight's sheen: it flares once, on the first open only. */
private var spotlightSweepSeen = false
