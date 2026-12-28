package com.ashstride.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.components.NavIcon
import com.ashstride.app.ui.theme.LabelSans
import com.ashstride.app.ui.theme.Ui

/** The bottom bar: five thin drawings with their names. The open page is white, the others are dim. */
@Composable
fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    // The five names share one line, so they grow with the phone's text size only as far as "Observatory" still fits a fifth of it.
    val nameSize = with(LocalDensity.current) { minOf(12.sp.toPx(), 13.dp.toPx()).toSp() }
    Row(
        Modifier
            .fillMaxWidth()
            // The page fades out above the bar, so nothing is read through the names.
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.30f to Ui.BgBottom.copy(alpha = 0.97f), 1f to Ui.BgBottom))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 18.dp, bottom = 4.dp),
    ) {
        for (t in Tab.values()) {
            val on = t == selected
            val ink by animateColorAsState(if (on) Ui.Text else Ui.Text3, label = "navInk")
            Column(
                Modifier
                    .weight(1f)
                    .selectable(selected = on, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = { onSelect(t) })
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                NavIcon(t.glyph, ink)
                Text(t.label, fontFamily = LabelSans, fontWeight = FontWeight.Medium, fontSize = nameSize, lineHeight = nameSize * 1.3f, color = ink, maxLines = 1, softWrap = false)
            }
        }
    }
}
