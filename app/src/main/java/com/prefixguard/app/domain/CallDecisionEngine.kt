package com.prefixguard.app.domain

import com.prefixguard.app.data.db.AllowEntry
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.RuleType

/**
 * Pure Kotlin decision engine that enforces strict safety precedence:
 * 1. Withheld / blank number -> Allow
 * 2. Emergency / short code -> Allow
 * 3. Protection paused -> Allow
 * 4. Explicit Allowlist entry -> Allow
 * 5. Saved Contact -> Allow (NEVER blocked even if matching a prefix or regex)
 * 6. Enabled Block Rules (longest Prefix first, then Regex) -> Block
 * 7. Default -> Allow
 */
class CallDecisionEngine(
    private val regexTimeoutMillis: Long = SafeRegexMatcher.DEFAULT_TIMEOUT_MILLIS
) {

    enum class AllowReason {
        EMPTY_NUMBER,
        EMERGENCY_OR_SHORT_CODE,
        PROTECTION_PAUSED,
        ALLOWLIST_MATCH,
        SAVED_CONTACT,
        CONTACT_LOOKUP_FAILED_OPEN,
        NO_MATCHING_RULE
    }

    sealed interface Decision {
        data class Allow(
            val reason: AllowReason,
            val normalized: PhoneNumberNormalizer.NormalizedNumber
        ) : Decision

        data class Block(
            val rule: BlockRule,
            val normalized: PhoneNumberNormalizer.NormalizedNumber,
            val matchedCandidate: String
        ) : Decision
    }

    fun evaluate(
        rawNumber: String?,
        protectionEnabled: Boolean,
        alwaysAllowContacts: Boolean,
        defaultCountryCode: String,
        allowList: List<AllowEntry>,
        rules: List<BlockRule>,
        contactChecker: ContactChecker
    ): Decision {
        val raw = rawNumber?.trim().orEmpty()
        val normalized = PhoneNumberNormalizer.normalize(raw, defaultCountryCode)

        if (normalized.allDigits.isEmpty()) {
            return Decision.Allow(AllowReason.EMPTY_NUMBER, normalized)
        }

        if (PhoneNumberNormalizer.isEmergencyOrShortCode(normalized)) {
            return Decision.Allow(AllowReason.EMERGENCY_OR_SHORT_CODE, normalized)
        }

        if (!protectionEnabled) {
            return Decision.Allow(AllowReason.PROTECTION_PAUSED, normalized)
        }

        // Check explicit Allowlist before contacts and before any blocking rules
        val isAllowlisted = allowList.any { entry ->
            val allowedNorm = PhoneNumberNormalizer.normalize(entry.phoneNumber, defaultCountryCode)
            PhoneNumberNormalizer.numbersEqual(normalized, allowedNorm)
        }
        if (isAllowlisted) {
            return Decision.Allow(AllowReason.ALLOWLIST_MATCH, normalized)
        }

        // Strict saved-contact bypass: runs BEFORE prefix and regex rules!
        if (alwaysAllowContacts) {
            when (contactChecker.check(normalized)) {
                is ContactLookupResult.IsSavedContact -> {
                    return Decision.Allow(AllowReason.SAVED_CONTACT, normalized)
                }
                is ContactLookupResult.Error -> {
                    // Fail-open: never risk blocking a contact due to lookup failure
                    return Decision.Allow(AllowReason.CONTACT_LOOKUP_FAILED_OPEN, normalized)
                }
                is ContactLookupResult.NotSaved,
                is ContactLookupResult.PermissionMissing -> {
                    // Continue evaluating block rules (UI surfaces permission warning banner)
                }
            }
        }

        // Evaluate enabled rules deterministically:
        // 1) Longest PREFIX rules first (most specific prefix wins for stats attribution)
        // 2) REGEX rules in creation order
        val enabledRules = rules
            .filter { it.isEnabled }
            .sortedWith(
                compareBy<BlockRule> { if (it.matchType == RuleType.PREFIX) 0 else 1 }
                    .thenByDescending { if (it.matchType == RuleType.PREFIX) it.pattern.length else 0 }
                    .thenBy { it.createdAt }
            )

        val candidates = normalized.matchCandidates()

        for (rule in enabledRules) {
            val matched = when (rule.matchType) {
                RuleType.PREFIX -> matchPrefix(rule.pattern, candidates)
                RuleType.REGEX -> matchRegex(rule.pattern, candidates)
            }
            if (matched != null) {
                return Decision.Block(
                    rule = rule,
                    normalized = normalized,
                    matchedCandidate = matched
                )
            }
        }

        return Decision.Allow(AllowReason.NO_MATCHING_RULE, normalized)
    }

    /**
     * Tests a single rule (used by the live "Test a number" preview in the rule editor).
     */
    fun testSingleRule(
        matchType: RuleType,
        pattern: String,
        sampleNumber: String,
        defaultCountryCode: String = "91"
    ): Boolean {
        if (pattern.isBlank() || sampleNumber.isBlank()) return false
        val normalized = PhoneNumberNormalizer.normalize(sampleNumber, defaultCountryCode)
        val candidates = normalized.matchCandidates()
        if (candidates.isEmpty()) return false
        return when (matchType) {
            RuleType.PREFIX -> matchPrefix(pattern, candidates) != null
            RuleType.REGEX -> matchRegex(pattern, candidates) != null
        }
    }

    private fun matchPrefix(rawPrefix: String, candidates: List<String>): String? {
        val cleanedPrefix = SafeRegexMatcher.cleanPrefix(rawPrefix)
        if (cleanedPrefix.isEmpty()) return null
        return candidates.firstOrNull { candidate ->
            candidate.startsWith(cleanedPrefix)
        }
    }

    private fun matchRegex(pattern: String, candidates: List<String>): String? {
        for (candidate in candidates) {
            val status = SafeRegexMatcher.findWithTimeout(
                pattern = pattern,
                candidate = candidate,
                timeoutMillis = regexTimeoutMillis
            )
            if (status == SafeRegexMatcher.MatchStatus.MATCHED) {
                return candidate
            }
        }
        return null
    }
}
