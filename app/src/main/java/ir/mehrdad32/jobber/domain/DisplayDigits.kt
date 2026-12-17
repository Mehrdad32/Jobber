package ir.mehrdad32.jobber.domain

/** Localized glyphs only. API identifiers, persistence and URLs remain unchanged. */
internal fun String.persianDigits(): String = map { char ->
    when (char) {
        in '0'..'9' -> '۰' + (char - '0')
        in '٠'..'٩' -> '۰' + (char - '٠')
        else -> char
    }
}.joinToString("")

internal fun String.asciiDigits(): String = map { char ->
    when (char) {
        in '۰'..'۹' -> '0' + (char - '۰')
        in '٠'..'٩' -> '0' + (char - '٠')
        else -> char
    }
}.joinToString("")
