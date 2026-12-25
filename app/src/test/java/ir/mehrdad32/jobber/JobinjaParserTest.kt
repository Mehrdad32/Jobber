package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.data.parseJobinja
import ir.mehrdad32.jobber.data.parseJobinjaDetails
import ir.mehrdad32.jobber.data.plainHtml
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

    @Test fun parsesCompanyHeaderAndExtendedJobFactsFromDetailPage() {
        val doc = Jsoup.parse("""
            <div class="c-companyHeader__info">
                <h2 class="c-companyHeader__name">اسنپ فود <span>|</span> Snappfood</h2>
                <div class="c-companyHeader__meta">
                    <span class="c-companyHeader__metaItem">تاسیس در ۱۳۸۸</span>
                    <span class="c-companyHeader__metaItem">
                        <a class="c-companyHeader__metaLink" href="https://jobinja.ir/company/list/it">کامپیوتر، فناوری اطلاعات و اینترنت</a>
                    </span>
                    <span class="c-companyHeader__metaItem">بیش از ۱۰۰۰ نفر</span>
                    <span class="c-companyHeader__metaItem">
                        <a class="c-companyHeader__metaLink" href="http://snappfood.ir/" rel="nofollow">snappfood.ir</a>
                    </span>
                </div>
            </div>
            <div class="c-companyHeader__navigatorOpenJobs">۷۸</div>
            <ul class="c-jobView__firstInfoBox c-infoBox">
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">دسته‌بندی شغلی</h4><div class="tags"><span>دیجیتال مارکتینگ</span></div></li>
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">موقعیت مکانی</h4><div class="tags"><span>تهران ، تهران</span></div></li>
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">نوع همکاری</h4><div class="tags"><span>تمام وقت</span></div></li>
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">حداقل سابقه کار</h4><div class="tags"><span>سه تا شش سال</span></div></li>
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">حقوق</h4><div class="tags"><span>توافقی</span></div></li>
            </ul>
            <ul class="c-infoBox u-mB0">
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">مهارت‌های مورد نیاز</h4><div class="tags"><span>cac</span><span>Design</span><span>acquisition</span></div></li>
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">جنسیت</h4><div class="tags"><span>مهم نیست</span></div></li>
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">وضعیت نظام وظیفه</h4><div class="tags"><span>مهم نیست</span></div></li>
                <li class="c-infoBox__item"><h4 class="c-infoBox__itemTitle">حداقل مدرک تحصیلی</h4><div class="tags"><span>کارشناسی</span></div></li>
            </ul>
            <script type="application/ld+json">
            {
              "@type": "JobPosting",
              "description": "<p>شرح شغل نمونه</p>",
              "employmentType": "FULL_TIME",
              "hiringOrganization": {
                "name": "اسنپ فود | Snappfood",
                "sameAs": "http://snappfood.ir/",
                "description": "معرفی شرکت اسنپ فود"
              }
            }
            </script>
        """)
        val details = parseJobinjaDetails(doc)
        val fields = details.fields.toMap()

        assertEquals("اسنپ فود | Snappfood", details.companyName)
        assertEquals("بیش از ۱۰۰۰ نفر", fields["اندازه شرکت"])
        assertEquals("۱۳۸۸", fields["سال تأسیس شرکت"])
        assertEquals("کامپیوتر، فناوری اطلاعات و اینترنت", fields["صنعت شرکت"])
        assertEquals("http://snappfood.ir/", fields["وب‌سایت شرکت"])
        assertEquals("۷۸", fields["فرصت‌های شغلی فعال"])
        assertEquals("تمام وقت", fields["نوع همکاری"])
        assertEquals("سه تا شش سال", fields["حداقل سابقه کار"])
        assertEquals("توافقی", fields["حقوق"])
        assertEquals("cac، Design، acquisition", fields["مهارت‌های مورد نیاز"])
        assertEquals("مهم نیست", fields["جنسیت"])
        assertEquals("مهم نیست", fields["وضعیت نظام وظیفه"])
        assertEquals("کارشناسی", fields["حداقل مدرک تحصیلی"])
        assertEquals("شرح شغل نمونه", details.description)
        assertEquals("معرفی شرکت اسنپ فود", details.companyDescription)
    }


    @Test fun convertsHtmlToReadableTextWithoutAndroidFramework() {
        val text = plainHtml("<p>خط اول</p><p>خط دوم</p><ul><li>مورد اول</li><li>مورد دوم</li></ul>")
        assertEquals("خط اول\nخط دوم\n• مورد اول\n• مورد دوم", text)
    }

}
