package com.ashstride.app.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LitMonthsTest {
    private val jan = YearMonth.of(2026, 1)
    private val feb = YearMonth.of(2026, 2)
    private val mar = YearMonth.of(2026, 3)

    private fun month(m: YearMonth, but: Int = 0, mended: Int = 0) = (1..m.lengthOfMonth()).filter { it != but }.map {
        LedgerDay(m.atDay(it), if (it == mended) 100 else 12_000, 9.0, 10_000, mended = it == mended)
    }

    @Test
    fun aMonthIsLitByItsVeryLastDay() {
        assertEquals(listOf(jan), LitMonths.of(month(jan)))
        assertEquals(emptyList<YearMonth>(), LitMonths.of(month(jan, but = 31)))
        assertEquals(emptyList<YearMonth>(), LitMonths.of(month(jan, but = 1)))
        assertEquals(listOf(jan), LitMonths.of(month(jan) + month(feb, but = 14)))
        // A Mender counts, a day below its goal does not.
        assertEquals(listOf(feb), LitMonths.of(month(feb, mended = 14)))
        assertEquals(emptyList<YearMonth>(), LitMonths.of(month(feb, but = 14) + LedgerDay(feb.atDay(14), 9_999, 7.0, 10_000)))
        assertEquals(emptyList<YearMonth>(), LitMonths.of(emptyList()))
    }

    @Test
    fun itIsCelebratedOnceAndAnUpdateReplaysNoHistory() {
        val today = LocalDate.of(2026, 3, 20)
        assertNull(LitMonths.fresh(listOf(jan, feb), null, today))
        assertEquals(feb, LitMonths.fresh(listOf(jan, feb), null, LocalDate.of(2026, 3, 3)))
        assertEquals(mar, LitMonths.fresh(listOf(jan, feb, mar), null, LocalDate.of(2026, 3, 31)))
        assertNull(LitMonths.fresh(listOf(jan, feb), setOf(jan, feb), today))
        // An old month that a Mender has closed is news, too.
        assertEquals(jan, LitMonths.fresh(listOf(jan, feb), setOf(feb), today))
        assertEquals(feb, LitMonths.fresh(listOf(jan, feb), emptySet(), today))
        assertNull(LitMonths.fresh(emptyList(), null, today))
    }
}
