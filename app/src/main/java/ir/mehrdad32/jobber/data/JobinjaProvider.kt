package ir.mehrdad32.jobber.data

import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Public server-rendered listing, no WebView or account. */
class JobinjaProvider : JobProvider {
    override val source = "jobinja"
    override val pageSize = 20
    private val client = OkHttpClient.Builder().addInterceptor(NetworkDiagnostics.interceptor(source)).connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()

    private fun get(initial: HttpUrl): Document {
        var url = initial
        repeat(4) {
            require(url.scheme == "https" && url.host in setOf("jobinja.ir", "www.jobinja.ir")) { "Jobinja redirect refused: ${url.host}" }
            val request = Request.Builder().url(url)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("User-Agent", "Jobber/0.5.2 (Android; public job listings)")
                .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
                .header("Referer", "https://jobinja.ir/").build()
            var redirect: HttpUrl? = null
            client.newCall(request).execute().use { res ->
                if (res.code in listOf(301, 302, 303, 307, 308)) {
                    redirect = res.header("Location")?.let { url.resolve(it) } ?: error("Missing redirect")
                } else {
                    if (!res.isSuccessful) throw IOException("Jobinja HTTP ${res.code} · ${url.encodedPath.take(100)}")
                    val body = res.body ?: error("Empty Jobinja response")
                    val source = body.source()
                    if (source.request(5_000_001L)) error("Jobinja response too large")
                    return Jsoup.parse(source.readString(body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8), url.toString())
                }
            }
            url = redirect ?: error("Invalid Jobinja response")
            if (initial.queryParameter("page") != null && url.queryParameter("page") == null)
                url = url.newBuilder().addQueryParameter("page", initial.queryParameter("page")).build()
        }
        error("Too many Jobinja redirects")
    }

    override suspend fun search(keyword: String, city: String, page: Int, pageSize: Int): JobPage =
        withContext(Dispatchers.IO) {
            val builder = "https://jobinja.ir/jobs".toHttpUrl().newBuilder()
            if (keyword.isNotBlank()) builder.addQueryParameter("filters[keywords][]", keyword)
            if (city == "tehran") builder.addQueryParameter("filters[locations][]", "تهران")
            builder.addQueryParameter("sort_by", "published_at_desc")
            if (page > 1) builder.addQueryParameter("page", page.toString())
            parseJobinja(get(builder.build()))
        }


    override suspend fun details(externalId: String): JobDetails = withContext(Dispatchers.IO) {
        require(externalId.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]*/[A-Za-z0-9]{3,12}")))
        val (company, token) = externalId.split('/')
        val doc = get("https://jobinja.ir/companies/$company/jobs/$token".toHttpUrl())
        parseJobinjaDetails(doc)
    }
}

internal fun parseJobinjaDetails(doc: Document): JobDetails {
    val jobPosting = doc.select("script[type=application/ld+json]").mapNotNull { tag ->
        runCatching { JSONObject(tag.data()) }.getOrNull()
    }.firstOrNull { it.optString("@type") == "JobPosting" }
    val organization = jobPosting?.optJSONObject("hiringOrganization")

    val fields = linkedMapOf<String, String>()
    fun add(label: String, value: String?) {
        val clean = value.orEmpty().replace(Regex("\\s+"), " ").trim()
        if (label.isNotBlank() && clean.isNotBlank()) fields.putIfAbsent(label, clean)
    }

    // Both the primary facts and the requirements list use c-infoBox items.
    doc.select("ul.c-infoBox li.c-infoBox__item").forEach { row ->
        val label = row.selectFirst(".c-infoBox__itemTitle")?.text().orEmpty().trim()
        val value = row.selectFirst(".tags")?.let { tags ->
            val values = tags.children().map { it.text().trim() }.filter { it.isNotBlank() }
            if (values.isEmpty()) tags.text() else values.joinToString("، ")
        } ?: row.text().removePrefix(label)
        add(label, value)
    }

    // Company details live in the page header, outside the job's c-infoBox.
    val companyHeader = doc.selectFirst(".c-companyHeader__info")
    val companyName = companyHeader?.selectFirst(".c-companyHeader__name")?.text().orEmpty()
        .ifBlank { organization?.optString("name").orEmpty() }
    var companyWebsite = ""
    var companyIndustry = ""

    doc.select(".c-companyHeader__metaItem").forEach { item ->
        val text = item.text().replace(Regex("\\s+"), " ").trim()
        val founded = Regex("""^ت[اأ]سیس\s+در\s*(.+)$""").find(text)?.groupValues?.getOrNull(1)
        if (!founded.isNullOrBlank()) add("سال تأسیس شرکت", founded)
        if (text.contains("نفر")) add("اندازه شرکت", text)

        val link = item.selectFirst("a[href]") ?: return@forEach
        val href = link.absUrl("href").ifBlank { link.attr("href") }.trim()
        if (href.contains("/company/list/", ignoreCase = true)) {
            companyIndustry = link.text().trim()
        } else if (href.startsWith("https://", true) || href.startsWith("http://", true)) {
            companyWebsite = href
        }
    }

    add("صنعت شرکت", companyIndustry)
    add("وب‌سایت شرکت", companyWebsite.ifBlank { organization?.optString("sameAs").orEmpty() })
    doc.selectFirst(".c-companyHeader__navigatorOpenJobs")?.text()?.let {
        add("فرصت‌های شغلی فعال", it)
    }

    // Structured metadata is a fallback when a visible field is absent.
    if ("نوع همکاری" !in fields) {
        val employment = when (jobPosting?.optString("employmentType").orEmpty().uppercase()) {
            "FULL_TIME" -> "تمام وقت"
            "PART_TIME" -> "پاره‌وقت"
            "CONTRACTOR" -> "قراردادی"
            "TEMPORARY" -> "موقت"
            "INTERN" -> "کارآموزی"
            else -> ""
        }
        add("نوع همکاری", employment)
    }

    val descriptionHtml = jobPosting?.optString("description").orEmpty()
        .ifBlank { doc.selectFirst(".s-jobDesc")?.html().orEmpty() }
    val companyDescription = organization?.optString("description").orEmpty()
    return JobDetails(
        description = plainHtml(descriptionHtml),
        fields = fields.toList(),
        companyName = companyName,
        companyDescription = plainHtml(companyDescription)
    )
}

