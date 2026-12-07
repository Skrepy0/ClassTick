<div align="center">

<img src="assets/images/icon.png" alt="ClassTick app icon" width="112" height="112">

# ClassTick

A native Android timetable app for organizing classes, customizing your schedule, and receiving reminders before class.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat&logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Language-Java-3878D8?style=flat)
[![License: GPLv3](https://img.shields.io/badge/License-GPLv3-blue?style=flat)](LICENSE)

[简体中文](docs/README.zh-CN.md) · [Report an issue](https://github.com/Skrepy0/ClassTick/issues)

</div>

ClassTick separates courses from their meeting arrangements and reusable time presets. Keep several timetables, give each course multiple meeting times, and adjust your daily periods without re-entering your courses.

## Get started

Requires Android 8.0 (API 26) or later.

Build the app using the instructions below, then install `app/build/outputs/apk/debug/app-debug.apk` on your device.

1. Open **Settings → Timetable → Timetable management** and tap **+** to create a timetable.
2. Set its name and start date, then choose a timetable time preset. The preset defines the total weeks and daily period times.
3. Add courses and configure their weekdays, weeks, and meeting times.
4. Return to the home screen and swipe between weeks.

Existing schedules can also be imported from a ClassTick JSON export.

## Your schedule, your way

- **Timetables and courses.** Manage multiple timetables, course colors, categories, teachers, locations, and remarks. Each course can have multiple meeting arrangements, using period numbers or explicit start and end times.
- **A readable weekly view.** Show courses outside the displayed week with faded colors and a badge. Overlapping courses share a block with a course selector in the details view. Copy course information or jump directly to editing.
- **Appearance controls.** Choose a preset or custom theme color, add a background image with cropping, blur, and opacity controls, and toggle period times, calendar dates, and course categories. English and Simplified Chinese are supported.
- **Portable data.** Import and export timetables as JSON, including their courses, meeting weeks, and time preset.
- **Before-class reminders.** Set a custom lead time in hours and minutes. Reminders target the start of each course block, rather than each period within it.

Timetable data is stored locally with Room; device preferences use DataStore. There is no account or cloud synchronization service.

## Reminder setup

Enable reminders in the app and grant notification and precise alarm access when requested. Depending on your device, you may also need to allow background activity in system settings.

On the tested OnePlus device, reliable background delivery requires **fully allowing background activity**. Clearing the app from recent tasks may prevent reminders. Delivery after a force stop is not supported; this app uses local system alarms rather than a remote push service.

## Build from source

Open the project in Android Studio with support for the configured Android Gradle Plugin. The project uses a **JDK 21 Gradle daemon**, **Android SDK 36.1**, and Java 11 source compatibility. Install the required SDK through Android Studio and configure its location locally.

```powershell
git clone https://github.com/Skrepy0/ClassTick.git
cd ClassTick
.\gradlew.bat :app:assembleDebug
```

On Linux or macOS, use `./gradlew` instead of `.\gradlew.bat`.

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Development

The app uses Java and XML views, AndroidX, Material Components, Room, and DataStore.

Run unit tests, Android Lint, and a debug build:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:assembleDebug
```

With a device or emulator connected, run instrumentation tests:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

For JSON integration, start with a file exported by the app. The current exporter writes `schemaVersion: 2`, bundling one timetable with its preset and courses. Arbitrary JSON from other timetable applications requires conversion.

Bug reports should include reproduction steps, Android version, device model, and relevant logs. Remove personal course information before attaching logs or exported files.

## Author and license

Created by [Skrepy2233](https://github.com/Skrepy0).

Copyright © 2026 Skrepy2233.

ClassTick is licensed under the [GNU General Public License v3.0](LICENSE).
