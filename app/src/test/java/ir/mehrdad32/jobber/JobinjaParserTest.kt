package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.data.parseJobinja
import ir.mehrdad32.jobber.domain.needsEnglishTranslation
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class JobinjaParserTest {
    @Test fun parsesCardAndTotal() {
        val page = parseJobinja(Jsoup.parse("""<span class="c-jobSearchState__numberOfResultsEcho">۱</span>
            <li class="c-jobListView__item"><a class="c-jobListView__titleLink" href="/companies/sample/jobs/abcd">CTO</a>
            <span class="c-jobListView__metaItem">Sample</span><span class="c-jobListView__metaItem">تهران، تهران</span>
            <span class="c-jobListView__passedDays">۲ روز پیش</span></li>"""))
        assertEquals(1, page.total)
        assertEquals("sample/abcd", page.jobs.single().externalId)
        assertEquals("تهران", page.jobs.single().city)
        assertNull(page.jobs.single().salaryMax)
    }
    @Test(expected = IllegalArgumentException::class) fun blockedPageIsNotZero() {
        parseJobinja(Jsoup.parse("<html>Access denied</html>"))
    }
    @Test fun partialCardsKeepValidResults() {
        val page = parseJobinja(Jsoup.parse("""<span class="c-jobSearchState__numberOfResultsEcho">۲</span>
            <li class="c-jobListView__item"><a class="c-jobListView__titleLink" href="/companies/sample/jobs/abcd">CTO</a>
            <span class="c-jobListView__metaItem">Sample</span><span class="c-jobListView__metaItem">تهران، تهران</span>
            <span class="c-jobListView__metaItem">تمام وقت (برای مشاهده حقوق وارد شوید)</span></li>
            <li class="c-jobListView__item">broken</li>"""))
        assertEquals(1, page.jobs.size)
        assertNotNull(page.warning)
        assertEquals("", page.jobs.single().region)
        assertEquals("تمام وقت", page.jobs.single().workType)
    }
    @Test fun detectsEnglishAndPersian() {
        assertTrue(needsEnglishTranslation("Engineering Manager"))
        assertFalse(needsEnglishTranslation("مدیر توسعه نرم‌افزار"))
    }
}
