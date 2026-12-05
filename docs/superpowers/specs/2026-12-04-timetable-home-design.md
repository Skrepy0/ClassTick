# Native Timetable Home Design

## Intent

Replace the placeholder Hello World screen with the first usable native ClassTick surface. A user should be able to open the app, see the active timetable, move between timetable weeks, and understand when the selected week has no courses.

This is the first UI slice after the persistence foundation. It proves the data-to-screen path without prematurely building the timetable manager or course editor.

## Goals

- Load the active timetable ID from the existing device preferences.
- Load the active timetable and its courses from Room.
- Render a selected week with a compact seven-day timetable grid: weekday columns, period rows, and color-coded course blocks.
- Allow previous/next week navigation within the timetable's `1..totalWeeks` range.
- Show a clear empty state when no timetable is selected, no timetable exists, or the selected week has no courses.
- Keep user-entered timetable and course text unchanged; UI labels use Android string resources.
- Keep the Activity small enough that later timetable management and editing can be added without moving database code into the screen.

## Non-goals

- Creating, editing, deleting, copying, archiving, or restoring timetables.
- Creating or editing courses and meetings.
- Language switching UI, theme switching, reminders, import/export, or drag-and-drop layout editing.
- Pixel-level reproduction of the VuePress schedule.
- Persisting a selected week across process death; the existing `lastViewedWeek` preference may be wired later after the basic state path is proven.

## Constraints

- Use Java and XML; do not migrate to Kotlin or Compose.
- Use the existing Room/DataStore/WorkManager dependencies and the existing `ScheduleDao`/`SchedulePreferences` contracts.
- Keep the implementation in the current single-Activity structure for this slice.
- Do not add a navigation framework or a large UI dependency for this slice.
- Do not change unrelated pre-existing worktree files.
- Week numbers are one-based and bounded by `TimetableEntity.totalWeeks`.
- A course may have multiple meetings. The UI must not duplicate the course's name as separate logical courses merely because meetings differ.

## Approaches considered

### Activity-only dynamic rendering

`MainActivity` would query Room and create the entire view tree directly. This minimizes files but couples lifecycle, data access, week state, and rendering. It does not fit the planned Activity → ViewModel → Repository boundary once management and editor screens arrive.

### Single Activity with ViewModel, Repository, and XML (chosen)

`MainActivity` owns only the view binding and user events. A small `TimetableHomeViewModel` owns selected-week state and exposes a `TimetableHomeUiState`; a `TimetableRepository` reads the active timetable preference and Room data. XML contains the stable page structure, while a focused renderer fills the seven day sections. This is the smallest structure that keeps data access and screen state separate without introducing navigation or a UI framework.

### Multi-Fragment/navigation skeleton

This would establish future page boundaries immediately, but it adds navigation and lifecycle surface before the first data-to-screen loop is validated. It is deferred until the timetable manager or editor actually needs a second screen.

## User-visible layout

```text
┌──────────────────────────────────────┐
│ ClassTick        < Active timetable  │
│              ‹   Week 1 / 16   ›     │
├──────────────────────────────────────┤
│ Mon        Tue        Wed ... Sun    │
│ [course]   [course]                  │
│            [course]                  │
│                                      │
│      No courses this week            │  (only when applicable)
└──────────────────────────────────────┘
```

The first implementation uses a vertically scrollable page with a horizontally scrollable timetable grid. The grid has a period/time column, seven weekday columns, and color-coded course blocks positioned by period; clock-range meetings are placed in an additional row area for their day. The renderer keeps multiple meetings under their day and uses the course ID as the logical identity. The header uses existing Material 3 cards and 48dp navigation controls, with surface-based empty/error states and no new UI dependency.

## Data flow and contracts

- `SchedulePreferences` supplies the active timetable preference key. A missing, deleted, or archived ID falls back to the first non-deleted, non-archived timetable and rewrites the preference; only when no usable timetable exists does the screen enter `NoActiveTimetable`.
- A thin DataStore accessor owns reading and writing `activeTimetableId`; the Activity and ViewModel do not call DataStore directly.
- `ScheduleDao` gains a query for the selected timetable and a query that returns courses with their meetings, weeks, and period definitions. Filtering by `meeting_week.weekNumber` happens in the repository/query boundary, not in the Activity.
- `TimetableRepository` maps Room entities into screen-ready rows. `PERIODS` rows include the period number/label and the matching `PeriodEntity` clock range when available; `CLOCK_RANGE` rows use the meeting's own clock range. The repository does not mutate the database.
- `TimetableHomeViewModel` exposes immutable state with:
  - `Loading`
  - `NoActiveTimetable`
  - `Ready(timetableName, currentWeek, totalWeeks, days)`
  - `EmptyWeek(timetableName, currentWeek, totalWeeks)`
  - `Error(message, canRetry)`
- If `lastViewedWeek` is absent, the first week is derived from the local date and `timetable.startDate`, then clamped to `1..totalWeeks`. Persisting later week changes is deferred to a follow-up slice.
- Week navigation clamps at 1 and `totalWeeks`; it never emits 0 or a week beyond the timetable.
- The first slice may use `LiveData` or another already-supported lifecycle observable, but the Activity must observe state rather than perform Room work on the main thread.

## Test expectations

- A JVM test proves week navigation clamps at both boundaries.
- A JVM test proves a course with Tuesday and Friday meetings appears once as one logical course with two day placements, and only meetings containing the selected week are rendered.
- A JVM test proves missing active timetable and no courses for the selected week map to the correct empty states.
- An instrumented or repository test proves the Room query returns the active timetable and week-filtered meeting data without doing database work on the main thread.
- Existing unit tests, Android test compilation, lint, Spotless, and debug assembly remain green.

## Later extensions

The next UI slices can add a timetable switcher/manager, then a course editor that writes one course plus multiple meetings in one transaction. Those screens should consume the repository boundary established here rather than querying Room from views.

## Builder decisions left open

- Exact XML container widgets and dimensions.
- Whether the observable is LiveData or another lifecycle-safe type already available in the dependency graph.
- Exact wording and typography beyond using string resources.
- Whether a day section is implemented as a reusable XML include or a small renderer helper.
