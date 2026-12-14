package com.chileisha.diet

import com.chileisha.diet.data.PendingEntry
import com.chileisha.diet.data.QueueRetentionPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class PendingQueuePolicyTest {

    @Test
    fun pruneExpiredCompleted_keeps24hCompletedAndAllFailed() {
        val now = 1_700_000_000_000L
        val h20Ago = now - 20L * 3600_000L
        val h26Ago = now - 26L * 3600_000L

        val entries = listOf(
            PendingEntry(id = "1", date = "2026-12-13", meal = "午餐", status = PendingEntry.STATUS_COMPLETED, completedAtMillis = h20Ago),
            PendingEntry(id = "2", date = "2026-12-12", meal = "晚餐", status = PendingEntry.STATUS_COMPLETED, completedAtMillis = h26Ago),
            PendingEntry(id = "3", date = "2026-12-12", meal = "早餐", status = PendingEntry.STATUS_FAILED, createdAtMillis = h26Ago)
        )

        val kept = QueueRetentionPolicy.prune(entries, now)
        assertEquals(listOf("1", "3"), kept.map { it.id })
    }
}
