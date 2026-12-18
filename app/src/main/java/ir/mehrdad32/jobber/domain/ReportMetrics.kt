package ir.mehrdad32.jobber.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

internal enum class ReportPeriod(val fa: String, val days: Int?) {
    WEEK("۷ روز", 7), MONTH("۳۰ روز", 30), QUARTER("۹۰ روز", 90), ALL("همه", null)
}

internal data class ReportJob(val key: String, val source: String, val company: String,
    val bookmarked: Boolean, val reviewed: Boolean, val detailOpens: Long, val originalClicks: Long)
internal data class ReportApplication(val key: String, val stage: String, val appliedAt: Long, val updatedAt: Long)
internal data class ReportEvent(val key: String, val stage: String, val at: Long)
internal data class ReportBucket(val first: LocalDate, val last: LocalDate, val count: Int)

internal data class OutcomeMetrics(val total: Int, val responded: Int, val interviewed: Int,
    val offered: Int, val accepted: Int, val rejected: Int, val awaiting: Int,
    val responseDays: List<Double>) {
    val averageDays: Double? get() = responseDays.takeIf { it.isNotEmpty() }?.average()
    val medianDays: Double? get() = responseDays.sorted().let { a ->
        if (a.isEmpty()) null else (a[(a.size - 1) / 2] + a[a.size / 2]) / 2
    }
}
internal data class ReportGroup(val name: String, val metrics: OutcomeMetrics)
internal data class ActivityMetrics(val cached: Int, val bookmarked: Int, val reviewed: Int,
    val openedJobs: Int, val detailOpens: Long, val originalClicks: Long)
internal data class JobReport(val outcomes: OutcomeMetrics, val stages: Map<ApplicationStage, Int>,
    val unknownStages: Int, val sources: List<ReportGroup>, val companies: List<ReportGroup>,
    val trend: List<ReportBucket>, val activity: ActivityMetrics, val start: LocalDate?, val end: LocalDate,
    val companyCount: Int)

private val interviewStages = setOf(ApplicationStage.INVITED, ApplicationStage.HR_INTERVIEW,
    ApplicationStage.TECH_INTERVIEW, ApplicationStage.MANAGEMENT_INTERVIEW)
private val responseStages = interviewStages + setOf(ApplicationStage.SCREENING,
    ApplicationStage.NEGOTIATION, ApplicationStage.OFFER, ApplicationStage.ACCEPTED, ApplicationStage.REJECTED)
private fun stage(raw: String) = ApplicationStage.entries.firstOrNull { it.name == raw }
private data class Case(val source: String, val company: String, val app: ReportApplication,
    val history: Set<ApplicationStage>, val current: ApplicationStage?, val responseDays: Double?)

private fun summarize(cases: List<Case>): OutcomeMetrics = OutcomeMetrics(
    total = cases.size,
    responded = cases.count { c -> c.history.any { it in responseStages } },
    interviewed = cases.count { c -> c.history.any { it in interviewStages } },
    offered = cases.count { c -> ApplicationStage.OFFER in c.history || ApplicationStage.ACCEPTED in c.history },
    accepted = cases.count { ApplicationStage.ACCEPTED in it.history },
    rejected = cases.count { it.current == ApplicationStage.REJECTED },
    awaiting = cases.count { c -> c.current == ApplicationStage.APPLIED && c.history.none { it in responseStages } },
    responseDays = cases.mapNotNull { it.responseDays }
)

internal fun reportPercent(n: Int, total: Int): String =
    if (total <= 0) "—" else String.format(Locale.ROOT, "%.1f%%", n * 100.0 / total)

internal fun reportDays(days: Double?): String =
    days?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "—"

internal fun buildJobReport(jobs: List<ReportJob>, applications: List<ReportApplication>,
    events: List<ReportEvent>, period: ReportPeriod, source: String, now: Long, zone: ZoneId): JobReport {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val first = period.days?.let { today.minusDays(it.toLong() - 1) }
    val startMs = first?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: Long.MIN_VALUE
    val jobMap = jobs.associateBy { it.key }
    val eventsByKey = events.groupBy { it.key }
    val cases = applications.distinctBy { it.key }.mapNotNull { app ->
        if (app.appliedAt <= 0 || app.appliedAt !in startMs..now) return@mapNotNull null
        val job = jobMap[app.key]
        val src = job?.source ?: "unknown"
        if (source != "all" && source != src) return@mapNotNull null
        val ordered = eventsByKey[app.key].orEmpty().filter { it.at in app.appliedAt..now }.sortedBy { it.at }
        val current = if (app.updatedAt in app.appliedAt..now) stage(app.stage) else null
        val history = (ordered.mapNotNull { stage(it.stage) } + listOfNotNull(current)).toSet()
        // A first-recorded application can already be in an advanced stage.
        // Only a recorded APPLIED baseline and subsequent response event establish latency.
        val baseline = ordered.any { it.stage == ApplicationStage.APPLIED.name && it.at == app.appliedAt }
        val response = if (baseline) ordered.firstOrNull { stage(it.stage) in responseStages } else null
        val days = response?.let { (it.at - app.appliedAt) / 86_400_000.0 }
        Case(src, job?.company.orEmpty(), app, history, current, days)
    }
    val stageCounts = ApplicationStage.entries.associateWith { s -> cases.count { it.current == s } }
    val groups = cases.groupBy { it.source }.map { (key, rows) -> ReportGroup(key, summarize(rows)) }
        .sortedWith(compareByDescending<ReportGroup> { it.metrics.total }.thenBy { it.name })
    val companies = cases.filter { it.company.isNotBlank() }.groupBy { companyRuleKey(it.company) }
        .map { (_, rows) -> ReportGroup(rows.first().company, summarize(rows)) }
        .sortedWith(compareByDescending<ReportGroup> { it.metrics.total }.thenBy { it.name })
    val trendStart = first ?: today.minusDays(55)
    val bucketDays = if (period == ReportPeriod.WEEK) 1L else 7L
    val dates = cases.map { Instant.ofEpochMilli(it.app.appliedAt).atZone(zone).toLocalDate() }
    val buckets = mutableListOf<ReportBucket>()
    var cursor = trendStart
    while (!cursor.isAfter(today)) {
        val end = minOf(cursor.plusDays(bucketDays - 1), today)
        buckets.add(ReportBucket(cursor, end, dates.count { it >= cursor && it <= end }))
        cursor = end.plusDays(1)
    }
    val selectedJobs = jobMap.values.filter { source == "all" || it.source == source }
    val activity = ActivityMetrics(selectedJobs.size, selectedJobs.count { it.bookmarked }, selectedJobs.count { it.reviewed },
        selectedJobs.count { it.detailOpens > 0 }, selectedJobs.sumOf { it.detailOpens }, selectedJobs.sumOf { it.originalClicks })
    return JobReport(summarize(cases), stageCounts, cases.count { it.current == null }, groups, companies,
        buckets, activity, first, today, companies.size)
}
