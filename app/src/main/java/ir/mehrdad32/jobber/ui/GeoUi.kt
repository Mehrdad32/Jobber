package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import ir.mehrdad32.jobber.domain.*
import ir.mehrdad32.jobber.data.JobRow
import java.util.Locale
import java.util.UUID

internal data class GeoPickRequest(val key: String, val label: String, val home: Boolean = false,
    val companyKey: String? = null, val companyLabel: String = "")

private fun number(n: Double) = String.format(Locale.ROOT, "%.1f", n)
private fun decimal(s: String) = s.asciiDigits().replace('٫', '.').trim().toDoubleOrNull()?.takeIf { it.isFinite() }

@Composable
private fun bandColor(km: Double, geo: GeoState): Color {
    val dark = isSystemInDarkTheme()
    return when (distanceBand(km, geo.greenKm, geo.yellowKm)) {
        DistanceBand.GREEN -> if (dark) Color(0xFF72E0BC) else Color(0xFF006B44)
        DistanceBand.YELLOW -> if (dark) Color(0xFFFFD166) else Color(0xFF795500)
        DistanceBand.ORANGE -> if (dark) Color(0xFFFFA56B) else Color(0xFFAA4300)
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun GeoLocationLine(job: JobRow, estimate: GeoEstimate?, geo: GeoState,
    onMap: () -> Unit, suffix: String = "", showMapping: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val hasRegion = meaningfulRegion(job.region)
    val region = if (hasRegion) job.region else estimate?.place?.name.orEmpty()
    val loc = listOf(job.city, region).filter(String::isNotBlank).distinct().joinToString("، ").ifBlank { "محل نامشخص" }
    val locationGesture = if (estimate == null) Modifier.clickable(onClick = onMap)
        else Modifier.combinedClickable(onClick = {}, onLongClick = onMap, onLongClickLabel = "اصلاح موقعیت")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        JobText(loc, locationGesture, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        val km = estimate?.km
        if (km != null) {
            JobText("(≈ ${number(km)} کیلومتر)", locationGesture,
                style = MaterialTheme.typography.labelMedium, color = bandColor(km, geo))
        } else if (estimate == null && hasRegion && !showMapping) {
            JobText("(تعیین محله)", Modifier.clickable(onClick = onMap), style = MaterialTheme.typography.labelSmall, color = c.primary)
        }
        if (suffix.isNotBlank()) JobText("· $suffix", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        if (showMapping) {
            if (estimate != null) JobText("مرجع: ${estimate.place.name}${if (estimate.manual) " (دستی)" else ""}",
                locationGesture, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            else if (hasRegion) JobText("اصلاح محله", Modifier.clickable(onClick = onMap), style = MaterialTheme.typography.labelSmall, color = c.primary)
        }
    }
}

@Composable
internal fun GeoSettingsDialog(geo: GeoState, close: () -> Unit, pick: (GeoPickRequest) -> Unit,
    clearHome: () -> Unit, remove: (String) -> Unit, save: (Double, Double, Double) -> Unit) {
    var factor by remember(geo.factor) { mutableStateOf(geo.factor.toString()) }
    var green by remember(geo.greenKm) { mutableStateOf(geo.greenKm.toString()) }
    var yellow by remember(geo.yellowKm) { mutableStateOf(geo.yellowKm.toString()) }
    val a = decimal(factor)
    val b = decimal(green)
    val c = decimal(yellow)
    val valid = a != null && a in 1.0..2.5 && b != null && b in 0.1..100.0 && c != null && c > b && c <= 200.0
    AlertDialog(onDismissRequest = close, title = { JobText("موقعیت و فاصله موتوری") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 490.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JobText("فاصله مسیر تقریبی = فاصله مستقیم × ضریب. این نسخه مسیریابی واقعی معابر ندارد.",
                    style = MaterialTheme.typography.bodySmall)
                JobText("منزل: ${geo.home?.name ?: "تنظیم نشده"}", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { pick(GeoPickRequest("home", "منزل", true)) }) { JobText("انتخاب منزل") }
                    if (geo.home != null) TextButton(onClick = clearHome) { JobText("حذف") }
                }
                HorizontalDivider()
                JobText("ضریب مسیر موتوری و مرز رنگ‌ها", style = MaterialTheme.typography.titleSmall)
                DecimalField(factor, { factor = it }, "ضریب (۱ تا ۲٫۵)")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DecimalField(green, { green = it }, "سبز تا km", Modifier.weight(1f))
                    DecimalField(yellow, { yellow = it }, "زرد تا km", Modifier.weight(1f))
                }
                JobText("بالاتر از مرز زرد، نارنجی است. فاصله‌ها یک‌طرفه و تخمینی‌اند.",
                    style = MaterialTheme.typography.labelSmall)
                HorizontalDivider()
                JobText("نگاشت‌های دستی (${geo.aliases.size})", style = MaterialTheme.typography.titleSmall)
                if (geo.aliases.isEmpty()) JobText("برای افزودن نگاشت، محل آگهی را لمس کن.", style = MaterialTheme.typography.bodySmall)
                val byId = geo.places.associateBy { it.id }
                geo.aliases.toList().sortedBy { it.second.label }.forEach { (key, alias) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { pick(GeoPickRequest(key, alias.label)) }) {
                            JobText(alias.label, style = MaterialTheme.typography.labelMedium)
                            JobText("← ${byId[alias.targetId]?.name.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { remove(key) }) { Icon(Icons.Default.Close, "حذف نگاشت") }
                    }
                }
                JobText("${geo.places.count { !it.id.startsWith("custom:") }} نقطه مرجع آفلاین تهران",
                    style = MaterialTheme.typography.labelSmall)
                JobText("© OpenStreetMap contributors · iran-geography", style = MaterialTheme.typography.labelSmall)
                JobText("منزل، مختصات و نگاشت‌ها فقط در دستگاه ذخیره می‌شوند.", style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = {
            if (a != null && b != null && c != null) save(a, b, c)
        }) { JobText("ذخیره") } },
        dismissButton = { TextButton(onClick = close) { JobText("بستن") } })
}

@Composable
private fun DecimalField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(value, onChange, modifier, singleLine = true,
        label = { JobText(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
        visualTransformation = PersianDigitTransformation)
}

@Composable
internal fun GeoPickerDialog(request: GeoPickRequest, geo: GeoState, close: () -> Unit, choose: (GeoPlace, Boolean) -> Unit,
    remove: (() -> Unit)? = null) {
    var query by remember(request) { mutableStateOf("") }
    var reuseCompany by remember(request) { mutableStateOf(request.companyKey?.let { geo.aliases.containsKey(it) } == true && !geo.aliases.containsKey(request.key)) }
    var custom by remember(request) { mutableStateOf(false) }
    var name by remember(request) { mutableStateOf(if (request.home) "منزل" else "") }
    var lat by remember(request) { mutableStateOf("") }
    var lon by remember(request) { mutableStateOf("") }
    val latitude = decimal(lat)
    val longitude = decimal(lon)
    val valid = name.isNotBlank() && latitude != null && latitude in -90.0..90.0 && longitude != null && longitude in -180.0..180.0
    val results = remember(query, geo.places) {
        geo.places.filter { query.isBlank() || geoKey(it.name).contains(geoKey(query)) }
            .sortedBy { it.name }
    }
    AlertDialog(onDismissRequest = close, title = { JobText(if (request.home) "موقعیت منزل" else "نگاشت: ${request.label}") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!request.home) JobText(if (request.key.startsWith("region:")) "این نگاشت برای همه آگهی‌های تهران با همین نام محله استفاده می‌شود."
                    else if (request.key.startsWith("company:")) "این نگاشت برای آگهی‌های بدون محله همین شرکت در جابینجا استفاده می‌شود."
                    else "محله در منبع مشخص نیست؛ موقعیت را دستی انتخاب کن.", style = MaterialTheme.typography.bodySmall)
                if (request.companyKey != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(reuseCompany, { reuseCompany = it })
                        JobText("برای آگهی‌های بدون محله همین شرکت هم استفاده شود", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (custom) {
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { JobText("نام موقعیت") })
                    DecimalField(lat, { lat = it }, "عرض جغرافیایی")
                    DecimalField(lon, { lon = it }, "طول جغرافیایی")
                    JobText("مختصات WGS84 را وارد کن؛ داده‌ای به سرویس آنلاین ارسال نمی‌شود.", style = MaterialTheme.typography.labelSmall)
                } else {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { JobText("جست‌وجوی محله یا میدان") })
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 290.dp)) {
                        items(results, key = { it.id }) { place ->
                            Column(Modifier.fillMaxWidth().clickable { choose(place, reuseCompany) }.padding(vertical = 9.dp)) {
                                JobText(place.name, style = MaterialTheme.typography.titleSmall)
                                JobText(place.kind.ifBlank { "موقعیت دستی" }, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider()
                        }
                        if (results.isEmpty()) item { JobText("نقطه‌ای پیدا نشد؛ مختصات دستی وارد کن.", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        },
        confirmButton = {
            if (custom) TextButton(enabled = valid, onClick = {
                if (latitude != null && longitude != null)
                    choose(GeoPlace("custom:" + UUID.randomUUID(), name.trim(), latitude, longitude, "موقعیت دستی"), reuseCompany)
            }) { JobText("ثبت مختصات") }
            else TextButton(onClick = { custom = true }) { JobText("مختصات دستی") }
        },
        dismissButton = {
            Row {
                if (remove != null) TextButton(onClick = remove) { JobText("حذف نگاشت") }
                TextButton(onClick = { if (custom) custom = false else close() }) { JobText(if (custom) "بازگشت" else "لغو") }
            }
        })
}
