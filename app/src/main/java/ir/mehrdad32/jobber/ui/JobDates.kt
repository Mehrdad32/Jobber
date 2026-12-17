package ir.mehrdad32.jobber.ui

import android.icu.util.Calendar
import android.icu.util.ULocale
import java.util.Locale

internal object JobDates {
    fun calendar(jalali: Boolean, millis: Long): Calendar =
        Calendar.getInstance(ULocale(if (jalali) "fa_IR@calendar=persian" else "en_US@calendar=gregorian"))
            .apply { timeInMillis = millis }

    fun date(millis: Long, jalali: Boolean): String {
        val c = calendar(jalali, millis)
        return String.format(Locale.ROOT, "%04d/%02d/%02d", c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun time(millis: Long, jalali: Boolean): String {
        val c = calendar(jalali, millis)
        return String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    fun format(millis: Long, jalali: Boolean) = "${date(millis, jalali)} · ${time(millis, jalali)}"

    fun posted(raw: String, jalali: Boolean): String {
        val match = Regex("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})(?=$|[T\\s])").find(digits(raw.trim()))
            ?: return raw
        val year = match.groupValues[1].toInt()
        val sourceJalali = when (year) {
            in 1200..1600 -> true
            in 1800..9999 -> false
            else -> return raw
        }
        val value = parse(match.groupValues.drop(1).joinToString("/"), "12:00", sourceJalali) ?: return raw
        return date(value, jalali)
    }

    fun daysAgo(days: Int, jalali: Boolean): Long =
        calendar(jalali, System.currentTimeMillis()).apply { add(Calendar.DAY_OF_MONTH, -days) }.timeInMillis

    fun parse(date: String, time: String, jalali: Boolean): Long? = runCatching {
        val d = digits(date).split('/', '-').map { it.trim().toInt() }
        val t = digits(time).split(':').map { it.trim().toInt() }
        require(d.size == 3 && t.size == 2 && d[0] in 1..9999)
        calendar(jalali, System.currentTimeMillis()).apply {
            clear()
            isLenient = false
            set(d[0], d[1] - 1, d[2], t[0], t[1], 0)
        }.timeInMillis
    }.getOrNull()

    private fun digits(s: String) = s.map {
        when (it) {
            in '۰'..'۹' -> '0' + (it - '۰')
            in '٠'..'٩' -> '0' + (it - '٠')
            else -> it
        }
    }.joinToString("")
}
