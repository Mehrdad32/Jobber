package ir.mehrdad32.jobber.data

import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.json.JSONArray
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Independent client for the publicly accessible Next.js page data of Quera Magnet. */
class QueraProvider : JobProvider {
    override val source = "quera"
    override val pageSize = 15
    override val usesServerKeywordSearch = false
    private val host = "https://quera.org".toHttpUrl()
    private val client = OkHttpClient.Builder().addInterceptor(NetworkDiagnostics.interceptor(source))
        .connectTimeout(12, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).build()
    private val lock = Mutex()
    private var buildId: String? = null

    private class HttpFailure(val status: Int) : IOException("Quera HTTP $status")

    private fun get(url: HttpUrl, json: Boolean): String {
        var current = url
        repeat(4) {
            require(current.host == host.host && current.scheme == "https") { "Quera redirect refused" }
            val request = Request.Builder().url(current)
                .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
                .header("User-Agent", "Jobber/0.7.0 (Android; public job listings)")
                .header("Accept", if (json) "application/json, */*" else "text/html")
            if (json) request.header("x-nextjs-data", "1").header("Referer", "https://quera.org/magnet/jobs")
            var next: HttpUrl? = null
            client.newCall(request.build()).execute().use { response ->
                if (response.code in listOf(301, 302, 303, 307, 308)) {
                    next = response.header("Location")?.let { current.resolve(it) }
                    require(next != null) { "Quera redirect missing location" }
                } else {
                    if (!response.isSuccessful) throw HttpFailure(response.code)
                    val body = response.body ?: error("Quera empty response")
                    val stream = body.source()
                    require(!stream.request(5_000_001L)) { "Quera response exceeds 5 MB" }
                    return stream.readString(body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8)
                }
            }
            current = next ?: error("Quera invalid redirect")
        }
        error("Quera too many redirects")
    }

    private fun discoverBuild(): String {
        val html = get(host.newBuilder().addPathSegment("contest").build(), false)
        val script = Jsoup.parse(html).selectFirst("script#__NEXT_DATA__")?.data().orEmpty()
        val id = runCatching { JSONObject(script).optString("buildId") }.getOrDefault("")
        require(id.matches(Regex("[A-Za-z0-9_-]{1,128}"))) { "Quera: Next.js build ID missing" }
        return id
    }

    private suspend fun pageData(path: List<String>, query: Map<String, String>): JSONObject =
        withContext(Dispatchers.IO) {
            lock.withLock {
                repeat(2) { attempt ->
                    val id = buildId ?: discoverBuild().also { buildId = it }
                    val url = host.newBuilder().addPathSegments("_next/data")
                        .addPathSegment(id).addPathSegments("fa/magnet")
                    path.dropLast(1).forEach { url.addPathSegment(it) }
                    url.addPathSegment(path.last() + ".json")
                    query.forEach { (k, v) -> url.addQueryParameter(k, v) }
                    try {
                        val payload = JSONObject(get(url.build(), true))
                        return@withLock payload.optJSONObject("pageProps")
                            ?: error("Quera: response has no pageProps")
                    } catch (e: HttpFailure) {
                        if (e.status != 404 || attempt != 0) throw e
                        buildId = null
                    }
                }
                error("Quera: data route unavailable")
            }
        }

    override suspend fun search(keyword: String, city: String, page: Int, pageSize: Int): JobPage {
        val query = linkedMapOf("order" to "new")
        if (keyword.isNotBlank()) query["search"] = keyword
        // Public Magnet filter value for Tehran.
        if (city == "tehran") query["city"] = "118"
        if (page > 1) query["page"] = page.toString()
        return parseQueraJobs(pageData(listOf("jobs"), query))
    }

    override suspend fun details(externalId: String): JobDetails {
        require(externalId.matches(Regex("[A-Za-z0-9_-]{1,80}")))
        val props = pageData(listOf("jobs", externalId), mapOf("pk" to externalId))
        val job = props.optJSONObject("job") ?: error("Quera: missing detail")
        require(job.optString("pk") == externalId) { "Quera: unexpected job ID" }
        return parseQueraDetail(job)
    }
}

private fun JSONObject.string(key: String): String =
    if (isNull(key)) "" else optString(key).trim()

