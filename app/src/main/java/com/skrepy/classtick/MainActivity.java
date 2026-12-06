package com.skrepy.classtick;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.skrepy.classtick.data.cleanup.RecycleBinWorkScheduler;
import com.skrepy.classtick.data.home.ScheduleEntry;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
import com.skrepy.classtick.ui.home.CourseBlockDisplayRules;
import com.skrepy.classtick.ui.home.EntryWeekGeometry;
import com.skrepy.classtick.ui.home.TimetableHomeUiState;
import com.skrepy.classtick.ui.home.TimetableHomeViewModel;
import com.skrepy.classtick.ui.home.WeekSwipeGesture;
import com.skrepy.classtick.ui.settings.SettingsActivity;
import com.skrepy.classtick.ui.settings.TimetableManagerActivity;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
  private static final int TIME_COLUMN_WIDTH_DP = 36;
  private static final int HEADER_HEIGHT_DP = 46;
  private static final int PERIOD_HEIGHT_DP = 64;
  private static final int ENTRY_INSET_DP = 1;
  private static final int ENTRY_HEIGHT_INSET_DP = 2;
  private static final float ENTRY_TITLE_TEXT_SIZE_SP = 11f;
  private static final float ENTRY_DETAIL_TEXT_SIZE_SP = 9f;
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
  private FrameLayout daysContainer;
  private View emptyState;
  private TextView emptyStateMessage;
  private View errorState;
  private TextView errorMessage;
  private View showAllCoursesButton;
  private ImageView backgroundImage;
  private View mainRoot;
  private SchedulePreferencesStore preferencesStore;
  private TimetableHomeViewModel viewModel;
  private boolean showAllCourses;
  private boolean showPeriodTimes = true;
  private boolean showDayNumbers;
  private boolean showCourseCategory = true;
  @Nullable private String renderedWeekStartDate;
  private int backgroundBlur;
  private int backgroundOpacity = 100;
  private int themeColor;
  private int renderedWeekNumber = -1;
  private float touchDownX;
  private float touchDownY;
  private boolean swipeEligible;
  private boolean trackingHorizontalSwipe;
  private boolean weekTransitionRunning;
  private boolean swipeChildCancelled;
  private int pendingWeekDirection;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    EdgeToEdge.enable(this);
    setContentView(R.layout.activity_main);
    mainRoot = findViewById(R.id.main_root);
    androidx.core.view.WindowCompat.getInsetsController(getWindow(), mainRoot)
        .setAppearanceLightStatusBars(true);
    androidx.core.view.WindowCompat.getInsetsController(getWindow(), mainRoot)
        .setAppearanceLightNavigationBars(true);
    getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.settings_background));
    getWindow().setNavigationBarColor(ContextCompat.getColor(this, R.color.settings_background));
    RecycleBinWorkScheduler.enqueueDailyCleanup(this);

    timetableName = findViewById(R.id.home_timetable_name);
    weekLabel = findViewById(R.id.home_week_label);
    weekRange = findViewById(R.id.home_week_range);
    previousWeek = findViewById(R.id.home_previous_week);
    nextWeek = findViewById(R.id.home_next_week);
    weekLabel.setTextColor(Color.BLACK);
    weekRange.setTextColor(Color.BLACK);
    previousWeek.setTextColor(Color.BLACK);
    nextWeek.setTextColor(Color.BLACK);
    retryButton = findViewById(R.id.home_retry);
    createTimetableButton = findViewById(R.id.home_create_timetable);
    daysContainer = findViewById(R.id.home_days_container);
    emptyState = findViewById(R.id.home_empty_state);
    emptyStateMessage = findViewById(R.id.home_empty_message);
    errorState = findViewById(R.id.home_error_state);
    errorMessage = findViewById(R.id.home_error_message);
    showAllCoursesButton = findViewById(R.id.home_show_all_courses);
    backgroundImage = findViewById(R.id.home_background_image);
    preferencesStore = new SchedulePreferencesStore(this);
    loadInterfaceSettings();

    viewModel =
        new ViewModelProvider(this, TimetableHomeViewModel.factory(this))
            .get(TimetableHomeViewModel.class);
    showAllCourses = viewModel.isShowingAllCourses();
    updateShowAllCoursesButton();
    previousWeek.setOnClickListener(
        view -> {
          pendingWeekDirection = -1;
          requestWeekChange(-1);
        });
    nextWeek.setOnClickListener(
        view -> {
          pendingWeekDirection = 1;
          requestWeekChange(1);
        });
    weekLabel.setOnClickListener(
        view -> {
          pendingWeekDirection = 0;
          viewModel.goToCurrentWeek();
        });
    retryButton.setOnClickListener(view -> viewModel.retry());
    createTimetableButton.setOnClickListener(view -> openNewTimetableEditor());
    showAllCoursesButton.setOnClickListener(
        view -> {
          showAllCourses = !showAllCourses;
          updateShowAllCoursesButton();
          viewModel.setShowAllCourses(showAllCourses);
        });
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
    loadInterfaceSettings();
    if (viewModel != null) {
      viewModel.load();
    }
  }

  @Override
  public boolean dispatchTouchEvent(MotionEvent event) {
    int action = event.getActionMasked();
    boolean wasTracking = trackingHorizontalSwipe;
    boolean swipeHandled = handleWeekSwipeTouch(daysContainer, event);
    boolean isTracking = trackingHorizontalSwipe;
    if (action == MotionEvent.ACTION_DOWN) {
      swipeChildCancelled = false;
    }
    if (isTracking && !swipeChildCancelled) {
      MotionEvent cancel = MotionEvent.obtain(event);
      cancel.setAction(MotionEvent.ACTION_CANCEL);
      super.dispatchTouchEvent(cancel);
      cancel.recycle();
      swipeChildCancelled = true;
    }
    if (wasTracking || isTracking || (swipeHandled && action != MotionEvent.ACTION_DOWN)) {
      if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
        swipeChildCancelled = false;
      }
      return true;
    }
    return super.dispatchTouchEvent(event);
  }

  private boolean handleWeekSwipeTouch(View view, MotionEvent event) {
    int action = event.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) {
      touchDownX = event.getRawX();
      touchDownY = event.getRawY();
      trackingHorizontalSwipe = false;
      Rect timetableBounds = new Rect();
      swipeEligible =
          !weekTransitionRunning
              && daysContainer.getGlobalVisibleRect(timetableBounds)
              && timetableBounds.contains((int) touchDownX, (int) touchDownY);
      return false;
    }
    float deltaX = event.getRawX() - touchDownX;
    float deltaY = event.getRawY() - touchDownY;
    if (action == MotionEvent.ACTION_MOVE && swipeEligible) {
      if (!trackingHorizontalSwipe
          && Math.abs(deltaY) >= dp(12)
          && Math.abs(deltaY) >= Math.abs(deltaX)) {
        swipeEligible = false;
        return false;
      }
      if (!trackingHorizontalSwipe
          && Math.abs(deltaX) >= dp(12)
          && Math.abs(deltaX) > Math.abs(deltaY)) {
        trackingHorizontalSwipe = true;
        view.getParent().requestDisallowInterceptTouchEvent(true);
      }
      if (trackingHorizontalSwipe) {
        boolean atBoundary =
            (deltaX > 0 && renderedWeekNumber == 1)
                || (deltaX < 0 && renderedWeekNumber > 0 && !nextWeek.isEnabled());
        float translation = atBoundary ? deltaX * 0.22f : deltaX;
        float limit = weekGridDistance() * 0.85f;
        daysContainer.setTranslationX(Math.max(-limit, Math.min(limit, translation)));
        return true;
      }
    }
    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
      boolean owned = trackingHorizontalSwipe;
      view.getParent().requestDisallowInterceptTouchEvent(false);
      if (owned && action == MotionEvent.ACTION_UP) {
        WeekSwipeGesture.Direction direction =
            WeekSwipeGesture.resolve(swipeEligible, deltaX, deltaY, dp(56));
        if (direction != WeekSwipeGesture.Direction.NONE) {
          int weekDirection = direction == WeekSwipeGesture.Direction.NEXT ? 1 : -1;
          boolean atBoundary =
              (weekDirection < 0 && renderedWeekNumber == 1)
                  || (weekDirection > 0 && renderedWeekNumber > 0 && !nextWeek.isEnabled());
          if (!atBoundary && daysContainer.getChildCount() > 0) {
            View currentGrid = daysContainer.getChildAt(0);
            currentGrid.setTranslationX(daysContainer.getTranslationX());
            daysContainer.setTranslationX(0f);
          }
          requestWeekChange(weekDirection);
        } else {
          daysContainer.animate().translationX(0f).setDuration(140).start();
        }
      } else if (owned) {
        daysContainer.animate().translationX(0f).setDuration(140).start();
      }
      swipeEligible = false;
      trackingHorizontalSwipe = false;
      return owned;
    }
    return trackingHorizontalSwipe;
  }

  private void loadInterfaceSettings() {
    if (preferencesStore == null) return;
    preferencesStore.readInterfaceSettings(
        new SchedulePreferencesStore.InterfaceSettingsCallback() {
          @Override
          public void onLoaded(SchedulePreferencesStore.InterfaceSettings settings) {
            runOnUiThread(
                () -> {
                  showPeriodTimes = settings.showPeriodTimes;
                  showDayNumbers = settings.showDayNumbers;
                  showCourseCategory = settings.showCourseCategory;
                  backgroundBlur = settings.backgroundBlur;
                  backgroundOpacity = settings.backgroundOpacity;
                  themeColor = parseThemeColor(settings.themeColor);
                  applyMainThemeColor();
                  applyBackground(settings.backgroundUri);
                  updateShowAllCoursesButton();
                  if (viewModel != null) viewModel.load();
                });
          }

          @Override
          public void onError(Throwable error) {}
        });
  }

  private int parseThemeColor(@Nullable String color) {
    if (color == null || color.trim().isEmpty()) {
      return ContextCompat.getColor(this, R.color.settings_accent);
    }
    try {
      return Color.parseColor(color);
    } catch (IllegalArgumentException error) {
      return ContextCompat.getColor(this, R.color.settings_accent);
    }
  }

  private void applyMainThemeColor() {
    int color =
        themeColor == 0 ? ContextCompat.getColor(this, R.color.settings_accent) : themeColor;
    int background =
        ColorUtils.blendARGB(
            ContextCompat.getColor(this, R.color.settings_background), color, 0.08f);
    if (mainRoot != null) {
      mainRoot.setBackgroundColor(background);
    }
    getWindow().setStatusBarColor(background);
    getWindow().setNavigationBarColor(background);
    int buttonBackground =
        ColorUtils.blendARGB(ContextCompat.getColor(this, R.color.settings_card), color, 0.12f);
    if (showAllCoursesButton instanceof com.google.android.material.button.MaterialButton) {
      com.google.android.material.button.MaterialButton button =
          (com.google.android.material.button.MaterialButton) showAllCoursesButton;
      button.setBackgroundTintList(ColorStateList.valueOf(buttonBackground));
      button.setIconTint(ColorStateList.valueOf(Color.BLACK));
    }
    View overflow = findViewById(R.id.home_overflow);
    if (overflow instanceof com.google.android.material.button.MaterialButton) {
      com.google.android.material.button.MaterialButton button =
          (com.google.android.material.button.MaterialButton) overflow;
      button.setBackgroundTintList(ColorStateList.valueOf(buttonBackground));
      button.setIconTint(ColorStateList.valueOf(Color.BLACK));
    }
  }

  private void applyBackground(@Nullable String uriString) {
    if (backgroundImage == null || uriString == null || uriString.trim().isEmpty()) {
      if (backgroundImage != null) {
        backgroundImage.setVisibility(View.GONE);
        backgroundImage.setImageDrawable(null);
      }
      return;
    }
    try {
      backgroundImage.setImageURI(Uri.parse(uriString));
      backgroundImage.setAlpha(backgroundOpacity / 100f);
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        float radius = backgroundBlur * getResources().getDisplayMetrics().density;
        backgroundImage.setRenderEffect(
            radius <= 0
                ? null
                : android.graphics.RenderEffect.createBlurEffect(
                    radius, radius, android.graphics.Shader.TileMode.CLAMP));
      }
      backgroundImage.setVisibility(View.VISIBLE);
    } catch (RuntimeException error) {
      backgroundImage.setVisibility(View.GONE);
      backgroundImage.setImageDrawable(null);
    }
  }

  @Override
  protected void onDestroy() {
    if (preferencesStore != null) {
      preferencesStore.close();
    }
    super.onDestroy();
  }

  private void render(TimetableHomeUiState state) {
    showAllCourses = viewModel.isShowingAllCourses();
    updateShowAllCoursesButton();
    boolean preserveTransitionGrid =
        weekTransitionRunning
            && pendingWeekDirection != 0
            && !(state instanceof TimetableHomeUiState.Loading)
            && !(state instanceof TimetableHomeUiState.NoActiveTimetable)
            && !(state instanceof TimetableHomeUiState.Error);
    if (!preserveTransitionGrid) {
      daysContainer.removeAllViews();
    }
    emptyState.setVisibility(View.GONE);
    errorState.setVisibility(View.GONE);
    retryButton.setVisibility(View.VISIBLE);
    createTimetableButton.setVisibility(View.GONE);
    previousWeek.setEnabled(false);
    nextWeek.setEnabled(false);

    if (state instanceof TimetableHomeUiState.Loading) {
      renderedWeekNumber = -1;
      renderedWeekStartDate = null;
      timetableName.setText(R.string.home_loading);
      weekLabel.setText(R.string.home_loading);
      weekRange.setText(R.string.home_week_range_placeholder);
      renderDays(emptyDays());
      animateWeekGrid(pendingWeekDirection);
      pendingWeekDirection = 0;
      return;
    }
    if (state instanceof TimetableHomeUiState.NoActiveTimetable) {
      renderedWeekNumber = -1;
      renderedWeekStartDate = null;
      timetableName.setText(R.string.home_no_active_timetable);
      weekLabel.setText(getString(R.string.home_week_label, 1, 16));
      weekRange.setText(R.string.home_week_range_placeholder);
      renderDays(emptyDays());
      animateWeekGrid(pendingWeekDirection);
      pendingWeekDirection = 0;
      return;
    }
    if (state instanceof TimetableHomeUiState.Error) {
      renderedWeekNumber = -1;
      renderedWeekStartDate = null;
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
    renderedWeekNumber = currentWeek;
    renderedWeekStartDate = weekStartDate(startDate, currentWeek);
    weekLabel.setText(getString(R.string.home_week_label, currentWeek, totalWeeks));
    int headerTextColor = Color.BLACK;
    weekLabel.setTextColor(headerTextColor);
    previousWeek.setTextColor(headerTextColor);
    nextWeek.setTextColor(headerTextColor);
    weekRange.setTextColor(headerTextColor);
    weekRange.setText(formatWeekRange(startDate, currentWeek));
    previousWeek.setEnabled(currentWeek > 1);
    nextWeek.setEnabled(currentWeek < totalWeeks);
    renderDays(days, presetPeriods);
    animateWeekGrid(pendingWeekDirection);
    pendingWeekDirection = 0;
  }

  private void requestWeekChange(int direction) {
    if (weekTransitionRunning || direction == 0) return;
    if ((direction < 0 && renderedWeekNumber == 1)
        || (direction > 0 && renderedWeekNumber > 0 && !nextWeek.isEnabled())) {
      bounceWeekBoundary(direction);
      return;
    }
    weekTransitionRunning = true;
    pendingWeekDirection = direction;
    daysContainer.animate().cancel();
    daysContainer.setTranslationX(0f);
    daysContainer.setAlpha(1f);
    if (direction < 0) {
      viewModel.previousWeek();
    } else {
      viewModel.nextWeek();
    }
  }

  private void bounceWeekBoundary(int direction) {
    weekTransitionRunning = true;
    float distance = dp(24);
    daysContainer.animate().cancel();
    daysContainer
        .animate()
        .translationX(-direction * distance)
        .setDuration(100)
        .withEndAction(
            () ->
                daysContainer
                    .animate()
                    .translationX(0f)
                    .setDuration(180)
                    .withEndAction(() -> weekTransitionRunning = false)
                    .start())
        .start();
  }

  private float weekGridDistance() {
    return Math.max(daysContainer.getWidth(), dp(240));
  }

  static boolean shouldAnimateWeekGrid(int direction) {
    return direction != 0;
  }

  private void animateWeekGrid(int direction) {
    daysContainer.animate().cancel();
    if (!shouldAnimateWeekGrid(direction)) {
      daysContainer.setAlpha(1f);
      daysContainer.setTranslationX(0f);
      weekTransitionRunning = false;
      return;
    }
    float distance = weekGridDistance();
    if (daysContainer.getChildCount() >= 2) {
      View previousGrid = daysContainer.getChildAt(0);
      View nextGrid = daysContainer.getChildAt(1);
      nextGrid.setTranslationX(direction * distance);
      nextGrid.setAlpha(1f);
      previousGrid.setAlpha(1f);
      previousGrid.animate().translationX(-direction * distance).setDuration(220).start();
      nextGrid
          .animate()
          .translationX(0f)
          .setDuration(220)
          .withEndAction(
              () -> {
                daysContainer.removeView(previousGrid);
                nextGrid.setTranslationX(0f);
                weekTransitionRunning = false;
              })
          .start();
      return;
    }
    daysContainer.setAlpha(0.72f);
    daysContainer.setTranslationX(direction == 0 ? dp(18) : direction * distance);
    daysContainer
        .animate()
        .alpha(1f)
        .translationX(0f)
        .setDuration(direction == 0 ? 180 : 220)
        .withEndAction(() -> weekTransitionRunning = false)
        .start();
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
              openNewTimetableEditor();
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

  private void updateShowAllCoursesButton() {
    if (!(showAllCoursesButton instanceof com.google.android.material.button.MaterialButton)) {
      return;
    }
    com.google.android.material.button.MaterialButton button =
        (com.google.android.material.button.MaterialButton) showAllCoursesButton;
    int activeColor = Color.BLACK;
    int color = showAllCourses ? activeColor : ColorUtils.setAlphaComponent(activeColor, 72);
    button.setIconTint(ColorStateList.valueOf(color));
    button.setSelected(showAllCourses);
    button.setContentDescription(
        getString(
            showAllCourses
                ? R.string.home_show_all_courses_on_content_description
                : R.string.home_show_all_courses_off_content_description));
  }

  private void openNewTimetableEditor() {
    Intent intent = new Intent(this, TimetableManagerActivity.class);
    intent.putExtra(TimetableManagerActivity.EXTRA_PAGE, TimetableManagerActivity.PAGE_LIST);
    intent.putExtra(TimetableManagerActivity.EXTRA_CREATE, true);
    intent.putExtra(TimetableManagerActivity.EXTRA_RETURN_TO_HOME, true);
    startActivity(intent);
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
    Map<Integer, String> periodTimes = findPeriodTimes(days, presetPeriods);
    int clockRangeRows = findClockRangeRowCount(days, periodCount, periodTimes);

    LinearLayout grid = new LinearLayout(this);
    grid.setOrientation(LinearLayout.HORIZONTAL);
    grid.setLayoutParams(new FrameLayout.LayoutParams(-1, -2));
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
    column.addView(createHeaderText(formatDayHeader(dayOfWeek)));

    int bodyHeight = dp((periodCount + clockRangeRows) * PERIOD_HEIGHT_DP);
    FrameLayout body = new FrameLayout(this);
    body.setLayoutParams(new LinearLayout.LayoutParams(-1, bodyHeight));
    addGridLines(body, periodCount + clockRangeRows);

    int clockRangeIndex = 0;
    List<EntryLayout> entryLayouts = new ArrayList<>();
    for (ScheduleEntry entry : entries) {
      boolean hasPeriods = entry.startPeriod != null && entry.endPeriod != null;
      int topRow;
      int rowSpan;
      int topOffsetDp;
      int heightDp;
      if (hasPeriods) {
        topRow = Math.max(0, entry.startPeriod - 1);
        rowSpan = Math.max(1, entry.endPeriod - entry.startPeriod + 1);
        topOffsetDp = topRow * PERIOD_HEIGHT_DP;
        heightDp = rowSpan * PERIOD_HEIGHT_DP - ENTRY_HEIGHT_INSET_DP;
      } else {
        ClockRangePlacement placement = findClockRangePlacement(entry, periodCount, periodTimes);
        if (placement != null) {
          topOffsetDp = placement.topOffsetDp;
          heightDp = placement.heightDp - ENTRY_HEIGHT_INSET_DP;
        } else {
          topRow = periodCount + clockRangeIndex++;
          rowSpan = 1;
          topOffsetDp = topRow * PERIOD_HEIGHT_DP;
          heightDp = rowSpan * PERIOD_HEIGHT_DP - ENTRY_HEIGHT_INSET_DP;
        }
      }
      entryLayouts.add(new EntryLayout(entry, topOffsetDp, heightDp));
    }
    List<EntryGroupLayout> entryGroups = groupOverlappingEntries(entryLayouts);
    for (EntryGroupLayout group : entryGroups) {
      View entryView = createGridEntryView(group, body);
      EntryWeekGeometry.Geometry geometry = group.geometryForWeek(renderedWeekNumber);
      FrameLayout.LayoutParams params =
          new FrameLayout.LayoutParams(-1, Math.max(dp(1), dp(geometry.height)));
      params.topMargin = dp(geometry.topOffset + ENTRY_INSET_DP);
      params.leftMargin = dp(ENTRY_INSET_DP);
      params.rightMargin = dp(ENTRY_INSET_DP);
      entryView.setLayoutParams(params);
      body.addView(entryView);
      group.view = entryView;
    }
    column.addView(body);
    return column;
  }

  private TextView createHeaderText(String text) {
    TextView header = new TextView(this);
    header.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(HEADER_HEIGHT_DP)));
    header.setGravity(Gravity.CENTER);
    header.setText(text);
    header.setTextColor(Color.BLACK);
    header.setTextSize(12);
    header.setTypeface(null, android.graphics.Typeface.BOLD);
    return header;
  }

  private TextView createPeriodCell(int period, String time) {
    TextView cell = new TextView(this);
    cell.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(PERIOD_HEIGHT_DP)));
    cell.setGravity(Gravity.CENTER);
    cell.setText(period == 0 ? "" : formatPeriodCell(period, time));
    cell.setTextColor(Color.BLACK);
    cell.setTextSize(11);
    return cell;
  }

  private String formatPeriodCell(int period, String time) {
    if (!showPeriodTimes) {
      return String.valueOf(period);
    }
    if (time == null || time.trim().isEmpty()) {
      return String.valueOf(period);
    }
    String[] parts = time.split("[–-]", -1);
    if (parts.length == 2) {
      return period + "\n" + parts[0].trim() + "\n" + parts[1].trim();
    }
    return period + "\n" + time;
  }

  private String formatDayHeader(int dayOfWeek) {
    String dayName = getString(DAY_NAME_IDS[dayOfWeek - 1]);
    if (!showDayNumbers || renderedWeekStartDate == null) {
      return dayName;
    }
    try {
      LocalDate date = LocalDate.parse(renderedWeekStartDate).plusDays(dayOfWeek - 1L);
      return dayName + "\n" + date.getDayOfMonth();
    } catch (DateTimeParseException error) {
      return dayName;
    }
  }

  @Nullable
  private String weekStartDate(@Nullable String startDate, int currentWeek) {
    if (startDate == null || startDate.trim().isEmpty()) {
      return null;
    }
    try {
      return LocalDate.parse(startDate).plusWeeks(currentWeek - 1L).toString();
    } catch (DateTimeParseException error) {
      return null;
    }
  }

  private void addGridLines(FrameLayout body, int rowCount) {
    int lineColor =
        ColorUtils.blendARGB(
            ContextCompat.getColor(this, R.color.settings_background),
            ContextCompat.getColor(this, R.color.settings_muted),
            0.35f);
    for (int row = 0; row <= rowCount; row++) {
      View line = new View(this);
      line.setBackgroundColor(lineColor);
      FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, 1);
      params.topMargin = dp(row * PERIOD_HEIGHT_DP);
      body.addView(line, params);
    }
  }

  private View createGridEntryView(EntryGroupLayout group, ViewGroup parent) {
    ScheduleEntry entry = group.representative(renderedWeekNumber);
    MaterialCardView card =
        (MaterialCardView)
            LayoutInflater.from(this).inflate(R.layout.item_schedule_entry, parent, false);
    boolean nonCurrentWeek = entry.weekNumber != renderedWeekNumber;
    int rawBackgroundColor = parseCourseColor(entry.color);
    int backgroundColor =
        nonCurrentWeek
            ? ColorUtils.blendARGB(
                rawBackgroundColor,
                ContextCompat.getColor(this, R.color.settings_background),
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
    card.setOnClickListener(view -> showCourseDetails(group.entries));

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
    if (showCourseCategory && hasText(entry.category)) {
      category.setVisibility(View.VISIBLE);
      category.setText(entry.category);
      category.setTextColor(textColor);
      category.setMaxLines(2);
      category.setEllipsize(TextUtils.TruncateAt.END);
      category.setBackground(createBadgeBackground(textColor));
    } else {
      category.setVisibility(View.GONE);
    }

    LinearLayout textContent = card.findViewById(R.id.entry_text_content);
    if (textContent != null) {
      int bottomPadding = nonCurrentWeek || group.entries.size() > 1 ? dp(18) : dp(2);
      textContent.setPadding(
          textContent.getPaddingLeft(),
          textContent.getPaddingTop(),
          textContent.getPaddingRight(),
          bottomPadding);
    }

    TextView time = card.findViewById(R.id.entry_time);
    String detail =
        CourseBlockDisplayRules.formatTime(
            entry.timeMode, entry.periodLabel, entry.displayTime, entry.startTime, entry.endTime);
    if (detail == null) {
      time.setVisibility(View.GONE);
    } else {
      time.setText(detail.replace('–', '\n'));
      time.setTextColor(textColor);
      time.setTextSize(ENTRY_DETAIL_TEXT_SIZE_SP);
      time.setMaxLines(2);
      time.setEllipsize(null);
    }

    TextView location = card.findViewById(R.id.entry_location);
    String locationText = CourseBlockDisplayRules.formatLocation(entry.location);
    if (locationText.isEmpty()) {
      location.setVisibility(View.GONE);
    } else {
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
    } else {
      weekBadge.setVisibility(View.GONE);
    }
    ImageView conflictCorner = card.findViewById(R.id.entry_conflict_corner);
    if (group.entries.size() > 1) {
      conflictCorner.setVisibility(View.VISIBLE);
      conflictCorner.setColorFilter(ColorUtils.setAlphaComponent(Color.WHITE, 32));
    } else {
      conflictCorner.setVisibility(View.GONE);
    }
    card.setContentDescription(
        group.entries.size() > 1
            ? getString(R.string.home_course_conflict_content_description, entry.courseName)
            : entry.courseName);
    return card;
  }

  private void showCourseDetails(List<ScheduleEntry> entries) {
    if (entries == null || entries.isEmpty()) {
      return;
    }
    BottomSheetDialog dialog = new BottomSheetDialog(this);
    LinearLayout sheet = new LinearLayout(this);
    sheet.setOrientation(LinearLayout.VERTICAL);
    sheet.setPadding(dp(20), dp(12), dp(20), dp(20));
    GradientDrawable sheetBackground = new GradientDrawable();
    sheetBackground.setColor(themeSurfaceColor());
    sheetBackground.setCornerRadii(new float[] {dp(28), dp(28), dp(28), dp(28), 0, 0, 0, 0});
    sheet.setBackground(sheetBackground);

    View handle = new View(this);
    handle.setBackground(
        createRoundedColorBackground(ColorUtils.setAlphaComponent(themeAccentColor(), 72), dp(6)));
    LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(64), dp(6));
    handleParams.gravity = Gravity.CENTER_HORIZONTAL;
    handleParams.bottomMargin = dp(16);
    sheet.addView(handle, handleParams);

    int selectedIndex = 0;
    for (int index = 0; index < entries.size(); index++) {
      if (entries.get(index).weekNumber == renderedWeekNumber) {
        selectedIndex = index;
        break;
      }
    }

    LinearLayout titleBar = new LinearLayout(this);
    titleBar.setGravity(Gravity.CENTER_VERTICAL);
    titleBar.setPadding(0, 0, 0, dp(12));

    TextView title = new TextView(this);
    title.setText(R.string.home_course_details_title);
    title.setTextColor(themeTextColor());
    title.setTextSize(22);
    title.setTypeface(null, android.graphics.Typeface.BOLD);
    titleBar.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

    ScheduleEntry[] selectedEntry = {entries.get(selectedIndex)};
    ImageButton edit =
        createDetailsIconButton(R.drawable.ic_edit, R.string.home_course_details_edit);
    edit.setOnClickListener(view -> openCourseEditor(selectedEntry[0], dialog));
    titleBar.addView(edit, new LinearLayout.LayoutParams(dp(44), dp(44)));
    sheet.addView(titleBar);

    NestedScrollView scroll = new NestedScrollView(this);
    scroll.setFillViewport(true);
    scroll.setNestedScrollingEnabled(true);
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    LinearLayout selectedDetails = new LinearLayout(this);
    selectedDetails.setOrientation(LinearLayout.VERTICAL);
    selectedDetails.addView(createCourseDetailsCard(entries.get(selectedIndex)));
    content.addView(selectedDetails);

    if (entries.size() > 1) {
      TextView selectorTitle = new TextView(this);
      selectorTitle.setText(R.string.home_course_selector_title);
      selectorTitle.setTextColor(themeMutedColor());
      selectorTitle.setTextSize(16);
      selectorTitle.setPadding(dp(4), dp(8), 0, dp(8));
      content.addView(selectorTitle);

      RadioGroup selector = new RadioGroup(this);
      selector.setOrientation(RadioGroup.VERTICAL);
      selector.setShowDividers(LinearLayout.SHOW_DIVIDER_NONE);
      for (int index = 0; index < entries.size(); index++) {
        ScheduleEntry entry = entries.get(index);
        RadioButton option = new RadioButton(this);
        option.setId(View.generateViewId());
        option.setTag(index);
        option.setText(
            entry.courseName
                + " · "
                + getString(R.string.home_course_details_week, entry.weekNumber));
        option.setTextColor(themeTextColor());
        option.setTextSize(16);
        option.setGravity(Gravity.CENTER_VERTICAL);
        option.setMinHeight(dp(56));
        option.setPadding(dp(16), dp(8), dp(14), dp(8));
        option.setButtonTintList(
            new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {themeAccentColor(), themeMutedColor()}));
        option.setBackground(createRoundedColorBackground(themeInputColor(), dp(16)));
        LinearLayout.LayoutParams optionParams = new LinearLayout.LayoutParams(-1, -2);
        optionParams.topMargin = index == 0 ? 0 : dp(8);
        selector.addView(option, optionParams);
      }
      selector.setOnCheckedChangeListener(
          (group, checkedId) -> {
            View checked = group.findViewById(checkedId);
            if (checked instanceof RadioButton && checked.getTag() instanceof Integer) {
              int index = (Integer) checked.getTag();
              selectedEntry[0] = entries.get(index);
              selectedDetails.removeAllViews();
              selectedDetails.addView(createCourseDetailsCard(entries.get(index)));
            }
          });
      content.addView(selector);
      RadioButton initial = (RadioButton) selector.getChildAt(selectedIndex);
      initial.setChecked(true);
    }
    scroll.addView(content);
    sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

    ImageButton close =
        createDetailsIconButton(R.drawable.ic_close, R.string.home_course_details_close);
    close.setOnClickListener(view -> dialog.dismiss());
    LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(dp(44), dp(44));
    closeParams.gravity = Gravity.END;
    closeParams.topMargin = dp(12);
    sheet.addView(close, closeParams);

    dialog.setContentView(sheet);
    dialog.setOnShowListener(
        ignored -> {
          int bottomSheetId =
              getResources()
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

  private ImageButton createDetailsIconButton(int iconRes, int descriptionRes) {
    ImageButton button = new ImageButton(this);
    button.setImageResource(iconRes);
    button.setColorFilter(Color.BLACK);
    button.setContentDescription(getString(descriptionRes));
    button.setBackground(createRoundedColorBackground(themeInputColor(), dp(14)));
    button.setPadding(dp(10), dp(10), dp(10), dp(10));
    button.setScaleType(ImageView.ScaleType.CENTER);
    button.setClickable(true);
    button.setFocusable(true);
    return button;
  }

  private void openCourseEditor(ScheduleEntry entry, BottomSheetDialog dialog) {
    if (entry == null || viewModel == null) {
      return;
    }
    Long timetableId = viewModel.getActiveTimetableId();
    if (timetableId == null || timetableId <= 0) {
      Toast.makeText(this, R.string.home_course_edit_unavailable, Toast.LENGTH_SHORT).show();
      return;
    }
    Intent intent = new Intent(this, TimetableManagerActivity.class);
    intent.putExtra(TimetableManagerActivity.EXTRA_PAGE, TimetableManagerActivity.PAGE_COURSE);
    intent.putExtra(TimetableManagerActivity.EXTRA_TIMETABLE_ID, timetableId);
    intent.putExtra(TimetableManagerActivity.EXTRA_COURSE_ID, entry.courseId);
    dialog.dismiss();
    startActivity(intent);
  }

  private View createCourseDetailsCard(ScheduleEntry entry) {
    MaterialCardView card = new MaterialCardView(this);
    card.setCardBackgroundColor(themeInputColor());
    card.setRadius(dp(20));
    card.setCardElevation(0);
    card.setStrokeWidth(0);
    card.setContentPadding(dp(16), dp(16), dp(16), dp(16));
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);

    if (showCourseCategory && hasText(entry.category)) {
      TextView category = new TextView(this);
      category.setText(entry.category);
      category.setTextColor(themeMutedColor());
      category.setTextSize(11);
      category.setIncludeFontPadding(false);
      category.setMaxLines(2);
      category.setEllipsize(TextUtils.TruncateAt.END);
      category.setPadding(dp(8), dp(4), dp(8), dp(4));
      category.setBackground(createRoundedColorBackground(themeBadgeColor(), dp(8)));
      LinearLayout.LayoutParams categoryParams = new LinearLayout.LayoutParams(-2, -2);
      categoryParams.bottomMargin = dp(10);
      content.addView(category, categoryParams);
    }

    LinearLayout heading = new LinearLayout(this);
    heading.setGravity(Gravity.CENTER_VERTICAL);
    View colorBar = new View(this);
    colorBar.setBackground(createRoundedColorBackground(parseCourseColor(entry.color), dp(4)));
    heading.addView(colorBar, new LinearLayout.LayoutParams(dp(5), dp(36)));
    TextView name = new TextView(this);
    name.setText(entry.courseName);
    name.setTextColor(ContextCompat.getColor(this, R.color.settings_text));
    name.setTextSize(22);
    name.setTypeface(null, android.graphics.Typeface.BOLD);
    name.setClickable(true);
    name.setFocusable(true);
    name.setContentDescription(
        entry.courseName + " · " + getString(R.string.home_course_copy_name));
    name.setOnClickListener(view -> copyCourseName(entry));
    LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1f);
    nameParams.leftMargin = dp(12);
    heading.addView(name, nameParams);
    if (entry.weekNumber != renderedWeekNumber) {
      TextView badge = new TextView(this);
      badge.setText(R.string.home_non_current_week);
      badge.setTextColor(themeMutedColor());
      badge.setTextSize(11);
      badge.setBackground(createRoundedColorBackground(themeBadgeColor(), dp(8)));
      badge.setPadding(dp(8), dp(4), dp(8), dp(4));
      heading.addView(badge);
    }
    content.addView(heading);

    addCourseDetailRow(
        content,
        R.drawable.ic_calendar,
        getString(R.string.home_course_details_week, entry.weekNumber));
    String time = formatEntryTime(entry);
    if (!time.isEmpty()) {
      addCourseDetailRow(
          content, R.drawable.ic_schedule, getString(R.string.home_course_details_time, time));
    }
    if (hasText(entry.teacher)) {
      addCourseDetailRow(
          content,
          R.drawable.ic_person,
          getString(R.string.home_course_details_teacher, entry.teacher));
    }
    if (hasText(entry.location)) {
      addCourseDetailRow(
          content,
          R.drawable.ic_location,
          getString(R.string.home_course_details_location, entry.location));
    }
    if (hasText(entry.remarks)) {
      addCourseDetailRow(
          content,
          R.drawable.ic_note,
          getString(R.string.home_course_details_remarks, entry.remarks));
    }
    com.google.android.material.button.MaterialButton copyInfo =
        new com.google.android.material.button.MaterialButton(this);
    copyInfo.setText(R.string.home_course_copy_info);
    copyInfo.setAllCaps(false);
    copyInfo.setTextSize(14);
    copyInfo.setTextColor(themeTextColor());
    copyInfo.setBackgroundTintList(ColorStateList.valueOf(themeSurfaceColor()));
    copyInfo.setCornerRadius(dp(14));
    copyInfo.setOnClickListener(view -> copyCourseInfo(entry));
    LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(-1, dp(42));
    copyParams.topMargin = dp(8);
    content.addView(copyInfo, copyParams);
    card.addView(content);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
    params.bottomMargin = dp(10);
    card.setLayoutParams(params);
    return card;
  }

  private void addCourseDetailRow(LinearLayout parent, int iconRes, String text) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(9), 0, dp(9));
    ImageView icon = new ImageView(this);
    icon.setImageResource(iconRes);
    icon.setColorFilter(Color.BLACK);
    row.addView(icon, new LinearLayout.LayoutParams(dp(26), dp(26)));
    TextView value = new TextView(this);
    value.setText(text);
    value.setTextColor(themeTextColor());
    value.setTextSize(16);
    value.setMaxLines(3);
    value.setEllipsize(TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(0, -2, 1f);
    valueParams.leftMargin = dp(14);
    row.addView(value, valueParams);
    parent.addView(row);
  }

  private String formatEntryTime(ScheduleEntry entry) {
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

  private void copyCourseName(ScheduleEntry entry) {
    copyToClipboard(
        getString(R.string.home_course_copy_name),
        entry.courseName,
        R.string.home_course_name_copied);
  }

  private void copyCourseInfo(ScheduleEntry entry) {
    StringBuilder info = new StringBuilder(entry.courseName);
    if (showCourseCategory && hasText(entry.category)) {
      info.append('\n').append(entry.category);
    }
    info.append('\n').append(getString(R.string.home_course_details_week, entry.weekNumber));
    String time = formatEntryTime(entry);
    if (!time.isEmpty()) {
      info.append('\n').append(getString(R.string.home_course_details_time, time));
    }
    if (hasText(entry.teacher)) {
      info.append('\n').append(getString(R.string.home_course_details_teacher, entry.teacher));
    }
    if (hasText(entry.location)) {
      info.append('\n').append(getString(R.string.home_course_details_location, entry.location));
    }
    if (hasText(entry.remarks)) {
      info.append('\n').append(getString(R.string.home_course_details_remarks, entry.remarks));
    }
    copyToClipboard(
        getString(R.string.home_course_copy_info),
        info.toString(),
        R.string.home_course_info_copied);
  }

  private void copyToClipboard(String label, String value, int messageResId) {
    ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
    if (clipboard != null) {
      clipboard.setPrimaryClip(ClipData.newPlainText(label, value));
      Toast.makeText(this, messageResId, Toast.LENGTH_SHORT).show();
    }
  }

  private boolean hasText(@Nullable String value) {
    return value != null && !value.trim().isEmpty();
  }

  private GradientDrawable createRoundedColorBackground(int color, int radiusDp) {
    GradientDrawable background = new GradientDrawable();
    background.setColor(color);
    background.setCornerRadius(radiusDp);
    return background;
  }

  private int themeAccentColor() {
    return themeColor == 0 ? ContextCompat.getColor(this, R.color.settings_accent) : themeColor;
  }

  private int themeSurfaceColor() {
    return ColorUtils.blendARGB(
        ContextCompat.getColor(this, R.color.settings_card), themeAccentColor(), 0.10f);
  }

  private int themeInputColor() {
    return ColorUtils.blendARGB(
        ContextCompat.getColor(this, R.color.settings_background), themeAccentColor(), 0.10f);
  }

  private int themeTextColor() {
    return ColorUtils.blendARGB(
        ContextCompat.getColor(this, R.color.settings_text), themeAccentColor(), 0.16f);
  }

  private int themeMutedColor() {
    return ColorUtils.blendARGB(
        ContextCompat.getColor(this, R.color.settings_muted), themeAccentColor(), 0.24f);
  }

  private int themeBadgeColor() {
    return ColorUtils.setAlphaComponent(themeAccentColor(), 34);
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
    for (EntryGroupLayout group : groups) {
      group.heightDp = Math.max(1, group.bottomOffsetDp - group.topOffsetDp);
    }
    return groups;
  }

  private GradientDrawable createBadgeBackground(int textColor) {
    GradientDrawable background = new GradientDrawable();
    background.setColor(ColorUtils.setAlphaComponent(textColor, 42));
    background.setCornerRadius(dp(6));
    return background;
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

  private int findClockRangeRowCount(
      List<List<ScheduleEntry>> days, int periodCount, Map<Integer, String> periodTimes) {
    int maxCount = 0;
    for (List<ScheduleEntry> entries : days) {
      int count = 0;
      for (ScheduleEntry entry : entries) {
        if ((entry.startPeriod == null || entry.endPeriod == null)
            && findClockRangePlacement(entry, periodCount, periodTimes) == null) {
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

  @Nullable
  private ClockRangePlacement findClockRangePlacement(
      ScheduleEntry entry, int periodCount, Map<Integer, String> periodTimes) {
    if (entry.startTime == null || entry.endTime == null || periodCount <= 0) {
      return null;
    }
    int startMinutes = parseClockMinutes(entry.startTime);
    int endMinutes = parseClockMinutes(entry.endTime);
    if (startMinutes < 0 || endMinutes <= startMinutes) {
      return null;
    }

    int first = -1;
    int last = -1;
    for (int period = 1; period <= periodCount; period++) {
      int[] range = parsePeriodRange(periodTimes.get(period));
      if (range == null) {
        continue;
      }
      if (first < 0 && range[1] > startMinutes) {
        first = period;
      }
      if (range[0] < endMinutes) {
        last = period;
      }
    }
    if (first < 0) {
      first = periodCount;
    }
    if (last < first) {
      last = first;
    }

    int[] firstRange = parsePeriodRange(periodTimes.get(first));
    int[] lastRange = parsePeriodRange(periodTimes.get(last));
    if (firstRange == null || lastRange == null) {
      return null;
    }

    // A clock-range card may end part-way through its last timetable period.
    // Keep the existing period grid, but interpolate within the first/last row
    // so the card's bottom represents the actual end time instead of the end
    // of the whole period.
    float topPosition = first - 1;
    if (startMinutes >= firstRange[0] && startMinutes < firstRange[1]) {
      topPosition += (startMinutes - firstRange[0]) / (float) (firstRange[1] - firstRange[0]);
    }

    float bottomPosition = last;
    if (endMinutes > lastRange[0] && endMinutes <= lastRange[1]) {
      bottomPosition =
          last - 1 + (endMinutes - lastRange[0]) / (float) (lastRange[1] - lastRange[0]);
    }
    if (bottomPosition <= topPosition) {
      bottomPosition = topPosition + (1f / PERIOD_HEIGHT_DP);
    }

    return new ClockRangePlacement(
        Math.round(topPosition * PERIOD_HEIGHT_DP),
        Math.max(1, Math.round((bottomPosition - topPosition) * PERIOD_HEIGHT_DP)));
  }

  @Nullable
  private int[] parsePeriodRange(@Nullable String value) {
    if (value == null) {
      return null;
    }
    String[] parts = value.split("[–-]", -1);
    if (parts.length != 2) {
      return null;
    }
    int start = parseClockMinutes(parts[0].trim());
    int end = parseClockMinutes(parts[1].trim());
    if (start < 0 || end <= start) {
      return null;
    }
    return new int[] {start, end};
  }

  private int parseClockMinutes(@Nullable String value) {
    if (value == null || !value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) {
      return -1;
    }
    return Integer.parseInt(value.substring(0, 2)) * 60 + Integer.parseInt(value.substring(3, 5));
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
    @Nullable View view;

    EntryWeekGeometry.Geometry geometryForWeek(int weekNumber) {
      List<EntryWeekGeometry.Span> spans = new ArrayList<>();
      for (EntryLayout layout : layouts) {
        spans.add(
            new EntryWeekGeometry.Span(
                layout.entry.weekNumber, layout.topOffsetDp, layout.heightDp));
      }
      EntryWeekGeometry.Geometry geometry = EntryWeekGeometry.forWeek(spans, weekNumber);
      return new EntryWeekGeometry.Geometry(
          geometry.topOffset, geometry.height + ENTRY_HEIGHT_INSET_DP);
    }

    ScheduleEntry representative(int currentWeek) {
      for (ScheduleEntry entry : entries) {
        if (entry.weekNumber == currentWeek) {
          return entry;
        }
      }
      return entries.get(0);
    }
  }

  private int parseCourseColor(String color) {
    int fallback = ContextCompat.getColor(this, R.color.settings_accent);
    if (color == null) {
      return fallback;
    }
    try {
      return Color.parseColor(color);
    } catch (IllegalArgumentException error) {
      return fallback;
    }
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
