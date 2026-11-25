package com.seamusic.ui.screens.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seamusic.R
import com.seamusic.domain.model.albumKeyOf
import com.seamusic.playback.PlaybackUiState
import com.seamusic.playback.QueueItem
import com.seamusic.ui.components.CoverArt
import com.seamusic.ui.components.rememberAlbumArt
import com.seamusic.ui.theme.LocalPlayerPalette
import com.seamusic.ui.theme.SeaSpacing
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The live queue, hosted inside the player sheet's "Up next" tab: tap a row to
 * jump to it, drag the handle to reorder, or remove a track. Reordering is
 * issued to the player once, when the drag ends, so the list and the service
 * never disagree about the order. The tab row above already labels this panel,
 * so the list fills the space on its own.
 */
@Composable
fun QueueList(
    state: PlaybackUiState,
    onJump: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    ReorderableQueue(
        queue = state.queue,
        currentIndex = state.queueIndex,
        onJump = onJump,
        onRemove = onRemove,
        onMove = onMove,
        listState = listState,
        modifier = modifier,
    )
}

@Composable
private fun ReorderableQueue(
    queue: List<QueueItem>,
    currentIndex: Int,
    onJump: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    data class Entry(val key: String, val item: QueueItem)

    fun makeEntries(source: List<QueueItem>): List<Entry> {
        val seen = HashMap<Long, Int>()
        return source.map { item ->
            val rank = seen.getOrDefault(item.id, 0)
            seen[item.id] = rank + 1
            val key = if (rank == 0) item.id.toString() else "${item.id}#$rank"
            Entry(key, item)
        }
    }

    var displayItems by remember { mutableStateOf(makeEntries(queue)) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    val view = LocalView.current

    // Rows must never act on an index captured at composition time: the player's
    // queue shifts the moment a track is removed, so a stale index would delete
    // the wrong song. Every action resolves the row's stable key against the
    // queue as it is right now.
    val latestQueue by rememberUpdatedState(queue)
    val latestOnJump by rememberUpdatedState(onJump)
    val latestOnRemove by rememberUpdatedState(onRemove)

    fun indexOfKey(key: String): Int =
        makeEntries(latestQueue).indexOfFirst { it.key == key }

    // Rows that are mid-exit stay in the list until their collapse finishes, so
    // the player can drop the track immediately (next song starts at once) while
    // the removed row still animates out.
    var exitingKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun tick() {
        if (Build.VERSION.SDK_INT >= 34) {
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        if (displayItems.size < 2) return@rememberReorderableLazyListState
        val fromIndex = from.index.coerceIn(0, displayItems.lastIndex)
        val toIndex = to.index.coerceIn(0, displayItems.lastIndex)
        if (fromIndex == toIndex) return@rememberReorderableLazyListState
        val next = displayItems.toMutableList()
        next.add(toIndex, next.removeAt(fromIndex))
        displayItems = next
        tick()
    }

    LaunchedEffect(queue) {
        val fresh = makeEntries(queue)
        val freshKeys = fresh.map { it.key }.toSet()
        val kept = displayItems.mapNotNull { old ->
            when {
                old.key in freshKeys -> fresh.first { it.key == old.key }
                old.key in exitingKeys -> old
                else -> null
            }
        }
        val keptKeys = kept.map { it.key }.toSet()
        displayItems = kept + fresh.filter { it.key !in keptKeys }
        dragStartIndex = -1
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = SeaSpacing.sm, bottom = SeaSpacing.xxl),
    ) {
        itemsIndexed(
            items = displayItems,
            key = { _, entry -> entry.key },
        ) { index, entry ->
            val item = entry.item
            val isCurrent = item.id == queue.getOrNull(currentIndex)?.id
            ReorderableItem(reorderableState, key = entry.key) { isDragging ->
                val handleModifier = Modifier.draggableHandle(
                    onDragStarted = {
                        dragStartIndex = displayItems.indexOfFirst { it.key == entry.key }
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    },
                    onDragStopped = {
                        val from = dragStartIndex
                        val to = displayItems.indexOfFirst { it.key == entry.key }
                        dragStartIndex = -1
                        if (from >= 0 && to >= 0 && from != to) onMove(from, to)
                    },
                )
                SwipeableQueueRow(
                    item = item,
                    isCurrent = isCurrent,
                    isDragged = isDragging,
                    onClick = {
                        val target = indexOfKey(entry.key)
                        if (target >= 0) latestOnJump(target)
                    },
                    onRemove = {
                        // Ask the player to drop the track right away, but keep the
                        // row in the list until its exit animation is done.
                        exitingKeys = exitingKeys + entry.key
                        val target = indexOfKey(entry.key)
                        if (target >= 0) latestOnRemove(target)
                    },
                    onExitFinished = {
                        exitingKeys = exitingKeys - entry.key
                        displayItems = displayItems.filterNot { it.key == entry.key }
                    },
                    handleModifier = handleModifier,
                )
            }
        }
    }
}

@Composable
private fun SwipeableQueueRow(
    item: QueueItem,
    isCurrent: Boolean,
    isDragged: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onExitFinished: () -> Unit,
    handleModifier: Modifier,
) {
    val view = LocalView.current
    var wasRed by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val rowWidthPx = with(density) { maxWidth.toPx() }
        val thresholdPx = rowWidthPx * 0.4f
        val neutralThresholdPx = rowWidthPx * 0.37f
        val scope = rememberCoroutineScope()
        var offsetX by remember { mutableFloatStateOf(0f) }
        var isRemoving by remember { mutableStateOf(false) }
        val heightFactor = remember { Animatable(1f) }

        LaunchedEffect(Unit) {
            snapshotFlow { offsetX }.collect { off ->
                val absOff = kotlin.math.abs(off)
                if (thresholdPx <= 0f) return@collect
                if (!wasRed && absOff >= thresholdPx) {
                    if (Build.VERSION.SDK_INT >= 34) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    } else {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    wasRed = true
                } else if (wasRed && absOff < neutralThresholdPx) {
                    if (Build.VERSION.SDK_INT >= 34) {
                        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                    } else {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    }
                    wasRed = false
                }
            }
        }

        val isRed = thresholdPx > 0f && kotlin.math.abs(offsetX) >= thresholdPx
        val backgroundColor = if (isRed) {
            Color(0xFFE53935)
        } else if (isSystemInDarkTheme()) {
            Color(0xFF2C2C2E)
        } else {
            Color(0xFFD5D5DA)
        }
        val iconColor = if (isRed) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        val iconScale = if (isRed) 1.2f else 1.0f
        val removeLabel = stringResource(R.string.action_remove_from_queue)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height((64.dp * heightFactor.value).coerceAtLeast(0.dp))
                .clipToBounds()
                .alpha(heightFactor.value),
        ) {
            Box(modifier = Modifier.matchParentSize()) {
                val openedWidth = with(density) { kotlin.math.abs(offsetX).toDp() }
                if (openedWidth > 0.dp) {
                    val stripAlignment = if (offsetX >= 0f) Alignment.CenterStart else Alignment.CenterEnd
                    val iconAlignment = if (offsetX >= 0f) Alignment.CenterStart else Alignment.CenterEnd
                    Box(
                        modifier = Modifier
                            .align(stripAlignment)
                            .width(openedWidth)
                            .fillMaxHeight()
                            .clipToBounds()
                            .background(backgroundColor)
                            .padding(horizontal = 20.dp),
                        contentAlignment = iconAlignment,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = iconColor,
                            modifier = Modifier
                                .size(24.dp)
                                .scale(iconScale)
                                .alpha(if (openedWidth.value > 24f) 1f else 0f),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = offsetX }
                    .pointerInput(item.id) {
                        detectHorizontalDragGestures(
                            onDragStart = {},
                            onHorizontalDrag = { change, dragAmount ->
                                if (isRemoving) return@detectHorizontalDragGestures
                                change.consume()
                                offsetX = (offsetX + dragAmount).coerceIn(-rowWidthPx, rowWidthPx)
                            },
                            onDragEnd = {
                                if (!isRemoving) {
                                    val off = offsetX
                                    if (thresholdPx > 0f && kotlin.math.abs(off) >= thresholdPx) {
                                        isRemoving = true
                                        if (Build.VERSION.SDK_INT >= 34) {
                                            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                                        } else {
                                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        }
                                        scope.launch {
                                            val targetX = if (off >= 0f) rowWidthPx else -rowWidthPx
                                            coroutineScope {
                                                launch {
                                                    animate(
                                                        initialValue = off,
                                                        targetValue = targetX,
                                                        animationSpec = tween(durationMillis = 180),
                                                    ) { value, _ -> offsetX = value }
                                                }
                                                launch {
                                                    heightFactor.animateTo(
                                                        0f,
                                                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                                    )
                                                }
                                            }
                                            onExitFinished()
                                        }
                                        onRemove()
                                    } else {
                                        scope.launch {
                                            animate(
                                                initialValue = off,
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium,
                                                ),
                                            ) { value, _ -> offsetX = value }
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    animate(
                                        initialValue = offsetX,
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    ) { value, _ -> offsetX = value }
                                }
                            },
                        )
                    }
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction(removeLabel) {
                                onRemove()
                                onExitFinished()
                                true
                            },
                        )
                    },
            ) {
                QueueRow(
                    item = item,
                    isCurrent = isCurrent,
                    isDragged = isDragged,
                    onClick = onClick,
                    handleModifier = handleModifier,
                    modifier = Modifier,
                )
            }
        }
    }
}

@Composable
private fun QueueRow(
    item: QueueItem,
    isCurrent: Boolean,
    isDragged: Boolean,
    onClick: () -> Unit,
    handleModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPlayerPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(
                when {
                    isDragged -> lerp(palette.topColor, palette.onPlayer, 0.06f).copy(alpha = 1f)
                    isCurrent -> palette.accent.copy(alpha = 0.12f)
                    else -> Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            label = item.album.ifBlank { item.title },
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(6.dp)),
            url = rememberAlbumArt(
                albumKey = albumKeyOf(item.albumId, item.album),
                albumTitle = item.album,
                artist = item.artist,
                albumId = item.albumId,
            ),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = if (isCurrent) palette.accent else palette.onPlayer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.artist.ifBlank { stringResource(R.string.unknown_artist) },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = palette.onPlayerSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .then(handleModifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = stringResource(R.string.queue_reorder),
                tint = if (isDragged) palette.onPlayer else palette.onPlayerDisabled,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
