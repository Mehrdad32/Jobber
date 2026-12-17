package ir.mehrdad32.jobber.data

import ir.mehrdad32.jobber.domain.*

/** Display-only selection. Never changes the provider query or the cached rows. */
internal fun List<JobRow>.applyRadarView(
    options: RadarViewOptions,
    appliedKeys: Set<String>,
    homeConfigured: Boolean,
    distance: (JobRow) -> Double?
): List<JobRow> {
    val distances = mutableMapOf<String, Double?>()
    fun km(row: JobRow): Double? {
        if (!homeConfigured) return null
        if (!distances.containsKey(row.key)) distances[row.key] = distance(row)
        return distances[row.key]
    }
    val cap = options.maxDistanceKm.takeIf { homeConfigured }
    val filtered = filter { row ->
        (!options.newOnly || (row.newPending && !row.reviewed)) &&
            (!options.unopenedOnly || (row.detailOpenCount == 0L && row.originalClickCount == 0L && !row.reviewed)) &&
            (!options.notAppliedOnly || row.key !in appliedKeys) &&
            (cap == null || km(row)?.let { it <= cap } ?: options.includeUnknownDistance)
    }
    // Stable ordering retains the original list order on ties.
    return when (options.order) {
        RadarOrder.DEFAULT -> filtered
        RadarOrder.NEAREST -> filtered.sortedBy { km(it) ?: Double.POSITIVE_INFINITY }
        RadarOrder.NEW_FIRST -> filtered.sortedByDescending { it.newPending && !it.reviewed }
        RadarOrder.DISCOVERED -> filtered.sortedByDescending { it.firstDiscoveredAt }
        RadarOrder.SALARY -> filtered.sortedByDescending {
            it.salaryMax?.takeIf { n -> n > 0 } ?: it.salaryMin?.takeIf { n -> n > 0 } ?: Long.MIN_VALUE
        }
    }
}
