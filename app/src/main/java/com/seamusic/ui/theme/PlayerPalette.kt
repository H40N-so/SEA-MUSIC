package com.seamusic.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * The player's own colour world.
 *
 * The player follows the app's light/dark theme, but it never reads the app's
 * colour roles directly: it builds its own wash from the cover art and reads
 * every surface from one of these roles, so light mode stays light and dark
 * mode stays dark, and the surface can never end up with dark text on a dark
 * background. Everything inside it — the mini strip, the expanded player, the
 * queue and lyrics panels, the tabs and the compact header — reads from here.
 *
 * [scheme] is a Material colour scheme of the matching brightness built from
 * the same roles, so any standard Material component placed inside the player
 * (chips, sliders, text, icons) automatically matches.
 */
@Immutable
data class PlayerPalette(
    val topColor: Color,
    val bottomColor: Color,
    val onPlayer: Color,
    val onPlayerSecondary: Color,
    val onPlayerDisabled: Color,
    val accent: Color,
    val chipContainer: Color,
    val chipSelectedContainer: Color,
    val chipSelectedContent: Color,
    val seekActive: Color,
    val seekInactive: Color,
    val playButtonContainer: Color,
    val playButtonContent: Color,
    val lyricLine: Color,
    val lyricLineActive: Color,
    val scheme: ColorScheme,
)

/**
 * The player palette for the nearest player subtree. Defaults to a neutral dark
 * palette so previews and any stray caller still get legible light-on-dark text.
 */
val LocalPlayerPalette = staticCompositionLocalOf {
    assemblePlayerPalette(
        topColor = PlayerNeutralDark,
        bottomColor = Color(0xFF07090B),
        accentSeed = lightAccentTone(AccentOption.Sea.seed),
        dark = true,
    )
}

/** How long a track change takes to fade the palette from the old cover to the new. */
private const val PALETTE_ANIM_MS = 500

/** How much of the cover colour is mixed into the top surface in light mode. */
private const val TINT_MIX_LIGHT = 0.30f

/** How much of the (muted) cover colour is mixed into the top surface in dark mode. */
private const val TINT_MIX_DARK = 0.32f

/** How far the gradient's bottom is pulled toward black in dark mode. */
private const val BOTTOM_DARKEN = 0.72f

/** How far the gradient's bottom is deepened in light mode (a whisper, no more). */
private const val BOTTOM_DEEPEN_LIGHT = 0.05f

/** How far the tinted gradient's bottom sinks below the dark surface. */
private const val TINTED_BOTTOM_DARKEN = 0.30f

/** The calm dark the player falls back to when the art gives nothing to work with. */
private val PlayerNeutralDark = Color(0xFF121212)

/** The calm light the player falls back to in light mode. Sits a touch above
 * the app's own light surface so the floating card reads as raised, exactly as
 * the dark neutral sits a touch above the app's dark background. */
private val PlayerNeutralLight = Color(0xFFFDFDFE)

/** A near-black the chrome reads well against on a light wash. */
private val PlayerLightInk = Color(0xFF1B1C1E)

/** A neutral dark the play/pause glyph reads well against. */
private val PlayerInk = Color(0xFF10131A)

/**
 * Builds the player palette for one track, animating every colour over
 * [PALETTE_ANIM_MS] so a track change glides from the old cover's wash to the
 * new one instead of snapping. The inputs are the sampled art colour (or null
 * while it loads / when tinting is off), the user's accent seed, the
 * "album-art tinted player" toggle and whether the app is currently dark.
 */
