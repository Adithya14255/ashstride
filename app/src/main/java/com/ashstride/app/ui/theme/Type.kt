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

// Marcellus has one weight and no italic. It is registered for every weight that is asked for, so the system never thickens or
// slants it by itself.
private fun marcellus(w: Int, style: FontStyle = FontStyle.Normal) =
    Font(R.font.marcellus, FontWeight(w), style, variationSettings = FontVariation.Settings())

// Figtree is a variable font. Without explicit settings every weight would show the file's default one.
private fun figtree(w: Int) = Font(
    R.font.figtree,
    FontWeight(w),
    FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

/** Marcellus: titles, names and big numbers. */
val DisplaySerif = FontFamily(
    marcellus(300), marcellus(400), marcellus(500), marcellus(600), marcellus(700),
    marcellus(400, FontStyle.Italic),
)

/** Figtree: everything that is read or pressed. */
val LabelSans = FontFamily(figtree(300), figtree(400), figtree(500), figtree(600), figtree(700))

private fun title(size: Float, line: Float) = TextStyle(fontFamily = DisplaySerif, fontWeight = FontWeight.Normal, fontSize = size.sp, lineHeight = line.sp)
private fun text(size: Float, line: Float, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = LabelSans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

val AshTypography = Typography(
    displayLarge = title(92f, 94f),
    displayMedium = title(56f, 60f),
    displaySmall = title(38f, 42f),
    headlineLarge = title(32f, 37f),
    headlineMedium = title(27f, 32f),
    headlineSmall = title(23f, 28f),
    titleLarge = title(20f, 25f),
    titleMedium = text(16.5f, 22f, FontWeight.SemiBold),
    titleSmall = text(15f, 20f, FontWeight.SemiBold),
    bodyLarge = text(16.5f, 24f),
    bodyMedium = text(15f, 22f),
    bodySmall = text(13.5f, 19f),
    labelLarge = text(14.5f, 19f, FontWeight.Medium),
    labelMedium = text(13f, 17f, FontWeight.Medium),
    labelSmall = text(12.5f, 16f, FontWeight.Medium),
)
