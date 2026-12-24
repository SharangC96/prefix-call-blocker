package com.prefixguard.app.domain

import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * Safe regex compilation, validation, caching, and deadline-guarded matching.
 *
 * Android's CallScreeningService enforces a 5-second total timeout on
 * onScreenCall(). Wrapping input in [TimeoutCharSequence] prevents a
 * catastrophic-backtracking (ReDoS) regex from ever stalling call screening.
 */
object SafeRegexMatcher {

    const val DEFAULT_TIMEOUT_MILLIS = 50L

    private val patternCache = ConcurrentHashMap<String, Pattern>()

    sealed interface ValidationResult {
        data object Valid : ValidationResult
        data class Invalid(val message: String) : ValidationResult
    }

    /**
     * Validates a regex pattern before saving.
     */
    fun validate(pattern: String): ValidationResult {
        if (pattern.isBlank()) {
            return ValidationResult.Invalid("Regex pattern cannot be empty")
        }
        return try {
            Pattern.compile(pattern)
            ValidationResult.Valid
        } catch (e: PatternSyntaxException) {
            val detail = e.description ?: e.message ?: "Invalid regular expression"
            ValidationResult.Invalid(detail)
        }
    }

    /**
     * Validates a prefix rule (must contain at least one digit, optional leading '+').
     */
    fun validatePrefix(prefix: String): ValidationResult {
        val cleaned = cleanPrefix(prefix)
        if (cleaned.isEmpty() || cleaned == "+") {
            return ValidationResult.Invalid("Prefix must contain at least one digit")
        }
        return ValidationResult.Valid
    }

    /**
     * Cleans user-entered prefix by removing spaces, dashes, and parentheses,
     * preserving digits and an optional leading '+'.
     */
    fun cleanPrefix(input: String): String {
        val trimmed = input.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        return if (hasPlus && digits.isNotEmpty()) "+$digits" else digits
    }

    /**
     * Result of running a guarded regex match.
     */
    enum class MatchStatus {
        MATCHED,
        NO_MATCH,
        TIMED_OUT,
        INVALID_PATTERN
    }

    /**
     * Returns [MatchStatus.MATCHED] if [pattern] matches anywhere inside [candidate]
     * (use `^` and `$` anchors for exact full-number matching) within [timeoutMillis].
     */
    fun findWithTimeout(
        pattern: String,
        candidate: String,
        timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
        nowMillis: () -> Long = System::currentTimeMillis
    ): MatchStatus {
        val compiled = try {
            patternCache.getOrPut(pattern) { Pattern.compile(pattern) }
        } catch (_: PatternSyntaxException) {
            return MatchStatus.INVALID_PATTERN
        }

        val deadline = nowMillis() + timeoutMillis
        val bounded = TimeoutCharSequence(candidate, deadline, nowMillis)

        return try {
            val matcher = compiled.matcher(bounded)
            if (matcher.find()) MatchStatus.MATCHED else MatchStatus.NO_MATCH
        } catch (_: RegexTimeoutException) {
            MatchStatus.TIMED_OUT
        }
    }

    private class RegexTimeoutException : RuntimeException("Regex evaluation timed out")

    /**
     * CharSequence wrapper that checks a wall-clock deadline on character access.
     * Note: JVM java.util.regex.Matcher invokes charAt() inside backtracking loops,
     * so throwing here cleanly interrupts runaway backtracking.
     */
    private class TimeoutCharSequence(
        private val inner: CharSequence,
        private val deadlineMillis: Long,
        private val nowMillis: () -> Long
    ) : CharSequence {

        override val length: Int
            get() = inner.length

        override fun get(index: Int): Char {
            if (nowMillis() > deadlineMillis) {
                throw RegexTimeoutException()
            }
            return inner[index]
        }

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence {
            if (nowMillis() > deadlineMillis) {
                throw RegexTimeoutException()
            }
            return TimeoutCharSequence(
                inner.subSequence(startIndex, endIndex),
                deadlineMillis,
                nowMillis
            )
        }

        override fun toString(): String = inner.toString()
    }
}
