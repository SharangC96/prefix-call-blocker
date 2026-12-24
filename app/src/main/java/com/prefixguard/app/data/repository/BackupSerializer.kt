package com.prefixguard.app.data.repository

import com.prefixguard.app.data.db.AllowEntry
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.RuleType
import com.prefixguard.app.domain.SafeRegexMatcher
import org.json.JSONArray
import org.json.JSONObject

/**
 * Exports and imports rules + allowlist entries as portable JSON without
 * requiring storage permissions (paired with Android SAF document pickers).
 */
object BackupSerializer {

    private const val FORMAT_VERSION = 1

    data class BackupPayload(
        val rules: List<BlockRule>,
        val allowList: List<AllowEntry>
    )

    fun exportToJson(rules: List<BlockRule>, allowList: List<AllowEntry>): String {
        val root = JSONObject()
        root.put("formatVersion", FORMAT_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val rulesArray = JSONArray()
        rules.forEach { rule ->
            rulesArray.put(
                JSONObject()
                    .put("label", rule.label)
                    .put("pattern", rule.pattern)
                    .put("matchType", rule.matchType.name)
                    .put("isEnabled", rule.isEnabled)
                    .put("action", rule.action.name)
            )
        }
        root.put("rules", rulesArray)

        val allowArray = JSONArray()
        allowList.forEach { entry ->
            allowArray.put(
                JSONObject()
                    .put("phoneNumber", entry.phoneNumber)
                    .put("label", entry.label)
            )
        }
        root.put("allowList", allowArray)

        return root.toString(2)
    }

    fun importFromJson(json: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(json)

        val rules = buildList {
            val array = root.optJSONArray("rules") ?: JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val type = runCatching {
                    RuleType.valueOf(obj.optString("matchType", RuleType.PREFIX.name))
                }.getOrDefault(RuleType.PREFIX)

                val rawPattern = obj.optString("pattern", "")
                val valid = when (type) {
                    RuleType.PREFIX -> SafeRegexMatcher.validatePrefix(rawPattern)
                    RuleType.REGEX -> SafeRegexMatcher.validate(rawPattern)
                }
                if (valid !is SafeRegexMatcher.ValidationResult.Valid) continue

                val pattern = if (type == RuleType.PREFIX) {
                    SafeRegexMatcher.cleanPrefix(rawPattern)
                } else {
                    rawPattern
                }

                val action = runCatching {
                    BlockAction.valueOf(obj.optString("action", BlockAction.REJECT.name))
                }.getOrDefault(BlockAction.REJECT)

                add(
                    BlockRule(
                        label = obj.optString("label", ""),
                        pattern = pattern,
                        matchType = type,
                        isEnabled = obj.optBoolean("isEnabled", true),
                        action = action
                    )
                )
            }
        }

        val allowList = buildList {
            val array = root.optJSONArray("allowList") ?: JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val phone = obj.optString("phoneNumber", "").trim()
                if (phone.any { it.isDigit() }) {
                    add(
                        AllowEntry(
                            phoneNumber = phone,
                            label = obj.optString("label", "")
                        )
                    )
                }
            }
        }

        BackupPayload(rules = rules, allowList = allowList)
    }
}
