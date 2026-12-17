package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.data.JobRow
import ir.mehrdad32.jobber.data.mergeScanRow
import ir.mehrdad32.jobber.domain.Job
import org.junit.Assert.*
import org.junit.Test

class JobDiscoveryTest {
    private fun row(at: Long = 100L) = JobRow.from(
        Job("jobvision", "sample", "Engineering Manager", "Example", url = "https://example.com/job"), at)

    @Test fun firstDiscoveryIsNew() {
        val fresh = mergeScanRow(row(), null)
        assertTrue(fresh.newPending)
        assertEquals(100L, fresh.firstDiscoveredAt)
        assertEquals(0L, fresh.detailOpenCount)
    }

    @Test fun refreshPreservesPendingAndDiscoveryTime() {
        val fresh = mergeScanRow(row(), null)
        val refreshed = mergeScanRow(row(200L), fresh)
        assertTrue(refreshed.newPending)
        assertEquals(100L, refreshed.firstDiscoveredAt)
        assertEquals(200L, refreshed.lastSeen)
    }

    @Test fun refreshDoesNotRearmOpenedOrReviewedAd() {
        val old = mergeScanRow(row(), null).copy(newPending = false, detailOpenCount = 3,
            originalClickCount = 2, reviewed = true, bookmarked = true)
        val updated = mergeScanRow(row(200L), old)
        assertFalse(updated.newPending)
        assertTrue(updated.reviewed)
        assertTrue(updated.bookmarked)
        assertEquals(3L, updated.detailOpenCount)
        assertEquals(2L, updated.originalClickCount)
    }

    @Test fun legacyRowsStayUnmarked() {
        val updated = mergeScanRow(row(200L), row())
        assertFalse(updated.newPending)
        assertEquals(0L, updated.firstDiscoveredAt)
    }
}
