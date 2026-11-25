package com.seamusic.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.seamusic.R

/**
 * Static instances elaborated from the upstream variable fonts so that weight
 * selection is resolved by the font family itself rather than by a synthesised
 * algorithmic weight.
 */
val Inter = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
    Font(R.font.inter_800, FontWeight.ExtraBold),
)

val Manrope = FontFamily(
    Font(R.font.manrope_700, FontWeight.Bold),
    Font(R.font.manrope_800, FontWeight.ExtraBold),
)

private val TrimBoth = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both,
)

private val TrimNone = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun display(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    tracking: Double,
    family: FontFamily = Manrope,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = TrimBoth,
)

private fun text(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    tracking: Double = 0.0,
    family: FontFamily = Inter,
    trim: LineHeightStyle = TrimNone,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = trim,
)

/**
 * Inter carries everything that is read; Manrope is reserved for large display
 * and headline moments so the two never compete at the same size.
 */
val SeaTypography = Typography(
    displayLarge = display(48, 54, FontWeight.ExtraBold, (-0.6)),
    displayMedium = display(40, 46, FontWeight.ExtraBold, (-0.5)),
    displaySmall = display(34, 40, FontWeight.Bold, (-0.4)),
    headlineLarge = display(30, 36, FontWeight.Bold, (-0.35)),
    headlineMedium = display(26, 32, FontWeight.Bold, (-0.3)),
    headlineSmall = text(23, 30, FontWeight.SemiBold, (-0.2), trim = TrimBoth),
    titleLarge = text(20, 27, FontWeight.SemiBold, (-0.15), trim = TrimBoth),
    titleMedium = text(16, 23, FontWeight.SemiBold, 0.0, trim = TrimBoth),
    titleSmall = text(14, 20, FontWeight.Medium, 0.05),
    bodyLarge = text(16, 24, FontWeight.Normal, 0.1),
    bodyMedium = text(14, 21, FontWeight.Normal, 0.15),
    bodySmall = text(12, 17, FontWeight.Normal, 0.2),
    labelLarge = text(14, 20, FontWeight.SemiBold, 0.1),
    labelMedium = text(12, 16, FontWeight.Medium, 0.3),
    labelSmall = text(11, 15, FontWeight.Medium, 0.4),
)