private val jobPath = Regex("/companies/([A-Za-z0-9][A-Za-z0-9_.-]*)/jobs/([A-Za-z0-9]{3,12})(?![A-Za-z0-9])")

internal fun parseJobinja(doc: Document): JobPage {
    val countText = doc.selectFirst(".c-jobSearchState__numberOfResultsEcho")?.text()?.asciiDigits().orEmpty()
    val total = Regex("[0-9][0-9,٬]*").find(countText)?.value
        ?.replace(",", "")?.replace("٬", "")?.toIntOrNull()
    val cards = doc.select("li.c-jobListView__item, div.c-jobListView__item")
    var skipped = 0
    val jobs = cards.mapNotNull { card ->
        val link = card.selectFirst("a.c-jobListView__titleLink[href]")
            ?: card.select("a[href]").firstOrNull { jobPath.containsMatchIn(it.attr("href")) && it.text().isNotBlank() }
        if (link == null) { skipped++; return@mapNotNull null }
        val match = jobPath.find(link.attr("href"))
        if (match == null || link.text().isBlank()) { skipped++; return@mapNotNull null }
        val companySlug = match.groupValues[1]
        val token = match.groupValues[2]
        val meta = card.select(".c-jobListView__metaItem")
        fun metaValue(icon: String, fallback: Int): String =
            (meta.firstOrNull { it.selectFirst(".c-icon--$icon") != null } ?: meta.getOrNull(fallback))
                ?.text().orEmpty().replace("(برای مشاهده حقوق وارد شوید)", "").replace("برای مشاهده حقوق وارد شوید", "").trim()
        val location = metaValue("place", 1)
        val parts = location.split("،", ",", " - ", " – ", " | ").map(String::trim).filter(String::isNotBlank)
        fun tehran(s: String) = normalize(s) in setOf("تهران", "tehran", "شهر تهران", "استان تهران")
        val city = if (parts.any(::tehran)) "تهران" else parts.firstOrNull().orEmpty()
        val region = parts.filterNot { normalize(it) == normalize(city) || tehran(it) || normalize(it) in setOf("دورکاری", "remote", "تمام وقت", "پاره وقت") }.distinct().joinToString("، ")
        val title = link.text()
        val posted = card.selectFirst(".c-jobListView__passedDays")?.text().orEmpty().trim('(', ')', ' ')
        val expired = title.contains("منقضی شده") || posted.contains("منقضی شده")
        Job(source = "jobinja", externalId = "$companySlug/$token",
            title = title.removeSuffix("(منقضی شده)").removePrefix("استخدام ").trim(),
            company = metaValue("construction", 0), city = city,
            region = region,
            posted = posted, expired = expired, url = "https://jobinja.ir/companies/$companySlug/jobs/$token",
            remote = location.contains("دورکاری") || metaValue("resume", 2).contains("دورکاری"),
            workType = metaValue("resume", 2))
    }
    val emptyMarker = doc.selectFirst(".c-jobSearchState__numberOfResultsEcho") != null && total == 0
    require(jobs.isNotEmpty() || (cards.isEmpty() && emptyMarker)) {
        "Jobinja: no readable listing; cards=${cards.size}, count=${total ?: "unknown"}, title=${doc.title().take(80)}"
    }
    val warning = if (skipped > 0) "Jobinja: $skipped unreadable cards of ${cards.size}" else null
    return JobPage(jobs.distinctBy { it.key }, total, warning)
}
