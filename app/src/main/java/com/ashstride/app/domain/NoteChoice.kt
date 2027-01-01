package com.ashstride.app.domain

/** How much room the notification of today's steps takes. */
enum class NoteSize { SMALL, OPENS, LARGE }

/** What it looks like. */
enum class NoteLook { STAR, HORIZON, TRAIL, WEEK, NUMBER }

/** The one thing it may say besides the steps. */
enum class NoteExtra { NONE, TIME, STREAK, DISTANCE }

/** The notification as the person wants it. Whether there is one at all is [NotifySettings.todayEnabled]. */
data class NoteChoice(
    val size: NoteSize = NoteSize.OPENS,
    val look: NoteLook = NoteLook.STAR,
    val extra: NoteExtra = NoteExtra.NONE,
    val goal: Boolean = true,
    /** The words take the colour of the star. */
    val tinted: Boolean = false,
)
