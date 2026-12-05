# Course Schedule Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (recommended) or executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Implement the first runnable native foundation for ClassTick's timetable model: Room-backed timetable facts, active-timetable preferences, and a simple daily recycle-bin cleanup worker.

**Architecture:** Keep Java + XML. Room owns timetable, period, course, meeting, and meeting-week facts; DataStore owns device preferences; WorkManager runs one unique daily worker that deletes rows whose `purgeAt` is due. This slice deliberately stops before the timetable-management UI and course editor so each layer remains independently testable.

**Tech Stack:** Android Gradle Plugin 9.2.1, compile/target SDK 36.1/36, min SDK 26, Java 11, AppCompat 1.8.0, AndroidX Room, AndroidX DataStore Preferences, AndroidX WorkManager, JUnit 4.

**Spec:** `docs/course-schedule-data-plan.md`

## Global Constraints

- Use native Android Java/XML; do not reuse Vue code or Vue JSON as a compatibility import.
- A `course` stores one logical course name and may own multiple `course_meeting` rows.
- Each meeting owns its weekday, period/clock range, teacher, location, remarks, and `meeting_week` rows.
- A timetable moved to the recycle bin keeps its children until permanent deletion or scheduled cleanup.
- Recycle-bin cleanup is non-exact and uses one unique daily WorkManager periodic task; do not create one task per timetable or use AlarmManager.
- Preserve unrelated existing worktree edits in `AndroidManifest.xml`, launcher resources, `gradle/wrapper/gradle-wrapper.properties`, and `gradlew.bat`.
- Do not commit changes unless the user explicitly requests a commit.
- The user approved a project-level Maven mirror because Maven Central returns HTTP 403 in the current environment; keep the Aliyun central and Gradle-plugin mirrors before the official repositories so Android Studio builds work without an init script, while retaining the official repositories as fallback.

## Review Focus

- A course with two meetings must persist one course row and two meeting rows; test this in the Room relationship fixture in Task 2.
- A meeting's `PERIODS` and `CLOCK_RANGE` fields must not be mixed, malformed clock ranges must be rejected, and invalid rows must not pass the DAO write boundary; test this in Task 2.
- A timetable moved to the recycle bin must remain restorable until `purgeAt`; test due and not-due cleanup in Task 3.
- Cleanup must remove only due timetables and their child rows in one operation; test an adjacent future timetable in Task 3.
- WorkManager registration must be idempotent and use one unique daily work name; test the scheduling helper in Task 3.

---

### Task 1: Add AndroidX persistence and background-work dependencies

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `app/build.gradle.kts`
- Modify: `settings.gradle.kts`

**Interfaces:**
- Produces the Room, DataStore Preferences, and WorkManager APIs used by later tasks.

- [x] **Step 1: Write the dependency smoke test**

Add `app/src/test/java/com/skrepy/classtick/DependencySmokeTest.java` that imports one public type from Room, DataStore Preferences, and WorkManager and asserts the classes are loadable. The test must compile only after the dependencies are declared.

- [x] **Step 2: Run the focused test and verify the expected dependency failure**

Run: `./gradlew :app:testDebugUnitTest --tests com.skrepy.classtick.DependencySmokeTest`
Expected: FAIL during test compilation because the new AndroidX APIs are not yet on the classpath.

- [x] **Step 3: Add version-catalog entries and app dependencies**

Add version-catalog aliases for Room, DataStore Preferences, and WorkManager. Use the current stable versions verified from their official AndroidX documentation/release metadata before editing. Add `implementation` dependencies and the Room Java annotation processor required by the Java source set. Add the user-approved central and Gradle-plugin mirrors to `settings.gradle.kts` so Android Studio's normal Gradle invocation does not require a separate init script.

- [x] **Step 4: Run the focused test and the existing unit suite**

Run: `./gradlew :app:testDebugUnitTest --tests com.skrepy.classtick.DependencySmokeTest testDebugUnitTest`
Expected: PASS with no compilation errors.

- [x] **Step 5: Review the dependency diff**

Confirm that only the version catalog and app dependency block changed; do not modify the unrelated Gradle wrapper files.

### Task 2: Implement and test the Room timetable model

**Files:**
- Create: `app/src/main/java/com/skrepy/classtick/data/local/TimetableEntity.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/local/PeriodEntity.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/local/CourseEntity.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/local/CourseMeetingEntity.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/local/MeetingWeekEntity.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/local/ScheduleDatabase.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/local/ScheduleDao.java`
- Test: `app/src/test/java/com/skrepy/classtick/data/local/CourseMeetingValidationTest.java`
- Instrumented test: `app/src/androidTest/java/com/skrepy/classtick/data/local/ScheduleDatabaseInstrumentedTest.java`

**Interfaces:**
- `TimetableEntity(long id, String name, String description, String startDate, int totalWeeks, int weekStartDay, String accentColor, String iconKey, boolean archived, Long deletedAt, Long purgeAt, long createdAt, long updatedAt)`
- `PeriodEntity(long id, long timetableId, int number, String label, String startTime, String endTime, String session, boolean enabled)`
- `CourseEntity(long id, long timetableId, String name, String color, Double credit, String category, String defaultTeacher, String defaultLocation, String remarks, long createdAt, long updatedAt, boolean archived)`
- `CourseMeetingEntity(long id, long courseId, int dayOfWeek, String mode, Integer startPeriod, Integer endPeriod, String startTime, String endTime, String teacher, String location, String remarks)`
- `MeetingWeekEntity(long meetingId, int weekNumber)` with composite primary key.
- `ScheduleDao` provides validated insert methods for all five entities, a relation query for one course with its meetings/weeks, and a delete/query pair for due timetables.
- `ScheduleDatabase` exposes `scheduleDao()` and uses foreign-key cascade from timetable to children.

