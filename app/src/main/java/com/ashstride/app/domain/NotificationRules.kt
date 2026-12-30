package com.ashstride.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** User choices for alerts. Times are minutes after midnight. */
data class NotifySettings(
    val atRiskEnabled: Boolean = true,
    val atRiskMinutes: Int = 20 * 60,
    val shrineEnabled: Boolean = true,
    val shrineMinutes: Int = 9 * 60,
    val milestonesEnabled: Boolean = true,
    val meteorsEnabled: Boolean = true,
    val quietEnabled: Boolean = true,
    val quietStartMinutes: Int = 22 * 60,
    val quietEndMinutes: Int = 7 * 60,
    /** Today's steps always stand in the notifications. */
    val todayEnabled: Boolean = true,
)

/** Pure rules for when an alert may fire. The caller supplies the clock and the data; nothing here touches Android. */
object NotificationRules {
    private const val EARLIEST_NUDGE = 15 * 60
    private const val COMET_FROM = 11 * 60

    const val DAY_MINUTES = 24 * 60

    /** The one more thing the notification of today's steps may say, or null when there is nothing to say about it today. */
    fun noteExtra(what: NoteExtra, left: Int, walkMinutes: Int, streak: Int, km: Double): String? = when (what) {
        NoteExtra.NONE -> null
        NoteExtra.TIME -> if (left <= 0) null else "${WalkPace.words(walkMinutes)} to go"
        NoteExtra.STREAK -> if (streak <= 0) null else "${"%,d".format(java.util.Locale.US, streak)} ${if (streak == 1) "day" else "days"} in a row"
        NoteExtra.DISTANCE -> String.format(java.util.Locale.US, "%.1f km", km)
    }

    /** Quiet hours may wrap past midnight (22:00 to 07:00). Equal start and end means no quiet time. */
    fun inQuietHours(s: NotifySettings, minuteOfDay: Int): Boolean {
        if (!s.quietEnabled || s.quietStartMinutes == s.quietEndMinutes) return false
        val a = s.quietStartMinutes
        val b = s.quietEndMinutes
        return if (a < b) minuteOfDay in a until b else (minuteOfDay >= a || minuteOfDay < b)
    }

    /**
     * When the evening alert may be sent: at the time that was set, or earlier if the walk would otherwise not be done half an hour
     * before the quiet hours (or the day) begin. Never before three in the afternoon for that reason.
     */
    fun atRiskFrom(s: NotifySettings, walkMinutes: Int): Int {
        val night = if (s.quietEnabled && s.quietStartMinutes > EARLIEST_NUDGE) s.quietStartMinutes else 24 * 60
        return minOf(s.atRiskMinutes, maxOf(EARLIEST_NUDGE, night - walkMinutes - 30))
    }

    /**
     * Evening alert: the streak is alive, today is below goal, the alert time has passed, it is not quiet,
     * and nothing was sent today yet. [walkMinutes] is how long the missing steps take to walk (see [atRiskFrom]).
     */
    fun shouldAlertAtRisk(
        s: NotifySettings,
        minuteOfDay: Int,
        todaySteps: Int,
        todayGoal: Int,
        streakTotal: Int,
        sentOn: String?,
        today: LocalDate,
        walkMinutes: Int = 0,
    ): Boolean {
        if (!s.atRiskEnabled) return false
        if (streakTotal <= 0 || todaySteps >= todayGoal) return false
        if (minuteOfDay < atRiskFrom(s, walkMinutes)) return false
        if (inQuietHours(s, minuteOfDay)) return false
        return sentOn != today.toString()
    }

    /**
     * On the first day of a new week (Monday), after the chosen time, cards still sealed, and not yet announced for this week.
     * [weekStatus] null means this week's row does not exist yet: the cards are only written when the app itself is opened,
     * so a phone that has not been opened since the week began must still get the alert (the cards appear on opening).
     */
    fun shouldAlertShrine(
        s: NotifySettings,
        minuteOfDay: Int,
        today: LocalDate,
        weekStatus: String?,
        sentForWeek: String?,
    ): Boolean {
        if (!s.shrineEnabled) return false
        if (today != ChallengeGenerator.weekStartFor(today)) return false
        if (minuteOfDay < s.shrineMinutes) return false
        if (inQuietHours(s, minuteOfDay)) return false
        if (weekStatus != null && weekStatus != WeekStatus.OPEN) return false
        return sentForWeek != ChallengeGenerator.weekStartFor(today).toString()
    }

    /** That a comet has arrived is said once a week, later in the morning than the cards of the observatory. */
    fun shouldAlertComet(s: NotifySettings, minuteOfDay: Int, comet: Comet?, sent: String?): Boolean =
        s.meteorsEnabled && comet != null && minuteOfDay >= COMET_FROM && !inQuietHours(s, minuteOfDay) && sent != comet.alert

    fun clockText(minutes: Int): String {
        val m = ((minutes % DAY_MINUTES) + DAY_MINUTES) % DAY_MINUTES
        return String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    /** Moves a time by [delta] minutes, wrapping around the day. */
    fun shift(minutes: Int, delta: Int): Int = ((minutes + delta) % DAY_MINUTES + DAY_MINUTES) % DAY_MINUTES

    /** Short line for the milestone alert. */
    fun milestoneText(titles: List<String>): String = when (titles.size) {
        0 -> ""
        1 -> titles[0]
        else -> titles[0] + " and ${titles.size - 1} more"
    }
}
