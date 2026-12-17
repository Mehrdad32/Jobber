package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.data.*
import ir.mehrdad32.jobber.domain.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class QueraParserTest {
    @Test fun salaryUnitsAndUnknown() {
        assertEquals(55L to 65L, queraSalary("۵۵,۰۰۰,۰۰۰ تا ۶۵,۰۰۰,۰۰۰"))
        assertEquals(null to null, queraSalary("توافقی"))
        assertEquals(null to null, queraSalary("55 تا 65"))
    }
    @Test fun publicListCard() {
        val page = parseQueraJobs(JSONObject("""{"jobs":{"totalCount":1,"edges":[{"node":{
            "pk":"example1","title":"Example role","company":{"name":"Example company"},
            "city":{"name":"Example city"},"salary":null,"open":true,"offers_remote":true,
            "collaboration_type":"Full-time","publish_time":"2026-01-01T10:00:00Z"
        }}]}}"""))
        val job = page.jobs.single()
        assertEquals("quera:example1", job.key)
        assertEquals("", job.region)
        assertNull(job.salaryMin)
        assertTrue(job.remote)
        assertEquals(1, page.total)
    }
    @Test fun completeZero() {
        assertEquals(0, parseQueraJobs(JSONObject("""{"jobs":{"totalCount":0,"edges":[]}}""")).total)
    }
    @Test(expected = IllegalStateException::class) fun invalidResponseIsNotEmpty() {
        parseQueraJobs(JSONObject("{}"))
    }
}
