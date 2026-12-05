# Timetable, Settings, and Overflow Menu UI Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use executing-plans to implement this plan task-by-task.

**Goal:** Make the timetable fit a phone width without horizontal scrolling, finish the settings rows in the supplied warm card style, and replace the overflow menu with a readable icon-based popup while fixing settings system-bar contrast and insets.

**Architecture:** Keep the existing Android Java/XML and Material 3 structure. The timetable will use a full-width weighted `LinearLayout`; settings rows will share a card-row drawable/style contract; the overflow menu will be a small XML-backed `PopupWindow` with existing actions. `SettingsActivity` will own its window-bar appearance and root inset handling.

**Tech Stack:** Android Java, XML layouts/drawables, Material 3, AndroidX `WindowInsetsCompat`, Gradle Android tests and lint.

**Spec:** `docs/superpowers/specs/2026-12-05-timetable-settings-menu-design.md`

## Global Constraints

- Continue using the existing Android Java/XML and Material 3 stack.
- Preserve existing view IDs and click listeners where possible.
- Respect `settings_background`, `settings_card`, `settings_text`, `settings_muted`, and `settings_accent`.
- Preserve timetable data, week navigation, swipe behavior, course cards, and settings detail routing.
- Do not add dependencies, redesign unrelated screens, or commit unrelated dirty-worktree files.

## Review Focus

- Narrow phone width: all seven day columns plus time column fit without a horizontal scroll container.
- Long course titles and locations: existing max-lines/ellipsis behavior remains intact after narrower columns.
- Settings inset application: content is below the status bar and above the navigation gesture area without double-padding.
- System bar contrast: status/navigation icons are dark over the light settings background.
- Popup anchoring and dismissal: the custom menu stays on-screen near the overflow button and both actions retain their current behavior.

---

### Task 1: Make the timetable full-width and non-scrollable

**Files:**
- Modify: `app/src/main/res/layout/activity_main.xml:113-126`
- Modify: `app/src/main/java/com/skrepy/classtick/MainActivity.java:42-46,125-143,345-354`
- Test/verify: Android resource compilation, unit tests, lint, and debug assembly

**Interfaces:**
- Consumes: existing `daysContainer`, `home_grid_scroll` touch listener, `buildTimeColumn`, and `buildDayColumn` rendering.
- Produces: `home_days_container` as a full-width horizontal row; each day column uses equal remaining width.

- [ ] **Step 1: Remove the `HorizontalScrollView` wrapper in `activity_main.xml`**

  Replace it with a full-width `LinearLayout`/container that retains `@id/home_days_container`, keeps the existing top margin, and has no horizontal scrollbar or scroll affordance. The container must use `match_parent` width.

- [ ] **Step 2: Preserve swipe handling on the timetable area**

  Move the existing touch listener from `R.id.home_grid_scroll` to `R.id.home_days_container` (or the replacement timetable container) without changing the threshold `dp(56)` or previous/next-week behavior. Keep `performClick()` on a completed swipe.

- [ ] **Step 3: Change `buildDayColumn(...)` width allocation**

  Keep the existing method signature. Set each day column's `LinearLayout.LayoutParams` to width `0`, height `-2`, and weight `1f`. Keep the header/body rendering and entry placement unchanged.

- [ ] **Step 4: Keep the time column fixed but compact**

  Use the existing `TIME_COLUMN_WIDTH_DP` contract, reducing only the width value if required by the available phone layout after the weighted day columns are applied. Do not change period heights or course-card typography unless resource compilation or visual inspection proves clipping.

- [ ] **Step 5: Verify the timetable changes**

  Run `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`. Expected: `BUILD SUCCESSFUL`; no resource or Java compilation errors. Inspect the resulting XML hierarchy to confirm no `HorizontalScrollView` remains in `activity_main.xml`.

### Task 2: Finish settings rows and reduce lower icon footprint

**Files:**
- Modify: `app/src/main/res/layout/item_settings_row_timetable.xml`
- Modify: `app/src/main/res/layout/item_settings_row_structure.xml`
- Modify: `app/src/main/res/layout/item_settings_row_data.xml`
- Modify: `app/src/main/res/layout/item_settings_row_about.xml`
- Optional modify: `app/src/main/res/drawable/bg_settings_card.xml` only if the shared drawable cannot support the rows
- Test/verify: resource compilation and lint

**Interfaces:**
- Consumes: existing row IDs and `SettingsActivity.bindRow(...)` click routing.
- Produces: four lower rows with the same warm card surface, corner treatment, padding rhythm, text colors, and chevron family as the language row.

