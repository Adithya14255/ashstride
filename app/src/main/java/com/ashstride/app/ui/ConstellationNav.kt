package com.ashstride.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Sky

/**
 * The bottom bar as a constellation: five stars on a thin line. The active one is a larger lit star with a glow,
 * the others small dim dots, with their names underneath.
 */
@Composable
fun ConstellationNav(selected: Tab, onSelect: (Tab) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Sky.Zenith.copy(alpha = 0.92f))))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 6.dp, bottom = 6.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val y = 20.dp.toPx()
                    val inset = size.width / 10f
                    drawLine(Sky.DustLine.copy(alpha = 0.55f), Offset(inset, y), Offset(size.width - inset, y), strokeWidth = 1.dp.toPx())
                },
        ) {
            Tab.values().forEach { t ->
                NavStar(t, t == selected, onClick = { onSelect(t) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NavStar(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(320), label = "navStar")
    Column(
        modifier.selectable(
            selected = selected,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Tab,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(40.dp)) {
            val c = center
            if (lit > 0.01f) {
                val glow = 19.dp.toPx() * lit
                drawCircle(
                    Brush.radialGradient(listOf(Sky.Fire.copy(alpha = 0.5f * lit), Color.Transparent), center = c, radius = glow),
                    radius = glow,
                    center = c,
                )
                drawPath(sparklePath(c.x, c.y, 12.dp.toPx() * lit, 3.4.dp.toPx() * lit), Sky.Bright)
            }
            drawCircle(Sky.Muted.copy(alpha = 0.8f * (1f - lit)), 3.dp.toPx(), c)
        }
        TrackedLabel(
            tab.label,
            color = if (selected) Sky.Fire else Sky.Muted,
            // A long label such as OBSERVATORY gets a smaller size and less tracking so it is never cut short.
            size = if (tab.label.length > 8) 8.5.sp else 10.sp,
            spacing = if (tab.label.length > 8) 0.2.sp else 1.1.sp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = if (tab.label.length > 8) 0.dp else 2.dp),
        )
    }
}
