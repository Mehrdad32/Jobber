<div align="center">

# Jobber

**Your job search, organized.**

A native Android app for discovering career opportunities, tracking applications and managing follow-ups across Iranian job platforms.

[![Release](https://img.shields.io/github/v/release/Mehrdad32/Jobber?color=238636)](https://github.com/Mehrdad32/Jobber/releases/latest)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&logoColor=white)

[Features](#features) · [Job platforms](#job-platforms) · [Build](#build) · [Releases](https://github.com/Mehrdad32/Jobber/releases)

</div>

## About

Jobber brings job listings, application history, reminders and career-search analytics together in one app. Search across multiple platforms, focus on opportunities that match your preferences and keep track of every application.

Designed for Persian-speaking job seekers, it offers a Persian interface, Jalali and Gregorian calendars, light and dark themes, and local data storage without an account or a dedicated backend.

## Features

| | |
| --- | --- |
| **Job radar** | Search, filter and sort listings by title, salary, source, estimated distance and review status. |
| **Application tracker** | Record applications, recruitment stages, notes and status history. Add opportunities manually or from shared links. |
| **Company management** | Browse companies, bookmark opportunities and maintain a whitelist or blacklist. |
| **Location preferences** | Match Tehran neighborhoods, correct locations and estimate travel distances from a configurable home location. |
| **Reminders** | Schedule interview and follow-up notifications. Check notification permissions and background execution settings. |
| **Dashboard & reports** | Analyze application outcomes, response rates, recruitment stages, trends and company or platform performance. Share a text report. |
| **Job details** | Read descriptions and requirements, open original ads and company websites, translate English text on demand, and share job context with ChatGPT for analysis. |
| **Network diagnostics** | Inspect provider response status, latency, fetch counts and errors. Test listing and detail retrieval independently. |

## Job platforms

| Platform | Website |
| --- | --- |
| JobVision | [jobvision.ir](https://jobvision.ir) |
| Jobinja | [jobinja.ir](https://jobinja.ir) |
| IranTalent | [irantalent.com](https://www.irantalent.com) |
| Quera | [quera.org](https://quera.org) |

Each provider can be enabled in settings. Quera is experimental and applies keyword filtering locally.

## Build

**Requirements:** JDK 17, Android SDK 35, Android 8 (API 26) or later to run the app.

```bash
git clone https://github.com/Mehrdad32/Jobber.git
cd Jobber
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat :app:assembleDebug`.

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Upgrade an existing installation with an APK signed using the same key.

Run unit tests with `./gradlew :app:testDebugUnitTest`. The Android build workflow is manually triggered.

## Technology

- **UI:** Kotlin, Jetpack Compose, Material 3 and Vazirmatn.
- **Storage:** Room, DataStore and private preferences.
- **Networking:** OkHttp and Jsoup.
- **Background reminders:** Android AlarmManager.
- **Translation:** Google ML Kit on-device translation.

## Privacy and limitations

Application history, preferences and reminders are stored on the device. Jobber connects directly to the supported job platforms. Translation may require downloading a language model. Sharing or opening external apps is user-initiated, and Jobber never automatically submits applications.

Provider integrations use undocumented public endpoints and may break if a platform changes its website or access rules. Cached listings may expire. Distance values are neighborhood-based estimates rather than live routes. Notification delivery depends on Android permissions and device restrictions.

## Credits

Tehran reference data includes OpenStreetMap contributions. See [geographic data sources and attribution](app/src/main/assets/geo/SOURCES.md). The Vazirmatn font is distributed under the SIL Open Font License.

Translation is powered by Google and may be inaccurate. For the full translation disclaimer and historical provider reference notes, see the [development history](docs/CHANGELOG.md).

## Releases

- [Latest release](https://github.com/Mehrdad32/Jobber/releases/latest)
- [v1.0.0 release notes](docs/releases/v1.0.0.md)
- [Development history](docs/CHANGELOG.md)

Developed by [Mehrdad32](https://github.com/Mehrdad32).
