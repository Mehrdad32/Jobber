package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.*
import org.junit.Assert.*
import org.junit.Test

class ReminderTest {
    private fun r(id: String, at: Long, notified: Boolean = false) =
        JobReminder(id, "Example role", "Example company", ReminderKind.FOLLOW_UP, at, notified = notified)

    @Test fun nextAlarmIgnoresDeliveredReminders() {
        assertEquals(20L, nextReminderTime(listOf(r("a", 10, true), r("b", 20), r("c", 30))))
        assertNull(nextReminderTime(listOf(r("a", 10, true))))
    }

    @Test fun dueItemsAreOrderedAndNotDeliveredTwice() {
        val rows = listOf(r("future", 50), r("b", 20), r("a", 10), r("done", 5, true))
        assertEquals(listOf("a", "b"), dueReminders(rows, 20).map { it.jobKey })
        assertTrue(rows[1].overdue(20))
        assertFalse(rows[0].overdue(20))
    }
}
