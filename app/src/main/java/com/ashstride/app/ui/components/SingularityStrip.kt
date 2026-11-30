package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.ui.theme.Sky

/**
 * The colour stages of Eternal Singularity: one chip per stage in its real flame colour, the day range under it, the
 * stage you are on outlined and the ones still ahead dimmed.
 */
@Composable
fun SingularityStrip(total: Int, modifier: Modifier = Modifier) {
    val current = FlameEngine.singularityStageIndex(total)
    val colors = remember { SINGULARITY_STAGES.map { singularityStageColor(it) } }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            for (i in SINGULARITY_STAGES.indices) {
                val s = SINGULARITY_STAGES[i]
                val reached = i <= current && current >= 0
                val here = i == current
                Column(Modifier.width(72.dp).alpha(if (reached) 1f else 0.45f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = 10.dp.toPx()
                        if (here) {
                            drawCircle(Sky.Fire.copy(alpha = 0.35f), r * 2.3f, c)
                            drawPath(sparklePath(c.x, c.y, r * 2.2f, 1.4.dp.toPx()), Sky.Bright.copy(alpha = 0.9f))
                        }
                        drawCircle(colors[i], r, c)
                        if (here) drawCircle(Sky.Bright, r * 0.4f, c)
                        else if (!reached) drawCircle(Sky.Muted.copy(alpha = 0.6f), r, c, style = Stroke(1.dp.toPx()))
                    }
                    Text(s.name, style = MaterialTheme.typography.labelSmall, color = if (here) Sky.Dust else Sky.Silver, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.range, style = MaterialTheme.typography.labelSmall, color = Sky.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val toNext = FlameEngine.singularityDaysToNext(total)
        val note = buildString {
            if (current >= 0) append("You are on ${SINGULARITY_STAGES[current].name}.")
            if (toNext != null) append(" The colour changes in $toNext day(s).")
            append(" From day 320 the six colours repeat, every 120 days.")
        }
        Text(note.trim(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
