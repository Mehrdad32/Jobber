package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.*
import org.junit.Assert.*
import org.junit.Test

class CompanyRulesTest {
    @Test fun defaultAllowsAllAndBlackHidesOnlyMatchingCompany() {
        val rules = CompanyRules().withRule("Example Tech", CompanyRule.BLACK)
        assertFalse(rules.allows("example tech"))
        assertTrue(rules.allows("Example Tech Group"))
        assertTrue(rules.allows(""))
        assertTrue(CompanyRules().allows("Example Tech"))
    }

    @Test fun normalizesPersianAndSpacing() {
        val rules = CompanyRules().withRule("شرکت نمونه", CompanyRule.WHITE)
        assertEquals(CompanyRule.WHITE, rules.rule("شركت‌نمونه"))
    }

    @Test fun switchingAndRemovingRulesIsExclusive() {
        val white = CompanyRules().withRule("Example", CompanyRule.WHITE)
        val black = white.withRule(" example ", CompanyRule.BLACK)
        assertTrue(black.white.isEmpty())
        assertFalse(black.allows("EXAMPLE"))
        val neutral = black.withRule("Example", CompanyRule.NEUTRAL)
        assertTrue(neutral.black.isEmpty())
        assertTrue(neutral.allows("Example"))
    }

    @Test fun whiteOnlyRejectsUnknownAndNeutralCompanies() {
        val rules = CompanyRules(whiteOnly = true).withRule("Example", CompanyRule.WHITE)
        assertTrue(rules.allows("Example"))
        assertFalse(rules.allows("Other"))
        assertFalse(rules.allows(""))
    }

    @Test fun blackWinsForConflictingStoredRules() {
        val rules = CompanyRules(white = setOf("Example"), black = setOf("example"))
        assertEquals(CompanyRule.BLACK, rules.rule("Example"))
        assertEquals(1, rules.entries().size)
    }
}
