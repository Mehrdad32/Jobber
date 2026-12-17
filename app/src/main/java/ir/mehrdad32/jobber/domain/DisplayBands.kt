package ir.mehrdad32.jobber.domain

enum class ValueBand { RED, ORANGE, GREEN, NEUTRAL }

internal fun salaryBand(min: Long?, max: Long?, config: SearchConfig): ValueBand {
    val lower = min?.takeIf { it > 0 }
    val upper = max?.takeIf { it > 0 }
    return when {
        lower != null && lower >= config.salaryHigh -> ValueBand.GREEN
        upper != null && upper < config.salaryPreferred -> ValueBand.ORANGE
        lower != null && upper == null && lower < config.salaryPreferred -> ValueBand.NEUTRAL
        lower != null && lower >= config.salaryPreferred -> ValueBand.NEUTRAL
        else -> ValueBand.NEUTRAL
    }
}

/** Color only when the disclosed employee count/range supports the entire band. */
internal fun companyBand(raw: String, config: SearchConfig): ValueBand {
    val s = normalize(raw.asciiDigits()).replace(",", "").replace("٬", "")
    val nums = Regex("[0-9]+").findAll(s).mapNotNull { it.value.toLongOrNull() }.toList()
    if (nums.isEmpty() || nums.size > 2) return ValueBand.NEUTRAL
    val n = nums.first()
    val bounds = when {
        nums.size == 2 -> minOf(nums[0], nums[1]) to maxOf(nums[0], nums[1])
        s.contains("کمتر از") || s.contains("زیر") || s.contains("less than") || s.startsWith("<") -> 0L to (n - 1)
        s.contains("بیش از") || s.contains("بالای") || s.contains("more than") || s.contains("over ") || s.startsWith(">") -> (n + 1) to Long.MAX_VALUE
        s.contains("+") -> n to Long.MAX_VALUE
        s.contains("تا ") || s.contains("up to") -> 0L to n
        else -> n to n
    }
    return when {
        bounds.second < config.companySmall -> ValueBand.RED
        bounds.first > config.companyMedium -> ValueBand.GREEN
        bounds.first >= config.companySmall && bounds.second <= config.companyMedium -> ValueBand.ORANGE
        else -> ValueBand.NEUTRAL
    }
}

internal fun isMissingDisplay(value: String): Boolean {
    val s = normalize(value)
    return s.isBlank() || s in setOf("نامشخص", "unknown", "null", "-", "—", "n/a") ||
        (s.contains("حقوق") && (s.contains("وارد شوید") || s.contains("ورود") || s.contains("نامشخص"))) ||
        s.contains("login to view") || s.contains("sign in to view")
}
