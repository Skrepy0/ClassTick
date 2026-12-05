# Timetable, Settings, and Overflow Menu UI Design

## Intent

Make the three related mobile surfaces feel complete and visually consistent with the supplied settings reference: show the timetable fully within the phone width, finish the lower settings rows, and make the main-screen overflow menu match the same warm, light visual language. The settings page must also reserve system-bar space and keep system icons readable.

## Goals

- Display the timetable's time column and all seven day columns within the available content width, without a horizontal scrollbar.
- Preserve the existing timetable data, week navigation, swipe behavior, course cards, and click routing.
- Make timetable-management, structure, data, and about rows use the same card-row family as the language row.
- Keep the language row as the stronger visual anchor; reduce the lower rows' left icon footprint slightly.
- Replace the platform-default overflow appearance with a compact, warm light popup containing clear icons and the existing actions.
- Apply settings-background system bars with dark system icons and safe top/bottom insets.

## Non-goals

- No changes to timetable data models, persistence, navigation destinations, or settings detail content.
- No new dependency or broad theme migration.
- No horizontal scrolling fallback for the timetable.
- No redesign of unrelated screens.

## Constraints

- Continue using the existing Android Java/XML and Material 3 stack.
- Preserve existing view IDs and click listeners where possible.
- Respect the existing settings colors: `settings_background`, `settings_card`, `settings_text`, `settings_muted`, and `settings_accent`.
- Protect long course names and summaries with existing ellipsis/max-line behavior.
- Do not overwrite unrelated dirty-worktree changes or create a commit unless requested.

## Selected approach

Use native adaptive layouts, unified XML card rows, and a custom lightweight popup window.

### Timetable

Remove the `HorizontalScrollView` wrapper and make `home_days_container` match the available width. Keep a compact fixed time column, then give each of the seven day columns a zero-width layout parameter with equal weight so the columns divide the remaining width. Keep the existing grid/body rendering and course-card behavior; only width allocation and the touch target used for week swipes change. Horizontal week switching remains a gesture on the timetable area, but no scrollbar is shown or needed.

### Settings rows

Keep the language row's larger rounded card and emphasis icon. Update the four lower row layouts to use `settings_card` and the same rounded-card drawable family, with consistent horizontal padding, row height, title/summary colors, and chevron treatment. Reduce the lower icon slot and glyph size slightly so the text remains the dominant content while preserving accessibility touch size on the full row.

### Overflow menu

Replace the dynamically created platform `PopupMenu` presentation with a small custom popup layout anchored to `home_overflow`. Use a light settings-card surface, rounded corners, a subtle elevation, two full-width action rows, and local vector icons. Keep the existing create-timetable and settings callbacks and dismiss behavior. The popup must remain compact and fit narrow screens.

### System bars and insets

In `SettingsActivity`, configure the window to use the settings background for the status and navigation bars and request light system-bar appearance. Apply `WindowInsetsCompat` to the settings root so content begins below the status bar and ends above the navigation gesture area without double-padding. Keep the back affordance and title visually below the reserved top inset.

## Acceptance checks

- On a typical narrow phone width, all seven day columns and the time column are visible without horizontal scrolling or a horizontal scrollbar.
- Existing week swipe, previous/next controls, timetable loading, empty, and error states still render.
- Every lower settings row has the same warm card surface and rounded treatment as the language row; lower icons are visibly smaller than the language icon.
- The overflow popup has visible icons, readable text, warm surfaces, and working actions.
- Settings content is not hidden under the status bar, and status/navigation icons are dark and readable over the light background.
- XML parsing, unit tests, lint, and debug assembly pass.
- No unrelated files are modified or committed.

## Approaches considered

1. **Native adaptive layout + unified card rows + custom popup (selected):** directly fixes the width and system-bar constraints while preserving existing behavior and limiting the change to the affected UI files.
2. **Material-component rewrite:** potentially consistent but changes too many rendering and interaction details for this focused polish task.
3. **XML-only polish:** smallest diff, but cannot reliably fix the fixed-width timetable or system-bar icon contrast.
