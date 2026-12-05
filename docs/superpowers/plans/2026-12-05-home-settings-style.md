# 主界面设置风格统一 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use executing-plans (recommended) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将主界面右上角更多按钮和整体视觉统一到现有设置页的暖色分组卡片风格。

**Architecture:** 保留 `MainActivity` 现有 Java 行为和 `MaterialButton` 控件，只通过 XML 资源调整外观。新增本地矢量三点图标，复用设置页颜色资源，避免引入依赖或改变菜单交互。

**Tech Stack:** Java 11、Android XML、AppCompat、Material Components、现有 Gradle 构建。

**Spec:** `docs/superpowers/specs/2026-12-05-home-settings-style-design.md`

## Global Constraints

- 保留现有周切换、弹出菜单和导航行为。
- 不新增 Compose、导航框架或图标依赖。
- 触控目标保持至少 48dp。
- 使用现有 `settings_*` 颜色资源，不复制新的颜色值。
- 设计/计划文档不纳入提交，除非用户明确要求。

## Review Focus

- 更多按钮必须仍能打开同一个 `PopupMenu`，仅改变视觉资源。
- 矢量图标在浅色背景上有足够对比度，并能随夜间主题使用主题前景色。
- 主界面空状态、错误状态和课程网格卡片不能继续使用突兀的默认 Material 表面色。
- 周导航按钮和标题区域的触控区域、文字层级不能被样式调整破坏。
- XML 资源引用必须在 debug 构建和现有资源变体下解析成功。

---

### Task 1: 统一主界面容器与卡片视觉

**Files:**
- Modify: `app/src/main/res/layout/activity_main.xml:2-187`
- Modify: `app/src/main/res/values/strings.xml:15-16` and localized equivalents only if needed

**Interfaces:**
- Consumes: existing `@color/settings_background`, `@color/settings_card`, `@color/settings_text`, `@color/settings_muted`.
- Produces: main screen XML with settings-compatible warm background, card surfaces, corner radii, and text colors; no Java API changes.

- [ ] **Step 1: Update the main root and visible state cards**

  Set the root background to `@color/settings_background`; use `@color/settings_card` and settings-compatible rounded corners for the empty/error/card surfaces; set primary and secondary text to `@color/settings_text` / `@color/settings_muted` where the current layout uses theme defaults.

- [ ] **Step 2: Keep the header controls within existing touch targets**

  Preserve `home_previous_week`, `home_next_week`, and `home_overflow` at 44dp width and 48dp height minimum, changing only colors/backgrounds and drawable references.

- [ ] **Step 3: Run resource/build verification**

  Run `./gradlew :app:assembleDebug` from `D:\AndroidProjects\ClassTick`.
  Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

  Commit only the main layout changes with message `style: align home screen with settings palette`.

### Task 2: Replace text overflow glyph with a local vector icon

**Files:**
- Create: `app/src/main/res/drawable/ic_more_vertical.xml`
- Modify: `app/src/main/res/layout/activity_main.xml:96-107`
- Modify: `app/src/main/res/values/strings.xml:15-16` and localized equivalents if the icon string becomes unused

**Interfaces:**
- Consumes: `home_overflow_content_description` and existing `MainActivity` click listener.
- Produces: an `android:drawable`-based three-dot overflow button with the same `@id/home_overflow` and click behavior.

- [ ] **Step 1: Add the vector drawable**

  Create a 24dp vector with three vertically aligned circular dots, using `?attr/colorControlNormal` through a theme-safe tint path or a path fill compatible with the current Material theme.

- [ ] **Step 2: Apply the icon and coordinated button surface**

  Replace the text glyph on `home_overflow` with `android:drawable`, remove text-only sizing, set the button background/tint to the settings card surface, and keep the existing content description and click target.

- [ ] **Step 3: Run tests and build**

  Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`.
  Expected: unit tests pass and BUILD SUCCESSFUL.

- [ ] **Step 4: Inspect the final diff**

  Verify only the intended layout/drawable/resource files changed and no menu or activity logic was altered.

- [ ] **Step 5: Commit**

  Commit with message `style: add coordinated overflow icon`.

### Task 3: Final verification

**Files:**
- No source changes.

- [ ] **Step 1: Run the repository checks**

  Run `./gradlew :app:lintDebug :app:assembleDebug`.
  Expected: lint completes without new errors and BUILD SUCCESSFUL.

- [ ] **Step 2: Check working tree**

  Run `git status --short` and confirm only the intended source/resource changes remain; leave design and plan docs uncommitted per the project rule.
