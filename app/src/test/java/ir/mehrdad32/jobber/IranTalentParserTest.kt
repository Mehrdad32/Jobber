package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.data.parseIranTalent
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class IranTalentParserTest {
    @Test fun parsesSalaryRialToMillionsToman() {
        val page = parseIranTalent(JSONObject("""{"data":{"total":1,"data":[{"id":123,"slug":"cto","title":"CTO","brand_data":{"name_fa":"شرکت"},"location":{"title":"Tehran"},"is_show_salary":true,"salary_from":1500000000,"salary_to":2000000000}]}}"""))
        assertEquals(1, page.total)
        assertEquals(150L, page.jobs.single().salaryMin)
        assertEquals(200L, page.jobs.single().salaryMax)
        assertEquals("https://www.irantalent.com/job/cto/123", page.jobs.single().url)
    }
    @Test fun hiddenSalaryNotUsed() {
        val page = parseIranTalent(JSONObject("""{"data":{"total":1,"data":[{"id":1,"slug":"cto","title":"CTO","is_show_salary":false,"salary_to":1000000000}]}}"""))
        assertNull(page.jobs.single().salaryMax)
    }
}
