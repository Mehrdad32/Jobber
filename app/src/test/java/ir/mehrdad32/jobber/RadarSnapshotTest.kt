package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.*
import org.junit.Assert.*
import org.junit.Test

class RadarSnapshotTest {
    private fun outcome(source: String, ids: List<String>, partial: Boolean = false, error: String? = null) =
        SearchOutcome(ids.map { Job(source, it, "CTO", "Company", url = "https://example.com") },
            listOf(SearchReport("CTO", ids.size, ids.size, error, partial, source)))

    @Test fun failureKeepsPreviousSourceButDoesNotRevealOtherHiddenRows() {
        val old = RadarSnapshot(mapOf("jobinja" to setOf("jobinja:a"), "jobvision" to setOf("jobvision:x")))
        val next = old.afterScan("jobinja", outcome("jobinja", emptyList(), true, "HTTP 403"))
        assertTrue(next.includes("jobinja", "jobinja:a"))
        assertFalse(next.includes("jobinja", "jobinja:b"))
        assertTrue(next.includes("jobvision", "jobvision:x"))
        assertTrue("jobinja" in next.incompleteSources)
    }

    @Test fun completeZeroIsNotMissingSnapshot() {
        val next = RadarSnapshot().afterScan("jobinja", outcome("jobinja", emptyList()))
        assertFalse(next.includes("jobinja", "jobinja:a"))
        assertTrue(next.includes("jobvision", "jobvision:x"))
        assertTrue(next.keysBySource.containsKey("jobinja"))
    }

    @Test fun partialMergesAndCompleteReplaces() {
        val old = RadarSnapshot(mapOf("jobinja" to setOf("jobinja:a")))
        val partial = old.afterScan("jobinja", outcome("jobinja", listOf("b"), true))
        assertEquals(setOf("jobinja:a", "jobinja:b"), partial.keysBySource["jobinja"])
        val complete = partial.afterScan("jobinja", outcome("jobinja", listOf("b")))
        assertEquals(setOf("jobinja:b"), complete.keysBySource["jobinja"])
        assertFalse("jobinja" in complete.incompleteSources)
    }

    @Test fun firstPartialKeepsLegacyCache() {
        val next = RadarSnapshot().afterScan("jobinja", outcome("jobinja", emptyList(), true))
        assertTrue(next.includes("jobinja", "jobinja:old"))
        assertTrue("jobinja" in next.incompleteSources)
    }
}
