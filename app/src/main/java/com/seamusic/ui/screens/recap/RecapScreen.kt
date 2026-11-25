package com.seamusic.ui.screens.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seamusic.R
import com.seamusic.core.util.formatRecapDuration
import com.seamusic.domain.model.AlbumStat
import com.seamusic.domain.model.Artist
import com.seamusic.domain.model.ArtistStat
import com.seamusic.domain.model.DailyStat
import com.seamusic.domain.model.RecapRange
import com.seamusic.domain.model.RecapSongSort
import com.seamusic.domain.model.Song
import com.seamusic.domain.model.SongStat
import com.seamusic.domain.model.albumKeyOf
import com.seamusic.ui.components.BackButton
import com.seamusic.ui.components.CoverArt
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.components.SeaTopAppBar
import com.seamusic.ui.components.SectionHeader
import com.seamusic.ui.components.rememberAlbumArt
import com.seamusic.ui.components.rememberArtistImage
import com.seamusic.ui.theme.LocalBottomOverlayPadding
import com.seamusic.ui.theme.SeaSpacing
import org.koin.androidx.compose.koinViewModel

/**
 * The listening recap screen: headline totals for the chosen window followed by
 * daily activity chart, top songs, top artists, top albums, and least listened tracks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecapScreen(
    onBack: () -> Unit,
    onPlay: (queue: List<Song>, start: Song) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecapViewModel = koinViewModel(),
) {
    val recap by viewModel.recap.collectAsStateWithLifecycle()
    val range by viewModel.selectedRange.collectAsStateWithLifecycle()
    val songSort by viewModel.selectedSongSort.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Column(modifier = modifier.fillMaxSize()) {
        SeaTopAppBar(
            title = stringResource(R.string.title_recap),
            navigationIcon = { BackButton(onClick = onBack) },
            scrollBehavior = scrollBehavior,
        )
        val data = recap
        when {
            data == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            data.totalListenedMs == 0L && data.topSongs.isEmpty() -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    RangeToggle(selected = range, onSelect = viewModel::setRange)
                    EmptyState(
                        icon = Icons.Rounded.BarChart,
                        title = stringResource(R.string.recap_empty_title),
                        body = stringResource(R.string.recap_empty_body),
                    )
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = SeaSpacing.xxl + LocalBottomOverlayPadding.current,
                ),
            ) {
                item(key = "recap-range") {
                    RangeToggle(selected = range, onSelect = viewModel::setRange)
                }
                item(key = "recap-hero") {
                    RecapHero(
                        totalListenedMs = data.totalListenedMs,
                        plays = data.totalPlays,
                        tracks = data.trackCount,
                        artists = data.artistCount,
                    )
                }
                if (data.dailyStats.isNotEmpty()) {
                    item(key = "recap-barchart") {
                        RecapBarChart(
                            dailyStats = data.dailyStats,
                            range = range,
                            modifier = Modifier.padding(top = SeaSpacing.md),
                        )
                    }
                }
                if (data.topSongs.isNotEmpty()) {
                    item(key = "recap-songs-header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = SeaSpacing.gutter,
                                    end = SeaSpacing.gutter,
                                    top = SeaSpacing.lg,
                                    bottom = SeaSpacing.xs,
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.recap_top_songs),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(SeaSpacing.xs)) {
                                FilterChip(
                                    selected = songSort == RecapSongSort.Time,
                                    onClick = { viewModel.setSongSort(RecapSongSort.Time) },
                                    label = { Text(stringResource(R.string.recap_sort_time)) },
                                )
                                FilterChip(
                                    selected = songSort == RecapSongSort.Plays,
                                    onClick = { viewModel.setSongSort(RecapSongSort.Plays) },
                                    label = { Text(stringResource(R.string.recap_sort_plays)) },
                                )
                            }
                        }
                    }
                    itemsIndexed(
                        items = data.topSongs,
                        key = { _, stat -> "top-song-${stat.songId}" },
                    ) { index, stat ->
                        TopSongRow(
                            rank = index + 1,
                            stat = stat,
                            onClick = {
                                val songs = data.topSongs.mapNotNull { it.song }
                                stat.song?.let { song -> onPlay(songs, song) }
                            },
                        )
                    }
                }
                if (data.topArtists.isNotEmpty()) {
                    item(key = "recap-artists-header") {
                        SectionHeader(title = stringResource(R.string.recap_top_artists))
                    }
                    itemsIndexed(
                        items = data.topArtists,
                        key = { _, stat -> "artist-${stat.name}" },
                    ) { index, stat ->
                        TopArtistRow(
                            rank = index + 1,
                            stat = stat,
                            onClick = { /* artist navigation if available */ },
                        )
                    }
                }
                if (data.topAlbums.isNotEmpty()) {
                    item(key = "recap-albums-header") {
                        SectionHeader(title = stringResource(R.string.recap_top_albums))
                    }
                    itemsIndexed(
                        items = data.topAlbums,
                        key = { _, stat -> "album-${stat.albumId}" },
                    ) { index, stat ->
                        TopAlbumRow(
                            rank = index + 1,
                            stat = stat,
                            onClick = { onOpenAlbum(stat.albumId) },
                        )
                    }
                }
                if (data.leastListenedSongs.isNotEmpty()) {
                    item(key = "recap-least-header") {
                        SectionHeader(title = stringResource(R.string.recap_least_listened))
                    }
                    itemsIndexed(
                        items = data.leastListenedSongs,
                        key = { _, stat -> "least-song-${stat.songId}" },
                    ) { index, stat ->
                        LeastListenedSongRow(
                            rank = index + 1,
                            stat = stat,
                            onClick = {
                                val songs = data.leastListenedSongs.mapNotNull { it.song }
                                stat.song?.let { song -> onPlay(songs, song) }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeToggle(
    selected: RecapRange,
    onSelect: (RecapRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(SeaSpacing.sm),
    ) {
        FilterChip(
            selected = selected == RecapRange.Week,
            onClick = { onSelect(RecapRange.Week) },
            label = { Text(stringResource(R.string.recap_range_week)) },
        )
        FilterChip(
            selected = selected == RecapRange.Month,
            onClick = { onSelect(RecapRange.Month) },
            label = { Text(stringResource(R.string.recap_range_month)) },
        )
        FilterChip(
            selected = selected == RecapRange.AllTime,
            onClick = { onSelect(RecapRange.AllTime) },
            label = { Text(stringResource(R.string.recap_range_all_time)) },
        )
    }
}

@Composable
private fun RecapHero(
    totalListenedMs: Long,
    plays: Int,
    tracks: Int,
    artists: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SeaSpacing.gutter)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.tertiaryContainer,
                    ),
                ),
            )
            .padding(SeaSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(SeaSpacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs)) {
            Text(
                text = formatRecapDuration(totalListenedMs),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(R.string.recap_stat_listened_time),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SeaSpacing.lg),
        ) {
            HeroStat(value = plays.toString(), label = stringResource(R.string.recap_stat_plays))
            HeroStat(value = tracks.toString(), label = stringResource(R.string.recap_stat_tracks))
            HeroStat(value = artists.toString(), label = stringResource(R.string.recap_stat_artists))
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs)) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun RecapBarChart(
    dailyStats: List<DailyStat>,
    range: RecapRange,
    modifier: Modifier = Modifier,
) {
    val busiest = dailyStats.firstOrNull { it.isBusiest }
    val maxMinutes = dailyStats.maxOfOrNull { it.minutes }?.coerceAtLeast(1L) ?: 1L

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SeaSpacing.gutter)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(SeaSpacing.md),
        verticalArrangement = Arrangement.spacedBy(SeaSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.recap_daily_activity),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (busiest != null && busiest.minutes > 0L) {
                Text(
                    text = stringResource(
                        R.string.recap_busiest_day,
                        busiest.dayLabel,
                        formatRecapDuration(busiest.minutes * 60_000L),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(top = SeaSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(if (dailyStats.size > 14) 2.dp else 6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            dailyStats.forEach { stat ->
                val fraction = (stat.minutes.toFloat() / maxMinutes).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fraction.coerceAtLeast(0.06f))
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(
                                if (stat.isBusiest && stat.minutes > 0L) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                },
                            ),
                    )
                }
            }
        }

        if (range == RecapRange.Week) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                dailyStats.forEach { stat ->
                    Text(
                        text = stat.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (stat.isBusiest && stat.minutes > 0L) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopSongRow(
    rank: Int,
    stat: SongStat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stat.title.ifBlank { stringResource(R.string.unknown_album) }
    val artist = stat.artist.ifBlank { stringResource(R.string.unknown_artist) }
    val artUrl = rememberAlbumArt(albumKeyOf(stat.albumId, stat.album), stat.album, stat.artist, stat.albumId)
    RankedRow(rank = rank, onClick = onClick, modifier = modifier) {
        CoverArt(
            label = title,
            url = artUrl,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.size(ROW_ART_SIZE),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatRecapDuration(stat.listenedMs),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${stat.plays} putaran",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TopArtistRow(
    rank: Int,
    stat: ArtistStat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stat.name.ifBlank { stringResource(R.string.unknown_artist) }
    val artist = Artist(id = 0L, name = name, albumCount = stat.albumCount, trackCount = stat.songCount)
    RankedRow(rank = rank, onClick = onClick, modifier = modifier) {
        CoverArt(
            label = name,
            url = rememberArtistImage(artist),
            shape = CircleShape,
            modifier = Modifier.size(ROW_ART_SIZE),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${stat.songCount} lagu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = formatRecapDuration(stat.listenedMs),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TopAlbumRow(
    rank: Int,
    stat: AlbumStat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stat.title.ifBlank { stringResource(R.string.unknown_album) }
    val artist = stat.artist.ifBlank { stringResource(R.string.unknown_artist) }
    val artUrl = rememberAlbumArt(albumKeyOf(stat.albumId, stat.title), stat.title, stat.artist, stat.albumId)
    RankedRow(rank = rank, onClick = onClick, modifier = modifier) {
        CoverArt(
            label = title,
            url = artUrl,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.size(ROW_ART_SIZE),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatRecapDuration(stat.listenedMs),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${stat.trackCount} lagu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LeastListenedSongRow(
    rank: Int,
    stat: SongStat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stat.title.ifBlank { stringResource(R.string.unknown_album) }
    val artist = stat.artist.ifBlank { stringResource(R.string.unknown_artist) }
    val artUrl = rememberAlbumArt(albumKeyOf(stat.albumId, stat.album), stat.album, stat.artist, stat.albumId)
    RankedRow(rank = rank, onClick = onClick, modifier = modifier) {
        CoverArt(
            label = title,
            url = artUrl,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.size(ROW_ART_SIZE),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SeaSpacing.xxs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatRecapDuration(stat.listenedMs),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${stat.plays} putaran",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One ranked list row: position, artwork, text and listening stat. */
@Composable
private fun RankedRow(
    rank: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SeaSpacing.gutter, vertical = SeaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SeaSpacing.md),
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(RANK_WIDTH),
        )
        content()
    }
}

/** The artwork's edge in every ranked row. */
private val ROW_ART_SIZE = 48.dp

/** The fixed gutter the rank number lives in. */
private val RANK_WIDTH = 24.dp
