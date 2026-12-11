package com.skrepy.classtick.ui.home;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.NestedScrollView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.skrepy.classtick.R;
import com.skrepy.classtick.data.home.ScheduleEntry;
import java.util.List;

public final class CourseDetailSheetController {
  public interface Callbacks {
    void onCopyName(ScheduleEntry entry);

    void onCopyInfo(ScheduleEntry entry);

    void onEdit(ScheduleEntry entry);

    void onClosed();
  }

  public static final class Style {
    final int accentColor;
    final int surfaceColor;
    final int inputColor;
    final int textColor;
    final int mutedColor;
    final int badgeColor;
    final boolean showCategory;
    final int renderedWeekNumber;

    public Style(
        int accentColor,
        int surfaceColor,
        int inputColor,
        int textColor,
        int mutedColor,
        int badgeColor,
        boolean showCategory,
        int renderedWeekNumber) {
      this.accentColor = accentColor;
      this.surfaceColor = surfaceColor;
      this.inputColor = inputColor;
      this.textColor = textColor;
      this.mutedColor = mutedColor;
      this.badgeColor = badgeColor;
      this.showCategory = showCategory;
      this.renderedWeekNumber = renderedWeekNumber;
    }
  }

  public CourseDetailSheetController() {}

  @Nullable private BottomSheetDialog activeSheet;

  public void show(Context context, List<ScheduleEntry> entries, Style style, Callbacks callbacks) {
    if (entries == null || entries.isEmpty()) {
      return;
    }
    dismiss();

    BottomSheetDialog dialog = new BottomSheetDialog(context);
    activeSheet = dialog;
    dialog.setOnDismissListener(
        ignored -> {
          if (activeSheet == dialog) {
            activeSheet = null;
          }
        });

    LinearLayout sheet = new LinearLayout(context);
    sheet.setOrientation(LinearLayout.VERTICAL);
    sheet.setPadding(dp(context, 20), dp(context, 12), dp(context, 20), dp(context, 20));
    sheet.setBackground(
        createRoundedColorBackground(
            style.surfaceColor, dp(context, 28), new float[] {28, 28, 28, 28, 0, 0, 0, 0}));

    View handle = new View(context);
    handle.setBackground(
        createRoundedColorBackground(
            ColorUtils.setAlphaComponent(style.accentColor, 72), dp(context, 6), null));
    LinearLayout.LayoutParams handleParams =
        new LinearLayout.LayoutParams(dp(context, 64), dp(context, 6));
    handleParams.gravity = Gravity.CENTER_HORIZONTAL;
    handleParams.bottomMargin = dp(context, 16);
    sheet.addView(handle, handleParams);

    int selectedIndex = selectedIndex(entries, style.renderedWeekNumber);
    LinearLayout titleBar = new LinearLayout(context);
    titleBar.setGravity(Gravity.CENTER_VERTICAL);
    titleBar.setPadding(0, 0, 0, dp(context, 12));

    TextView title = new TextView(context);
    title.setText(R.string.home_course_details_title);
    title.setTextColor(style.textColor);
    title.setTextSize(22);
    title.setTypeface(null, Typeface.BOLD);
    titleBar.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

    ScheduleEntry[] selectedEntry = {entries.get(selectedIndex)};
    ImageButton edit =
        createDetailsIconButton(
            context, R.drawable.ic_edit, R.string.home_course_details_edit, style);
    edit.setOnClickListener(view -> callbacks.onEdit(selectedEntry[0]));
    titleBar.addView(edit, new LinearLayout.LayoutParams(dp(context, 44), dp(context, 44)));
    sheet.addView(titleBar);

    NestedScrollView scroll = new NestedScrollView(context);
    scroll.setFillViewport(true);
    scroll.setNestedScrollingEnabled(true);
    LinearLayout content = new LinearLayout(context);
    content.setOrientation(LinearLayout.VERTICAL);
    LinearLayout selectedDetails = new LinearLayout(context);
    selectedDetails.setOrientation(LinearLayout.VERTICAL);
    selectedDetails.addView(
        createCourseDetailsCard(context, entries.get(selectedIndex), style, callbacks));
    content.addView(selectedDetails);

    if (entries.size() > 1) {
      TextView selectorTitle = new TextView(context);
      selectorTitle.setText(R.string.home_course_selector_title);
      selectorTitle.setTextColor(style.mutedColor);
      selectorTitle.setTextSize(16);
      selectorTitle.setPadding(dp(context, 4), dp(context, 8), 0, dp(context, 8));
      content.addView(selectorTitle);

      RadioGroup selector = new RadioGroup(context);
      selector.setOrientation(RadioGroup.VERTICAL);
      selector.setShowDividers(LinearLayout.SHOW_DIVIDER_NONE);
      for (int index = 0; index < entries.size(); index++) {
        ScheduleEntry entry = entries.get(index);
        RadioButton option = new RadioButton(context);
        option.setId(View.generateViewId());
        option.setTag(index);
        option.setText(
            entry.courseName
                + " · "
                + context.getString(
                    R.string.home_course_details_weeks, formatEntryWeekRange(entry)));
        option.setTextColor(style.textColor);
        option.setTextSize(16);
        option.setGravity(Gravity.CENTER_VERTICAL);
        option.setMinHeight(dp(context, 56));
        option.setPadding(dp(context, 16), dp(context, 8), dp(context, 14), dp(context, 8));
        option.setButtonTintList(
            new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {style.accentColor, style.mutedColor}));
        option.setBackground(createRoundedColorBackground(style.inputColor, dp(context, 16), null));
        LinearLayout.LayoutParams optionParams = new LinearLayout.LayoutParams(-1, -2);
        optionParams.topMargin = index == 0 ? 0 : dp(context, 8);
        selector.addView(option, optionParams);
      }
      selector.setOnCheckedChangeListener(
          (group, checkedId) -> {
            View checked = group.findViewById(checkedId);
            if (checked instanceof RadioButton && checked.getTag() instanceof Integer) {
              int index = (Integer) checked.getTag();
              selectedEntry[0] = entries.get(index);
              selectedDetails.removeAllViews();
              selectedDetails.addView(
                  createCourseDetailsCard(context, entries.get(index), style, callbacks));
            }
          });
      content.addView(selector);
      RadioButton initial = (RadioButton) selector.getChildAt(selectedIndex);
      initial.setChecked(true);
    }
    scroll.addView(content);
    sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

