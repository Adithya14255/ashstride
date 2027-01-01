package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.theme.Ui

/**
 * The five forms of the black hole, in the order they unlock: a chip each with its unlock day. The ones you have reached
 * are lit and can be tapped to pick one as your indicator ([onPick] is null when picking is not offered here); the form
 * on show is ringed.
 */
@Composable
fun BlackHoleStrip(total: Int, shownStar: Int, modifier: Modifier = Modifier, onPick: ((Int) -> Unit)? = null) {
    val unlocked = FlameEngine.formsUnlocked(total)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val scroll = rememberScrollState()
        Row(
            Modifier.fillMaxWidth().fadeWhereMore(scroll, sideways = true).horizontalScroll(scroll).padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (i in 0 until FlameEngine.FORM_COUNT) {
                val star = FlameEngine.FIRST_FORM + i
                val reached = i < unlocked
                val here = star == shownStar
                val pal = starPalette(star)
                Column(
                    Modifier
                        .width(78.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .then(if (reached && onPick != null) Modifier.clickable { onPick(star) } else Modifier)
                        .alpha(if (reached) 1f else 0.42f)
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(30.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = 9.dp.toPx()
                        if (reached) drawCircle(pal.glow.copy(alpha = 0.35f), r * 1.9f, c)
                        drawCircle(if (reached) pal.base else pal.deep, r, c)
                        drawCircle(pal.rim.copy(alpha = if (reached) 0.9f else 0.4f), r, c, style = Stroke(1.2.dp.toPx()))
                        // A slim disk across it, like the black holes drawn in the star art.
                        drawOval(pal.light.copy(alpha = if (reached) 0.9f else 0.35f), Offset(c.x - r * 1.9f, c.y - r * 0.38f), Size(r * 3.8f, r * 0.76f), style = Stroke(1.6.dp.toPx()))
                        if (here) drawCircle(Ui.Text, r + 4.dp.toPx(), c, style = Stroke(1.2.dp.toPx()))
                    }
                    Text(
                        BLACK_HOLE_FORMS[i],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (here) pal.rim else Ui.Text,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (reached) "Unlocked" else "Day ${FlameEngine.FORM_UNLOCK_DAYS[i]}",
                        style = MaterialTheme.typography.labelSmall,
                        color = starPalette(shownStar).light,
                        maxLines = 1,
                    )
                }
            }
        }
        val next = FlameEngine.nextUnlock(total)
        val note = buildString {
            if (unlocked == 0) append("The black hole cycle begins on day 90.")
            else append("$unlocked of 5 forms unlocked.")
            if (next != null && next.first >= FlameEngine.FIRST_FORM) append(" Next: ${STAR_NAMES[next.first]} in ${Words.count(next.second, "day")}.")
            if (onPick != null && unlocked > 0) append(" Tap a lit form to wear it.")
        }
        Text(note, style = MaterialTheme.typography.bodySmall, color = starPalette(shownStar).rim)
    }
}
