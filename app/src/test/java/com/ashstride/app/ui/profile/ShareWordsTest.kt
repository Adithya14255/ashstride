package com.ashstride.app.ui.profile

import com.ashstride.app.domain.BadgeCatalog
import com.ashstride.app.domain.BadgeEvaluator
import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.WonChallenge
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words of a card are painted, not laid out, so no test of the pages sees them. */
class ShareWordsTest {
    private val doubled = Regex("\\b([\\p{L}]{2,}) \\1\\b", RegexOption.IGNORE_CASE)

    /** Every badge there is: every streak and every number of steps, every kind and tier of vigil, every feat. */
    private fun everyBadge() = run {
        val start = LocalDate.of(2023, 1, 1)
        val days = (0 until 1_500).map { LedgerDay(start.plusDays(it.toLong()), if (it % 50 == 3) 53_000 else 21_000, if (it % 50 == 3) 44.0 else 16.0, 10_000, false) } +
            (1_502 until 2_000).map { LedgerDay(start.plusDays(it.toLong()), if (it % 90 == 0) 4_000 else 12_000, 9.0, 10_000, it % 90 == 0) }
        val wins = (0L until 60L).flatMap { w ->
            val week = ChallengeGenerator.weekStartFor(LocalDate.of(2026, 12, 7).plusWeeks(w))
            ChallengeGenerator.offersFor(week, days, 10_000).map { WonChallenge(it, week.plusDays(6)) }
        }
        assertEquals(4, wins.map { it.challenge.tier }.toSet().size)
        assertTrue(wins.map { it.challenge.type }.toSet().size >= 5)
        BadgeCatalog.entries(BadgeEvaluator.evaluate(days), wins, FeatEngine.evaluate(days).records)
    }

    @Test
    fun aBadgeOnACardSaysWhatItIsOnceAndHowItWasEarnedOnce() {
        val all = everyBadge()
        assertTrue(all.map { it.kind }.toSet().size == 4)
        for (b in all) {
            val name = shareBadgeName(b.kind, b.glyph, b.title)
            for (text in listOf(name, b.variantLabel, b.title)) assertTrue("\"$text\" says a word twice", !doubled.containsMatchIn(text))
            assertNotEquals(name.lowercase(), b.variantLabel.lowercase())
            assertTrue("\"$name\" and \"${b.variantLabel}\" say the same", !b.variantLabel.lowercase().contains(name.lowercase()) && !name.lowercase().contains(b.variantLabel.lowercase()))
        }
    }
}
