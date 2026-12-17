package ir.mehrdad32.jobber.domain

data class TranslatedJob(val title: String, val description: String, val requirements: String)

internal fun needsEnglishTranslation(text: String): Boolean {
    val latin = text.count { it in 'a'..'z' || it in 'A'..'Z' }
    val arabic = text.count { it.isLetter() && it.code in 0x0600..0x08FF }
    return latin >= 3 && latin > arabic
}
