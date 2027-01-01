package com.ashstride.app.ui.badges

import com.ashstride.app.ui.guide.GuideTopic
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.BadgeCatalog
import com.ashstride.app.domain.BadgeEntry
import com.ashstride.app.domain.BadgeEvaluator
import com.ashstride.app.domain.BadgeKey
import com.ashstride.app.domain.BadgeKind
import com.ashstride.app.domain.BadgeRim
import com.ashstride.app.domain.BadgeVariant
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.FeatLadder
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.BadgeArt
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import java.time.format.DateTimeFormatter
import java.util.Locale

private sealed interface Row2 {
    data class Header(val text: String) : Row2
    data class Earned(val entry: BadgeEntry) : Row2
    data class Locked(val title: String, val how: String, val sub: String, val kind: BadgeKind, val glyph: String) : Row2
}

@Composable
fun BadgesScreen(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val model = app.model
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val stats by model.stats.collectAsStateWithLifecycle()
    val entries by model.badgeEntries.collectAsStateWithLifecycle()
    val feats by model.feats.collectAsStateWithLifecycle()
    val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    var open by remember { mutableStateOf<BadgeEntry?>(null) }

    val s = snap
    val rows = ArrayList<Row2>()
    if (s != null) {
        rows += Row2.Header("Earned (${entries.size})")
        for (e in entries) rows += Row2.Earned(e)

        val have = s.badges.map { it.key }.toSet()
        val locked = ArrayList<Row2>()
        for (m in BadgeEvaluator.STREAK_MILESTONES) {
            val id = BadgeEvaluator.streakBadgeId(m)
            val got = BadgeKey(id, BadgeVariant.PURE) in have || BadgeKey(id, BadgeVariant.MENDED) in have
            if (!got) {
                locked += Row2.Locked(
                    BadgeCatalog.titleForId(id), BadgeCatalog.howFor(id),
                    "Streak now ${Fmt.n(s.streak.total)} / $m · +${Fmt.n(BadgeEvaluator.streakXp(m, BadgeVariant.PURE))} XP",
                    BadgeKind.STREAK, "$m",
                )
            }
        }
        val total = stats?.totalSteps ?: 0L
        for (m in BadgeEvaluator.STEP_MILESTONES) {
            val id = BadgeEvaluator.stepsBadgeId(m)
            if (BadgeKey(id, BadgeVariant.STANDARD) !in have) {
                locked += Row2.Locked(
                    BadgeCatalog.titleForId(id), BadgeCatalog.howFor(id),
                    "${Fmt.n(total)} / ${Fmt.n(m)} · +${Fmt.n(BadgeEvaluator.stepsXp(m))} XP",
                    BadgeKind.STEPS, BadgeCatalog.glyphForSteps(m),
                )
            }
        }
        for (ladder in FeatLadder.values()) {
            for (def in FeatEngine.rungs(ladder)) {
                if (feats.has(def.id)) continue
                locked += Row2.Locked(def.title, def.description, "Best so far ${Fmt.feat(ladder.unit, feats.best(ladder))} · +${def.honor} honor", BadgeKind.FEAT, def.glyph)
            }
        }
        rows += Row2.Header("Locked (${locked.size})")
        rows.addAll(locked)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Ui.ScreenPad + contentPadding.calculateLeftPadding(LayoutDirection.Ltr),
            end = Ui.ScreenPad,
            top = 12.dp + contentPadding.calculateTopPadding(),
            bottom = 12.dp + contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { BackHeader("Badges", onBack, tip = GuideTopic.BADGES) }
        if (s == null) item { Text("Loading your history...", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(rows) { r ->
            when (r) {
                is Row2.Header -> Text(r.text, style = MaterialTheme.typography.titleLarge, color = Ui.Text, modifier = Modifier.padding(top = 10.dp))
                is Row2.Earned -> {
                    val e = r.entry
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { open = e }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BadgeArt(e.kind, e.rim, e.glyph, e.stitched, badgeSize = 72.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(e.title, style = MaterialTheme.typography.titleMedium, color = Sky.Silver)
                            Text(e.why, style = MaterialTheme.typography.bodyMedium, color = Ui.Text2)
                            Text(
                                "${e.variantLabel} · ${dateFmt.format(e.date)} · " + (if (e.kind == BadgeKind.FEAT) "+${Fmt.n(e.honor)} honor" else "+${Fmt.n(e.xp)} XP"),
                                style = MaterialTheme.typography.bodySmall,
                                color = Sky.Muted,
                            )
                        }
                    }
                }
                is Row2.Locked -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BadgeArt(r.kind, BadgeRim.BRONZE, r.glyph, stitched = false, locked = true, badgeSize = 72.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(r.title, style = MaterialTheme.typography.titleMedium, color = Ui.Text3)
                        Text(r.how, style = MaterialTheme.typography.bodyMedium, color = Ui.Text3)
                        Text(r.sub, style = MaterialTheme.typography.bodySmall, color = Sky.Muted)
                    }
                }
            }
        }
    }

    val shown = open
    if (shown != null) {
        AshDialog(
            onDismissRequest = { open = null },
            title = shown.title,
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BadgeArt(shown.kind, shown.rim, shown.glyph, shown.stitched, Modifier.align(Alignment.CenterHorizontally), badgeSize = 132.dp)
                    Text(shown.why, color = Ui.Text)
                    Text("${shown.variantLabel} · earned on ${dateFmt.format(shown.date)}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (shown.kind == BadgeKind.FEAT) "+${Fmt.n(shown.honor)} honor so far. Honor buys Mender shards in the Observatory." else "+${Fmt.n(shown.xp)} XP",
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        "Equip it or add it to your showcase from the Profile page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { DialogButton("Close", onClick = { open = null }, quiet = true) },
        )
    }
}
