package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.companyWebsiteUrl
import org.junit.Assert.*
import org.junit.Test

class WebsiteUrlTest {
    @Test fun normalizesWebsites() {
        assertEquals("https://example.com", companyWebsiteUrl(" example.com "))
        assertEquals("http://example.com/path", companyWebsiteUrl("http://example.com/path"))
        assertEquals("https://example.com/path", companyWebsiteUrl("//example.com/path"))
        assertEquals("https://example.com:8443/path", companyWebsiteUrl("example.com:8443/path"))
    }

    @Test fun rejectsMissingAndUnsafeValues() {
        listOf("", "نامشخص", "unknown", "javascript:alert(1)", "file:///tmp/test", "intent://example.com", "https://user@example.com", "https://", "https://example.com/a b").forEach {
            assertNull(it, companyWebsiteUrl(it))
        }
    }
}
