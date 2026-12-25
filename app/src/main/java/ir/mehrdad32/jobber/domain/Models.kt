package ir.mehrdad32.jobber.domain

import java.text.Normalizer
import java.util.Locale

data class Job(
    val source: String, val externalId: String, val title: String, val company: String,
    val city: String = "", val region: String = "", val salaryMin: Long? = null,
    val salaryMax: Long? = null, val posted: String = "", val daysLeft: Int? = null,
    val expired: Boolean = false, val url: String, val remote: Boolean = false,
    val workType: String = ""
) {
    val key: String get() = "$source:$externalId"
}

data class SearchConfig(
    val terms: String = DEFAULT_TERMS,
    val exclude: String = "",
    val city: String = "tehran",
    val minimum: Long = 150,
    val pages: Int = 2,
    val hideSeen: Boolean = true,
    val jalali: Boolean = true,
    val jobVisionEnabled: Boolean = true,
    val iranTalentEnabled: Boolean = true,
    val jobinjaEnabled: Boolean = true,
    val salaryPreferred: Long = 150,
    val salaryHigh: Long = 200,
    val companySmall: Int = 10,
    val companyMedium: Int = 50,
    val queraEnabled: Boolean = false
) {
    fun keywords() = terms.lines().map(String::trim).filter(String::isNotBlank).distinct()
    companion object {
        val DEFAULT_TERMS = listOf("CTO", "CTPO", "Engineering Manager", "Head of Engineering",
            "Head of Technology", "Head of Development", "Director of Engineering", "VP Engineering",
            "Software Development Manager", "مدیر توسعه نرم افزار", "مدیر فنی", "مدیر فناوری",
            "مدیر مهندسی", "معاون فناوری", "Technical Lead", "Tech Lead").joinToString("\n")
    }
}

data class JobPage(val jobs: List<Job>, val total: Int?, val warning: String? = null)
interface JobProvider {
    val source: String
    val pageSize: Int get() = 30
    /** Low-volume providers may fetch once per city and apply configured keywords locally. */
    val usesServerKeywordSearch: Boolean get() = true
    suspend fun search(keyword: String, city: String, page: Int, pageSize: Int): JobPage
    suspend fun details(externalId: String): JobDetails = error("جزئیات آنلاین در این منبع پشتیبانی نمی‌شود")
}

data class JobDetails(
    val description: String = "",
    val requirements: String = "",
    val fields: List<Pair<String, String>> = emptyList(),
    val companyName: String = "",
    val companyDescription: String = ""
)

fun sourceLabel(source: String) = when(source) {
    "jobvision" -> "جاب‌ویژن"
    "irantalent" -> "ایران‌تلنت"
    "jobinja" -> "جابینجا"
    "quera" -> "کوئرا"
    else -> "دستی"
}

enum class ApplicationStage(val fa: String) {
    APPLIED("رزومه ارسال شد"), SCREENING("ارزیابی اولیه"), INVITED("دعوت به مصاحبه"),
    HR_INTERVIEW("مصاحبه منابع انسانی"), TECH_INTERVIEW("مصاحبه فنی"),
    MANAGEMENT_INTERVIEW("مصاحبه مدیریتی"), NEGOTIATION("مذاکره حقوق"),
    OFFER("دریافت پیشنهاد"), ACCEPTED("پذیرش نهایی"), REJECTED("رد شده"),
    WITHDRAWN("انصراف"), NO_RESPONSE("بدون پاسخ"), ARCHIVED("بایگانی")
}

fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
    .replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک')
    .replace(Regex("[\\u200c\\u200d\\u200e\\u200f]"), " ")
    .replace(Regex("\\s+"), " ").trim().lowercase(Locale.ROOT)

object JobFilter {
    fun matches(job: Job, config: SearchConfig): Boolean = rejection(job, config) == null

    internal fun rejection(job: Job, config: SearchConfig): String? {
        if (job.expired || (job.daysLeft ?: 0) < 0) return "منقضی"
        if (job.source == "jobvision" && !config.jobVisionEnabled || job.source == "irantalent" && !config.iranTalentEnabled || job.source == "jobinja" && !config.jobinjaEnabled || job.source == "quera" && !config.queraEnabled) return "منبع غیرفعال"
        if (job.salaryMax != null && job.salaryMax < config.minimum) return "حقوق"
        if (config.city == "tehran" && job.city.isNotBlank() &&
            normalize(job.city) !in setOf("تهران", "tehran")) return "شهر"
        val title = normalize(job.title)
        val includes = config.keywords().map(::normalize)
        if (includes.isNotEmpty() && includes.none { term -> titleContains(title, term) }) return "عنوان"
        if (config.exclude.lines().map(::normalize).filter(String::isNotBlank)
            .any { titleContains(title, it) }) return "عبارت ممنوع"
        return null
    }
    private fun titleContains(title: String, term: String): Boolean {
        if (term.isBlank()) return false
        if (term.all { it in 'a'..'z' || it.isDigit() } && term.length <= 4) {
            return Regex("(?<![a-z0-9])" + Regex.escape(term) + "(?![a-z0-9])").containsMatchIn(title)
        }
        return title.contains(term)
    }
}
