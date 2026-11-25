package com.seamusic.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** Corner radii stay on a small, consistent ladder so surfaces read as one family. */
val SeaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Everything is laid out on a 4dp sub-grid of the 8dp base grid. */
object SeaSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp

    /** Horizontal gutter used by every list and grid. */
    val gutter = 16.dp

    /** Standard height of the mini player. */
    val miniPlayerHeight = 64.dp
}

/**
 * How much room the floating player card needs at the bottom of a scrolling
 * screen, above that screen's own bottom inset (the bottom bar or the system
 * bar). It is zero while nothing is playing, so a list is only ever padded by
 * exactly what is covering it, and its last row can always clear the card.
 */
val LocalBottomOverlayPadding = staticCompositionLocalOf { 0.dp }
