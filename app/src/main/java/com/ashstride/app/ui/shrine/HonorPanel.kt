package com.ashstride.app.ui.shrine

import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.AshButton
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.FeatLadder
import com.ashstride.app.domain.HonorRules
import com.ashstride.app.domain.ShrineSky
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.theme.Sky
import kotlinx.coroutines.launch

/**
 * Great feats at the shrine: honor earned from single big efforts (any day, trial or not), the three ladders of four
 * stars, and the redeem button that turns honor into Mender Shards. Rules unchanged; only the presentation is new.
 */
@Composable
fun HonorPanel(app: AshstrideApp, onOpenBadges: () -> Unit) {
    val feats by app.model.feats.collectAsStateWithLifecycle()
    val honor by app.model.honor.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkyHeading("Great feats and honor")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column {
                TrackedLabel("Honor", size = 11.sp)
                SerifNumber(Fmt.n(honor.balance), 34.sp, color = Sky.Dust)
            }
            Column(horizontalAlignment = Alignment.End) {
                TrackedLabel("Feats earned", size = 11.sp)
                SerifNumber(feats.records.size.toString(), 34.sp)
            }
        }
        HairBar(honor.balance.coerceAtMost(HonorRules.SHARD_COST) / HonorRules.SHARD_COST.toFloat(), color = Sky.Dust)
        AshButton(
                "Redeem ${HonorRules.SHARD_COST} honor for 1 shard",
            enabled = honor.canRedeem,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                scope.launch {
                    val ok = app.model.redeemHonor()
                    Toast.makeText(context, if (ok) "A shard is yours" else "Cannot redeem right now", Toast.LENGTH_SHORT).show()
                }
            },
        )
        Text(
            when {
                honor.redeemedThisWeek >= HonorRules.WEEKLY_LIMIT -> "You have redeemed ${HonorRules.WEEKLY_LIMIT} shards this week. Honor keeps until next Monday."
                honor.balance < HonorRules.SHARD_COST -> "${HonorRules.SHARD_COST - honor.balance} more honor for the next shard. At most ${HonorRules.WEEKLY_LIMIT} shards can be redeemed each week."
                else -> "${honor.redeemedThisWeek} of ${HonorRules.WEEKLY_LIMIT} redeemed this week."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Sky.Muted,
        )

        for (ladder in FeatLadder.values()) {
            val rungs = FeatEngine.rungs(ladder)
            val lit = ShrineSky.ladderLit(feats, ladder)
            val next = FeatEngine.nextRung(feats, ladder)
            val best = feats.best(ladder)
            Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TrackedLabel(ladder.label, size = 11.sp)
                    TrackedLabel(
                        "Best " + (if (ladder == FeatLadder.DAY_DISTANCE) Fmt.km(best) else Fmt.n(best.toLong())),
                        color = Sky.Silver,
                        size = 11.sp,
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    rungs.forEachIndexed { i, def ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            LadderStar(
                                rim = def.rim,
                                lit = i < lit,
                                lineLeftLit = i < lit,
                                lineRightLit = i + 1 < lit,
                                first = i == 0,
                                last = i == rungs.lastIndex,
                            )
                            TrackedLabel(def.glyph, color = if (i < lit) rimColor(def.rim) else Sky.Muted, size = 10.sp, spacing = 1.4.sp)
                        }
                    }
                }
                if (next == null) {
                    Text("Every rung reached.", color = Sky.Dust, style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(
                        "Next: " + next.title + " · " + next.description + " · +${next.honor} honor",
                        color = Sky.Silver,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    HairBar((best / next.threshold).toFloat(), color = Sky.Dust)
                }
            }
        }
        Text(
            "A feat counts whenever it happens, vigil week or not. The first time earns a badge and full honor; repeating it pays half as much each time, down to a fixed minimum.",
            style = MaterialTheme.typography.bodySmall,
            color = Sky.Muted,
        )
        AshGhostButton("See all feats and badges", onClick = onOpenBadges)
    }
}
