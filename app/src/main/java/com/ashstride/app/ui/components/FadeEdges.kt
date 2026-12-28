package com.ashstride.app.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Fades whatever scrolls out at the ends where there is more of it, so that no word or line is cut through. Put it before the scroll. */
fun Modifier.fadeWhereMore(scroll: ScrollState, sideways: Boolean = false, edge: Dp = 32.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val length = if (sideways) size.width else size.height
        val most = minOf(edge.toPx(), length / 3f)
        if (most <= 0f || scroll.maxValue == Int.MAX_VALUE) return@drawWithContent
        val before = minOf(most, scroll.value.toFloat())
        val after = minOf(most, (scroll.maxValue - scroll.value).toFloat())
        fun fade(from: Float, to: Float) {
            val colors = listOf(Color.Transparent, Color.Black)
            drawRect(if (sideways) Brush.horizontalGradient(colors, from, to) else Brush.verticalGradient(colors, from, to), blendMode = BlendMode.DstIn)
        }
        if (before > 0.5f) fade(0f, before)
        if (after > 0.5f) fade(length, length - after)
    }

/** The same for a list under a fixed header: what goes up behind the header fades instead of being cut through. */
fun Modifier.fadeUnderHeader(list: LazyListState, edge: Dp = 24.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val most = edge.toPx()
        val fade = if (list.firstVisibleItemIndex > 0) most else minOf(most, list.firstVisibleItemScrollOffset.toFloat())
        if (fade > 0.5f) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, fade), blendMode = BlendMode.DstIn)
    }
