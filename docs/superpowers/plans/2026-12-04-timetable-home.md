# Native Timetable Home Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (recommended) or executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Replace the Hello World placeholder with a native Java/XML timetable home that loads the usable active timetable, shows the selected week in a compact seven-day period grid with color-coded course blocks, supports bounded week navigation, and presents explicit empty/error states.

**Architecture:** Keep the existing single `MainActivity`, but move Room/DataStore access into a `TimetableHomeRepository` and page state into a `TimetableHomeViewModel`. The repository maps Room entities into a small `ScheduleEntry` display model; the Activity observes a `TimetableHomeUiState` and renders stable XML containers. No navigation framework or new large UI dependency is introduced in this slice.

**Tech Stack:** Java 11, AppCompat, Material 3 theme, XML layouts, Room `2.8.5`, DataStore Preferences `1.3.0`, Lifecycle ViewModel/LiveData `2.6.2`, existing JUnit/AndroidX test stack.

**Spec:** `docs/superpowers/specs/2026-12-04-timetable-home-design.md`

## Global Constraints

- Use Java and XML; do not migrate to Kotlin or Compose.
- Use the existing Room/DataStore dependencies and existing `ScheduleDao`/`SchedulePreferences` contracts.
- Keep the implementation in the current single-Activity structure for this slice.
- Do not add a navigation framework or a large UI dependency for this slice.
- Do not change unrelated pre-existing worktree files.
- Week numbers are one-based and bounded by `TimetableEntity.totalWeeks`.
- A course may have multiple meetings; do not duplicate the logical course because meetings differ.
- Missing, deleted, or archived `activeTimetableId` falls back to the first non-deleted, non-archived timetable and rewrites the preference; `NoActiveTimetable` is only used when none exists.
- If `lastViewedWeek` is absent, derive the local current week from `timetable.startDate` and clamp it to `1..totalWeeks`; do not persist week changes in this slice.
- `PERIODS` entries display period number/label and matching period clock range when available; `CLOCK_RANGE` entries display the meeting clock range.
- Room and DataStore work must not run on the main thread.

## Review Focus

- Invalid/archived/deleted active timetable IDs must fall back deterministically; test repository fallback and preference rewrite.
- Missing `lastViewedWeek` and dates before/after the timetable range must produce a clamped initial week; test week initialization boundaries.
- A course with multiple meetings must remain one logical course while appearing in multiple day placements; test selected-week filtering and identity.
- `PERIODS` meetings must include both period labels and clock times without crashing when a period definition is missing; test the mapper’s fallback text.
- Empty, no-active, and repository-error states must render without stale course rows; test state transitions and the Activity layout’s required IDs.

---

### Task 1: Add home queries and display-model mapping

**Files:**
- Modify: `app/src/main/java/com/skrepy/classtick/data/local/ScheduleDao.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/home/ScheduleEntry.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/home/TimetableHomeSnapshot.java`
- Create: `app/src/main/java/com/skrepy/classtick/data/home/TimetableHomeRepository.java`
- Test: `app/src/androidTest/java/com/skrepy/classtick/data/home/TimetableHomeRepositoryInstrumentedTest.java`

**Interfaces:**
- Consumes: `ScheduleDao`, `TimetableEntity`, `PeriodEntity`, `CourseEntity`, `CourseMeetingEntity`, `MeetingWeekEntity`.
- Produces: `ScheduleDao.findTimetableById(long): TimetableEntity`, `ScheduleDao.findFirstAvailableTimetable(): TimetableEntity`, `ScheduleDao.findCoursesWithMeetingsForTimetable(long): List<ScheduleDao.CourseWithMeetings>`, `ScheduleDao.findPeriodsForTimetable(long): List<PeriodEntity>`; `TimetableHomeRepository.load(@Nullable Long preferredTimetableId, int requestedWeek): TimetableHomeSnapshot`.
- `ScheduleEntry` contains `courseId`, `courseName`, `color`, nullable teacher/location/remarks, `weekNumber`, `dayOfWeek`, `timeMode`, nullable `startPeriod/endPeriod/startTime/endTime`, and display-ready period label/time fields.
- `TimetableHomeSnapshot` contains the selected `TimetableEntity`, resolved week, and immutable `List<ScheduleEntry>`; it also records whether the preferred ID was replaced so the caller can rewrite it.

- [x] **Step 1: Write the failing instrumented repository test**