- [ ] **Step 1: Align row surfaces and spacing**

  Update each lower row to use the existing settings-card drawable/surface, matching the language row's rounded-card family, `match_parent` width, row separation, and warm settings colors. Preserve each existing row ID and full-row click/focus behavior.

- [ ] **Step 2: Reduce only the lower icon footprint**

  Use a smaller icon slot/glyph than the language row while retaining a full-row minimum touch target. Set title and summary text to `settings_text` and `settings_muted`; keep chevrons readable and aligned to the trailing edge.

- [ ] **Step 3: Verify every settings row remains routable**

  Run resource compilation and lint. Confirm `SettingsActivity` still resolves all five IDs (`settings_language_row`, `settings_timetable_row`, `settings_structure_row`, `settings_data_row`, `settings_about_row`) without changes to section constants or detail navigation.

### Task 3: Add custom icon-based overflow popup

**Files:**
- Create: `app/src/main/res/layout/popup_home_overflow.xml`
- Create: `app/src/main/res/drawable/ic_add_schedule.xml`
- Create: `app/src/main/res/drawable/ic_settings.xml`
- Modify: `app/src/main/java/com/skrepy/classtick/MainActivity.java:238-253`
- Test/verify: resource compilation, lint, and debug assembly

**Interfaces:**
- Consumes: `showCreateTimetableDialog()`, `SettingsActivity`, `R.id.home_overflow`, and existing menu strings.
- Produces: a dismissed-on-selection custom popup anchored to the overflow button with two icon/text action rows.

- [ ] **Step 1: Define the popup layout**

  Create a compact XML layout with a rounded `settings_card` surface, elevation, two full-width clickable rows, local vector icons, readable `settings_text`, and accessible content descriptions. Avoid hard-coded screen coordinates; let the popup measure to content.

- [ ] **Step 2: Replace platform `PopupMenu` creation**

  In `showOverflowMenu(View anchor)`, inflate `popup_home_overflow`, create a `PopupWindow` with focusable/outside-touch dismissal, and show it at the end/top of the anchor with a small density-independent offset. Preserve the existing action callbacks: create timetable opens `showCreateTimetableDialog()`, settings starts `SettingsActivity`.

- [ ] **Step 3: Verify popup assets and behavior statically**

  Run `:app:lintDebug :app:assembleDebug`. Expected: successful resource linking and no missing drawable or accessibility-label errors. Confirm the old dynamic platform menu code is removed from `showOverflowMenu`.

### Task 4: Reserve settings system-bar space and set dark icons

**Files:**
- Modify: `app/src/main/java/com/skrepy/classtick/ui/settings/SettingsActivity.java:17-27`
- Modify: `app/src/main/res/layout/activity_settings.xml:2-15`
- Optional modify: `app/src/main/res/values/themes.xml` only if window appearance cannot be set locally
- Test/verify: unit tests, lint, debug assembly

**Interfaces:**
- Consumes: `activity_settings` root ID/structure and existing settings colors.
- Produces: settings content below the status bar and above the navigation inset, with dark system-bar icons over `settings_background`.

- [ ] **Step 1: Configure the settings window bars**

  In `SettingsActivity.onCreate`, set status/navigation bar colors to `@color/settings_background` and request light status-bar and light-navigation-bar appearance through the AndroidX window insets controller. Keep the behavior scoped to settings.

- [ ] **Step 2: Apply root insets without replacing XML padding**

  Apply `WindowInsetsCompat.Type.systemBars()` to the settings root by adding the top inset to the existing top padding and the bottom inset to the existing bottom padding, preserving the start/end padding and preventing content from hiding behind system bars.

- [ ] **Step 3: Verify system-bar and layout resource changes**

  Run `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`. Expected: `BUILD SUCCESSFUL`. Record real-device status-bar/icon visibility as a manual check because emulator/resource checks cannot prove the device compositor result.

### Task 5: Final review and focused regression checks

**Files:**
- Review all files changed by Tasks 1–4; do not modify unrelated dirty-worktree files.

- [ ] **Step 1: Inspect the diff for scope**

  Confirm only the timetable layout/renderer, settings row layouts, popup assets/renderer, settings activity/insets, and the implementation plan/spec files are changed.

- [ ] **Step 2: Run the complete verification command**

  Run: `win_dir=$(wslpath -w "$PWD"); cmd.exe /c "cd /d $win_dir && gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug"`

  Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Perform manual UI checks if a device is available**

  Check a narrow phone: the full timetable is visible with no horizontal scrollbar; tap/drag the timetable to switch weeks; tap the three-dot button and select both popup actions; open settings and confirm top content is below the status bar, all rows share the card style, lower icons are smaller, and status/navigation icons are dark.
