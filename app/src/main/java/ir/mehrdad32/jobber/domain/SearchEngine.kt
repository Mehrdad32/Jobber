package ir.mehrdad32.jobber.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

data class SearchReport(val keyword: String, val fetched: Int, val total: Int?, val error: String?, val partial: Boolean, val source: String = "jobvision",
    val matched: Int = 0, val rejected: Map<String, Int> = emptyMap())
data class SearchOutcome(val jobs: List<Job>, val reports: List<SearchReport>) {
    val partial get() = reports.any { it.partial || it.error != null }
    val failed get() = reports.isNotEmpty() && reports.all { it.error != null && it.fetched == 0 }
}

class SearchEngine(private val provider: JobProvider) {
    suspend fun scan(config: SearchConfig, progress: (Int, Int, String) -> Unit): SearchOutcome {
        val terms = if (provider.usesServerKeywordSearch) config.keywords().ifEmpty { listOf("") } else listOf("")
        val results = linkedMapOf<String, Job>()
        val reports = mutableListOf<SearchReport>()
        for ((i, term) in terms.withIndex()) {
            progress(i + 1, terms.size, term)
            var fetched = 0
            var total: Int? = null
            var error: String? = null
            var completed = false
            val warnings = linkedSetOf<String>()
            val matched = mutableSetOf<String>()
            val rejected = linkedMapOf<String, Int>()
            val seen = mutableSetOf<String>()
            try {
                for (page in 1..config.pages.coerceIn(1, 5)) {
                    val response = provider.search(term, config.city, page, provider.pageSize)
                    total = response.total
                    response.warning?.let { warnings.add(it) }
                    val rows = if (provider.usesServerKeywordSearch) response.jobs else response.jobs.filter { seen.add(it.key) }
                    fetched += rows.size
                    rows.forEach { job ->
                        val reason = JobFilter.rejection(job, config)
                        if (reason == null) {
                            matched.add(job.key)
                            results[job.key] = job
                        } else rejected[reason] = (rejected[reason] ?: 0) + 1
                    }
                    if (total?.let { fetched >= it } == true || (total == null && response.jobs.size < provider.pageSize)) {
                        completed = true
                        break
                    }
                    if (response.jobs.isEmpty()) break
                    if (!provider.usesServerKeywordSearch && rows.isEmpty()) {
                        warnings.add("Repeated page: no new job IDs")
                        break
                    }
                    delay(200)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                error = (e.message ?: e.javaClass.simpleName).take(200)
            }
            val reportError = (listOfNotNull(error) + warnings).joinToString(" · ").take(300).ifBlank { null }
            reports += SearchReport(term, fetched, total, reportError, !completed || reportError != null, provider.source, matched.size, rejected.toMap())
            if (error?.contains("HTTP 429") == true || error?.contains("HTTP 403") == true) {
                terms.drop(i + 1).forEach { reports += SearchReport(it, 0, null, "Skipped after upstream block", true, provider.source) }
                break
            }
            delay(180)
        }
        return SearchOutcome(results.values.toList(), reports)
    }
}
