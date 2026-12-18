package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.manufacturerGuide
import org.junit.Assert.*
import org.junit.Test

class ReminderHealthTest {
    @Test fun recognizesOemFamilies() {
        assertTrue(manufacturerGuide("Xiaomi", "POCO").contains("No restrictions"))
        assertTrue(manufacturerGuide("samsung", "samsung").contains("Deep sleeping"))
        assertTrue(manufacturerGuide("Google", "Pixel").contains("Unrestricted"))
        assertTrue(manufacturerGuide("OnePlus", "oneplus").contains("Auto launch"))
        assertTrue(manufacturerGuide("HONOR", "HONOR").contains("App launch"))
    }
}
