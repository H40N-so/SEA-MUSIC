package com.seamusic.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

enum class ThemeMode { System, Light, Dark, Amoled }

/**
 * A single restrained accent drives the whole scheme: the surfaces stay neutral
 * and only the accent-derived roles shift, which is what keeps the app from
 * turning into a rainbow.
 */
enum class AccentOption(val label: String, val seed: Color) {
    Sea("Sea", Color(0xFF3FD9C4)),
    Lagoon("Lagoon", Color(0xFF4CB8F0)),
    Indigo("Indigo", Color(0xFF8B93F5)),
    Orchid("Orchid", Color(0xFFC089EF)),
    Coral("Coral", Color(0xFFF0857A)),
    Amber("Amber", Color(0xFFE3AE55)),
    Moss("Moss", Color(0xFF8FC97C)),
    Slate("Slate", Color(0xFF9BA8B5)),
    ;

    companion object {
        fun fromKey(key: String?): AccentOption =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: Sea
    }
}

private val NeutralLightSurface = Color(0xFFF7F9FB)
private val NeutralLightOnSurface = Color(0xFF191C1E)
private val NeutralLightOnSurfaceVariant = Color(0xFF434A50)
private val NeutralLightOutline = Color(0xFF737A80)

private val NeutralDarkSurface = Color(0xFF0F1317)
private val NeutralDarkOnSurface = Color(0xFFE3E6E8)
private val NeutralDarkOnSurfaceVariant = Color(0xFFC1C7CC)
private val NeutralDarkOutline = Color(0xFF8B9298)

private val NeutralAmoledSurface = Color(0xFF000000)
private val NeutralAmoledContainer = Color(0xFF0B0E11)

internal data class Hsl(val h: Float, val s: Float, val l: Float)

internal fun Color.toHsl(): Hsl {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    val d = max - min
    val s = if (d == 0f) 0f else d / (1f - abs(2f * l - 1f))
    val h = when {
        d == 0f -> 0f
        max == r -> 60f * (((g - b) / d) % 6f)
        max == g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }
    return Hsl(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l)
}

internal fun hsl(h: Float, s: Float, l: Float): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val c = (1f - abs(2f * l - 1f)) * s.coerceIn(0f, 1f)
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = l - c / 2f
    val rgb = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(rgb.first + m, rgb.second + m, rgb.third + m, 1f)
}

/** Blends [this] toward [other] by [amount] (0..1). Used for tonal surfaces. */
internal fun Color.mix(other: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * t,
        green = green + (other.green - green) * t,
        blue = blue + (other.blue - blue) * t,
        alpha = 1f,
    )
}

