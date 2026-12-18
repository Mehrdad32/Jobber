package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.mehrdad32.jobber.data.*
import ir.mehrdad32.jobber.domain.*
import java.time.LocalDate
import java.time.ZoneId

private fun sourceName(id: String) = when (id) {
    "all" -> "همه منابع"
    "unknown" -> "منبع نامشخص"
    else -> sourceLabel(id)
}
private fun localDate(date: LocalDate, jalali: Boolean): String =
    JobDates.date(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), jalali)
private fun rangeLabel(report: JobReport, jalali: Boolean) =
    (report.start?.let { localDate(it, jalali) } ?: "ابتدا") + " تا " + localDate(report.end, jalali)

@Composable
internal fun ReportsScreen(jobs: List<JobRow>, applications: List<ApplicationRow>, events: List<EventRow>,
    reminders: List<JobReminder>, visibleRadar: List<JobRow>, jalali: Boolean, close: () -> Unit, share: (String) -> Unit) {
    var periodName by rememberSaveable { mutableStateOf(ReportPeriod.MONTH.name) }
    var source by rememberSaveable { mutableStateOf("all") }
    var section by rememberSaveable { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    val period = ReportPeriod.valueOf(periodName)
    val now = remember(jobs, applications, events, refresh) { System.currentTimeMillis() }
    val report = remember(jobs, applications, events, period, source, now) { jobReport(jobs, applications, events, period, source, now) }
    val m = report.outcomes
    val sources = remember(jobs) { (listOf("all", "jobvision", "jobinja", "irantalent", "quera", "manual") +
        jobs.map { it.source } + "unknown").distinct() }
    val jobByKey = remember(jobs) { jobs.associateBy { it.key } }
    val selectedReminders = reminders.filter { source == "all" || (jobByKey[it.jobKey]?.source ?: "unknown") == source }
    val radarCount = visibleRadar.count { source == "all" || it.source == source }
    val overdue = selectedReminders.count { it.overdue(now) }
    val export = {
        buildString {
            appendLine("جابر | گزارش کاریابی")
            appendLine("بازه ثبت اولیه درخواست: ${rangeLabel(report, jalali)} | ${sourceName(source)}")
            appendLine("درخواست‌های ثبت‌شده: ${m.total}")
            appendLine("دارای وضعیت پاسخ: ${m.responded} (${reportPercent(m.responded, m.total)})")
            appendLine("دعوت/مصاحبه ثبت‌شده: ${m.interviewed} (${reportPercent(m.interviewed, m.total)})")
            appendLine("پیشنهاد/پذیرش: ${m.offered} | پذیرش: ${m.accepted}")
            appendLine("رد فعلی: ${m.rejected} | در انتظار پاسخ: ${m.awaiting}")
            appendLine("میانگین زمان ثبت پاسخ: ${reportDays(m.averageDays)} روز | میانه: ${reportDays(m.medianDays)} | نمونه: ${m.responseDays.size}")
            appendLine("وضعیت فعلی:")
            report.stages.filterValues { it > 0 }.forEach { (s, n) -> appendLine("${s.fa}: $n") }
            if (report.unknownStages > 0) appendLine("نامشخص: ${report.unknownStages}")
            appendLine("منابع: تعداد / پاسخ / مصاحبه / پیشنهاد / پذیرش")
            report.sources.forEach { g -> appendLine("${sourceName(g.name)}: ${g.metrics.total} / ${g.metrics.responded} / ${g.metrics.interviewed} / ${g.metrics.offered} / ${g.metrics.accepted}") }
            appendLine("شرکت‌ها: تعداد / پاسخ / مصاحبه / پیشنهاد / پذیرش")
            report.companies.forEach { g -> appendLine("${g.name}: ${g.metrics.total} / ${g.metrics.responded} / ${g.metrics.interviewed} / ${g.metrics.offered} / ${g.metrics.accepted}") }
            appendLine("روند ثبت اولیه:")
            report.trend.forEach { b -> appendLine("${localDate(b.first, jalali)} تا ${localDate(b.last, jalali)}: ${b.count}") }
            appendLine("آمار فعلی/کل سابقه منابع انتخابی (مستقل از بازه):")
            appendLine("رادار: $radarCount | کش: ${report.activity.cached} | ذخیره: ${report.activity.bookmarked} | بررسی‌شده: ${report.activity.reviewed}")
            appendLine("آگهی بازشده: ${report.activity.openedJobs} | بازدید جزئیات: ${report.activity.detailOpens} | کلیک آگهی اصلی: ${report.activity.originalClicks}")
            appendLine("یادآوری‌ها: ${selectedReminders.size} | سررسید گذشته: $overdue")
            appendLine("آمار از ثبت‌های محلی و وضعیت‌های ثبت‌شده تا امروز است؛ نه تأیید مستقل کارفرما. آگهی‌های همسان در منابع متفاوت مستقل‌اند.")
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        JobText("داشبورد کاریابی", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        JobText("تحلیل عملکرد و گزارش‌ها", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { share(export()) }) { Icon(Icons.Default.Share, "اشتراک گزارش") }
                    IconButton(onClick = close) { Icon(Icons.Default.Close, "بستن") }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReportPeriod.entries.forEach { p -> FilterChip(selected = p == period, onClick = { periodName = p.name; refresh++ }, label = { JobText(p.fa) }) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sources.forEach { id -> FilterChip(selected = source == id, onClick = { source = id; refresh++ }, label = { JobText(sourceName(id)) }) }
                }
                JobText("ثبت اولیه: ${rangeLabel(report, jalali)}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("خلاصه", "منابع", "شرکت‌ها").forEachIndexed { index, label ->
                        if (section == index) Button(onClick = { section = index }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { JobText(label) }
                        else OutlinedButton(onClick = { section = index }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { JobText(label) }
                    }
                }
                key(section, period, source) {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (section) {
                            0 -> {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ReportKpi("درخواست ثبت‌شده", m.total.toString(), Modifier.weight(1f))
                                            ReportKpi("نرخ پاسخ ثبت‌شده", reportPercent(m.responded, m.total), Modifier.weight(1f))
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ReportKpi("نرخ دعوت/مصاحبه", reportPercent(m.interviewed, m.total), Modifier.weight(1f))
                                            ReportKpi("پیشنهاد / پذیرش", "${m.offered} / ${m.accepted}", Modifier.weight(1f))
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ReportKpi("در انتظار پاسخ", m.awaiting.toString(), Modifier.weight(1f))
                                            ReportKpi("شرکت‌های دارای درخواست", report.companyCount.toString(), Modifier.weight(1f))
                                        }
                                    }
                                }
                                item {
                                    ReportCard("قیف استخدام") {
                                        ReportBar("درخواست ثبت‌شده", m.total, m.total)
                                        ReportBar("پاسخ ثبت‌شده", m.responded, m.total)
                                        ReportBar("دعوت یا مصاحبه ثبت‌شده", m.interviewed, m.total)
                                        ReportBar("پیشنهاد یا پذیرش", m.offered, m.total)
                                        ReportBar("پذیرش", m.accepted, m.total)
                                        JobText("هر مرحله به‌ازای درخواست یکتا و نسبت به کل درخواست‌هاست. مراحل ثبت‌نشده حدس زده نمی‌شوند؛ پیشنهاد مستقیم ممکن است بدون مصاحبه ثبت شده باشد.", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                item {
                                    ReportCard("زمان پاسخ شرکت‌ها") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ReportKpi("میانگین (روز)", reportDays(m.averageDays), Modifier.weight(1f))
                                            ReportKpi("میانه (روز)", reportDays(m.medianDays), Modifier.weight(1f))
                                        }
                                        JobText("نمونه معتبر: ${m.responseDays.size} درخواست", style = MaterialTheme.typography.labelMedium)
                                        JobText("از ثبت مرحله ارسال رزومه تا نخستین وضعیت پاسخ ثبت‌شده؛ شامل ارزیابی، دعوت، مصاحبه، پیشنهاد یا رد. زمان واقعی پاسخ کارفرما ممکن است متفاوت باشد.", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                item {
                                    ReportCard("وضعیت فعلی درخواست‌ها") {
                                        if (m.total == 0) JobText("هنوز در این بازه درخواستی ثبت نشده است.")
                                        report.stages.filterValues { it > 0 }.forEach { (s, n) -> ReportBar(s.fa, n, m.total) }
                                        if (report.unknownStages > 0) ReportBar("نامشخص", report.unknownStages, m.total)
                                    }
                                }
                                item {
                                    ReportCard(if (period == ReportPeriod.ALL) "روند ثبت درخواست · ۵۶ روز اخیر" else "روند ثبت درخواست") {
                                        val max = report.trend.maxOfOrNull { it.count } ?: 0
                                        report.trend.forEach { b ->
                                            val label = if (b.first == b.last) localDate(b.first, jalali)
                                                else localDate(b.first, jalali) + " – " + localDate(b.last, jalali)
                                            ReportBar(label, b.count, max, percent = false)
                                        }
                                    }
                                }
                                item {
                                    ReportCard("فعالیت رادار و یادآوری‌ها") {
                                        JobText("کل سابقه یا وضعیت فعلی؛ مستقل از بازه تاریخی انتخابی.", style = MaterialTheme.typography.bodySmall)
                                        ReportValue("فرصت‌های قابل نمایش رادار", radarCount.toString())
                                        ReportValue("فرصت‌های موجود در کش", report.activity.cached.toString())
                                        ReportValue("ذخیره‌شده‌ها", report.activity.bookmarked.toString())
                                        ReportValue("علامت‌خورده به‌عنوان بررسی‌شده", report.activity.reviewed.toString())
                                        ReportValue("آگهی‌های دارای بازدید جزئیات", report.activity.openedJobs.toString())
                                        ReportValue("تعداد بازدید جزئیات", report.activity.detailOpens.toString())
                                        ReportValue("تعداد کلیک آگهی اصلی", report.activity.originalClicks.toString())
                                        ReportValue("یادآوری‌ها / سررسید گذشته", "${selectedReminders.size} / $overdue")
                                    }
                                }
                            }
                            1 -> {
                                item { JobText("مقایسه منابع بر اساس درخواست‌های ثبت‌شده؛ نه تعداد کل آگهی‌های سایت‌ها.", style = MaterialTheme.typography.bodySmall) }
                                if (report.sources.isEmpty()) item { ReportCard("منابع") { JobText("داده‌ای برای این بازه وجود ندارد.") } }
                                items(report.sources, key = { it.name }) { g -> GroupCard(sourceName(g.name), g.metrics) }
                            }
                            else -> {
                                item { JobText("${report.companyCount} شرکت با نام مشخص؛ مرتب‌شده بر اساس تعداد درخواست‌ها.", style = MaterialTheme.typography.bodySmall) }
                                if (report.companies.isEmpty()) item { ReportCard("شرکت‌ها") { JobText("داده‌ای برای این بازه وجود ندارد.") } }
                                items(report.companies, key = { it.name }) { g -> GroupCard(g.name, g.metrics) }
                            }
                        }
                        item {
                            JobText("گزارش از داده‌های محلی جابر تهیه می‌شود. بازه، تاریخ ثبت اولیه است و پیشرفت بعدی تا امروز محسوب می‌شود. آگهی‌های منابع مختلف خودکار ادغام نمی‌شوند.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            JobText(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun ReportKpi(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            JobText(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            JobText(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ReportValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        JobText(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        JobText(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ReportBar(label: String, count: Int, total: Int, percent: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val fraction = if (total > 0) (count.toFloat() / total).coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ReportValue(label, count.toString() + if (percent && total > 0) " · " + reportPercent(count, total) else "")
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(5.dp)).background(c.surfaceContainerHighest)) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(c.primary))
        }
    }
}

@Composable
private fun GroupCard(name: String, m: OutcomeMetrics) {
    ReportCard(name) {
        ReportValue("درخواست‌ها", m.total.toString())
        ReportBar("پاسخ", m.responded, m.total)
        ReportBar("دعوت/مصاحبه", m.interviewed, m.total)
        ReportValue("پیشنهاد / پذیرش", "${m.offered} / ${m.accepted}")
        ReportValue("رد فعلی / در انتظار پاسخ", "${m.rejected} / ${m.awaiting}")
        ReportValue("میانگین پاسخ (روز) · نمونه ${m.responseDays.size}", reportDays(m.averageDays))
    }
}
