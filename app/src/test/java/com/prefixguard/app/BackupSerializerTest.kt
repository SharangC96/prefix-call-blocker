package com.prefixguard.app.data.repository

import com.prefixguard.app.data.db.AllowEntry
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.data.db.RuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun `round trips rules and allowlist cleanly`() {
        val rules = listOf(
            BlockRule(id = 1, label = "Banks", pattern = "1600", matchType = RuleType.PREFIX, isEnabled = true, action = BlockAction.REJECT),
            BlockRule(id = 2, label = "Promo", pattern = "^140\\d+$", matchType = RuleType.REGEX, isEnabled = false, action = BlockAction.SILENCE)
        )
        val allowList = listOf(
            AllowEntry(id = 1, phoneNumber = "+911600112233", label = "Fraud line")
        )

        val json = BackupSerializer.exportToJson(rules, allowList)
        val imported = BackupSerializer.importFromJson(json).getOrThrow()

        assertEquals(2, imported.rules.size)
        assertEquals("1600", imported.rules[0].pattern)
        assertEquals(RuleType.REGEX, imported.rules[1].matchType)
        assertEquals(false, imported.rules[1].isEnabled)
        assertEquals(BlockAction.SILENCE, imported.rules[1].action)
        assertEquals(1, imported.allowList.size)
        assertEquals("+911600112233", imported.allowList[0].phoneNumber)
    }

    @Test
    fun `skips invalid regex rules during import`() {
        val json = """
            {
              "formatVersion": 1,
              "rules": [
                {"label": "Bad", "pattern": "[broken", "matchType": "REGEX"},
                {"label": "Good", "pattern": "1600", "matchType": "PREFIX"}
              ],
              "allowList": []
            }
        """.trimIndent()

        val imported = BackupSerializer.importFromJson(json).getOrThrow()
        assertEquals(1, imported.rules.size)
        assertEquals("1600", imported.rules[0].pattern)
        assertTrue(imported.allowList.isEmpty())
    }
}