Insert a timetable, periods 1–4, one `概率论` course, Tuesday meeting for weeks 1–2, and Friday meeting for weeks 2–3. Assert that loading week 2 returns one logical course ID with two entries (Tuesday and Friday), loading week 1 returns only Tuesday, `PERIODS` entries include `第1–2节` plus the matching clock range, and an archived/deleted preferred ID resolves to the first usable timetable.

- [x] **Step 2: Run the test to verify it fails**

Run: `gradlew.bat --offline :app:connectedDebugAndroidTest --tests com.skrepy.classtick.data.home.TimetableHomeRepositoryInstrumentedTest` when a device is available; otherwise run `gradlew.bat :app:compileDebugAndroidTestJavaWithJavac` and confirm the missing query/model symbols fail before implementation.

- [x] **Step 3: Implement the DAO queries and repository mapping**

Add the exact DAO queries above. Use a Room transaction for the course/meeting/week relation and a separate period query. In `TimetableHomeRepository`, resolve a preferred timetable only from non-deleted, non-archived records, clamp the requested week, filter `MeetingWeekEntity.weekNumber`, and map each matching meeting to a `ScheduleEntry` without deduplicating course IDs. Keep the repository synchronous only on its caller-provided background executor; no UI call may invoke it on the main thread.

- [x] **Step 4: Run focused verification**

Run: `gradlew.bat spotlessApply spotlessCheck :app:testDebugUnitTest :app:compileDebugAndroidTestJavaWithJavac :app:lintDebug`
Expected: BUILD SUCCESSFUL and the new test compiles; connected runtime executes when a device is attached.

---

### Task 2: Add preference access and home ViewModel state

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `app/build.gradle.kts`
- Create: `app/src/main/java/com/skrepy/classtick/data/preferences/SchedulePreferencesStore.java`
- Create: `app/src/main/java/com/skrepy/classtick/ui/home/TimetableHomeUiState.java`
- Create: `app/src/main/java/com/skrepy/classtick/ui/home/TimetableHomeViewModel.java`
- Test: `app/src/test/java/com/skrepy/classtick/ui/home/TimetableHomeViewModelTest.java`

**Interfaces:**
- Consumes: `SchedulePreferences.ACTIVE_TIMETABLE_ID`, `SchedulePreferences.LAST_VIEWED_WEEK`, `TimetableHomeRepository.load(long,int)`.
- Produces: `SchedulePreferencesStore.readActiveTimetableId(ActiveTimetableCallback)`, `SchedulePreferencesStore.readLastViewedWeek(LastViewedWeekCallback)`, `SchedulePreferencesStore.writeActiveTimetableId(long)`, `TimetableHomeViewModel.getUiState(): LiveData<TimetableHomeUiState>`, `TimetableHomeViewModel.previousWeek()`, `nextWeek()`, and `retry()`.
- `SchedulePreferencesStore.ActiveTimetableCallback.onLoaded(@Nullable Long)` and `.onError(Throwable)`; `LastViewedWeekCallback.onLoaded(@Nullable Integer)` and `.onError(Throwable)` keep DataStore/coroutine details out of UI code.
- `TimetableHomeRepository.Loader` is the narrow repository seam used by the ViewModel; `TimetableHomeViewModel` accepts either that loader or the concrete repository in its `(TimetableHomeRepository, SchedulePreferencesStore, Executor, Clock)` constructor, and its `ViewModelProvider.Factory` creates it for the Activity.
- `TimetableHomeUiState` has immutable variants `Loading`, `NoActiveTimetable`, `Ready(timetableName,currentWeek,totalWeeks,List<List<ScheduleEntry>> days)`, `EmptyWeek(timetableName,currentWeek,totalWeeks)`, and `Error(message,canRetry)`.

- [x] **Step 1: Write the failing JVM tests**

Test that `previousWeek()` clamps at 1, `nextWeek()` clamps at `totalWeeks`, a two-meeting snapshot becomes two day placements while preserving one course ID, empty snapshots produce `EmptyWeek`, no timetable produces `NoActiveTimetable`, and repository exceptions produce retryable `Error` without stale rows.

- [x] **Step 2: Run tests to verify they fail**

Run: `gradlew.bat :app:testDebugUnitTest --tests com.skrepy.classtick.ui.home.TimetableHomeViewModelTest`
Expected: compilation failure because the preference store, state, and ViewModel do not exist.

- [x] **Step 3: Implement the preference store and ViewModel**

