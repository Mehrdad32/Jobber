package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.mehrdad32.jobber.BuildConfig
import ir.mehrdad32.jobber.JobberViewModel
import ir.mehrdad32.jobber.domain.sourceLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun NetworkDiagnosticsDialog(vm: JobberViewModel, scanBusy: Boolean, close: () -> Unit, share: (String) -> Unit) {
    val events by vm.networkEvents.collectAsStateWithLifecycle()
    val busy by vm.probeSource.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf("scan") }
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
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    JobText("عیب‌یابی شبکه", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = close) { Icon(Icons.Default.Close, "بستن") }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (vm.diagnosticSources + "all").forEach { id ->
                        FilterChip(selected = selected == id, onClick = { selected = id },
                            label = { JobText(when (id) { "all" -> "همه"; "scan" -> "خلاصه پایش"; else -> sourceLabel(id) }) })
                    }
                }
                Button(onClick = { vm.probeProvider(selected) }, enabled = selected != "all" && selected != "scan" && busy == null && !scanBusy,
                    modifier = Modifier.fillMaxWidth()) { JobText("تست لیست و جزئیات") }
                if (busy != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    JobText("در حال تست: ${sourceLabel(busy.orEmpty())}")
                } else if (scanBusy) JobText("ابتدا پایش جاری را به پایان برسانید.")
                HorizontalDivider()
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        JobText("تست صفحه اول تهران و جزئیات اولین آگهی، بدون فیلتر شغلی یا ذخیره آگهی. آخرین ۱۲۰ رخداد در حافظه موقت؛ بدون هدر، بدنه و مقدار پارامترها. زمان HTTP تا دریافت هدر پاسخ است.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (visible.isEmpty()) item { JobText("هنوز رخدادی برای این منبع ثبت نشده است.") }
                    items(visible.asReversed()) { event ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HorizontalDivider()
                            JobText("${time(event.timestamp)} · ${if (event.source == "scan") "خلاصه پایش" else sourceLabel(event.source)} · ${event.stage}",
                                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, localizeDigits = false)
                            JobText(event.summary + (event.durationMs?.let { " · $it ms" } ?: ""), localizeDigits = false)
                            event.endpoint?.let { JobText(it, style = MaterialTheme.typography.bodySmall, localizeDigits = false) }
                        }
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { share(report()) }, enabled = visible.isNotEmpty()) { JobText("اشتراک گزارش") }
                    TextButton(onClick = { vm.clearNetworkDiagnostics() }, enabled = busy == null && !scanBusy && events.isNotEmpty()) { JobText("پاک کردن") }
                }
            }
        }
    }
}
