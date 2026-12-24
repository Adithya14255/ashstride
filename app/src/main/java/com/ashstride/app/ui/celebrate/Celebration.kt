package com.ashstride.app.ui.celebrate

import com.ashstride.app.domain.Challenge
import com.ashstride.app.domain.FeatRecord
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.LevelInfo
import com.ashstride.app.domain.ShardReward
import com.ashstride.app.domain.Waypoint

/** Something worth stopping for. Detected in AppModel by comparing the state with what has already been shown. */
sealed interface Celebration {
    data class LevelUp(val level: LevelInfo, val tierChanged: Boolean) : Celebration
    data class FlameStage(val info: FlameInfo, val streak: Int) : Celebration
    /** [index] is the place's number on the road, and [fromKm] where the place before it lies. */
    data class WaypointReached(val waypoint: Waypoint, val chapterTitle: String, val index: Int, val fromKm: Double) : Celebration
    data class ChallengeWon(val challenge: Challenge) : Celebration
    data class ShardsEarned(val reward: ShardReward) : Celebration
    data class FeatEarned(val record: FeatRecord) : Celebration
}
