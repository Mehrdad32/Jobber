package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.mehrdad32.jobber.BuildConfig
import ir.mehrdad32.jobber.JobberViewModel
import ir.mehrdad32.jobber.domain.sourceLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NetworkDiagnosticsDialog(vm: JobberViewModel, scanBusy: Boolean, close: () -> Unit, share: (String) -> Unit) {
    val events by vm.networkEvents.collectAsStateWithLifecycle()
    val busy by vm.probeSource.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf("quera") }
    val visible = events.filter { selected == "all" || it.source == selected }
    val date = remember { SimpleDateFormat("HH:mm:ss", Locale.ROOT) }
    fun time(value: Long) = date.format(Date(value))
    val report = {
        buildString {
            appendLine("Jobber ${BuildConfig.VERSION_NAME} | Network diagnostics | ${if (selected == "all") "All" else selected}")
            visible.forEach { e ->
                appendLine("${time(e.timestamp)} | ${e.source} | ${e.stage} | ${e.summary} | ${e.durationMs?.let { "$it ms" }.orEmpty()}")
                e.endpoint?.let { appendLine(it) }
            }
        }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { JobText("عیب‌یابی شبکه") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JobText("تست واقعی صفحه اول تهران و جزئیات اولین آگهی، بدون فیلتر شغلی و بدون ذخیره آگهی‌ها.",
                    style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (vm.diagnosticSources + "all").forEach { id ->
                        FilterChip(selected = selected == id, onClick = { selected = id },
                            label = { JobText(if (id == "all") "همه" else sourceLabel(id)) })
                    }
                }
                Button(onClick = { vm.probeProvider(selected) }, enabled = selected != "all" && busy == null && !scanBusy,
                    modifier = Modifier.fillMaxWidth()) { JobText("تست لیست و جزئیات") }
                if (busy != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    JobText("در حال تست: ${sourceLabel(busy.orEmpty())}")
                } else if (scanBusy) JobText("ابتدا پایش جاری را به پایان برسانید.")
                JobText("آخرین ۱۲۰ رخداد در حافظه موقت برنامه؛ بدون هدر، بدنه یا مقدار پارامترها. زمان HTTP تا دریافت هدر پاسخ است.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (visible.isEmpty()) JobText("هنوز رخدادی برای این منبع ثبت نشده است.")
                visible.asReversed().forEach { event ->
                    HorizontalDivider()
                    JobText("${time(event.timestamp)} · ${sourceLabel(event.source)} · ${event.stage}",
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, localizeDigits = false)
                    JobText(event.summary + (event.durationMs?.let { " · $it ms" } ?: ""), localizeDigits = false)
                    event.endpoint?.let { JobText(it, style = MaterialTheme.typography.bodySmall, localizeDigits = false) }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { JobText("بستن") } },
        dismissButton = {
            Row {
                TextButton(onClick = { share(report()) }, enabled = visible.isNotEmpty()) { JobText("اشتراک گزارش") }
                TextButton(onClick = { vm.clearNetworkDiagnostics() }, enabled = busy == null && !scanBusy && events.isNotEmpty()) { JobText("پاک کردن") }
            }
        }
    )
}
