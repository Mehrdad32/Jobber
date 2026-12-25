package ir.mehrdad32.jobber.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ir.mehrdad32.jobber.BuildConfig
import ir.mehrdad32.jobber.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ir.mehrdad32.jobber.JobberViewModel
import ir.mehrdad32.jobber.data.*
import ir.mehrdad32.jobber.domain.*

private enum class JobberTab(val label: String, val subtitle: String) {
    RADAR("رادار", "رادار فرصت‌ها"),
    REPORTS("گزارش‌ها", "داشبورد و گزارش‌ها"),
    APPLICATIONS("درخواست‌ها", "مسیر استخدام"),
    SAVED("ذخیره‌ها", "فرصت‌های ذخیره‌شده"),
    COMPANIES("شرکت‌ها", "بانک شرکت‌ها")
}

@Composable
private fun TabIcon(tab: JobberTab) {
    when (tab) {
        JobberTab.RADAR -> Icon(Icons.Default.Search, tab.label)
        JobberTab.REPORTS -> Icon(painterResource(R.drawable.ic_reports), tab.label)
        JobberTab.APPLICATIONS -> Icon(Icons.AutoMirrored.Filled.List, tab.label)
        JobberTab.SAVED -> Icon(Icons.Default.Star, tab.label)
        JobberTab.COMPANIES -> Icon(Icons.Default.Home, tab.label)
    }
}

