package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.theme.Sky

/** Small tracked capitals for labels, distances and counts: the crisp sans of the Cosmic Lantern look. */
@Composable
fun TrackedLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Sky.Muted,
    size: TextUnit = 12.sp,
    spacing: TextUnit = 2.4.sp,
    textAlign: TextAlign? = null,
) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = color,
        fontSize = size,
        lineHeight = size * 1.35f,
        letterSpacing = spacing,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        textAlign = textAlign,
    )
}

/**
 * Big numbers and display headings in a thin editorial serif. The app bundles no font files, so this is the system
 * serif at its lightest weight; devices without a light serif show the regular one.
 */
@Composable
fun SerifNumber(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Sky.Bright, textAlign: TextAlign? = null) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = size,
        lineHeight = size * 1.1f,
        letterSpacing = 1.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Light,
        textAlign = textAlign,
    )
}

/** A single hairline of gold, used instead of a box to separate groups. */
@Composable
fun SkyHair(modifier: Modifier = Modifier, alpha: Float = 0.45f) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Sky.DustLine.copy(alpha = alpha)))
}

/** A thin progress line that ends in a small bright star. */
@Composable
fun HairBar(fraction: Float, modifier: Modifier = Modifier, color: Color = Sky.Fire) {
    val f = fraction.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val y = size.height / 2f
        drawLine(Sky.Muted.copy(alpha = 0.28f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        if (f > 0f) {
            val x = size.width * f
            drawLine(color, Offset(0f, y), Offset(x, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(Sky.Bright, 3.dp.toPx(), Offset(x, y))
        }
    }
}
