package com.ashstride.app.ui.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.ChallengeTier
import com.ashstride.app.domain.Companions
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.HonorRules
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.RerollRules
import com.ashstride.app.domain.StreakEngine
import com.ashstride.app.domain.Tier
import com.ashstride.app.domain.Words
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.domain.XpEngine
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import java.util.Locale
import kotlin.math.sin

/** The reader's own numbers, so that every page speaks of them and not of an example. */
class GuideFacts(val goal: Int, val places: Int, val roadKm: Double)

/** One part of a page: a few words, and what there is to know about them. */
class GuideFact(val title: String, val text: String)

/**
 * The stars of the guide, in the order they are best read. [x] and [y] are their places on the map, 0..1; [from] is the star each one
 * hangs on. [hook] is the question or the promise a page opens with.
 */
enum class GuideTopic(
    val key: String, val title: String, val hook: String, val color: Color, val x: Float, val y: Float, private val on: String?, val facts: (GuideFacts) -> List<GuideFact>,
) {
    STEPS("steps", "Your steps", "Everything here begins with a walk.", Color(0xFFFFF1D0), 0.50f, 0.47f, null, { f -> listOf(
        GuideFact("They count themselves", "Your phone or watch counts your steps and keeps them in Health Connect, a part of Android. Astride reads them from there. You never type anything in, and nothing leaves your phone."),
        GuideFact("Your goal", "The ring round your star on Home fills as you walk. At ${Fmt.n(f.goal)} steps it closes, and the day counts. You can change the goal whenever you like; days that are over keep the goal they had."),
        GuideFact("One walk, four rewards", "The same steps raise your level, keep your streak going, carry you along the journey and leave dust for your world. The other stars of this map show you how."),
    ) }),
    LEVELS("levels", "Levels", "What is one step worth?", Color(0xFFB9A2FF), 0.16f, 0.49f, "steps", { f -> listOf(
        GuideFact("XP", "XP stands for experience points. With your goal, ${XpEngine.STEPS_PER_XP} steps give you ${xp(XpEngine.goalMultiplier(f.goal))}. A higher goal pays more for each step. Steps count for XP up to ${Fmt.n(XpEngine.MAX_STEPS_COUNTED)} a day."),
        GuideFact("Extra XP", "Meeting your goal gives ${XpEngine.STREAK_BONUS_BASE} to ${XpEngine.STREAK_BONUS_MAX} XP more, and the longer your streak, the more it is. Vigils, new badges and hatched beasts pay XP too."),
        GuideFact("Levels", "Enough XP lifts you to the next level. Each level asks for a little more than the one before, so the early ones go fast and the late ones mean something."),
        GuideFact("Ranks", "At some levels you also get a new rank, with a medal and a title: from ${Tier.WANDERER.title} at level 1 to ${Tier.IMMORTAL.title} at level ${Tier.IMMORTAL.firstLevel}."),
    ) }),
    STREAK("streak", "Streak", "How long can you go without a gap?", Color(0xFFFFC27A), 0.20f, 0.28f, "steps", { _ -> listOf(
        GuideFact("One day at a time", "Every day you meet your goal adds one to your streak. If you miss a day, it starts again from zero, unless a Mender repairs that day."),
        GuideFact("Your star grows with it", "The star on Home is your streak. It begins as a ${STAR_NAMES[0]}, and there are ${FlameEngine.STAR_COUNT} to reach. The last, ${STAR_NAMES[FlameEngine.STAR_COUNT - 1]}, is a black hole and takes ${FlameEngine.starUnlockDay(FlameEngine.STAR_COUNT - 1)} days."),
        GuideFact("Light up a whole month", "Each month has its own animal, with one star for every day. Keep them all, repaired days too, and the animal comes alive. On the Streak page you can watch it light up again."),
        GuideFact("Today is never lost early", "The day you are in counts as missed only when it is over. Until midnight you can still make it."),
    ) }),
    FLAWLESS("flawless", "Flawless", "What if you never miss at all?", Color(0xFFBFE8FF), 0.17f, 0.07f, "streak", { _ -> listOf(
        GuideFact("A streak all your own", "Days on which you really met your goal are flawless. A Mender keeps your streak alive, but your flawless count begins again after the repaired day."),
        GuideFact("A rarer star", "Reach a star with a flawless streak and you unlock its flawless form as well. It is brighter, it is yours for good, and you can wear it whenever you like."),
        GuideFact("Better pay", "While your streak is flawless, meeting your goal pays the full XP bonus. With a repair in it, it pays ${XpEngine.MENDED_PERCENT} percent. Long flawless streaks also pay more shards."),
    ) }),
    MENDERS("menders", "Menders", "One bad day should not end a long streak.", Sky.Dust, 0.50f, 0.11f, "streak", { f -> listOf(
        GuideFact("What it is", "A Mender is a repair for one missed day. Put it on the gap, and the days before and after join up again into one long streak."),
        GuideFact("How to use one", "On the Streak page, tap the missed day. You see how long your streak would become before you decide. Then tap Use a Mender. In the calendar, a dashed gold line marks each day you can repair."),
        GuideFact("You must have tried", "At least a quarter of that day's goal has to be walked. With your goal that is ${Fmt.n(StreakEngine.mendFloor(f.goal))} steps. A day with less stays missed."),
        GuideFact("What it does not do", "A repaired day turns gold and counts for your streak and its badges. It adds no steps and no XP, because nobody walked them."),
        GuideFact("Not final", "You can take a Mender back off a day at any time and use it somewhere else. The gap is then open again."),
    ) }),
    SHARDS("shards", "Shards", "Three pieces make one Mender.", Color(0xFFFFE2A0), 0.83f, 0.07f, "menders", { _ -> listOf(
        GuideFact("Three make a Mender", "A shard is a third of a Mender. When you have ${MenderRules.SHARDS_PER_MENDER}, they join by themselves and one more Mender is ready."),
        GuideFact("Where to get them", "A Hard vigil pays ${ChallengeTier.HARD.shards}, a Legendary one ${ChallengeTier.LEGENDARY.shards}. You can trade ${HonorRules.SHARD_COST} honor for one, up to ${HonorRules.WEEKLY_LIMIT} a week. Very long streaks, lifetime steps and far places on the journey pay 1 to 3."),
        GuideFact("Save them for a real reason", "Shards are rare on purpose. A Mender is for the day you are ill or stuck on a train. You can hold as many as you like, and they never run out."),
    ) }),
    VIGILS("vigils", "Vigils", "Every Monday, a new challenge.", Color(0xFFA9C4FF), 0.80f, 0.28f, "steps", { _ -> listOf(
        GuideFact("Pick one of three", "In the Observatory three tasks wait each Monday: an Easy, a Medium and a Hard one. In some weeks the Hard one is Legendary. You choose one and have until Sunday night."),
        GuideFact("Made for you", "The tasks follow what you walked in the last weeks, so they are always a stretch and never out of reach. Steps count from Monday on, even if you choose later."),
        GuideFact("Do not like them?", "You can swap a task for another one of the same kind. Everybody has ${Words.count(RerollRules.BASE, "swap")} a week; a long streak and a high rank give you up to ${RerollRules.MOST}."),
        GuideFact("What you win", "XP and world dust, a badge, and shards for the Hard and Legendary ones. If you do not make it, you lose nothing."),
    ) }),
    HONOR("honor", "Honor", "For the days you still talk about later.", Color(0xFFC9B2FF), 0.84f, 0.49f, "vigils", { _ -> listOf(
        GuideFact("Great feats", "Honor is paid for big efforts: in one day, one week, one month or a whole year. The bigger the feat, the more honor. Under Goals in the Observatory you see what comes next."),
        GuideFact("Again and again", "The first time pays the full honor and a badge. Every repeat pays half as much as the one before, but never less than a fifth."),
        GuideFact("What it buys", "${HonorRules.SHARD_COST} honor can be traded for a shard in the Observatory, at most ${HonorRules.WEEKLY_LIMIT} each week."),
    ) }),
    BADGES("badges", "Badges", "Proof that you really did it.", Color(0xFFF0CC74), 0.80f, 0.70f, "honor", { _ -> listOf(
        GuideFact("Four families", "There are badges for long streaks, for steps in your whole life, for vigils you won and for great feats."),
        GuideFact("Yours for good", "A badge you have earned stays earned, even if your streak breaks the next day. Each one pays XP once; the rare ones pay the most."),
        GuideFact("Show them", "Pin your three favourites to your profile. They are on the cards you share as well."),
    ) }),
    JOURNEY("journey", "Journey", "How far have you really walked?", Color(0xFF9FE0C4), 0.20f, 0.70f, "steps", { f -> listOf(
        GuideFact("One long road", "All your kilometres add up along one road of ${Fmt.n(f.roadKm.toLong())} km. It leads through ${f.places} places to the first star."),
        GuideFact("Arriving", "When you reach a place, you see it for the first time and can read its story. Until then it stays a secret. You can go back to any place you have been."),
        GuideFact("What you keep", "Every new place leaves ${WorldRules.PLACE} world dust, some also pay shards, and each can be the background of a card you share."),
    ) }),
    SHOWERS("showers", "Showers", "Two hours that fill your level.", Color(0xFF9FD4FF), 0.50f, 0.74f, "steps", { _ -> listOf(
        GuideFact("What happens", "A comet can fall as a meteor shower. For ${MeteorRules.MINUTES / 60} hours your steps then fill your level as well: ${MeteorRules.worth(false)}, on every level alike. One shower never fills more than one level."),
        GuideFact("You choose when", "Every Monday a new comet arrives. Start its shower on Home, on any day, when you have time to walk. There is one a week."),
        GuideFact("If you don't", "On Sunday it falls by itself, from ${MeteorRules.GENTLE_FROM} in the morning to ${MeteorRules.GENTLE_UNTIL - 12} in the evening. That is longer but gentler: ${MeteorRules.worth(true)}, and it never fills more than half of one."),
        GuideFact("Only XP", "Your steps and kilometres stay what they are. The shower changes what they pay, and it leaves world dust behind."),
    ) }),
    DUST("dust", "World dust", "What does a walk leave behind?", Color(0xFFFFDC9A), 0.17f, 0.92f, "journey", { _ -> listOf(
        GuideFact("What it is", "World dust is what your own world is built from. XP makes you stronger; dust makes your world bigger."),
        GuideFact("Where it comes from", "Every 1,000 steps leave ${WorldRules.PER_THOUSAND} dust. Great days, full weeks, vigils, new places, new stars and showers leave much more. All your walking from before counts as well."),
        GuideFact("What it is for", "You feed it to your world. Nothing else costs dust, it never runs out of date, and you cannot lose it. The world page lists where all of yours came from."),
    ) }),
    WORLD("world", "Your world", "What could you build from all those steps?", Color(0xFFD0B4FF), 0.50f, 0.95f, "dust", { _ -> listOf(
        GuideFact("Six sizes", "It begins as a ${WorldTier.DUST.title} and can become a ${WorldTier.UNIVERSE.title} and more. Each size looks different and holds more."),
        GuideFact("Layer by layer", "Every size has ${WorldRules.LAYERS} layers. Each costs some dust, and you add them one at a time."),
        GuideFact("Breaking through", "When all ${WorldRules.LAYERS} are full, your world breaks through to the next size. For that you also need a certain level, so your world grows up together with you."),
        GuideFact("Find it", "Tap World at the top of Home. A golden point beside it says that something waits there."),
    ) }),
    BEASTS("beasts", "Beasts", "Who will walk beside you?", Color(0xFFEDE9FF), 0.83f, 0.92f, "world", { _ -> listOf(
        GuideFact("Twelve eggs", "Growing your world uncovers eggs, one for each animal of the night sky. Your steps keep an egg warm. When you have walked what it asks for, it hatches. The Dragon comes last."),
        GuideFact("A companion", "One beast at a time can walk with you, and each has its own trait. The Wolf gives you more XP every day, the Whale more dust. If you change, the new one starts tomorrow."),
        GuideFact("Gifts", "Your companion finds a gift every ${Companions.giftDays("wolf")} days: dust, XP or honor. It waits until you open it. The more beasts you have, the better the gifts."),
        GuideFact("Your steps stay yours", "Traits only add XP, dust and honor. Your steps, kilometres and streak are always exactly what you really did."),
    ) }),
    ;

    val from: GuideTopic? get() = entries.firstOrNull { it.key == on }

    companion object {
        /** The next star to read after [topic]: the first dark one after it, then any dark one, then simply the next. */
        fun after(topic: GuideTopic, read: Set<String>): GuideTopic {
            val round = List(entries.size - 1) { entries[(topic.ordinal + 1 + it) % entries.size] }
            return round.firstOrNull { it.key !in read } ?: round.first()
        }
    }
}

