package com.ashstride.app.sync

import com.ashstride.app.data.db.DayDao
import com.ashstride.app.data.db.DayEntry

/** A day whose distance the owner read off the step app itself. The step range makes sure it is the same day's record. */
data class ConfirmedDay(val date: String, val steps: IntRange, val km: Double)

/**
 * Days that an earlier version lowered by mistake, with their true distance. Before 0.12.1 a full re-read (which an Android
 * update sets off) worked old days out again without their jogs, so 26 Nov 2026 fell from 44.4 km to 40.5 km and took The
 * Marathon with it. Putting it right here does not depend on Health Connect still having that day.
 */
object ConfirmedDays {
    val ALL: List<ConfirmedDay> = listOf(ConfirmedDay("2026-11-26", 52_000..54_000, 44.4))

    /** The corrected row, or null when [row] is another record or already reads at least as far. */
    fun corrected(row: DayEntry): DayEntry? {
        val c = ALL.firstOrNull { it.date == row.date } ?: return null
        return if (row.steps in c.steps && row.distanceKm < c.km) row.copy(distanceKm = c.km) else null
    }

    /** Safe to call as often as you like: it only ever raises a day, once. Call it inside a transaction. */
    suspend fun apply(dao: DayDao) {
        val rows = ALL.flatMap { dao.getRange(it.date, it.date) }.mapNotNull { corrected(it) }
        if (rows.isNotEmpty()) dao.upsertAll(rows)
    }
}