private fun stage(value: String) = ApplicationStage.entries.firstOrNull { it.name == value }?.fa ?: value

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobberApp(vm: JobberViewModel, incoming: String?, consumeIncoming: () -> Unit,
              open: (String) -> Unit, share: (String) -> Unit, askChatGPT: (String) -> Unit,
              reminderIncoming: String? = null, consumeReminder: () -> Unit = {}) {
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    val listData by vm.listState.collectAsStateWithLifecycle()
    val reminders by vm.reminderStore.state.collectAsStateWithLifecycle()
    val reminderMap = reminders.associateBy { it.jobKey }
    var reminderHub by rememberSaveable { mutableStateOf(false) }
    var reminderHealthOpen by rememberSaveable { mutableStateOf(false) }
    var reminderEdit by rememberSaveable { mutableStateOf<String?>(null) }
    var notificationAllowed by remember { mutableStateOf(vm.reminderStore.canNotify()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationAllowed = vm.reminderStore.canNotify(); vm.reminderStore.schedule()
    }
    fun requestReminderPermission() {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
            runCatching { context.startActivity(intent) }
        }
    }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) notificationAllowed = vm.reminderStore.canNotify()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val applications by vm.applications.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val radarView by vm.radarView.collectAsStateWithLifecycle()
    val companyRules by vm.companyRules.collectAsStateWithLifecycle()
    val scan by vm.scan.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val detail by vm.detail.collectAsStateWithLifecycle()
    val translation by vm.translation.collectAsStateWithLifecycle()
    val geo by vm.geoStore.state.collectAsStateWithLifecycle()
    val resolver = remember(geo) { GeoResolver(geo) }
    var geoSettings by rememberSaveable { mutableStateOf(false) }
    var geoPick by remember { mutableStateOf<GeoPickRequest?>(null) }
    fun mapJob(row: JobRow) { geoPick = GeoPickRequest(geoMappingKey(row.job()), geoMappingLabel(row.job()),
        companyKey = geoCompanyKey(row.job()), companyLabel = row.company) }
    var tab by rememberSaveable { mutableStateOf(JobberTab.RADAR) }
    var reportPeriod by rememberSaveable { mutableStateOf(ReportPeriod.MONTH) }
    var reportSource by rememberSaveable { mutableStateOf("all") }
    val reportState = rememberSaveableStateHolder()
    var settings by rememberSaveable { mutableStateOf(false) }
    var diagnostics by rememberSaveable { mutableStateOf(false) }
    var networkDiagnostics by rememberSaveable { mutableStateOf(false) }
    var companyRulesOpen by rememberSaveable { mutableStateOf(false) }
    var companyRuleEdit by rememberSaveable { mutableStateOf<String?>(null) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    var companyFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    var radarViewOpen by rememberSaveable { mutableStateOf(false) }
    var radarExpanded by rememberSaveable { mutableStateOf(false) }
    var sourceFilter by rememberSaveable { mutableStateOf("all") }
    fun selectTab(destination: JobberTab) {
        tab = destination
        query = ""
        companyFilter = null
    }
    val scope = rememberCoroutineScope()
    // Keep these states outside the detail/list branch; each tab retains its own viewport.
    val radarListState = rememberLazyListState()
    val applicationsListState = rememberLazyListState()
    val savedListState = rememberLazyListState()
    val companiesListState = rememberLazyListState()
    val companyJobsListState = key(companyFilter) { rememberLazyListState() }
    val listState = when (tab) {
        JobberTab.RADAR -> radarListState
        JobberTab.REPORTS -> null
        JobberTab.APPLICATIONS -> applicationsListState
        JobberTab.SAVED -> savedListState
        JobberTab.COMPANIES -> if (companyFilter == null) companiesListState else companyJobsListState
    }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snack.showSnackbar(it); vm.clearMessage() } }
    LaunchedEffect(incoming) { if (incoming != null) manual = true }
    LaunchedEffect(reminderIncoming, jobs) {
        val target = reminderIncoming
        if (target != null && jobs.any { it.key == target }) {
            detailKey = target; reminderHub = true; consumeReminder()
        }
    }
    val appMap = listData.appByJobKey
    val detailRow = jobs.firstOrNull { it.key == detailKey }
    LaunchedEffect(detailRow?.key) { detailRow?.let { vm.loadDetails(it) } }
    BackHandler(detailKey != null) { detailKey = null }
    val unfilteredRadar = listData.unfilteredRadar
    val radar = listData.radar
    val companyHiddenCount = unfilteredRadar.size - radar.size
    val visibleRadar = listData.visibleRadar
    val stored = listData.bookmarked
    val dashboard = if (tab == JobberTab.REPORTS && detailRow == null) {
        rememberReportDashboard(jobs, applications, events, reminders, visibleRadar, config.jalali, reportPeriod, reportSource)
    } else null
    val displayed = remember(
        tab, visibleRadar, listData.applicationJobs, stored, listData.companies,
        companyFilter, sourceFilter, query
    ) {
        val base = when (tab) {
            JobberTab.RADAR -> visibleRadar
            JobberTab.REPORTS -> emptyList()
            JobberTab.APPLICATIONS -> listData.applicationJobs
            JobberTab.SAVED -> stored
            JobberTab.COMPANIES -> listData.companies
                .firstOrNull { it.name == companyFilter }?.jobs.orEmpty()
        }
        base.filter { tab != JobberTab.RADAR || sourceFilter == "all" || it.source == sourceFilter }
            .filter { query.isBlank() || normalize((it.title + " " + it.company + " " + it.region).asciiDigits())
                .contains(normalize(query.asciiDigits())) }
    }

    JobberTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            if (detailRow != null) {
                val row = detailRow
                DetailScreen(row, appMap[row.key], detail, config.jalali, translation,
                    translate = { vm.translate(row) },
                    shareText = { text -> share(text) }, askChatGPT = askChatGPT,
                    geo = geo, estimate = resolver.resolve(row.job()), mapLocation = { mapJob(row) }, config = config,
                    companyRule = companyRules.rule(row.company), editCompanyRule = { companyRuleEdit = row.company },
                    reminder = reminderMap[row.key], editReminder = { reminderEdit = row.key },
                    back = { detailKey = null }, reload = { vm.loadDetails(row) },
                    bookmark = { vm.bookmark(row) }, apply = { selected = row.key },
                    open = { vm.originalClicked(row); open(row.url) }, share = { share("${row.title}\n${row.company}\n${row.url}") })
            } else Scaffold(
                snackbarHost = { SnackbarHost(snack) },
                containerColor = MaterialTheme.colorScheme.background,
                topBar = { TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    title = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(48.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Search, null, Modifier.size(23.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Column {
                            JobText(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                            JobText(tab.subtitle,
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } }, actions = {
                        if (dashboard != null) {
                            IconButton(onClick = { share(dashboard.export()) }) { Icon(Icons.Default.Share, "اشتراک گزارش") }
                        } else {
                            IconButton(onClick = { searchOpen = true }) { Icon(Icons.Default.Search, "جست‌وجو در نتایج",
                                tint = if (query.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "منو") }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                if (tab == JobberTab.RADAR) DropdownMenuItem(text = { JobText(if (radarView.active()) "مرتب‌سازی و فیلتر (فعال)" else "مرتب‌سازی و فیلتر رادار") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.List, null) }, onClick = { menuOpen = false; radarViewOpen = true })
                                DropdownMenuItem(text = { JobText("افزودن دستی") }, leadingIcon = { Icon(Icons.Default.Add, null) }, onClick = { menuOpen = false; manual = true })
                                DropdownMenuItem(text = { JobText("وضعیت منابع") }, leadingIcon = { Icon(Icons.Default.Info, null) }, onClick = { menuOpen = false; diagnostics = true })
                                DropdownMenuItem(text = { JobText("عیب‌یابی شبکه") }, leadingIcon = { Icon(Icons.Default.Build, null) }, onClick = { menuOpen = false; networkDiagnostics = true })
                                DropdownMenuItem(text = { JobText("لیست سفید و سیاه شرکت‌ها") }, leadingIcon = { Icon(Icons.Default.Star, null) }, onClick = { menuOpen = false; companyRulesOpen = true })
                                DropdownMenuItem(text = { JobText("یادآوری‌ها") }, leadingIcon = { Icon(painterResource(ir.mehrdad32.jobber.R.drawable.ic_reminder_notification), null) }, onClick = { menuOpen = false; reminderHub = true })
                                DropdownMenuItem(text = { JobText("سلامت یادآوری‌ها") }, leadingIcon = { Icon(Icons.Default.Build, null) }, onClick = { menuOpen = false; reminderHealthOpen = true })
                                DropdownMenuItem(text = { JobText("تنظیمات") }, leadingIcon = { Icon(Icons.Default.Settings, null) }, onClick = { menuOpen = false; settings = true })
                                DropdownMenuItem(text = { JobText("درباره جابر · ${BuildConfig.VERSION_NAME}") }, leadingIcon = { Icon(Icons.Default.Info, null) }, onClick = { menuOpen = false; aboutOpen = true })
                            }
                        }
                    }) },
                bottomBar = { NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    JobberTab.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = tab == destination,
                            onClick = { selectTab(destination) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            icon = { TabIcon(destination) },
                            label = { JobText(destination.label, style = MaterialTheme.typography.labelSmall) },
                            alwaysShowLabel = true
                        )
                    }
                } }
            ) { inset ->
                if (dashboard != null) {
                    reportState.SaveableStateProvider("reports") {
                        ReportsScreen(dashboard, Modifier.fillMaxSize().padding(inset),
                            onPeriod = { reportPeriod = it }, onSource = { reportSource = it })
                    }
                } else if (listState != null) LazyColumn(Modifier.fillMaxSize().padding(inset), state = listState, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (tab == JobberTab.RADAR) item(key = "header:radar") {
                        RadarPanel(radar.size, applications.size, stored.size, scan, config, jobs.isNotEmpty(),
                            expanded = radarExpanded, onToggle = { radarExpanded = !radarExpanded },
                            onScan = { if (scan.busy) vm.cancel() else vm.start() }, onSettings = { settings = true },
                            onTab = ::selectTab) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                JobText("فرصت‌های شغلی · ${displayed.size} مورد", Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge)
                                if (radarView.active()) {
                                    TextButton(onClick = { radarViewOpen = true }) { JobText("فیلتر فعال") }
                                }
                            }
                            if (companyHiddenCount > 0 || companyRules.whiteOnly) {
                                TextButton(onClick = { companyRulesOpen = true }) {
                                    JobText("فیلتر شرکت‌ها · $companyHiddenCount فرصت پنهان" + if (companyRules.whiteOnly) " · فقط لیست سفید" else "")
                                }
                            }
                        }
                    }
                    if (tab != JobberTab.RADAR) item(key = "header:section") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            val title = when (tab) {
                                JobberTab.APPLICATIONS -> "درخواست‌های من"
                                JobberTab.SAVED -> "ذخیره‌شده‌ها"
                                JobberTab.COMPANIES -> companyFilter ?: "شرکت‌ها"
                                JobberTab.RADAR, JobberTab.REPORTS -> tab.subtitle
                            }
                            JobText(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (tab != JobberTab.COMPANIES || companyFilter != null) JobText("${displayed.size} مورد", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (query.isNotBlank()) item(key = "header:activeSearch") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            JobText("جست‌وجو: $query", Modifier.weight(1f).clickable { searchOpen = true }, style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "پاک کردن جست‌وجو") }
                        }
                    }
                    if (tab == JobberTab.APPLICATIONS) item(key = "header:reminders") {
                        OutlinedButton(onClick = { reminderHub = true }, modifier = Modifier.fillMaxWidth()) { JobText("یادآوری‌ها · ${reminders.size} مورد") }
                    }
                    if (tab == JobberTab.COMPANIES && companyFilter == null) item(key = "header:manageCompanyRules") {
                        OutlinedButton(onClick = { companyRulesOpen = true }, modifier = Modifier.fillMaxWidth()) { JobText("مدیریت لیست سفید و سیاه") }
                    }
                    if (tab == JobberTab.RADAR) item(key = "header:sources") {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("all" to "همه", "jobvision" to "جاب‌ویژن", "jobinja" to "جابینجا", "irantalent" to "ایران‌تلنت", "quera" to "کوئرا").forEach { (id, label) ->
                                val count = if (id == "all") visibleRadar.size else visibleRadar.count { it.source == id }
                                FilterChip(selected = sourceFilter == id, onClick = {
                                    sourceFilter = id
                                    scope.launch { radarListState.scrollToItem(0) }
                                }, label = { JobText("$label · $count") })
                            }
                            TextButton(onClick = { geoSettings = true }) { JobText(if (geo.home == null) "تنظیم منزل" else "فاصله‌ها") }
                        }
                    }
                    if (tab == JobberTab.COMPANIES && companyFilter == null) {
                        val companies = listData.companies
                        items(companies.filter { normalize(it.name.asciiDigits()).contains(normalize(query.asciiDigits())) }, key = { it.name }) { company ->
                            val name = company.name
                            val rows = company.jobs
                            Card(onClick = { companyFilter = name; query = "" }, modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CompanyMark(name)
                                    Column(Modifier.weight(1f)) {
                                        JobText(name, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
                                        JobText("${rows.size} فرصت · ${rows.count { it.key in appMap }} درخواست",
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    CompanyRuleButton(companyRules.rule(name)) { companyRuleEdit = name }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (companies.isEmpty()) item { Empty("هنوز شرکتی ثبت نشده است.") }
                    } else {
                        if (tab == JobberTab.COMPANIES) item(key = "header:company") { TextButton(onClick = { companyFilter = null }) { JobText("همه شرکت‌ها · ${companyFilter.orEmpty()}") } }
                        items(displayed, key = { it.key }) { job ->
                            JobCard(job, appMap[job.key], geo, resolver.resolve(job.job()), { mapJob(job) },
                                { vm.detailOpened(job); detailKey = job.key }, { vm.bookmark(job) }, { vm.review(job) },
                                { selected = job.key },
                                { share("${job.title}\n${job.company}\n${job.url}") })
                        }
                        if (displayed.isEmpty()) item { Empty(if (tab == JobberTab.RADAR) "نتیجه‌ای برای نمایش نیست؛ وضعیت پایش را بررسی کنید." else "هنوز موردی ثبت نشده است.") }
                    }
                }
            }
            if (radarViewOpen) RadarViewDialog(radarView, geo.home != null, close = { radarViewOpen = false }) { value ->
                vm.saveRadarView(value); radarViewOpen = false
                scope.launch { radarListState.scrollToItem(0) }
            }
            if (searchOpen && listState != null) {
                var draft by remember { mutableStateOf(query) }
                AlertDialog(onDismissRequest = { searchOpen = false }, title = { JobText("جست‌وجو در نتایج") },
                    text = { OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { JobText("عنوان، شرکت یا محله") }, visualTransformation = PersianDigitTransformation,
                        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content)) },
                    confirmButton = { TextButton(onClick = { query = draft.trim(); searchOpen = false; scope.launch { listState.scrollToItem(0) } }) { JobText("جست‌وجو") } },
                    dismissButton = { TextButton(onClick = { query = ""; searchOpen = false }) { JobText("پاک کردن") } })
            }
            if (settings) SettingsDialog(config, { settings = false }, { vm.save(it); settings = false },
                openGeo = { settings = false; geoSettings = true })
            if (aboutOpen) AlertDialog(onDismissRequest = { aboutOpen = false },
                title = { JobText("درباره جابر") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobText("نسخه ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                    JobText("شماره ساخت: ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodyMedium)
                    JobText("Mehrdad32", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } },
                confirmButton = { TextButton(onClick = { aboutOpen = false }) { JobText("بستن") } })
            if (geoSettings && geoPick == null) GeoSettingsDialog(geo, { geoSettings = false }, { geoPick = it },
                { vm.geoStore.setHome(null) }, { vm.geoStore.removeMapping(it) }) { factor, green, yellow ->
                    vm.geoStore.configure(factor, green, yellow); geoSettings = false
                }
            geoPick?.let { request ->
                val removeKey = if (geo.aliases.containsKey(request.key)) request.key
                    else request.companyKey?.takeIf { geo.aliases.containsKey(it) }
                val remove: (() -> Unit)? = if (!request.home && removeKey != null) {
                    { vm.geoStore.removeMapping(removeKey); geoPick = null }
                } else null
                GeoPickerDialog(request, geo, close = { geoPick = null }, choose = { place, reuseCompany ->
                    if (request.home) vm.geoStore.setHome(place)
                    else if (reuseCompany && request.companyKey != null) {
                        vm.geoStore.map(request.companyKey, request.companyLabel.ifBlank { request.label }, place)
                        vm.geoStore.removeMapping(request.key)
                    } else vm.geoStore.map(request.key, request.label, place)
                    geoPick = null
                }, remove = remove)
            }
            if (reminderHub) ReminderHub(reminders, config.jalali, notificationAllowed, requestReminderPermission = { requestReminderPermission() },
                openHealth = { reminderHealthOpen = true },
                close = { reminderHub = false },
                open = { key -> if (jobs.any { it.key == key }) { detailKey = key; reminderHub = false } },
                edit = { key -> reminderEdit = key }, remove = vm::removeReminder)
            if (reminderHealthOpen) ReminderHealthDialog(vm.reminderStore, config.jalali, close = { reminderHealthOpen = false },
                requestNotification = { requestReminderPermission() }, share = share)
            if (companyRulesOpen) CompanyRulesDialog(companyRules, close = { companyRulesOpen = false },
                setWhiteOnly = vm::setCompanyWhiteOnly, edit = { companyRuleEdit = it })
            companyRuleEdit?.let { name ->
                CompanyRuleEditor(name, companyRules, close = { companyRuleEdit = null }, save = { label, rule ->
                    vm.setCompanyRule(label, rule); companyRuleEdit = null
                })
            }
            if (networkDiagnostics) NetworkDiagnosticsDialog(vm, scan.busy, close = { networkDiagnostics = false }, share = share)
            if (diagnostics) AlertDialog(onDismissRequest = { diagnostics = false },
                title = { JobText("وضعیت منابع") },
                text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobText("جاب‌ویژن، ایران‌تلنت، جابینجا و کوئرا · اتصال مستقیم HTTPS")
                    JobText(scan.message)
                    JobText("کوئرا: ${if (config.queraEnabled) "فعال (آزمایشی)" else "غیرفعال"}")
                    scan.reports.forEach { r ->
                        HorizontalDivider()
                        JobText(sourceLabel(r.source) + " · " + r.keyword.ifBlank { "همه" }, fontWeight = FontWeight.Bold)
                        JobText("دریافت: ${r.fetched} / ${r.total ?: "?"} · تطبیق: ${r.matched} · ${if (r.partial) "ناقص" else "کامل"}")
                        if (r.rejected.isNotEmpty()) JobText("حذف با فیلتر: " + r.rejected.entries.joinToString("، ") { "${it.key}: ${it.value}" }, style = MaterialTheme.typography.bodySmall)
                        r.error?.let { JobText(it, color = MaterialTheme.colorScheme.error) }
                    }
                } }, confirmButton = { TextButton(onClick = { diagnostics = false }) { JobText("بستن") } },
                dismissButton = { TextButton(onClick = { share(buildString {
                    appendLine(scan.message)
                    scan.reports.forEach { r ->
                        appendLine("${sourceLabel(r.source)} | ${r.keyword} | fetched=${r.fetched} total=${r.total} matched=${r.matched} rejected=${r.rejected} partial=${r.partial} error=${r.error.orEmpty()}")
                    }
                }) }) { JobText("اشتراک گزارش") } })
            if (manual) ManualDialog(incoming.orEmpty(), { manual = false; consumeIncoming() }) { title, company, url ->
                vm.manual(title, company, url); manual = false; consumeIncoming(); selectTab(JobberTab.SAVED)
            }
            selected?.let { key -> jobs.firstOrNull { it.key == key }?.let { job ->
                ApplicationDialog(job, appMap[key], events.filter { it.jobKey == key }, config.jalali, { selected = null }, reminderMap[key], { reminderEdit = key }) { status, note, at ->
                    vm.record(key, status, note, at); selected = null
                }
            } }
            reminderEdit?.let { key -> jobs.firstOrNull { it.key == key }?.let { row ->
                ReminderEditor(row, reminderMap[key], config.jalali, close = { reminderEdit = null },
                    save = { value -> vm.saveReminder(value); reminderEdit = null; if (!notificationAllowed) requestReminderPermission() },
                    remove = { vm.removeReminder(key); reminderEdit = null })
            } }
        }
    }
}
@Composable private fun RadarPanel(opportunities: Int, applications: Int, saved: Int,
    scan: ir.mehrdad32.jobber.ScanState, config: SearchConfig, hasCache: Boolean,
    expanded: Boolean, onToggle: () -> Unit,
    onScan: () -> Unit, onSettings: () -> Unit, onTab: (JobberTab) -> Unit,
    resultSummary: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, c.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.primaryContainer,
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Search, null, tint = c.onPrimaryContainer, modifier = Modifier.size(25.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    JobText("رادار فرصت‌های شغلی", style = MaterialTheme.typography.titleMedium)
                    JobText(
                        "پایش فرصت‌ها در منابع کاریابی",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant
                    )
                }
                FilledTonalIconButton(onClick = onToggle) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        if (expanded) "جمع کردن خلاصه رادار" else "باز کردن خلاصه رادار"
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("فرصت", opportunities, Modifier.weight(1f), { onTab(JobberTab.RADAR) })
                Metric("درخواست", applications, Modifier.weight(1f), { onTab(JobberTab.APPLICATIONS) })
                Metric("ذخیره", saved, Modifier.weight(1f), { onTab(JobberTab.SAVED) })
            }

            Button(
                onClick = onScan,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.primary)
            ) {
                Icon(if (scan.busy) Icons.Default.Close else Icons.Default.Refresh, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                JobText(
                    if (scan.busy) "لغو پایش" else "به‌روزرسانی فرصت‌ها",
                    fontWeight = FontWeight.Bold,
                    color = c.onPrimary
                )
            }

            if (scan.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)))
                JobText(scan.message, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            }

            if (expanded) {
                HorizontalDivider(color = c.outlineVariant)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    JobText("خلاصه پایش", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onSettings) { JobText("تنظیمات فیلتر") }
                }
                JobText(scan.message, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)

                val enabledSources = listOfNotNull(
                    "jobvision".takeIf { config.jobVisionEnabled },
                    "irantalent".takeIf { config.iranTalentEnabled },
                    "jobinja".takeIf { config.jobinjaEnabled },
                    "quera".takeIf { config.queraEnabled }
                )
                val unverified = enabledSources.filter {
                    it in scan.snapshot.incompleteSources || it !in scan.snapshot.keysBySource
                }
                if (hasCache && (scan.reports.isEmpty() || unverified.isNotEmpty())) {
                    JobText(
                        if (unverified.isEmpty()) "نمایش آخرین نتایج ذخیره‌شده"
                        else "کش تأییدنشده: " + unverified.joinToString("، ") { sourceLabel(it) },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceVariant
                    )
                }
                resultSummary()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetaChip(if (config.city == "tehran") "تهران" else "همه شهرها")
                    MetaChip("${config.minimum}+ میلیون")
                    MetaChip("${config.keywords().size} عبارت")
                }
                JobText(
                    listOfNotNull(
                        "جاب‌ویژن".takeIf { config.jobVisionEnabled },
                        "ایران‌تلنت".takeIf { config.iranTalentEnabled },
                        "جابینجا".takeIf { config.jobinjaEnabled },
                        "کوئرا".takeIf { config.queraEnabled }
                    ).joinToString(" · ") + " | حقوق نامشخص محفوظ",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceVariant
                )
            }
        }
    }
}

