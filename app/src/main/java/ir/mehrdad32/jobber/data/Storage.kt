package ir.mehrdad32.jobber.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "jobs")
data class JobRow(
    @PrimaryKey val key: String, val source: String, val externalId: String,
    val title: String, val company: String, val city: String, val region: String,
    val salaryMin: Long?, val salaryMax: Long?, val posted: String, val daysLeft: Int?,
    val expired: Boolean, val url: String, val remote: Boolean, val lastSeen: Long,
    val bookmarked: Boolean = false, val reviewed: Boolean = false,
    @ColumnInfo(defaultValue = "''") val workType: String = "",
    @ColumnInfo(defaultValue = "0") val firstDiscoveredAt: Long = 0,
    @ColumnInfo(defaultValue = "0") val detailOpenCount: Long = 0,
    @ColumnInfo(defaultValue = "0") val originalClickCount: Long = 0,
    @ColumnInfo(defaultValue = "0") val newPending: Boolean = false
) {
    fun job() = Job(source, externalId, title, company, city, region, salaryMin, salaryMax, posted, daysLeft, expired, url, remote, workType)
    companion object {
        fun from(job: Job, now: Long) = JobRow(job.key, job.source, job.externalId, job.title,
            job.company, job.city, job.region, job.salaryMin, job.salaryMax, job.posted,
            job.daysLeft, job.expired, job.url, job.remote, now, workType = job.workType)
    }
}

/** Preserve local interaction metadata when the provider refreshes a job. */
internal fun mergeScanRow(row: JobRow, old: JobRow?): JobRow =
    if (old == null) row.copy(firstDiscoveredAt = row.lastSeen, newPending = !row.reviewed)
    else row.copy(bookmarked = old.bookmarked, reviewed = old.reviewed,
        workType = row.workType.ifBlank { old.workType },
        firstDiscoveredAt = old.firstDiscoveredAt, detailOpenCount = old.detailOpenCount,
        originalClickCount = old.originalClickCount, newPending = old.newPending)

@Entity(tableName = "applications")
data class ApplicationRow(@PrimaryKey val jobKey: String, val stage: String, val appliedAt: Long,
    val updatedAt: Long, val note: String = "")

@Entity(tableName = "events", indices = [Index("jobKey")])
data class EventRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val jobKey: String,
    val stage: String, val at: Long, val note: String = "")

@Dao
abstract class JobDao {
    @Query("SELECT * FROM jobs ORDER BY posted DESC, lastSeen DESC") abstract fun jobs(): Flow<List<JobRow>>
    @Query("SELECT * FROM applications ORDER BY updatedAt DESC") abstract fun applications(): Flow<List<ApplicationRow>>
    @Query("SELECT * FROM events ORDER BY at DESC, id DESC") abstract fun events(): Flow<List<EventRow>>
    @Query("SELECT * FROM jobs WHERE `key` = :key") abstract suspend fun find(key: String): JobRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun put(row: JobRow)
    @Query("UPDATE jobs SET bookmarked = :value WHERE `key` = :key") abstract suspend fun bookmark(key: String, value: Boolean)
    @Query("UPDATE jobs SET reviewed = :value, newPending = CASE WHEN :value = 1 THEN 0 ELSE newPending END WHERE `key` = :key") abstract suspend fun review(key: String, value: Boolean)
    @Query("UPDATE jobs SET detailOpenCount = detailOpenCount + 1, newPending = 0 WHERE `key` = :key") abstract suspend fun detailOpened(key: String)
    @Query("UPDATE jobs SET originalClickCount = originalClickCount + 1, newPending = 0 WHERE `key` = :key") abstract suspend fun originalClicked(key: String)
    @Query("SELECT * FROM applications WHERE jobKey = :key") abstract suspend fun application(key: String): ApplicationRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putApplication(row: ApplicationRow)
    @Insert abstract suspend fun putEvent(event: EventRow)
    @Transaction open suspend fun cache(rows: List<JobRow>) {
        rows.forEach { row ->
            val old = find(row.key)
            put(mergeScanRow(row, old))
        }
    }
    @Transaction open suspend fun record(key: String, stage: String, at: Long, note: String) {
        require(find(key) != null)
        val old = application(key)
        require(at <= System.currentTimeMillis()) { "تاریخ ثبت نمی‌تواند در آینده باشد" }
        require(old == null || at >= old.updatedAt) { "تاریخ مرحله نباید قبل از آخرین وضعیت باشد" }
        if (old?.stage == stage && note.isBlank()) return
        putApplication(ApplicationRow(key, stage, old?.appliedAt ?: at, at,
            if (note.isBlank()) old?.note.orEmpty() else note))
        putEvent(EventRow(jobKey = key, stage = stage, at = at, note = note))
    }
}
@Database(entities = [JobRow::class, ApplicationRow::class, EventRow::class], version = 3, exportSchema = true)
abstract class JobDatabase : RoomDatabase() {
    abstract fun dao(): JobDao
}
internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE jobs ADD COLUMN workType TEXT NOT NULL DEFAULT ''")
    }
}
internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE jobs ADD COLUMN firstDiscoveredAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE jobs ADD COLUMN detailOpenCount INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE jobs ADD COLUMN originalClickCount INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE jobs ADD COLUMN newPending INTEGER NOT NULL DEFAULT 0")
    }
}
private val Context.settingsStore by preferencesDataStore(name = "jobber_settings")
class SettingsStore(private val context: Context) {
    private val terms = stringPreferencesKey("terms")
    private val exclude = stringPreferencesKey("exclude")
    private val city = stringPreferencesKey("city")
    private val minimum = longPreferencesKey("minimum")
    private val pages = intPreferencesKey("pages")
    private val hideSeen = booleanPreferencesKey("hide_seen")
    private val jalali = booleanPreferencesKey("jalali")
    private val jobVision = booleanPreferencesKey("jobvision_enabled")
    private val iranTalent = booleanPreferencesKey("irantalent_enabled")
    private val jobinja = booleanPreferencesKey("jobinja_enabled")
    private val quera = booleanPreferencesKey("quera_enabled")
    private val salaryPreferred = longPreferencesKey("salary_preferred")
    private val salaryHigh = longPreferencesKey("salary_high")
    private val companySmall = intPreferencesKey("company_small")
    private val companyMedium = intPreferencesKey("company_medium")
    private val companyWhite = stringSetPreferencesKey("company_rules_white")
    private val companyBlack = stringSetPreferencesKey("company_rules_black")
    private val companyWhiteOnly = booleanPreferencesKey("company_rules_white_only")

