package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.theme.DisplaySerif
import com.ashstride.app.ui.theme.LabelSans
import com.ashstride.app.ui.theme.Sky

/** Small tracked capitals for labels, distances and counts. */
@Composable
fun TrackedLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Sky.Muted,
    size: TextUnit = 12.sp,
    spacing: TextUnit = 2.4.sp,
    textAlign: TextAlign? = null,
    maxLines: Int = 2,
) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = color,
        fontSize = size,
        lineHeight = size * 1.35f,
        letterSpacing = spacing,
        fontFamily = LabelSans,
        fontWeight = FontWeight.Medium,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        softWrap = true,
    )
}

/**
 * Big numbers and display headings. [size] scales down slightly for long strings so they stay on one line where possible.
 */
@Composable
fun SerifNumber(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Sky.Bright,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
) {
    val fit = when {
        text.length > 8 -> size * 0.72f
        text.length > 6 -> size * 0.82f
        text.length > 4 -> size * 0.92f
        else -> size
    }
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = fit,
        lineHeight = fit * 1.08f,
        letterSpacing = 0.5.sp,
        fontFamily = DisplaySerif,
        fontWeight = FontWeight.Light,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun SkyBody(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Sky.Silver,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        style = style.copy(fontFamily = LabelSans, fontSize = 15.sp, lineHeight = 21.sp),
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Italic serif for lore and shrine lines. */
@Composable
fun SkyLore(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Sky.Muted,
    textAlign: TextAlign? = null,
    maxLines: Int = 4,
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontFamily = DisplaySerif,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Light,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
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