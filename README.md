# Jobber

Android job radar and application tracker, v1.0.0. Kotlin / Compose / Room / DataStore / OkHttp. No account or intermediary server. Android 8+.

## Local build
JDK 17, Android SDK 35. Myket Maven mirror is preferred. Windows:
```powershell
git pull
.\gradlew.bat :app:assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`. Unit tests: `./gradlew :app:testDebugUnitTest`. CI is manual-dispatch only; no automatic build on push.

## v0.2.0 acceptance
- Tap a card to view a dedicated detail screen, with online description and requirements when supported; stored summary remains available if details fail.
- Register an application with today/yesterday/three-days-ago presets or a custom date and time. Subsequent status events use current time. Future dates rejected.
- Persian calendar by default, configurable Gregorian. Timestamp storage remains unchanged. Recognized absolute upstream dates are converted; unknown or relative provider formats remain as supplied.
- Direct JobVision and experimental IranTalent search/detail adapters, selectable sources and source-specific diagnostics. Unknown pay is retained.
- Bookmarks, reviewed flags, share, manual entry and status history remain local. Verify existing data survives an in-place upgrade signed with the same debug key.

## Limits
JobVision listing was verified on the user's Android device in v0.1.0; new endpoints and IranTalent require device validation. The endpoints are undocumented; implementations use public protocol observations from https://github.com/sepehr071/jobvision-mcp and https://github.com/sepehr071/iran-jobs-mcp. Jobinja and Quera are also available. Quera uses local keyword filtering. Search is bounded by the chosen number of pages, matched against titles, and deduplicated by source/id, not across sources. Cached summaries are not proof of current validity; detailed responses are not stored persistently. No new dependencies or database schema changes. No personal data is seeded or committed. No automatic application submission.

## v0.3.0 UI polish
Unified full Material 3 color scheme, local Vazirmatn font (OFL), compact dashboard, clickable counters, clearer navigation and cards, dedicated detail layout, consistent status chips and timeline. No API/filter or database schema changes. Company initials are placeholders, not actual logos. Manual entry remains accessible in the top bar. No automatic CI or new dependency. Build/test on device.

## v0.3.1
Retain per-tab list scroll state when opening and closing job details. Radar summary is collapsed by default, with a persistent refresh/cancel button and status. Display Persian digits in UI and editable numeric/date fields while retaining raw data/URLs; use content-based paragraph direction in Persian and English text. No new dependency, database or API changes. CI remains manual-only. Build and verify on device.

