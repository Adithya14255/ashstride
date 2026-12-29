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
