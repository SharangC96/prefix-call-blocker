package com.prefixguard.app.domain

import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.BlockedCallLog
import com.prefixguard.app.data.db.RuleType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class StatsGranularity(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month")
}

enum class StatsTimeframe(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    WEEK("This Week"),
    MONTH("This Month")
}

data class PeriodBucket(
    val key: String,
    val shortLabel: String,
    val fullLabel: String,
    val count: Int
)

data class RuleStat(
    val groupKey: String,
    val ruleId: Long?,
    val label: String,
    val pattern: String,
    val matchType: RuleType,
    val count: Int,
    val shareFraction: Float,
    val isDeleted: Boolean
)

data class StatsSummary(
    val todayCount: Int,
    val thisWeekCount: Int,
    val thisMonthCount: Int,
    val totalCount: Int,
    val dailyBuckets: List<PeriodBucket>,
    val weeklyBuckets: List<PeriodBucket>,
    val monthlyBuckets: List<PeriodBucket>,
    val ruleStats: List<RuleStat>
)

/**
 * Computes local-timezone per-day, per-week, per-month statistics and
 * grouped rule/prefix/regex counts from [BlockedCallLog] snapshots.
 */
object StatsCalculator {

    private val shortDayFmt = DateTimeFormatter.ofPattern("d/M")
    private val fullDayFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
    private val shortMonthFmt = DateTimeFormatter.ofPattern("MMM")
    private val fullMonthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")

    fun compute(
        logs: List<BlockedCallLog>,
        activeRules: List<BlockRule>,
        ruleTimeframe: StatsTimeframe = StatsTimeframe.ALL,
        nowInstant: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        dayCount: Int = 14,
        weekCount: Int = 12,
        monthCount: Int = 12
    ): StatsSummary {
        val today = nowInstant.atZone(zoneId).toLocalDate()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val monthStart = today.withDayOfMonth(1)

        val logDates = logs.map { it to Instant.ofEpochMilli(it.timestamp).atZone(zoneId).toLocalDate() }

        val todayCount = logDates.count { (_, d) -> d == today }
        val thisWeekCount = logDates.count { (_, d) -> !d.isBefore(weekStart) && !d.isAfter(today) }
        val thisMonthCount = logDates.count { (_, d) -> !d.isBefore(monthStart) && !d.isAfter(today) }

        val dailyBuckets = buildDailyBuckets(logDates, today, dayCount)
        val weeklyBuckets = buildWeeklyBuckets(logDates, weekStart, weekCount)
        val monthlyBuckets = buildMonthlyBuckets(logDates, YearMonth.from(today), monthCount)

        val filteredForRules = when (ruleTimeframe) {
            StatsTimeframe.ALL -> logDates.map { it.first }
            StatsTimeframe.TODAY -> logDates.filter { (_, d) -> d == today }.map { it.first }
            StatsTimeframe.WEEK -> logDates.filter { (_, d) -> !d.isBefore(weekStart) && !d.isAfter(today) }.map { it.first }
            StatsTimeframe.MONTH -> logDates.filter { (_, d) -> !d.isBefore(monthStart) && !d.isAfter(today) }.map { it.first }
        }

        val ruleStats = buildRuleStats(filteredForRules, activeRules)

        return StatsSummary(
            todayCount = todayCount,
            thisWeekCount = thisWeekCount,
            thisMonthCount = thisMonthCount,
            totalCount = logs.size,
            dailyBuckets = dailyBuckets,
            weeklyBuckets = weeklyBuckets,
            monthlyBuckets = monthlyBuckets,
            ruleStats = ruleStats
        )
    }

