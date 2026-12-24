package com.prefixguard.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeRegexMatcherTest {

    @Test
    fun `validates valid and invalid regex patterns`() {
        assertTrue(SafeRegexMatcher.validate("^(1600|140)\\d*$") is SafeRegexMatcher.ValidationResult.Valid)
        assertTrue(SafeRegexMatcher.validate("") is SafeRegexMatcher.ValidationResult.Invalid)
        assertTrue(SafeRegexMatcher.validate("(1600") is SafeRegexMatcher.ValidationResult.Invalid)
    }

    @Test
    fun `cleans prefix input`() {
        assertEquals("1600", SafeRegexMatcher.cleanPrefix(" 1600- "))
        assertEquals("+911600", SafeRegexMatcher.cleanPrefix("+91 1600"))
        assertTrue(SafeRegexMatcher.validatePrefix("   ") is SafeRegexMatcher.ValidationResult.Invalid)
    }

    @Test
    fun `matches anchored and unanchored regexes`() {
        assertEquals(
            SafeRegexMatcher.MatchStatus.MATCHED,
            SafeRegexMatcher.findWithTimeout("^(1600|140)\\d{6,7}$", "1600123456")
        )
        assertEquals(
            SafeRegexMatcher.MatchStatus.NO_MATCH,
            SafeRegexMatcher.findWithTimeout("^(1600|140)\\d{6,7}$", "9876543210")
        )
        assertEquals(
            SafeRegexMatcher.MatchStatus.INVALID_PATTERN,
            SafeRegexMatcher.findWithTimeout("[unclosed", "1600123456")
        )
    }

    @Test
    fun `times out when deadline is exceeded`() {
        var fakeTime = 1_000L
        val status = SafeRegexMatcher.findWithTimeout(
            pattern = "^(1600|140)\\d+$",
            candidate = "1600123456",
            timeoutMillis = 30L,
            nowMillis = {
                fakeTime += 25L
                fakeTime
            }
        )
        assertEquals(SafeRegexMatcher.MatchStatus.TIMED_OUT, status)
    }
}
