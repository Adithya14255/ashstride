package com.ashstride.app.ui

import com.ashstride.app.data.db.ChallengeWeek
import com.ashstride.app.domain.BadgeRim
import com.ashstride.app.domain.Challenge
import com.ashstride.app.domain.ChallengeCodec
import com.ashstride.app.domain.ChallengeTier
import com.ashstride.app.domain.ChallengeType
import com.ashstride.app.domain.LedgerDay
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShrineStateTest {
    private val monday: LocalDate = LocalDate.of(2026, 12, 7)
    private val days = Challenge("a", monday, ChallengeTier.EASY, ChallengeType.DAYS_ABOVE, 300, 0, BadgeRim.BRONZE, targetSteps = 10_000, targetDays = 5)
    private val total = Challenge("b", monday, ChallengeTier.EASY, ChallengeType.WEEKLY_TOTAL, 300, 0, BadgeRim.BRONZE, targetSteps = 80_000)
    private val ledger = listOf(LedgerDay(monday, 12_000, 9.0, 10_000), LedgerDay(monday.plusDays(1), 8_000, 6.0, 10_000))

    private fun build(picked: String?) = ShrineState.build(
        listOf(ChallengeWeek(monday.toString(), ChallengeCodec.encode(listOf(days, total)), picked = picked, status = if (picked == null) "OPEN" else "ACTIVE")),
        ledger, emptyList(), monday.plusDays(1), ZoneOffset.UTC,
    )

    @Test
    fun everyOfferSaysHowFarTheWeekHasComeBeforeOneIsPicked() {
        val open = build(null)
        assertNull(open.progress)
        assertEquals(1.0, open.soFar.getValue("a").current, 0.0)
        assertEquals(20_000.0, open.soFar.getValue("b").current, 0.0)
    }

    @Test
    fun thePickedOneShowsTheSameProgress() {
        val picked = build("b")
        assertEquals(picked.soFar["b"], picked.progress)
    }
}