private fun xp(v: Double): String = (if (v % 1.0 == 0.0) "%.0f" else if (v * 10 % 1.0 == 0.0) "%.1f" else "%.2f").format(Locale.US, v) + " XP"

/** The way to the guide from anywhere in the app. [read] is null until it is known. */
class GuideDoor(val read: Set<String>?, val open: (GuideTopic) -> Unit)

val LocalGuide = staticCompositionLocalOf { GuideDoor(null) {} }

/**
 * A small star beside something that may need a word. It opens that star of the guide. Once that has been read, the small star is gone
 * for good and the page is found in the guide.
 */
@Composable
fun GuideTip(topic: GuideTopic, modifier: Modifier = Modifier) {
    val door = LocalGuide.current
    val read = door.read ?: return
    if (topic.key in read) return
    val time = rememberShaderTime(everyFrame = false)
    // The star is small, the place to tap is not.
    Box(modifier.size(40.dp, 28.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.requiredSize(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "What is this? ${topic.title}") { door.open(topic) }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(28.dp)) {
                drawGuideStar(center, size.minDimension / 2f, topic.color, 0.75f + 0.25f * sin(time.value * 1.8f))
                // The ring says that this one is a button.
                drawCircle(topic.color.copy(alpha = 0.55f), size.minDimension * 0.42f, style = Stroke(1.dp.toPx()))
            }
        }
    }
}