fun buildColorScheme(mode: ThemeMode, accent: AccentOption): ColorScheme {
    val base = accent.seed.toHsl()
    val h = base.h
    val s = base.s.coerceIn(0.22f, 0.92f)

    return when (mode) {
        ThemeMode.Light -> lightColorScheme(
            primary = hsl(h, s * 0.95f, 0.33f),
            onPrimary = Color.White,
            primaryContainer = hsl(h, s * 0.7f, 0.90f),
            onPrimaryContainer = hsl(h, s * 0.9f, 0.16f),
            inversePrimary = hsl(h, s * 0.85f, 0.78f),
            secondary = hsl(h, s * 0.30f, 0.40f),
            onSecondary = Color.White,
            secondaryContainer = hsl(h, s * 0.40f, 0.91f),
            onSecondaryContainer = hsl(h, s * 0.5f, 0.17f),
            tertiary = hsl(h + 44f, s * 0.45f, 0.38f),
            onTertiary = Color.White,
            tertiaryContainer = hsl(h + 44f, s * 0.45f, 0.92f),
            onTertiaryContainer = hsl(h + 44f, s * 0.5f, 0.16f),
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
            background = NeutralLightSurface,
            onBackground = NeutralLightOnSurface,
            surface = NeutralLightSurface,
            onSurface = NeutralLightOnSurface,
            surfaceVariant = hsl(h, s * 0.10f, 0.905f),
            onSurfaceVariant = NeutralLightOnSurfaceVariant,
            surfaceTint = hsl(h, s * 0.95f, 0.33f),
            inverseSurface = Color(0xFF2E3133),
            inverseOnSurface = Color(0xFFF0F2F4),
            outline = NeutralLightOutline,
            outlineVariant = hsl(h, s * 0.08f, 0.84f),
            scrim = Color.Black,
            surfaceBright = Color(0xFFFAFCFE),
            surfaceDim = Color(0xFFD8DCE0),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF1F4F6),
            surfaceContainer = Color(0xFFEBEEF1),
            surfaceContainerHigh = Color(0xFFE4E8EB),
            surfaceContainerHighest = Color(0xFFDEE2E6),
        )

        // System is normally resolved by the theme wrapper; falling back to the
        // dark-first scheme keeps this function total for any caller.
        ThemeMode.System,
        ThemeMode.Dark -> darkColorScheme(
            primary = hsl(h, s * 0.80f, 0.79f),
            onPrimary = hsl(h, s * 0.85f, 0.13f),
            primaryContainer = hsl(h, s * 0.50f, 0.27f),
            onPrimaryContainer = hsl(h, s * 0.75f, 0.90f),
            inversePrimary = hsl(h, s * 0.95f, 0.40f),
            secondary = hsl(h, s * 0.26f, 0.76f),
            onSecondary = hsl(h, s * 0.4f, 0.15f),
            secondaryContainer = hsl(h, s * 0.22f, 0.25f),
            onSecondaryContainer = hsl(h, s * 0.35f, 0.89f),
            tertiary = hsl(h + 44f, s * 0.36f, 0.78f),
            onTertiary = hsl(h + 44f, s * 0.4f, 0.14f),
            tertiaryContainer = hsl(h + 44f, s * 0.26f, 0.26f),
            onTertiaryContainer = hsl(h + 44f, s * 0.4f, 0.90f),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            background = NeutralDarkSurface,
            onBackground = NeutralDarkOnSurface,
            surface = NeutralDarkSurface,
            onSurface = NeutralDarkOnSurface,
            surfaceVariant = hsl(h, s * 0.12f, 0.20f),
            onSurfaceVariant = NeutralDarkOnSurfaceVariant,
            surfaceTint = hsl(h, s * 0.80f, 0.79f),
            inverseSurface = NeutralDarkOnSurface,
            inverseOnSurface = Color(0xFF2B3136),
            outline = NeutralDarkOutline,
            outlineVariant = hsl(h, s * 0.10f, 0.245f),
            scrim = Color.Black,
            surfaceBright = hsl(h, s * 0.10f, 0.235f),
            surfaceDim = hsl(h, s * 0.12f, 0.055f),
            surfaceContainerLowest = hsl(h, s * 0.14f, 0.035f),
            surfaceContainerLow = hsl(h, s * 0.12f, 0.085f),
            surfaceContainer = hsl(h, s * 0.12f, 0.105f),
            surfaceContainerHigh = hsl(h, s * 0.11f, 0.145f),
            surfaceContainerHighest = hsl(h, s * 0.10f, 0.185f),
        )

        ThemeMode.Amoled -> darkColorScheme(
            primary = hsl(h, s * 0.80f, 0.79f),
            onPrimary = hsl(h, s * 0.85f, 0.13f),
            primaryContainer = hsl(h, s * 0.50f, 0.24f),
            onPrimaryContainer = hsl(h, s * 0.75f, 0.91f),
            inversePrimary = hsl(h, s * 0.95f, 0.40f),
            secondary = hsl(h, s * 0.26f, 0.76f),
            onSecondary = hsl(h, s * 0.4f, 0.15f),
            secondaryContainer = hsl(h, s * 0.20f, 0.20f),
            onSecondaryContainer = hsl(h, s * 0.35f, 0.90f),
            tertiary = hsl(h + 44f, s * 0.36f, 0.78f),
            onTertiary = hsl(h + 44f, s * 0.4f, 0.14f),
            tertiaryContainer = hsl(h + 44f, s * 0.24f, 0.21f),
            onTertiaryContainer = hsl(h + 44f, s * 0.4f, 0.91f),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF7E0009),
            onErrorContainer = Color(0xFFFFDAD6),
            background = NeutralAmoledSurface,
            onBackground = NeutralDarkOnSurface,
            surface = NeutralAmoledSurface,
            onSurface = NeutralDarkOnSurface,
            surfaceVariant = hsl(h, s * 0.10f, 0.14f),
            onSurfaceVariant = NeutralDarkOnSurfaceVariant,
            surfaceTint = hsl(h, s * 0.80f, 0.79f),
            inverseSurface = NeutralDarkOnSurface,
            inverseOnSurface = Color(0xFF2B3136),
            outline = Color(0xFF787F85),
            outlineVariant = hsl(h, s * 0.10f, 0.19f),
            scrim = Color.Black,
            surfaceBright = hsl(h, s * 0.10f, 0.19f),
            surfaceDim = Color.Black,
            // True black everywhere it can be without losing the surface ladder.
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = NeutralAmoledContainer,
            surfaceContainer = NeutralAmoledContainer.mix(hsl(h, s * 0.12f, 0.09f), 0.5f),
            surfaceContainerHigh = hsl(h, s * 0.10f, 0.105f),
            surfaceContainerHighest = hsl(h, s * 0.10f, 0.14f),
        )
    }
}