@Composable
fun rememberPlayerPalette(
    artTint: Color?,
    accentSeed: Color,
    tinted: Boolean,
    accentFollowsCover: Boolean = false,
    dark: Boolean = true,
): PlayerPalette {
    // The background wash follows `tinted` (cover colours). The accent follows
    // the cover only when both tinting and the dedicated accent toggle are on;
    // otherwise the user's chosen accent is used, exactly as before.
    val accentBase = if (tinted && accentFollowsCover && artTint != null) artTint else accentSeed
    val targetAccent = remember(accentBase, dark) {        if (dark) lightAccentTone(accentBase) else darkAccentTone(accentBase)
    }
    val targetTop = remember(artTint, tinted, targetAccent, dark) {
        playerTopColor(artTint, tinted, targetAccent, dark)
    }
    val targetBottom = remember(artTint, tinted, targetTop, dark) {
        playerBottomColor(artTint, tinted, targetTop, dark)
    }

    val top by animateColorAsState(targetTop, tween(PALETTE_ANIM_MS), label = "playerTop")
    val bottom by animateColorAsState(targetBottom, tween(PALETTE_ANIM_MS), label = "playerBottom")
    val accent by animateColorAsState(targetAccent, tween(PALETTE_ANIM_MS), label = "playerAccent")

    return remember(top, bottom, accent, dark) {
        assemblePlayerPalette(top, bottom, accent, dark)
    }
}

/**
 * Converts the user's accent into a light tone that reads on a dark surface.
 * A light accent is what keeps selected rows, the seek bar and the active tab
 * visible without ever falling back to plain white.
 */
internal fun lightAccentTone(seed: Color): Color {
    val hsl = seed.toHsl()
    return hsl(hsl.h, hsl.s.coerceIn(0.25f, 0.70f), 0.76f)
}

/**
 * Converts the user's accent into a deep tone that reads on a light surface —
 * the same idea as [lightAccentTone], mirrored for light mode.
 */
internal fun darkAccentTone(seed: Color): Color {
    val hsl = seed.toHsl()
    return hsl(hsl.h, hsl.s.coerceIn(0.35f, 0.80f), 0.34f)
}

/**
 * The gradient's top colour: the cover colour mixed into the mode's neutral
 * surface at roughly a third strength, so the result reads as a wash rather
 * than a block of paint. In dark mode the cover is first muted and deepened so
 * it stays calm behind white text; in light mode it is lifted into a pastel so
 * dark text stays readable. Grey or almost-neutral covers fall back to the
 * neutral wash with a whisper of the accent instead. With tinting off it is
 * simply the neutral wash for the current mode, exactly as before.
 */
private fun playerTopColor(tint: Color?, tinted: Boolean, accent: Color, dark: Boolean): Color {
    val base = if (dark) PlayerNeutralDark else PlayerNeutralLight
    if (!tinted || tint == null) return base
    val hsl = tint.toHsl()
    return if (dark) {
        if (hsl.s < 0.08f) return base.mix(accent, 0.06f)
        val muted = hsl(
            hsl.h,
            hsl.s.coerceIn(0.25f, 0.55f),
            hsl.l.coerceIn(0.18f, 0.45f),
        )
        lerp(base, muted, TINT_MIX_DARK)
    } else {
        if (hsl.s < 0.08f) return base.mix(accent, 0.05f)
        val pastel = hsl(
            hsl.h,
            hsl.s.coerceIn(0.25f, 0.70f),
            hsl.l.coerceIn(0.45f, 0.75f),
        )
        lerp(base, pastel, TINT_MIX_LIGHT)
    }
}

/**
 * The gradient's bottom colour. With tinting off it keeps the existing look.
 * With tinting on it fades to the plain surface: a touch darker than the dark
 * surface, or the light surface itself, so the colour dissolves downward.
 */
private fun playerBottomColor(tint: Color?, tinted: Boolean, top: Color, dark: Boolean): Color {
    if (!tinted || tint == null) {
        return lerp(top, Color.Black, if (dark) BOTTOM_DARKEN else BOTTOM_DEEPEN_LIGHT)
    }
    return if (dark) {
        lerp(PlayerNeutralDark, Color.Black, TINTED_BOTTOM_DARKEN)
    } else {
        PlayerNeutralLight
    }
}

