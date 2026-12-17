# Changelog

Each release uses its matching `## [version]` section as the GitHub Release body.
Move completed entries from Unreleased into a version section before tagging.

## [Unreleased]

- Release notes are maintained in CHANGELOG.md

## [1.0.2] - 2026-12-17

### ✨ Changelog

- Check for updates using the standalone release metadata instead of the GitHub API.
- Render release notes as native Markdown with headings, lists, emphasis, and links.
- Show signing-key mismatches separately from network failures.
- Avoid downloading an update again when its signing identity is incompatible.

## [1.0.1] - 2026-12-11

### 🐛 Fixes

- Fix update checks and downloads failing when a system proxy is enabled.
- Retry alternative proxy routes and direct connections after proxy transport failures.
- Restart interrupted downloads safely while retaining HTTPS and APK verification.
- Avoid treating access-denied, missing-release, and rate-limit responses as proxy failures.
- Stop retrying when an update operation is cancelled.

## [1.0] - 2026-12-11

### 🚀 New Features

- Manage multiple timetables, courses, class meetings, and reusable time presets.
- View weekly schedules and course details, customize theme colors, and import or export timetable JSON.
- Receive class reminders and store timetable data locally.
- Check for updates, verify APK downloads, and install through Android's system installer.
- View update details in a themed version information sheet.
- Publish signed APKs and update metadata through GitHub Actions.
