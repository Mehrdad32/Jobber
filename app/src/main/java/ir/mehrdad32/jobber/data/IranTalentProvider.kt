package ir.mehrdad32.jobber.data

import org.jsoup.Jsoup
import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal fun plainHtml(value: String): String {
    val body = Jsoup.parseBodyFragment(value).body()
    val output = StringBuilder()
    val blockTags = setOf("address", "article", "blockquote", "div", "h1", "h2", "h3",
        "h4", "h5", "h6", "li", "ol", "p", "section", "ul")

    fun appendNode(node: org.jsoup.nodes.Node) {
        when (node) {
            is org.jsoup.nodes.TextNode -> output.append(node.wholeText())
            is org.jsoup.nodes.Element -> {
                val tag = node.normalName()
                if (tag == "br") {
                    output.append('\n')
                    return
                }
                val isBlock = tag in blockTags
                if (isBlock && output.isNotEmpty() && output.last() != '\n') output.append('\n')
                if (tag == "li") output.append("• ")
                node.childNodes().forEach(::appendNode)
                if (isBlock && (output.isEmpty() || output.last() != '\n')) output.append('\n')
            }
        }
    }

    body.childNodes().forEach(::appendNode)
    return output.toString()
        .replace('\u00A0', ' ')
        .replace(Regex("[\\t\\x0B\\f\\r ]+"), " ")
        .replace(Regex(" *\\n *"), "\\n")
        .replace(Regex("\\n{3,}"), "\\n\\n")
        .trim()
}

class IranTalentProvider : JobProvider {
    override val source = "irantalent"
    private val client = OkHttpClient.Builder().addInterceptor(NetworkDiagnostics.interceptor(source)).connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS).callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()

    private fun request(path: String, body: JSONObject? = null): JSONObject {
        val builder = Request.Builder().url("https://api.irantalent.com/api/v1/$path")
            .header("Accept", "application/json").header("Accept-Language", "fa")
            .header("Content-Type", "application/json")
            .header("Origin", "https://www.irantalent.com").header("Referer", "https://www.irantalent.com/")
        if (body != null) builder.post(body.toString().toRequestBody("application/json".toMediaType()))
        return client.newCall(builder.build()).execute().use { res ->
            if (!res.isSuccessful) throw IOException("IranTalent HTTP ${res.code}")
            JSONObject(res.body?.string() ?: error("Empty response"))
        }
    }

    override suspend fun search(keyword: String, city: String, page: Int, pageSize: Int): JobPage =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("page", page)
            if (keyword.isNotBlank()) body.put("keyword", keyword)
            if (city.isNotBlank()) body.put("location_slugs", JSONArray().put(city))
            parseIranTalent(request("employer/position/search-by-slug", body))
        }

    override suspend fun details(externalId: String): JobDetails = withContext(Dispatchers.IO) {
        require(externalId.matches(Regex("[0-9]+")))
        val response = request("employer/position/$externalId")
        val d = response.optJSONObject("data") ?: response
        require(d.has("id")) { "Missing IranTalent details" }
        val employer = d.optJSONObject("employer")
        val fields = listOf(
            "اندازه شرکت" to employer?.optJSONObject("company_size")?.title().orEmpty(),
            "صنعت" to employer?.optJSONObject("industry")?.title().orEmpty(),
            "نوع همکاری" to d.optJSONObject("employment_type")?.title().orEmpty(),
            "سطح شغلی" to (d.optJSONArray("seniority") ?: d.optJSONArray("seniorities"))?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it)?.title() }.filter { it.isNotBlank() }.joinToString("، ")
            }.orEmpty(),
            "جنسیت" to d.safe("gender"),
            "سابقه موردنیاز (سال)" to d.safe("minimum_experience"),
            "مهلت آگهی" to d.safe("expires_at"),
            "وضعیت آگهی" to d.optJSONObject("status")?.title().orEmpty()
        ).filter { it.second.isNotBlank() }
        JobDetails(plainHtml(d.safe("role_description_farsi").ifBlank { d.safe("role_description") }),
            plainHtml(d.safe("requirements_description_farsi").ifBlank { d.safe("requirements_description") }), fields)
    }
}

internal fun parseIranTalent(root: JSONObject): JobPage {
    val data = root.optJSONObject("data") ?: error("Missing IranTalent data")
    val rows = data.optJSONArray("data") ?: error("Missing IranTalent jobs")
    val total = data.safe("total").toIntOrNull()?.takeIf { it >= 0 }
    val jobs = (0 until rows.length()).map { i ->
        val x = rows.getJSONObject(i)
        val id = x.safe("id")
        require(id.matches(Regex("[0-9]+"))) { "Invalid IranTalent id" }
        val slug = x.safe("slug")
        require(slug.isNotBlank()) { "Missing IranTalent slug" }
        val title = x.safe("title").ifBlank { x.safe("title_farsi") }
        val titleFa = x.safe("title_farsi")
        require(title.isNotBlank()) { "Missing IranTalent title" }
        val brand = x.optJSONObject("brand_data")
        val employer = x.optJSONObject("employer")
        val location = x.optJSONObject("location")
        val city = location?.title().orEmpty().ifBlank { x.safe("location_text_farsi").ifBlank { x.safe("location_text") } }
        val show = x.optBoolean("is_show_salary") || x.safe("is_show_salary") == "1"
        Job("irantalent", id, listOf(title, titleFa).filter { it.isNotBlank() }.distinct().joinToString(" | "),
            if (x.optBoolean("is_anonymous")) "" else brand?.safe("name_fa").orEmpty()
                .ifBlank { brand?.safe("name_en").orEmpty() }.ifBlank { employer?.title().orEmpty() },
            city = city, salaryMin = if (show) x.rialToMillions("salary_from") else null,
            salaryMax = if (show) x.rialToMillions("salary_to") else null,
            posted = x.safe("lived_at").take(10), expired = x.optBoolean("is_expired"),
            url = "https://www.irantalent.com/job/$slug/$id", remote = x.safe("work_type") == "remote",
            workType = x.optJSONObject("employment_type")?.title().orEmpty().ifBlank {
                when (x.safe("work_type")) { "remote" -> "دورکاری"; "hybrid" -> "ترکیبی"; "on_site" -> "حضوری"; else -> "" }
            })
    }
    return JobPage(jobs, total)
}

private fun JSONObject.safe(key: String) = if (isNull(key)) "" else optString(key, "")
private fun JSONObject.title() = safe("title_farsi").ifBlank { safe("title") }.ifBlank { safe("name_farsi") }
private fun JSONObject.rialToMillions(key: String): Long? =
    safe(key).toLongOrNull()?.takeIf { it > 0 }?.let { it / 10_000_000L }
