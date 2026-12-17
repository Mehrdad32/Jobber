package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.asciiDigits
import ir.mehrdad32.jobber.domain.persianDigits
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayDigitsTest {
    @Test fun localizesAsciiAndArabicDigits() {
        assertEquals("۱۴۰۵/۰۹/۲۶ · ۱۸:۳۰", "1405/09/26 · ١٨:٣٠".persianDigits())
    }
    @Test fun keepsLengthForSelectionMapping() {
        val raw = "C# .NET 10 · 150"
        assertEquals(raw.length, raw.persianDigits().length)
        assertEquals(raw, raw.persianDigits().asciiDigits())
    }
    @Test fun normalizesPersianNumericInput() {
        assertEquals(150L, "۱۵۰".asciiDigits().toLong())
        assertEquals("12:30", "١٢:۳۰".asciiDigits())
    }
}
