package com.prefixguard.app.domain

import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.BlockedCallLog
import com.prefixguard.app.data.db.RuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class StatsCalculatorTest {

    private val ist = ZoneId.of("Asia/Kolkata")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 12, min: Int = 0): Long {
        return LocalDateTime.of(year, month, day, hour, min).atZone(ist).toInstant().toEpochMilli()
    }

    @Test
    fun `computes local-timezone today, week, month, total and rule grouping`() {
        // Now: Thursday, 24 Dec 2026 10:00 IST
        val now = LocalDateTime.of(2026, 12, 24, 10, 0).atZone(ist).toInstant()

        val activeBankRule = BlockRule(id = 1, label = "Indian Banks", pattern = "1600", matchType = RuleType.PREFIX)
        val activeRegexRule = BlockRule(id = 2, label = "Promo Regex", pattern = "^140\\d+$", matchType = RuleType.REGEX)

        val logs = listOf(
            // Today (Dec 24) - 2 calls from 1600
            log(1, 1, "Indian Banks", "1600", RuleType.PREFIX, millis(2026, 12, 24, 0, 15)),
            log(2, 1, "Indian Banks", "1600", RuleType.PREFIX, millis(2026, 12, 24, 9, 30)),
            // Earlier this week (Mon Dec 21) - 1 call from regex
            log(3, 2, "Promo Regex", "^140\\d+$", RuleType.REGEX, millis(2026, 12, 21, 15, 0)),
            // Earlier this month (Dec 5) - 1 call from deleted rule 99
            log(4, 99, "Old Spam Rule", "1800", RuleType.PREFIX, millis(2026, 12, 5, 11, 0)),
            // Last month (Nov 20) - 1 call from 1600
            log(5, 1, "Indian Banks", "1600", RuleType.PREFIX, millis(2026, 11, 20, 14, 0))
        )

        val summary = StatsCalculator.compute(
            logs = logs,
            activeRules = listOf(activeBankRule, activeRegexRule),
            ruleTimeframe = StatsTimeframe.ALL,
            nowInstant = now,
            zoneId = ist
        )

        assertEquals(2, summary.todayCount)
        assertEquals(3, summary.thisWeekCount)
        assertEquals(4, summary.thisMonthCount)
        assertEquals(5, summary.totalCount)

        // Daily last bucket is today (2026-12-24) with count 2
        assertEquals("2026-12-24", summary.dailyBuckets.last().key)
        assertEquals(2, summary.dailyBuckets.last().count)

        // Monthly buckets: Nov=1, Dec=4
        val nov = summary.monthlyBuckets.first { it.key == "2026-11" }
        val dec = summary.monthlyBuckets.first { it.key == "2026-12" }
        assertEquals(1, nov.count)
        assertEquals(4, dec.count)

        // Rule grouping sorted descending: 1600 (3), ^140\d+$ (1), 1800 deleted (1)
        assertEquals(3, summary.ruleStats.size)
        assertEquals("1600", summary.ruleStats[0].pattern)
        assertEquals(3, summary.ruleStats[0].count)
        assertFalse(summary.ruleStats[0].isDeleted)
        assertEquals(0.6f, summary.ruleStats[0].shareFraction, 0.001f)

        val deletedStat = summary.ruleStats.first { it.pattern == "1800" }
        assertTrue(deletedStat.isDeleted)
        assertEquals("Old Spam Rule", deletedStat.label)

        // Timeframe filter: TODAY should only contain 1600 (2)
        val todaySummary = StatsCalculator.compute(
            logs = logs,
            activeRules = listOf(activeBankRule, activeRegexRule),
            ruleTimeframe = StatsTimeframe.TODAY,
            nowInstant = now,
            zoneId = ist
        )
        assertEquals(1, todaySummary.ruleStats.size)
        assertEquals("1600", todaySummary.ruleStats[0].pattern)
        assertEquals(2, todaySummary.ruleStats[0].count)
    }

    private fun log(
        id: Long,
        ruleId: Long?,
        label: String,
        pattern: String,
        type: RuleType,
        timestamp: Long
    ) = BlockedCallLog(
        id = id,
        rawNumber = "1600123456",
        normalizedNumber = "1600123456",
        matchedRuleId = ruleId,
        matchedRuleLabel = label,
        matchedPattern = pattern,
        matchedMatchType = type,
        actionTaken = BlockAction.REJECT,
        timestamp = timestamp
    )
}
