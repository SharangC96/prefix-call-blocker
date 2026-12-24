package com.prefixguard.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prefixguard.app.domain.PeriodBucket
import com.prefixguard.app.domain.RuleStat
import com.prefixguard.app.domain.StatsGranularity
import com.prefixguard.app.domain.StatsTimeframe
import com.prefixguard.app.ui.MainUiState
import com.prefixguard.app.ui.components.EmptyState
import com.prefixguard.app.ui.components.PatternChip
import com.prefixguard.app.ui.components.StatusBadge
import com.prefixguard.app.ui.components.TypeBadge
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    state: MainUiState,
    onGranularityChange: (StatsGranularity) -> Unit,
    onTimeframeChange: (StatsTimeframe) -> Unit,
    onRuleStatClick: (RuleStat) -> Unit
) {
    val buckets = when (state.statsGranularity) {
        StatsGranularity.DAY -> state.stats.dailyBuckets
        StatsGranularity.WEEK -> state.stats.weeklyBuckets
        StatsGranularity.MONTH -> state.stats.monthlyBuckets
    }

    var selectedBucketIndex by remember(state.statsGranularity, buckets.size) {
        mutableIntStateOf((buckets.size - 1).coerceAtLeast(0))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // KPI Summary Grid
        item(key = "kpi_cards") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Today",
                        value = state.stats.todayCount,
                        highlight = true,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "This Week",
                        value = state.stats.thisWeekCount,
                        highlight = false,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "This Month",
                        value = state.stats.thisMonthCount,
                        highlight = false,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "All Time",
                        value = state.stats.totalCount,
                        highlight = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Day / Week / Month Bar Chart Card
        item(key = "period_chart") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Blocked Calls Over Time",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        StatsGranularity.entries.forEachIndexed { index, granularity ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = StatsGranularity.entries.size
                                ),
                                selected = state.statsGranularity == granularity,
                                onClick = { onGranularityChange(granularity) }
                            ) {
                                Text(granularity.label)
                            }
                        }
                    }

                    val activeBucket = buckets.getOrNull(selectedBucketIndex)
                    if (activeBucket != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeBucket.fullLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${activeBucket.count} blocked",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    BucketBarChart(
                        buckets = buckets,
                        selectedIndex = selectedBucketIndex,
                        onSelectIndex = { selectedBucketIndex = it }
                    )

                    Text(
                        text = when (state.statsGranularity) {
                            StatsGranularity.DAY -> "Last 14 days (tap any bar to inspect)"
                            StatsGranularity.WEEK -> "Last 12 weeks, Mon–Sun (tap any bar to inspect)"
                            StatsGranularity.MONTH -> "Last 12 months (tap any bar to inspect)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Grouped by Rule / Prefix / Regex
        item(key = "rule_stats_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Blocked by Rule / Regex",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatsTimeframe.entries.forEach { timeframe ->
                        FilterChip(
                            selected = state.statsTimeframe == timeframe,
                            onClick = { onTimeframeChange(timeframe) },
                            label = { Text(timeframe.label) }
                        )
                    }
                }
            }
        }

        if (state.stats.ruleStats.isEmpty()) {
            item(key = "empty_rule_stats") {
                EmptyState(
                    icon = Icons.Rounded.BarChart,
                    title = "No stats for this period",
                    subtitle = "Once calls are blocked by a prefix or regex rule, grouped counts will appear here."
                )
            }
        } else {
            items(state.stats.ruleStats, key = { it.groupKey }) { stat ->
                RuleStatCard(
                    stat = stat,
                    onClick = { onRuleStatClick(stat) }
                )
            }
        }

        // Non-zero Period Breakdown List
        val nonZeroBuckets = buckets.filter { it.count > 0 }.reversed()
        if (nonZeroBuckets.isNotEmpty()) {
            item(key = "period_table_header") {
                Text(
                    text = "Period Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            item(key = "period_table_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        nonZeroBuckets.forEachIndexed { index, bucket ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bucket.fullLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${bucket.count}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (index < nonZeroBuckets.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: Int,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = if (highlight) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(16.dp),
        tonalElevation = if (highlight) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun BucketBarChart(
    buckets: List<PeriodBucket>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    if (buckets.isEmpty()) return

    val maxCount = (buckets.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val primaryColor = MaterialTheme.colorScheme.primary
    val mutedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val baselineColor = MaterialTheme.colorScheme.outlineVariant

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(buckets) {
                    detectTapGestures { offset ->
                        val slotWidth = size.width.toFloat() / buckets.size
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, buckets.lastIndex)
                        onSelectIndex(idx)
                    }
                }
        ) {
            val slotWidth = size.width / buckets.size
            val barWidth = (slotWidth * 0.62f).coerceAtLeast(4f)
            val usableHeight = size.height - 10.dp.toPx()

            // Baseline
            drawLine(
                color = baselineColor,
                start = Offset(0f, usableHeight),
                end = Offset(size.width, usableHeight),
                strokeWidth = 1.dp.toPx()
            )

            buckets.forEachIndexed { index, bucket ->
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val ratio = bucket.count.toFloat() / maxCount.toFloat()
                val barHeight = if (bucket.count == 0) {
                    4.dp.toPx()
                } else {
                    (ratio * (usableHeight - 6.dp.toPx())).coerceAtLeast(10.dp.toPx())
                }
                val color = when {
                    bucket.count == 0 -> if (index == selectedIndex) mutedColor else emptyColor
                    index == selectedIndex -> primaryColor
                    else -> mutedColor
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, usableHeight - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        // X-axis sparse labels (start, middle, end) so text never overlaps
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = buckets.first().shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (buckets.size > 2) {
                Text(
                    text = buckets[buckets.size / 2].shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = buckets.last().shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RuleStatCard(
    stat: RuleStat,
    onClick: () -> Unit
) {
    val percentText = "${(stat.shareFraction * 100f).roundToInt()}%"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stat.label,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (stat.isDeleted) {
                            StatusBadge(
                                text = "DELETED",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TypeBadge(matchType = stat.matchType)
                        PatternChip(pattern = stat.pattern)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stat.count.toString(),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = percentText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "View blocked calls",
                        tint = MaterialTheme.colorScheme.outline
                    )
                }
            }

            // Share bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(stat.shareFraction.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}
