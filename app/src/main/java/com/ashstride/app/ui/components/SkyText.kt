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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
import com.ashstride.app.ui.theme.Ui

/** Small tracked capitals for labels, distances and counts. */
@Composable
fun TrackedLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Ui.Text3,
    size: TextUnit = 11.sp,
    spacing: TextUnit = 1.6.sp,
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
        fontWeight = FontWeight.SemiBold,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        softWrap = true,
    )
}

/** Big numbers and display headings. [size] scales down for long strings so they stay on one line. */
@Composable
fun SerifNumber(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Ui.Text,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    weight: FontWeight = FontWeight.Light,
) {
    val fit = when {
        text.length > 9 -> size * 0.70f
        text.length > 7 -> size * 0.80f
        text.length > 5 -> size * 0.90f
        else -> size
    }
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = fit,
        lineHeight = fit * 1.05f,
        letterSpacing = (-0.2).sp,
        fontFamily = DisplaySerif,
        fontWeight = weight,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun SkyBody(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Ui.Text2,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        style = style.copy(fontFamily = LabelSans, fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 21.sp),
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
    color: Color = Ui.Text2,
    textAlign: TextAlign? = null,
    maxLines: Int = 4,
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontFamily = DisplaySerif,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A single hairline. */
@Composable
fun SkyHair(modifier: Modifier = Modifier, alpha: Float = 1f) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Ui.Stroke.copy(alpha = Ui.Stroke.alpha * alpha)))
}

/** A rounded progress bar with a warm gradient and a soft glow at its head. */
@Composable
fun HairBar(fraction: Float, modifier: Modifier = Modifier, color: Color = Ui.Ember, height: Float = 6f) {
    val f = fraction.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height((height + 6f).dp)) {
        val h = height.dp.toPx()
        val y = (size.height - h) / 2f
        val r = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(Ui.Track, Offset(0f, y), Size(size.width, h), r)
        if (f > 0f) {
            val w = maxOf(h, size.width * f)
            drawRoundRect(
                Brush.horizontalGradient(listOf(lerp(color, Color.Black, 0.25f), color, lerp(color, Color.White, 0.35f)), startX = 0f, endX = w),
                Offset(0f, y),
                Size(w, h),
                r,
            )
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), center = Offset(w - h / 2f, y + h / 2f), radius = h * 2.2f),
                radius = h * 2.2f,
                center = Offset(w - h / 2f, y + h / 2f),
            )
        }
    }
}
