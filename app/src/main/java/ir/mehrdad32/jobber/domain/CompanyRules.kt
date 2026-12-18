package ir.mehrdad32.jobber.domain

enum class CompanyRule(val fa: String) {
    NEUTRAL("عادی"), WHITE("لیست سفید"), BLACK("لیست سیاه")
}

internal fun companyRuleKey(name: String): String = normalize(name.asciiDigits()).replace(" ", "")

/** Exact normalized name matching; deliberately does not guess aliases or merge similar companies. */
data class CompanyRules(
    val white: Set<String> = emptySet(),
    val black: Set<String> = emptySet(),
    val whiteOnly: Boolean = false
) {
    private val whiteKeys = white.map(::companyRuleKey).filter(String::isNotBlank).toSet()
    private val blackKeys = black.map(::companyRuleKey).filter(String::isNotBlank).toSet()

    fun rule(name: String): CompanyRule = when (companyRuleKey(name)) {
        in blackKeys -> CompanyRule.BLACK
        in whiteKeys -> CompanyRule.WHITE
        else -> CompanyRule.NEUTRAL
    }

    fun allows(name: String): Boolean = when (rule(name)) {
        CompanyRule.BLACK -> false
        CompanyRule.WHITE -> true
        CompanyRule.NEUTRAL -> !whiteOnly
    }

    fun withRule(name: String, rule: CompanyRule): CompanyRules {
        val label = name.trim()
        val key = companyRuleKey(label)
        require(key.isNotBlank() && label.length <= 160)
        val w = white.filterNot { companyRuleKey(it) == key }.toSet()
        val b = black.filterNot { companyRuleKey(it) == key }.toSet()
        return copy(white = if (rule == CompanyRule.WHITE) w + label else w,
            black = if (rule == CompanyRule.BLACK) b + label else b)
    }

    fun entries(): List<Pair<String, CompanyRule>> =
        (black.map { it to CompanyRule.BLACK } + white.map { it to CompanyRule.WHITE })
            .distinctBy { companyRuleKey(it.first) }.sortedBy { companyRuleKey(it.first) }
}
