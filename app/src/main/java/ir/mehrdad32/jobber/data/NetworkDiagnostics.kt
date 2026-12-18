package ir.mehrdad32.jobber.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.HttpUrl
import okhttp3.Interceptor
import org.json.JSONException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

internal data class DiagnosticEvent(
    val source: String, val timestamp: Long, val stage: String, val summary: String,
    val endpoint: String? = null, val durationMs: Long? = null
)

/** Only public endpoint paths and parameter names are recorded; values, headers and bodies are never retained. */
internal fun diagnosticEndpoint(url: HttpUrl): String {
    val port = if (url.port == HttpUrl.defaultPort(url.scheme)) "" else ":${url.port}"
    val queryNames = url.queryParameterNames.sorted().joinToString(",").take(200)
    return "${url.scheme}://${url.host}$port${url.encodedPath.take(400)}" +
        if (queryNames.isBlank()) "" else " [query keys: $queryNames]"
}

internal fun diagnosticError(e: Exception): String = when (e) {
    is UnknownHostException -> "DNS / UnknownHostException"
    is SSLException -> "TLS / ${e.javaClass.simpleName}"
    is SocketTimeoutException -> "Timeout / SocketTimeoutException"
    is ConnectException -> "Connection / ConnectException"
    is JSONException -> "JSON / JSONException"
    is IOException -> "I/O / ${e.javaClass.simpleName}" +
        (Regex("\\bHTTP [1-5][0-9]{2}\\b").find(e.message.orEmpty())?.value?.let { " / $it" } ?: "")
    else -> {
        // Only fixed, known parser messages are safe to include, never arbitrary exception text.
        val known = e.message.orEmpty().takeIf { it in setOf(
            "Quera: Next.js build ID missing", "Quera: response has no pageProps", "Quera: missing jobs block",
            "Quera: missing jobs edges", "Quera: no readable job nodes", "Quera: ambiguous empty response",
            "Quera: missing detail", "Quera: unexpected job ID", "Quera: data route unavailable",
            "Unrecognized Jobinja detail page", "Missing IranTalent details", "Missing IranTalent data",
            "Missing IranTalent jobs", "Missing data object", "Missing jobPosts array", "Missing details",
            "JobVision rejected request", "Empty response"
        ) }
        "Processing / ${e.javaClass.simpleName}" + (known?.let { " / $it" } ?: "")
    }
}

/** Process-local bounded trace; shared by every job provider, including ordinary scans and detail calls. */
internal object NetworkDiagnostics {
    private const val LIMIT = 120
    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events = _events.asStateFlow()

    fun clear() { _events.value = emptyList() }

    fun record(source: String, stage: String, summary: String, endpoint: String? = null, durationMs: Long? = null) {
        val event = DiagnosticEvent(source, System.currentTimeMillis(), stage, summary, endpoint, durationMs)
        _events.update { (it + event).takeLast(LIMIT) }
    }

    fun interceptor(source: String) = Interceptor { chain ->
        val request = chain.request()
        val endpoint = diagnosticEndpoint(request.url)
        val start = System.nanoTime()
        fun elapsed() = (System.nanoTime() - start) / 1_000_000L
        try {
            val response = chain.proceed(request)
            val mime = response.body?.contentType()?.let { "${it.type}/${it.subtype}" } ?: "-"
            record(source, "HTTP ${request.method}", "HTTP ${response.code} · $mime", endpoint, elapsed())
            response
        } catch (e: IOException) {
            record(source, "HTTP ${request.method}", diagnosticError(e), endpoint, elapsed())
            throw e
        }
    }

    fun failure(source: String, stage: String, e: Exception) {
        if (e is CancellationException) throw e
        record(source, stage, diagnosticError(e))
    }
}