    private fun buildDailyBuckets(
        logDates: List<Pair<BlockedCallLog, LocalDate>>,
        today: LocalDate,
        count: Int
    ): List<PeriodBucket> {
        val countsByDate = logDates.groupingBy { it.second }.eachCount()
        val start = today.minusDays((count - 1).toLong())
        return (0 until count).map { offset ->
            val date = start.plusDays(offset.toLong())
            PeriodBucket(
                key = date.toString(),
                shortLabel = if (offset == count - 1) "Today" else date.format(shortDayFmt),
                fullLabel = date.format(fullDayFmt),
                count = countsByDate[date] ?: 0
            )
        }
    }

    private fun buildWeeklyBuckets(
        logDates: List<Pair<BlockedCallLog, LocalDate>>,
        currentWeekStart: LocalDate,
        count: Int
    ): List<PeriodBucket> {
        val countsByWeekStart = logDates
            .groupingBy { (_, date) ->
                date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            }
            .eachCount()

        val start = currentWeekStart.minusWeeks((count - 1).toLong())
        return (0 until count).map { offset ->
            val ws = start.plusWeeks(offset.toLong())
            val we = ws.plusDays(6)
            val shortLabel = if (offset == count - 1) {
                "Now"
            } else {
                "${ws.dayOfMonth}/${ws.monthValue}"
            }
            val fullLabel = "${ws.dayOfMonth} ${ws.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} – " +
                "${we.dayOfMonth} ${we.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${we.year}"
            PeriodBucket(
                key = ws.toString(),
                shortLabel = shortLabel,
                fullLabel = fullLabel,
                count = countsByWeekStart[ws] ?: 0
            )
        }
    }

    private fun buildMonthlyBuckets(
        logDates: List<Pair<BlockedCallLog, LocalDate>>,
        currentMonth: YearMonth,
        count: Int
    ): List<PeriodBucket> {
        val countsByMonth = logDates
            .groupingBy { (_, date) -> YearMonth.from(date) }
            .eachCount()

        val start = currentMonth.minusMonths((count - 1).toLong())
        return (0 until count).map { offset ->
            val ym = start.plusMonths(offset.toLong())
            PeriodBucket(
                key = ym.toString(),
                shortLabel = ym.atDay(1).format(shortMonthFmt),
                fullLabel = ym.atDay(1).format(fullMonthFmt),
                count = countsByMonth[ym] ?: 0
            )
        }
    }

    /**
     * Groups blocked calls by exact (matchType, pattern) snapshot so even if
     * a rule is later renamed or deleted, its blocked count stays accurate.
     */
    private fun buildRuleStats(
        logs: List<BlockedCallLog>,
        activeRules: List<BlockRule>
    ): List<RuleStat> {
        if (logs.isEmpty()) return emptyList()

        val activeById = activeRules.associateBy { it.id }
        val activeByTypePattern = activeRules.associateBy { it.matchType to it.pattern }
        val total = logs.size.toFloat()

        return logs
            .groupBy { it.matchedMatchType to it.matchedPattern }
            .map { (typeAndPattern, entries) ->
                val (matchType, pattern) = typeAndPattern
                val latestEntry = entries.maxByOrNull { it.timestamp } ?: entries.first()
                val matchedActiveRule = latestEntry.matchedRuleId?.let { activeById[it] }
                    ?.takeIf { it.matchType == matchType && it.pattern == pattern }
                    ?: activeByTypePattern[typeAndPattern]

                val displayLabel = matchedActiveRule?.label?.takeIf { it.isNotBlank() }
                    ?: latestEntry.matchedRuleLabel.takeIf { it.isNotBlank() }
                    ?: if (matchType == RuleType.PREFIX) "Prefix $pattern" else "Regex rule"

                RuleStat(
                    groupKey = "${matchType.name}:$pattern",
                    ruleId = matchedActiveRule?.id ?: latestEntry.matchedRuleId,
                    label = displayLabel,
                    pattern = pattern,
                    matchType = matchType,
                    count = entries.size,
                    shareFraction = entries.size / total,
                    isDeleted = matchedActiveRule == null
                )
            }
            .sortedWith(compareByDescending<RuleStat> { it.count }.thenBy { it.label.lowercase() })
    }
}
