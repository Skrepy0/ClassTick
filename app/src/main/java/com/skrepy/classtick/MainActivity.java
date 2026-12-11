package com.skrepy.classtick;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.PopupWindow;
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
import androidx.lifecycle.ViewModelProvider;
import com.skrepy.classtick.data.cleanup.RecycleBinWorkScheduler;
import com.skrepy.classtick.data.home.ScheduleEntry;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
import com.skrepy.classtick.data.reminders.ClassReminderCoordinator;
import com.skrepy.classtick.ui.common.BackgroundImageLoader;
import com.skrepy.classtick.ui.common.UiCallbackGuard;
import com.skrepy.classtick.ui.home.CourseDetailSheetController;
import com.skrepy.classtick.ui.home.TimetableHomeRenderer;
import com.skrepy.classtick.ui.home.TimetableHomeUiState;
import com.skrepy.classtick.ui.home.TimetableHomeViewModel;
import com.skrepy.classtick.ui.home.WeekSwipeGesture;
import com.skrepy.classtick.ui.settings.SettingsActivity;
import com.skrepy.classtick.ui.settings.TimetableManagerActivity;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {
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
  private BackgroundImageLoader backgroundImageLoader;
  private View mainRoot;
  private SchedulePreferencesStore preferencesStore;
  private final UiCallbackGuard uiCallbackGuard = new UiCallbackGuard();
  private TimetableHomeViewModel viewModel;
  private TimetableHomeRenderer homeRenderer;
  private CourseDetailSheetController courseDetailSheetController;
  private boolean showAllCourses;
  private com.skrepy.classtick.update.UpdateController updates;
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
    updates = new com.skrepy.classtick.update.UpdateController(this);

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
    homeRenderer = new TimetableHomeRenderer(this);
    courseDetailSheetController = new CourseDetailSheetController();
    emptyState = findViewById(R.id.home_empty_state);
    emptyStateMessage = findViewById(R.id.home_empty_message);
    errorState = findViewById(R.id.home_error_state);
    errorMessage = findViewById(R.id.home_error_message);
    showAllCoursesButton = findViewById(R.id.home_show_all_courses);
    backgroundImage = findViewById(R.id.home_background_image);
    backgroundImageLoader = new BackgroundImageLoader(backgroundImage, this);
    preferencesStore = new SchedulePreferencesStore(this);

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
    ClassReminderCoordinator.reschedule(getApplicationContext());
    updates.checkAutomatically();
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
    final int generation = uiCallbackGuard.nextGeneration();
    preferencesStore.readInterfaceSettings(
        new SchedulePreferencesStore.InterfaceSettingsCallback() {
          @Override
          public void onLoaded(SchedulePreferencesStore.InterfaceSettings settings) {
            runOnUiThread(
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  showPeriodTimes = settings.showPeriodTimes;
                  showDayNumbers = settings.showDayNumbers;
                  showCourseCategory = settings.showCourseCategory;
                  backgroundBlur = settings.backgroundBlur;
                  backgroundOpacity = settings.backgroundOpacity;
                  themeColor = parseThemeColor(settings.themeColor);
                  updates.setAccentColor(themeColor);
                  applyMainThemeColor();
                  applyBackground(settings.backgroundUri);
                  updateShowAllCoursesButton();
                  if (viewModel != null) viewModel.load();
                });
          }

          @Override
          public void onError(Throwable error) {
            runOnUiThread(
                () -> {
                  if (uiCallbackGuard.accepts(generation)
                      && !isFinishing()
                      && !isDestroyed()
                      && viewModel != null) {
                    viewModel.load();
                  }
                });
          }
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
    if (backgroundImageLoader == null) return;
    if (backgroundOpacity <= 0) {
      backgroundImageLoader.load(null);
      return;
    }
    try {
      backgroundImage.setAlpha(backgroundOpacity / 100f);
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        float radius = backgroundBlur * getResources().getDisplayMetrics().density;
        backgroundImage.setRenderEffect(
            radius <= 0
                ? null
                : android.graphics.RenderEffect.createBlurEffect(
                    radius, radius, android.graphics.Shader.TileMode.CLAMP));
      }
      backgroundImageLoader.load(uriString);
    } catch (RuntimeException error) {
      backgroundImage.setVisibility(View.GONE);
      backgroundImage.setImageDrawable(null);
    }
  }

  @Override
  protected void onDestroy() {
    uiCallbackGuard.destroy();
    if (backgroundImageLoader != null) backgroundImageLoader.close();
    if (courseDetailSheetController != null) {
      courseDetailSheetController.clear();
    }
    if (preferencesStore != null) {
      preferencesStore.close();
    }
    super.onDestroy();
  }

  private void render(TimetableHomeUiState state) {
    renderWithRenderer(state);
  }

  private void renderWithRenderer(TimetableHomeUiState state) {
    showAllCourses = viewModel.isShowingAllCourses();
    updateShowAllCoursesButton();
    boolean preserveTransitionGrid =
        shouldPreserveTransitionGrid(weekTransitionRunning, pendingWeekDirection, state);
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
      homeRenderer.render(
          new TimetableHomeRenderer.HomeRenderInput(
              TimetableHomeRenderer.RenderState.LOADING,
              "",
              null,
              1,
              1,
              emptyDays(),
              Collections.emptyList(),
              showPeriodTimes,
              showDayNumbers,
              showCourseCategory),
          daysContainer,
          rendererCallbacks());
      animateWeekGrid(pendingWeekDirection);
      pendingWeekDirection = 0;
      return;
    }
    if (state instanceof TimetableHomeUiState.NoActiveTimetable) {
      renderedWeekNumber = -1;
      renderedWeekStartDate = null;
      timetableName.setText(R.string.home_no_active_timetable);
      weekLabel.setText(getString(R.string.home_week_label, 1, 1));
      weekRange.setText(R.string.home_week_range_placeholder);
      homeRenderer.render(
          new TimetableHomeRenderer.HomeRenderInput(
              TimetableHomeRenderer.RenderState.EMPTY,
              "",
              null,
              1,
              1,
              emptyDays(),
              Collections.emptyList(),
              showPeriodTimes,
              showDayNumbers,
              showCourseCategory),
          daysContainer,
          rendererCallbacks());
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
      homeRenderer.render(
          new TimetableHomeRenderer.HomeRenderInput(
              TimetableHomeRenderer.RenderState.ERROR,
              "",
              null,
              1,
              1,
              emptyDays(),
              Collections.emptyList(),
              showPeriodTimes,
              showDayNumbers,
              showCourseCategory,
              error.message,
              error.canRetry),
          daysContainer,
          rendererCallbacks());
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
    if (homeRenderer != null) {
      homeRenderer.render(
          new TimetableHomeRenderer.HomeRenderInput(
              isEmpty
                  ? TimetableHomeRenderer.RenderState.EMPTY_WEEK
                  : TimetableHomeRenderer.RenderState.READY,
              name,
              renderedWeekStartDate,
              currentWeek,
              totalWeeks,
              days,
              presetPeriods,
              showPeriodTimes,
              showDayNumbers,
              showCourseCategory),
          daysContainer,
          rendererCallbacks());
    }
    animateWeekGrid(pendingWeekDirection);
    pendingWeekDirection = 0;
  }

  private TimetableHomeRenderer.HomeRenderCallbacks rendererCallbacks() {
    return new TimetableHomeRenderer.HomeRenderCallbacks() {
      @Override
      public void onCourseClick(List<ScheduleEntry> entries) {
        showCourseDetails(entries);
      }

      @Override
      public void onEmpty() {
        emptyState.setVisibility(View.VISIBLE);
      }

      @Override
      public void onError(String message, boolean canRetry) {
        errorMessage.setText(message);
        retryButton.setVisibility(canRetry ? View.VISIBLE : View.GONE);
        errorState.setVisibility(View.VISIBLE);
      }
    };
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

  static boolean shouldPreserveTransitionGrid(
      boolean weekTransitionRunning, int pendingWeekDirection, TimetableHomeUiState state) {
    return weekTransitionRunning
        && pendingWeekDirection != 0
        && state instanceof TimetableHomeUiState.Ready;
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
    for (int day = 0; day < TimetableHomeRenderer.DAY_COUNT; day++) {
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

  private void showCourseDetails(List<ScheduleEntry> entries) {
    courseDetailSheetController.show(
        this,
        entries,
        new CourseDetailSheetController.Style(
            themeAccentColor(),
            themeSurfaceColor(),
            themeInputColor(),
            themeTextColor(),
            themeMutedColor(),
            themeBadgeColor(),
            showCourseCategory,
            renderedWeekNumber),
        new CourseDetailSheetController.Callbacks() {
          @Override
          public void onCopyName(ScheduleEntry entry) {
            copyCourseName(entry);
          }

          @Override
          public void onCopyInfo(ScheduleEntry entry) {
            copyCourseInfo(entry);
          }

          @Override
          public void onEdit(ScheduleEntry entry) {
            openCourseEditor(entry);
          }

          @Override
          public void onClosed() {}
        });
  }

  private void openCourseEditor(ScheduleEntry entry) {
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
    courseDetailSheetController.dismiss();
    startActivity(intent);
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
    info.append('\n')
        .append(
            getString(
                R.string.home_course_details_weeks,
                CourseDetailSheetController.formatEntryWeekRange(entry)));
    String time = CourseDetailSheetController.formatEntryTime(entry);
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

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private String weekStartDate(String startDate, int currentWeek) {
    if (startDate == null || startDate.trim().isEmpty()) return null;
    try {
      return LocalDate.parse(startDate).plusWeeks(currentWeek - 1L).toString();
    } catch (DateTimeParseException error) {
      return null;
    }
  }
}
