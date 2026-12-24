package com.prefixguard.app.domain

/**
 * Normalizes incoming phone numbers across carrier formats (spaces, dashes,
 * parentheses, country codes like +91/91, and trunk prefix 0).
 */
object PhoneNumberNormalizer {

    data class NormalizedNumber(
        /** Original string as delivered by telecom / user input. */
        val raw: String,
        /** Digits with optional leading '+' preserved (e.g. "+911600123456"). */
        val e164Like: String,
        /** All digits stripped of separators (e.g. "911600123456"). */
        val allDigits: String,
        /**
         * National digits after removing configured country code or trunk '0'
         * when length exceeds 10 digits (e.g. "1600123456").
         */
        val nationalDigits: String
    ) {
        /** Distinct non-empty candidate representations for rule/allowlist matching. */
        fun matchCandidates(): List<String> = buildList {
            if (nationalDigits.isNotEmpty()) add(nationalDigits)
            if (allDigits.isNotEmpty() && allDigits != nationalDigits) add(allDigits)
            if (e164Like.isNotEmpty() && e164Like != allDigits && e164Like != nationalDigits) {
                add(e164Like)
            }
        }
    }

    /**
     * Normalizes [raw] using [defaultCountryCode] (digits only, e.g. "91" for India).
     */
    fun normalize(raw: String, defaultCountryCode: String = "91"): NormalizedNumber {
        val trimmed = raw.trim()
        val hasLeadingPlus = trimmed.startsWith("+")
        val allDigits = trimmed.filter { it.isDigit() }
        val cleanCountry = defaultCountryCode.filter { it.isDigit() }

        val e164Like = when {
            allDigits.isEmpty() -> ""
            hasLeadingPlus -> "+$allDigits"
            else -> allDigits
        }

        val nationalDigits = stripCountryOrTrunkPrefix(allDigits, cleanCountry)

        return NormalizedNumber(
            raw = raw,
            e164Like = e164Like,
            allDigits = allDigits,
            nationalDigits = nationalDigits
        )
    }

    /**
     * Strips the country code or leading trunk prefix only when doing so leaves
     * a realistic subscriber/service number, so short codes (like "112") and
     * 10-digit numbers that happen to begin with "91" aren't corrupted.
     */
    private fun stripCountryOrTrunkPrefix(digits: String, countryCode: String): String {
        var current = digits

        // Handle international dialing prefix "00" before country code (e.g., 00911600123456)
        if (countryCode.isNotEmpty() && current.startsWith("00$countryCode") &&
            current.length > countryCode.length + 2 + 6
        ) {
            current = current.removePrefix("00$countryCode")
        } else if (countryCode.isNotEmpty() && current.startsWith(countryCode) &&
            current.length > 10 && current.length - countryCode.length >= 7
        ) {
            current = current.removePrefix(countryCode)
        }

        // Handle trunk prefix '0' (e.g., 01600123456 -> 1600123456, 09876543210 -> 9876543210)
        if (current.startsWith("0") && current.length > 10) {
            current = current.drop(1)
        }

        return current
    }

    /**
     * Returns true if the number is clearly an emergency / very short service code
     * that must never be blocked.
     */
    fun isEmergencyOrShortCode(normalized: NormalizedNumber): Boolean {
        val national = normalized.nationalDigits
        val rawDigits = normalized.allDigits
        if (rawDigits.isEmpty()) return false
        if (national.length <= 3 || rawDigits.length <= 3) return true
        return national in EMERGENCY_NUMBERS || rawDigits in EMERGENCY_NUMBERS
    }

    /**
     * Checks whether two normalized numbers represent the same phone number.
     */
    fun numbersEqual(a: NormalizedNumber, b: NormalizedNumber): Boolean {
        if (a.nationalDigits.isEmpty() || b.nationalDigits.isEmpty()) return false
        return a.nationalDigits == b.nationalDigits ||
            (a.allDigits.isNotEmpty() && a.allDigits == b.allDigits)
    }

    private val EMERGENCY_NUMBERS = setOf(
        "100", "101", "102", "108", "112", "181", "1930",
        "911", "999", "000", "110", "119"
    )
}
