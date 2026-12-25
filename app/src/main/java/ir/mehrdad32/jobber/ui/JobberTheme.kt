package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.R

private val JobberIndigo = Color(0xFF4F46E5)
private val JobberIndigoSoft = Color(0xFFE0E7FF)
private val JobberEmerald = Color(0xFF059669)
private val JobberEmeraldSoft = Color(0xFFD1FAE5)
private val JobberTeal = Color(0xFF0F9F9A)

private val light = lightColorScheme(
    primary = JobberIndigo,
    onPrimary = Color.White,
    primaryContainer = JobberIndigoSoft,
    onPrimaryContainer = Color(0xFF26206F),
    inversePrimary = Color(0xFFB7B6FF),
    secondary = JobberEmerald,
    onSecondary = Color.White,
    secondaryContainer = JobberEmeraldSoft,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = JobberTeal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF134E4A),
    background = Color(0xFFF5F6FB),
    onBackground = Color(0xFF171A2C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF202338),
    surfaceVariant = Color(0xFFEEF0F8),
    onSurfaceVariant = Color(0xFF62677E),
    surfaceTint = JobberIndigo,
    surfaceDim = Color(0xFFDDE1EF),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFE),
    surfaceContainer = Color(0xFFF1F2F9),
    surfaceContainerHigh = Color(0xFFE9EAF4),
    surfaceContainerHighest = Color(0xFFDFE1EE),
    outline = Color(0xFF9297AC),
    outlineVariant = Color(0xFFE2E4EF),
    inverseSurface = Color(0xFF292C42),
    inverseOnSurface = Color(0xFFF4F3FC),
    error = Color(0xFFB42335),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E7),
    onErrorContainer = Color(0xFF7F1D2D)
)

private val dark = darkColorScheme(
    primary = Color(0xFFB8B8FF),
    onPrimary = Color(0xFF24206B),
    primaryContainer = Color(0xFF38358A),
    onPrimaryContainer = Color(0xFFE2E1FF),
    inversePrimary = JobberIndigo,
    secondary = Color(0xFF6EE7B7),
    onSecondary = Color(0xFF064E3B),
    secondaryContainer = Color(0xFF145C49),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF064E4B),
    tertiaryContainer = Color(0xFF115E59),
    onTertiaryContainer = Color(0xFF99F6E4),
    background = Color(0xFF101322),
    onBackground = Color(0xFFE9EAF6),
    surface = Color(0xFF191D30),
    onSurface = Color(0xFFE9EAF6),
    surfaceVariant = Color(0xFF292E45),
    onSurfaceVariant = Color(0xFFB5BAD0),
    surfaceTint = Color(0xFFB8B8FF),
    surfaceDim = Color(0xFF101322),
    surfaceBright = Color(0xFF343952),
    surfaceContainerLowest = Color(0xFF0C0F1C),
    surfaceContainerLow = Color(0xFF15192A),
    surfaceContainer = Color(0xFF191D30),
    surfaceContainerHigh = Color(0xFF232840),
    surfaceContainerHighest = Color(0xFF2D334D),
    outline = Color(0xFF858BA6),
    outlineVariant = Color(0xFF363C58),
    inverseSurface = Color(0xFFE9EAF6),
    inverseOnSurface = Color(0xFF292E43),
    error = Color(0xFFFFB4BD),
    onError = Color(0xFF69001D),
    errorContainer = Color(0xFF7F1D35),
    onErrorContainer = Color(0xFFFFDADF)
)

private val vazir = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

private val baseTypography = Typography()
private val jobberTypography = Typography(
    displayLarge = baseTypography.displayLarge.copy(fontFamily = vazir),
    displayMedium = baseTypography.displayMedium.copy(fontFamily = vazir),
    displaySmall = baseTypography.displaySmall.copy(fontFamily = vazir),
    headlineLarge = baseTypography.headlineLarge.copy(fontFamily = vazir),
    headlineMedium = baseTypography.headlineMedium.copy(fontFamily = vazir),
    headlineSmall = baseTypography.headlineSmall.copy(fontFamily = vazir),
    titleLarge = baseTypography.titleLarge.copy(fontFamily = vazir, fontWeight = FontWeight.Bold),
    titleMedium = baseTypography.titleMedium.copy(fontFamily = vazir, fontWeight = FontWeight.Bold),
    titleSmall = baseTypography.titleSmall.copy(fontFamily = vazir, fontWeight = FontWeight.Bold),
    bodyLarge = baseTypography.bodyLarge.copy(fontFamily = vazir),
    bodyMedium = baseTypography.bodyMedium.copy(fontFamily = vazir),
    bodySmall = baseTypography.bodySmall.copy(fontFamily = vazir),
    labelLarge = baseTypography.labelLarge.copy(fontFamily = vazir),
    labelMedium = baseTypography.labelMedium.copy(fontFamily = vazir),
    labelSmall = baseTypography.labelSmall.copy(fontFamily = vazir)
)

private val jobberShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
internal fun JobberTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) dark else light,
        typography = jobberTypography,
        shapes = jobberShapes,
        content = content
    )
}
