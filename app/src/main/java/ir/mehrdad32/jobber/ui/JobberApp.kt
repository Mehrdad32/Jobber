package ir.mehrdad32.jobber.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.mehrdad32.jobber.JobberViewModel
import ir.mehrdad32.jobber.data.*
import ir.mehrdad32.jobber.domain.*
import java.text.DateFormat
import java.util.Date

private val light = lightColorScheme(primary = Color(0xFF006B58), secondary = Color(0xFF41655B),
    background = Color(0xFFF4F8F6), surface = Color(0xFFFFFFFF))
private val dark = darkColorScheme(primary = Color(0xFF67DFB9), secondary = Color(0xFFACCEC2),
    background = Color(0xFF101A20), surface = Color(0xFF19262D))
private fun date(time: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))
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

    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            if (detailRow != null) {
                val row = detailRow
                DetailScreen(row, appMap[row.key], detail, config.jalali,
                    back = { detailKey = null }, reload = { vm.loadDetails(row) },
                    bookmark = { vm.bookmark(row) }, apply = { selected = row.key },
                    open = { open(row.url) }, share = { share("${row.title}\n${row.company}\n${row.url}") })
            } else Scaffold(
                snackbarHost = { SnackbarHost(snack) },
                topBar = { TopAppBar(title = { Column {
                    Text("جابر", fontWeight = FontWeight.Bold)
                    Text("JOBBER · 0.2.0", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary)
                } }, actions = {
                    IconButton(onClick = { diagnostics = true }) { Icon(Icons.Default.Info, "وضعیت منابع") }
                    IconButton(onClick = { settings = true }) { Icon(Icons.Default.Settings, "تنظیمات") }
                }) },
                bottomBar = { NavigationBar {
                    val labels = listOf("رادار", "درخواست‌ها", "ذخیره‌ها", "شرکت‌ها")
                    val icons = listOf(Icons.Default.Search, Icons.Default.List, Icons.Default.Star, Icons.Default.Home)
                    labels.forEachIndexed { index, label ->
                        NavigationBarItem(selected = tab == index,
                            onClick = { tab = index; query = ""; companyFilter = null },
                            icon = { Icon(icons[index], null) }, label = { Text(label) })
                    }
                } },
                floatingActionButton = { FloatingActionButton(onClick = { manual = true }) {
                    Icon(Icons.Default.Add, "افزودن دستی")
                } }
            ) { inset ->
                LazyColumn(Modifier.fillMaxSize().padding(inset), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (tab == 0) item {
                        ElevatedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Metric("فرصت‌ها", radar.size, Modifier.weight(1f))
                                    Metric("درخواست‌ها", applications.size, Modifier.weight(1f))
                                    Metric("ذخیره‌ها", stored.size, Modifier.weight(1f))
                                }
                                Button(onClick = { if (scan.busy) vm.cancel() else vm.start() }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(if (scan.busy) Icons.Default.Close else Icons.Default.Refresh, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (scan.busy) "لغو پایش" else "جست‌وجوی فرصت‌های جدید")
                                }
                                if (scan.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                                Text(scan.message, style = MaterialTheme.typography.bodySmall)
                                if (scan.keys == null && jobs.isNotEmpty()) Text("داده ذخیره‌شده؛ فعال بودن فعلی تأیید نشده.", style = MaterialTheme.typography.labelSmall)
                                Text("${listOfNotNull("جاب‌ویژن".takeIf { config.jobVisionEnabled }, "ایران‌تلنت".takeIf { config.iranTalentEnabled }).joinToString(" + ")} · ${config.keywords().size} عبارت · سقف حقوق حداقل ${config.minimum} میلیون (نامشخص محفوظ)",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    item {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                            singleLine = true, label = { Text("جست‌وجو در نتایج") },
                            leadingIcon = { Icon(Icons.Default.Search, null) })
                    }
                    if (tab == 3 && companyFilter == null) {
                        val companies = jobs.filter { it.company.isNotBlank() }.groupBy { it.company }.toSortedMap()
                        items(companies.entries.filter { normalize(it.key).contains(normalize(query)) }.toList(), key = { it.key }) { (name, rows) ->
                            ElevatedCard(onClick = { companyFilter = name; query = "" }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(name, fontWeight = FontWeight.Bold)
                                    Text("${rows.size} فرصت · ${rows.count { it.key in appMap }} درخواست", style = MaterialTheme.typography.bodySmall)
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
@Composable private fun Metric(label: String, count: Int, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
@Composable private fun Empty(text: String) {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun JobCard(job: JobRow, application: ApplicationRow?, jalali: Boolean, details: () -> Unit, bookmark: () -> Unit,
    review: () -> Unit, select: () -> Unit, open: () -> Unit, share: () -> Unit) {
    ElevatedCard(onClick = details, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(job.company.ifBlank { "کارفرما نامشخص" }, fontWeight = FontWeight.Bold)
                    Text(job.title, style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = bookmark) {
                    Icon(if (job.bookmarked) Icons.Default.Star else Icons.Default.FavoriteBorder,
                        if (job.bookmarked) "حذف ذخیره" else "ذخیره",
                        tint = if (job.bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val location = listOf(job.city, job.region).filter(String::isNotBlank).joinToString("، ").ifBlank { "محل نامشخص" }
            Text(location + " · " + sourceLabel(job.source),
                style = MaterialTheme.typography.bodySmall)
            val salary = when {
                job.salaryMin != null && job.salaryMax != null -> "${job.salaryMin} تا ${job.salaryMax} میلیون تومان"
                job.salaryMin != null -> "از ${job.salaryMin} میلیون تومان"
                job.salaryMax != null -> "تا ${job.salaryMax} میلیون تومان"
                else -> "حقوق نامشخص"
            }
            Text(salary, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            if (job.posted.isNotBlank()) Text("انتشار: ${JobDates.posted(job.posted, jalali)}", style = MaterialTheme.typography.labelSmall)
            application?.let { Text(stage(it.stage), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = open, enabled = job.url.isNotBlank()) { Text("آگهی") }
                TextButton(onClick = select) { Text(if (application == null) "ثبت درخواست" else "پیگیری") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = review) { Icon(if (job.reviewed) Icons.Default.CheckCircle else Icons.Default.Check, "تغییر وضعیت دیده‌شده") }
                IconButton(onClick = share) { Icon(Icons.Default.Share, "اشتراک‌گذاری") }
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
            Text("تقویم", fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(jalali, { jalali = true }); Text("شمسی")
                RadioButton(!jalali, { jalali = false }); Text("میلادی") }
            Text("منابع جست‌وجو", fontWeight = FontWeight.Bold)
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
            if (events.isNotEmpty()) Text("تاریخچه", fontWeight = FontWeight.Bold)
            events.forEach { event ->
                HorizontalDivider()
                Text(stage(event.stage), fontWeight = FontWeight.Medium)
                Text(JobDates.format(event.at, jalali), style = MaterialTheme.typography.labelSmall)
                if (event.note.isNotBlank()) Text(event.note)
            }
            if (app == null) Text("ثبت محلی است؛ رزومه از این برنامه ارسال نمی‌شود.", style = MaterialTheme.typography.bodySmall)
        } }, confirmButton = { TextButton(enabled = app != null || valid, onClick = { save(status, note, if (app == null) chosen ?: return@TextButton else System.currentTimeMillis()) }) { Text("ثبت وضعیت") } },
        dismissButton = { TextButton(onClick = close) { Text("بستن") } })
}