    ImageButton close =
        createDetailsIconButton(
            context, R.drawable.ic_close, R.string.home_course_details_close, style);
    close.setOnClickListener(
        view -> {
          callbacks.onClosed();
          dialog.dismiss();
        });
    LinearLayout.LayoutParams closeParams =
        new LinearLayout.LayoutParams(dp(context, 44), dp(context, 44));
    closeParams.gravity = Gravity.END;
    closeParams.topMargin = dp(context, 12);
    sheet.addView(close, closeParams);

    dialog.setContentView(sheet);
    dialog.setOnShowListener(
        ignored -> {
          int bottomSheetId =
              context
                  .getResources()
                  .getIdentifier("design_bottom_sheet", "id", "com.google.android.material");
          FrameLayout bottomSheet = bottomSheetId == 0 ? null : dialog.findViewById(bottomSheetId);
          if (bottomSheet != null) {
            BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
            behavior.setSkipCollapsed(true);
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
          }
        });
    dialog.show();
  }

  public void dismiss() {
    BottomSheetDialog dialog = activeSheet;
    activeSheet = null;
    if (dialog != null) {
      dialog.dismiss();
    }
  }

  public void clear() {
    dismiss();
  }

  static int selectedIndex(List<ScheduleEntry> entries, int renderedWeekNumber) {
    if (entries == null || entries.isEmpty()) {
      return 0;
    }
    for (int index = 0; index < entries.size(); index++) {
      if (entries.get(index).weekNumber == renderedWeekNumber) {
        return index;
      }
    }
    return 0;
  }

  public static String formatEntryTime(ScheduleEntry entry) {
    if (entry.periodLabel != null && entry.displayTime != null) {
      return entry.periodLabel + "  " + entry.displayTime;
    }
    if (entry.periodLabel != null) {
      return entry.periodLabel;
    }
    if (entry.displayTime != null) {
      return entry.displayTime;
    }
    if (entry.startTime != null && entry.endTime != null) {
      return entry.startTime + "–" + entry.endTime;
    }
    return "";
  }

  public static String formatEntryWeekRange(ScheduleEntry entry) {
    List<Integer> weeks = entry == null ? null : entry.weekNumbers;
    if (weeks == null || weeks.isEmpty()) {
      return entry == null ? "" : String.valueOf(entry.weekNumber);
    }
    StringBuilder result = new StringBuilder();
    int rangeStart = weeks.get(0);
    int previous = rangeStart;
    for (int index = 1; index <= weeks.size(); index++) {
      int current = index < weeks.size() ? weeks.get(index) : Integer.MIN_VALUE;
      if (current == previous + 1) {
        previous = current;
        continue;
      }
      if (result.length() > 0) {
        result.append(", ");
      }
      if (rangeStart == previous) {
        result.append(rangeStart);
      } else {
        result.append(rangeStart).append('-').append(previous);
      }
      if (index < weeks.size()) {
        rangeStart = current;
        previous = current;
      }
    }
    return result.toString();
  }

  private ImageButton createDetailsIconButton(
      Context context, int iconRes, int descriptionRes, Style style) {
    ImageButton button = new ImageButton(context);
    button.setImageResource(iconRes);
    button.setColorFilter(Color.BLACK);
    button.setContentDescription(context.getString(descriptionRes));
    button.setBackground(createRoundedColorBackground(style.inputColor, dp(context, 14), null));
    button.setPadding(dp(context, 10), dp(context, 10), dp(context, 10), dp(context, 10));
    button.setScaleType(ImageView.ScaleType.CENTER);
    button.setClickable(true);
    button.setFocusable(true);
    return button;
  }

  private View createCourseDetailsCard(
      Context context, ScheduleEntry entry, Style style, Callbacks callbacks) {
    MaterialCardView card = new MaterialCardView(context);
    card.setCardBackgroundColor(style.inputColor);
    card.setRadius(dp(context, 20));
    card.setCardElevation(0);
    card.setStrokeWidth(0);
    card.setContentPadding(dp(context, 16), dp(context, 16), dp(context, 16), dp(context, 16));
    LinearLayout content = new LinearLayout(context);
    content.setOrientation(LinearLayout.VERTICAL);

    if (style.showCategory && hasText(entry.category)) {
      TextView category = new TextView(context);
      category.setText(entry.category);
      category.setTextColor(style.mutedColor);
      category.setTextSize(11);
      category.setIncludeFontPadding(false);
      category.setMaxLines(2);
      category.setEllipsize(TextUtils.TruncateAt.END);
      category.setPadding(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 4));
      category.setBackground(createRoundedColorBackground(style.badgeColor, dp(context, 8), null));
      LinearLayout.LayoutParams categoryParams = new LinearLayout.LayoutParams(-2, -2);
      categoryParams.bottomMargin = dp(context, 10);
      content.addView(category, categoryParams);
    }

    LinearLayout heading = new LinearLayout(context);
    heading.setGravity(Gravity.CENTER_VERTICAL);
    View colorBar = new View(context);
    colorBar.setBackground(
        createRoundedColorBackground(
            parseCourseColor(entry.color, ContextCompat.getColor(context, R.color.settings_accent)),
            dp(context, 4),
            null));
    heading.addView(colorBar, new LinearLayout.LayoutParams(dp(context, 5), dp(context, 36)));
    TextView name = new TextView(context);
    name.setText(entry.courseName);
    name.setTextColor(ContextCompat.getColor(context, R.color.settings_text));
    name.setTextSize(22);
    name.setTypeface(null, Typeface.BOLD);
    name.setClickable(true);
    name.setFocusable(true);
    name.setContentDescription(
        entry.courseName + " · " + context.getString(R.string.home_course_copy_name));
    name.setOnClickListener(view -> callbacks.onCopyName(entry));
    LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1f);
    nameParams.leftMargin = dp(context, 12);
    heading.addView(name, nameParams);
    if (entry.weekNumber != style.renderedWeekNumber) {
      TextView badge = new TextView(context);
      badge.setText(R.string.home_non_current_week);
      badge.setTextColor(style.mutedColor);
      badge.setTextSize(11);
      badge.setBackground(createRoundedColorBackground(style.badgeColor, dp(context, 8), null));
      badge.setPadding(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 4));
      heading.addView(badge);
    }
    content.addView(heading);

    addCourseDetailRow(
        context,
        content,
        R.drawable.ic_calendar,
        context.getString(R.string.home_course_details_weeks, formatEntryWeekRange(entry)),
        style);
    String time = formatEntryTime(entry);
    if (!time.isEmpty()) {
      addCourseDetailRow(
          context,
          content,
          R.drawable.ic_schedule,
          context.getString(R.string.home_course_details_time, time),
          style);
    }
    if (hasText(entry.teacher)) {
      addCourseDetailRow(
          context,
          content,
          R.drawable.ic_person,
          context.getString(R.string.home_course_details_teacher, entry.teacher),
          style);
    }
    if (hasText(entry.location)) {
      addCourseDetailRow(
          context,
          content,
          R.drawable.ic_location,
          context.getString(R.string.home_course_details_location, entry.location),
          style);
    }
    if (hasText(entry.remarks)) {
      addCourseDetailRow(
          context,
          content,
          R.drawable.ic_note,
          context.getString(R.string.home_course_details_remarks, entry.remarks),
          style);
    }
    MaterialButton copyInfo = new MaterialButton(context);
    copyInfo.setText(R.string.home_course_copy_info);
    copyInfo.setAllCaps(false);
    copyInfo.setTextSize(14);
    copyInfo.setTextColor(style.textColor);
    copyInfo.setBackgroundTintList(ColorStateList.valueOf(style.surfaceColor));
    copyInfo.setCornerRadius(dp(context, 14));
    copyInfo.setOnClickListener(view -> callbacks.onCopyInfo(entry));
    LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(-1, dp(context, 42));
    copyParams.topMargin = dp(context, 8);
    content.addView(copyInfo, copyParams);
    card.addView(content);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
    params.bottomMargin = dp(context, 10);
    card.setLayoutParams(params);
    return card;
  }

  private void addCourseDetailRow(
      Context context, LinearLayout parent, int iconRes, String text, Style style) {
    LinearLayout row = new LinearLayout(context);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(context, 9), 0, dp(context, 9));
    ImageView icon = new ImageView(context);
    icon.setImageResource(iconRes);
    icon.setColorFilter(Color.BLACK);
    row.addView(icon, new LinearLayout.LayoutParams(dp(context, 26), dp(context, 26)));
    TextView value = new TextView(context);
    value.setText(text);
    value.setTextColor(style.textColor);
    value.setTextSize(16);
    value.setMaxLines(3);
    value.setEllipsize(TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(0, -2, 1f);
    valueParams.leftMargin = dp(context, 14);
    row.addView(value, valueParams);
    parent.addView(row);
  }

  private static boolean hasText(@Nullable String value) {
    return value != null && !value.trim().isEmpty();
  }

  private static int parseCourseColor(@Nullable String color, int fallback) {
    if (color == null || color.trim().isEmpty()) {
      return fallback;
    }
    try {
      return Color.parseColor(color);
    } catch (IllegalArgumentException error) {
      return fallback;
    }
  }

  private static GradientDrawable createRoundedColorBackground(
      int color, int radiusDp, @Nullable float[] radii) {
    GradientDrawable background = new GradientDrawable();
    background.setColor(color);
    if (radii == null) {
      background.setCornerRadius(radiusDp);
    } else {
      float[] scaled = radii.clone();
      for (int index = 0; index < scaled.length; index++) {
        scaled[index] *= radiusDp / 28f;
      }
      background.setCornerRadii(scaled);
    }
    return background;
  }

  private static int dp(Context context, int value) {
    return Math.round(value * context.getResources().getDisplayMetrics().density);
  }
}
