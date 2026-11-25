package com.seamusic.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.seamusic.R
import kotlin.math.min

// Two quads per glyph, in a 24x24 viewport. Play is a triangle split down the
// middle; each half's four corners travel straight to the matching corner of a
// pause bar, so the triangle literally unfolds into the two bars.
private val PlayLeft = floatArrayOf(8f, 5f, 11f, 7f, 11f, 17f, 8f, 19f)
private val PauseLeft = floatArrayOf(7f, 5f, 10f, 5f, 10f, 19f, 7f, 19f)
private val PlayRight = floatArrayOf(11f, 7f, 19f, 12f, 19f, 12f, 11f, 17f)
private val PauseRight = floatArrayOf(14f, 5f, 17f, 5f, 17f, 19f, 14f, 19f)

/**
 * The transport play/pause glyph, morphing between a triangle and two bars
 * instead of swapping icons. Drawn with a Path so no extra library is needed.
 * The first composition starts already at the right shape (no morph), and the
 * animation only runs when [isPlaying] actually changes.
 */
@Composable
fun PlayPauseIcon(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    iconSize: Dp = 24.dp,
) {
    val progress by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "playPauseMorph",
    )
    val description = stringResource(
        if (isPlaying) R.string.playback_pause else R.string.playback_play,
    )
    Canvas(
        modifier = modifier
            .size(iconSize)
            .semantics { contentDescription = description },
    ) {
        val scale = min(size.width, size.height) / 24f
        val dx = (size.width - 24f * scale) / 2f
        val dy = (size.height - 24f * scale) / 2f
        val stroke = 1.4f * scale

        fun shape(from: FloatArray, to: FloatArray) {
            val path = Path()
            for (i in 0 until 4) {
                val x = from[i * 2] + (to[i * 2] - from[i * 2]) * progress
                val y = from[i * 2 + 1] + (to[i * 2 + 1] - from[i * 2 + 1]) * progress
                val px = dx + x * scale
                val py = dy + y * scale
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color = tint)
            // A hair of round stroke over the fill takes the sharp corners off
            // the bars without changing the silhouette.
            drawPath(
                path = path,
                color = tint,
                style = Stroke(width = stroke, join = StrokeJoin.Round, cap = StrokeCap.Round),
            )
        }

        shape(PlayLeft, PauseLeft)
        shape(PlayRight, PauseRight)
    }
}
