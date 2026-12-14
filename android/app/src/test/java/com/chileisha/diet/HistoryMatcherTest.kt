package com.chileisha.diet

import com.chileisha.diet.data.HistoryMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryMatcherTest {

    private val sampleJson = """
        [
          ["2026-12-10", "午餐", "水煮雞胸肉", "120g", 132, 0, 28, 1.5, 90, "", ""],
          ["2026-12-11", "午餐", "白飯", "150g", 195, 42.5, 3.8, 0.4, 5, "", ""],
          ["2026-12-12", "晚餐", "水煮雞胸肉", "120g", 140, 0, 30, 1.6, 85, "無鹽", ""]
        ]
    """.trimIndent()

    @Test
    fun parseRows_keepsMostRecentDuplicate() {
        val items = HistoryMatcher.parseRowsToRecentItems(sampleJson)
        assertEquals(2, items.size)
        assertEquals(140.0, items[0].kcal, 0.01)
        assertEquals("無鹽", items[0].note)
    }

    @Test
    fun suggest_matchesByPrefixAndContains() {
        val items = HistoryMatcher.parseRowsToRecentItems(sampleJson)
        val res = HistoryMatcher.suggest(items, "雞胸")
        assertEquals(1, res.size)
        assertEquals("水煮雞胸肉", res[0].name)
    }

    @Test
    fun findExact_matchesNameOrNamePlusAmountIgnoringSpaces() {
        val items = HistoryMatcher.parseRowsToRecentItems(sampleJson)
        assertNotNull(HistoryMatcher.findExact(items, "白飯"))
        assertNotNull(HistoryMatcher.findExact(items, "白飯 150g"))
        assertNotNull(HistoryMatcher.findExact(items, "水煮雞胸肉120g"))
        assertNull(HistoryMatcher.findExact(items, "不存在的食物"))
    }
}