- [x] **Step 1: Write failing model tests**

Add a JVM test for `CourseMeetingEntity` schedule-mode validation and an instrumented Room test for a `概率论` course inserted once with two meetings, independent weeks/locations, and a recycle-bin timetable with future `purgeAt`.

- [x] **Step 2: Run tests and verify they fail for missing model/database code**

Run: `./gradlew :app:testDebugUnitTest --tests com.skrepy.classtick.data.local.CourseMeetingValidationTest`
Expected: FAIL during compilation because the entity does not exist. The instrumented test is compiled with `./gradlew :app:compileDebugAndroidTestJavaWithJavac` until an emulator is available.

- [x] **Step 3: Implement the minimal Room entities, DAO, and database**

Use explicit table names and foreign keys. Store instants as `Long` epoch milliseconds and dates/times as validated strings for the first slice. Keep `course.name` non-unique while requiring its six-digit hex `color`. Validate periods, meeting modes/times, and positive meeting weeks before Room writes. Implement the relation query and a single DAO method that deletes all due timetables inside the database transaction boundary.

- [x] **Step 4: Run focused tests and verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests com.skrepy.classtick.data.local.CourseMeetingValidationTest :app:compileDebugAndroidTestJavaWithJavac`
Expected: PASS, with the JVM validation test green and the instrumented Room fixture compiling.

- [x] **Step 5: Run all local unit tests**

Run: `./gradlew testDebugUnitTest`
Expected: PASS.

### Task 3: Add DataStore preference keys and daily recycle-bin cleanup

**Files:**
- Create: `app/src/main/java/com/skrepy/classtick/data/preferences/SchedulePreferences.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/cleanup/RecycleBinCleanupWorker.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/cleanup/RecycleBinWorkScheduler.java`
- Create: `app/src/test/java/com/skrepy/classtick/data/cleanup/RecycleBinCleanupPolicyTest.java`
- Modify: `app/src/main/java/com/skrepy/classtick/MainActivity.java` to enqueue the idempotent cleanup on app startup.
- Modify: `app/src/main/AndroidManifest.xml` only if WorkManager configuration requires it; otherwise leave it unchanged.

**Interfaces:**
- `SchedulePreferences` defines keys for `activeTimetableId`, `localeMode`, `weekDisplayMode`, `lastViewedWeek`, `showWeekend`, `courseCardDensity`, `themeMode`, and `recycleBinRetentionDays`, with `30` as the planned default retention value.
- `RecycleBinWorkScheduler.enqueueDailyCleanup(Context)` registers one unique periodic work named `recycle_bin_cleanup` with a 24-hour interval and no network constraint.
- `RecycleBinCleanupWorker` queries and removes only rows with `purgeAt <= System.currentTimeMillis()`; the operation is idempotent and returns `Result.success()` after a successful transaction.

- [x] **Step 1: Write failing policy tests**

Test that due rows are selected while future rows are retained, and that repeated cleanup produces no additional deletion. Test that scheduler configuration uses the single stable work name and a 24-hour periodic interval.

- [x] **Step 2: Run tests and verify the expected failure**

Run: `./gradlew :app:testDebugUnitTest --tests com.skrepy.classtick.data.cleanup.RecycleBinCleanupPolicyTest`
Expected: FAIL during compilation because the preferences, worker, and scheduler do not exist.

- [x] **Step 3: Implement preference keys and cleanup worker**

Keep cleanup orchestration in the worker and due-row selection/deletion in the DAO/database layer. Do not create per-timetable work. Use WorkManager's unique periodic work with `ExistingPeriodicWorkPolicy.KEEP` so repeated app startup does not register duplicates.

- [x] **Step 4: Run focused tests and full verification**

Run: `./gradlew :app:testDebugUnitTest testDebugUnitTest lintDebug assembleDebug`
Expected: all commands PASS; the app still builds with the existing Hello World activity.

- [x] **Step 5: Review the complete diff**

Check that the implementation remains limited to dependencies, data model, preferences, cleanup worker, startup scheduling, and tests. Confirm no Vue files or unrelated existing modifications were changed.

## Checkpoint: Foundation Slice

- [x] Room model JVM tests pass; instrumented tests compile (runtime execution requires an attached device).
- [x] Cleanup policy tests pass.
- [x] Full unit tests, lint, and debug assembly pass.
- [x] No unrelated files are modified.
- [x] The next slice can add timetable-management UI without changing the persistence contract.

## Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| AndroidX library versions differ from the remembered API | High | Verify exact versions and APIs against official AndroidX documentation before Task 1 implementation. |
| Local JVM tests cannot instantiate Android Room/WorkManager directly | Medium | Keep pure policy tests separate from Android runtime integration; add instrumented database tests only when the local test runner is configured. |
| Cascade deletion removes too much data | High | Test one due timetable next to one future timetable and keep deletion inside a single Room transaction. |
| WorkManager runs late | Low | The requirement does not need exact deletion time; the worker rechecks `purgeAt` and the UI always hides soft-deleted rows. |

## Open Questions

- The next slice still needs the concrete XML screens and navigation flow for timetable management; this foundation does not decide their final layout.
