package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.domain.*

@Composable
internal fun valueColor(band: ValueBand): Color {
    val dark = isSystemInDarkTheme()
    return when (band) {
        ValueBand.GREEN -> if (dark) Color(0xFF72E0BC) else Color(0xFF006B44)
        ValueBand.ORANGE -> if (dark) Color(0xFFFFA56B) else Color(0xFFAA4300)
        ValueBand.RED -> if (dark) Color(0xFFFFB4AB) else Color(0xFFB3261E)
        ValueBand.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }
}
@Composable
internal fun SourceChip(source: String) {
    val dark = isSystemInDarkTheme()
    val tint = when (source) {
        "jobvision" -> if (dark) Color(0xFF91C4FF) else Color(0xFF235B99)
        "jobinja" -> if (dark) Color(0xFF72E0BC) else Color(0xFF006B58)
        "irantalent" -> if (dark) Color(0xFFFFCB86) else Color(0xFF8A4F00)
        "quera" -> if (dark) Color(0xFFD4B7FF) else Color(0xFF68429A)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(8.dp), color = tint.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.7f))) {
        JobText(sourceLabel(source), Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall, color = tint)
    }
}
