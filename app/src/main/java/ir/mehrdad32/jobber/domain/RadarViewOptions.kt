package ir.mehrdad32.jobber.domain

enum class RadarOrder(val fa: String) {
    DEFAULT("ترتیب پیش‌فرض"),
    NEAREST("نزدیک‌ترین"),
    NEW_FIRST("جدیدها اول"),
    DISCOVERED("آخرین کشف‌شده‌ها"),
    SALARY("بیشترین حقوق اعلام‌شده")
}

data class RadarViewOptions(
    val order: RadarOrder = RadarOrder.DEFAULT,
    val newOnly: Boolean = false,
    val unopenedOnly: Boolean = false,
    val notAppliedOnly: Boolean = false,
    val maxDistanceKm: Double? = null,
    val includeUnknownDistance: Boolean = true
) {
    fun active(): Boolean = this != RadarViewOptions()
}
