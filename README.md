# Offline Health Tracker

Native Android wellness tracker built with Kotlin, Jetpack Compose and Room.

## Features
- Offline local storage using Room; no account or cloud service.
- Daily step count from the phone's hardware step-counter sensor.
- Foreground step tracking with an ongoing notification.
- Estimated distance and calories (approximate values).
- Manual logs for blood pressure, heart rate, SpO2, weight and temperature.
- Lifestyle logs for water, sleep and exercise.
- Recent activity history.

## Android project
- Namespace / application ID: `com.prhealth.tracker`
- Sensor service package: `com.prhealth.tracker.sensors`
- Minimum Android: 8.0 (API 26)
- Compile SDK: 36; target SDK: 35
- JDK 17, Gradle 8.11.1

## Build the APK
Every push to `main` runs the Android APK workflow. You can also open **Actions → Android APK → Run workflow**. When it succeeds, open the run summary and download the `Offline-Health-Tracker-debug` artifact. Extract the ZIP to get `app-debug.apk`.

## Step tracking
Tap **Start tracking** and grant Activity Recognition permission. Keep the ongoing notification enabled. Step tracking requires a compatible hardware step-counter sensor. Background execution depends on Android and Samsung battery settings; if tracking pauses, set battery usage for this app to **Unrestricted**.

## Health-data limitations
Blood pressure, heart rate, oxygen saturation, temperature, sleep and water are manually entered. A phone alone cannot reliably measure these values. Distance and calorie figures are estimates, not medical measurements. This app is a personal wellness tracker, not a medical device.

## Privacy
No INTERNET permission is declared. Records remain in the app's local database. Clearing app storage or uninstalling deletes local records.
