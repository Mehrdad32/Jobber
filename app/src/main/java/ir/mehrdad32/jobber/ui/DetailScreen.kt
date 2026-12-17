package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.JobberViewModel
import ir.mehrdad32.jobber.data.JobRow
import ir.mehrdad32.jobber.data.ApplicationRow
import ir.mehrdad32.jobber.domain.sourceLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailScreen(job: JobRow, app: ApplicationRow?, detail: JobberViewModel.DetailState,
    jalali: Boolean, back: () -> Unit, reload: () -> Unit, bookmark: () -> Unit,
    apply: () -> Unit, open: () -> Unit, share: () -> Unit) {
    val state = detail.takeIf { it.key == job.key }
    val c = MaterialTheme.colorScheme
    Scaffold(containerColor = c.background, topBar = {
        TopAppBar(title = { Text("جزئیات فرصت", style = MaterialTheme.typography.titleLarge) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background),
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.Default.KeyboardArrowRight, "بازگشت") } },
            actions = {
                IconButton(onClick = bookmark) { Icon(if (job.bookmarked) Icons.Default.Star else Icons.Default.FavoriteBorder,
                    if (job.bookmarked) "حذف ذخیره" else "ذخیره", tint = if (job.bookmarked) c.primary else c.onSurfaceVariant) }
                IconButton(onClick = share) { Icon(Icons.Default.Share, "اشتراک‌گذاری") }
            })
    }, bottomBar = {
        Surface(color = c.surface, tonalElevation = 0.dp) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = open, enabled = job.url.isNotBlank(), modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)) { Text("آگهی اصلی") }
                Button(onClick = apply, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                    Text(if (app == null) "ثبت درخواست" else "پیگیری درخواست")
                }
            }
        }
    }) { inset ->
        LazyColumn(Modifier.fillMaxSize().padding(inset), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                DetailCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CompanyMark(job.company)
                        Column(Modifier.weight(1f)) {
                            Text(job.company.ifBlank { "کارفرما نامشخص" }, style = MaterialTheme.typography.titleMedium)
                            Text(sourceLabel(job.source), color = c.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text(job.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(listOf(job.city, job.region).filter { it.isNotBlank() }.joinToString("، ").ifBlank { "محل نامشخص" },
                        color = c.onSurfaceVariant)
                    Surface(color = c.primaryContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("حقوق ماهانه", style = MaterialTheme.typography.labelMedium, color = c.onPrimaryContainer)
                            Text(salaryLabel(job), style = MaterialTheme.typography.titleLarge, color = c.onPrimaryContainer)
                        }
                    }
                    if (job.posted.isNotBlank()) Text("انتشار: ${JobDates.posted(job.posted, jalali)}", color = c.onSurfaceVariant)
                    job.daysLeft?.let { Text("مهلت باقی‌مانده در آخرین دریافت: $it روز", style = MaterialTheme.typography.bodySmall) }
                    if (job.remote) MetaChip("دورکاری", true)
                    if (job.expired) MetaChip("منقضی")
                    app?.let { ApplicationChip(it.stage) }
                }
            }
            if (state == null || state.loading) item {
                DetailCard {
                    Text("دریافت اطلاعات تکمیلی", style = MaterialTheme.typography.titleSmall)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            state?.error?.let { error -> item {
                DetailCard {
                    Text("جزئیات آنلاین دریافت نشد", style = MaterialTheme.typography.titleMedium, color = c.error)
                    Text("اطلاعات ذخیره‌شده بالا در دسترس است.", style = MaterialTheme.typography.bodySmall)
                    Text(error, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    OutlinedButton(onClick = reload) { Text("تلاش مجدد") }
                }
            } }
            state?.result?.let { result ->
                if (result.fields.isNotEmpty()) item {
                    DetailCard {
                        Text("مشخصات موقعیت", style = MaterialTheme.typography.titleLarge)
                        result.fields.forEachIndexed { index, (label, value) ->
                            if (index > 0) HorizontalDivider(color = c.outlineVariant)
                            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                            Text(if (label == "مهلت آگهی") JobDates.posted(value, jalali) else value,
                                style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                if (result.description.isNotBlank()) item {
                    DetailCard {
                        Text("شرح شغل", style = MaterialTheme.typography.titleLarge)
                        Text(result.description, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (result.requirements.isNotBlank()) item {
                    DetailCard {
                        Text("شرایط احراز", style = MaterialTheme.typography.titleLarge)
                        Text(result.requirements, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (result.fields.isEmpty() && result.description.isBlank() && result.requirements.isBlank()) item {
                    Text("اطلاعات تکمیلی در پاسخ منبع موجود نبود.")
                }
            }
            if (job.source == "manual") item { Text("این موقعیت به‌صورت دستی ثبت شده است.", color = c.onSurfaceVariant) }
        }
    }
}

@Composable
private fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