    val companyRules = context.settingsStore.data.map { p ->
        CompanyRules(p[companyWhite].orEmpty(), p[companyBlack].orEmpty(), p[companyWhiteOnly] ?: false)
    }

    suspend fun setCompanyRule(name: String, rule: CompanyRule) {
        context.settingsStore.edit { p ->
            val rules = CompanyRules(p[companyWhite].orEmpty(), p[companyBlack].orEmpty(), p[companyWhiteOnly] ?: false)
                .withRule(name, rule)
            p[companyWhite] = rules.white
            p[companyBlack] = rules.black
        }
    }

    suspend fun setCompanyWhiteOnly(enabled: Boolean) {
        context.settingsStore.edit { p -> p[companyWhiteOnly] = enabled }
    }

    private val radarOrder = stringPreferencesKey("radar_view_order")
    private val radarNewOnly = booleanPreferencesKey("radar_view_new_only")
    private val radarUnopened = booleanPreferencesKey("radar_view_unopened")
    private val radarNotApplied = booleanPreferencesKey("radar_view_not_applied")
    private val radarMaxDistance = doublePreferencesKey("radar_view_max_distance")
    private val radarUnknownDistance = booleanPreferencesKey("radar_view_unknown_distance")

    val radarView = context.settingsStore.data.map { p ->
        RadarViewOptions(
            order = RadarOrder.entries.firstOrNull { it.name == p[radarOrder] } ?: RadarOrder.DEFAULT,
            newOnly = p[radarNewOnly] ?: false,
            unopenedOnly = p[radarUnopened] ?: false,
            notAppliedOnly = p[radarNotApplied] ?: false,
            maxDistanceKm = p[radarMaxDistance]?.takeIf { it.isFinite() && it in 0.1..200.0 },
            includeUnknownDistance = p[radarUnknownDistance] ?: true
        )
    }

    suspend fun saveRadarView(value: RadarViewOptions) {
        context.settingsStore.edit { p ->
            p[radarOrder] = value.order.name
            p[radarNewOnly] = value.newOnly
            p[radarUnopened] = value.unopenedOnly
            p[radarNotApplied] = value.notAppliedOnly
            p[radarUnknownDistance] = value.includeUnknownDistance
            val cap = value.maxDistanceKm
            if (cap != null && cap.isFinite() && cap in 0.1..200.0) p[radarMaxDistance] = cap
            else p.remove(radarMaxDistance)
        }
    }

    val config = context.settingsStore.data.map { p ->
        SearchConfig(p[terms] ?: SearchConfig.DEFAULT_TERMS, p[exclude] ?: "", p[city] ?: "tehran",
            p[minimum] ?: 150, p[pages] ?: 2, p[hideSeen] ?: true, p[jalali] ?: true,
            p[jobVision] ?: true, p[iranTalent] ?: true, p[jobinja] ?: true,
            p[salaryPreferred] ?: 150, p[salaryHigh] ?: 200, p[companySmall] ?: 10, p[companyMedium] ?: 50, p[quera] ?: false)
    }
    suspend fun save(c: SearchConfig) {
        context.settingsStore.edit { p ->
            p[terms] = c.terms; p[exclude] = c.exclude; p[city] = c.city
            p[minimum] = c.minimum; p[pages] = c.pages; p[hideSeen] = c.hideSeen
            p[jalali] = c.jalali; p[jobVision] = c.jobVisionEnabled; p[iranTalent] = c.iranTalentEnabled; p[jobinja] = c.jobinjaEnabled
            p[salaryPreferred] = c.salaryPreferred; p[salaryHigh] = c.salaryHigh
            p[companySmall] = c.companySmall; p[companyMedium] = c.companyMedium; p[quera] = c.queraEnabled
        }
    }
}
