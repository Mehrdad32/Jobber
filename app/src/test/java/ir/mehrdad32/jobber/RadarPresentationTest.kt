package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.data.*
import ir.mehrdad32.jobber.domain.*
import org.junit.Assert.*
import org.junit.Test

class RadarPresentationTest {
    private fun row(id: String, salary: Long? = null) =
        JobRow.from(Job("sample", id, "Example role", "Example company",
            salaryMax = salary, url = "https://example.com/job"), 100L)
    private val a = row("a", 80).copy(newPending = true, firstDiscoveredAt = 200L)
    private val b = row("b", 100).copy(detailOpenCount = 1L, firstDiscoveredAt = 100L)
    private val c = row("c").copy(reviewed = true)
    private val rows = listOf(c, b, a)
    private fun distance(row: JobRow): Double? = when (row.key) {
        a.key -> 4.0
        b.key -> 12.0
        else -> null
    }
    @Test fun nearestWithUnknownLast() {
        assertEquals(listOf(a, b, c), rows.applyRadarView(RadarViewOptions(order = RadarOrder.NEAREST), emptySet(), true, ::distance))
    }
    @Test fun distanceLimitAndUnknownPolicy() {
        val opts = RadarViewOptions(maxDistanceKm = 5.0)
        assertEquals(listOf(c, a), rows.applyRadarView(opts, emptySet(), true, ::distance))
        assertEquals(listOf(a), rows.applyRadarView(opts.copy(includeUnknownDistance = false), emptySet(), true, ::distance))
        assertEquals(rows, rows.applyRadarView(opts.copy(includeUnknownDistance = false), emptySet(), false, ::distance))
    }
    @Test fun newUnopenedAndApplications() {
        assertEquals(listOf(a), rows.applyRadarView(RadarViewOptions(newOnly = true), emptySet(), true, ::distance))
        assertEquals(listOf(a), rows.applyRadarView(RadarViewOptions(unopenedOnly = true), emptySet(), true, ::distance))
        assertEquals(listOf(c, b), rows.applyRadarView(RadarViewOptions(notAppliedOnly = true), setOf(a.key), true, ::distance))
    }
    @Test fun salaryAndDiscoveryOrdering() {
        assertEquals(listOf(b, a, c), rows.applyRadarView(RadarViewOptions(order = RadarOrder.SALARY), emptySet(), true, ::distance))
        assertEquals(listOf(a, b, c), rows.applyRadarView(RadarViewOptions(order = RadarOrder.DISCOVERED), emptySet(), true, ::distance))
    }
}
