package com.seamusic.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry

/**
 * The app's motion language. Every spring lives here so the whole interface
 * moves with one personality: smoothly and without overshoot, closer to the
 * calm, settled feel of the Pixel system than to a playful bounce. All springs
 * are critically damped, so nothing ever springs back past its target.
 */
object SeaMotion {

    /** Gentle, overshoot-free entrance for content arriving on screen. */
    fun <T> enter(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)

    /** Overshoot-free exit, matched to [enter] so nothing lurches. */
    fun <T> settle(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)

    /** Smooth spring for small press/scale feedback. */
    fun <T> press(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)

    /** Plain timing used for content fades, which never want to bounce. */
    fun fade(durationMs: Int = FADE_MS): FiniteAnimationSpec<Float> = tween(durationMs)

    const val FADE_MS = 220
}

/*
 * ---------------------------------------------------------------------------
 * Navigation transitions — the one source of truth.
 *
 * Screen-to-screen navigation has exactly two systems, both defined here so no
 * destination can ever drift from its siblings:
 *
 *  - Drill-down (opening an album/artist/playlist detail and every other push):
 *    the new screen slides in from the right while the previous screen eases a
 *    quarter of the way left and fades slightly. Going back is the exact mirror.
 *    Fixed timing (not a spring) so the same push looks identical every time.
 *
 *  - Tab switching (bottom navigation): a short crossfade only, never a slide,
 *    so it can never be confused with a drill-down.
 * ---------------------------------------------------------------------------
 */

/** Shared timing for every drill-down push/pop. */
private const val NAV_DURATION_MS = 300

/** How much of the outgoing screen's width the previous screen drifts on a push. */
private const val PREVIOUS_SCREEN_DRIFT = 4 // a quarter of the width

/** Timing for the bottom-tab crossfade. */
private const val TAB_FADE_MS = 200

private val NAV_SPEC: FiniteAnimationSpec<IntOffset> =
    tween(durationMillis = NAV_DURATION_MS, easing = FastOutSlowInEasing)

private val NAV_FADE: FiniteAnimationSpec<Float> =
    tween(durationMillis = NAV_DURATION_MS, easing = FastOutSlowInEasing)

/** A new screen is pushed: it slides in from the right with a short fade. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.drillEnter(): EnterTransition =
    slideIntoContainer(SlideDirection.Left, NAV_SPEC) + fadeIn(NAV_FADE)

/** A new screen covers the current one: the current one eases left and fades. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.drillExit(): ExitTransition =
    slideOutOfContainer(SlideDirection.Left, NAV_SPEC, targetOffset = { it / PREVIOUS_SCREEN_DRIFT }) +
        fadeOut(NAV_FADE)

/** Going back: the previous screen eases back in from the left, mirroring [drillExit]. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.drillPopEnter(): EnterTransition =
    slideIntoContainer(SlideDirection.Right, NAV_SPEC, initialOffset = { it / PREVIOUS_SCREEN_DRIFT }) +
        fadeIn(NAV_FADE)

/** Going back: the covered screen slides out to the right, mirroring [drillEnter]. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.drillPopExit(): ExitTransition =
    slideOutOfContainer(SlideDirection.Right, NAV_SPEC) + fadeOut(NAV_FADE)

/** The bottom-tab crossfade: no slide, no scale, purely a short fade. */
fun tabCrossfade(): FiniteAnimationSpec<Float> = tween(durationMillis = TAB_FADE_MS)

/*
 * The album detail gets its own horizontal slide instead of the shared-cover
 * flight it used to have: the detail slides in from the right over an opaque
 * surface, while the screen it covers drifts a fifth of the way left and dims
 * slightly (a calm parallax). Closing is the exact mirror. Both directions use
 * the same timing, so open and close feel like one movement reversed.
 */

/** Timing for the album slide, shared by both directions. */
private val ALBUM_NAV_SPEC: FiniteAnimationSpec<IntOffset> =
    tween(durationMillis = NAV_DURATION_MS, easing = FastOutSlowInEasing)

/** The same timing for the dim/brighten fade accompanying the slide. */
private val ALBUM_NAV_FADE: FiniteAnimationSpec<Float> =
    tween(durationMillis = NAV_DURATION_MS, easing = FastOutSlowInEasing)

/** How far the covered screen drifts, as a fraction of its width. */
private const val ALBUM_BEHIND_DRIFT = 0.22f

/** How bright the covered screen stays during the slide (1 = unchanged). */
private const val ALBUM_BEHIND_ALPHA = 0.72f

/** The album detail slides in from the right at full width, fully opaque. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.albumEnter(): EnterTransition =
    slideIntoContainer(SlideDirection.Left, ALBUM_NAV_SPEC)

/** The album detail slides back out to the right, mirroring [albumEnter]. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.albumExit(): ExitTransition =
    slideOutOfContainer(SlideDirection.Right, ALBUM_NAV_SPEC)

/** The screen under an album detail drifts left and dims a little. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.albumBehindExit(): ExitTransition =
    slideOutOfContainer(
        SlideDirection.Left,
        ALBUM_NAV_SPEC,
        targetOffset = { -(it * ALBUM_BEHIND_DRIFT).toInt() },
    ) + fadeOut(animationSpec = ALBUM_NAV_FADE, targetAlpha = ALBUM_BEHIND_ALPHA)

/** The screen under an album detail returns from its drift, brightening back. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.albumBehindEnter(): EnterTransition =
    slideIntoContainer(
        SlideDirection.Right,
        ALBUM_NAV_SPEC,
        initialOffset = { -(it * ALBUM_BEHIND_DRIFT).toInt() },
    ) + fadeIn(animationSpec = ALBUM_NAV_FADE, initialAlpha = ALBUM_BEHIND_ALPHA)
