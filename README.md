# Jobber | جابر

Android job radar and application tracker, v0.1.0. Kotlin / Compose / Room / DataStore / OkHttp. No account or intermediary server. Android 8+.

## Test build
Open the project in Android Studio with JDK 17 and Android SDK 35, or run:
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
On Windows: `gradlew.bat :app:assembleDebug`.
APK: `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds and uploads the debug APK.

## First device test
1. Open Radar, tap search. Check Info/diagnostics for per-keyword fetched count, total and errors.
2. Edit keywords (e.g. CTO), salary threshold and pages in settings. Unknown pay is retained.
3. Save a job, open original URL, share, mark reviewed and check persisted bookmarks after restart.
4. Register application manually, change status, write notes and verify timeline after restart.
5. Turn off internet: existing bookmarks/applications must remain available, errors must not be reported as zero market opportunities.
6. Share a job link from the browser into Jobber and enter its title/company.

## Known limitations
Only JobVision is implemented; the upstream endpoint and data schema are unofficial, informed by public documentation/code at https://github.com/sepehr071/jobvision-mcp (independent Kotlin implementation). Live access from Android is not yet verified. Search is bounded by the selected pages, title-matched, and uses a Tehran slug; other sources, automatic expiry refresh, cross-source dedupe, advanced scoring, profiles, English UI, Jalali calendar, backup and notifications are planned. Cached listings are not proof of current validity. No personal job data is seeded or committed. Debug builds may use different signing keys across CI runs; use a stable local debug key for updates that must preserve data.

## v0.2.0
Tap a job card for a dedicated details screen. JobVision and experimental IranTalent detail/search adapters use direct HTTPS. Sources are selectable in settings. Jalali default, optional Gregorian; timestamp storage is unchanged. Backdate the initial application with quick presets or manual date/time. Automatic CI on push is disabled; build locally. IranTalent and detail endpoints require on-device validation. No database schema change or new dependencies.
