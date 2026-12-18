package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.data.diagnosticEndpoint
import ir.mehrdad32.jobber.data.diagnosticError
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test
import java.net.UnknownHostException
import java.io.IOException

class NetworkDiagnosticsTest {
    @Test fun endpointOmitsSensitiveValuesAndCredentials() {
        val url = "https://user:password@example.com/api/jobs?search=privateTerm&token=secret#fragment".toHttpUrl()
        val endpoint = diagnosticEndpoint(url)
        assertEquals("https://example.com/api/jobs [query keys: search,token]", endpoint)
    }

    @Test fun errorDoesNotExportArbitraryMessages() {
        assertEquals("DNS / UnknownHostException", diagnosticError(UnknownHostException("private hostname")))
        assertEquals("I/O / IOException / HTTP 403", diagnosticError(IOException("secret HTTP 403 secret")))
        assertEquals("Processing / IllegalArgumentException", diagnosticError(IllegalArgumentException("private")))
        assertTrue(diagnosticError(IllegalStateException("Quera: Next.js build ID missing")).contains("build ID missing"))
    }
}
