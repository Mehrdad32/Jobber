package ir.mehrdad32.jobber.domain

enum class ReminderKind(val fa: String) {
    FOLLOW_UP("پیگیری درخواست"), INTERVIEW("مصاحبه"), OTHER("یادآوری")
}

data class JobReminder(val jobKey: String, val title: String, val company: String,
    val kind: ReminderKind, val at: Long, val note: String = "", val notified: Boolean = false) {
    fun overdue(now: Long): Boolean = at <= now
}

internal fun nextReminderTime(reminders: Collection<JobReminder>): Long? =
    reminders.asSequence().filterNot { it.notified }.minOfOrNull { it.at }

internal fun dueReminders(reminders: Collection<JobReminder>, now: Long): List<JobReminder> =
    reminders.filter { !it.notified && it.at <= now }.sortedBy { it.at }
