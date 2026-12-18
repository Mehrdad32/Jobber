package ir.mehrdad32.jobber.data

import android.Manifest
import android.app.AlarmManager
import android.app.ActivityManager
import android.os.PowerManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import ir.mehrdad32.jobber.MainActivity
import ir.mehrdad32.jobber.R
import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** All reminders are local. One next-due alarm avoids collisions and excessive scheduling. */
internal class ReminderStore private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("jobber_reminders_v1", Context.MODE_PRIVATE)
    private val alarms = requireNotNull(context.getSystemService(AlarmManager::class.java))
    private val notifications = requireNotNull(context.getSystemService(NotificationManager::class.java))
    private val _state = MutableStateFlow(load())
    val state = _state.asStateFlow()
    private val _healthRevision = MutableStateFlow(0L)
    val healthRevision = _healthRevision.asStateFlow()
    private fun changed() { _healthRevision.value += 1 }

    fun canExact(): Boolean = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    fun health(): ReminderHealth {
        val power = requireNotNull(context.getSystemService(PowerManager::class.java))
        val activity = requireNotNull(context.getSystemService(ActivityManager::class.java))
        return ReminderHealth(canNotify(), canExact(), power.isIgnoringBatteryOptimizations(context.packageName),
            if (Build.VERSION.SDK_INT >= 28) activity.isBackgroundRestricted else null,
            power.isPowerSaveMode, nextReminderTime(_state.value), prefs.getLong("scheduledFor", 0),
            prefs.getString("scheduleMode", "none").orEmpty(), prefs.getLong("lastReceiver", 0),
            prefs.getLong("lastExpected", 0), prefs.getLong("lastPosted", 0),
            prefs.getString("lastDeliveryReason", "").orEmpty(), prefs.getLong("testDue", 0),
            prefs.getLong("testReceived", 0), prefs.getString("testMode", "none").orEmpty(),
            prefs.getBoolean("testPosted", false))
    }

    private fun setAlarm(at: Long, pending: PendingIntent): String {
        if (canExact()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                return "exact"
            } catch (_: SecurityException) { /* Permission changed between check and call. */ }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        return "inexact"
    }

    private fun testIntent(): PendingIntent = PendingIntent.getBroadcast(context, 1,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_TEST),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    @Synchronized fun startTest() {
        if (!canNotify()) return
        val target = System.currentTimeMillis() + 120_000L
        alarms.cancel(testIntent())
        val mode = setAlarm(target, testIntent())
        prefs.edit().putLong("testDue", target).putLong("testReceived", 0).putBoolean("testPosted", false)
            .putString("testMode", mode).commit()
        notifications.cancel("diagnostic_test", NOTIFICATION_ID)
        changed()
    }

    @Synchronized fun cancelTest() {
        alarms.cancel(testIntent())
        prefs.edit().remove("testDue").remove("testReceived").remove("testMode").remove("testPosted").commit()
        notifications.cancel("diagnostic_test", NOTIFICATION_ID)
        changed()
    }

    @Synchronized fun deliverTest() {
        val due = prefs.getLong("testDue", 0)
        if (due <= 0 || prefs.getLong("testReceived", 0) > 0) return
        val now = System.currentTimeMillis()
        val posted = canNotify() && runCatching {
            notifications.notify("diagnostic_test", NOTIFICATION_ID, Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_reminder_notification).setContentTitle("تست یادآوری Jobber")
                .setContentText("آلارم آزمایشی اجرا شد").setAutoCancel(true).build())
        }.isSuccess
        prefs.edit().putLong("testReceived", now).putBoolean("testPosted", posted).commit()
        changed()
    }

    @Synchronized fun restoreTest() {
        val due = prefs.getLong("testDue", 0)
        if (due > 0 && prefs.getLong("testReceived", 0) == 0L && canNotify()) {
            val mode = setAlarm(maxOf(due, System.currentTimeMillis() + 1000), testIntent())
            prefs.edit().putString("testMode", mode).commit()
        }
        changed()
    }

    private fun load(): List<JobReminder> {
        val array = runCatching { JSONArray(prefs.getString("items", "[]") ?: "[]") }.getOrDefault(JSONArray())
        return (0 until array.length()).mapNotNull { i ->
            runCatching {
                val o = array.getJSONObject(i)
                JobReminder(o.getString("jobKey"), o.getString("title"), o.optString("company"),
                    ReminderKind.valueOf(o.getString("kind")), o.getLong("at"),
                    o.optString("note"), o.optBoolean("notified"))
            }.getOrNull()?.takeIf { it.jobKey.isNotBlank() && it.at > 0 }
        }.distinctBy { it.jobKey }.sortedBy { it.at }
    }

    private fun persist(items: List<JobReminder>) {
        val array = JSONArray()
        items.forEach { r -> array.put(JSONObject().put("jobKey", r.jobKey).put("title", r.title)
            .put("company", r.company).put("kind", r.kind.name).put("at", r.at)
            .put("note", r.note).put("notified", r.notified)) }
        check(prefs.edit().putString("items", array.toString()).commit()) { "ذخیره یادآوری ناموفق بود" }
        _state.value = items.sortedBy { it.at }
    }

    @Synchronized fun save(reminder: JobReminder) {
        require(reminder.at > System.currentTimeMillis() && reminder.jobKey.isNotBlank()) { "زمان یادآوری باید در آینده باشد" }
        persist(_state.value.filterNot { it.jobKey == reminder.jobKey } + reminder.copy(notified = false))
        notifications.cancel(reminder.jobKey, NOTIFICATION_ID)
        schedule()
    }

    @Synchronized fun remove(key: String) {
        persist(_state.value.filterNot { it.jobKey == key })
        notifications.cancel(key, NOTIFICATION_ID)
        schedule()
    }

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_ALARM),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun ensureChannel() {
        notifications.createNotificationChannel(NotificationChannel(CHANNEL_ID, "یادآوری استخدام",
            NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "پیگیری درخواست‌ها و مصاحبه‌های ثبت‌شده در Jobber"
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
    }

    fun canNotify(): Boolean {
        ensureChannel()
        return (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    @Synchronized fun schedule() {
        val pending = alarmIntent()
        alarms.cancel(pending)
        val next = nextReminderTime(_state.value)
        val mode = if (!canNotify()) "notifications_disabled" else if (next == null) "none"
            else setAlarm(maxOf(next, System.currentTimeMillis() + 1000), pending)
        prefs.edit().putLong("scheduledFor", if (mode == "exact" || mode == "inexact") next ?: 0L else 0L)
            .putString("scheduleMode", mode).commit()
        changed()
    }

    @Synchronized fun deliverDue(reason: String = "alarm") {
        val now = System.currentTimeMillis()
        if (reason == "alarm") {
            prefs.edit().putLong("lastReceiver", now).commit()
            changed()
        }
        if (!canNotify()) { schedule(); return }
        val due = dueReminders(_state.value, now)
        if (due.isNotEmpty()) prefs.edit().putLong("lastExpected", due.first().at)
            .putString("lastDeliveryReason", reason).putLong("lastPosted", 0).commit()
        val delivered = mutableSetOf<String>()
        for (r in due) {
            val launch = Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN).setData(Uri.Builder().scheme("jobber").authority("reminder").appendPath(r.jobKey).build())
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val open = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val public = Notification.Builder(context, CHANNEL_ID).setSmallIcon(R.drawable.ic_reminder_notification)
                .setContentTitle("Jobber").setContentText("یک یادآوری استخدام دارید").build()
            val n = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_reminder_notification)
                .setContentTitle(r.kind.fa)
                .setContentText(listOf(r.company, r.title).filter(String::isNotBlank).joinToString(" · "))
                .setStyle(Notification.BigTextStyle().bigText(listOf(r.company, r.title).filter(String::isNotBlank).joinToString(" · ")))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(public)
                .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true).build()
            if (runCatching { notifications.notify(r.jobKey, NOTIFICATION_ID, n) }.isSuccess) delivered.add(r.jobKey)
        }
        if (delivered.isNotEmpty()) {
            persist(_state.value.map { if (it.jobKey in delivered) it.copy(notified = true) else it })
            prefs.edit().putLong("lastPosted", System.currentTimeMillis()).commit()
        }
        changed()
        // Avoid a tight alarm retry loop on notification failure. Resume/boot can retry.
        if (delivered.size == due.size) schedule()
    }

    companion object {
        const val ACTION_ALARM = "ir.mehrdad32.jobber.REMINDER_ALARM"
        const val ACTION_OPEN = "ir.mehrdad32.jobber.OPEN_REMINDER"
        const val ACTION_TEST = "ir.mehrdad32.jobber.REMINDER_TEST"
        const val CHANNEL_ID = "jobber_reminders"
        private const val NOTIFICATION_ID = 101
        @Volatile private var instance: ReminderStore? = null
        fun get(context: Context): ReminderStore = instance ?: synchronized(this) {
            instance ?: ReminderStore(context.applicationContext).also { instance = it }
        }
    }
}

/** Receives only explicit app alarms and system boot/time-change broadcasts. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = ReminderStore.get(context)
        when (intent.action) {
            ReminderStore.ACTION_ALARM -> store.deliverDue()
            ReminderStore.ACTION_TEST -> store.deliverTest()
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                store.schedule()
                store.restoreTest()
            }
        }
    }
}
