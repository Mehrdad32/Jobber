package ir.mehrdad32.jobber.data

import ir.mehrdad32.jobber.domain.*
import java.time.ZoneId

internal fun jobReport(jobs: List<JobRow>, applications: List<ApplicationRow>, events: List<EventRow>,
    period: ReportPeriod, source: String, now: Long): JobReport =
    buildJobReport(jobs.map { ReportJob(it.key, it.source, it.company, it.bookmarked, it.reviewed,
        it.detailOpenCount, it.originalClickCount) },
        applications.map { ReportApplication(it.jobKey, it.stage, it.appliedAt, it.updatedAt) },
        events.map { ReportEvent(it.jobKey, it.stage, it.at) }, period, source, now, ZoneId.systemDefault())
