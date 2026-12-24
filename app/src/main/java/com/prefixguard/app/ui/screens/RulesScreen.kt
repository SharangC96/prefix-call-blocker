package com.prefixguard.app.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.ui.MainUiState
import com.prefixguard.app.ui.components.ActionBanner
import com.prefixguard.app.ui.components.EmptyState
import com.prefixguard.app.ui.components.PatternChip
import com.prefixguard.app.ui.components.StatusBadge
import com.prefixguard.app.ui.components.TypeBadge

@Composable
fun RulesScreen(
    state: MainUiState,
    onRequestRole: () -> Unit,
    onRequestContacts: () -> Unit,
    onToggleProtection: (Boolean) -> Unit,
    onToggleRule: (BlockRule) -> Unit,
    onEditRule: (BlockRule) -> Unit,
    onDeleteRule: (BlockRule) -> Unit,
    onAddPreset: (label: String, prefix: String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.permissions.hasCallScreeningRole) {
            item(key = "role_banner") {
                ActionBanner(
                    icon = Icons.Rounded.WarningAmber,
                    title = "Enable Call Screening",
                    description = "Allow PrefixGuard to screen incoming calls so matching prefixes and regex rules are blocked before your phone rings.",
                    actionLabel = "Grant Call Screening Role",
                    onAction = onRequestRole,
                    isError = true
                )
            }
        }

        if (state.settings.alwaysAllowContacts && !state.permissions.hasContactsPermission) {
            item(key = "contacts_banner") {
                ActionBanner(
                    icon = Icons.Rounded.Contacts,
                    title = "Contacts Permission Needed",
                    description = "Saved-contact protection is ON, so grant Contacts access to guarantee saved numbers are never blocked even if they match a regex.",
                    actionLabel = "Allow Contacts Access",
                    onAction = onRequestContacts,
                    isError = false
                )
            }
        }

        item(key = "protection_card") {
            ProtectionStatusCard(
                enabled = state.settings.protectionEnabled,
                activeRuleCount = state.rules.count { it.isEnabled },
                todayBlocked = state.stats.todayCount,
                contactsProtected = state.settings.alwaysAllowContacts && state.permissions.hasContactsPermission,
                onToggle = onToggleProtection
            )
        }

        item(key = "presets") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick presets (India)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AssistChip(
                        onClick = { onAddPreset("Indian Banks (1600)", "1600") },
                        label = { Text("1600 Banks") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    AssistChip(
                        onClick = { onAddPreset("Telemarketing (140)", "140") },
                        label = { Text("140 Promo") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }

        if (state.rules.isEmpty()) {
            item(key = "empty_rules") {
                EmptyState(
                    icon = Icons.Rounded.Shield,
                    title = "No blocking rules yet",
                    subtitle = "Tap \"Add Rule\" below or pick a quick preset like 1600 to start blocking spam calls."
                )
            }
        } else {
            item(key = "rules_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your rules (${state.rules.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Saved contacts always bypass",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            items(state.rules, key = { it.id }) { rule ->
                RuleCard(
                    rule = rule,
                    onToggle = { onToggleRule(rule) },
                    onEdit = { onEditRule(rule) },
                    onDelete = { onDeleteRule(rule) }
                )
            }
        }
    }
}

@Composable
private fun ProtectionStatusCard(
    enabled: Boolean,
    activeRuleCount: Int,
    todayBlocked: Int,
    contactsProtected: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val containerColor = if (enabled) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = containerColor,
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (enabled) "Protection Active" else "Protection Paused",
                    style = MaterialTheme.typography.titleLarge,
                    color = contentColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$activeRuleCount active rule(s) · $todayBlocked blocked today",
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.85f)
                )
                if (contactsProtected) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Saved contacts protected",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = contentColor.copy(alpha = 0.9f)
                    )
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle
            )
        }
    }
}

@Composable
private fun RuleCard(
    rule: BlockRule,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (rule.isEnabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TypeBadge(matchType = rule.matchType)
                        PatternChip(pattern = rule.pattern)
                    }
                }
                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = { onToggle() }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusBadge(
                    text = if (rule.action == BlockAction.REJECT) "REJECT · LOGGED AS BLOCKED" else "SILENCE ONLY",
                    containerColor = if (rule.action == BlockAction.REJECT) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (rule.action == BlockAction.REJECT) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit rule",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete rule",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
