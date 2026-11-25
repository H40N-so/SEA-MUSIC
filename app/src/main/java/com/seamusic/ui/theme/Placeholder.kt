package com.seamusic.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.seamusic.core.util.initialsOf
import com.seamusic.core.util.stableHue

/**
 * The last resort in the artwork chain: a tinted gradient derived from the
 * item's own identity plus its initials. Never a stock icon.
 *
 * [showInitials] is turned off whenever real artwork is on its way: the letters
 * would only flash for a frame or two and, more importantly, laying out a text
 * run per cover is the single most expensive thing a list row can do while it
 * scrolls. With no artwork at all the initials stay, so a missing cover still
 * reads as the album rather than an empty tile.
 */
@Composable
fun ArtworkPlaceholder(
    label: String,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    initialsStyle: TextStyle = MaterialTheme.typography.titleLarge,
    showInitials: Boolean = true,
) {
    val hue = remember(label) { label.stableHue() }
    val gradient = remember(hue) {
        Brush.verticalGradient(listOf(hsl(hue, 0.30f, 0.42f), hsl(hue + 22f, 0.34f, 0.22f)))
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(gradient),
        contentAlignment = Alignment.Center,
    ) {
        if (showInitials) {
            val initials = remember(label) { initialsOf(label) }
            Text(
                text = initials,
                color = Color.White.copy(alpha = 0.94f),
                style = initialsStyle,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
