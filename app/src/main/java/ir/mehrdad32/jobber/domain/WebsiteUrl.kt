package ir.mehrdad32.jobber.domain

import java.net.URI

/** Only external HTTP(S) links are accepted from untrusted provider fields. */
internal fun companyWebsiteUrl(value: String): String? {
    val raw = value.trim()
    if (raw.isEmpty() || raw.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
    val candidate = when {
        raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true) -> raw
        raw.startsWith("//") -> "https:$raw"
        raw.contains("://") -> return null
        else -> "https://$raw"
    }
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    val host = uri.host ?: return null
    if (!host.contains('.') || uri.rawUserInfo != null || uri.port > 65535) return null
    if (!uri.scheme.equals("https", true) && !uri.scheme.equals("http", true)) return null
    return uri.toASCIIString()
}
