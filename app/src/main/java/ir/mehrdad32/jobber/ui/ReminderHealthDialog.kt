package ir.mehrdad32.jobber.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.mehrdad32.jobber.data.ReminderStore
import ir.mehrdad32.jobber.domain.manufacturerGuide

@Composable
internal fun ReminderHealthDialog(store: ReminderStore, jalali: Boolean, close: () -> Unit,
    requestNotification: () -> Unit, share: (String) -> Unit) {
    val context = LocalContext.current
    val revision by store.healthRevision.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    val health = remember(revision, refresh) { store.health() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun settings(action: String, appUri: Boolean = false, channel: Boolean = false) {
        val intent = Intent(action)
        if (appUri) intent.data = Uri.parse("package:" + context.packageName)
        if (channel) {
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            intent.putExtra(Settings.EXTRA_CHANNEL_ID, ReminderStore.CHANNEL_ID)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + context.packageName))) }
        }
    }
    fun fmt(at: Long): String = if (at > 0) JobDates.format(at, jalali) else "ثبت نشده"
    val delay = if (health.lastExpected > 0 && health.lastPosted > 0)
        "${(health.lastPosted - health.lastExpected) / 1000} ثانیه" else "—"
    val testDelay = if (health.testDue > 0 && health.testReceived > 0)
        "${(health.testReceived - health.testDue) / 1000} ثانیه" else "—"
    val testRunning = health.testDue > 0 && health.testReceived == 0L
    val report = """
        Jobber reminder health
        Android API=${Build.VERSION.SDK_INT}; manufacturer=${Build.MANUFACTURER}; brand=${Build.BRAND}; model=${Build.MODEL}
        notifications=${health.notifications}; exact=${health.exact}; batteryExempt=${health.batteryExempt}
        backgroundRestricted=${health.backgroundRestricted}; powerSave=${health.powerSave}
        next=${health.next}; scheduledFor=${health.scheduledFor}; mode=${health.scheduleMode}
        lastReceiver=${health.lastReceiver}; expected=${health.lastExpected}; posted=${health.lastPosted}; reason=${health.lastDeliveryReason}; delay=$delay
        testDue=${health.testDue}; testReceived=${health.testReceived}; testMode=${health.testMode}; testPosted=${health.testPosted}; testDelay=$testDelay
    """.trimIndent()
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JobText("سلامت یادآوری‌ها", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = close) { Icon(Icons.Default.Close, "بستن") }
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobText("${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}", style = MaterialTheme.typography.titleMedium)
                    HealthLine("اعلان و کانال یادآوری", health.notifications, if (health.notifications) "مجاز" else "غیرفعال")
                    if (!health.notifications) {
                        TextButton(onClick = requestNotification) { JobText("مجوز اعلان") }
                        TextButton(onClick = { settings(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, channel = true) }) { JobText("تنظیم کانال اعلان") }
                    }
                    HealthLine("زمان‌بندی دقیق", health.exact, if (health.exact) "مجاز" else "غیردقیق؛ ممکن است دیر برسد")
                    if (!health.exact && Build.VERSION.SDK_INT >= 31) OutlinedButton(onClick = {
                        settings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri = true)
                    }) { JobText("تنظیم مجوز Alarms & reminders") }
                    HealthLine("معافیت بهینه‌سازی باتری", health.batteryExempt, if (health.batteryExempt) "فعال" else "معاف نیست؛ الزاماً خطا نیست")
                    HealthLine("اجرای پس‌زمینه", health.backgroundRestricted?.not(),
                        when (health.backgroundRestricted) { true -> "محدود"; false -> "محدودیت استاندارد گزارش نشده"; null -> "قابل تشخیص نیست" })
                    HealthLine("حالت ذخیره باتری", !health.powerSave, if (health.powerSave) "فعال" else "خاموش")
                    OutlinedButton(onClick = { settings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri = true) }) { JobText("اطلاعات و تنظیمات برنامه") }
                    OutlinedButton(onClick = { settings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }) { JobText("تنظیم بهینه‌سازی باتری") }
                    HorizontalDivider()
                    JobText("راهنمای مخصوص سازنده", style = MaterialTheme.typography.titleMedium)
                    JobText(manufacturerGuide(Build.MANUFACTURER, Build.BRAND))
                    JobText("مسیر منوها بسته به نسخه سیستم متفاوت است. وضعیت Auto-start و قفل برنامه از API عمومی اندروید قابل تشخیص نیست؛ دستی بررسی کنید.",
                        style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    JobText("آخرین زمان‌بندی و اجرا", style = MaterialTheme.typography.titleMedium)
                    JobText("یادآوری بعدی: ${fmt(health.next ?: 0)}")
                    JobText("زمان ثبت‌شده آلارم: ${fmt(health.scheduledFor)} · ${health.scheduleMode}")
                    JobText("آخرین اجرای Receiver: ${fmt(health.lastReceiver)}")
                    JobText("زمان مورد انتظار: ${fmt(health.lastExpected)}")
                    JobText("زمان ثبت اعلان در سیستم: ${fmt(health.lastPosted)}")
                    JobText("تأخیر: $delay · مسیر: ${health.lastDeliveryReason.ifBlank { "—" }}")
                    JobText("ثبت اعلان به معنی دیده‌شدن یا شنیده‌شدن توسط کاربر نیست.", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    JobText("تست مستقل پس‌زمینه", style = MaterialTheme.typography.titleMedium)
                    JobText("تست دو دقیقه‌ای؛ با Home خارج شوید و صفحه را خاموش کنید. Force stop نکنید. این تست آگهی یا یادآوری واقعی ایجاد نمی‌کند.")
                    Button(onClick = { store.startTest() }, enabled = health.notifications && !testRunning, modifier = Modifier.fillMaxWidth()) { JobText("شروع تست ۲ دقیقه‌ای") }
                    if (health.testDue > 0) {
                        JobText("زمان تست: ${fmt(health.testDue)} · ${health.testMode}")
                        JobText(if (testRunning) "در انتظار اجرای Receiver" else "اجرای Receiver: ${fmt(health.testReceived)} · تأخیر: $testDelay")
                        if (!testRunning) JobText("ثبت اعلان آزمایشی: ${if (health.testPosted) "موفق" else "ناموفق"}")
                        TextButton(onClick = { store.cancelTest() }) { JobText(if (testRunning) "لغو تست" else "پاک کردن نتیجه تست") }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { refresh++ }) { JobText("بررسی مجدد") }
                    TextButton(onClick = { share(report) }) { JobText("اشتراک گزارش") }
                }
            }
        }
    }
}

@Composable
private fun HealthLine(label: String, okay: Boolean?, value: String) {
    Column(Modifier.fillMaxWidth()) {
        JobText(label, style = MaterialTheme.typography.labelLarge)
        JobText(value, color = when (okay) {
            true -> MaterialTheme.colorScheme.primary
            false -> MaterialTheme.colorScheme.error
            null -> MaterialTheme.colorScheme.onSurfaceVariant
        })
    }
}
