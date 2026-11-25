package com.seamusic.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.seamusic.ui.theme.SeaMotion
import com.seamusic.ui.theme.SeaSpacing
import kotlinx.coroutines.launch

/**
 * A bottom sheet with a smooth, bottom-anchored entrance the app owns end to
 * end. It slides up from the edge on a soft spring, can be dragged down by its
 * handle (or dismissed by tapping the scrim / pressing back), and animates the
 * whole way out before it is removed from composition.
 *
 * Callers compose it only while it should be open — the exit animation is
 * finished here before [onDismiss] fires, so the parent can simply drop it.
 *
 * @param fillHeightFraction fixed fraction of the screen height to occupy, or
 *   null to wrap the content (capped at 94% of the screen).
 */
@Composable
fun SeaBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    fillHeightFraction: Float? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    // 0f = fully on screen, 1f = fully off, measured against the sheet height.
    val progress = remember { Animatable(1f) }
    var sheetHeightPx by remember { mutableFloatStateOf(1f) }
    val scrimInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(Unit) {
        progress.animateTo(0f, SeaMotion.enter())
    }

    val dismiss: () -> Unit = {
        scope.launch {
            progress.animateTo(1f, SeaMotion.settle())
            onDismiss()
        }
    }

    BackHandler(onBack = dismiss)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val sheetMaxHeight = maxHeight * 0.94f
        // A fixed fraction means the sheet owns a definite height, so weighted
        // content (scrolling lists) can fill the leftover space. Wrapped content
        // instead sizes itself and simply caps at the screen.
        val filled = fillHeightFraction != null

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (1f - progress.value).coerceIn(0f, 1f) * SCRIM_ALPHA }
                .background(MaterialTheme.colorScheme.scrim)
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = dismiss,
                ),
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(
                    if (filled) {
                        Modifier.fillMaxHeight(fillHeightFraction!!)
                    } else {
                        Modifier.heightIn(max = sheetMaxHeight)
                    },
                )
                .onSizeChanged { sheetHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .graphicsLayer { translationY = progress.value * sheetHeightPx },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 3.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (filled) Modifier.fillMaxHeight() else Modifier),
            ) {
                DragHandle(
                    modifier = Modifier.draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { delta ->
                            scope.launch {
                                progress.snapTo(
                                    (progress.value + delta / sheetHeightPx).coerceIn(0f, 1f),
                                )
                            }
                        },
                        onDragStopped = { velocity ->
                            if (progress.value > DISMISS_THRESHOLD || velocity > FLING_VELOCITY) {
                                dismiss()
                            } else {
                                scope.launch { progress.animateTo(0f, SeaMotion.enter()) }
                            }
                        },
                    ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (filled) Modifier.weight(1f) else Modifier)
                        .navigationBarsPadding(),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun DragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = SeaSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
        )
    }
}

private const val SCRIM_ALPHA = 0.55f
private const val DISMISS_THRESHOLD = 0.3f
private const val FLING_VELOCITY = 1000f