/** Assembles every role from the two surface colours, the accent tone and the mode. */
private fun assemblePlayerPalette(
    topColor: Color,
    bottomColor: Color,
    accentSeed: Color,
    dark: Boolean,
): PlayerPalette {
    val onPlayer = if (dark) {
        ensureContrast(Color.White, topColor, 4.5f)
    } else {
        ensureContrast(PlayerLightInk, topColor, 4.5f)
    }
    val accent = ensureContrast(accentSeed, topColor, 4.5f)

    val onPlayerSecondary = onPlayer.copy(alpha = 0.70f)
    val onPlayerDisabled = onPlayer.copy(alpha = 0.50f)

    val chipContainer = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f)
    val chipSelectedContainer = accent
    val chipSelectedContent = if (dark) {
        ensureContrast(PlayerInk, chipSelectedContainer, 4.5f)
    } else {
        ensureContrast(Color.White, chipSelectedContainer, 4.5f)
    }

    val playButtonContainer = onPlayer
    val playButtonContent = if (dark) {
        ensureContrast(PlayerInk, playButtonContainer, 4.5f)
    } else {
        ensureContrast(Color.White, playButtonContainer, 4.5f)
    }

    val surfaceHigh = if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.06f)
    val surfaceHighest = if (dark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.10f)
    val outlineVariant = if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)
    val seekInactive = if (dark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.16f)

    val scheme = if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = playButtonContent,
            primaryContainer = chipSelectedContainer,
            onPrimaryContainer = chipSelectedContent,
            secondaryContainer = chipContainer,
            onSecondaryContainer = onPlayer,
            background = bottomColor,
            onBackground = onPlayer,
            surface = bottomColor,
            onSurface = onPlayer,
            surfaceVariant = topColor,
            onSurfaceVariant = onPlayerSecondary,
            surfaceContainerLowest = bottomColor,
            surfaceContainerLow = topColor,
            surfaceContainer = topColor,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            inverseSurface = onPlayer,
            inverseOnSurface = bottomColor,
            outline = onPlayerDisabled,
            outlineVariant = outlineVariant,
            scrim = Color.Black,
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = playButtonContent,
            primaryContainer = chipSelectedContainer,
            onPrimaryContainer = chipSelectedContent,
            secondaryContainer = chipContainer,
            onSecondaryContainer = onPlayer,
            background = bottomColor,
            onBackground = onPlayer,
            surface = bottomColor,
            onSurface = onPlayer,
            surfaceVariant = topColor,
            onSurfaceVariant = onPlayerSecondary,
            surfaceContainerLowest = bottomColor,
            surfaceContainerLow = topColor,
            surfaceContainer = topColor,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            inverseSurface = onPlayer,
            inverseOnSurface = bottomColor,
            outline = onPlayerDisabled,
            outlineVariant = outlineVariant,
            scrim = Color.Black,
            error = Color(0xFFBA1A1A),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
        )
    }

    return PlayerPalette(
        topColor = topColor,
        bottomColor = bottomColor,
        onPlayer = onPlayer,
        onPlayerSecondary = onPlayerSecondary,
        onPlayerDisabled = onPlayerDisabled,
        accent = accent,
        chipContainer = chipContainer,
        chipSelectedContainer = chipSelectedContainer,
        chipSelectedContent = chipSelectedContent,
        seekActive = accent,
        seekInactive = seekInactive,
        playButtonContainer = playButtonContainer,
        playButtonContent = playButtonContent,
        lyricLine = onPlayer.copy(alpha = 0.55f),
        lyricLineActive = accent,
        scheme = scheme,
    )
}

/** WCAG contrast ratio between two colours, ignoring alpha. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/**
 * Walks [foreground]'s lightness toward the side that separates it from
 * [background] until the WCAG contrast ratio reaches [minRatio]. Returns the
 * best it could reach if the limit cannot be met, so callers always get the
 * most legible colour available.
 */
fun ensureContrast(foreground: Color, background: Color, minRatio: Float = 4.5f): Color {
    if (contrastRatio(foreground, background) >= minRatio) return foreground
    val base = foreground.toHsl()
    val towardsLight = background.luminance() < 0.5f
    var best = foreground
    var lightness = base.l
    repeat(24) {
        lightness = (lightness + if (towardsLight) 0.04f else -0.04f).coerceIn(0f, 1f)
        val candidate = hsl(base.h, base.s, lightness)
        best = candidate
        if (contrastRatio(candidate, background) >= minRatio) return candidate
    }
    return best
}
