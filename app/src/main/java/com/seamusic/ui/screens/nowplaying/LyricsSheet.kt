package com.seamusic.ui.screens.nowplaying

import android.widget.Toast

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seamusic.R
import com.seamusic.data.local.lyrics.sanitizeLyricText
import com.seamusic.domain.model.LyricLine
import com.seamusic.ui.components.EmptyState
import com.seamusic.ui.theme.LocalPlayerPalette
import com.seamusic.ui.theme.PlayerPalette
import com.seamusic.ui.theme.SeaSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The lyrics view for the current track, hosted inside the player sheet's
 * "Lyrics" tab. Synced lyrics follow playback and can be tapped to seek;
 * everything else is a calm, readable scroll.
 */
@Composable
fun LyricsBody(
    state: LyricsUiState,
    positionMs: Long,
    preferSynced: Boolean,
    textScale: Float,
    onSeek: (Long) -> Unit,
    onRetry: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * textScale),
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            when (state) {
                LyricsUiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                LyricsUiState.Instrumental -> EmptyState(
                    icon = Icons.Rounded.MusicOff,
                    title = stringResource(R.string.lyrics_instrumental_title),
                    body = stringResource(R.string.lyrics_instrumental_body),
                    modifier = Modifier.fillMaxSize(),
                )

                LyricsUiState.Unavailable -> EmptyState(
                    icon = Icons.Rounded.Lyrics,
                    title = stringResource(R.string.lyrics_empty_title),
                    body = stringResource(R.string.lyrics_empty_body),
                    modifier = Modifier.fillMaxSize(),
                    action = {
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.lyrics_retry))
                        }
                    },
                )

                is LyricsUiState.Content -> {
                    val lyrics = state.lyrics
                    if (lyrics.hasSynced && preferSynced) {
                        SyncedLyrics(
                            lines = lyrics.lines,
                            positionMs = positionMs,
                            onSeek = onSeek,
                            listState = listState,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        PlainLyrics(
                            text = lyrics.plain.orEmpty(),
                            listState = listState,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedLyrics(
    lines: List<LyricLine>,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val palette = LocalPlayerPalette.current

    val positionHolder = rememberUpdatedState(positionMs)
    var paused by remember { mutableStateOf(false) }
    var tappedIndex by remember { mutableStateOf(-1) }
    val activeIndexHolder = rememberUpdatedState(0)

    val items = remember(lines) {
        buildList {
            if (lines.isNotEmpty() && lines.first().startMs >= INTRO_THRESHOLD_MS) {
                add(LyricItem.Marker(0L))
            }
            lines.forEach { line ->
                if (line.text.isBlank()) {
                    add(LyricItem.Marker(line.startMs))
                } else {
                    add(LyricItem.Line(line))
                }
            }
        }
    }

    val activeIndex by remember(items) {
        derivedStateOf {
            activeItemIndex(items, positionHolder.value + LOOKAHEAD_MS)
        }
    }

    val effectiveActiveIndex = if (tappedIndex >= 0) tappedIndex else activeIndex

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                is DragInteraction.Start -> paused = true
                is DragInteraction.Stop,
                is DragInteraction.Cancel -> {
                    delay(MANUAL_SCROLL_PAUSE_MS)
                    paused = false
                    tappedIndex = -1
                    scope.launch { scrollToActive(listState, activeIndex) }
                }
                else -> Unit
            }
        }
    }

    LaunchedEffect(activeIndex) {
        if (tappedIndex >= 0 && activeIndex >= tappedIndex) {
            tappedIndex = -1
        }
    }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && !paused) {
            scrollToActive(listState, activeIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .lyricsEdgeFade(),
        contentPadding = PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = SeaSpacing.xxl,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(items, key = { index, item ->
            when (item) {
                is LyricItem.Marker -> "marker_${item.timeMs}_$index"
                is LyricItem.Line -> "line_${item.line.startMs}"
            }
        }) { index, item ->
            when (item) {
                is LyricItem.Marker -> {
                    val isActive = index == effectiveActiveIndex
                    val targetColor = if (isActive) palette.lyricLineActive else palette.lyricLine
                    val targetAlpha = if (isActive) 1f else 0.45f
                    val color by animateColorAsState(
                        targetValue = targetColor,
                        animationSpec = tween(250),
                        label = "markerColor",
                    )
                    val alpha by animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = tween(250),
                        label = "markerAlpha",
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                tappedIndex = index
                                onSeek(item.timeMs)
                                paused = false
                                scope.launch { scrollToActive(listState, index) }
                            }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "♪",
                            style = TextStyle(
                                fontSize = 22.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = color,
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(alpha)
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    scaleX = if (isActive) 1.03f else 1f
                                    scaleY = if (isActive) 1.03f else 1f
                                },
                        )
                    }
                }

                is LyricItem.Line -> {
                    val line = item.line
                    val isActive = index == effectiveActiveIndex
                    val colorTarget = if (isActive) palette.lyricLineActive else palette.lyricLine.copy(alpha = 0.45f)
                    val alphaTarget = if (isActive) 1f else 0.45f
                    val color by animateColorAsState(
                        targetValue = colorTarget,
                        animationSpec = tween(250),
                        label = "lyricColor",
                    )
                    val alpha by animateFloatAsState(
                        targetValue = alphaTarget,
                        animationSpec = tween(250),
                        label = "lyricAlpha",
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                tappedIndex = index
                                onSeek(line.startMs)
                                paused = false
                                scope.launch { scrollToActive(listState, index) }
                            }
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            text = lyricAnnotatedString(line, positionMs, palette, isActive, tappedIndex == index || effectiveActiveIndex == index),
                            style = TextStyle(
                                fontSize = 22.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = color,
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(alpha)
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    scaleX = if (isActive) 1.03f else 1f
                                    scaleY = if (isActive) 1.03f else 1f
                                },
                        )
                    }
                }
            }
        }
    }
}

