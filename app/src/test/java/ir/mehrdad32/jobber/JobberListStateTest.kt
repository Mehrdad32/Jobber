package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.data.*
import ir.mehrdad32.jobber.domain.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JobberListStateTest {
    private fun row(
        id: String,
        source: String = "jobvision",
        title: String = "Engineering Manager",
        company: String = "Example",
        city: String = "tehran",
        region: String = "",
        bookmarked: Boolean = false,
        reviewed: Boolean = false
    ): JobRow = JobRow.from(
        Job(
            source = source,
            externalId = id,
            title = title,
            company = company,
            city = city,
            region = region,
            url = "https://example.com/$id"
        ),
        100L
    ).copy(bookmarked = bookmarked, reviewed = reviewed)

    private fun inputs(
        jobs: List<JobRow>,
        applications: List<ApplicationRow> = emptyList(),
        config: SearchConfig = SearchConfig(terms = "Engineering Manager", minimum = 0),
        radarView: RadarViewOptions = RadarViewOptions(),
        companyRules: CompanyRules = CompanyRules()
    ) = JobberListInputs(jobs, applications, config, radarView, companyRules)

    @Test
    fun radarKeepsSnapshotAndFilterRulesAndAppliesCompanyRules() {
        val allowed = row("allowed", company = "Allowed")
        val blocked = row("blocked", company = "Blocked")
        val reviewed = row("reviewed", reviewed = true)
        val wrongTitle = row("wrong-title", title = "Android Developer")
        val outsideSnapshot = row("outside")
        val manual = row("manual", source = "manual", bookmarked = true)
        val jobs = listOf(allowed, blocked, reviewed, wrongTitle, outsideSnapshot, manual)
        val snapshot = RadarSnapshot(
            keysBySource = mapOf(
                "jobvision" to setOf(allowed.key, blocked.key, reviewed.key, wrongTitle.key)
            )
        )
        val rules = CompanyRules().withRule("Blocked", CompanyRule.BLACK)

        val state = buildJobberListState(
            inputs(jobs, companyRules = rules),
            snapshot,
            GeoState()
        )

        assertEquals(listOf(allowed, blocked), state.unfilteredRadar)
        assertEquals(listOf(allowed), state.radar)
        assertEquals(listOf(allowed), state.visibleRadar)
        assertEquals(listOf(manual), state.bookmarked)
        assertFalse(state.appByJobKey.containsKey(allowed.key))
    }

    @Test
    fun applicationsAreSortedByLatestUpdateAndCompaniesAreGroupedAlphabetically() {
        val zeta = row("zeta", company = "Zeta")
        val beta = row("beta", company = "Beta")
        val alpha = row("alpha", company = "Alpha")
        val alphaSecond = row("alpha-2", company = "Alpha")
        val applications = listOf(
            ApplicationRow(zeta.key, ApplicationStage.APPLIED.name, 1L, 10L),
            ApplicationRow(beta.key, ApplicationStage.APPLIED.name, 1L, 30L),
            ApplicationRow(alpha.key, ApplicationStage.APPLIED.name, 1L, 20L)
        )

        val state = buildJobberListState(
            inputs(listOf(zeta, beta, alpha, alphaSecond), applications),
            RadarSnapshot(),
            GeoState()
        )

        assertEquals(listOf(beta, alpha, zeta), state.applicationJobs)
        assertEquals(listOf("Alpha", "Beta", "Zeta"), state.companies.map { it.name })
        assertEquals(listOf(alpha, alphaSecond), state.companies.first().jobs)
        assertEquals(setOf(zeta.key, beta.key, alpha.key), state.appByJobKey.keys)
        assertTrue(state.bookmarked.isEmpty())
    }

    @Test
    fun nearestRadarOrderUsesTheConfiguredOfflineGeoResolver() {
        val near = row("near", region = "پونک")
        val far = row("far", region = "ونک")
        val geo = GeoState(
            places = listOf(
                GeoPlace("punak", "پونک", 35.71, 51.40),
                GeoPlace("vanak", "ونک", 35.90, 51.50)
            ),
            home = GeoPlace("home", "خانه", 35.70, 51.40)
        )

        val state = buildJobberListState(
            inputs(
                jobs = listOf(far, near),
                radarView = RadarViewOptions(order = RadarOrder.NEAREST)
            ),
            RadarSnapshot(),
            geo
        )

        assertEquals(listOf(near, far), state.visibleRadar)
    }
}
