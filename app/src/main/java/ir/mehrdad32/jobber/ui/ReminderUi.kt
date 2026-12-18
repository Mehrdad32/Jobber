package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.data.JobRow
import ir.mehrdad32.jobber.domain.*

@Composable
internal fun ReminderHub(reminders: List<JobReminder>, jalali: Boolean, notificationAllowed: Boolean,
    requestReminderPermission: () -> Unit, openHealth: () -> Unit, close: () -> Unit, open: (String) -> Unit, edit: (String) -> Unit, remove: (String) -> Unit) {
    var confirmRemove by rememberSaveable { mutableStateOf<String?>(null) }
    val now = System.currentTimeMillis()
    AlertDialog(onDismissRequest = close, title = { JobText("یادآوری‌ها") }, text = {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!notificationAllowed) {
                JobText("اعلان‌ها غیرفعال‌اند. یادآوری ذخیره می‌شود اما اعلان ارسال نمی‌شود.", color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = requestReminderPermission) { JobText("فعال‌سازی اعلان‌ها") }
            }
            OutlinedButton(onClick = openHealth, modifier = Modifier.fillMaxWidth()) { JobText("سلامت و عیب‌یابی یادآوری‌ها") }
            JobText("زمان اعلان به مجوز آلارم دقیق و محدودیت‌های باتری بستگی دارد.", style = MaterialTheme.typography.bodySmall)
            if (reminders.isEmpty()) JobText("برای افزودن، از دکمه یادآوری در جزئیات فرصت یا پیگیری درخواست استفاده کنید.")
            else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reminders, key = { it.jobKey }) { r ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        JobText(r.kind.fa + " · " + JobDates.format(r.at, jalali), style = MaterialTheme.typography.titleSmall,
                            color = if (r.overdue(now)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        JobText(listOf(r.company, r.title).filter(String::isNotBlank).joinToString(" · "))
                        if (r.note.isNotBlank()) JobText(r.note, style = MaterialTheme.typography.bodySmall)
                        JobText(if (r.notified) "اعلان ارسال شده؛ منتظر انجام" else if (r.overdue(now)) "سررسید گذشته" else "در انتظار",
                            style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { open(r.jobKey) }) { JobText("آگهی") }
                            TextButton(onClick = { edit(r.jobKey) }) { JobText("ویرایش") }
                            TextButton(onClick = { confirmRemove = r.jobKey }) { JobText("انجام شد") }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = close) { JobText("بستن") } })
    confirmRemove?.let { key ->
        AlertDialog(onDismissRequest = { confirmRemove = null }, title = { JobText("اتمام یادآوری") },
            text = { JobText("این یادآوری از فهرست حذف شود؟ سابقه درخواست استخدام باقی می‌ماند.") },
            confirmButton = { TextButton(onClick = { remove(key); confirmRemove = null }) { JobText("تأیید") } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { JobText("انصراف") } })
    }
}

@Composable
internal fun ReminderEditor(row: JobRow, existing: JobReminder?, jalali: Boolean, close: () -> Unit,
    save: (JobReminder) -> Unit, remove: () -> Unit) {
    val initial = remember(row.key) { existing?.at ?: (System.currentTimeMillis() + 24 * 60 * 60 * 1000L) }
    var date by rememberSaveable(row.key, jalali) { mutableStateOf(JobDates.date(initial, jalali)) }
    var time by rememberSaveable(row.key, jalali) { mutableStateOf(JobDates.time(initial, jalali)) }
    var kind by rememberSaveable(row.key) { mutableStateOf((existing?.kind ?: ReminderKind.FOLLOW_UP).name) }
    var note by rememberSaveable(row.key) { mutableStateOf(existing?.note.orEmpty()) }
    var delete by rememberSaveable(row.key) { mutableStateOf(false) }
    val at = JobDates.parse(date, time, jalali)
    val valid = at != null && at > System.currentTimeMillis() && note.length <= 500
    AlertDialog(onDismissRequest = close, title = { JobText("تنظیم یادآوری") }, text = {
        Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            JobText(listOf(row.company, row.title).filter(String::isNotBlank).joinToString(" · "))
            ReminderKind.entries.forEach { option ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = kind == option.name, onClick = { kind = option.name })
                    JobText(option.fa)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(5L to "۵ دقیقه", 1440L to "فردا", 4320L to "۳ روز").forEach { (minutes, label) ->
                    TextButton(onClick = {
                        val target = System.currentTimeMillis() + minutes * 60_000
                        date = JobDates.date(target, jalali); time = JobDates.time(target, jalali)
                    }) { JobText(label) }
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(date, { date = it.asciiDigits() }, Modifier.weight(1.4f), singleLine = true,
                        label = { JobText(if (jalali) "شمسی" else "میلادی") }, isError = !valid,
                        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr), visualTransformation = PersianDigitTransformation)
                    OutlinedTextField(time, { time = it.asciiDigits() }, Modifier.weight(1f), singleLine = true,
                        label = { JobText("HH:mm") }, isError = !valid,
                        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr), visualTransformation = PersianDigitTransformation)
                }
            }
            if (!valid) JobText("زمان آینده معتبر و یادداشت حداکثر ۵۰۰ حرف لازم است.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(note, { if (it.length <= 500) note = it }, modifier = Modifier.fillMaxWidth(),
                label = { JobText("یادداشت اختیاری") }, minLines = 2)
            JobText("برای هر آگهی یک یادآوری فعال؛ وضعیت دقت اعلان در سلامت یادآوری‌ها قابل بررسی است.", style = MaterialTheme.typography.bodySmall)
            if (existing != null) TextButton(onClick = { delete = true }) { JobText("حذف یادآوری", color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { TextButton(enabled = valid, onClick = {
        val target = at ?: return@TextButton
        save(JobReminder(row.key, row.title, row.company, ReminderKind.valueOf(kind), target, note.trim()))
    }) { JobText("ذخیره") } }, dismissButton = { TextButton(onClick = close) { JobText("انصراف") } })
    if (delete) AlertDialog(onDismissRequest = { delete = false }, title = { JobText("حذف یادآوری") },
        text = { JobText("یادآوری حذف شود؟") }, confirmButton = { TextButton(onClick = remove) { JobText("حذف") } },
        dismissButton = { TextButton(onClick = { delete = false }) { JobText("انصراف") } })
}