private sealed class LyricItem {
    val timeMs: Long
        get() = when (this) {
            is Marker -> time
            is Line -> line.startMs
        }

    data class Marker(val time: Long) : LyricItem()
    data class Line(val line: LyricLine) : LyricItem()
}


private fun activeItemIndex(items: List<LyricItem>, positionMs: Long): Int {
    var low = 0
    var high = items.lastIndex
    var result = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (items[mid].timeMs <= positionMs) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return result
}

private suspend fun scrollToActive(listState: androidx.compose.foundation.lazy.LazyListState, index: Int) {
    if (index < 0) return
    if (listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
        listState.scrollToItem(index.coerceAtLeast(0))
    }
    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val viewport = listState.layoutInfo
    val anchor = viewport.viewportStartOffset + (viewport.viewportEndOffset - viewport.viewportStartOffset) / 3
    val diff = info.offset - anchor
    listState.animateScrollBy(
        diff.toFloat(),
        androidx.compose.animation.core.tween<Float>(durationMillis = 450, easing = androidx.compose.animation.core.FastOutSlowInEasing),
    )
}


@Composable
private fun PlainLyrics(
    text: String,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val lines = remember(text) { text.lines().map { sanitizeLyricText(it) }.filter { it.isNotBlank() } }
    val palette = LocalPlayerPalette.current

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .lyricsEdgeFade(),
        contentPadding = PaddingValues(
            horizontal = 24.dp,
            vertical = SeaSpacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "plain_label") {
            Text(
                text = stringResource(R.string.lyrics_plain_label),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onPlayerSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = SeaSpacing.sm),
            )
        }

        items(lines) { line ->
            Text(
                text = line,
                style = TextStyle(
                    fontSize = 22.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.lyricLine.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        }

        item(key = "search_synced") {
            TextButton(
                onClick = { /* handled by parent */ },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = SeaSpacing.md),
            ) {
                Text(
                    text = stringResource(R.string.lyrics_search_synced),
                    color = palette.onPlayerSecondary,
                )
            }
        }
    }
}

private fun Modifier.lyricsEdgeFade(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = EDGE_FADE.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                (fade / size.height).coerceIn(0f, 0.5f) to Color.Black,
                (1f - fade / size.height).coerceIn(0.5f, 1f) to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

private fun currentLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
    var low = 0
    var high = lines.lastIndex
    var result = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (lines[mid].timeMs <= positionMs) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return result
}

private fun lyricAnnotatedString(
    line: LyricLine,
    positionMs: Long,
    palette: PlayerPalette,
    isActive: Boolean,
    isTapped: Boolean,
): AnnotatedString {
    val words = line.words
    // Non-active lines: plain text, no word-level coloring
    if (!isActive || words.isNullOrEmpty()) return AnnotatedString(sanitizeLyricText(line.text))

    val position = if (isTapped) line.startMs else positionMs + LOOKAHEAD_MS
    return buildAnnotatedString {
        words.forEachIndexed { index, word ->
            val style = when {
                word.endMs <= position -> SpanStyle(color = palette.lyricLineActive)
                word.startMs <= position -> {
                    val span = (word.endMs - word.startMs).coerceAtLeast(1L)
                    val fraction = ((position - word.startMs).toFloat() / span).coerceIn(0f, 1f)
                    SpanStyle(color = palette.lyricLineActive.copy(alpha = 0.45f + 0.55f * fraction))
                }
                else -> SpanStyle(color = palette.lyricLineActive.copy(alpha = 0.5f))
            }
            withStyle(style) { append(sanitizeLyricText(word.text)) }
            if (index != words.lastIndex) append(' ')
        }
    }
}

private const val INTRO_THRESHOLD_MS = 3_000L
private val EDGE_FADE = 48.dp
private const val MANUAL_SCROLL_PAUSE_MS = 3_000L
private const val LOOKAHEAD_MS = 300L
private const val INSTRUMENTAL_GAP_THRESHOLD_MS = 5_000L
