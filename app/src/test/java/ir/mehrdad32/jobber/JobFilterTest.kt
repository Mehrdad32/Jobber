package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.*
import ir.mehrdad32.jobber.data.parseJobVision
import org.junit.Assert.*
import org.junit.Test

class JobFilterTest {
    private val config = SearchConfig(terms = "مدیر توسعه نرم افزار\nCTO", minimum = 150)
    private val base = Job("jobvision", "1", "مدير توسعه نرم‌افزار", "شرکت", city = "تهران", url = "https://jobvision.ir/jobs/1")
    @Test fun unknownSalaryRetained() = assertTrue(JobFilter.matches(base, config))
    @Test fun insufficientSalaryRemoved() = assertFalse(JobFilter.matches(base.copy(salaryMax = 149), config))
    @Test fun exactThresholdRetained() = assertTrue(JobFilter.matches(base.copy(salaryMax = 150), config))
    @Test fun expiredRemoved() = assertFalse(JobFilter.matches(base.copy(daysLeft = -1), config))
    @Test fun locationFiltered() = assertFalse(JobFilter.matches(base.copy(city = "شیراز"), config))
    @Test fun excludedTitle() = assertFalse(JobFilter.matches(base, config.copy(exclude = "توسعه")))
    @Test fun noSubstringAcronym() = assertFalse(JobFilter.matches(base.copy(title = "Director"), config))
    @Test fun parseValid() {
        val page = parseJobVision("""{"isSuccess":true,"data":{"jobPostCount":1,"jobPosts":[{"id":123,"title":"CTO","company":{"nameFa":"شرکت"},"location":{"city":{"title":"تهران"}},"salary":{"min":150,"max":200}}]}}""")
        assertEquals(1, page.total)
        assertEquals(200L, page.jobs.single().salaryMax)
        assertEquals("https://jobvision.ir/jobs/123", page.jobs.single().url)
    }
    @Test(expected = IllegalStateException::class) fun invalidEnvelopeIsNotEmptyResult() {
        parseJobVision("""{"data":{}}""")
    }
}
