package ir.mehrdad32.jobber.domain

/**
 * Per-source visibility independent of the lifetime of the ViewModel.
 * Missing entry means legacy cache is visible; an empty set means a
 * successful complete scan found no matching jobs for that source.
 */
data class RadarSnapshot(
    val keysBySource: Map<String, Set<String>> = emptyMap(),
    val incompleteSources: Set<String> = emptySet()
) {
    fun includes(source: String, key: String): Boolean =
        keysBySource[source]?.contains(key) ?: true

    internal fun afterScan(source: String, outcome: SearchOutcome): RadarSnapshot {
        val fresh = outcome.jobs.filter { it.source == source }.map { it.key }.toSet()
        val complete = outcome.reports.isNotEmpty() &&
            outcome.reports.all { it.source == source && !it.partial && it.error == null }
        if (complete) return copy(
            keysBySource = keysBySource + (source to fresh),
            incompleteSources = incompleteSources - source
        )
        // A partial/failed refresh cannot prove that cached ads disappeared.
        // If no complete snapshot was ever stored, keep legacy cached rows visible.
        val old = keysBySource[source]
        return copy(
            keysBySource = if (old == null) keysBySource else keysBySource + (source to (old + fresh)),
            incompleteSources = incompleteSources + source
        )
    }
}
