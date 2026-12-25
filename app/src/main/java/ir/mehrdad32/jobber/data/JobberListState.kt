package ir.mehrdad32.jobber.data

import ir.mehrdad32.jobber.domain.*

internal data class CompanyJobs(
    val name: String,
    val jobs: List<JobRow>
)

internal data class JobberListInputs(
    val jobs: List<JobRow>,
    val applications: List<ApplicationRow>,
    val config: SearchConfig,
    val radarView: RadarViewOptions,
    val companyRules: CompanyRules
)

internal data class JobberListState(
    val appByJobKey: Map<String, ApplicationRow> = emptyMap(),
    val unfilteredRadar: List<JobRow> = emptyList(),
    val radar: List<JobRow> = emptyList(),
    val visibleRadar: List<JobRow> = emptyList(),
    val bookmarked: List<JobRow> = emptyList(),
    val applicationJobs: List<JobRow> = emptyList(),
    val companies: List<CompanyJobs> = emptyList()
)

/**
 * Builds the list-facing UI state without Compose dependencies.
 * The ViewModel runs this transformation on Dispatchers.Default.
 */
internal fun buildJobberListState(
    inputs: JobberListInputs,
    snapshot: RadarSnapshot,
    geo: GeoState
): JobberListState {
    val appMap = inputs.applications.associateBy { it.jobKey }
    val unfilteredRadar = inputs.jobs.filter { row ->
        row.source != "manual" &&
            snapshot.includes(row.source, row.key) &&
            (!inputs.config.hideSeen || !row.reviewed) &&
            JobFilter.matches(row.job(), inputs.config)
    }
    val radar = unfilteredRadar.filter { inputs.companyRules.allows(it.company) }
    val resolver = GeoResolver(geo)
    val visibleRadar = radar.applyRadarView(
        options = inputs.radarView,
        appliedKeys = appMap.keys,
        homeConfigured = geo.home != null
    ) { row -> resolver.resolve(row.job())?.km }

    val bookmarked = inputs.jobs.filter { it.bookmarked }
    val applicationJobs = inputs.jobs
        .filter { it.key in appMap }
        .sortedByDescending { appMap[it.key]?.updatedAt }
    val companies = inputs.jobs
        .filter { it.company.isNotBlank() }
        .groupBy { it.company }
        .toSortedMap()
        .map { (name, rows) -> CompanyJobs(name, rows) }

    return JobberListState(
        appByJobKey = appMap,
        unfilteredRadar = unfilteredRadar,
        radar = radar,
        visibleRadar = visibleRadar,
        bookmarked = bookmarked,
        applicationJobs = applicationJobs,
        companies = companies
    )
}
