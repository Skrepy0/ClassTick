<div align="center">

<img src="assets/images/icon.png" alt="ClassTick app icon" width="112" height="112">

# ClassTick

A native Android timetable app for organizing classes, customizing your schedule, and receiving reminders before class.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat&logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Language-Java-3878D8?style=flat)
[![License: GPLv3](https://img.shields.io/badge/License-GPLv3-blue?style=flat)](LICENSE)

[简体中文](docs/README.zh-CN.md) · [Report an issue](https://github.com/Skrepy0/ClassTick/issues)

If you find ClassTick useful, please give it a star ⭐. Thanks for your support!

</div>

Keep a timetable for each term, give a course several meeting times, and reuse daily period settings across timetables. ClassTick stores your schedule on your device and works without an account.

## Get started

Requires Android 8.0 (API 26) or later.

Download the APK from [GitHub Releases](https://github.com/Skrepy0/ClassTick/releases) and install it on your device. If Android prompts you, allow installation from the browser or file manager you use to open the APK.

1. Open **Settings → Timetable → Timetable management** and tap **+** to create a timetable.
2. Set its name and start date, then choose a timetable time preset. The preset defines the total weeks and daily period times.
3. Add courses and configure their weekdays, weeks, and meeting times.
4. Return to the home screen and swipe between weeks.

Existing schedules can also be imported from a ClassTick JSON export.

## Generate a timetable with an agent

The [generate-classtable skill](skills/generate-classtable/) helps an agent turn your course information into a JSON file you can import into ClassTick.

1. Copy the `skills/generate-classtable` folder into your agent's skill directory, keeping its files and subfolders together. The agent must support `SKILL.md` skills.
2. Send the agent your course information as text or an attachment it can read, such as a timetable screenshot or spreadsheet. Ask it to use `generate-classtable`.
3. Answer its questions about missing details, confirm the timetable, and import the generated `.json` file into ClassTick.

The skill asks you to clarify missing or conflicting dates, teaching weeks, and period times before generating the file. Optional details, such as teachers or locations, can be left blank with your confirmation.

You do not need the ClassTick source code or Android development tools. Agents with Python can run the bundled format validator; other agents can check the format rules and provide the full JSON as text for you to save.

## What you can do

- Manage multiple timetables and reusable time presets. Set course colors, categories, teachers, locations, and remarks. Each course can have several meeting arrangements, using period numbers or explicit start and end times.
- Swipe between weeks. Courses outside the displayed week can appear with faded colors and a badge. Overlapping courses share a block; open the details to switch between them, copy course information, or edit a course.
- Choose a preset or custom theme color. Crop a background image and adjust its blur and opacity. Toggle period times, calendar dates, and course categories. Use English, Simplified Chinese, or the system language setting.
- Import and export timetables as JSON, including their courses, meeting weeks, and time preset.
- Set a reminder lead time in hours and minutes. Each course block gets one reminder at its start; the periods within a continuous block do not trigger separate reminders.

Timetable data is stored locally with Room; device preferences use DataStore. There is no account or cloud synchronization service.

## Reminder setup

Enable reminders in the app and grant notification and precise alarm access when requested. Depending on your device, you may also need to allow background activity in system settings.

Reliable background delivery may require **fully allowing background activity**. Clearing the app from recent tasks may prevent reminders. Delivery after a force stop is not supported; this app uses local system alarms rather than a remote push service.

## App updates

Open **Settings → About → Version information** to check for updates, read release notes, and download an available update. You can also toggle automatic update checks there.

Update checks and downloads use GitHub Releases and require a network connection. After downloading, allow ClassTick to install apps if Android requests it, then confirm the update in the system installer. The update APK must use the same signing key as your installed copy. A locally built debug APK may use a different key from a published release.

## Build from source

Open the project in Android Studio with support for the configured Android Gradle Plugin. Use JDK 21 to run Gradle and install Android SDK 36.1 through Android Studio. Java source compatibility is 11. Configure the SDK location locally.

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

Run the same formatting check, unit tests, Android Lint, and debug build as CI:

```powershell
.\gradlew.bat spotlessCheck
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
