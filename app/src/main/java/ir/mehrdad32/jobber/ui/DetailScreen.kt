package ir.mehrdad32.jobber.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.mehrdad32.jobber.R
import ir.mehrdad32.jobber.JobberViewModel
import ir.mehrdad32.jobber.data.JobRow
import ir.mehrdad32.jobber.data.ApplicationRow
import ir.mehrdad32.jobber.domain.*
import ir.mehrdad32.jobber.domain.GeoState
import ir.mehrdad32.jobber.domain.GeoEstimate
import ir.mehrdad32.jobber.domain.sourceLabel
import ir.mehrdad32.jobber.domain.needsEnglishTranslation

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailScreen(job: JobRow, app: ApplicationRow?, detail: JobberViewModel.DetailState,
    jalali: Boolean, translation: JobberViewModel.TranslationState,
    translate: () -> Unit, shareText: (String) -> Unit, askChatGPT: (String) -> Unit,
    geo: GeoState, estimate: GeoEstimate?, mapLocation: () -> Unit, config: SearchConfig,
    companyRule: CompanyRule, editCompanyRule: () -> Unit,
    reminder: JobReminder?, editReminder: () -> Unit,
    back: () -> Unit, reload: () -> Unit, bookmark: () -> Unit,
    apply: () -> Unit, open: () -> Unit, share: () -> Unit) {
    val state = detail.takeIf { it.key == job.key }
    val c = MaterialTheme.colorScheme
    val tr = translation.takeIf { it.key == job.key }
    val translated = tr?.takeIf { it.show }?.result
    val info = state?.result
    val companyName = info?.companyName?.takeIf { it.isNotBlank() } ?: job.company
    val canTranslate = listOf(job.title, info?.description.orEmpty(), info?.requirements.orEmpty()).any(::needsEnglishTranslation)
    val fields = info?.fields.orEmpty().filterNot { isMissingDisplay(it.second) }
    val hasSalary = job.salaryMin != null || job.salaryMax != null
    val deadline = job.daysLeft?.let { "$it روز باقی‌مانده (آخرین دریافت)" }
        ?: fields.firstOrNull { it.first == "مهلت آگهی" }?.second?.let { "مهلت: ${JobDates.posted(it, jalali)}" }

    val rawText = listOf(job.title, info?.description.orEmpty(), info?.requirements.orEmpty()).filter { it.isNotBlank() }.joinToString("\n\n")
    Scaffold(containerColor = c.background, topBar = {
        TopAppBar(title = { JobText("جزئیات فرصت", style = MaterialTheme.typography.titleMedium) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background),
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "بازگشت") } },
            actions = {
                IconButton(onClick = bookmark) { Icon(if (job.bookmarked) Icons.Default.Star else Icons.Default.FavoriteBorder,
                    if (job.bookmarked) "حذف ذخیره" else "ذخیره", tint = if (job.bookmarked) c.primary else c.onSurfaceVariant) }
                IconButton(onClick = editReminder) { Icon(painterResource(R.drawable.ic_reminder_notification), "یادآوری", tint = if (reminder != null) c.primary else c.onSurfaceVariant) }
                IconButton(onClick = share) { Icon(Icons.Default.Share, "اشتراک‌گذاری") }
            })
    }, bottomBar = {
        Surface(color = c.surface, tonalElevation = 0.dp) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = open, enabled = job.url.isNotBlank(), modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)) { JobText("آگهی اصلی") }
                Button(onClick = apply, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                    JobText(if (app == null) "ثبت درخواست" else "پیگیری درخواست")
                }
            }
        }
    }) { inset ->
        LazyColumn(Modifier.fillMaxSize().padding(inset), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "summary") {
                DetailCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JobText(translated?.title ?: job.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Column(Modifier.weight(0.65f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            JobText(companyName.ifBlank { "کارفرما نامشخص" }, style = MaterialTheme.typography.labelLarge)
                            SourceChip(job.source)
                            if (job.company.isNotBlank()) CompanyRuleButton(companyRule, editCompanyRule)
                        }
                    }
                    HorizontalDivider(color = c.outlineVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (hasSalary) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            JobText("حقوق ماهانه", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                            JobText(salaryLabel(job), style = MaterialTheme.typography.titleMedium, color = valueColor(salaryBand(job.salaryMin, job.salaryMax, config)))
                        }
                        Column(Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            GeoLocationLine(job, estimate, geo, mapLocation, showMapping = true)
                            JobText(if (job.posted.isBlank()) "انتشار نامشخص" else "انتشار: ${JobDates.posted(job.posted, jalali)}", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                            deadline?.let { JobText(it, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant) }
                        }
                    }
                    if (reminder != null) TextButton(onClick = editReminder) {
                        JobText("${reminder.kind.fa} · ${JobDates.format(reminder.at, jalali)}", color = c.primary)
                    }
                    if (job.expired) MetaChip("منقضی")
                    app?.let { ApplicationChip(it.stage) }
                    if (job.detailOpenCount > 0 || job.originalClickCount > 0) {
                        JobText("بازدید جزئیات: ${job.detailOpenCount} · کلیک آگهی اصلی: ${job.originalClickCount}",
                            style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                }
            }
            if (state == null || state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            state?.error?.let { error -> item {
                DetailCard {
                    JobText("جزئیات آنلاین دریافت نشد", style = MaterialTheme.typography.titleSmall, color = c.error)
                    JobText(error, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    TextButton(onClick = reload) { JobText("تلاش مجدد") }
                }
            } }
            if (info != null || job.workType.isNotBlank()) item(key = "facts") {
                DetailCard {
                    val levelLabel = when {
                        fields.any { it.first == "سطح شغلی" } -> "سطح شغلی"
                        fields.any { it.first == "حداقل سابقه کار" } -> "حداقل سابقه کار"
                        else -> "سطح شغلی"
                    }
                    val primary = listOf("اندازه شرکت", "نوع همکاری", levelLabel)
                    val secondary = listOf("جنسیت", "وب‌سایت شرکت")
                    fun value(label: String) = fields.firstOrNull { it.first == label }?.second
                        ?: if (label == "نوع همکاری") workLabel(job) else "نامشخص"
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        primary.forEach { label ->
                            val v = value(label)
                            Fact(label, v, Modifier.weight(1f), if (label == "اندازه شرکت") companyBand(v, config) else ValueBand.NEUTRAL)
                        }
                    }
                    HorizontalDivider(color = c.outlineVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        secondary.forEach { label -> Fact(label, value(label), Modifier.weight(if (label == "وب‌سایت شرکت") 2f else 1f)) }
                    }
                    fields.firstOrNull { it.first == "مزایا" }?.let { (_, benefits) -> Fact("مزایا", benefits, Modifier.fillMaxWidth()) }
                    val rest = fields.filter { it.first !in primary + secondary + listOf("مزایا", "مهلت آگهی") }
                    rest.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (label, v) -> Fact(label, v, Modifier.weight(1f)) }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            if (!info?.companyDescription.isNullOrBlank()) item(key = "company-description") {
                DetailCard {
                    JobText("معرفی شرکت", style = MaterialTheme.typography.titleMedium)
                    JobText(info?.companyDescription.orEmpty(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium)
                }
            }
            item(key = "description") {
                DetailCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        JobText("شرح شغلی", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (canTranslate && state?.loading == false) {
                            IconButton(onClick = translate, enabled = tr?.loading != true) {
                                Icon(painterResource(R.drawable.ic_translate),
                                    if (tr?.show == true) "نمایش متن اصلی" else "ترجمه به فارسی",
                                    tint = if (tr?.show == true) c.primary else c.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { askChatGPT(analysisPrompt(job, info, jalali)) }) {
                            Icon(painterResource(R.drawable.ic_robot), "تحلیل آگهی با هوش مصنوعی", tint = c.primary)
                        }
                    }
                    if (tr?.loading == true) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        JobText("در حال آماده‌سازی مدل و ترجمه…", style = MaterialTheme.typography.labelSmall)
                    }
                    tr?.error?.let {
                        JobText("ترجمه ناموفق: $it", style = MaterialTheme.typography.labelSmall, color = c.error)
                        TextButton(onClick = { shareText(rawText) }) { JobText("ارسال متن به مترجم دیگر") }
                    }
                    if (translated != null) JobText("ترجمه ماشینی با Google Translate · متن اصلی ملاک است",
                        style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    if (!info?.description.isNullOrBlank())
                        JobText(translated?.description ?: info?.description.orEmpty(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium)
                    else if (state?.loading == false) JobText("شرح شغل در دسترس نیست.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    if (!info?.requirements.isNullOrBlank()) {
                        HorizontalDivider(color = c.outlineVariant)
                        JobText("شرایط احراز", style = MaterialTheme.typography.titleMedium)
                        JobText(translated?.requirements ?: info?.requirements.orEmpty(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (job.source == "manual") item { JobText("این موقعیت به‌صورت دستی ثبت شده است.", color = c.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier, band: ValueBand = ValueBand.NEUTRAL) {
    val isWebsite = label == "وب‌سایت شرکت"
    val website = if (isWebsite) companyWebsiteUrl(value) else null
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        JobText(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        val valueModifier = if (website != null) Modifier.fillMaxWidth().clickable {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(website)).addCategory(Intent.CATEGORY_BROWSABLE)
            runCatching { context.startActivity(intent) }.onFailure {
                Toast.makeText(context, "باز کردن وب‌سایت ممکن نیست", Toast.LENGTH_SHORT).show()
            }
        } else Modifier.fillMaxWidth()
        val style = if (website != null) MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.Underline)
            else MaterialTheme.typography.bodyMedium
        JobText(value, valueModifier, style = style,
            color = if (website != null) MaterialTheme.colorScheme.primary else valueColor(band), localizeDigits = !isWebsite)
    }
}

@Composable
private fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

internal fun analysisPrompt(job: JobRow, info: JobDetails?, jalali: Boolean): String = buildString {
    appendLine("این فرصت شغلی برای من مناسب است؟")
    appendLine("لطفاً مسئولیت‌ها، شرایط احراز، اختیارات، حقوق، محل کار، ریسک‌ها و ارزش ارسال رزومه را بررسی کن. اگر اطلاعات کافی از سابقه و اهداف شغلی من داری، میزان تطابق را هم ارزیابی کن؛ در غیر این صورت اطلاعات شخصی یا شغلی مرا حدس نزن.")
    appendLine()
    appendLine("عنوان: ${job.title}")
    appendLine("شرکت: ${info?.companyName?.takeIf { it.isNotBlank() } ?: job.company}")
    appendLine("منبع: ${sourceLabel(job.source)}")
    appendLine("لینک: ${job.url}")
    appendLine("محل: ${listOf(job.city, job.region).filter { it.isNotBlank() }.joinToString("، ")}")
    appendLine("حقوق: ${salaryLabel(job)}")
    appendLine("نوع همکاری: ${workLabel(job)}")
    if (job.posted.isNotBlank()) appendLine("انتشار: ${JobDates.posted(job.posted, jalali)}")
    job.daysLeft?.let { appendLine("روز باقی‌مانده در آخرین دریافت: $it") }
    info?.fields?.forEach { (label, value) -> appendLine("$label: $value") }
    if (!info?.companyDescription.isNullOrBlank()) appendLine("\nمعرفی شرکت:\n${info?.companyDescription}")
    if (!info?.description.isNullOrBlank()) appendLine("\nشرح شغل:\n${info?.description}")
    if (!info?.requirements.isNullOrBlank()) appendLine("\nشرایط احراز:\n${info?.requirements}")
    if (info == null) appendLine("جزئیات تکمیلی در زمان ارسال دریافت نشده است.")
}
