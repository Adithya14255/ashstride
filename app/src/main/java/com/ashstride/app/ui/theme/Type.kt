@file:OptIn(ExperimentalTextApi::class)

package com.ashstride.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ashstride.app.R

// Both bundled fonts are variable. Without explicit variation settings every weight renders the file's default
// instance (Cormorant 300, Work Sans 400), so each weight is registered as its own instance here.
private fun cormorant(w: Int) = Font(
    R.font.cormorant_garamond,
    FontWeight(w),
    FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

private fun cormorantItalic(w: Int) = Font(
    R.font.cormorant_garamond_italic,
    FontWeight(w),
    FontStyle.Italic,
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

private fun workSans(w: Int) = Font(
    R.font.work_sans,
    FontWeight(w),
    FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

/**
 * Cormorant's own figures are old-style: 1 is drawn like a small capital I, and 3, 4, 5, 7 and 9 hang below the line, so
 * "119" reads as "II9". Lining figures stand level and read as numbers. Every style below asks for them,
 * so text that only swaps in [DisplaySerif] gets them too.
 */
const val LINING = "lnum"

/** Editorial display serif: big numbers, titles, lore. */
val DisplaySerif = FontFamily(
    cormorant(300), cormorant(400), cormorant(500), cormorant(600), cormorant(700),
    cormorantItalic(300), cormorantItalic(400), cormorantItalic(500), cormorantItalic(600),
)

/** Interface sans: labels, body, buttons, numbers in rows. */
val LabelSans = FontFamily(
    workSans(300), workSans(400), workSans(500), workSans(600), workSans(700),
)

val AshTypography = Typography(
    displayLarge = TextStyle(fontFamily = DisplaySerif, fontFeatureSettings = LINING, fontWeight = FontWeight.Light, fontSize = 84.sp, lineHeight = 86.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontFamily = DisplaySerif, fontFeatureSettings = LINING, fontWeight = FontWeight.Light, fontSize = 52.sp, lineHeight = 56.sp, letterSpacing = (-0.5).sp),
    displaySmall = TextStyle(fontFamily = DisplaySerif, fontFeatureSettings = LINING, fontWeight = FontWeight.Normal, fontSize = 38.sp, lineHeight = 42.sp),
    headlineLarge = TextStyle(fontFamily = DisplaySerif, fontFeatureSettings = LINING, fontWeight = FontWeight.Medium, fontSize = 32.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = DisplaySerif, fontFeatureSettings = LINING, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 31.sp),
    headlineSmall = TextStyle(fontFamily = DisplaySerif, fontFeatureSettings = LINING, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 27.sp),
    titleLarge = TextStyle(fontFamily = DisplaySerif, fontFeatureSettings = LINING, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = LabelSans, fontFeatureSettings = LINING, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontFamily = LabelSans, fontFeatureSettings = LINING, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontFamily = LabelSans, fontFeatureSettings = LINING, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontFamily = LabelSans, fontFeatureSettings = LINING, fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 21.sp, letterSpacing = 0.1.sp),
    bodySmall = TextStyle(fontFamily = LabelSans, fontFeatureSettings = LINING, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp),
    labelLarge = TextStyle(fontFamily = LabelSans, fontFeatureSettings = LINING, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.4.sp),
    labelMedium = TextStyle(fontFamily = LabelSans, fontFeatureSettings = LINING, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.6.sp),
    labelSmall = TextStyle(fontFamily = LabelSans, fontFeatureSettings = LINING, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp),
)
