package com.prefixguard.app.ui.screens

import android.os.Build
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.prefixguard.app.data.db.AllowEntry
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.prefs.RetentionPolicy
import com.prefixguard.app.ui.MainUiState

@Composable
fun SettingsScreen(
    state: MainUiState,
    onRequestRole: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestNotifications: () -> Unit,
    onToggleAlwaysAllowContacts: (Boolean) -> Unit,
    onSaveCountryCode: (String) -> Unit,
    onDefaultActionChange: (BlockAction) -> Unit,
    onToggleSkipSystemNotification: (Boolean) -> Unit,
    onToggleLocalNotification: (Boolean) -> Unit,
    onRetentionChange: (RetentionPolicy) -> Unit,
    onAddAllowEntry: (phone: String, label: String) -> Unit,
    onDeleteAllowEntry: (AllowEntry) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onClearHistory: () -> Unit
) {
    var showAddAllowDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var countryDraft by remember(state.settings.defaultCountryCode) {
        mutableStateOf(state.settings.defaultCountryCode)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Call Screening & Safety
        item(key = "section_screening") {
            SectionCard(title = "Screening & Safety") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Call Screening Role", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (state.permissions.hasCallScreeningRole) "Granted — active on incoming calls" else "Not granted",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.permissions.hasCallScreeningRole) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                    OutlinedButton(onClick = onRequestRole) {
                        Text(if (state.permissions.hasCallScreeningRole) "Manage" else "Grant")
                    }
                }

                HorizontalDivider()

                SwitchSettingRow(
                    title = "Always allow saved contacts",
                    subtitle = if (state.permissions.hasContactsPermission) {
                        "Saved contacts are checked BEFORE any prefix or regex rule."
                    } else {
                        "Tap to grant Contacts permission so saved numbers are never blocked."
                    },
                    checked = state.settings.alwaysAllowContacts,
                    onCheckedChange = { enabled ->
                        onToggleAlwaysAllowContacts(enabled)
                        if (enabled && !state.permissions.hasContactsPermission) {
                            onRequestContacts()
                        }
                    }
                )

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Default country code", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Used to normalize incoming numbers (e.g. +91 1600 123 456 → 1600123456).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = countryDraft,
                            onValueChange = { countryDraft = it.filter { ch -> ch.isDigit() }.take(4) },
                            prefix = { Text("+") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onSaveCountryCode(countryDraft) },
                            enabled = countryDraft != state.settings.defaultCountryCode
                        ) {
                            Text("Save")
                        }
                    }
                }

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Default action for new rules", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.settings.defaultAction == BlockAction.REJECT,
                            onClick = { onDefaultActionChange(BlockAction.REJECT) },
                            label = { Text("Reject (Blocked)") }
                        )
                        FilterChip(
                            selected = state.settings.defaultAction == BlockAction.SILENCE,
                            onClick = { onDefaultActionChange(BlockAction.SILENCE) },
                            label = { Text("Silence only") }
                        )
                    }
                    Text(
                        text = "Reject logs calls in your Pixel Phone Call Log with the \"Blocked\" status.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Notifications
        item(key = "section_notifications") {
            SectionCard(title = "Notifications") {
                SwitchSettingRow(
                    title = "Suppress system missed-call alert",
                    subtitle = "Keeps blocked calls quiet while still showing them as \"Blocked\" in the Phone Call Log.",
                    checked = state.settings.skipSystemNotification,
                    onCheckedChange = onToggleSkipSystemNotification
                )
                HorizontalDivider()
                SwitchSettingRow(
                    title = "Silent PrefixGuard notification",
                    subtitle = "Show a quiet notification showing which rule blocked a call.",
                    checked = state.settings.postLocalNotification,
                    onCheckedChange = { enabled ->
                        onToggleLocalNotification(enabled)
                        if (enabled &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !state.permissions.hasNotificationPermission
                        ) {
                            onRequestNotifications()
                        }
                    }
                )
            }
        }

        // Allowlist (Exceptions)
        item(key = "section_allowlist_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Allowlist (${state.allowList.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Specific numbers that always bypass every rule",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { showAddAllowDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Add")
                }
            }
        }

        if (state.allowList.isNotEmpty()) {
            items(state.allowList, key = { "allow_${it.id}" }) { entry ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.phoneNumber,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                            if (entry.label.isNotBlank()) {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteAllowEntry(entry) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove exception",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Data & Backup
        item(key = "section_data") {
            SectionCard(title = "Data & Backup") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Log retention", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RetentionPolicy.entries.forEach { policy ->
                            FilterChip(
                                selected = state.settings.retentionPolicy == policy,
                                onClick = { onRetentionChange(policy) },
                                label = { Text(policy.label) }
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportJson,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = onImportJson,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Import JSON")
                    }
                }

                TextButton(
                    onClick = { showClearConfirmDialog = true },
                    enabled = state.blockedLogs.isNotEmpty()
                ) {
                    Icon(
                        Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        tint = if (state.blockedLogs.isNotEmpty()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Clear blocked call history",
                        color = if (state.blockedLogs.isNotEmpty()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    )
                }
            }
        }
    }

    if (showAddAllowDialog) {
        var phone by remember { mutableStateOf("") }
        var label by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAllowDialog = false },
            title = { Text("Add Allowed Number") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone number") },
                        placeholder = { Text("e.g. +91 1600 112233") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Label (optional)") },
                        placeholder = { Text("e.g. My Bank Fraud Line") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddAllowDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddAllowEntry(phone, label)
                        showAddAllowDialog = false
                    },
                    enabled = phone.any { it.isDigit() }
                ) {
                    Text("Allow")
                }
            }
        )
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Clear blocked history?") },
            text = {
                Text("This permanently removes all ${state.blockedLogs.size} blocked call entries and stats inside PrefixGuard. Your rules, allowlist, and Pixel Phone Call Log are not affected.")
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showClearConfirmDialog = false
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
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
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
