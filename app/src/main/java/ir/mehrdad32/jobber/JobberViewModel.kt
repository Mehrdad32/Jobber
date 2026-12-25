package ir.mehrdad32.jobber

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import ir.mehrdad32.jobber.data.*
import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job as CoroutineJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.supervisorScope
import java.util.UUID

data class ScanState(val busy: Boolean = false, val message: String = "هنوز پایش انجام نشده",
    val reports: List<SearchReport> = emptyList(), val snapshot: RadarSnapshot = RadarSnapshot())

class JobberViewModel(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, JobDatabase::class.java, "jobber.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
    private val dao = db.dao()
    private val settings = SettingsStore(app)
    internal val geoStore = GeoStore(app)
    internal val reminderStore = ReminderStore.get(app)
    internal fun saveReminder(value: JobReminder) = write { reminderStore.save(value) }
    internal fun removeReminder(key: String) = write { reminderStore.remove(key) }
    private val providers = listOf(JobVisionProvider(), IranTalentProvider(), JobinjaProvider(), QueraProvider())
    internal val networkEvents = NetworkDiagnostics.events
    internal val diagnosticSources = providers.map { it.source } + "scan"
    private val _probeSource = MutableStateFlow<String?>(null)
    internal val probeSource = _probeSource.asStateFlow()

    internal fun clearNetworkDiagnostics() { NetworkDiagnostics.clear() }

    internal fun probeProvider(source: String) {
        if (_probeSource.value != null || _scan.value.busy || running?.isActive == true) return
        val provider = providers.firstOrNull { it.source == source } ?: return
        _probeSource.value = source
        viewModelScope.launch {
            try {
                NetworkDiagnostics.record(source, "TEST", "Start: first page, Tehran, no keyword or local filters")
                val page = try {
                    provider.search("", "tehran", 1, provider.pageSize)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    NetworkDiagnostics.failure(source, "LIST", e)
                    return@launch
                }
                NetworkDiagnostics.record(source, "LIST",
                    "Parsed=${page.jobs.size} · total=${page.total ?: "?"} · warning=${page.warning != null}")
                val sample = page.jobs.firstOrNull()
                if (sample == null) {
                    NetworkDiagnostics.record(source, "DETAIL", "Skipped: no job returned")
                } else {
                    try {
                        val info = provider.details(sample.externalId)
                        NetworkDiagnostics.record(source, "DETAIL",
                            "Parsed · fields=${info.fields.size} · description=${info.description.isNotBlank()} · requirements=${info.requirements.isNotBlank()}")
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { NetworkDiagnostics.failure(source, "DETAIL", e) }
                }
            } finally {
                NetworkDiagnostics.record(source, "TEST", "Finished")
                _probeSource.value = null
            }
        }
    }

    data class DetailState(val key: String = "", val loading: Boolean = false,
        val result: JobDetails? = null, val error: String? = null)
    private val _detail = MutableStateFlow(DetailState())
    val detail = _detail.asStateFlow()
    private var detailTask: CoroutineJob? = null
    private val translator = JobTranslator(app)
    private var translationTask: CoroutineJob? = null
    data class TranslationState(val key: String = "", val loading: Boolean = false,
        val result: TranslatedJob? = null, val error: String? = null, val show: Boolean = false)
    private val _translation = MutableStateFlow(TranslationState())
    val translation = _translation.asStateFlow()

    fun translate(row: JobRow) {
        val info = _detail.value.takeIf { it.key == row.key }?.result
        val current = _translation.value
        if (current.key == row.key && current.loading) return
        if (current.key == row.key && current.result != null) {
            _translation.value = current.copy(show = !current.show)
            return
        }
        translationTask?.cancel()
        _translation.value = TranslationState(row.key, loading = true)
        translationTask = viewModelScope.launch {
            try {
                val result = translator.translate(row.title, info?.description.orEmpty(), info?.requirements.orEmpty())
                _translation.value = TranslationState(row.key, result = result, show = true)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                _translation.value = TranslationState(row.key, error = e.message ?: "ترجمه ناموفق بود")
            }
        }
    }

    override fun onCleared() {
        translator.close()
        super.onCleared()
    }
    fun loadDetails(row: JobRow) {
        detailTask?.cancel()
        translationTask?.cancel()
        _translation.value = TranslationState(row.key)
        val provider = providers.firstOrNull { it.source == row.source }
        _detail.value = DetailState(row.key, loading = provider != null)
        if (provider == null) return
        detailTask = viewModelScope.launch {
            try {
                val result = provider.details(row.externalId)
                NetworkDiagnostics.record(row.source, "DETAIL", "Parsed · fields=${result.fields.size} · description=${result.description.isNotBlank()}")
                _detail.value = DetailState(row.key, result = result)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                NetworkDiagnostics.failure(row.source, "DETAIL", e)
                _detail.value = DetailState(row.key, error = e.message ?: "دریافت جزئیات ناموفق")
            }
        }
    }
    val jobs = dao.jobs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val applications = dao.applications().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val events = dao.events().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val config = settings.config.stateIn(viewModelScope, SharingStarted.Eagerly, SearchConfig())
    val radarView = settings.radarView.stateIn(viewModelScope, SharingStarted.Eagerly, RadarViewOptions())
    val companyRules = settings.companyRules.stateIn(viewModelScope, SharingStarted.Eagerly, CompanyRules())
    fun setCompanyRule(name: String, rule: CompanyRule) = write { settings.setCompanyRule(name, rule) }
    fun setCompanyWhiteOnly(enabled: Boolean) = write { settings.setCompanyWhiteOnly(enabled) }
    private val radarStore = RadarSnapshotStore(app)
    private val _scan = MutableStateFlow(ScanState(snapshot = radarStore.load()))
    val scan = _scan.asStateFlow()
    private val listInputs = combine(jobs, applications, config, radarView, companyRules) {
            currentJobs, currentApplications, currentConfig, currentRadarView, currentCompanyRules ->
        JobberListInputs(currentJobs, currentApplications, currentConfig, currentRadarView, currentCompanyRules)
    }
    internal val listState = combine(
        listInputs,
        geoStore.state,
        scan.map { it.snapshot }.distinctUntilChanged()
    ) { inputs, geo, snapshot ->
        buildJobberListState(inputs, snapshot, geo)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JobberListState())

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private var running: CoroutineJob? = null

    fun clearMessage() { _message.value = null }
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try { block() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _message.value = e.message ?: "خطای ذخیره اطلاعات" }
        }
    }
    fun save(c: SearchConfig) = write { settings.save(c) }
    fun saveRadarView(value: RadarViewOptions) = write { settings.saveRadarView(value) }
    fun bookmark(row: JobRow) = write { dao.bookmark(row.key, !row.bookmarked) }
    fun review(row: JobRow) = write { dao.review(row.key, !row.reviewed) }
    fun detailOpened(row: JobRow) = write { dao.detailOpened(row.key) }
    fun originalClicked(row: JobRow) = write { dao.originalClicked(row.key) }
    fun record(key: String, stage: ApplicationStage, note: String, at: Long) = write {
        dao.record(key, stage.name, at, note.trim())
    }
    fun manual(title: String, company: String, url: String) = write {
        val id = Regex("^https://(?:www\\.)?jobvision\\.ir/jobs/(\\d+)(?:[/?#].*)?$").matchEntire(url)?.groupValues?.get(1)
        val job = ir.mehrdad32.jobber.domain.Job(if (id == null) "manual" else "jobvision",
            id ?: UUID.randomUUID().toString(), title.trim(), company.trim(), url = url)
        val existing = dao.find(job.key)
        if (existing == null) dao.put(JobRow.from(job, System.currentTimeMillis()).copy(bookmarked = true))
        else dao.bookmark(job.key, true)
    }
    fun cancel() { running?.cancel() }
    fun start() {
        if (running?.isActive == true || _probeSource.value != null) return
        val c = config.value
        running = viewModelScope.launch {
            _scan.value = _scan.value.copy(busy = true, message = "در حال اتصال به منابع", reports = emptyList())
            try {
                val enabled = providers.filter {
                    (it.source == "jobvision" && c.jobVisionEnabled) ||
                        (it.source == "irantalent" && c.iranTalentEnabled) ||
                        (it.source == "jobinja" && c.jobinjaEnabled) ||
                        (it.source == "quera" && c.queraEnabled)
                }
                require(enabled.isNotEmpty()) { "حداقل یک منبع فعال کنید" }
                val scanStartedAt = System.nanoTime()
                NetworkDiagnostics.record("scan", "START", "EnabledSources=${enabled.size} · SourceIds=${enabled.joinToString(",") { it.source }} · MaxConcurrency=3 · PagesPerSource=${c.pages.coerceIn(1, 5)}")
                val sourceGate = Semaphore(3)
                val all = supervisorScope {
                    enabled.map { p ->
                        async {
                            sourceGate.withPermit {
                                val sourceStartedAt = System.nanoTime()
                                NetworkDiagnostics.record(p.source, "SCAN_START", "Search started")
                                try {
                                    val result = SearchEngine(p).scan(c) { index, count, term ->
                                        _scan.value = _scan.value.copy(message = "${sourceLabel(p.source)} · $index از $count · $term")
                                    }
                                    result.reports.forEach { report ->
                                        val rejected = report.rejected.entries.joinToString(", ") { "${it.key}=${it.value}" }.ifBlank { "-" }
                                        val mode = if (p.usesServerKeywordSearch) "server" else "local"
                                        NetworkDiagnostics.record(p.source, "SCAN", "Mode=$mode · Fetched=${report.fetched} · matched=${report.matched} · total=${report.total ?: "?"} · rejected=$rejected · partial=${report.partial} · error=${report.error != null}")
                                    }
                                    val sourceElapsed = (System.nanoTime() - sourceStartedAt) / 1_000_000L
                                    NetworkDiagnostics.record(p.source, "SCAN_DONE", "Elapsed=${sourceElapsed}ms · Terms=${result.reports.size} · Jobs=${result.jobs.size} · Failed=${result.failed} · Partial=${result.partial}", durationMs = sourceElapsed)
                                    p.source to result
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    val sourceElapsed = (System.nanoTime() - sourceStartedAt) / 1_000_000L
                                    NetworkDiagnostics.failure(p.source, "SCAN", e)
                                    NetworkDiagnostics.record(p.source, "SCAN_DONE", "Elapsed=${sourceElapsed}ms · Failed=true", durationMs = sourceElapsed)
                                    p.source to SearchOutcome(emptyList(), listOf(
                                        SearchReport("", 0, null, e.message ?: e.javaClass.simpleName, true, p.source)
                                    ))
                                }
                            }
                        }
                    }.awaitAll()
                }
                val outcome = SearchOutcome(all.flatMap { it.second.jobs }.distinctBy { it.key }, all.flatMap { it.second.reports })
                val now = System.currentTimeMillis()
                val cacheStartedAt = System.nanoTime()
                dao.cache(outcome.jobs.map { JobRow.from(it, now) })
                val cacheElapsed = (System.nanoTime() - cacheStartedAt) / 1_000_000L
                val totalElapsed = (System.nanoTime() - scanStartedAt) / 1_000_000L
                val successfulSources = all.count { (_, result) -> result.reports.isNotEmpty() && result.reports.any { it.error == null } }
                NetworkDiagnostics.record("scan", "SUMMARY",
                    "Elapsed=${totalElapsed}ms · EnabledSources=${enabled.size} · CompletedSources=${successfulSources} · SourceIds=${enabled.joinToString(",") { it.source }} · Jobs=${outcome.jobs.size} · Reports=${outcome.reports.size} · DbCache=${cacheElapsed}ms",
                    durationMs = totalElapsed)
                // Publish one consistent per-source snapshot only after the Room transaction.
                val snapshot = all.fold(_scan.value.snapshot) { previous, (source, result) ->
                    previous.afterScan(source, result)
                }
                radarStore.save(snapshot)
                val message = when {
                    outcome.failed -> "دریافت ناموفق؛ نتایج قبلی حفظ شده‌اند."
                    outcome.partial -> "${outcome.jobs.size} نتیجه در پایش جدید · پوشش ناقص؛ کش منابع ناقص حفظ شد."
                    else -> "${outcome.jobs.size} نتیجه · پایش عبارت‌ها کامل شد."
                }
                _scan.value = ScanState(false, message, outcome.reports, snapshot)
            } catch (e: CancellationException) {
                _scan.value = _scan.value.copy(busy = false, message = "پایش لغو شد؛ داده قبلی حفظ شد.")
                throw e
            } catch (e: Exception) {
                _scan.value = _scan.value.copy(busy = false, message = "خطا: ${e.message}")
            }
        }
    }
}
