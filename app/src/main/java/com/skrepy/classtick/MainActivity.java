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
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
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
  private View mainRoot;
  private SchedulePreferencesStore preferencesStore;
  private TimetableHomeViewModel viewModel;
  private TimetableHomeRenderer homeRenderer;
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
    homeRenderer = new TimetableHomeRenderer(this);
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
    renderWithRenderer(state);
  }

  private void renderWithRenderer(TimetableHomeUiState state) {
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
      weekLabel.setText(getString(R.string.home_week_label, 1, 16));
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
                  ? TimetableHomeRenderer.RenderState.EMPTY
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

  private int parseCourseColor(String color) {
    return parseThemeColor(color);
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
