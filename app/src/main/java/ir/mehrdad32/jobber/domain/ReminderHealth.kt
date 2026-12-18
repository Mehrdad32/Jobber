package ir.mehrdad32.jobber.domain

import java.util.Locale

internal data class ReminderHealth(
    val notifications: Boolean, val exact: Boolean, val batteryExempt: Boolean,
    val backgroundRestricted: Boolean?, val powerSave: Boolean,
    val next: Long?, val scheduledFor: Long, val scheduleMode: String, val lastReceiver: Long,
    val lastExpected: Long, val lastPosted: Long, val lastDeliveryReason: String,
    val testDue: Long, val testReceived: Long, val testMode: String, val testPosted: Boolean
)

internal fun manufacturerGuide(manufacturer: String, brand: String): String {
    val name = "$manufacturer $brand".lowercase(Locale.ROOT)
    return when {
        listOf("xiaomi", "poco", "redmi").any { it in name } ->
            "Xiaomi / POCO / Redmi: در اطلاعات برنامه، Battery saver را روی No restrictions بگذارید؛ Background autostart را در تنظیمات برنامه‌ها فعال کنید. در صورت وجود، Jobber را در Recent apps قفل کنید."
        "samsung" in name ->
            "Samsung: Settings → Battery → Background usage limits؛ Jobber را از Sleeping و Deep sleeping apps خارج کنید. در صورت وجود، آن را به Never sleeping apps اضافه کنید."
        listOf("oppo", "realme", "oneplus").any { it in name } ->
            "OPPO / realme / OnePlus: در App info → Battery usage، اجرای پس‌زمینه را مجاز کنید؛ در صورت وجود Auto launch را فعال کنید."
        listOf("huawei", "honor").any { it in name } ->
            "Huawei / HONOR: Battery → App launch؛ در صورت وجود مدیریت دستی Jobber، Auto-launch و Run in background را فعال کنید."
        listOf("vivo", "iqoo").any { it in name } ->
            "vivo / iQOO: در Battery یا iManager، Background power consumption و Autostart را برای Jobber بررسی کنید."
        "google" in name || "pixel" in name || "motorola" in name ->
            "Pixel / Motorola: App info → App battery usage؛ در صورت نیاز اجازه استفاده پس‌زمینه یا حالت Unrestricted را فعال کنید."
        else -> "در اطلاعات برنامه، Battery usage و Background activity را بررسی کنید. اگر سازنده گزینه Auto-start دارد، آن را برای Jobber بررسی کنید."
    }
}