@Composable private fun Metric(label: String, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = c.surfaceContainerLow,
        border = BorderStroke(1.dp, c.outlineVariant)
    ) {
        Column(
            Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            JobText(
                count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = c.primary
            )
            JobText(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        }
    }
}
@Composable internal fun CompanyMark(name: String) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) {
            JobText(name.trim().firstOrNull()?.uppercase() ?: "؟", color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable internal fun MetaChip(text: String, accent: Boolean = false) {
    Surface(shape = RoundedCornerShape(999.dp),
        color = if (accent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
        JobText(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall,
            color = if (accent) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable internal fun ApplicationChip(value: String) {
    val c = MaterialTheme.colorScheme
    val negative = value in setOf("REJECTED", "WITHDRAWN")
    val muted = value in setOf("ARCHIVED", "NO_RESPONSE")
    Surface(shape = RoundedCornerShape(999.dp),
        color = if (negative) c.errorContainer else if (muted) c.surfaceContainerHigh else c.secondaryContainer) {
        JobText(stage(value), Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, color = if (negative) c.onErrorContainer
                else if (muted) c.onSurfaceVariant else c.onSecondaryContainer)
    }
}
@Composable internal fun Empty(text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(24.dp)) {
            Icon(Icons.Default.Search, null, Modifier.padding(18.dp).size(32.dp), tint = MaterialTheme.colorScheme.primary)
        }
        JobText("موردی برای نمایش نیست", style = MaterialTheme.typography.titleMedium)
        JobText(text, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
    }
}
internal fun salaryLabel(job: JobRow): String = when {
    job.salaryMin != null && job.salaryMax != null -> "${job.salaryMin} تا ${job.salaryMax} میلیون تومان"
    job.salaryMin != null -> "از ${job.salaryMin} میلیون تومان"
    job.salaryMax != null -> "تا ${job.salaryMax} میلیون تومان"
    else -> "حقوق نامشخص"
}
internal fun workLabel(job: JobRow): String =
    listOf(job.workType, "دورکاری".takeIf { job.remote && !job.workType.contains("دورکاری") }.orEmpty())
        .filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "نوع همکاری نامشخص" }

@Composable private fun JobCard(job: JobRow, application: ApplicationRow?, geo: GeoState, estimate: GeoEstimate?, mapLocation: () -> Unit,
    details: () -> Unit, bookmark: () -> Unit,
    review: () -> Unit, select: () -> Unit, share: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(
        onClick = details,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, c.outlineVariant)
    ) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                JobText(
                    job.company.ifBlank { "کارفرما نامشخص" },
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (job.newPending && !job.reviewed) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = c.primaryContainer,
                        modifier = Modifier.padding(horizontal = 5.dp)
                    ) {
                        JobText(
                            "جدید",
                            Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                SourceChip(job.source)
            }

            JobText(
                job.title,
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            GeoLocationLine(job, estimate, geo, mapLocation)

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    JobText("حقوق اعلام‌شده", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    JobText(
                        salaryLabel(job),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MetaChip(workLabel(job))
            }

            HorizontalDivider(color = c.outlineVariant)

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    application?.let { ApplicationChip(it.stage) }
                    if (job.expired) MetaChip("منقضی")
                }
                IconButton(onClick = bookmark, modifier = Modifier.size(40.dp)) {
                    Icon(
                        if (job.bookmarked) Icons.Default.Star else Icons.Default.FavoriteBorder,
                        if (job.bookmarked) "حذف ذخیره" else "ذخیره",
                        tint = if (job.bookmarked) c.primary else c.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = share, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Share, "اشتراک‌گذاری", modifier = Modifier.size(20.dp), tint = c.onSurfaceVariant)
                }
                IconButton(onClick = review, modifier = Modifier.size(40.dp)) {
                    Icon(
                        painterResource(if (job.reviewed) R.drawable.ic_eye_off else R.drawable.ic_eye),
                        if (job.reviewed) "بازگرداندن به دیده‌نشده‌ها" else "علامت‌گذاری دیده‌شده",
                        modifier = Modifier.size(20.dp),
                        tint = if (job.reviewed) c.primary else c.onSurfaceVariant
                    )
                }
                IconButton(onClick = select, modifier = Modifier.size(40.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_application),
                        if (application == null) "ثبت درخواست" else "پیگیری درخواست",
                        modifier = Modifier.size(20.dp),
                        tint = if (application != null) c.primary else c.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable private fun SettingsDialog(config: SearchConfig, close: () -> Unit, save: (SearchConfig) -> Unit, openGeo: () -> Unit) {
    var terms by remember(config) { mutableStateOf(config.terms) }
    var exclude by remember(config) { mutableStateOf(config.exclude) }
    var min by remember(config) { mutableStateOf(config.minimum.toString()) }
    var pages by remember(config) { mutableStateOf(config.pages.toString()) }
    var city by remember(config) { mutableStateOf(config.city) }
    var hide by remember(config) { mutableStateOf(config.hideSeen) }
    var jalali by remember(config) { mutableStateOf(config.jalali) }
    var jobVision by remember(config) { mutableStateOf(config.jobVisionEnabled) }
    var iranTalent by remember(config) { mutableStateOf(config.iranTalentEnabled) }
    var jobinja by remember(config) { mutableStateOf(config.jobinjaEnabled) }
    var quera by remember(config) { mutableStateOf(config.queraEnabled) }
    var preferred by remember(config) { mutableStateOf(config.salaryPreferred.toString()) }
    var high by remember(config) { mutableStateOf(config.salaryHigh.toString()) }
    var small by remember(config) { mutableStateOf(config.companySmall.toString()) }
    var medium by remember(config) { mutableStateOf(config.companyMedium.toString()) }
    val preferredValue = preferred.asciiDigits().toLongOrNull()
    val highValue = high.asciiDigits().toLongOrNull()
    val smallValue = small.asciiDigits().toIntOrNull()
    val mediumValue = medium.asciiDigits().toIntOrNull()
    val bandsValid = preferredValue != null && highValue != null && preferredValue in 1L..10000L && highValue in (preferredValue + 1)..10000L &&
        smallValue != null && mediumValue != null && smallValue in 1..100000 && mediumValue in smallValue..100000
    val valid = min.asciiDigits().toLongOrNull() in 0L..10000L && pages.asciiDigits().toIntOrNull() in 1..5 &&
        terms.lines().count { it.isNotBlank() } <= 40 && (jobVision || iranTalent || jobinja || quera) && bandsValid
    AlertDialog(onDismissRequest = close, title = { JobText("تنظیمات پایش") },
        text = { Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = openGeo, modifier = Modifier.fillMaxWidth()) { JobText("موقعیت منزل و نگاشت محله‌ها") }
            OutlinedTextField(terms, { terms = it }, textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                visualTransformation = PersianDigitTransformation, label = { JobText("عبارت‌ها، هر خط یکی (حداکثر ۴۰)") }, minLines = 4, maxLines = 6)
            OutlinedTextField(exclude, { exclude = it }, textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                visualTransformation = PersianDigitTransformation, label = { JobText("عبارت‌های ممنوع، هر خط یکی") }, minLines = 2)
            OutlinedTextField(min, { min = it.asciiDigits() }, textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                visualTransformation = PersianDigitTransformation, label = { JobText("حداقل سقف حقوق، میلیون تومان") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(pages, { pages = it.asciiDigits() }, textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                visualTransformation = PersianDigitTransformation, label = { JobText("صفحه برای هر عبارت (۱–۵)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(city == "tehran", { city = if (it) "tehran" else "" }); JobText("فقط تهران") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(hide, { hide = it }); JobText("مخفی کردن دیده‌شده‌ها") }
            HorizontalDivider()
            JobText("رنگ‌بندی حقوق و اندازه شرکت", style = MaterialTheme.typography.titleMedium)
            JobText("حقوق (میلیون تومان): زیر مرز مطلوب نارنجی، کف حقوق بالا سبز؛ موارد مبهم خنثی.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BandField(preferred, { preferred = it }, "مرز مطلوب", Modifier.weight(1f))
                BandField(high, { high = it }, "حقوق بالا", Modifier.weight(1f))
            }
            JobText("اندازه شرکت (نفر): کمتر از مرز اول قرمز، تا مرز دوم نارنجی، بیشتر سبز.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BandField(small, { small = it }, "مرز اول", Modifier.weight(1f))
                BandField(medium, { medium = it }, "مرز دوم", Modifier.weight(1f))
            }
            if (!bandsValid) JobText("مرزهای رنگ‌بندی معتبر نیستند.", color = MaterialTheme.colorScheme.error)
            HorizontalDivider()
            JobText("تقویم", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(jalali, { jalali = true }); JobText("شمسی")
                RadioButton(!jalali, { jalali = false }); JobText("میلادی") }
            HorizontalDivider()
            JobText("منابع جست‌وجو", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(jobVision, { jobVision = it }); JobText("جاب‌ویژن") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(iranTalent, { iranTalent = it }); JobText("ایران‌تلنت (آزمایشی)") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(jobinja, { jobinja = it }); JobText("جابینجا (آزمایشی)") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(quera, { quera = it }); JobText("کوئرا (آزمایشی)") }
            TextButton(onClick = { terms = SearchConfig.DEFAULT_TERMS }) { JobText("بازنشانی عبارت‌های مدیریتی") }
        } }, confirmButton = { TextButton(enabled = valid, onClick = {
            save(SearchConfig(terms, exclude, city, min.asciiDigits().toLong(), pages.asciiDigits().toInt(), hide, jalali, jobVision, iranTalent, jobinja,
                preferred.asciiDigits().toLong(), high.asciiDigits().toLong(), small.asciiDigits().toInt(), medium.asciiDigits().toInt(), quera))
        }) { JobText("ذخیره") } }, dismissButton = { TextButton(onClick = close) { JobText("لغو") } })
}
@Composable private fun BandField(value: String, change: (String) -> Unit, label: String, modifier: Modifier) {
    OutlinedTextField(value, change, modifier, singleLine = true, label = { JobText(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), visualTransformation = PersianDigitTransformation,
        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr))
}
@Composable private fun ManualDialog(initialUrl: String, close: () -> Unit, save: (String, String, String) -> Unit) {
    var title by remember(initialUrl) { mutableStateOf("") }
    var company by remember(initialUrl) { mutableStateOf("") }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    AlertDialog(onDismissRequest = close, title = { JobText("افزودن فرصت") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                visualTransformation = PersianDigitTransformation, label = { JobText("عنوان شغلی") })
            OutlinedTextField(company, { company = it }, textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                visualTransformation = PersianDigitTransformation, label = { JobText("شرکت") })
            OutlinedTextField(url, { url = it }, textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr), label = { JobText("لینک (اختیاری)") })
        } }, confirmButton = { TextButton(enabled = title.isNotBlank() && company.isNotBlank() &&
            (url.isBlank() || url.startsWith("https://") || url.startsWith("http://")),
            onClick = { save(title, company, url.trim()) }) { JobText("ذخیره") } },
        dismissButton = { TextButton(onClick = close) { JobText("لغو") } })
}
@Composable private fun ApplicationDialog(job: JobRow, app: ApplicationRow?, events: List<EventRow>,
    jalali: Boolean, close: () -> Unit, reminder: JobReminder?, editReminder: () -> Unit, save: (ApplicationStage, String, Long) -> Unit) {
    var status by remember(job.key, app?.stage) { mutableStateOf(ApplicationStage.entries.firstOrNull { it.name == app?.stage } ?: ApplicationStage.APPLIED) }
    var note by remember(job.key) { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var chosenDate by remember(job.key, jalali) { mutableStateOf(JobDates.date(System.currentTimeMillis(), jalali)) }
    var chosenTime by remember(job.key, jalali) { mutableStateOf(JobDates.time(System.currentTimeMillis(), jalali)) }
    val chosen = JobDates.parse(chosenDate, chosenTime, jalali)
    val valid = chosen != null && chosen <= System.currentTimeMillis()
    AlertDialog(onDismissRequest = close, title = { JobText(job.company.ifBlank { job.title }) },
        text = { Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            JobText(job.title, Modifier.fillMaxWidth())
            app?.let { JobText("ثبت اولیه: ${JobDates.format(it.appliedAt, jalali)}", style = MaterialTheme.typography.bodySmall) }
            Box {
                OutlinedButton(onClick = { expanded = true }) { JobText(status.fa) }
                DropdownMenu(expanded, { expanded = false }) {
                    ApplicationStage.entries.forEach { s -> DropdownMenuItem(text = { JobText(s.fa) }, onClick = { status = s; expanded = false }) }
                }
            }
            if (app == null) {
                JobText("تاریخ و ساعت ارسال رزومه", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0 to "امروز", 1 to "دیروز", 3 to "۳ روز پیش").forEach { (days, name) ->
                        TextButton(onClick = {
                            val value = JobDates.daysAgo(days, jalali)
                            chosenDate = JobDates.date(value, jalali)
                            chosenTime = JobDates.time(value, jalali)
                        }) { JobText(name) }
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(chosenDate, { chosenDate = it.asciiDigits() }, Modifier.weight(1.4f), singleLine = true,
                            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                            visualTransformation = PersianDigitTransformation,
                            label = { JobText(if (jalali) "شمسی" else "میلادی") }, isError = !valid)
                        OutlinedTextField(chosenTime, { chosenTime = it.asciiDigits() }, Modifier.weight(1f), singleLine = true,
                            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                            visualTransformation = PersianDigitTransformation,
                            label = { JobText("HH:mm") }, isError = !valid)
                    }
                }
                if (!valid) JobText("تاریخ یا ساعت نامعتبر یا در آینده است.", color = MaterialTheme.colorScheme.error)
            }
            OutlinedTextField(note, { note = it }, textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                visualTransformation = PersianDigitTransformation, label = { JobText("یادداشت این مرحله") }, minLines = 2)
            OutlinedButton(onClick = editReminder, modifier = Modifier.fillMaxWidth()) {
                JobText(reminder?.let { "${it.kind.fa} · ${JobDates.format(it.at, jalali)}" } ?: "تنظیم یادآوری")
            }
            if (events.isNotEmpty()) JobText("تاریخچه درخواست", style = MaterialTheme.typography.titleMedium)
            events.forEach { event ->
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ApplicationChip(event.stage)
                            JobText(JobDates.format(event.at, jalali), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (event.note.isNotBlank()) JobText(event.note, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            if (app == null) JobText("ثبت محلی است؛ رزومه از این برنامه ارسال نمی‌شود.", style = MaterialTheme.typography.bodySmall)
        } }, confirmButton = { TextButton(enabled = app != null || valid, onClick = { save(status, note, if (app == null) chosen ?: return@TextButton else System.currentTimeMillis()) }) { JobText("ثبت وضعیت") } },
        dismissButton = { TextButton(onClick = close) { JobText("بستن") } })
}
