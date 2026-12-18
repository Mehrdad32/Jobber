package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReportMetricsTest {
    private val zone = ZoneId.of("UTC")
    private val day = 86_400_000L
    private val now = Instant.parse("2026-01-30T12:00:00Z").toEpochMilli()
    private fun job(key: String, source: String = "jobvision", company: String = "Example") =
        ReportJob(key, source, company, false, false, 0, 0)
    private fun app(key: String, stage: ApplicationStage, age: Long = 5) =
        ReportApplication(key, stage.name, now - age * day, now - day)
    private fun event(key: String, stage: ApplicationStage, age: Long) =
        ReportEvent(key, stage.name, now - age * day)

    @Test fun historicalMilestonesRemainAfterRejectionAndEventsDoNotInflateCounts() {
        val r = buildJobReport(listOf(job("a"), job("b")), listOf(app("a", ApplicationStage.REJECTED), app("b", ApplicationStage.APPLIED)),
            listOf(event("a", ApplicationStage.APPLIED, 5), event("a", ApplicationStage.INVITED, 3),
                event("a", ApplicationStage.TECH_INTERVIEW, 2), event("a", ApplicationStage.REJECTED, 1)),
            ReportPeriod.MONTH, "all", now, zone)
        assertEquals(2, r.outcomes.total)
        assertEquals(1, r.outcomes.responded)
        assertEquals(1, r.outcomes.interviewed)
        assertEquals(1, r.outcomes.rejected)
        assertEquals(1, r.outcomes.awaiting)
        assertEquals(2.0, r.outcomes.averageDays!!, 0.0001)
        assertEquals(1, r.outcomes.responseDays.size)
    }

    @Test fun advancedFirstStageDoesNotInventResponseLatency() {
        val r = buildJobReport(listOf(job("a")), listOf(app("a", ApplicationStage.OFFER)),
            listOf(event("a", ApplicationStage.OFFER, 5)), ReportPeriod.ALL, "all", now, zone)
        assertEquals(1, r.outcomes.responded)
        assertEquals(1, r.outcomes.offered)
        assertEquals(0, r.outcomes.interviewed)
        assertNull(r.outcomes.averageDays)
        assertEquals(0, r.outcomes.responseDays.size)
    }

    @Test fun dateAndSourceFiltersSelectCohortAndDoNotRestrictLaterEvents() {
        val r = buildJobReport(listOf(job("a"), job("b", "quera"), job("c")),
            listOf(app("a", ApplicationStage.INVITED), app("b", ApplicationStage.INVITED), app("c", ApplicationStage.APPLIED, 10)),
            listOf(event("a", ApplicationStage.APPLIED, 5), event("a", ApplicationStage.INVITED, 1)),
            ReportPeriod.WEEK, "jobvision", now, zone)
        assertEquals(1, r.outcomes.total)
        assertEquals(1, r.outcomes.interviewed)
        assertEquals(1, r.trend.sumOf { it.count })
        assertEquals(7, r.trend.size)
        assertEquals(2, r.activity.cached)
    }

    @Test fun emptyDenominatorAndMissingBaselineStayUnknown() {
        val r = buildJobReport(emptyList(), emptyList(), emptyList(), ReportPeriod.MONTH, "all", now, zone)
        assertEquals("—", reportPercent(0, 0))
        assertNull(r.outcomes.medianDays)
        assertEquals(0, r.outcomes.total)
    }

    @Test fun companyGroupsNormalizeNamesAndSourceGroupsStaySeparate() {
        val r = buildJobReport(listOf(job("a", company = "Example Tech"), job("b", "quera", "example tech")),
            listOf(app("a", ApplicationStage.APPLIED), app("b", ApplicationStage.ACCEPTED)), emptyList(),
            ReportPeriod.ALL, "all", now, zone)
        assertEquals(1, r.companyCount)
        assertEquals(2, r.companies.single().metrics.total)
        assertEquals(2, r.sources.size)
        assertEquals(1, r.outcomes.accepted)
        assertEquals(1, r.outcomes.offered)
    }
}
