package com.prefixguard.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class RuleType {
    PREFIX,
    REGEX
}

enum class BlockAction {
    /**
     * Disallows and rejects the call immediately. Android records it in the
     * system Call Log with BLOCKED_TYPE ("Blocked" status).
     */
    REJECT,

    /**
     * Allows call to terminate silently without ringing. Note: Android logs
     * silenced calls as Missed rather than Blocked.
     */
    SILENCE
}

@Entity(
    tableName = "block_rules",
    indices = [
        Index(value = ["pattern", "matchType"]),
        Index(value = ["isEnabled"])
    ]
)
data class BlockRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val pattern: String,
    val matchType: RuleType = RuleType.PREFIX,
    val isEnabled: Boolean = true,
    val action: BlockAction = BlockAction.REJECT,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "allow_entries",
    indices = [Index(value = ["phoneNumber"], unique = true)]
)
data class AllowEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val phoneNumber: String,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "blocked_call_logs",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["matchedRuleId"]),
        Index(value = ["matchedPattern", "matchedMatchType"])
    ]
)
data class BlockedCallLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawNumber: String,
    val normalizedNumber: String,
    val matchedRuleId: Long?,
    val matchedRuleLabel: String,
    val matchedPattern: String,
    val matchedMatchType: RuleType,
    val actionTaken: BlockAction,
    val timestamp: Long = System.currentTimeMillis()
)
