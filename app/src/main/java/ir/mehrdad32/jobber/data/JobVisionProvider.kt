package ir.mehrdad32.jobber.data

import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class JobVisionProvider : JobProvider {
    override val source = "jobvision"
    private val clientId = Random.nextInt(10_000_000, 99_999_999).toString()
    private val client = OkHttpClient.Builder().addInterceptor(NetworkDiagnostics.interceptor(source))
        .connectTimeout(12, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).build()

    override suspend fun details(externalId: String): JobDetails = withContext(Dispatchers.IO) {
        require(externalId.matches(Regex("[0-9]+")))
        val request = Request.Builder()
            .url("https://candidateapi.jobvision.ir/api/v1/JobPost/Detail?jobPostId=$externalId")
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
            .header("Origin", "https://jobvision.ir")
            .header("Referer", "https://jobvision.ir/")
            .header("ngsw-bypass", "true")
            .header("web-app-version", "19.0.184")
            .header("page-route", "https://jobvision.ir/")
            .get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("JobVision HTTP ${response.code}")
            val envelope = JSONObject(response.body?.string() ?: error("Empty response"))
            require(envelope.optBoolean("isSuccess", true)) { "JobVision rejected request" }
            val d = envelope.optJSONObject("data") ?: error("Missing details")
            val co = d.optJSONObject("company")
            val fields = mutableListOf<Pair<String, String>>()
            fun add(key: String, value: String) { if (value.isNotBlank()) fields.add(key to value) }
            add("اندازه شرکت", label(co?.opt("size")))
            add("نوع همکاری", label(d.opt("workType")))
            add("سطح شغلی", label(d.opt("seniorityLevel")))
            add("سابقه موردنیاز (سال)", d.string("requiredRelatedExperienceYears"))
            add("جنسیت", label(d.opt("gender")))
            add("وب‌سایت شرکت", co?.string("website").orEmpty())
            add("مهلت آگهی", d.optJSONObject("expireTime")?.string("date").orEmpty())
            add("وضعیت آگهی", if (d.optBoolean("isExpired")) "منقضی" else "")
            if (d.optBoolean("isRemote")) add("دورکاری", "بله")
            val benefits = d.optJSONArray("benefits")
            if (benefits != null) add("مزایا", (0 until benefits.length()).map { label(benefits.opt(it)) }.filter { it.isNotBlank() }.joinToString("، "))
            JobDetails(description = plainHtml(d.string("description")), fields = fields)
        }
    }

    override suspend fun search(keyword: String, city: String, page: Int, pageSize: Int): JobPage =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("keyword", keyword).put("sortBy", 0)
                .put("searchId", JSONObject.NULL).put("pageSize", pageSize).put("requestedPage", page)
            if (city.isNotBlank()) body.put("locationWrapper", city)
            val request = Request.Builder()
                .url("https://candidateapi.jobvision.ir/api/v1/JobPost/List")
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
                .header("Origin", "https://jobvision.ir")
                .header("Referer", "https://jobvision.ir/")
                .header("ngsw-bypass", "true")
                .header("web-app-version", "19.0.184")
                .header("page-route", "https://jobvision.ir/")
                .header("clientid", clientId)
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("JobVision HTTP ${response.code}")
                val text = response.body?.string() ?: throw IOException("Empty response")
                parseJobVision(text)
            }
        }
}

internal fun parseJobVision(text: String): JobPage {
    val envelope = JSONObject(text)
    require(envelope.optBoolean("isSuccess", true)) { "JobVision rejected request" }
    val data = envelope.optJSONObject("data") ?: error("Missing data object")
    val posts = data.optJSONArray("jobPosts") ?: error("Missing jobPosts array")
    val jobs = (0 until posts.length()).map { index ->
        val p = posts.getJSONObject(index)
        val id = p.string("id")
        require(id.matches(Regex("[0-9]+"))) { "Invalid job id" }
        val company = p.optJSONObject("company")
        val loc = p.optJSONObject("location")
        val salary = p.optJSONObject("salary")
        val activation = p.optJSONObject("activationTime")
        val expiration = p.optJSONObject("expireTime")
        val title = p.string("title")
        require(title.isNotBlank()) { "Missing job title" }
        Job(source = "jobvision", externalId = id, title = title,
            company = company?.string("nameFa").orEmpty().ifBlank { company?.string("nameEn").orEmpty() },
            city = label(loc?.opt("city")), region = label(loc?.opt("region")),
            salaryMin = salary?.positive("min"), salaryMax = salary?.positive("max"),
            posted = activation?.string("date").orEmpty(),
            daysLeft = expiration?.opt("daysLeftUntil")?.toString()?.toIntOrNull(),
            expired = p.optBoolean("isExpired"), url = "https://jobvision.ir/jobs/$id",
            remote = p.optJSONObject("properties")?.optBoolean("isRemote") == true,
            workType = label(p.opt("workType")))
    }
    return JobPage(jobs, data.opt("jobPostCount")?.toString()?.toIntOrNull()?.takeIf { it >= 0 })
}
private fun JSONObject.string(key: String) = if (isNull(key)) "" else optString(key, "")
private fun JSONObject.positive(key: String) = string(key).toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }?.toLong()
private fun label(value: Any?): String = when (value) {
    is JSONObject -> value.string("titleFa").ifBlank { value.string("title").ifBlank { value.string("titleEn") } }
    is String -> value
    else -> ""
}
