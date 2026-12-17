package com.skrepy.classtick.ui.home;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import com.google.android.material.card.MaterialCardView;
import com.skrepy.classtick.R;
import com.skrepy.classtick.data.home.ScheduleEntry;
import com.skrepy.classtick.data.local.BuiltInPeriodDefinitions;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TimetableHomeRenderer {
  public static final int DAY_COUNT = 7;
  private static final int TIME_COLUMN_WIDTH_DP = 36;
  private static final int HEADER_HEIGHT_DP = 46;
  private static final int PERIOD_HEIGHT_DP = 64;
  private static final int ENTRY_INSET_DP = 1;
  private static final int ENTRY_HEIGHT_INSET_DP = 2;
  private static final float ENTRY_TITLE_TEXT_SIZE_SP = 11f;
  private static final float ENTRY_DETAIL_TEXT_SIZE_SP = 9f;
  private static final int[] DAY_NAME_IDS = {
    R.string.home_day_1,
    R.string.home_day_2,
    R.string.home_day_3,
    R.string.home_day_4,
    R.string.home_day_5,
    R.string.home_day_6,
    R.string.home_day_7
  };

  private final Context context;
  private final float density;

  public TimetableHomeRenderer(Context context) {
    this.context = context;
    density = context.getResources().getDisplayMetrics().density;
  }

  public void render(
      HomeRenderInput input, ViewGroup daysContainer, HomeRenderCallbacks callbacks) {
    if (input.state == RenderState.ERROR) {
      if (input.errorMessage != null) callbacks.onError(input.errorMessage, input.canRetry);
      return;
    }
    if (input.state == RenderState.EMPTY) {
      callbacks.onEmpty();
      return;
    }
    List<List<ScheduleEntry>> days = input.days;
    int periodCount = findPeriodCount(days, input.presetPeriods);
    Map<Integer, String> periodTimes = findPeriodTimes(days, input.presetPeriods);
    int clockRangeRows = findClockRangeRowCount(days, periodCount, periodTimes);
    LinearLayout grid = new LinearLayout(context);
    grid.setOrientation(LinearLayout.HORIZONTAL);
    grid.setLayoutParams(new FrameLayout.LayoutParams(-1, -2));
    grid.addView(buildTimeColumn(periodCount, clockRangeRows, periodTimes, input));
    for (int dayIndex = 0; dayIndex < DAY_COUNT; dayIndex++) {
      grid.addView(
          buildDayColumn(
              dayIndex + 1,
              days.get(dayIndex),
              periodCount,
              clockRangeRows,
              periodTimes,
              input,
              callbacks));
    }
    daysContainer.addView(grid);
  }

  private View buildTimeColumn(
      int periodCount,
      int clockRangeRows,
      Map<Integer, String> periodTimes,
      HomeRenderInput input) {
    LinearLayout column = new LinearLayout(context);
    column.setOrientation(LinearLayout.VERTICAL);
    column.setLayoutParams(new LinearLayout.LayoutParams(dp(TIME_COLUMN_WIDTH_DP), -2));
    column.addView(createHeaderText(context.getString(R.string.home_period_header)));
    LinearLayout body = new LinearLayout(context);
    body.setOrientation(LinearLayout.VERTICAL);
    for (int period = 1; period <= periodCount; period++)
      body.addView(createPeriodCell(period, periodTimes.get(period), input.showPeriodTimes));
    for (int row = 0; row < clockRangeRows; row++)
      body.addView(createPeriodCell(0, null, input.showPeriodTimes));
    column.addView(body);
    return column;
  }

  private View buildDayColumn(
      int dayOfWeek,
      List<ScheduleEntry> entries,
      int periodCount,
      int clockRangeRows,
      Map<Integer, String> periodTimes,
      HomeRenderInput input,
      HomeRenderCallbacks callbacks) {
    LinearLayout column = new LinearLayout(context);
    column.setOrientation(LinearLayout.VERTICAL);
    column.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
    TextView header = createHeaderText(formatDayHeader(dayOfWeek, input));
    header.setTypeface(null, Typeface.NORMAL);
    if (input.weekStartDate != null) {
      try {
        java.time.LocalDate date =
            java.time.LocalDate.parse(input.weekStartDate).plusDays(dayOfWeek - 1L);
        if (date.equals(java.time.LocalDate.now())) header.setTypeface(null, Typeface.BOLD);
      } catch (java.time.format.DateTimeParseException ignored) {
      }
    }
    column.addView(header);
    FrameLayout body = new FrameLayout(context);
    body.setLayoutParams(
        new LinearLayout.LayoutParams(-1, dp((periodCount + clockRangeRows) * PERIOD_HEIGHT_DP)));
    addGridLines(body, periodCount + clockRangeRows);
    int clockRangeIndex = 0;
    List<EntryLayout> layouts = new ArrayList<>();
    for (ScheduleEntry entry : entries) {
      boolean hasPeriods = entry.startPeriod != null && entry.endPeriod != null;
      int topOffsetDp;
      int heightDp;
      if (hasPeriods) {
        int topRow = Math.max(0, entry.startPeriod - 1);
        int rowSpan = Math.max(1, entry.endPeriod - entry.startPeriod + 1);
        topOffsetDp = topRow * PERIOD_HEIGHT_DP;
        heightDp = rowSpan * PERIOD_HEIGHT_DP - ENTRY_HEIGHT_INSET_DP;
      } else {
        ClockRangePlacement placement = findClockRangePlacement(entry, periodCount, periodTimes);
        if (placement != null) {
          topOffsetDp = placement.topOffsetDp;
          heightDp = placement.heightDp - ENTRY_HEIGHT_INSET_DP;
        } else {
          topOffsetDp = (periodCount + clockRangeIndex++) * PERIOD_HEIGHT_DP;
          heightDp = PERIOD_HEIGHT_DP - ENTRY_HEIGHT_INSET_DP;
        }
      }
      layouts.add(new EntryLayout(entry, topOffsetDp, heightDp));
    }
    for (EntryGroupLayout group : groupOverlappingEntries(layouts)) {
      View entryView = createGridEntryView(group, input, callbacks, body);
      EntryWeekGeometry.Geometry geometry = group.geometryForWeek(input.currentWeek);
      FrameLayout.LayoutParams params =
          new FrameLayout.LayoutParams(-1, Math.max(dp(1), dp(geometry.height)));
      params.topMargin = dp(geometry.topOffset + ENTRY_INSET_DP);
      params.leftMargin = dp(ENTRY_INSET_DP);
      params.rightMargin = dp(ENTRY_INSET_DP);
      body.addView(entryView, params);
    }
    column.addView(body);
    return column;
  }

  private TextView createHeaderText(String text) {
    TextView header = new TextView(context);
    header.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(HEADER_HEIGHT_DP)));
    header.setGravity(Gravity.CENTER);
    header.setText(text);
    header.setTextColor(Color.BLACK);
    header.setTextSize(12);
    header.setTypeface(null, Typeface.BOLD);
    return header;
  }

  private TextView createPeriodCell(int period, String time, boolean showPeriodTimes) {
    TextView cell = new TextView(context);
    cell.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(PERIOD_HEIGHT_DP)));
    cell.setGravity(Gravity.CENTER);
    cell.setText(period == 0 ? "" : formatPeriodCell(period, time, showPeriodTimes));
    cell.setTextColor(Color.BLACK);
    cell.setTextSize(11);
    return cell;
  }

  private String formatPeriodCell(int period, String time, boolean showPeriodTimes) {
    if (!showPeriodTimes || time == null || time.trim().isEmpty()) return String.valueOf(period);
    String[] parts = time.split("[–-]", -1);
    return parts.length == 2
        ? period + "\n" + parts[0].trim() + "\n" + parts[1].trim()
        : period + "\n" + time;
  }

  private String formatDayHeader(int dayOfWeek, HomeRenderInput input) {
    String dayName = context.getString(DAY_NAME_IDS[dayOfWeek - 1]);
    if (!input.showDayNumbers || input.weekStartDate == null) return dayName;
    try {
      java.time.LocalDate date =
          java.time.LocalDate.parse(input.weekStartDate).plusDays(dayOfWeek - 1L);
      return dayName + "\n" + date.getDayOfMonth();
    } catch (java.time.format.DateTimeParseException ignored) {
      return dayName;
    }
  }

  private void addGridLines(FrameLayout body, int rowCount) {
    int lineColor =
        ColorUtils.blendARGB(
            ContextCompat.getColor(context, R.color.settings_background),
            ContextCompat.getColor(context, R.color.settings_muted),
            0.35f);
    for (int row = 0; row <= rowCount; row++) {
      View line = new View(context);
      line.setBackgroundColor(lineColor);
      FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, 1);
      params.topMargin = dp(row * PERIOD_HEIGHT_DP);
      body.addView(line, params);
    }
  }

  private View createGridEntryView(
      EntryGroupLayout group,
      HomeRenderInput input,
      HomeRenderCallbacks callbacks,
      ViewGroup parent) {
    ScheduleEntry entry = group.representative(input.currentWeek);
    MaterialCardView card =
        (MaterialCardView)
            LayoutInflater.from(context).inflate(R.layout.item_schedule_entry, parent, false);
    boolean nonCurrentWeek = entry.weekNumber != input.currentWeek;
    int rawBackgroundColor = parseCourseColor(entry.color);
    int backgroundColor =
        nonCurrentWeek
            ? ColorUtils.blendARGB(
                rawBackgroundColor,
                ContextCompat.getColor(context, R.color.settings_background),
                0.62f)
            : rawBackgroundColor;
    card.setCardBackgroundColor(backgroundColor);
    card.setAlpha(1f);
    card.setRadius(dp(8));
    card.setCardElevation(dp(2));
    card.setStrokeWidth(dp(1));
    card.setContentPadding(dp(5), dp(5), dp(5), dp(5));
    card.setClickable(true);
    card.setFocusable(true);
    card.setOnClickListener(view -> callbacks.onCourseClick(group.entries));
    int textColor = Color.WHITE;
    card.setStrokeColor(
        ColorStateList.valueOf(
            ColorUtils.setAlphaComponent(Color.WHITE, nonCurrentWeek ? 82 : 168)));
    TextView courseName = card.findViewById(R.id.entry_course_name);
    courseName.setText(entry.courseName);
    courseName.setTextColor(textColor);
    courseName.setTextSize(ENTRY_TITLE_TEXT_SIZE_SP);
    courseName.setMaxLines(CourseMeetingEntity.MODE_CLOCK_RANGE.equals(entry.timeMode) ? 6 : 4);
    courseName.setEllipsize(TextUtils.TruncateAt.END);
    TextView category = card.findViewById(R.id.entry_category);
    if (input.showCourseCategory && hasText(entry.category)) {
      category.setVisibility(View.VISIBLE);
      category.setText(entry.category);
      category.setTextColor(textColor);
      category.setMaxLines(2);
      category.setEllipsize(TextUtils.TruncateAt.END);
      category.setBackground(createBadgeBackground(textColor));
    } else category.setVisibility(View.GONE);
    LinearLayout textContent = card.findViewById(R.id.entry_text_content);
    if (textContent != null)
      textContent.setPadding(
          textContent.getPaddingLeft(),
          textContent.getPaddingTop(),
          textContent.getPaddingRight(),
          dp(nonCurrentWeek || group.entries.size() > 1 ? 18 : 2));
    TextView time = card.findViewById(R.id.entry_time);
    String detail =
        CourseBlockDisplayRules.formatTime(
            entry.timeMode, entry.periodLabel, entry.displayTime, entry.startTime, entry.endTime);
    if (detail == null) time.setVisibility(View.GONE);
    else {
      time.setText(detail.replace('–', '\n'));
      time.setTextColor(textColor);
      time.setTextSize(ENTRY_DETAIL_TEXT_SIZE_SP);
      time.setMaxLines(2);
      time.setEllipsize(null);
    }
    TextView location = card.findViewById(R.id.entry_location);
    String locationText = CourseBlockDisplayRules.formatLocation(entry.location);
    if (locationText.isEmpty()) location.setVisibility(View.GONE);
    else {
      location.setText(locationText);
      location.setTextColor(textColor);
      location.setTextSize(ENTRY_DETAIL_TEXT_SIZE_SP);
      location.setMaxLines(2);
      location.setEllipsize(TextUtils.TruncateAt.END);
    }
    TextView weekBadge = card.findViewById(R.id.entry_week_badge);
    if (nonCurrentWeek) {
      weekBadge.setVisibility(View.VISIBLE);
      weekBadge.setTextColor(Color.WHITE);
      weekBadge.setBackground(createBadgeBackground(Color.WHITE));
    } else weekBadge.setVisibility(View.GONE);
    ImageView conflictCorner = card.findViewById(R.id.entry_conflict_corner);
    if (group.entries.size() > 1) {
      conflictCorner.setVisibility(View.VISIBLE);
      conflictCorner.setColorFilter(ColorUtils.setAlphaComponent(Color.WHITE, 32));
    } else conflictCorner.setVisibility(View.GONE);
    card.setContentDescription(
        group.entries.size() > 1
            ? context.getString(R.string.home_course_conflict_content_description, entry.courseName)
            : entry.courseName);
    return card;
  }

  private int findPeriodCount(
      List<List<ScheduleEntry>> days, List<TimetablePresetPeriodEntity> presetPeriods) {
    int maxPeriod =
        presetPeriods.isEmpty()
            ? BuiltInPeriodDefinitions.PERIOD_TIMES.size()
            : presetPeriods.size();
    for (List<ScheduleEntry> entries : days)
      for (ScheduleEntry entry : entries)
        if (entry.endPeriod != null) maxPeriod = Math.max(maxPeriod, entry.endPeriod);
    return maxPeriod;
  }

  private int findClockRangeRowCount(
      List<List<ScheduleEntry>> days, int periodCount, Map<Integer, String> periodTimes) {
    int maxCount = 0;
    for (List<ScheduleEntry> entries : days) {
      int count = 0;
      for (ScheduleEntry entry : entries)
        if ((entry.startPeriod == null || entry.endPeriod == null)
            && findClockRangePlacement(entry, periodCount, periodTimes) == null) count++;
      maxCount = Math.max(maxCount, count);
    }
    return maxCount;
  }

  private Map<Integer, String> findPeriodTimes(
      List<List<ScheduleEntry>> days, List<TimetablePresetPeriodEntity> presetPeriods) {
    Map<Integer, String> periodTimes = new HashMap<>();
    if (presetPeriods.isEmpty())
      for (int period = 1; period <= BuiltInPeriodDefinitions.PERIOD_TIMES.size(); period++)
        periodTimes.put(period, BuiltInPeriodDefinitions.PERIOD_TIMES.get(period - 1));
    else
      for (TimetablePresetPeriodEntity period : presetPeriods)
        periodTimes.put(period.number, period.startTime + "–" + period.endTime);
    for (List<ScheduleEntry> entries : days)
      for (ScheduleEntry entry : entries)
        if (entry.startPeriod != null && entry.displayTime != null)
          periodTimes.putIfAbsent(entry.startPeriod, entry.displayTime);
    return periodTimes;
  }

  @Nullable
  private ClockRangePlacement findClockRangePlacement(
      ScheduleEntry entry, int periodCount, Map<Integer, String> periodTimes) {
    if (entry.startTime == null || entry.endTime == null || periodCount <= 0) return null;
    int startMinutes = parseClockMinutes(entry.startTime),
        endMinutes = parseClockMinutes(entry.endTime);
    if (startMinutes < 0 || endMinutes <= startMinutes) return null;
    int first = -1, last = -1;
    for (int period = 1; period <= periodCount; period++) {
      int[] range = parsePeriodRange(periodTimes.get(period));
      if (range == null) continue;
      if (first < 0 && range[1] > startMinutes) first = period;
      if (range[0] < endMinutes) last = period;
    }
    if (first < 0) first = periodCount;
    if (last < first) last = first;
    int[] firstRange = parsePeriodRange(periodTimes.get(first)),
        lastRange = parsePeriodRange(periodTimes.get(last));
    if (firstRange == null || lastRange == null) return null;
    float topPosition = first - 1;
    if (startMinutes >= firstRange[0] && startMinutes < firstRange[1])
      topPosition += (startMinutes - firstRange[0]) / (float) (firstRange[1] - firstRange[0]);
    float bottomPosition = last;
    if (endMinutes > lastRange[0] && endMinutes <= lastRange[1])
      bottomPosition =
          last - 1 + (endMinutes - lastRange[0]) / (float) (lastRange[1] - lastRange[0]);
    if (bottomPosition <= topPosition) bottomPosition = topPosition + (1f / PERIOD_HEIGHT_DP);
    return new ClockRangePlacement(
        Math.round(topPosition * PERIOD_HEIGHT_DP),
        Math.max(1, Math.round((bottomPosition - topPosition) * PERIOD_HEIGHT_DP)));
  }

  @Nullable
  private int[] parsePeriodRange(@Nullable String value) {
    if (value == null) return null;
    String[] parts = value.split("[–-]", -1);
    if (parts.length != 2) return null;
    int start = parseClockMinutes(parts[0].trim()), end = parseClockMinutes(parts[1].trim());
    return start < 0 || end <= start ? null : new int[] {start, end};
  }

  private int parseClockMinutes(@Nullable String value) {
    if (value == null || !value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) return -1;
    return Integer.parseInt(value.substring(0, 2)) * 60 + Integer.parseInt(value.substring(3, 5));
  }

  private List<EntryGroupLayout> groupOverlappingEntries(List<EntryLayout> layouts) {
    layouts.sort(
        (left, right) -> {
          int topCompare = Integer.compare(left.topOffsetDp, right.topOffsetDp);
          return topCompare != 0
              ? topCompare
              : Integer.compare(right.bottomOffsetDp(), left.bottomOffsetDp());
        });
    List<EntryGroupLayout> groups = new ArrayList<>();
    EntryGroupLayout current = null;
    for (EntryLayout layout : layouts) {
      if (current == null || layout.topOffsetDp >= current.bottomOffsetDp) {
        current = new EntryGroupLayout();
        groups.add(current);
      }
      current.entries.add(layout.entry);
      current.layouts.add(layout);
      current.topOffsetDp = Math.min(current.topOffsetDp, layout.topOffsetDp);
      current.bottomOffsetDp = Math.max(current.bottomOffsetDp, layout.bottomOffsetDp());
    }
    for (EntryGroupLayout group : groups)
      group.heightDp = Math.max(1, group.bottomOffsetDp - group.topOffsetDp);
    return groups;
  }

  private GradientDrawable createBadgeBackground(int textColor) {
    GradientDrawable background = new GradientDrawable();
    background.setColor(ColorUtils.setAlphaComponent(textColor, 42));
    background.setCornerRadius(dp(6));
    return background;
  }

  private int parseCourseColor(String color) {
    int fallback = ContextCompat.getColor(context, R.color.settings_accent);
    if (color == null) return fallback;
    try {
      return Color.parseColor(color);
    } catch (IllegalArgumentException ignored) {
      return fallback;
    }
  }

  private boolean hasText(@Nullable String value) {
    return value != null && !value.trim().isEmpty();
  }

  private int dp(int value) {
    return Math.round(value * density);
  }

  public enum RenderState {
    LOADING,
    EMPTY,
    EMPTY_WEEK,
    ERROR,
    READY
  }

  public interface HomeRenderCallbacks {
    void onCourseClick(List<ScheduleEntry> entries);

    default void onEmpty() {}

    default void onError(String message, boolean canRetry) {}
  }

  public static final class HomeRenderInput {
    public final RenderState state;
    public final String timetableName;
    @Nullable public final String weekStartDate;
    public final int currentWeek;
    public final int totalWeeks;
    public final List<List<ScheduleEntry>> days;
    public final List<TimetablePresetPeriodEntity> presetPeriods;
    public final boolean showPeriodTimes;
    public final boolean showDayNumbers;
    public final boolean showCourseCategory;
    @Nullable public final String errorMessage;
    public final boolean canRetry;

    public HomeRenderInput(
        RenderState state,
        String timetableName,
        @Nullable String weekStartDate,
        int currentWeek,
        int totalWeeks,
        List<List<ScheduleEntry>> days,
        List<TimetablePresetPeriodEntity> presetPeriods,
        boolean showPeriodTimes,
        boolean showDayNumbers,
        boolean showCourseCategory) {
      this(
          state,
          timetableName,
          weekStartDate,
          currentWeek,
          totalWeeks,
          days,
          presetPeriods,
          showPeriodTimes,
          showDayNumbers,
          showCourseCategory,
          null,
          false);
    }

    public HomeRenderInput(
        RenderState state,
        String timetableName,
        @Nullable String weekStartDate,
        int currentWeek,
        int totalWeeks,
        List<List<ScheduleEntry>> days,
        List<TimetablePresetPeriodEntity> presetPeriods,
        boolean showPeriodTimes,
        boolean showDayNumbers,
        boolean showCourseCategory,
        @Nullable String errorMessage,
        boolean canRetry) {
      this.state = state;
      this.timetableName = timetableName;
      this.weekStartDate = weekStartDate;
      this.currentWeek = currentWeek;
      this.totalWeeks = totalWeeks;
      List<List<ScheduleEntry>> copiedDays = new ArrayList<>();
      for (List<ScheduleEntry> day : days)
        copiedDays.add(Collections.unmodifiableList(new ArrayList<>(day)));
      while (copiedDays.size() < DAY_COUNT) copiedDays.add(Collections.emptyList());
      this.days = Collections.unmodifiableList(copiedDays);
      this.presetPeriods = Collections.unmodifiableList(new ArrayList<>(presetPeriods));
      this.showPeriodTimes = showPeriodTimes;
      this.showDayNumbers = showDayNumbers;
      this.showCourseCategory = showCourseCategory;
      this.errorMessage = errorMessage;
      this.canRetry = canRetry;
    }
  }

  private static final class ClockRangePlacement {
    final int topOffsetDp;
    final int heightDp;

    ClockRangePlacement(int topOffsetDp, int heightDp) {
      this.topOffsetDp = topOffsetDp;
      this.heightDp = heightDp;
    }
  }

  private static final class EntryLayout {
    final ScheduleEntry entry;
    final int topOffsetDp;
    final int heightDp;

    EntryLayout(ScheduleEntry entry, int topOffsetDp, int heightDp) {
      this.entry = entry;
      this.topOffsetDp = topOffsetDp;
      this.heightDp = heightDp;
    }

    int bottomOffsetDp() {
      return topOffsetDp + heightDp + ENTRY_HEIGHT_INSET_DP;
    }
  }

  private static final class EntryGroupLayout {
    final List<ScheduleEntry> entries = new ArrayList<>();
    final List<EntryLayout> layouts = new ArrayList<>();
    int topOffsetDp = Integer.MAX_VALUE;
    int bottomOffsetDp;
    int heightDp;

    EntryWeekGeometry.Geometry geometryForWeek(int weekNumber) {
      List<EntryWeekGeometry.Span> spans = new ArrayList<>();
      for (EntryLayout layout : layouts)
        spans.add(
            new EntryWeekGeometry.Span(
                layout.entry.weekNumber, layout.topOffsetDp, layout.heightDp));
      EntryWeekGeometry.Geometry geometry = EntryWeekGeometry.forWeek(spans, weekNumber);
      return new EntryWeekGeometry.Geometry(
          geometry.topOffset, geometry.height + ENTRY_HEIGHT_INSET_DP);
    }

    ScheduleEntry representative(int currentWeek) {
      for (ScheduleEntry entry : entries) if (entry.weekNumber == currentWeek) return entry;
      return entries.get(0);
    }
  }
}