/** Full Toman amounts only; compact/ambiguous labels remain unknown. */
internal fun queraSalary(raw: String): Pair<Long?, Long?> {
    val s = raw.asciiDigits().replace(",", "").replace("٬", "").trim()
    val values = Regex("[0-9]+").findAll(s).mapNotNull { it.value.toLongOrNull() }.toList()
    if (values.size !in 1..2 || values.any { it < 1_000_000L }) return null to null
    if (s.contains("میلیون") || s.contains("ریال") || s.contains("دلار")) return null to null
    val lower = values.first() / 1_000_000L
    val upper = values.getOrNull(1)?.let { (it + 999_999L) / 1_000_000L }
    if (upper != null && upper < lower) return null to null
    return if (upper == null && (s.contains("تا ") || s.contains("کمتر"))) null to ((values.first() + 999_999L) / 1_000_000L)
    else lower to upper
}

internal fun parseQueraJobs(props: JSONObject): JobPage {
    val block = props.optJSONObject("jobs") ?: error("Quera: missing jobs block")
    val edges = block.optJSONArray("edges") ?: error("Quera: missing jobs edges")
    val total = block.optInt("totalCount", -1).takeIf { it >= 0 }
    var skipped = 0
    val results = mutableListOf<Job>()
    for (i in 0 until edges.length()) {
        val node = edges.optJSONObject(i)?.optJSONObject("node")
        val id = node?.string("pk").orEmpty()
        val title = node?.string("title").orEmpty()
        if (node == null || !id.matches(Regex("[A-Za-z0-9_-]{1,80}")) || title.isBlank()) {
            skipped++; continue
        }
        val (min, max) = queraSalary(node.string("salary"))
        results.add(Job(source = "quera", externalId = id, title = title,
            company = node.optJSONObject("company")?.string("name").orEmpty(),
            city = node.optJSONObject("city")?.string("name").orEmpty(),
            salaryMin = min, salaryMax = max,
            posted = node.string("publish_time").take(10),
            expired = node.has("open") && !node.isNull("open") && !node.optBoolean("open", true),
            url = "https://quera.org/magnet/jobs/$id", remote = node.optBoolean("offers_remote", false),
            workType = node.string("collaboration_type")))
    }
    require(edges.length() == 0 || results.isNotEmpty()) { "Quera: no readable job nodes" }
    require(results.isNotEmpty() || total == 0 || (total != null && total > 0)) { "Quera: ambiguous empty response" }
    val warning = when {
        skipped > 0 -> "Quera: $skipped unreadable jobs"
        results.isEmpty() && total != 0 -> "Quera: empty page with nonzero count"
        else -> null
    }
    return JobPage(results.distinctBy { it.key }, total, warning)
}

private fun arrayLabels(a: JSONArray?): String =
    if (a == null) "" else (0 until a.length()).mapNotNull { i ->
        a.optString(i).takeIf { it.isNotBlank() && it != "null" }
    }.joinToString("، ")

internal fun parseQueraDetail(job: JSONObject): JobDetails {
    val company = job.optJSONObject("company")
    val schema = runCatching { JSONObject(job.string("schema")) }.getOrNull()
    val fields = mutableListOf<Pair<String, String>>()
    fun field(label: String, value: String) {
        if (value.isNotBlank()) fields.add(label to value)
    }
    field("اندازه شرکت", company?.string("size").orEmpty())
    field("نوع همکاری", job.string("collaboration_type"))
    field("سطح شغلی", job.string("level"))
    field("وب‌سایت شرکت", company?.string("website").orEmpty())
    field("آدرس شرکت", company?.string("address").orEmpty())
    field("حقوق", job.string("salary").let { if (queraSalary(it) != (null to null)) "$it تومان" else it })
    field("مهلت آگهی", schema?.string("validThrough").orEmpty())
    field("مزایا", arrayLabels(schema?.optJSONArray("jobBenefits")))
    field("مهارت‌ها", arrayLabels(schema?.optJSONArray("skills")))
    if (job.has("open") && !job.optBoolean("open", true)) field("وضعیت آگهی", "منقضی")
    return JobDetails(description = plainHtml(job.string("description")),
        requirements = plainHtml(job.string("requirements")), fields = fields)
}
