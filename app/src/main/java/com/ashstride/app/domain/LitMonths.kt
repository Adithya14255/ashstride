package com.ashstride.app.domain

import java.time.LocalDate
import java.time.YearMonth

/** Months that are fully lit: every single day of them, from the first to the last, was kept. */
object LitMonths {
    fun of(ledger: List<LedgerDay>): List<YearMonth> =
        ledger.filter { it.counts }.groupingBy { YearMonth.from(it.date) }.eachCount().filter { (m, n) -> n >= m.lengthOfMonth() }.keys.sorted()

    /**
     * The month to celebrate now, or null. [seen] are those already celebrated. When nothing was recorded yet, only a month that was completed
     * just now counts, so that an update does not replay a whole history. After a long import only the newest is shown.
     */
    fun fresh(lit: List<YearMonth>, seen: Set<YearMonth>?, today: LocalDate): YearMonth? {
        if (seen != null) return lit.lastOrNull { it !in seen }
        val month = YearMonth.from(today)
        return lit.lastOrNull()?.takeIf { it == month || it == month.minusMonths(1) && today.dayOfMonth <= 7 }
    }
}
