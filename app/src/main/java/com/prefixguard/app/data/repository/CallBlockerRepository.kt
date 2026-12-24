package com.prefixguard.app.data.repository

import com.prefixguard.app.data.db.AllowEntry
import com.prefixguard.app.data.db.AppDatabase
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.BlockedCallLog
import com.prefixguard.app.data.db.RuleType
import com.prefixguard.app.data.prefs.AppSettingsRepository
import com.prefixguard.app.data.prefs.RetentionPolicy
import com.prefixguard.app.domain.PhoneNumberNormalizer
import com.prefixguard.app.domain.SafeRegexMatcher
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

class CallBlockerRepository(
    private val database: AppDatabase,
    val settings: AppSettingsRepository
) {
    private val ruleDao = database.blockRuleDao()
    private val allowDao = database.allowEntryDao()
    private val logDao = database.blockedCallLogDao()

    val rulesFlow: Flow<List<BlockRule>> = ruleDao.observeAll()
    val allowListFlow: Flow<List<AllowEntry>> = allowDao.observeAll()
    val logsFlow: Flow<List<BlockedCallLog>> = logDao.observeAll()

    suspend fun getEnabledRules(): List<BlockRule> = ruleDao.getEnabledRules()
    suspend fun getAllowList(): List<AllowEntry> = allowDao.getAll()

    suspend fun saveRule(
        existingId: Long? = null,
        label: String,
        pattern: String,
        matchType: RuleType,
        action: BlockAction,
        isEnabled: Boolean = true
    ): Result<Long> {
        val trimmedLabel = label.trim()
        val normalizedPattern = if (matchType == RuleType.PREFIX) {
            SafeRegexMatcher.cleanPrefix(pattern)
        } else {
            pattern
        }

        val validation = when (matchType) {
            RuleType.PREFIX -> SafeRegexMatcher.validatePrefix(normalizedPattern)
            RuleType.REGEX -> SafeRegexMatcher.validate(normalizedPattern)
        }
        if (validation is SafeRegexMatcher.ValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.message))
        }

        val finalLabel = trimmedLabel.ifEmpty {
            if (matchType == RuleType.PREFIX) "Prefix $normalizedPattern" else "Regex rule"
        }

        return if (existingId == null || existingId == 0L) {
            val id = ruleDao.insert(
                BlockRule(
                    label = finalLabel,
                    pattern = normalizedPattern,
                    matchType = matchType,
                    isEnabled = isEnabled,
                    action = action
                )
            )
            Result.success(id)
        } else {
            ruleDao.update(
                BlockRule(
                    id = existingId,
                    label = finalLabel,
                    pattern = normalizedPattern,
                    matchType = matchType,
                    isEnabled = isEnabled,
                    action = action
                )
            )
            Result.success(existingId)
        }
    }

    suspend fun toggleRule(rule: BlockRule) {
        ruleDao.update(rule.copy(isEnabled = !rule.isEnabled))
    }

    suspend fun deleteRule(rule: BlockRule) {
        ruleDao.delete(rule)
    }

    suspend fun addAllowEntry(phoneNumber: String, label: String = ""): Result<Long> {
        val country = settings.getSnapshot().defaultCountryCode
        val norm = PhoneNumberNormalizer.normalize(phoneNumber, country)
        if (norm.allDigits.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a valid phone number"))
        }
        val cleanDisplay = norm.e164Like.ifEmpty { norm.nationalDigits }
        val id = allowDao.insert(
            AllowEntry(
                phoneNumber = cleanDisplay,
                label = label.trim()
            )
        )
        return Result.success(id)
    }

    suspend fun deleteAllowEntry(entry: AllowEntry) {
        allowDao.delete(entry)
    }

    suspend fun recordBlockedCall(
        rawNumber: String,
        normalizedNumber: String,
        rule: BlockRule
    ) {
        logDao.insert(
            BlockedCallLog(
                rawNumber = rawNumber,
                normalizedNumber = normalizedNumber,
                matchedRuleId = rule.id,
                matchedRuleLabel = rule.label,
                matchedPattern = rule.pattern,
                matchedMatchType = rule.matchType,
                actionTaken = rule.action,
                timestamp = System.currentTimeMillis()
            )
        )
        pruneIfNeeded()
    }

    suspend fun deleteLog(log: BlockedCallLog) {
        logDao.delete(log)
    }

    suspend fun clearLogs() {
        logDao.clearAll()
    }

    suspend fun pruneIfNeeded(policyOverride: RetentionPolicy? = null) {
        val policy = policyOverride ?: settings.getSnapshot().retentionPolicy
        val days = policy.days ?: return
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.toLong())
        logDao.deleteOlderThan(cutoff)
    }

    suspend fun exportBackupJson(): String {
        val rules = ruleDao.getAll()
        val allowList = allowDao.getAll()
        return BackupSerializer.exportToJson(rules, allowList)
    }

    suspend fun importBackupJson(json: String): Result<Pair<Int, Int>> {
        val parsed = BackupSerializer.importFromJson(json).getOrElse {
            return Result.failure(it)
        }
        var importedRules = 0
        parsed.rules.forEach { rule ->
            val existing = ruleDao.findByTypeAndPattern(rule.matchType, rule.pattern)
            if (existing == null) {
                ruleDao.insert(rule)
                importedRules++
            }
        }
        var importedAllows = 0
        parsed.allowList.forEach { entry ->
            allowDao.insert(entry)
            importedAllows++
        }
        return Result.success(importedRules to importedAllows)
    }
}
