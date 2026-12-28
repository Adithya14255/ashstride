package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.theme.DisplaySerif
import com.ashstride.app.ui.theme.LabelSans
import com.ashstride.app.ui.theme.Ui

/** The small line above or below something: what a figure means, how far along you are. */
@Composable
fun SmallLabel(text: String, modifier: Modifier = Modifier, color: Color = Ui.Text3, textAlign: TextAlign? = null, maxLines: Int = 2) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontFamily = LabelSans,
        fontWeight = FontWeight.Medium,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Big numbers and names in Marcellus. Long strings are set smaller so they stay on one line. */
@Composable
fun SerifNumber(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Ui.Text, textAlign: TextAlign? = null, maxLines: Int = 1) {
    val fit = if (maxLines > 1) size else when {
        text.length > 9 -> size * 0.72f
        text.length > 7 -> size * 0.82f
        text.length > 5 -> size * 0.92f
        else -> size
    }
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = fit,
        lineHeight = fit * 1.12f,
        fontFamily = DisplaySerif,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Ordinary reading text. */
@Composable
fun SkyBody(text: String, modifier: Modifier = Modifier, color: Color = Ui.Text2, textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier = modifier, color = color, style = MaterialTheme.typography.bodyMedium, textAlign = textAlign, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** A line of the story: the month's animal, a chapter's words. */
@Composable
fun SkyLore(text: String, modifier: Modifier = Modifier, color: Color = Ui.Text2, textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier = modifier, color = color, fontFamily = DisplaySerif, fontSize = 17.sp, lineHeight = 25.sp, textAlign = textAlign, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** A single hairline. */
@Composable
fun SkyHair(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Ui.Stroke))
}

/** A thin progress line. */
@Composable
fun HairBar(fraction: Float, modifier: Modifier = Modifier, color: Color = Ui.Ember) {
    val f = fraction.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        val r = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(Ui.Track, Offset.Zero, size, r)
        if (f > 0f) drawRoundRect(color, Offset.Zero, Size(maxOf(size.height, size.width * f), size.height), r)
    }
}
