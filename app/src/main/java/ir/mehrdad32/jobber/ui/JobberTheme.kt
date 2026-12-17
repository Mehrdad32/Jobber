package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.R

private val light = lightColorScheme(
    primary = Color(0xFF006B58), onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F4E9), onPrimaryContainer = Color(0xFF004D3E),
    inversePrimary = Color(0xFF70DDBC),
    secondary = Color(0xFF46655D), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0EEE8), onSecondaryContainer = Color(0xFF28463E),
    tertiary = Color(0xFF536971), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4EDF0), onTertiaryContainer = Color(0xFF29444D),
    background = Color(0xFFF4F7F6), onBackground = Color(0xFF172823),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF182A25),
    surfaceVariant = Color(0xFFE7EEEA), onSurfaceVariant = Color(0xFF50645D),
    surfaceTint = Color(0xFF006B58),
    surfaceDim = Color(0xFFDCE6E0), surfaceBright = Color.White,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7FAF8),
    surfaceContainer = Color(0xFFEFF4F1), surfaceContainerHigh = Color(0xFFE6EEEA),
    surfaceContainerHighest = Color(0xFFDDE8E2),
    outline = Color(0xFF7E9189), outlineVariant = Color(0xFFDCE6E0),
    inverseSurface = Color(0xFF283B35), inverseOnSurface = Color(0xFFEAF4EF),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFFFE2DE), onErrorContainer = Color(0xFF761D16)
)
private val dark = darkColorScheme(
    primary = Color(0xFF72E0BC), onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF183D33), onPrimaryContainer = Color(0xFFADF4DA),
    inversePrimary = Color(0xFF006B58),
    secondary = Color(0xFFAACCC1), onSecondary = Color(0xFF16382E),
    secondaryContainer = Color(0xFF243E37), onSecondaryContainer = Color(0xFFD3EBE2),
    tertiary = Color(0xFFB0CBD4), onTertiary = Color(0xFF203A43),
    tertiaryContainer = Color(0xFF273F48), onTertiaryContainer = Color(0xFFD0E9F0),
    background = Color(0xFF101A20), onBackground = Color(0xFFE8F0EE),
    surface = Color(0xFF19262D), onSurface = Color(0xFFE8F0EE),
    surfaceVariant = Color(0xFF293A40), onSurfaceVariant = Color(0xFFB5C7C4),
    surfaceTint = Color(0xFF72E0BC),
    surfaceDim = Color(0xFF101A20), surfaceBright = Color(0xFF34454B),
    surfaceContainerLowest = Color(0xFF0D161B), surfaceContainerLow = Color(0xFF152127),
    surfaceContainer = Color(0xFF19262D), surfaceContainerHigh = Color(0xFF223139),
    surfaceContainerHighest = Color(0xFF2C3D44),
    outline = Color(0xFF819590), outlineVariant = Color(0xFF34464A),
    inverseSurface = Color(0xFFE4EFEB), inverseOnSurface = Color(0xFF243630),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF592C2B), onErrorContainer = Color(0xFFFFDAD6)
)
private val vazir = FontFamily(Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_bold, FontWeight.Bold))
private val defaults = Typography()
private val type = Typography(
    displayLarge = defaults.displayLarge.copy(fontFamily = vazir),
    displayMedium = defaults.displayMedium.copy(fontFamily = vazir),
    displaySmall = defaults.displaySmall.copy(fontFamily = vazir),
    headlineLarge = defaults.headlineLarge.copy(fontFamily = vazir),
    headlineMedium = defaults.headlineMedium.copy(fontFamily = vazir),
    headlineSmall = defaults.headlineSmall.copy(fontFamily = vazir),
    titleLarge = defaults.titleLarge.copy(fontFamily = vazir, fontWeight = FontWeight.Bold),
    titleMedium = defaults.titleMedium.copy(fontFamily = vazir, fontWeight = FontWeight.Bold),
    titleSmall = defaults.titleSmall.copy(fontFamily = vazir, fontWeight = FontWeight.Bold),
    bodyLarge = defaults.bodyLarge.copy(fontFamily = vazir),
    bodyMedium = defaults.bodyMedium.copy(fontFamily = vazir),
    bodySmall = defaults.bodySmall.copy(fontFamily = vazir),
    labelLarge = defaults.labelLarge.copy(fontFamily = vazir),
    labelMedium = defaults.labelMedium.copy(fontFamily = vazir),
    labelSmall = defaults.labelSmall.copy(fontFamily = vazir)
)
@Composable
internal fun JobberTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light,
        typography = type,
        shapes = Shapes(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp)),
        content = content)
}
