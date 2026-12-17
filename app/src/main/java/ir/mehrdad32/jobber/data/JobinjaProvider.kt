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
    private val client = OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()

    private fun get(initial: HttpUrl): Document {
        var url = initial
        repeat(4) {
            require(url.scheme == "https" && url.host == "jobinja.ir") { "Unexpected Jobinja redirect" }
            val request = Request.Builder().url(url)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
                .header("Referer", "https://jobinja.ir/").build()
            var redirect: HttpUrl? = null
            client.newCall(request).execute().use { res ->
                if (res.code in listOf(301, 302, 307, 308)) {
                    redirect = res.header("Location")?.let { url.resolve(it) } ?: error("Missing redirect")
                } else {
                    if (!res.isSuccessful) throw IOException("Jobinja HTTP ${res.code}")
                    val body = res.body ?: error("Empty Jobinja response")
                    val source = body.source()
                    if (source.request(5_000_001L)) error("Jobinja response too large")
                    return Jsoup.parse(source.readUtf8(), url.toString())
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
        val ld = doc.select("script[type=application/ld+json]").mapNotNull { tag ->
            runCatching { JSONObject(tag.data()) }.getOrNull()
        }.firstOrNull { it.optString("@type") == "JobPosting" || it.has("description") }
        val fields = doc.select("ul.c-infoBox li.c-infoBox__item").mapNotNull { row ->
            val label = row.selectFirst(".c-infoBox__itemTitle")?.text().orEmpty()
            val value = row.text().removePrefix(label).trim()
            if (label.isBlank() || value.isBlank()) null else label to value
        }.toMutableList()
        if (doc.text().contains("این آگهی منقضی شده است")) fields.add("وضعیت آگهی" to "منقضی")
        val description = ld?.optString("description").orEmpty()
        require(ld != null || fields.isNotEmpty()) { "Unrecognized Jobinja detail page" }
        JobDetails(description = plainHtml(description), fields = fields)
    }
}

private val jobPath = Regex("/companies/([A-Za-z0-9][A-Za-z0-9_.-]*)/jobs/([A-Za-z0-9]{3,12})(?:/|$|[?#])")

internal fun parseJobinja(doc: Document): JobPage {
    val countText = doc.selectFirst(".c-jobSearchState__numberOfResultsEcho")?.text()?.asciiDigits().orEmpty()
    val total = Regex("[0-9][0-9,٬]*").find(countText)?.value
        ?.replace(",", "")?.replace("٬", "")?.toIntOrNull()
    val cards = doc.select("li.c-jobListView__item")
    val jobs = cards.mapNotNull { card ->
        val link = card.selectFirst("a.c-jobListView__titleLink") ?: return@mapNotNull null
        val match = jobPath.find(link.attr("href")) ?: return@mapNotNull null
        val companySlug = match.groupValues[1]
        val token = match.groupValues[2]
        val meta = card.select(".c-jobListView__metaItem")
        fun metaValue(icon: String, fallback: Int): String =
            (meta.firstOrNull { it.selectFirst("i.c-icon--$icon") != null } ?: meta.getOrNull(fallback))
                ?.text().orEmpty()
        val location = metaValue("place", 1)
        val parts = location.split("،", ",").map(String::trim).filter(String::isNotBlank)
        val city = parts.firstOrNull { normalize(it) in setOf("تهران", "tehran") } ?: parts.firstOrNull().orEmpty()
        val title = link.text()
        val posted = card.selectFirst(".c-jobListView__passedDays")?.text().orEmpty().trim('(', ')', ' ')
        val expired = title.contains("منقضی شده") || posted.contains("منقضی شده")
        Job(source = "jobinja", externalId = "$companySlug/$token",
            title = title.removeSuffix("(منقضی شده)").removePrefix("استخدام ").trim(),
            company = metaValue("construction", 0), city = city,
            region = parts.filter { it != city }.joinToString("، "),
            posted = posted, expired = expired, url = "https://jobinja.ir/companies/$companySlug/jobs/$token",
            remote = location.contains("دورکاری") || metaValue("resume", 2).contains("دورکاری"),
            workType = meta.firstOrNull { it.selectFirst("i.c-icon--resume") != null }?.text().orEmpty())
    }
    require(cards.isEmpty() || jobs.size == cards.size) { "Jobinja listing markup changed" }
    require(jobs.isNotEmpty() || total == 0) { "Jobinja returned no recognizable listing (count=${total ?: "unknown"})" }
    return JobPage(jobs, total)
}
