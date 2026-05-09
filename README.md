# SMS & Call Log Sync

An Android application built with Jetpack Compose and Material 3 that synchronizes your local SMS messages and Call Logs to your Google Calendar. This helps you maintain a searchable history of your communications alongside your schedule.

## Features

- **Unified View:** Browse your SMS messages and Call Logs within the app.
- **Selective Sync:** Manually sync specific SMS or Call Log entries to Google Calendar.
- **Range Sync:** Sync all communications within a selected date range.
- **Privacy Focused:** Includes a prominent disclosure and only uploads data to Google Calendar when explicitly requested.
- **Background Sync (Coming Soon):** Periodic background synchronization using WorkManager.

## Prerequisites

To build and run this project, you will need:
- Android Studio Ladybug (or newer)
- A Google Cloud Console project
- A physical Android device or emulator with Google Play Services

## Setup Instructions

To configure this project for a new user or developer, follow these step-by-step instructions.

### 1. Google Cloud Console Configuration

1.  **Create a Project**: Go to the [Google Cloud Console](https://console.cloud.google.com/), click "New Project", and name it (e.g., `AI-SMS-Sync`).
2.  **Enable APIs**: Search for **"Google Calendar API"** in the Library and click **Enable**.
3.  **OAuth Consent Screen**:
    - Select **External**.
    - Fill in app details (App name, support email).
    - **Scopes**: Add the `https://www.googleapis.com/auth/calendar.events` scope.
    - **Test Users**: If your app is in "Testing" status, you **must** add your email address as a test user to allow login.

### 2. Create OAuth Credentials

You need two separate Client IDs to handle the authentication flow correctly.

1.  **Android Client ID**:
    - Go to **Credentials > Create Credentials > OAuth client ID**.
    - Application type: **Android**.
    - **Package Name**: `com.example.ai_dev`.
    - **SHA-1 Fingerprint**: 
        - In Android Studio, open the **Gradle** tab (right side).
        - Navigate to `app > Tasks > android > signingReport` and run it.
        - Copy the `SHA1` from the **Run** window and paste it into the Google Cloud Console.
2.  **Web Client ID** (Required for the backend exchange):
    - Go to **Credentials > Create Credentials > OAuth client ID**.
    - Application type: **Web application**.
    - Name it (e.g., `AI Dev Web Client`).
    - Copy the generated **Client ID** (e.g., `123456789-abc...apps.googleusercontent.com`).

### 3. Project Configuration

1.  **Local Properties**:
    - Open `local.properties` in the root directory of the project.
    - Add your Web Client ID from the previous step:
      ```properties
      WEB_CLIENT_ID=your_web_client_id_here.apps.googleusercontent.com
      ```
2.  **Gradle Sync**:
    - Click **"Sync Project with Gradle Files"** in Android Studio to inject the ID into the build configuration.

### 4. Permissions Setup

The app requires access to sensitive data to function. You can grant these manually on the device or via ADB:

```bash
adb shell pm grant com.example.ai_dev android.permission.READ_SMS
adb shell pm grant com.example.ai_dev android.permission.READ_CALL_LOG
```

## Security & Privacy

- **Principle of Least Privilege:** The app only requests the `calendar.events` scope, allowing it to manage events but not your entire calendar settings.
- **Local Processing:** Data is read from local providers and only sent to Google APIs via the official `google-api-services-calendar` library.
- **No Third-Party Sharing:** Your communication data is never shared with any servers other than Google's Calendar API.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose (Material 3)
- **Background Tasks:** WorkManager
- **Networking/API:** Google API Client Library for Java
- **Authentication:** Google Sign-In for Android
- **Architecture:** MVVM (State managed via `MutableState`)
