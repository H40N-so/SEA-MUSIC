package com.seamusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.seamusic.ui.theme.ArtworkPlaceholder

/**
 * Cover artwork for any library entity. The generated placeholder always sits
 * underneath, so an unresolved, still-loading or failed image degrades into the
 * gradient rather than a hole in the layout.
 */
@Composable
fun CoverArt(
    label: String,
    modifier: Modifier = Modifier,
    url: String? = null,
    shape: Shape = MaterialTheme.shapes.small,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        ArtworkPlaceholder(
            label = label,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
            // Skip the initials text whenever real art exists: it would only
            // flash before the image and costs a text layout on every row.
            showInitials = url.isNullOrBlank(),
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Cover corners that grow with the artwork itself: a small thumbnail keeps a
 * gentle rounding while a full-bleed player cover gets a softer, larger curve.
 * The radius is derived from the measured size at draw time, so the player's
 * morph animation gets a continuously changing corner without a recomposition.
 */
val AlbumCoverShape: Shape = object : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val side = minOf(size.width, size.height)
        return with(density) {
            val radius = (side * RADIUS_FRACTION)
                .coerceIn(MIN_RADIUS.toPx(), MAX_RADIUS.toPx())
            Outline.Rounded(
                RoundRect(
                    rect = Rect(Offset.Zero, size),
                    cornerRadius = CornerRadius(radius, radius),
                ),
            )
        }
    }
}

private const val RADIUS_FRACTION = 0.07f
private val MIN_RADIUS = 8.dp
private val MAX_RADIUS = 22.dp
