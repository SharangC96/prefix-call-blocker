package com.prefixguard.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.RuleType
import com.prefixguard.app.domain.CallDecisionEngine
import com.prefixguard.app.domain.SafeRegexMatcher

@Composable
fun RuleEditorDialog(
    existingRule: BlockRule?,
    defaultAction: BlockAction,
    defaultCountryCode: String,
    decisionEngine: CallDecisionEngine,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        label: String,
        pattern: String,
        matchType: RuleType,
        action: BlockAction,
        isEnabled: Boolean,
        onError: (String) -> Unit
    ) -> Unit
) {
    var matchType by remember(existingRule) {
        mutableStateOf(existingRule?.matchType ?: RuleType.PREFIX)
    }
    var pattern by remember(existingRule) { mutableStateOf(existingRule?.pattern.orEmpty()) }
    var label by remember(existingRule) { mutableStateOf(existingRule?.label.orEmpty()) }
    var action by remember(existingRule) { mutableStateOf(existingRule?.action ?: defaultAction) }
    var testNumber by remember { mutableStateOf("+91 1600 123 456") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val validation = remember(matchType, pattern) {
        if (pattern.isEmpty()) null
        else when (matchType) {
            RuleType.PREFIX -> SafeRegexMatcher.validatePrefix(pattern)
            RuleType.REGEX -> SafeRegexMatcher.validate(pattern)
        }
    }

    val testResult = remember(matchType, pattern, testNumber, defaultCountryCode, validation) {
        if (validation !is SafeRegexMatcher.ValidationResult.Valid || testNumber.isBlank()) {
            null
        } else {
            decisionEngine.testSingleRule(
                matchType = matchType,
                pattern = pattern,
                sampleNumber = testNumber,
                defaultCountryCode = defaultCountryCode
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existingRule == null) "Add Blocking Rule" else "Edit Blocking Rule")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    RuleType.entries.forEachIndexed { index, type ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = RuleType.entries.size
                            ),
                            selected = matchType == type,
                            onClick = {
                                matchType = type
                                errorMessage = null
                            }
                        ) {
                            Text(if (type == RuleType.PREFIX) "Prefix" else "Regex")
                        }
                    }
                }

                OutlinedTextField(
                    value = pattern,
                    onValueChange = {
                        pattern = it
                        errorMessage = null
                    },
                    label = {
                        Text(if (matchType == RuleType.PREFIX) "Number prefix" else "Regex pattern")
                    },
                    placeholder = {
                        Text(
                            if (matchType == RuleType.PREFIX) "e.g. 1600"
                            else "e.g. ^(1600|140)\\d*$"
                        )
                    },
                    textStyle = if (matchType == RuleType.REGEX) {
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (matchType == RuleType.PREFIX) KeyboardType.Phone else KeyboardType.Ascii
                    ),
                    singleLine = true,
                    isError = errorMessage != null || validation is SafeRegexMatcher.ValidationResult.Invalid,
                    supportingText = {
                        val inlineError = errorMessage
                            ?: (validation as? SafeRegexMatcher.ValidationResult.Invalid)?.message
                        if (inlineError != null) {
                            Text(inlineError)
                        } else if (matchType == RuleType.PREFIX) {
                            Text("Matches with or without +$defaultCountryCode / leading 0")
                        } else {
                            Text("Tested against normalized digits and +$defaultCountryCode form (50ms timeout)")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label (optional)") },
                    placeholder = { Text("e.g. Indian Bank Calls") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Action when matched",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = action == BlockAction.REJECT,
                            onClick = { action = BlockAction.REJECT },
                            label = { Text("Reject (Blocked)") }
                        )
                        FilterChip(
                            selected = action == BlockAction.SILENCE,
                            onClick = { action = BlockAction.SILENCE },
                            label = { Text("Silence only") }
                        )
                    }
                    Text(
                        text = if (action == BlockAction.REJECT) {
                            "Appears in your Pixel Phone Call Log with the \"Blocked\" status."
                        } else {
                            "Phone won't ring, but Android records silenced calls as \"Missed\"."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                // Live Tester
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Test a number",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = testNumber,
                        onValueChange = { testNumber = it },
                        placeholder = { Text("Enter sample phone number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (testResult != null) {
                        val isMatch = testResult
                        Surface(
                            color = if (isMatch) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMatch) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isMatch) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                                Text(
                                    text = if (isMatch) {
                                        "Matches — will be blocked (unless saved contact)"
                                    } else {
                                        "Does not match — call allowed"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isMatch) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        existingRule?.id,
                        label,
                        pattern,
                        matchType,
                        action,
                        existingRule?.isEnabled ?: true
                    ) { msg -> errorMessage = msg }
                }
            ) {
                Text("Save")
            }
        }
    )
}
