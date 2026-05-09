# GEMINI Context: SMS & Call Log Sync

This project is an Android application designed to synchronize local SMS messages and Call Logs to Google Calendar, providing a searchable and unified history of communications.

## Project Overview

- **Core Purpose:** Bridge the gap between local communication logs (SMS, Calls) and Google Calendar.
- **Primary Tech Stack:**
  - **Language:** Kotlin
  - **UI Framework:** Jetpack Compose (Material 3)
  - **Asynchronous Work:** Coroutines & WorkManager
  - **API Integration:** Google Calendar API (via `google-api-services-calendar`)
  - **Authentication:** Google Sign-In for Android
- **Architecture:** MVVM-style state management using Compose primitives (`MutableState`, `LaunchedEffect`).

## Key Features

1.  **Unified Communications Viewer:** Tabs for viewing local SMS and Call Log entries with filtering (Received, Sent, Incoming, etc.).
2.  **Granular Sync:** Capability to sync individual items or specific date ranges to a Google Calendar.
3.  **Duplication Prevention:** Uses Google Calendar **Private Extended Properties** (`local_id`) to prevent redundant sync entries.
4.  **Calendar Integration:** View and manage synced events directly within the app.
5.  **Privacy & Permissions:** Prominent disclosure for sensitive permissions (`READ_SMS`, `READ_CALL_LOG`, `READ_CONTACTS`, `READ_CALENDAR`, `WRITE_CALENDAR`).

## Build and Development Commands

### Compilation and Packaging
- **Assemble Debug APK:** `./gradlew assembleDebug`
- **Assemble Release APK:** `./gradlew assembleRelease`
- **Clean Project:** `./gradlew clean`

### Testing
- **Unit Tests:** `./gradlew test` (Located in `app/src/test/`)
- **Instrumented Tests:** `./gradlew connectedAndroidTest` (Located in `app/src/androidTest/`)
- **Linting:** `./gradlew lint`

### Debugging & Setup
- **Signing Report:** `./gradlew signingReport` (Used to get SHA-1 for Google Cloud Console setup).
- **Grant Permissions via ADB:**
  `ash
  adb shell pm grant com.example.ai_dev android.permission.READ_SMS
  adb shell pm grant com.example.ai_dev android.permission.READ_CALL_LOG
  `

## Development Conventions

- **State Management:** Use Compose `remember` and `mutableStateOf`/`mutableStateListOf` for UI state. 
- **Side Effects:** Prefer `LaunchedEffect` for side effects like fetching local data or observing state changes.
- **Coroutines:** Use `withContext(Dispatchers.IO)` for ContentResolver queries and API calls.
- **Sync Strategy:** Always use **Private Extended Properties** (`local_id`) when creating calendar events to ensure one-to-one mapping with local logs.
- **Configuration:** Sensitive keys like `WEB_CLIENT_ID` MUST be managed via `local.properties` and are injected into `BuildConfig` at build time.

## Critical Source Files

- `app/src/main/java/com/example/ai_dev/MainActivity.kt`: Main UI entry point, permission handling, and business logic for reading providers and calling Google APIs.
- `app/src/main/java/com/example/ai_dev/Models.kt`: Data models representing `SmsMessage`, `CallLogEntry`, and `CalendarEvent`.
- `app/build.gradle.kts`: Application-level build configuration, dependency management, and property injection.
- `TESTING_GUIDE.md`: Detailed manual testing procedures and troubleshooting.