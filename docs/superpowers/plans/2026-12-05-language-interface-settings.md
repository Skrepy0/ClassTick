# Language and Interface Settings Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (recommended) or executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Split the General settings entry into independent Language and Interface pages, implement persisted language selection, and keep both pages consistent with the existing warm card design.

**Architecture:** Keep the existing Java/XML settings flow. `SettingsActivity` owns the General entry rows and routes each row with a distinct section id; `SettingsDetailActivity` renders section-specific content. Reuse `SchedulePreferencesStore` and `AppCompatDelegate` for language persistence/application, and use XML layouts plus small Java binders for the visual system.

**Tech Stack:** Android Java, XML layouts, AndroidX AppCompat, AndroidX Core WindowInsets, DataStore Preferences, Gradle Android tests and lint.

**Spec:** `docs/superpowers/specs/2026-12-05-language-interface-settings-design.md`

## Global Constraints

- Do not add a UI framework or third-party dependency.
- Keep the existing settings palette: `settings_background`, `settings_card`, `settings_text`, `settings_muted`, and `settings_accent`.
- Keep language modes exactly `SYSTEM`, `ZH_CN`, and `EN`.
- Preserve existing timetable, structure, data, and about routing.
- Theme and course-block density remain non-functional in this slice.
- Interactive controls must retain accessible labels and at least 48dp touch targets.

## Review Focus

- Selecting each language mode applies the matching `AppCompatDelegate` locale and persists the same mode.
- Reopening the Language page reflects the current application locale instead of defaulting to system.
- Returning to the settings root updates the Language summary to the selected localized label.
- Interface is a separate General entry and never renders language radio controls.
- The new pages preserve system-bar insets and light system-bar icons on narrow screens.

---

### Task 1: Split the General settings entries

**Files:**
- Create: `app/src/main/res/layout/item_settings_row_interface.xml`
- Modify: `app/src/main/res/layout/activity_settings.xml:42-65`
- Modify: `app/src/main/java/com/skrepy/classtick/ui/settings/SettingsActivity.java:13-63`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-en/strings.xml`
- Modify: `app/src/main/res/values-zh-rCN/strings.xml`
- Test: `app/src/test/java/com/skrepy/classtick/ui/settings/SettingsPreferencesTest.java` or a new settings routing test

**Interfaces:**
- Produces `SettingsActivity.SECTION_LANGUAGE = "language"` and `SettingsActivity.SECTION_INTERFACE = "interface"`.
- `R.id.settings_language_row` routes to `SECTION_LANGUAGE`.
- New `R.id.settings_interface_row` routes to `SECTION_INTERFACE`.

- [ ] **Step 1: Add failing routing/resource assertions**

Assert that the General section exposes separate language and interface row ids and that the section constants are distinct.

- [ ] **Step 2: Run the focused test and verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests '*Settings*'`
Expected: FAIL because the interface row and section constants do not exist.

- [ ] **Step 3: Add the independent Interface row**

Create a 92dp rounded `bg_settings_card` row using 16dp padding, a 44dp circular icon slot, title `settings_interface`, summary `settings_interface_summary`, and a trailing arrow. Place it directly below the Language row in `activity_settings.xml`. Keep the existing General group and row spacing.

- [ ] **Step 4: Route Language and Interface separately**

Add the two section constants and bind the existing language row to `SECTION_LANGUAGE`; bind the new interface row to `SECTION_INTERFACE` without changing other rows.

- [ ] **Step 5: Run the focused test and verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests '*Settings*'`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/res/layout/activity_settings.xml app/src/main/res/layout/item_settings_row_interface.xml app/src/main/java/com/skrepy/classtick/ui/settings/SettingsActivity.java app/src/main/res/values/strings.xml app/src/main/res/values-en/strings.xml app/src/main/res/values-zh-rCN/strings.xml app/src/test/java/com/skrepy/classtick/ui/settings
git commit -m "feat: split language and interface settings"
```

### Task 2: Build the styled Language detail page

**Files:**
- Create: `app/src/main/res/layout/settings_language_option.xml` if reusable XML is needed, otherwise keep option construction in the existing detail layout
- Modify: `app/src/main/res/layout/activity_settings_detail.xml:1-50`
- Modify: `app/src/main/java/com/skrepy/classtick/ui/settings/SettingsDetailActivity.java:17-167`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/res/values-en/strings.xml`
- Modify: `app/src/main/res/values-zh-rCN/strings.xml`
- Test: `app/src/test/java/com/skrepy/classtick/ui/settings/SettingsPreferencesTest.java`

**Interfaces:**
- Consumes `SettingsActivity.SECTION_LANGUAGE`.
- `renderSection(String section)` renders only the Language page for that section.
- `currentLocaleMode()` remains the source of the selected mode.
- `SchedulePreferencesStore.writeLocaleMode(String mode)` remains the persistence boundary.

- [ ] **Step 1: Add failing language-mode assertions**

Cover `SYSTEM`, `ZH_CN`, and `EN` as valid modes and assert the language section does not add appearance/theme rows.

- [ ] **Step 2: Run the focused test and verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests '*Settings*'`
Expected: FAIL because the existing appearance branch still combines language, theme, and density.

