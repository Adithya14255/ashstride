package com.ashstride.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.components.NavIcon
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.theme.Ui

/**
 * The bottom bar: a floating pill, 64dp tall and 16dp in from the bottom and the sides, on a glassy night surface with a
 * hairline edge. The selected tab sits in an ember-tinted pill with its icon filled and its label lit; the others are quiet.
 */
@Composable
fun ConstellationNav(selected: Tab, onSelect: (Tab) -> Unit) {
    val barShape = RoundedCornerShape(32.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(barShape)
                .background(Ui.Card.copy(alpha = 0.94f), barShape)
                .border(1.dp, Ui.StrokeHi, barShape)
                .padding(6.dp),
        ) {
            Tab.values().forEach { t ->
                NavItem(t, t == selected, onClick = { onSelect(t) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NavItem(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(260), label = "navItem")
    val tint = lerp(Ui.Text3, Ui.Ember, lit)
    val pill = RoundedCornerShape(26.dp)
    Box(
        modifier
            .fillMaxHeight()
            .clip(pill)
            .background(Ui.Ember.copy(alpha = 0.16f * lit), pill)
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            NavIcon(tab.glyph, tint, filled = selected, iconSize = 22.dp)
            TrackedLabel(
                tab.label,
                color = tint,
                size = 10.sp,
                spacing = 1.sp,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}