/** The way to the whole guide: its map in small. The stars that were read shine there too. */
@Composable
fun GuideStars(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val read = LocalGuide.current.read.orEmpty()
    val time = rememberShaderTime(everyFrame = false)
    Column(
        modifier.clip(RoundedCornerShape(Ui.RadiusSmall)).clickable(role = Role.Button, onClickLabel = "Open the guide", onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(46.dp)) {
            val lit = read.size * SMALL_MAP.size / GuideTopic.entries.size
            val at = SMALL_MAP.map { Offset(size.width * it.x, size.height * it.y) }
            for (i in 1 until at.size) drawLine(Sky.Silver.copy(alpha = 0.40f), at[i - 1], at[i], 1.dp.toPx())
            for ((i, p) in at.withIndex()) {
                val beat = 0.5f + 0.5f * sin(time.value * 1.3f + i * 1.9f)
                val color = SMALL_TONES[i]
                if (i < lit || i == 0) drawGuideStar(p, (11f + 1.5f * beat).dp.toPx(), color, 0.75f + 0.25f * beat)
                else {
                    drawCircle(Glow.radial(listOf(color.copy(alpha = 0.20f + 0.20f * beat), Color.Transparent), p, 7.dp.toPx()), 7.dp.toPx(), p)
                    drawCircle(Sky.Bright.copy(alpha = 0.70f + 0.30f * beat), 1.7.dp.toPx(), p)
                }
            }
        }
        SmallLabel("Guide\u00A0›", maxLines = 1)
    }
}

private val SMALL_MAP = listOf(Offset(0.20f, 0.74f), Offset(0.36f, 0.36f), Offset(0.62f, 0.56f), Offset(0.82f, 0.20f))
private val SMALL_TONES = listOf(GuideTopic.STEPS.color, GuideTopic.LEVELS.color, GuideTopic.STREAK.color, GuideTopic.SHOWERS.color)

/** A star of the guide with its light round it. */
internal fun DrawScope.drawGuideStar(at: Offset, r: Float, color: Color, glow: Float) {
    drawCircle(Glow.radial(listOf(color.copy(alpha = 0.55f * glow), Color.Transparent), at, r), r, at)
    drawPath(sparklePath(at.x, at.y, r * 0.66f, r * 0.19f), color)
    drawPath(sparklePath(at.x, at.y, r * 0.36f, r * 0.11f), Color.White)
}