## v0.4.0
Experimental Jobinja adapter reads public server-rendered HTML directly over HTTPS using Jsoup, with per-source diagnostics and a settings toggle. Salary is unknown on list cards when hidden by the source; detail screen displays advertised salary as provided. Manual English-to-Persian on-device translation uses Google Translate models through ML Kit (https://developers.google.com/ml-kit/language/translation and https://cloud.google.com/translate). First use may download a model, including over mobile data; local bounded translation cache and original-text toggle; sharing original text is a fallback. No automatic translation or model management UI yet. Machine translation may be inaccurate; original ad is authoritative. THIS SERVICE MAY CONTAIN TRANSLATIONS POWERED BY GOOGLE. GOOGLE DISCLAIMS ALL WARRANTIES RELATED TO THE TRANSLATIONS, EXPRESS OR IMPLIED, INCLUDING ANY WARRANTIES OF ACCURACY, RELIABILITY, AND ANY IMPLIED WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. Verify applicable Google branding assets before public release. No CI on push, no database changes. New dependencies and endpoints require local validation. Quera remains pending.

## v0.4.1
Compact job cards and details, display-only source filter, inline translation and ChatGPT handoff. User-triggered handoff copies original ad context and prompt to clipboard, attempts Android ACTION_SEND targeted to the official ChatGPT package, then app launch or web fallback. The destination app controls new-chat creation and sending; Jobber does not auto-submit. Adds workType to jobs with non-destructive Room migration 1→2. Old entries show unknown until refreshed. No new dependencies or automatic build. Verify migration on installed v0.4.0.

## v0.5.0 — Offline GeoLite
140 approximate Tehran neighborhood/landmark reference points bundled in the APK (see app/src/main/assets/geo/SOURCES.md, attribution © OpenStreetMap contributors). Select a home neighborhood or enter WGS84 coordinates locally. Tap an ad location to map an unknown Tehran region to a known reference point or a custom point; overrides apply across sources to the exact normalized region label, or to the individual job when no usable Tehran region is provided. Edit/delete mappings in Geo settings. Estimates are Haversine distance × configurable factor (default 1.3), one-way, not actual motorcycle routing. Default colors green ≤5 km, yellow ≤12 km, orange >12 km, configurable. Unresolved locations have no invented distance. Persist home, custom points, and mappings in private preferences; cache resolution by normalized region in memory, invalidating on home or mapping change. No network request, new dependencies, or Room changes. OSM attribution in Geo settings. Coverage and route approximation require device/user validation. Automatic CI stays disabled.

## v0.5.1
Compact job list hides salary and contract; outlined source chips, icon-only navigation, robot analysis icon. Details omit undisclosed salary/deadline and login placeholders; key/value hierarchy; persisted configurable salary and employee count bands. Salary green only if disclosed minimum meets upper threshold (default 200 million toman); lower threshold default 150, known maximum below it orange. Company defaults <10 red, 10–50 orange, >50 green; ambiguous ranges neutral. GeoLite v2: 167 reference points and 35 curated aliases; original IDs and personal mappings preserved. No routing graph or API calls. No new dependency or Room migration. Build locally.

## v0.5.2
Jobinja parser tolerates individual unreadable cards and reports partial results, cleans login hints, normalizes city labels, supports allowed www redirects and response charset; diagnostics distinguish empty results from unrecognized HTML. No access-control bypass; HTTP 403/429 still stops that source. City-only Jobinja ads can be mapped to a location per ad or, by explicit opt-in, per company slug for Tehran ads missing a region. Explicit ad mapping wins. Selected location appears in cards. Search moved to top bar with dialog and overflow menu. No new dependencies, database changes or automatic build. Live Jobinja connectivity still needs device validation.

## v0.5.3
Correct the Almahdi neighborhood reference using OSM node 5637867282; saved home references resolve by stable ID on load, preserving custom coordinates. Add per-keyword matched/rejection diagnostics and shareable scan report; filtering semantics unchanged. Jobinja zero results are not diagnosed as a network or parser fix without device evidence. No new dependency or migration; CI manual.

## v0.5.4
Hide the determine-neighborhood hint on list cards without a supplied neighborhood; mapping remains available in details and by tapping location. Persist per-source radar visibility independently of ViewModel lifetime. Complete scans replace only that source's visible keys, including genuine zero-result scans; incomplete/failed scans retain previously visible cached rows and merge new results. Initial legacy cache remains visible until a complete scan of its source. Cache provenance is labeled; stored applications and bookmarks unaffected. No new dependency or Room migration, manual CI only. Actual Jobinja response and UI behavior still need on-device verification.

## v0.5.5
Track first discovery, pending-new indicator, explicit detail opens and external listing clicks locally. Newly inserted scan results receive a New chip until opened, clicked or manually reviewed; refreshing existing IDs never re-arms the badge. Previously stored ads are not retroactively marked new, and unknown historical interactions are not fabricated. Opening details does not change the separate reviewed flag. Interaction counters start at zero on non-destructive Room migration 2→3; counts are user actions, not website analytics or viewport impressions. Move scan status and cache provenance into the expandable radar panel. No new dependencies or automatic build. No personal data is included in source or tests.

## v0.5.6
Use a neutral, reusable AI job-analysis prompt and generic accessibility and clipboard labels. No changes to AI handoff behavior, database schema or dependencies. Manual CI only.

## v0.6.0
Add persisted local radar view options: default order, nearest estimated distance, new-first, latest discovery, highest disclosed salary (maximum or minimum fallback); filters for new, unopened/unreviewed, no recorded application, maximum estimated distance and optional inclusion of unknown distances. Unknown distances sort last, distance limit is suspended if home is not configured. Source counts reflect display filters, provider queries are unchanged. Hide the explicit correction label for missing neighborhood in details; location tap still permits manual mapping. No new dependencies, Room migration or automatic build. Tests use synthetic records.

## v0.7.0
Add experimental Quera Magnet public-page adapter, independently enabled in settings (off by default). Direct HTTPS to Quera, discover current Next.js build ID, retry once after stale data-route 404, parse job list and details, preserve unknown neighborhood/salary, report malformed responses. Endpoint and response structure references: https://github.com/sepehr071/quera-mcp (protocol observations only; independent Kotlin implementation, no bundled MCP code). Tehran filter value 118 from public filter metadata. No extra dependency or migration. Known location tap no longer opens mapping; long press edits, unresolved location tap maps. Add icons to all main overflow entries. Tests use synthetic data; live connectivity not verified. Manual CI only.

## v0.7.1
Correct three verified geographic reference-data errors, retain stable IDs and existing local mappings. A preliminary reference audit is not full validation; remaining ambiguous names require independent verification. No dependencies or database migration. Manual CI only.

## v0.7.2
Add Amir Abad, Saeei and Tavanir reference points, retain the existing Haft Tir point and extend aliases, and use the named Abbas Abad neighborhood reference rather than the intersection proxy. Company website fields open external HTTP(S) links; invalid or missing values remain plain text. Preserve existing commute factor and user mappings. Estimated distances are not road routing. Add unit-test cases for website validation and new aliases. No new dependencies or database migrations. Manual CI only.

## v0.7.3
Add a dedicated network diagnostics dialog with source selection, manual unfiltered first-page Tehran probe and first-result detail probe using the existing provider implementations, bounded process-local HTTP traces, status, response MIME type, time to response headers, safe error categories, scan counts, share and clear. No query values, headers, body, credentials or job content are recorded. Public endpoint paths and query key names remain visible. Probes do not write radar results or change settings. Normal requests are traced too. No new dependencies, migrations or automatic CI. Device validation pending.

## v0.7.4
Quera now uses the provider capability for city-wide fetching with local keyword filtering. The other providers retain per-keyword server search. Local mode counts unique job IDs and marks repeated or truncated pagination incomplete; existing cache semantics are preserved. Network diagnostics reports search mode and local rejection counts. User-device diagnostics confirmed Quera list/detail HTTP 200 and parsing, but all keyword-specific searches returned zero. Whether any of the unfiltered jobs actually match the configured terms is not yet established. The configured page limit still applies. No dependencies or migration; manual CI only.

## v0.8.0
Add local persisted company whitelist/blacklist, optional whitelist-only radar mode, management dialog, manual rule entry, and rule actions in company bank and job details. Match exact normalized names across sources; no fuzzy identity merging or automatic alias guessing. Blacklisted companies are hidden only from radar, never deleted from cached jobs, applications, or bookmarks. Whitelist does not override existing job filters or selected sort order. Fix diagnostic layout using a full-screen dialog, horizontally scrollable fixed source controls and independent lazy log list. No new dependencies, database migration or automatic CI. Device validation pending.

## v0.9.0
Add offline per-job reminders (one active reminder per job), follow-up/interview/other kinds, local date/time and notes, quick presets, centralized reminder hub, edit/remove/mark done, notification permission and settings flow. Private preferences preserve reminders across process death, with one inexact AlarmManager alarm and boot/package/time-change rescheduling. Notifications open the associated job/reminder hub. Delivery is approximate, not guaranteed under force-stop, disabled notifications or OEM battery restrictions. Delivered reminders remain until explicitly completed. No automatic application stage changes, server, dependencies or Room migration. Unit tests cover due selection; device validation pending. v0.8.0 blacklist tested on device; whitelist remains pending.

## v0.9.1
Reminder health screen shows Android notification/channel status, exact-alarm capability, battery exemption, standard background restriction and power-save status. OEM-specific guidance is advisory (not detectable auto-start status). Exact alarms use user-granted SCHEDULE_EXACT_ALARM on Android 12+ with SecurityException fallback to inexact scheduling. Standard settings intents; no direct battery exemption request. Persistent latest scheduling/delivery telemetry, independent two-minute test alarm and shareable health report without job details. Foreground catch-up is labelled separately from alarm receiver delivery; boot/package/time/permission-grant restore. Test results are distinct from real reminders. OEM restrictions, force stop and idle quotas can still delay/prevent alarms. No new dependencies or Room migration, manual CI only. Device tests pending.

## v0.10.0
Add offline full-screen job-search dashboard and shareable aggregate text report. Cohorts filter by local calendar date of the first recorded application (7/30/90 days or all) and source. Historical recorded response/interview/offer/acceptance milestones count distinct application keys, separately from current stages; no unrecorded interview is inferred. Response latency uses only recorded APPLIED baseline and subsequent recorded response event, shows sample size, mean and median. Includes current stage distribution, application trend, source and normalized company comparisons, lifetime/current radar interactions and reminder counts independent of date cohort. No cross-provider identity deduplication, no private notes in report, no new dependencies or Room migration, manual CI only. v0.9.1 background locked-screen notification confirmed by user on one device; other manufacturers and whitelist remain unverified. Device/build validation pending.

## v0.10.1
Reports now has its own bottom navigation tab between Radar and Applications. Use the chart icon to open it and the top bar to share the filtered report. The duplicate shortcuts in Radar, Applications and the overflow menu have been removed. Switching tabs preserves the reporting period, source, section and scroll position. Exported text includes company names and aggregate counts, excluding private notes.

## v1.0.0-rc1
The launcher, app bar, reminders and reports use Jobber. Expand the radar panel for the current result count, active view filter and hidden-company details. The source chips remain accessible when collapsed.

### Device regression checklist
- [ ] Upgrade using the existing signing key. Confirm the launcher and header show Jobber and saved jobs, applications, rules and reminders survive.
- [ ] Collapse the radar panel. Check that the source chips follow the refresh panel with no separate heading or company summary. Expand it and verify counts after switching source and searching. Open both filter controls.
- [ ] Check blacklist and whitelist-only filtering with known companies, then restore the original settings.
- [ ] Scan enabled providers, open a listing and its company website, and check saved jobs and application history.
- [ ] Switch away from Reports and back. Verify the period, source, section and scroll position persist. Check the shared text.
- [ ] Run the two-minute notification test with the screen locked. Check a real reminder opens the right listing.

## v1.0.0
First stable version for everyday use. Includes the independent reports tab, compact expandable radar summary, Jobber branding, in-process Kotlin compilation and updated directional icons. The maintainer confirmed the previous release candidate builds without errors. See [release notes](docs/releases/v1.0.0.md) for highlights and known limits. The release includes source; build with the same signing key as the installed app when upgrading. Continue device regression checks during normal use.
