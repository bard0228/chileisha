package com.chileisha.diet

import com.chileisha.diet.data.AppSettings
import com.chileisha.diet.network.GeminiParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiParserTest {

    @Test
    fun buildRequestJson_omitsThinkingConfigWhenAuto() {
        val req = GeminiParser.buildRequestJson("test", emptyList(), AppSettings.THINKING_AUTO, true)
        assertFalse(req.contains("thinkingConfig"))
    }

    @Test
    fun buildRequestJson_includesThinkingLevelWhenSpecified() {
        val req = GeminiParser.buildRequestJson("test", listOf("YWJj"), "low", true)
        assertTrue(req.contains("thinkingConfig"))
        assertTrue(req.contains("\"thinkingLevel\":\"low\""))
        assertTrue(req.contains("inlineData"))
    }

    @Test
    fun parseAnalysisResponse_ignoresThoughtPartsAndParsesGroups() {
        val raw = """
            {
              "candidates": [{
                "content": {
                  "parts": [
                    { "thought": true, "text": "internal reasoning..." },
                    { "text": "{\"groups\":[{\"name\":\"鮭魚味噌湯\",\"items\":[{\"name\":\"鮭魚肉塊\",\"amount\":\"60g\",\"kcal\":120,\"carb\":0,\"protein\":12,\"fat\":8,\"sodium\":35,\"note\":\"\"}]}]}" }
                  ]
                }
              }]
            }
        """.trimIndent()
        val groups = GeminiParser.parseAnalysisResponse(raw)
        assertEquals(1, groups.size)
        assertEquals("鮭魚味噌湯", groups[0].name)
        assertEquals(1, groups[0].items.size)
        assertEquals(120.0, groups[0].items[0].kcal, 0.01)
    }

    @Test
    fun parseAnalysisResponse_parsesPhotoIndexesForMergedGroup() {
        val raw = """
            {
              "candidates": [{
                "content": {
                  "parts": [
                    { "text": "{\"groups\":[{\"name\":\"全穀泡麵\",\"photoIndexes\":[0,1],\"items\":[{\"name\":\"全穀泡麵\",\"amount\":\"1包\",\"kcal\":290,\"carb\":53,\"protein\":8,\"fat\":5,\"sodium\":1230,\"note\":\"\"}]}]}" }
                  ]
                }
              }]
            }
        """.trimIndent()
        val groups = GeminiParser.parseAnalysisResponse(raw)
        assertEquals(1, groups.size)
        assertEquals(listOf(0, 1), groups[0].photoIndexes)
    }

    @Test
    fun buildMealPrompt_preventsDoubleCountingNutritionLabel() {
        val prompt = GeminiParser.buildMealPrompt("rules", "晚餐", "", 2)
        assertTrue(prompt.contains("營養成分表"))
        assertTrue(prompt.contains("合併為 1 個 group"))
        assertTrue(prompt.contains("photoIndexes"))
    }
}