Add Lifecycle ViewModel/LiveData `2.6.2` and test-only AndroidX Arch Core `2.2.0` to the version catalog and app dependencies. Create the application-scoped Preferences DataStore once per process and keep DataStore I/O behind `SchedulePreferencesStore`; use a small callback boundary so Java Activity/ViewModel code does not expose coroutine internals. The store reads both `ACTIVE_TIMETABLE_ID` and `LAST_VIEWED_WEEK`, and writes only the fallback active ID in this slice. The ViewModel performs repository work on a background executor, derives the initial local week when no persisted week exists, clamps navigation, groups entries by `dayOfWeek`, and publishes only one current state at a time. Rewriting a fallback active timetable is done by the store, not the Activity.

- [x] **Step 4: Run focused verification**

Run: `gradlew.bat spotlessApply spotlessCheck :app:testDebugUnitTest :app:compileDebugAndroidTestJavaWithJavac :app:lintDebug`
Expected: all JVM tests pass, Android test sources compile, and lint reports no new errors.

---

### Task 3: Replace Hello World with the XML home screen

**Files:**
- Modify: `app/src/main/res/layout/activity_main.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/java/com/skrepy/classtick/MainActivity.java`
- Create: `app/src/main/res/layout/item_schedule_entry.xml`
- Test: `app/src/androidTest/java/com/skrepy/classtick/ui/home/TimetableHomeLayoutInstrumentedTest.java`

**Interfaces:**
- Consumes: `TimetableHomeViewModel.getUiState()`, `previousWeek()`, `nextWeek()`, `retry()`, and the immutable `TimetableHomeUiState` variants.
- Produces: stable view IDs `home_timetable_name`, `home_week_label`, `home_previous_week`, `home_next_week`, `home_days_container`, `home_empty_state`, and `home_error_state`; all visible labels come from string resources.

- [x] **Step 1: Write the failing layout/instrumentation test**

Inflate the Activity and assert the required IDs exist, the Hello World text is absent, week navigation controls are present, and the empty/error containers can be shown without removing the day container. If no emulator is available, compile this test and record runtime execution as pending.

- [x] **Step 2: Run the test to verify it fails**

Run: `gradlew.bat :app:compileDebugAndroidTestJavaWithJavac`
Expected: the test compiles but fails at runtime or the required IDs are absent before the layout is replaced.

- [x] **Step 3: Implement the layout and Activity binding**

Replace the placeholder with a vertically scrollable XML page containing a Material 3 header card, bounded arrow week controls, week label, a horizontally scrollable seven-day period grid, empty state, and retryable error state. Add one reusable course-entry layout for compact color-coded blocks showing course name and available period/location details. `MainActivity` obtains the ViewModel, observes state, clears and repopulates only the grid container on each state update, and keeps cleanup-worker registration and inset handling intact. Use existing `MaterialCardView`/`MaterialButton` plus `TextView`/`LinearLayout`/`ScrollView`; do not add navigation or a new UI dependency.

- [x] **Step 4: Run full verification**

Run: `gradlew.bat spotlessApply spotlessCheck :app:testDebugUnitTest :app:compileDebugAndroidTestJavaWithJavac :app:lintDebug :app:assembleDebug`
Expected: BUILD SUCCESSFUL with no new lint errors; run connected layout test when a device is available.

---

### Checkpoint: First usable home

- [x] A usable timetable can be loaded from Room and displayed by week.
- [x] Previous/next week navigation is bounded.
- [x] Multiple meetings for one course remain one logical course in data and render on their respective days.
- [x] No-active, empty-week, and error states are visible and localized through resources.
- [x] Full unit, Android compilation, lint, formatting, and debug assembly checks pass.

## Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Java access to Preferences DataStore's coroutine-backed API is awkward | Medium | Keep the bridge in one preference-store class with callback methods; do not leak coroutine types into UI code. |
| Room relation loading becomes an N+1 query | Medium | Use one transactional relation query for all courses/meetings/weeks and one period query per timetable. |
| Existing empty database has no timetable | High | Render `NoActiveTimetable` explicitly; do not fabricate course data or crash. |
| No emulator is attached in this environment | Medium | Always compile Android tests and run JVM/lint/assembly checks; mark runtime UI/database execution as pending instead of claiming it. |

## Open Questions

- The timetable manager and course editor are intentionally out of this slice and will get a separate design/plan after this home loop is validated.
- Week-change persistence through `lastViewedWeek` is intentionally deferred; the first open derives the local week, while navigation remains in ViewModel state only.
