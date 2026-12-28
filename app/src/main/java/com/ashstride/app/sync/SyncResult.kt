package com.ashstride.app.sync

import com.ashstride.app.domain.Words

sealed interface SyncResult {
    /** [noSource]: Health Connect may be read, but nothing on this phone has written steps to it. */
    data class Synced(val daysChecked: Int, val daysWritten: Int, val atEpochMs: Long, val noSource: Boolean = false) : SyncResult
    /** Health Connect missing or needs an update. [updateRequired] distinguishes the two. */
    data class Unavailable(val updateRequired: Boolean) : SyncResult
    data object NeedsPermission : SyncResult
    /** The phone's own step recorder is the source, and Astride may not count steps. */
    data object NeedsStepPermission : SyncResult
    /** Background run without the background-read permission: skipped, foreground sync will do it. */
    data object Skipped : SyncResult
    data class Failed(val message: String) : SyncResult
}

/** One plain line for Settings: what the last sync did, or why it could not. */
fun SyncResult.describe(background: Boolean): String {
    val who = if (background) "Background" else "App"
    return when (this) {
        is SyncResult.Synced ->
            if (noSource) "$who sync worked, but nothing on this phone writes steps to Health Connect yet."
            else "$who sync worked: ${Words.count(daysChecked, "day")} checked, $daysWritten updated."
        is SyncResult.Unavailable ->
            if (updateRequired) "$who sync stopped: Health Connect needs an update." else "$who sync stopped: Health Connect is not available."
        SyncResult.NeedsPermission -> "$who sync stopped: Health Connect access is off. Allow steps and distance for Astride."
        SyncResult.NeedsStepPermission -> "$who sync stopped: Astride may not count steps. Allow Physical activity for Astride."
        SyncResult.Skipped -> "Background sync skipped: allow Access data in the background for Astride in Health Connect."
        is SyncResult.Failed -> "$who sync failed: $message"
    }
}
