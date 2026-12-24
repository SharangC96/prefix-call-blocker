package com.prefixguard.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockedCallLog
import com.prefixguard.app.ui.MainUiState
import com.prefixguard.app.ui.components.EmptyState
import com.prefixguard.app.ui.components.PatternChip
import com.prefixguard.app.ui.components.StatusBadge
import com.prefixguard.app.ui.components.TypeBadge
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun BlockedLogScreen(
    state: MainUiState,
    onSearchChange: (String) -> Unit,
    onClearRuleFilter: () -> Unit,
    onAllowNumber: (String) -> Unit,
    onDeleteLog: (BlockedCallLog) -> Unit
) {
    val formatter = remember {
        DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a")
    }

    val filteredLogs = remember(state.blockedLogs, state.blockedRuleFilter, state.blockedSearchQuery) {
        state.blockedLogs.filter { log ->
            val matchesRule = state.blockedRuleFilter == null ||
                (log.matchedMatchType == state.blockedRuleFilter.matchType &&
                    log.matchedPattern == state.blockedRuleFilter.pattern)
            val query = state.blockedSearchQuery.trim().lowercase()
            val matchesQuery = query.isEmpty() ||
                log.rawNumber.lowercase().contains(query) ||
                log.normalizedNumber.lowercase().contains(query) ||
                log.matchedRuleLabel.lowercase().contains(query) ||
                log.matchedPattern.lowercase().contains(query)
            matchesRule && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "search_bar") {
            OutlinedTextField(
                value = state.blockedSearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search number, rule, or prefix...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.blockedSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (state.blockedRuleFilter != null) {
            item(key = "rule_filter_chip") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Filtered by:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    InputChip(
                        selected = true,
                        onClick = onClearRuleFilter,
                        label = { Text("${state.blockedRuleFilter.label} (${state.blockedRuleFilter.pattern})") },
                        trailingIcon = {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear filter",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item(key = "empty_logs") {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = if (state.blockedLogs.isEmpty()) "No blocked calls yet" else "No matching calls",
                    subtitle = if (state.blockedLogs.isEmpty()) {
                        "Blocked calls will appear here with the exact prefix or regex that caught them — and in your Pixel Phone Call Log as \"Blocked\"."
                    } else {
                        "Try clearing your search or rule filter."
                    }
                )
            }
        } else {
            items(filteredLogs, key = { it.id }) { log ->
                BlockedLogCard(
                    log = log,
                    timestampText = remember(log.timestamp) {
                        Instant.ofEpochMilli(log.timestamp)
                            .atZone(ZoneId.systemDefault())
                            .format(formatter)
                    },
                    onAllow = {
                        onAllowNumber(log.rawNumber.ifBlank { log.normalizedNumber })
                    },
                    onDelete = { onDeleteLog(log) }
                )
            }
        }
    }
}

@Composable
private fun BlockedLogCard(
    log: BlockedCallLog,
    timestampText: String,
    onAllow: () -> Unit,
    onDelete: () -> Unit
) {
    val displayNumber = log.rawNumber.ifBlank { log.normalizedNumber }.ifBlank { "Unknown" }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = displayNumber,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusBadge(
                    text = if (log.actionTaken == BlockAction.REJECT) "BLOCKED" else "SILENCED",
                    containerColor = if (log.actionTaken == BlockAction.REJECT) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (log.actionTaken == BlockAction.REJECT) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TypeBadge(matchType = log.matchedMatchType)
                PatternChip(pattern = log.matchedPattern)
                Text(
                    text = log.matchedRuleLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onAllow) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Allow this number")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete log entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
