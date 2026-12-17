package ir.mehrdad32.jobber
import ir.mehrdad32.jobber.domain.*
import org.junit.Assert.*
import org.junit.Test
class DisplayBandsTest {
    private val c = SearchConfig()
    @Test fun companyThresholds() {
        assertEquals(ValueBand.RED, companyBand("کمتر از ۱۰ نفر", c))
        assertEquals(ValueBand.ORANGE, companyBand("۱۰ تا ۵۰ نفر", c))
        assertEquals(ValueBand.GREEN, companyBand("۵۱ تا ۲۰۰ نفر", c))
        assertEquals(ValueBand.NEUTRAL, companyBand("۱ تا ۵۰ نفر", c))
    }
    @Test fun salaryThresholds() {
        assertEquals(ValueBand.GREEN, salaryBand(200L, 250L, c))
        assertEquals(ValueBand.ORANGE, salaryBand(100L, 140L, c))
        assertEquals(ValueBand.NEUTRAL, salaryBand(null, 250L, c))
    }
    @Test fun hidesLoginText() {
        assertTrue(isMissingDisplay("برای مشاهده حقوق وارد شوید"))
        assertFalse(isMissingDisplay("توافقی"))
    }
}
