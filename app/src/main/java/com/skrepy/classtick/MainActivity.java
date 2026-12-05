package com.skrepy.classtick;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.skrepy.classtick.data.cleanup.RecycleBinWorkScheduler;
import com.skrepy.classtick.data.home.ScheduleEntry;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.ui.home.TimetableHomeUiState;
import com.skrepy.classtick.ui.home.TimetableHomeViewModel;
import com.skrepy.classtick.ui.settings.SettingsActivity;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
  private static final int TIME_COLUMN_WIDTH_DP = 32;
  private static final int HEADER_HEIGHT_DP = 46;
  private static final int PERIOD_HEIGHT_DP = 64;
  private static final String[] DEFAULT_PERIOD_TIMES = {
    "08:00–08:45",
    "08:55–09:40",
    "10:00–10:45",
    "10:55–11:40",
    "14:30–15:15",
    "15:15–16:00",
    "16:10–16:55",
    "16:55–17:40",
    "19:00–19:45",
    "19:55–20:40",
    "20:50–21:35",
    "21:35–22:20"
  };
  private static final int[] DAY_NAME_IDS = {
    R.string.home_day_1,
    R.string.home_day_2,
    R.string.home_day_3,
    R.string.home_day_4,
    R.string.home_day_5,
    R.string.home_day_6,
    R.string.home_day_7
  };

  private TextView timetableName;
  private TextView weekLabel;
  private TextView weekRange;
  private TextView previousWeek;
  private TextView nextWeek;
  private Button retryButton;
  private Button createTimetableButton;
  private LinearLayout daysContainer;
  private View emptyState;
  private TextView emptyStateMessage;
  private View errorState;
  private TextView errorMessage;
  private TimetableHomeViewModel viewModel;
  private float touchDownX;
  private int pendingWeekDirection;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    EdgeToEdge.enable(this);
    setContentView(R.layout.activity_main);
    RecycleBinWorkScheduler.enqueueDailyCleanup(this);

    timetableName = findViewById(R.id.home_timetable_name);
    weekLabel = findViewById(R.id.home_week_label);
    weekRange = findViewById(R.id.home_week_range);
    previousWeek = findViewById(R.id.home_previous_week);
    nextWeek = findViewById(R.id.home_next_week);
    retryButton = findViewById(R.id.home_retry);
    createTimetableButton = findViewById(R.id.home_create_timetable);
    daysContainer = findViewById(R.id.home_days_container);
    emptyState = findViewById(R.id.home_empty_state);
    emptyStateMessage = findViewById(R.id.home_empty_message);
    errorState = findViewById(R.id.home_error_state);
    errorMessage = findViewById(R.id.home_error_message);

    viewModel =
        new ViewModelProvider(this, TimetableHomeViewModel.factory(this))
            .get(TimetableHomeViewModel.class);
    previousWeek.setOnClickListener(
        view -> {
          pendingWeekDirection = -1;
          viewModel.previousWeek();
        });
    nextWeek.setOnClickListener(
        view -> {
          pendingWeekDirection = 1;
          viewModel.nextWeek();
        });
    weekLabel.setOnClickListener(
        view -> {
          pendingWeekDirection = 0;
          viewModel.goToCurrentWeek();
        });
    findViewById(R.id.home_days_container)
        .setOnTouchListener(
            (view, event) -> {
              if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                touchDownX = event.getX();
              } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                float deltaX = event.getX() - touchDownX;
                if (Math.abs(deltaX) >= dp(56)) {
                  pendingWeekDirection = deltaX < 0 ? 1 : -1;
                  if (deltaX < 0) {
                    viewModel.nextWeek();
                  } else {
                    viewModel.previousWeek();
                  }
                  view.performClick();
                }
              }
              return false;
            });
    retryButton.setOnClickListener(view -> viewModel.retry());
    createTimetableButton.setOnClickListener(view -> showCreateTimetableDialog());
    findViewById(R.id.home_overflow).setOnClickListener(this::showOverflowMenu);
    viewModel.getUiState().observe(this, this::render);
    viewModel.load();

    ViewCompat.setOnApplyWindowInsetsListener(
        findViewById(R.id.main),
        (v, insets) -> {
          Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
          v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
          return insets;
        });
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (viewModel != null) {
      viewModel.load();
    }
  }

  private void render(TimetableHomeUiState state) {
    daysContainer.removeAllViews();
    emptyState.setVisibility(View.GONE);
    errorState.setVisibility(View.GONE);
    retryButton.setVisibility(View.VISIBLE);
    createTimetableButton.setVisibility(View.GONE);
    previousWeek.setEnabled(false);
    nextWeek.setEnabled(false);

    if (state instanceof TimetableHomeUiState.Loading) {
      timetableName.setText(R.string.home_loading);
      weekLabel.setText(R.string.home_loading);
      weekRange.setText(R.string.home_week_range_placeholder);
      renderDays(emptyDays());
      animateWeekGrid(pendingWeekDirection);
      pendingWeekDirection = 0;
      return;
    }
    if (state instanceof TimetableHomeUiState.NoActiveTimetable) {
      timetableName.setText(R.string.home_no_active_timetable);
      weekLabel.setText(getString(R.string.home_week_label, 1, 16));
      weekRange.setText(R.string.home_week_range_placeholder);
      renderDays(emptyDays());
      animateWeekGrid(pendingWeekDirection);
      pendingWeekDirection = 0;
      return;
    }
    if (state instanceof TimetableHomeUiState.Error) {
      TimetableHomeUiState.Error error = (TimetableHomeUiState.Error) state;
      timetableName.setText(R.string.home_error_title);
      weekLabel.setText("");
      weekRange.setText(R.string.home_week_range_placeholder);
      errorMessage.setText(error.message);
      retryButton.setVisibility(error.canRetry ? View.VISIBLE : View.GONE);
      errorState.setVisibility(View.VISIBLE);
      renderDays(emptyDays());
      animateWeekGrid(pendingWeekDirection);
      pendingWeekDirection = 0;
      return;
    }

    String name;
    String startDate;
    int currentWeek;
    int totalWeeks;
    List<List<ScheduleEntry>> days;
    List<TimetablePresetPeriodEntity> presetPeriods;
    boolean isEmpty = state instanceof TimetableHomeUiState.EmptyWeek;
    if (isEmpty) {
      TimetableHomeUiState.EmptyWeek emptyWeek = (TimetableHomeUiState.EmptyWeek) state;
      name = emptyWeek.timetableName;
      startDate = emptyWeek.startDate;
      currentWeek = emptyWeek.currentWeek;
      totalWeeks = emptyWeek.totalWeeks;
      presetPeriods = emptyWeek.presetPeriods;
      days = emptyDays();
    } else {
      TimetableHomeUiState.Ready ready = (TimetableHomeUiState.Ready) state;
      name = ready.timetableName;
      startDate = ready.startDate;
      currentWeek = ready.currentWeek;
      totalWeeks = ready.totalWeeks;
      presetPeriods = ready.presetPeriods;
      days = ready.days;
    }
    timetableName.setText(name);
    weekLabel.setText(getString(R.string.home_week_label, currentWeek, totalWeeks));
    weekRange.setText(formatWeekRange(startDate, currentWeek));
    previousWeek.setEnabled(currentWeek > 1);
    nextWeek.setEnabled(currentWeek < totalWeeks);
    renderDays(days, presetPeriods);
    animateWeekGrid(pendingWeekDirection);
    pendingWeekDirection = 0;
  }

  private void animateWeekGrid(int direction) {
    daysContainer.animate().cancel();
    daysContainer.setAlpha(0.7f);
    daysContainer.setTranslationX(direction * dp(18));
    daysContainer.animate().alpha(1f).translationX(0f).setDuration(180).start();
  }

  private void showOverflowMenu(View anchor) {
    View content = LayoutInflater.from(this).inflate(R.layout.popup_home_overflow, null, false);
    PopupWindow popupWindow = new PopupWindow(content, -2, -2, true);
    popupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    popupWindow.setOutsideTouchable(true);
    popupWindow.setElevation(dp(8));
    content
        .findViewById(R.id.popup_create_timetable)
        .setOnClickListener(
            view -> {
              popupWindow.dismiss();
              showCreateTimetableDialog();
            });
    content
        .findViewById(R.id.popup_settings)
        .setOnClickListener(
            view -> {
              popupWindow.dismiss();
              startActivity(new Intent(this, SettingsActivity.class));
            });
    popupWindow.showAsDropDown(anchor, 0, dp(4), Gravity.END);
  }

  private void showCreateTimetableDialog() {
    EditText input = new EditText(this);
    input.setSingleLine(true);
    input.setHint(R.string.home_create_timetable_hint);
    input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    int horizontalPadding = dp(24);
    input.setPadding(horizontalPadding, 0, horizontalPadding, 0);

    AlertDialog dialog =
        new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.home_create_timetable_title)
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    view -> {
                      String name = input.getText().toString().trim();
                      if (name.isEmpty()) {
                        input.setError(getString(R.string.home_create_timetable_required));
                        return;
                      }
                      dialog.dismiss();
                      viewModel.createTimetable(name);
                    }));
    dialog.show();
  }

  private List<List<ScheduleEntry>> emptyDays() {
    List<List<ScheduleEntry>> days = new ArrayList<>();
    for (int day = 0; day < DAY_NAME_IDS.length; day++) {
      days.add(new ArrayList<>());
    }
    return days;
  }

  private String formatWeekRange(String startDate, int currentWeek) {
    if (startDate == null || startDate.trim().isEmpty()) {
      return getString(R.string.home_week_range_placeholder);
    }
    try {
      LocalDate start = LocalDate.parse(startDate).plusWeeks(currentWeek - 1L);
      LocalDate end = start.plusDays(6);
      DateTimeFormatter formatter = DateTimeFormatter.ofPattern("M/d");
      return getString(R.string.home_week_range, start.format(formatter), end.format(formatter));
    } catch (DateTimeParseException error) {
      return getString(R.string.home_week_range_placeholder);
    }
  }

  private void renderDays(List<List<ScheduleEntry>> days) {
    renderDays(days, new ArrayList<>());
  }

  private void renderDays(
      List<List<ScheduleEntry>> days, List<TimetablePresetPeriodEntity> presetPeriods) {
    int periodCount = findPeriodCount(days, presetPeriods);
    int clockRangeRows = findClockRangeRowCount(days);
    Map<Integer, String> periodTimes = findPeriodTimes(days, presetPeriods);

    LinearLayout grid = new LinearLayout(this);
    grid.setOrientation(LinearLayout.HORIZONTAL);
    grid.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
    grid.addView(buildTimeColumn(periodCount, clockRangeRows, periodTimes));
    for (int dayIndex = 0; dayIndex < DAY_NAME_IDS.length; dayIndex++) {
      grid.addView(
          buildDayColumn(
              dayIndex + 1, days.get(dayIndex), periodCount, clockRangeRows, periodTimes));
    }
    daysContainer.addView(grid);
  }

  private View buildTimeColumn(
      int periodCount, int clockRangeRows, Map<Integer, String> periodTimes) {
    LinearLayout column = new LinearLayout(this);
    column.setOrientation(LinearLayout.VERTICAL);
    column.setLayoutParams(new LinearLayout.LayoutParams(dp(TIME_COLUMN_WIDTH_DP), -2));
    column.addView(createHeaderText(getString(R.string.home_period_header)));

    LinearLayout body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    for (int period = 1; period <= periodCount; period++) {
      TextView cell = createPeriodCell(period, periodTimes.get(period));
      body.addView(cell);
    }
    for (int row = 0; row < clockRangeRows; row++) {
      body.addView(createPeriodCell(0, null));
    }
    column.addView(body);
    return column;
  }

  private View buildDayColumn(
      int dayOfWeek,
      List<ScheduleEntry> entries,
      int periodCount,
      int clockRangeRows,
      Map<Integer, String> periodTimes) {
    LinearLayout column = new LinearLayout(this);
    column.setOrientation(LinearLayout.VERTICAL);
    column.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
    column.addView(createHeaderText(getString(DAY_NAME_IDS[dayOfWeek - 1])));

    int bodyHeight = dp((periodCount + clockRangeRows) * PERIOD_HEIGHT_DP);
    FrameLayout body = new FrameLayout(this);
    body.setLayoutParams(new LinearLayout.LayoutParams(-1, bodyHeight));
    addGridLines(body, periodCount + clockRangeRows);

    int clockRangeIndex = 0;
    for (ScheduleEntry entry : entries) {
      boolean hasPeriods = entry.startPeriod != null && entry.endPeriod != null;
      int topRow;
      int rowSpan;
      if (hasPeriods) {
        topRow = Math.max(0, entry.startPeriod - 1);
        rowSpan = Math.max(1, entry.endPeriod - entry.startPeriod + 1);
      } else {
        topRow = periodCount + clockRangeIndex++;
        rowSpan = 1;
      }
      View entryView = createGridEntryView(entry, body);
      FrameLayout.LayoutParams params =
          new FrameLayout.LayoutParams(-1, Math.max(dp(40), dp(rowSpan * PERIOD_HEIGHT_DP - 4)));
      params.topMargin = dp(topRow * PERIOD_HEIGHT_DP + 2);
      params.leftMargin = dp(2);
      params.rightMargin = dp(2);
      entryView.setLayoutParams(params);
      body.addView(entryView);
    }
    column.addView(body);
    return column;
  }

  private TextView createHeaderText(String text) {
    TextView header = new TextView(this);
    header.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(HEADER_HEIGHT_DP)));
    header.setGravity(Gravity.CENTER);
    header.setText(text);
    header.setTextColor(
        com.google.android.material.color.MaterialColors.getColor(
            this, com.google.android.material.R.attr.colorOnSurface, Color.DKGRAY));
    header.setTextSize(12);
    header.setTypeface(null, android.graphics.Typeface.BOLD);
    return header;
  }

  private TextView createPeriodCell(int period, String time) {
    TextView cell = new TextView(this);
    cell.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(PERIOD_HEIGHT_DP)));
    cell.setGravity(Gravity.CENTER);
    cell.setText(period == 0 ? "" : formatPeriodCell(period, time));
    cell.setTextColor(
        com.google.android.material.color.MaterialColors.getColor(
            this, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY));
    cell.setTextSize(11);
    return cell;
  }

  private String formatPeriodCell(int period, String time) {
    if (time == null || time.trim().isEmpty()) {
      return String.valueOf(period);
    }
    String[] parts = time.split("[–-]", -1);
    if (parts.length == 2) {
      return period + "\n" + parts[0].trim() + "\n" + parts[1].trim();
    }
    return period + "\n" + time;
  }

  private void addGridLines(FrameLayout body, int rowCount) {
    int lineColor =
        com.google.android.material.color.MaterialColors.getColor(
            this, com.google.android.material.R.attr.colorOutlineVariant, Color.LTGRAY);
    for (int row = 0; row <= rowCount; row++) {
      View line = new View(this);
      line.setBackgroundColor(lineColor);
      FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, 1);
      params.topMargin = dp(row * PERIOD_HEIGHT_DP);
      body.addView(line, params);
    }
  }

  private View createGridEntryView(ScheduleEntry entry, ViewGroup parent) {
    MaterialCardView card =
        (MaterialCardView)
            LayoutInflater.from(this).inflate(R.layout.item_schedule_entry, parent, false);
    int backgroundColor = parseCourseColor(entry.color);
    card.setCardBackgroundColor(backgroundColor);
    card.setRadius(dp(8));
    card.setCardElevation(dp(2));
    card.setStrokeWidth(0);
    card.setContentPadding(dp(6), dp(6), dp(6), dp(6));

    int textColor = contrastingTextColor(backgroundColor);
    TextView courseName = card.findViewById(R.id.entry_course_name);
    courseName.setText(entry.courseName);
    courseName.setTextColor(textColor);
    courseName.setTextSize(12);
    courseName.setMaxLines(4);
    courseName.setEllipsize(TextUtils.TruncateAt.END);

    TextView time = card.findViewById(R.id.entry_time);
    String detail = entry.periodLabel != null ? entry.periodLabel : entry.displayTime;
    if (detail == null) {
      time.setVisibility(View.GONE);
    } else {
      time.setText(detail);
      time.setTextColor(textColor);
      time.setTextSize(10);
      time.setMaxLines(2);
      time.setEllipsize(TextUtils.TruncateAt.END);
    }

    TextView location = card.findViewById(R.id.entry_location);
    if (entry.location == null) {
      location.setVisibility(View.GONE);
    } else {
      location.setText(entry.location);
      location.setTextColor(textColor);
      location.setTextSize(10);
      location.setMaxLines(2);
      location.setEllipsize(TextUtils.TruncateAt.END);
    }
    return card;
  }

  private int findPeriodCount(
      List<List<ScheduleEntry>> days, List<TimetablePresetPeriodEntity> presetPeriods) {
    int maxPeriod = presetPeriods.isEmpty() ? DEFAULT_PERIOD_TIMES.length : presetPeriods.size();
    for (List<ScheduleEntry> entries : days) {
      for (ScheduleEntry entry : entries) {
        if (entry.endPeriod != null) {
          maxPeriod = Math.max(maxPeriod, entry.endPeriod);
        }
      }
    }
    return maxPeriod;
  }

  private int findClockRangeRowCount(List<List<ScheduleEntry>> days) {
    int maxCount = 0;
    for (List<ScheduleEntry> entries : days) {
      int count = 0;
      for (ScheduleEntry entry : entries) {
        if (entry.startPeriod == null || entry.endPeriod == null) {
          count++;
        }
      }
      maxCount = Math.max(maxCount, count);
    }
    return maxCount;
  }

  private Map<Integer, String> findPeriodTimes(
      List<List<ScheduleEntry>> days, List<TimetablePresetPeriodEntity> presetPeriods) {
    Map<Integer, String> periodTimes = new HashMap<>();
    if (presetPeriods.isEmpty()) {
      for (int period = 1; period <= DEFAULT_PERIOD_TIMES.length; period++) {
        periodTimes.put(period, DEFAULT_PERIOD_TIMES[period - 1]);
      }
    } else {
      for (TimetablePresetPeriodEntity period : presetPeriods) {
        periodTimes.put(period.number, period.startTime + "–" + period.endTime);
      }
    }
    for (List<ScheduleEntry> entries : days) {
      for (ScheduleEntry entry : entries) {
        if (entry.startPeriod != null && entry.displayTime != null) {
          periodTimes.putIfAbsent(entry.startPeriod, entry.displayTime);
        }
      }
    }
    return periodTimes;
  }

  private int parseCourseColor(String color) {
    if (color == null) {
      return com.google.android.material.color.MaterialColors.getColor(
          this, com.google.android.material.R.attr.colorPrimary, Color.GRAY);
    }
    try {
      return Color.parseColor(color);
    } catch (IllegalArgumentException error) {
      return com.google.android.material.color.MaterialColors.getColor(
          this, com.google.android.material.R.attr.colorPrimary, Color.GRAY);
    }
  }

  private int contrastingTextColor(int backgroundColor) {
    double luminance =
        (0.299 * Color.red(backgroundColor)
                + 0.587 * Color.green(backgroundColor)
                + 0.114 * Color.blue(backgroundColor))
            / 255;
    return luminance > 0.62 ? Color.BLACK : Color.WHITE;
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