- [ ] **Step 3: Replace the mixed appearance branch with a Language branch**

Set the title to `settings_language`; render three card-style option rows only. Each row must have a minimum 48dp height, a visible radio state, localized label, and selected-state update. Keep the existing locale application behavior: empty locale list for `SYSTEM`, `zh-CN` for `ZH_CN`, and `en` for `EN`.

- [ ] **Step 4: Apply the settings visual tokens**

Use `settings_background` for the detail root, `settings_card` for option containers, `settings_text` for titles, and `settings_muted` for secondary text. Replace the detail page's text-glyph back control with the existing `ic_arrow_back`/settings-style centered control or equivalent XML control, preserving `settings_detail_back` click behavior.

- [ ] **Step 5: Verify selection restoration**

After rendering, read `AppCompatDelegate.getApplicationLocales()` through `currentLocaleMode()` and check exactly one option. Do not use a hard-coded system selection when an app locale exists.

- [ ] **Step 6: Run tests and build**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: BUILD SUCCESSFUL, with the language tests passing.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/res/layout/activity_settings_detail.xml app/src/main/java/com/skrepy/classtick/ui/settings/SettingsDetailActivity.java app/src/main/res/values/strings.xml app/src/main/res/values-en/strings.xml app/src/main/res/values-zh-rCN/strings.xml app/src/test/java/com/skrepy/classtick/ui/settings
git commit -m "feat: implement language settings page"
```

### Task 3: Add the separate Interface detail boundary and dynamic root summary

**Files:**
- Modify: `app/src/main/java/com/skrepy/classtick/ui/settings/SettingsDetailActivity.java:34-61`
- Modify: `app/src/main/java/com/skrepy/classtick/ui/settings/SettingsActivity.java:21-53`
- Modify: `app/src/main/res/layout/item_settings_row_language.xml:34-41`
- Modify: `app/src/main/res/layout/item_settings_row_interface.xml`
- Modify: `app/src/test/java/com/skrepy/classtick/ui/settings/SettingsPreferencesTest.java`

**Interfaces:**
- Consumes `SettingsActivity.SECTION_INTERFACE`.
- Produces a separate Interface detail title/content branch with no language controls.

- [ ] **Step 1: Add failing interface-isolation and summary tests**

Assert that the interface section renders its own title/content branch and that the root language summary maps `SYSTEM`, `ZH_CN`, and `EN` to the localized summary strings.

- [ ] **Step 2: Implement the Interface branch**

Render a settings-card detail page with theme and course-block density rows using existing strings. Mark them as unavailable/next-slice without placing them in the Language page.

- [ ] **Step 3: Bind the root summary to the current locale mode**

On `SettingsActivity.onCreate`, load the current application locale synchronously from `AppCompatDelegate.getApplicationLocales()` for the immediate summary, mapping to localized strings. Keep the row navigation unchanged. If DataStore loading is later needed, update only the summary after the callback; do not block the UI.

- [ ] **Step 4: Verify page isolation and build**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: BUILD SUCCESSFUL; language page contains only language options, interface page contains only interface rows, and the root summary reflects the selected locale.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/skrepy/classtick/ui/settings/SettingsActivity.java app/src/main/java/com/skrepy/classtick/ui/settings/SettingsDetailActivity.java app/src/main/res/layout/item_settings_row_language.xml app/src/main/res/layout/item_settings_row_interface.xml app/src/test/java/com/skrepy/classtick/ui/settings
git commit -m "feat: separate interface settings page"
```

### Task 4: Final settings verification

**Files:**
- Test: `app/src/androidTest/java/com/skrepy/classtick/ui/settings/SettingsLayoutInstrumentedTest.java`

- [ ] **Step 1: Extend layout checks**

Assert that the settings root contains distinct language and interface rows, the language row remains clickable, and the interface row is present below it.

- [ ] **Step 2: Run the full verification command**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Review the final diff and working tree**

Run: `git diff --check` and `git status --short`.
Expected: no whitespace errors introduced by this feature; any unrelated pre-existing files are identified explicitly.

- [ ] **Step 4: Commit tests if changed**

```bash
git add app/src/androidTest/java/com/skrepy/classtick/ui/settings/SettingsLayoutInstrumentedTest.java
git commit -m "test: cover split settings entries"
```
