package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.JobberViewModel
import ir.mehrdad32.jobber.data.JobRow
import ir.mehrdad32.jobber.data.ApplicationRow
import ir.mehrdad32.jobber.domain.sourceLabel
import ir.mehrdad32.jobber.domain.ApplicationStage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailScreen(job: JobRow, app: ApplicationRow?, detail: JobberViewModel.DetailState,
    jalali: Boolean, back: () -> Unit, reload: () -> Unit, bookmark: () -> Unit,
    apply: () -> Unit, open: () -> Unit, share: () -> Unit) {
    val state = detail.takeIf { it.key == job.key }
    Scaffold(topBar = {
        TopAppBar(title = { Text("جزئیات فرصت") }, navigationIcon = {
            TextButton(onClick = back) { Text("بازگشت") }
        }, actions = { TextButton(onClick = share) { Text("اشتراک") } })
    }, bottomBar = {
        Surface(tonalElevation = 3.dp) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = open, enabled = job.url.isNotBlank(), modifier = Modifier.weight(1f)) { Text("آگهی اصلی") }
                OutlinedButton(onClick = apply, modifier = Modifier.weight(1f)) {
                    Text(if (app == null) "ثبت درخواست" else "پیگیری")
                }
            }
        }
    }) { inset ->
        LazyColumn(Modifier.fillMaxSize().padding(inset), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(job.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(job.company.ifBlank { "کارفرما نامشخص" }, style = MaterialTheme.typography.titleMedium)
                        Text(sourceLabel(job.source), color = MaterialTheme.colorScheme.primary)
                        val place = listOf(job.city, job.region).filter { it.isNotBlank() }.joinToString("، ")
                        Text(place.ifBlank { "محل نامشخص" })
                        Text(when {
                            job.salaryMin != null && job.salaryMax != null -> "${job.salaryMin} تا ${job.salaryMax} میلیون تومان"
                            job.salaryMin != null -> "از ${job.salaryMin} میلیون تومان"
                            job.salaryMax != null -> "تا ${job.salaryMax} میلیون تومان"
                            else -> "حقوق نامشخص"
                        })
                        if (job.posted.isNotBlank()) Text("انتشار: ${JobDates.posted(job.posted, jalali)}")
                        job.daysLeft?.let { Text("مهلت باقی‌مانده در آخرین دریافت: $it روز") }
                        if (job.remote) Text("دورکاری")
                        app?.let { Text("وضعیت درخواست: ${ApplicationStage.entries.firstOrNull { s -> s.name == it.stage }?.fa ?: it.stage}") }
                        TextButton(onClick = bookmark) { Text(if (job.bookmarked) "حذف از ذخیره‌ها" else "ذخیره فرصت") }
                    }
                }
            }
            if (state == null || state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            state?.error?.let { error -> item {
                Text("جزئیات آنلاین دریافت نشد؛ اطلاعات ذخیره‌شده بالا در دسترس است.", color = MaterialTheme.colorScheme.error)
                Text(error, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = reload) { Text("تلاش مجدد") }
            } }
            state?.result?.let { result ->
                if (result.fields.isNotEmpty()) item {
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            result.fields.forEach { (label, value) ->
                                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(if (label == "مهلت آگهی") JobDates.posted(value, jalali) else value)
                            }
                        }
                    }
                }
                if (result.description.isNotBlank()) item {
                    Text("شرح شغل", style = MaterialTheme.typography.titleLarge)
                    Text(result.description)
                }
                if (result.requirements.isNotBlank()) item {
                    Text("شرایط احراز", style = MaterialTheme.typography.titleLarge)
                    Text(result.requirements)
                }
                if (result.fields.isEmpty() && result.description.isBlank() && result.requirements.isBlank()) item {
                    Text("اطلاعات تکمیلی در پاسخ منبع موجود نبود.")
                }
            }
            if (job.source == "manual") item { Text("این موقعیت به‌صورت دستی ثبت شده است.") }
        }
    }
}
