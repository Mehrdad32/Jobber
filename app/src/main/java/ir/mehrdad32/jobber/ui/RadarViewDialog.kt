package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.domain.*

@Composable
internal fun RadarViewDialog(value: RadarViewOptions, hasHome: Boolean, close: () -> Unit,
    save: (RadarViewOptions) -> Unit) {
    var order by remember(value) { mutableStateOf(value.order) }
    var newOnly by remember(value) { mutableStateOf(value.newOnly) }
    var unopened by remember(value) { mutableStateOf(value.unopenedOnly) }
    var notApplied by remember(value) { mutableStateOf(value.notAppliedOnly) }
    var cap by remember(value) { mutableStateOf(value.maxDistanceKm?.toString().orEmpty()) }
    var unknown by remember(value) { mutableStateOf(value.includeUnknownDistance) }
    val numeric = cap.asciiDigits().replace('٫', '.').trim().toDoubleOrNull()
    val valid = cap.isBlank() || (numeric != null && numeric.isFinite() && numeric in 0.1..200.0)
    AlertDialog(onDismissRequest = close, title = { JobText("مرتب‌سازی و فیلتر رادار") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                JobText("فقط نمایش نتایج؛ بدون دریافت مجدد از منابع.", style = MaterialTheme.typography.bodySmall)
                JobText("ترتیب نمایش", style = MaterialTheme.typography.titleSmall)
                RadarOrder.entries.forEach { choice ->
                    Row(Modifier.fillMaxWidth().clickable { order = choice }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = order == choice, onClick = { order = choice })
                        JobText(choice.fa)
                    }
                }
                HorizontalDivider()
                JobText("فیلترها", style = MaterialTheme.typography.titleSmall)
                FilterOption("فقط آگهی‌های جدید", newOnly) { newOnly = it }
                FilterOption("فقط آگهی‌های بازنشده و علامت‌نخورده", unopened) { unopened = it }
                FilterOption("بدون درخواست ثبت‌شده", notApplied) { notApplied = it }
                OutlinedTextField(cap, { cap = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { JobText("حداکثر فاصله تقریبی (کیلومتر)") },
                    placeholder = { JobText("بدون محدودیت") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                    visualTransformation = PersianDigitTransformation, isError = !valid)
                FilterOption("حفظ آگهی‌های با فاصله نامشخص", unknown) { unknown = it }
                if (!hasHome) JobText("منزل تنظیم نشده است؛ محدودیت فاصله تا زمان تنظیم منزل اعمال نمی‌شود.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                else JobText("فاصله نامشخص در مرتب‌سازی فاصله، آخر لیست قرار می‌گیرد.",
                    style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    order = RadarOrder.DEFAULT; newOnly = false; unopened = false
                    notApplied = false; cap = ""; unknown = true
                }) { JobText("بازنشانی فیلترها") }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = {
            save(RadarViewOptions(order, newOnly, unopened, notApplied, numeric.takeIf { cap.isNotBlank() }, unknown))
        }) { JobText("اعمال") } },
        dismissButton = { TextButton(onClick = close) { JobText("لغو") } })
}

@Composable
private fun FilterOption(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { change(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, change)
        JobText(label, style = MaterialTheme.typography.bodyMedium)
    }
}
