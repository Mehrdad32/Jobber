package ir.mehrdad32.jobber.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.mehrdad32.jobber.JobberViewModel
import ir.mehrdad32.jobber.data.*
import ir.mehrdad32.jobber.domain.*

private fun stage(value: String) = ApplicationStage.entries.firstOrNull { it.name == value }?.fa ?: value

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobberApp(vm: JobberViewModel, incoming: String?, consumeIncoming: () -> Unit,
              open: (String) -> Unit, share: (String) -> Unit) {
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    val applications by vm.applications.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val scan by vm.scan.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val detail by vm.detail.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var diagnostics by rememberSaveable { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    var companyFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snack.showSnackbar(it); vm.clearMessage() } }
    LaunchedEffect(incoming) { if (incoming != null) manual = true }
    val appMap = applications.associateBy { it.jobKey }
    val detailRow = jobs.firstOrNull { it.key == detailKey }
    LaunchedEffect(detailRow?.key) { detailRow?.let { vm.loadDetails(it) } }
    BackHandler(detailKey != null) { detailKey = null }
    val radar = jobs.filter { it.source != "manual" && (scan.keys == null || it.key in scan.keys.orEmpty()) &&
        (!config.hideSeen || !it.reviewed) && JobFilter.matches(it.job(), config) }
    val stored = jobs.filter { it.bookmarked }
    val displayed = when (tab) {
        0 -> radar
        1 -> jobs.filter { it.key in appMap }.sortedByDescending { appMap[it.key]?.updatedAt }
        2 -> stored
        else -> jobs.filter { companyFilter != null && it.company == companyFilter }
    }.filter { query.isBlank() || normalize(it.title + " " + it.company + " " + it.region).contains(normalize(query)) }

    JobberTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            if (detailRow != null) {
                val row = detailRow
                DetailScreen(row, appMap[row.key], detail, config.jalali,
                    back = { detailKey = null }, reload = { vm.loadDetails(row) },
                    bookmark = { vm.bookmark(row) }, apply = { selected = row.key },
                    open = { open(row.url) }, share = { share("${row.title}\n${row.company}\n${row.url}") })
            } else Scaffold(
                snackbarHost = { SnackbarHost(snack) },
                containerColor = MaterialTheme.colorScheme.background,
                topBar = { TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    title = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Icon(Icons.Default.Search, null, Modifier.padding(10.dp).size(24.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column {
                            Text("جابر", style = MaterialTheme.typography.titleLarge)
                            Text(listOf("رادار فرصت‌ها", "مسیر استخدام", "فرصت‌های ذخیره‌شده", "بانک شرکت‌ها")[tab],
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } }, actions = {
                        IconButton(onClick = { manual = true }) { Icon(Icons.Default.Add, "افزودن دستی") }
                        IconButton(onClick = { diagnostics = true }) { Icon(Icons.Default.Info, "وضعیت منابع") }
                        IconButton(onClick = { settings = true }) { Icon(Icons.Default.Settings, "تنظیمات") }
                    }) },
                bottomBar = { NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    val labels = listOf("رادار", "درخواست‌ها", "ذخیره‌ها", "شرکت‌ها")
                    val icons = listOf(Icons.Default.Search, Icons.Default.List, Icons.Default.Star, Icons.Default.Home)
                    labels.forEachIndexed { index, label ->
                        NavigationBarItem(selected = tab == index,
                            onClick = { tab = index; query = ""; companyFilter = null },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant),
                            icon = { Icon(icons[index], null) }, label = { Text(label) })
                    }
                } }
            ) { inset ->
                LazyColumn(Modifier.fillMaxSize().padding(inset), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (tab == 0) item {
                        RadarPanel(radar.size, applications.size, stored.size, scan, config, jobs.isNotEmpty(),
                            onScan = { if (scan.busy) vm.cancel() else vm.start() }, onSettings = { settings = true },
                            onTab = { tab = it; query = ""; companyFilter = null })
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            Text(when (tab) { 0 -> "فرصت‌های شغلی"; 1 -> "درخواست‌های من"; 2 -> "ذخیره‌شده‌ها"; else -> companyFilter ?: "شرکت‌ها" },
                                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (tab != 3 || companyFilter != null) Text("${displayed.size} مورد", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                            singleLine = true, placeholder = { Text("جست‌وجو در نتایج") },
                            shape = RoundedCornerShape(16.dp), leadingIcon = { Icon(Icons.Default.Search, null) },
                            trailingIcon = if (query.isNotBlank()) { { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "پاک کردن جست‌وجو") } } } else null)
                    }
                    if (tab == 3 && companyFilter == null) {
                        val companies = jobs.filter { it.company.isNotBlank() }.groupBy { it.company }.toSortedMap()
                        items(companies.entries.filter { normalize(it.key).contains(normalize(query)) }.toList(), key = { it.key }) { (name, rows) ->
                            Card(onClick = { companyFilter = name; query = "" }, modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CompanyMark(name)
                                    Column(Modifier.weight(1f)) {
                                        Text(name, style = MaterialTheme.typography.titleMedium)
                                        Text("${rows.size} فرصت · ${rows.count { it.key in appMap }} درخواست",
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Default.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (companies.isEmpty()) item { Empty("هنوز شرکتی ثبت نشده است.") }
                    } else {
                        if (tab == 3) item { TextButton(onClick = { companyFilter = null }) { Text("همه شرکت‌ها · ${companyFilter.orEmpty()}") } }
                        items(displayed, key = { it.key }) { job ->
                            JobCard(job, appMap[job.key], config.jalali, { detailKey = job.key }, { vm.bookmark(job) }, { vm.review(job) },
                                { selected = job.key }, { open(job.url) },
                                { share("${job.title}\n${job.company}\n${job.url}") })
                        }
                        if (displayed.isEmpty()) item { Empty(if (tab == 0) "نتیجه‌ای برای نمایش نیست؛ وضعیت پایش را بررسی کنید." else "هنوز موردی ثبت نشده است.") }
                    }
                }
            }
            if (settings) SettingsDialog(config, { settings = false }, { vm.save(it); settings = false })
            if (diagnostics) AlertDialog(onDismissRequest = { diagnostics = false },
                title = { Text("وضعیت منابع") },
                text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("جاب‌ویژن و ایران‌تلنت · اتصال مستقیم HTTPS")
                    Text(scan.message)
                    Text("جابینجا و کوئرا: هنوز پیاده‌سازی نشده‌اند.")
                    scan.reports.forEach { r ->
                        HorizontalDivider()
                        Text(sourceLabel(r.source) + " · " + r.keyword.ifBlank { "همه" }, fontWeight = FontWeight.Bold)
                        Text("دریافت: ${r.fetched} / ${r.total ?: "?"} · ${if (r.partial) "ناقص" else "کامل"}")
                        r.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                } }, confirmButton = { TextButton(onClick = { diagnostics = false }) { Text("بستن") } })
            if (manual) ManualDialog(incoming.orEmpty(), { manual = false; consumeIncoming() }) { title, company, url ->
                vm.manual(title, company, url); manual = false; consumeIncoming(); tab = 2; query = ""
            }
            selected?.let { key -> jobs.firstOrNull { it.key == key }?.let { job ->
                ApplicationDialog(job, appMap[key], events.filter { it.jobKey == key }, config.jalali, { selected = null }) { status, note, at ->
                    vm.record(key, status, note, at); selected = null
                }
            } }
        }
    }
}
@Composable private fun RadarPanel(opportunities: Int, applications: Int, saved: Int,
    scan: ir.mehrdad32.jobber.ScanState, config: SearchConfig, hasCache: Boolean,
    onScan: () -> Unit, onSettings: () -> Unit, onTab: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface),
        border = BorderStroke(1.dp, c.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("فرصت بعدی شما", style = MaterialTheme.typography.titleLarge)
                    Text("همه فرصت‌ها، یک رادار", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                FilledTonalIconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "فیلترهای پایش") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("فرصت", opportunities, Modifier.weight(1f), { onTab(0) })
                Metric("درخواست", applications, Modifier.weight(1f), { onTab(1) })
                Metric("ذخیره", saved, Modifier.weight(1f), { onTab(2) })
            }
            Button(onClick = onScan, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(if (scan.busy) Icons.Default.Close else Icons.Default.Refresh, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (scan.busy) "لغو پایش" else "جست‌وجوی فرصت‌های جدید", fontWeight = FontWeight.Bold)
            }
            if (scan.busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)))
            Text(scan.message, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            if (scan.keys == null && hasCache) Text("نتایج ذخیره‌شده · فعال بودن فعلی تأیید نشده.",
                style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            HorizontalDivider(color = c.outlineVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetaChip(if (config.city == "tehran") "تهران" else "همه شهرها")
                MetaChip("${config.minimum}+ میلیون")
                MetaChip("${config.keywords().size} عبارت")
            }
            Text(listOfNotNull("جاب‌ویژن".takeIf { config.jobVisionEnabled }, "ایران‌تلنت".takeIf { config.iranTalentEnabled }).joinToString(" · ") +
                " | حقوق نامشخص محفوظ", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
    }
}
@Composable private fun Metric(label: String, count: Int, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable internal fun CompanyMark(name: String) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(name.trim().firstOrNull()?.uppercase() ?: "؟", color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable internal fun MetaChip(text: String, accent: Boolean = false) {
    Surface(shape = RoundedCornerShape(8.dp),
        color = if (accent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall,
            color = if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable internal fun ApplicationChip(value: String) {
    val c = MaterialTheme.colorScheme
    val negative = value in setOf("REJECTED", "WITHDRAWN")
    val muted = value in setOf("ARCHIVED", "NO_RESPONSE")
    Surface(shape = RoundedCornerShape(8.dp),
        color = if (negative) c.errorContainer else if (muted) c.surfaceContainerHigh else c.primaryContainer) {
        Text(stage(value), Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, color = if (negative) c.onErrorContainer
                else if (muted) c.onSurfaceVariant else c.onPrimaryContainer)
    }
}
@Composable internal fun Empty(text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(24.dp)) {
            Icon(Icons.Default.Search, null, Modifier.padding(18.dp).size(32.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Text("موردی برای نمایش نیست", style = MaterialTheme.typography.titleMedium)
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
    }
}
internal fun salaryLabel(job: JobRow): String = when {
    job.salaryMin != null && job.salaryMax != null -> "${job.salaryMin} تا ${job.salaryMax} میلیون تومان"
    job.salaryMin != null -> "از ${job.salaryMin} میلیون تومان"
    job.salaryMax != null -> "تا ${job.salaryMax} میلیون تومان"
    else -> "حقوق نامشخص"
}
@Composable private fun JobCard(job: JobRow, application: ApplicationRow?, jalali: Boolean, details: () -> Unit, bookmark: () -> Unit,
    review: () -> Unit, select: () -> Unit, open: () -> Unit, share: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(onClick = details, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface),
        border = BorderStroke(1.dp, c.outlineVariant)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompanyMark(job.company)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(job.company.ifBlank { "کارفرما نامشخص" }, style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(sourceLabel(job.source), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
                IconButton(onClick = bookmark) {
                    Icon(if (job.bookmarked) Icons.Default.Star else Icons.Default.FavoriteBorder,
                        if (job.bookmarked) "حذف ذخیره" else "ذخیره",
                        tint = if (job.bookmarked) c.primary else c.onSurfaceVariant)
                }
            }
            Text(job.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(listOf(job.city, job.region).filter(String::isNotBlank).joinToString("، ").ifBlank { "محل نامشخص" },
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(salaryLabel(job), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                    color = if (job.salaryMin != null || job.salaryMax != null) c.primary else c.onSurfaceVariant)
                if (job.remote) MetaChip("دورکاری", true)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (job.posted.isNotBlank()) MetaChip(JobDates.posted(job.posted, jalali))
                if (job.expired) MetaChip("منقضی")
                if (job.reviewed) MetaChip("دیده‌شده")
            }
            application?.let { ApplicationChip(it.stage) }
            HorizontalDivider(color = c.outlineVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = details, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("جزئیات") }
                TextButton(onClick = open, enabled = job.url.isNotBlank(), contentPadding = PaddingValues(horizontal = 6.dp)) { Text("آگهی") }
                FilledTonalButton(onClick = select, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(if (application == null) "ثبت درخواست" else "پیگیری", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = review, modifier = Modifier.size(44.dp)) {
                    Icon(if (job.reviewed) Icons.Default.CheckCircle else Icons.Default.Check, "تغییر وضعیت دیده‌شده",
                        tint = if (job.reviewed) c.primary else c.onSurfaceVariant)
                }
                IconButton(onClick = share, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Share, "اشتراک‌گذاری", tint = c.onSurfaceVariant)
                }
            }
        }
    }
}
@Composable private fun SettingsDialog(config: SearchConfig, close: () -> Unit, save: (SearchConfig) -> Unit) {
    var terms by remember(config) { mutableStateOf(config.terms) }
    var exclude by remember(config) { mutableStateOf(config.exclude) }
    var min by remember(config) { mutableStateOf(config.minimum.toString()) }
    var pages by remember(config) { mutableStateOf(config.pages.toString()) }
    var city by remember(config) { mutableStateOf(config.city) }
    var hide by remember(config) { mutableStateOf(config.hideSeen) }
    var jalali by remember(config) { mutableStateOf(config.jalali) }
    var jobVision by remember(config) { mutableStateOf(config.jobVisionEnabled) }
    var iranTalent by remember(config) { mutableStateOf(config.iranTalentEnabled) }
    val valid = min.toLongOrNull() in 0L..10000L && pages.toIntOrNull() in 1..5 &&
        terms.lines().count { it.isNotBlank() } <= 40 && (jobVision || iranTalent)
    AlertDialog(onDismissRequest = close, title = { Text("تنظیمات پایش") },
        text = { Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(terms, { terms = it }, label = { Text("عبارت‌ها، هر خط یکی (حداکثر ۴۰)") }, minLines = 4, maxLines = 6)
            OutlinedTextField(exclude, { exclude = it }, label = { Text("عبارت‌های ممنوع، هر خط یکی") }, minLines = 2)
            OutlinedTextField(min, { min = it }, label = { Text("حداقل سقف حقوق، میلیون تومان") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(pages, { pages = it }, label = { Text("صفحه برای هر عبارت (۱–۵)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(city == "tehran", { city = if (it) "tehran" else "" }); Text("فقط تهران") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(hide, { hide = it }); Text("مخفی کردن دیده‌شده‌ها") }
            HorizontalDivider()
            Text("تقویم", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(jalali, { jalali = true }); Text("شمسی")
                RadioButton(!jalali, { jalali = false }); Text("میلادی") }
            HorizontalDivider()
            Text("منابع جست‌وجو", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(jobVision, { jobVision = it }); Text("جاب‌ویژن") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(iranTalent, { iranTalent = it }); Text("ایران‌تلنت (آزمایشی)") }
            TextButton(onClick = { terms = SearchConfig.DEFAULT_TERMS }) { Text("بازنشانی عبارت‌های مدیریتی") }
        } }, confirmButton = { TextButton(enabled = valid, onClick = {
            save(SearchConfig(terms, exclude, city, min.toLong(), pages.toInt(), hide, jalali, jobVision, iranTalent))
        }) { Text("ذخیره") } }, dismissButton = { TextButton(onClick = close) { Text("لغو") } })
}
@Composable private fun ManualDialog(initialUrl: String, close: () -> Unit, save: (String, String, String) -> Unit) {
    var title by remember(initialUrl) { mutableStateOf("") }
    var company by remember(initialUrl) { mutableStateOf("") }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    AlertDialog(onDismissRequest = close, title = { Text("افزودن فرصت") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("عنوان شغلی") })
            OutlinedTextField(company, { company = it }, label = { Text("شرکت") })
            OutlinedTextField(url, { url = it }, label = { Text("لینک (اختیاری)") })
        } }, confirmButton = { TextButton(enabled = title.isNotBlank() && company.isNotBlank() &&
            (url.isBlank() || url.startsWith("https://") || url.startsWith("http://")),
            onClick = { save(title, company, url.trim()) }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = close) { Text("لغو") } })
}
@Composable private fun ApplicationDialog(job: JobRow, app: ApplicationRow?, events: List<EventRow>,
    jalali: Boolean, close: () -> Unit, save: (ApplicationStage, String, Long) -> Unit) {
    var status by remember(job.key, app?.stage) { mutableStateOf(ApplicationStage.entries.firstOrNull { it.name == app?.stage } ?: ApplicationStage.APPLIED) }
    var note by remember(job.key) { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var chosenDate by remember(job.key, jalali) { mutableStateOf(JobDates.date(System.currentTimeMillis(), jalali)) }
    var chosenTime by remember(job.key, jalali) { mutableStateOf(JobDates.time(System.currentTimeMillis(), jalali)) }
    val chosen = JobDates.parse(chosenDate, chosenTime, jalali)
    val valid = chosen != null && chosen <= System.currentTimeMillis()
    AlertDialog(onDismissRequest = close, title = { Text(job.company.ifBlank { job.title }) },
        text = { Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(job.title)
            app?.let { Text("ثبت اولیه: ${JobDates.format(it.appliedAt, jalali)}", style = MaterialTheme.typography.bodySmall) }
            Box {
                OutlinedButton(onClick = { expanded = true }) { Text(status.fa) }
                DropdownMenu(expanded, { expanded = false }) {
                    ApplicationStage.entries.forEach { s -> DropdownMenuItem(text = { Text(s.fa) }, onClick = { status = s; expanded = false }) }
                }
            }
            if (app == null) {
                Text("تاریخ و ساعت ارسال رزومه", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0 to "امروز", 1 to "دیروز", 3 to "۳ روز پیش").forEach { (days, name) ->
                        TextButton(onClick = {
                            val value = JobDates.daysAgo(days, jalali)
                            chosenDate = JobDates.date(value, jalali)
                            chosenTime = JobDates.time(value, jalali)
                        }) { Text(name) }
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(chosenDate, { chosenDate = it }, Modifier.weight(1.4f), singleLine = true,
                            label = { Text(if (jalali) "شمسی" else "میلادی") }, isError = !valid)
                        OutlinedTextField(chosenTime, { chosenTime = it }, Modifier.weight(1f), singleLine = true,
                            label = { Text("HH:mm") }, isError = !valid)
                    }
                }
                if (!valid) Text("تاریخ یا ساعت نامعتبر یا در آینده است.", color = MaterialTheme.colorScheme.error)
            }
            OutlinedTextField(note, { note = it }, label = { Text("یادداشت این مرحله") }, minLines = 2)
            if (events.isNotEmpty()) Text("تاریخچه درخواست", style = MaterialTheme.typography.titleMedium)
            events.forEach { event ->
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ApplicationChip(event.stage)
                            Text(JobDates.format(event.at, jalali), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (event.note.isNotBlank()) Text(event.note)
                        }
                    }
                }
            }
            if (app == null) Text("ثبت محلی است؛ رزومه از این برنامه ارسال نمی‌شود.", style = MaterialTheme.typography.bodySmall)
        } }, confirmButton = { TextButton(enabled = app != null || valid, onClick = { save(status, note, if (app == null) chosen ?: return@TextButton else System.currentTimeMillis()) }) { Text("ثبت وضعیت") } },
        dismissButton = { TextButton(onClick = close) { Text("بستن") } })
}
