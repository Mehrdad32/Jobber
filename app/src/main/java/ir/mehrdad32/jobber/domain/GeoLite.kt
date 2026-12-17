package ir.mehrdad32.jobber.domain

import kotlin.math.*

data class GeoPlace(val id: String, val name: String, val lat: Double, val lon: Double, val kind: String = "") {
    fun valid() = id.isNotBlank() && name.isNotBlank() && lat.isFinite() && lon.isFinite() &&
        lat in -90.0..90.0 && lon in -180.0..180.0
}
data class GeoAlias(val label: String, val targetId: String)
data class GeoState(
    val places: List<GeoPlace> = emptyList(),
    val home: GeoPlace? = null,
    val aliases: Map<String, GeoAlias> = emptyMap(),
    val factor: Double = 1.3,
    val greenKm: Double = 5.0,
    val yellowKm: Double = 12.0
)
enum class DistanceBand { GREEN, YELLOW, ORANGE }
data class GeoEstimate(val place: GeoPlace, val km: Double?, val manual: Boolean)

internal fun geoKey(text: String): String = normalize(text.asciiDigits()).filter(Char::isLetterOrDigit)
private fun isTehran(city: String) = geoKey(city) in setOf("تهران", "tehran", "شهرتهران", "tehrancity")
internal fun meaningfulRegion(region: String) = geoKey(region).let {
    it.isNotBlank() && it !in setOf("تهران", "tehran", "شهرتهران", "نامشخص", "unknown", "null")
}
internal fun geoMappingKey(job: Job): String =
    if (isTehran(job.city) && meaningfulRegion(job.region)) "region:tehran:" + geoKey(job.region)
    else "job:" + job.key

internal fun geoCompanyKey(job: Job): String? {
    if (job.source != "jobinja" || !isTehran(job.city) || meaningfulRegion(job.region)) return null
    val slug = job.externalId.substringBefore('/', "")
    return slug.takeIf { it.isNotBlank() }?.let { "company:jobinja:tehran:$it" }
}

internal fun geoMappingLabel(job: Job): String =
    if (isTehran(job.city) && meaningfulRegion(job.region)) job.region
    else listOf(job.company, job.title).filter(String::isNotBlank).joinToString(" · ")

internal fun straightKm(a: GeoPlace, b: GeoPlace): Double {
    val lat1 = Math.toRadians(a.lat)
    val lat2 = Math.toRadians(b.lat)
    val dLat = lat2 - lat1
    val dLon = Math.toRadians(b.lon - a.lon)
    val h = (sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)).coerceIn(0.0, 1.0)
    return 6371.0088 * 2 * asin(sqrt(h))
}
internal fun distanceBand(km: Double, green: Double, yellow: Double) = when {
    km <= green -> DistanceBand.GREEN
    km <= yellow -> DistanceBand.YELLOW
    else -> DistanceBand.ORANGE
}

/** One cache per immutable state snapshot. No network or routing graph. */
internal class GeoResolver(private val state: GeoState) {
    private val byId = state.places.associateBy { it.id }
    private val byName = state.places.groupBy { geoKey(it.name) }
    private val cache = mutableMapOf<String, GeoEstimate?>()
    private val builtInAliases = mapOf(
        geoKey("آفریقا") to geoKey("جردن"),
        geoKey("نلسون ماندلا") to geoKey("جردن"),
        geoKey("بلوار نلسون ماندلا") to geoKey("جردن"),
        geoKey("Jordan") to geoKey("جردن"),
        geoKey("Africa") to geoKey("جردن"),
        geoKey("Nelson Mandela") to geoKey("جردن"),
        geoKey("عباس آباد") to geoKey("عباس آباد (بهشتی)"),
        geoKey("بهشتی") to geoKey("عباس آباد (بهشتی)"),
        geoKey("شهید بهشتی") to geoKey("عباس آباد (بهشتی)"),
        geoKey("Abbas Abad") to geoKey("عباس آباد (بهشتی)"),
        geoKey("Beheshti") to geoKey("عباس آباد (بهشتی)"),
        geoKey("ونک") to geoKey("میدان ونک"),
        geoKey("Vanak") to geoKey("میدان ونک"),
        geoKey("Seyed Khandan") to geoKey("سید خندان"),
        geoKey("صادقیه") to geoKey("فلکه دوم صادقیه"),
        geoKey("آریاشهر") to geoKey("فلکه دوم صادقیه"),
        geoKey("هفت تیر") to geoKey("میدان هفت تیر"),
        geoKey("Haft Tir") to geoKey("میدان هفت تیر"),
        geoKey("Haft-e Tir") to geoKey("میدان هفت تیر"),
        geoKey("Amir Abad") to geoKey("امیرآباد"),
        geoKey("Saeei") to geoKey("ساعی"),
        geoKey("Saei") to geoKey("ساعی"),
        geoKey("Tavanir") to geoKey("توانیر"),
        geoKey("میدان توانیر") to geoKey("توانیر"),
        geoKey("میدان شهید عباسپور") to geoKey("توانیر"),
        geoKey("آرژانتین") to geoKey("میدان آرژانتین"),
        geoKey("فاطمی") to geoKey("میدان فاطمی(جهاد)"),
        geoKey("جهاد") to geoKey("میدان فاطمی(جهاد)"),
        geoKey("Saadat Abad") to geoKey("سعادت آباد"),
        geoKey("Punak") to geoKey("پونک"),
        geoKey("شهرک قدس") to geoKey("شهرک غرب"),
        geoKey("Shahrak Gharb") to geoKey("شهرک غرب"),
        geoKey("Mirdamad") to geoKey("میرداماد"),
        geoKey("Jannat Abad") to geoKey("جنت آباد"),
        geoKey("تهرانپارس") to geoKey("میدان فلکه یکم تهرانپارس"),
        geoKey("باغ فیض") to geoKey("میدان باغ فیض"),
        geoKey("هروی") to geoKey("میدان هروی"),
        geoKey("رسالت") to geoKey("میدان رسالت"),
        geoKey("فردوسی") to geoKey("میدان فردوسی"),
        geoKey("انقلاب") to geoKey("میدان انقلاب"),
        geoKey("آزادی") to geoKey("میدان آزادی"),
        geoKey("ولیعصر") to geoKey("میدان ولیعصر"),
        geoKey("ولی عصر") to geoKey("میدان ولیعصر")
    )

    fun resolve(job: Job): GeoEstimate? {
        val key = geoMappingKey(job)
        if (cache.containsKey(key)) return cache[key]
        val alias = (state.aliases[key] ?: geoCompanyKey(job)?.let { state.aliases[it] })?.let { byId[it.targetId] }
        val point = alias ?: auto(job)
        val result = point?.let {
            GeoEstimate(it, state.home?.let { home -> straightKm(home, it) * state.factor }, alias != null)
        }
        cache[key] = result
        return result
    }

    private fun auto(job: Job): GeoPlace? {
        if (!isTehran(job.city) || !meaningfulRegion(job.region)) return null
        fun exact(s: String): List<GeoPlace> {
            val key = geoKey(s)
            val direct = byName[key].orEmpty()
            if (direct.isNotEmpty()) return direct
            return byName[builtInAliases[key]].orEmpty()
        }
        val full = exact(job.region)
        if (full.isNotEmpty()) return full.singleOrNull()
        val candidates = job.region.split('،', ',', ';', '؛', '/', '|', '(', ')')
            .filter(::meaningfulRegion).flatMap(::exact).distinctBy { it.id }
        return candidates.singleOrNull()
    }
}
