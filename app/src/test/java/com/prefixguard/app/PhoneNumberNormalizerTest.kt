package com.prefixguard.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberNormalizerTest {

    @Test
    fun `normalizes Indian 1600 formats to shared national digits`() {
        val formats = listOf(
            "1600123456",
            "+911600123456",
            "+91 1600 123 456",
            "+91-1600-123-456",
            "01600123456",
            "911600123456",
            "00911600123456",
            "0091 (1600) 123-456"
        )
        formats.forEach { input ->
            val result = PhoneNumberNormalizer.normalize(input, defaultCountryCode = "91")
            assertEquals("Failed for input: $input", "1600123456", result.nationalDigits)
        }
    }

    @Test
    fun `preserves e164-like form when leading plus exists`() {
        val result = PhoneNumberNormalizer.normalize("+91 1600-123-456", "91")
        assertEquals("+911600123456", result.e164Like)
        assertEquals("911600123456", result.allDigits)
        assertEquals("1600123456", result.nationalDigits)
        assertTrue(result.matchCandidates().contains("1600123456"))
        assertTrue(result.matchCandidates().contains("+911600123456"))
    }

    @Test
    fun `does not strip 91 from a 10-digit local number`() {
        val result = PhoneNumberNormalizer.normalize("9123456789", "91")
        assertEquals("9123456789", result.nationalDigits)
    }

    @Test
    fun `recognizes emergency and short codes`() {
        assertTrue(PhoneNumberNormalizer.isEmergencyOrShortCode(PhoneNumberNormalizer.normalize("112", "91")))
        assertTrue(PhoneNumberNormalizer.isEmergencyOrShortCode(PhoneNumberNormalizer.normalize("100", "91")))
        assertTrue(PhoneNumberNormalizer.isEmergencyOrShortCode(PhoneNumberNormalizer.normalize("1930", "91")))
        assertTrue(PhoneNumberNormalizer.isEmergencyOrShortCode(PhoneNumberNormalizer.normalize("911", "1")))
        assertFalse(PhoneNumberNormalizer.isEmergencyOrShortCode(PhoneNumberNormalizer.normalize("1600123456", "91")))
    }

    @Test
    fun `numbersEqual matches formatted variants`() {
        val a = PhoneNumberNormalizer.normalize("+91 98765 43210", "91")
        val b = PhoneNumberNormalizer.normalize("09876543210", "91")
        assertTrue(PhoneNumberNormalizer.numbersEqual(a, b))
    }
}
