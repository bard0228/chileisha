package com.chileisha.diet

import com.chileisha.diet.data.AppSettings
import com.chileisha.diet.data.ThinkingTierPolicy
import com.chileisha.diet.network.GeminiParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThinkingTierPolicyTest {

    @Test
    fun thinkingTiers_hasFiveOrderedLevels() {
        assertEquals(
            listOf("minimal", "low", "medium", "high", "xhigh"),
            ThinkingTierPolicy.THINKING_TIERS
        )
        assertEquals(
            listOf("auto", "minimal", "low", "medium", "high", "xhigh"),
            AppSettings.THINKING_OPTIONS
        )
    }

    @Test
    fun clamp_heliumWithMinimal_staysMinimal() {
        val result = ThinkingTierPolicy.clamp("gemini-helium", "minimal")
        assertTrue(result.isKnownModel)
        assertFalse(result.wasAdjusted)
        assertEquals("minimal", result.desiredTier)
        assertEquals("minimal", result.effectiveTier)
    }

    @Test
    fun clamp_38FlashWithMinimal_upgradesToLow() {
        val result = ThinkingTierPolicy.clamp("gemini-3.8-flash", "minimal")
        assertTrue(result.isKnownModel)
        assertTrue(result.wasAdjusted)
        assertEquals("minimal", result.desiredTier)
        assertEquals("low", result.effectiveTier)
        assertTrue(result.message?.contains("已自動調整為 low") == true)
    }

    @Test
    fun clamp_38FlashWithXhigh_downgradesToHigh() {
        val result = ThinkingTierPolicy.clamp("gemini-3.8-flash", "xhigh")
        assertTrue(result.isKnownModel)
        assertTrue(result.wasAdjusted)
        assertEquals("xhigh", result.desiredTier)
        assertEquals("high", result.effectiveTier)
        assertTrue(result.message?.contains("已自動調整為 high") == true)
    }

    @Test
    fun clamp_trimmedUppercaseModelAndPrefix_matchesTable() {
        val exactUpper = ThinkingTierPolicy.clamp("  GEMINI-3.8-FLASH  ", "  MINIMAL ")
        assertTrue(exactUpper.isKnownModel)
        assertTrue(exactUpper.wasAdjusted)
        assertEquals("gemini-3.8-flash", exactUpper.modelNormalized)
        assertEquals("minimal", exactUpper.desiredTier)
        assertEquals("low", exactUpper.effectiveTier)

        val prefixed = ThinkingTierPolicy.clamp("GEMINI-3.8-FLASH-PREVIEW-001", "xhigh")
        assertTrue(prefixed.isKnownModel)
        assertTrue(prefixed.wasAdjusted)
        assertEquals("high", prefixed.effectiveTier)
    }

    @Test
    fun clamp_hydrogenWithMinimalAndXhigh_clampsCorrectly() {
        val minRes = ThinkingTierPolicy.clamp("gemini-4-hydrogen", "minimal")
        assertTrue(minRes.isKnownModel)
        assertTrue(minRes.wasAdjusted)
        assertEquals("low", minRes.effectiveTier)

        val maxRes = ThinkingTierPolicy.clamp("gemini-4-hydrogen", "xhigh")
        assertTrue(maxRes.isKnownModel)
        assertTrue(maxRes.wasAdjusted)
        assertEquals("high", maxRes.effectiveTier)
    }

    @Test
    fun clamp_unknownModel_preservesOriginalValueWithWarning() {
        val result = ThinkingTierPolicy.clamp("gemini-2.5-flash", "xhigh")
        assertFalse(result.isKnownModel)
        assertFalse(result.wasAdjusted)
        assertEquals("xhigh", result.desiredTier)
        assertEquals("xhigh", result.effectiveTier)
        assertEquals("未收錄此模型檔位表，將以伺服器驗證為準", result.message)
    }

    @Test
    fun clamp_autoOnKnownModel_staysAutoWithoutWarning() {
        val result = ThinkingTierPolicy.clamp("gemini-3.8-flash", "  AUTO ")
        assertTrue(result.isKnownModel)
        assertFalse(result.wasAdjusted)
        assertEquals("auto", result.effectiveTier)
        assertEquals(null, result.message)
    }

    @Test
    fun clamp_equalDistance_prefersDowngrade() {
        // Test helper directly with a synthetic supported set ["minimal", "medium"] and desired "low" (idx 1)
        val clamped = ThinkingTierPolicy.pickNearestSupported(
            desiredTier = "low",
            supportedTiers = listOf("minimal", "medium")
        )
        assertEquals("minimal", clamped)
    }

    @Test
    fun switchBackToHelium_reappliesDesiredMinimal() {
        val clampedOn38 = ThinkingTierPolicy.clamp("gemini-3.8-flash", "minimal")
        assertEquals("low", clampedOn38.effectiveTier)
        assertEquals("minimal", clampedOn38.desiredTier)

        val restoredOnHelium = ThinkingTierPolicy.clamp("gemini-helium", clampedOn38.desiredTier)
        assertFalse(restoredOnHelium.wasAdjusted)
        assertEquals("minimal", restoredOnHelium.effectiveTier)
    }

    @Test
    fun buildRequestJson_normalizesThinkingLevelAndUsesThinkingLevelKey() {
        val req = GeminiParser.buildRequestJson("test", emptyList(), "  XHIGH ", true)
        assertTrue(req.contains("\"thinkingLevel\":\"xhigh\""))
        assertFalse(req.contains("thinking_budget"))
    }
}
