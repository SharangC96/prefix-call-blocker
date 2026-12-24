package com.prefixguard.app.domain

import com.prefixguard.app.data.db.AllowEntry
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.RuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallDecisionEngineTest {

    private val engine = CallDecisionEngine()

    private val bankPrefixRule = BlockRule(
        id = 1,
        label = "Banks 1600",
        pattern = "1600",
        matchType = RuleType.PREFIX,
        action = BlockAction.REJECT,
        createdAt = 100L
    )

    private val promoRegexRule = BlockRule(
        id = 2,
        label = "Banks or Promo Regex",
        pattern = "^(1600|140)\\d+$",
        matchType = RuleType.REGEX,
        action = BlockAction.REJECT,
        createdAt = 200L
    )

    private val notSaved = ContactChecker { ContactLookupResult.NotSaved }
    private val isSaved = ContactChecker { ContactLookupResult.IsSavedContact }
    private val failingContacts = ContactChecker { ContactLookupResult.Error(RuntimeException("boom")) }

    @Test
    fun `blocks Indian 1600 prefix in various formats`() {
        val decision = engine.evaluate(
            rawNumber = "+91 1600-123-456",
            protectionEnabled = true,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(bankPrefixRule),
            contactChecker = notSaved
        )
        assertTrue(decision is CallDecisionEngine.Decision.Block)
        assertEquals(1L, (decision as CallDecisionEngine.Decision.Block).rule.id)
    }

    @Test
    fun `saved contact is NEVER blocked even if matching prefix and regex`() {
        val decision = engine.evaluate(
            rawNumber = "+91 1600 999 888",
            protectionEnabled = true,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(bankPrefixRule, promoRegexRule),
            contactChecker = isSaved
        )
        assertTrue(decision is CallDecisionEngine.Decision.Allow)
        assertEquals(
            CallDecisionEngine.AllowReason.SAVED_CONTACT,
            (decision as CallDecisionEngine.Decision.Allow).reason
        )
    }

    @Test
    fun `contact lookup error fails open`() {
        val decision = engine.evaluate(
            rawNumber = "1600123456",
            protectionEnabled = true,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(bankPrefixRule),
            contactChecker = failingContacts
        )
        assertTrue(decision is CallDecisionEngine.Decision.Allow)
        assertEquals(
            CallDecisionEngine.AllowReason.CONTACT_LOOKUP_FAILED_OPEN,
            (decision as CallDecisionEngine.Decision.Allow).reason
        )
    }

    @Test
    fun `allowlist entry overrides prefix and regex rules`() {
        val decision = engine.evaluate(
            rawNumber = "01600112233",
            protectionEnabled = true,
            alwaysAllowContacts = false,
            defaultCountryCode = "91",
            allowList = listOf(AllowEntry(id = 1, phoneNumber = "+91 1600 112233", label = "Fraud line")),
            rules = listOf(bankPrefixRule, promoRegexRule),
            contactChecker = notSaved
        )
        assertTrue(decision is CallDecisionEngine.Decision.Allow)
        assertEquals(
            CallDecisionEngine.AllowReason.ALLOWLIST_MATCH,
            (decision as CallDecisionEngine.Decision.Allow).reason
        )
    }

    @Test
    fun `longest prefix wins over shorter prefix`() {
        val shortRule = bankPrefixRule.copy(id = 10, pattern = "1600")
        val longRule = bankPrefixRule.copy(id = 20, label = "Specific HDFC", pattern = "160012")
        val decision = engine.evaluate(
            rawNumber = "1600123456",
            protectionEnabled = true,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(shortRule, longRule),
            contactChecker = notSaved
        )
        assertTrue(decision is CallDecisionEngine.Decision.Block)
        assertEquals(20L, (decision as CallDecisionEngine.Decision.Block).rule.id)
    }

    @Test
    fun `regex rule matches 140 promo calls`() {
        val decision = engine.evaluate(
            rawNumber = "+911408889999",
            protectionEnabled = true,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(promoRegexRule),
            contactChecker = notSaved
        )
        assertTrue(decision is CallDecisionEngine.Decision.Block)
        assertEquals(2L, (decision as CallDecisionEngine.Decision.Block).rule.id)
    }

    @Test
    fun `disabled rules and paused protection allow calls`() {
        val paused = engine.evaluate(
            rawNumber = "1600123456",
            protectionEnabled = false,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(bankPrefixRule),
            contactChecker = notSaved
        )
        assertEquals(
            CallDecisionEngine.AllowReason.PROTECTION_PAUSED,
            (paused as CallDecisionEngine.Decision.Allow).reason
        )

        val disabled = engine.evaluate(
            rawNumber = "1600123456",
            protectionEnabled = true,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(bankPrefixRule.copy(isEnabled = false)),
            contactChecker = notSaved
        )
        assertEquals(
            CallDecisionEngine.AllowReason.NO_MATCHING_RULE,
            (disabled as CallDecisionEngine.Decision.Allow).reason
        )
    }

    @Test
    fun `emergency numbers and empty numbers are always allowed`() {
        val emergency = engine.evaluate(
            rawNumber = "112",
            protectionEnabled = true,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(BlockRule(id = 9, label = "All 1s", pattern = "1", matchType = RuleType.PREFIX)),
            contactChecker = notSaved
        )
        assertEquals(
            CallDecisionEngine.AllowReason.EMERGENCY_OR_SHORT_CODE,
            (emergency as CallDecisionEngine.Decision.Allow).reason
        )

        val empty = engine.evaluate(
            rawNumber = null,
            protectionEnabled = true,
            alwaysAllowContacts = true,
            defaultCountryCode = "91",
            allowList = emptyList(),
            rules = listOf(promoRegexRule),
            contactChecker = notSaved
        )
        assertEquals(
            CallDecisionEngine.AllowReason.EMPTY_NUMBER,
            (empty as CallDecisionEngine.Decision.Allow).reason
        )
    }

    @Test
    fun `testSingleRule supports prefix and regex previews`() {
        assertTrue(engine.testSingleRule(RuleType.PREFIX, "1600", "+91 1600 123 456", "91"))
        assertFalse(engine.testSingleRule(RuleType.PREFIX, "1600", "+91 98765 43210", "91"))
        assertTrue(engine.testSingleRule(RuleType.REGEX, "^\\+91140\\d+$", "+91 140 555 6666", "91"))
    }
}
