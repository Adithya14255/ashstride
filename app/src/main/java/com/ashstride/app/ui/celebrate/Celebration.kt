package com.ashstride.app.ui.celebrate

import com.ashstride.app.domain.Challenge
import com.ashstride.app.domain.FeatRecord
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.LevelInfo
import com.ashstride.app.domain.MeteorShower
import com.ashstride.app.domain.ShardReward
import com.ashstride.app.domain.Waypoint
import java.time.YearMonth

/** Something worth stopping for. Detected in AppModel by comparing the state with what has already been shown. */
sealed interface Celebration {
    data class LevelUp(val level: LevelInfo, val tierChanged: Boolean) : Celebration
    data class FlameStage(val info: FlameInfo, val streak: Int) : Celebration
    /** [index] is the place's number on the road, and [fromKm] where the place before it lies. */
    data class WaypointReached(val waypoint: Waypoint, val chapterTitle: String, val index: Int, val fromKm: Double) : Celebration
    data class ChallengeWon(val challenge: Challenge) : Celebration
    data class ShardsEarned(val reward: ShardReward) : Celebration
    data class FeatEarned(val record: FeatRecord) : Celebration

    /** Many great feats at once, from days that are long past: they share one moment. */
    data class FeatsFound(val records: List<FeatRecord>) : Celebration {
        /** The one that is shown for all of them. */
        val finest: FeatRecord get() = records.maxWith(compareBy({ it.def.honor }, { it.def.ladder.span }))
    }

    /** Every day of [month] was kept, the days [mended] of it with a Mender. */
    data class MonthLit(val month: YearMonth, val mended: Set<Int>) : Celebration

    /** A shower has just begun, or was found going on when the app was opened. */
    data class MeteorBegins(val shower: MeteorShower) : Celebration

    /** What a shower that is over has brought. */
    data class MeteorBrought(val shower: MeteorShower, val steps: Int, val xp: Int, val dust: Int) : Celebration
}
