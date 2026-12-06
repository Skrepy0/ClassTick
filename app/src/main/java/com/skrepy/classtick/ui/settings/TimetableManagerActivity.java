package com.skrepy.classtick.ui.settings;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.TimePicker;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.skrepy.classtick.R;
import com.skrepy.classtick.data.local.CourseEntity;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.MeetingWeekEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.ScheduleDatabase;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
import com.skrepy.classtick.data.settings.TimetableManagementRepository;
import com.skrepy.classtick.ui.common.KeyboardVisibilityHelper;
import com.skrepy.classtick.ui.common.UiCallbackGuard;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Timetable, timetable-bound course, and course meeting editor. */
public final class TimetableManagerActivity extends AppCompatActivity {
  public static final String EXTRA_PAGE = "timetable_manager_page";
  public static final String EXTRA_CREATE = "create_timetable";
  public static final String EXTRA_RETURN_TO_HOME = "return_to_home";
  public static final String EXTRA_TIMETABLE_ID = "managed_timetable_id";
  public static final String EXTRA_COURSE_ID = "managed_course_id";
  public static final String PAGE_LIST = "list";
  private static final String PAGE_SETTINGS = "settings";
  static final String PAGE_COURSES = "courses";
  public static final String PAGE_COURSE = "course";
  static final String PAGE_MEETINGS = "meetings";
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private final UiCallbackGuard uiCallbackGuard = new UiCallbackGuard();
  private KeyboardVisibilityHelper keyboardVisibilityHelper;
  private TimetableManagementRepository repository;
  private ScheduleDao dao;
  private SchedulePreferencesStore preferences;
  private FrameLayout rootContainer;
  private LinearLayout rootView;
  private ScrollView editorScroll;
  private LinearLayout content;
  private int[] contentBasePadding = new int[4];
  private int editorImeBottomInset;
  private final EditorDirtyState dirtyState = new EditorDirtyState();
  private boolean bindingPageValues;
  private boolean savingChanges;
  private boolean openMeetingsAfterSave;
  private TextView title;
  private TextView action;
  private TextView errorText;
  private ImageButton courseFab;
  private ImageButton managementDeleteFab;
  private LinearLayout managementHeader;
  private CheckBox managementSelectAll;
  private TextView managementSelectionCount;
  private boolean updatingManagementHeader;
  private boolean managementForCourses;
  private ImageButton toolbarBack;
  private String page;
  private long timetableId;
  private long courseId;
  private long courseCreatedAt;
  private boolean firstResume = true;
  private boolean createOnLaunch;
  private boolean returnToHomeAfterCreate;
  private int pageGeneration;
  private long activeTimetableId = -1;
  private TimetableEntity timetable;
  private EditText timetableName;
  private EditText timetableDescription;
  private EditText timetableStartDate;
  private TextView presetChoice;
  private long selectedPresetId;
  private List<TimetablePresetEntity> presets = new ArrayList<>();
  private List<TimetablePresetPeriodEntity> presetPeriods = new ArrayList<>();
  private final List<MeetingForm> meetingForms = new ArrayList<>();
  private LinearLayout meetingContainer;
  private boolean managingTimetables;
  private final Set<Long> selectedTimetableIds = new HashSet<>();
  private Set<Long> selectableTimetableIds = new HashSet<>();
  private boolean managingCourses;
  private final Set<Long> selectedCourseIds = new HashSet<>();
  private Set<Long> selectableCourseIds = new HashSet<>();
  private EditText courseName;
  private EditText courseCredit;
  private EditText courseCategory;
  private EditText courseTeacher;
  private EditText courseLocation;
  private EditText courseRemarks;
  private View courseColorSwatch;
  private String selectedColor = "#3D8BFF";
  private int themeColor;

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    rootContainer = new FrameLayout(this);
    rootContainer.setBackgroundColor(getColor(R.color.settings_background));
    LinearLayout root = new LinearLayout(this);
    rootView = root;
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(getColor(R.color.settings_background));
    rootContainer.addView(root, new FrameLayout.LayoutParams(-1, -1));
    setContentView(rootContainer);
    WindowCompat.getInsetsController(getWindow(), rootContainer).setAppearanceLightStatusBars(true);
    WindowCompat.getInsetsController(getWindow(), rootContainer)
        .setAppearanceLightNavigationBars(true);
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    getWindow().setStatusBarColor(getColor(R.color.settings_background));
    getWindow().setNavigationBarColor(getColor(R.color.settings_background));
    final int[] base = {
      root.getPaddingLeft(), root.getPaddingTop(), root.getPaddingRight(), root.getPaddingBottom()
    };
    ViewCompat.setOnApplyWindowInsetsListener(
        rootContainer,
        (view, insets) -> {
          Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
          Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
          editorImeBottomInset = ime.bottom;
          view.setPadding(base[0], base[1] + bars.top, base[2], base[3] + bars.bottom);
          if (keyboardVisibilityHelper != null)
            keyboardVisibilityHelper.onImeInsetChanged(ime.bottom);
          return insets;
        });
    LinearLayout toolbar = new LinearLayout(this);
    toolbar.setGravity(Gravity.CENTER_VERTICAL);
    toolbar.setPadding(dp(20), dp(8), dp(20), dp(8));
    root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(72)));
    toolbarBack = new ImageButton(this);
    toolbarBack.setImageResource(R.drawable.ic_arrow_back);
    toolbarBack.setContentDescription(getString(R.string.settings_back));
    toolbarBack.setBackgroundResource(R.drawable.bg_settings_back);
    toolbarBack.setPadding(dp(12), dp(12), dp(12), dp(12));
    toolbar.addView(toolbarBack, new LinearLayout.LayoutParams(dp(56), -1));
    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                handleBackNavigation();
              }
            });
    toolbarBack.setOnClickListener(v -> handleBackNavigation());
    title = text("", 22, R.color.settings_text);
    title.setTypeface(null, android.graphics.Typeface.BOLD);
    LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1);
    titleParams.setMargins(dp(12), 0, 0, 0);
    toolbar.addView(title, titleParams);
    action = text("", 15, R.color.settings_accent);
    action.setGravity(Gravity.CENTER);
    action.setPadding(dp(12), 0, dp(12), 0);
    action.setMinWidth(dp(64));
    action.setTypeface(null, android.graphics.Typeface.BOLD);
    action.setBackgroundResource(R.drawable.bg_settings_card);
    toolbar.addView(action, new LinearLayout.LayoutParams(-2, dp(40)));
    editorScroll = new ScrollView(this);
    editorScroll.setFillViewport(true);
    root.addView(editorScroll, new LinearLayout.LayoutParams(-1, 0, 1));
    content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(dp(16), dp(12), dp(16), dp(104));
    contentBasePadding[0] = content.getPaddingLeft();
    contentBasePadding[1] = content.getPaddingTop();
    contentBasePadding[2] = content.getPaddingRight();
    contentBasePadding[3] = content.getPaddingBottom();
    editorScroll.addView(content);
    keyboardVisibilityHelper =
        new KeyboardVisibilityHelper(
            rootContainer,
            editorScroll,
            content,
            contentBasePadding[3],
            delay -> {
              View focused = rootContainer.findFocus();
              if (focused != null && !isFinishing())
                focused.postDelayed(
                    () -> {
                      if (!isFinishing() && !isDestroyed()) ensureFocusedInputVisible(focused);
                    },
                    delay);
            });
    keyboardVisibilityHelper.attachFocusListener();
    ViewCompat.requestApplyInsets(rootContainer);
    courseFab = new ImageButton(this);
    courseFab.setImageResource(R.drawable.ic_add);
    courseFab.setContentDescription(getString(R.string.settings_course_add_title));
    courseFab.setBackgroundResource(R.drawable.bg_settings_fab);
    courseFab.setColorFilter(Color.BLACK);
    courseFab.setPadding(dp(16), dp(16), dp(16), dp(16));
    FrameLayout.LayoutParams fabParams =
        new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.END | Gravity.BOTTOM);
    fabParams.setMargins(0, 0, dp(20), dp(24));
    rootContainer.addView(courseFab, fabParams);
    managementDeleteFab =
        iconButton(R.drawable.ic_delete, R.string.settings_timetable_delete_selected);
    managementDeleteFab.setBackgroundResource(R.drawable.bg_settings_fab);
    managementDeleteFab.setColorFilter(Color.BLACK);
    managementDeleteFab.setPadding(dp(16), dp(16), dp(16), dp(16));
    FrameLayout.LayoutParams deleteFabParams =
        new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.END | Gravity.BOTTOM);
    deleteFabParams.setMargins(0, 0, dp(20), dp(24));
    rootContainer.addView(managementDeleteFab, deleteFabParams);
    managementDeleteFab.setVisibility(View.GONE);
    courseFab.setVisibility(View.GONE);
    page = getIntent().getStringExtra(EXTRA_PAGE);
    if (page == null) page = PAGE_LIST;
    createOnLaunch = getIntent().getBooleanExtra(EXTRA_CREATE, false);
    returnToHomeAfterCreate = getIntent().getBooleanExtra(EXTRA_RETURN_TO_HOME, false);
    timetableId = getIntent().getLongExtra(EXTRA_TIMETABLE_ID, 0);
    courseId = getIntent().getLongExtra(EXTRA_COURSE_ID, 0);
    dao = ScheduleDatabase.getInstance(this).scheduleDao();
    repository = new TimetableManagementRepository(dao);
    preferences = new SchedulePreferencesStore(this);
    final int generation = uiCallbackGuard.nextGeneration();
    preferences.readInterfaceSettings(
        new SchedulePreferencesStore.InterfaceSettingsCallback() {
          @Override
          public void onLoaded(SchedulePreferencesStore.InterfaceSettings settings) {
            postUi(
                generation,
                () -> {
                  themeColor = parseThemeColor(settings.themeColor);
                  applyThemeColor();
                });
          }

          @Override
          public void onError(Throwable error) {}
        });
    preferences.readActiveTimetableId(
        new SchedulePreferencesStore.ActiveTimetableCallback() {
          @Override
          public void onLoaded(Long id) {
            postUi(
                generation,
                () -> {
                  activeTimetableId = id == null ? -1 : id;
                  if (createOnLaunch) {
                    createOnLaunch = false;
                    createTimetable();
                  } else {
                    loadPage();
                  }
                });
          }

          @Override
          public void onError(Throwable error) {
            postUi(
                generation,
                () -> {
                  if (createOnLaunch) {
                    createOnLaunch = false;
                    createTimetable();
                  } else {
                    loadPage();
                  }
                });
          }
        });
  }

  private void postUi(int generation, Runnable action) {
    runOnUiThread(
        () -> {
          if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed()) return;
          action.run();
        });
  }

  private void loadPage() {
    pageGeneration = uiCallbackGuard.nextGeneration();
    savingChanges = false;
    action.setEnabled(TimetableManagerDisplay.isActionEnabled(savingChanges));
    action.setAlpha(1f);
    dirtyState.discard();
    bindingPageValues = true;
    content.removeAllViews();
    managementHeader = null;
    managementSelectAll = null;
    managementSelectionCount = null;
    managementDeleteFab.setVisibility(View.GONE);
    errorText = null;
    action.setVisibility(View.VISIBLE);
    courseFab.setVisibility(View.GONE);
    toolbarBack.setImageResource(
        PAGE_COURSE.equals(page) ? R.drawable.ic_close : R.drawable.ic_arrow_back);
    if (PAGE_LIST.equals(page)) loadTimetableList();
    else if (PAGE_SETTINGS.equals(page)) loadTimetableSettings();
    else if (PAGE_COURSES.equals(page)) loadCourses();
    else if (PAGE_MEETINGS.equals(page)) loadMeetings();
    else loadCourseEditor();
  }

  private void ensureFocusedInputVisible(View focused) {
    if (editorScroll == null || focused == null || focused.getWindowVisibility() != View.VISIBLE) {
      return;
    }
    if (rootContainer != null && rootContainer.findFocus() != focused) {
      return;
    }
    int[] focusLocation = new int[2];
    focused.getLocationOnScreen(focusLocation);
    int focusTop = focusLocation[1];
    int focusBottom = focusTop + focused.getHeight();
    Rect scrollRect = new Rect();
    editorScroll.getGlobalVisibleRect(scrollRect);
    int visibleBottom = scrollRect.bottom;
    if (editorImeBottomInset > 0) {
      Rect windowRect = new Rect();
      getWindow().getDecorView().getWindowVisibleDisplayFrame(windowRect);
      if (windowRect.bottom > scrollRect.top) {
        visibleBottom = Math.min(visibleBottom, windowRect.bottom);
      }
    }
    int margin = dp(32);
    if (focusBottom > visibleBottom - margin) {
      editorScroll.smoothScrollBy(0, focusBottom - (visibleBottom - margin));
    } else if (focusTop < scrollRect.top + margin) {
      editorScroll.smoothScrollBy(0, focusTop - (scrollRect.top + margin));
    }
  }

  private void handleBackNavigation() {
    if (savingChanges) return;
    if (!dirtyState.shouldConfirmBack()) {
      finish();
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_timetable_discard_title)
        .setMessage(R.string.settings_timetable_discard_message)
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(
            R.string.settings_timetable_discard_action,
            (dialog, which) -> {
              dirtyState.discard();
              finish();
            })
        .show();
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (firstResume) {
      firstResume = false;
      return;
    }
    if (TimetableManagerDisplay.shouldReloadOnResume(page)) {
      final int generation = uiCallbackGuard.nextGeneration();
      preferences.readActiveTimetableId(
          new SchedulePreferencesStore.ActiveTimetableCallback() {
            @Override
            public void onLoaded(Long id) {
              postUi(
                  generation,
                  () -> {
                    activeTimetableId = id == null ? -1 : id;
                    if (!isFinishing()) loadPage();
                  });
            }

            @Override
            public void onError(Throwable error) {
              postUi(
                  generation,
                  () -> {
                    if (!isFinishing()) loadPage();
                  });
            }
          });
    }
  }

  private void showManagementHeader(boolean forCourses) {
    managementForCourses = forCourses;
    managementHeader = new LinearLayout(this);
    managementHeader.setGravity(Gravity.CENTER_VERTICAL);
    managementHeader.setPadding(dp(12), 0, dp(16), 0);
    managementHeader.setBackgroundResource(R.drawable.bg_settings_card);
    managementSelectAll = new CheckBox(this);
    managementSelectAll.setText(R.string.settings_timetable_select_all);
    managementSelectAll.setTextColor(getColor(R.color.settings_text));
    managementSelectAll.setTextSize(15);
    managementSelectAll.setButtonTintList(
        android.content.res.ColorStateList.valueOf(themeAccent()));
    managementSelectAll.setBackgroundColor(Color.TRANSPARENT);
    managementSelectAll.setPadding(0, 0, 0, 0);
    managementSelectAll.setMinWidth(dp(48));
    managementHeader.addView(managementSelectAll, new LinearLayout.LayoutParams(-2, dp(52)));
    managementSelectionCount = text("", 14, R.color.settings_muted);
    managementSelectionCount.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    managementHeader.addView(managementSelectionCount, new LinearLayout.LayoutParams(0, -1, 1));
    content.addView(managementHeader, spaced(4));
    managementDeleteFab.setOnClickListener(
        v -> {
          if (managementForCourses) {
            confirmDeleteSelectedCourses(new ArrayList<>(selectedCourseIds));
          } else {
            confirmDeleteSelectedTimetables(new ArrayList<>(selectedTimetableIds));
          }
        });
    managementSelectAll.setOnCheckedChangeListener(
        (button, checked) -> {
          if (updatingManagementHeader) return;
          Set<Long> selectable =
              managementForCourses ? selectableCourseIds : selectableTimetableIds;
          Set<Long> next =
              TimetableManagementSelection.toggleAll(selectable, selectedIdsForManagement());
          selectedIdsForManagement().clear();
          selectedIdsForManagement().addAll(next);
          loadPage();
        });
    updateManagementHeader();
  }

  private Set<Long> selectedIdsForManagement() {
    return managementForCourses ? selectedCourseIds : selectedTimetableIds;
  }

  private void updateManagementHeader() {
    if (managementSelectAll == null || managementSelectionCount == null) return;
    Set<Long> selectable = managementForCourses ? selectableCourseIds : selectableTimetableIds;
    Set<Long> selected = selectedIdsForManagement();
    updatingManagementHeader = true;
    managementSelectAll.setChecked(
        TimetableManagementSelection.isAllSelected(selectable, selected));
    updatingManagementHeader = false;
    managementSelectionCount.setText(
        getString(R.string.settings_timetable_selection_count, selected.size()));
    boolean canDelete = TimetableManagementSelection.canDeleteSelected(selectable, selected);
    managementDeleteFab.setVisibility(View.VISIBLE);
    managementDeleteFab.setEnabled(canDelete);
    managementDeleteFab.setAlpha(canDelete ? 1f : 0.35f);
  }

  private void loadTimetableList() {
    title.setText(R.string.settings_course_timetable_management);
    action.setVisibility(View.VISIBLE);
    action.setText(
        managingTimetables ? R.string.settings_timetable_done : R.string.settings_timetable_manage);
    action.setOnClickListener(
        v -> {
          managingTimetables = !managingTimetables;
          selectedTimetableIds.clear();
          loadPage();
        });
    courseFab.setVisibility(managingTimetables ? View.GONE : View.VISIBLE);
    courseFab.setContentDescription(getString(R.string.settings_course_timetable_add));
    courseFab.setOnClickListener(v -> createTimetable());
    if (managingTimetables) showManagementHeader(false);
    final int generation = pageGeneration;
    executor.execute(
        () -> {
          try {
            List<TimetableEntity> rows = repository.listTimetables();
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  Set<Long> timetableIds = new HashSet<>();
                  for (TimetableEntity row : rows) timetableIds.add(row.id);
                  Set<Long> protectedIds = new HashSet<>();
                  if (activeTimetableId > 0) protectedIds.add(activeTimetableId);
                  selectableTimetableIds =
                      TimetableManagementSelection.selectableIds(timetableIds, protectedIds);
                  selectedTimetableIds.retainAll(selectableTimetableIds);
                  updateManagementHeader();
                  for (TimetableEntity row : rows) {
                    LinearLayout card = card();
                    LinearLayout.LayoutParams params = spaced();
                    content.addView(card, params);
                    LinearLayout heading = new LinearLayout(this);
                    heading.setGravity(Gravity.CENTER_VERTICAL);
                    CheckBox selection = new CheckBox(this);
                    selection.setButtonTintList(
                        android.content.res.ColorStateList.valueOf(themeAccent()));
                    selection.setBackgroundColor(Color.TRANSPARENT);
                    selection.setPadding(0, 0, 0, 0);
                    selection.setVisibility(managingTimetables ? View.VISIBLE : View.GONE);
                    selection.setChecked(selectedTimetableIds.contains(row.id));
                    selection.setEnabled(selectableTimetableIds.contains(row.id));
                    heading.addView(selection, new LinearLayout.LayoutParams(dp(40), dp(44)));
                    ImageView timetableIcon = new ImageView(this);
                    timetableIcon.setImageResource(R.drawable.ic_timetable);
                    timetableIcon.setColorFilter(Color.BLACK);
                    timetableIcon.setPadding(dp(8), dp(8), dp(8), dp(8));
                    timetableIcon.setBackgroundResource(R.drawable.bg_settings_icon_blue);
                    heading.addView(timetableIcon, new LinearLayout.LayoutParams(dp(40), dp(40)));
                    LinearLayout labels = new LinearLayout(this);
                    labels.setOrientation(LinearLayout.VERTICAL);
                    labels.setPadding(dp(10), 0, dp(8), 0);
                    heading.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
                    TextView name = text(row.name, 17, R.color.settings_text);
                    name.setTypeface(null, android.graphics.Typeface.BOLD);
                    name.setSingleLine(true);
                    name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    labels.addView(name);
                    TextView summary =
                        text(
                            row.id == activeTimetableId
                                ? getString(
                                    R.string.settings_course_timetable_active_summary,
                                    row.totalWeeks)
                                : getString(
                                    R.string.settings_course_timetable_current_summary,
                                    row.name,
                                    row.totalWeeks),
                            13,
                            row.id == activeTimetableId
                                ? R.color.settings_accent
                                : R.color.settings_muted);
                    summary.setSingleLine(true);
                    summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    labels.addView(summary);
                    LinearLayout buttons = new LinearLayout(this);
                    buttons.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                    heading.addView(buttons, new LinearLayout.LayoutParams(-2, -2));
                    ImageButton edit =
                        iconButton(R.drawable.ic_edit, R.string.settings_timetable_edit);
                    edit.setVisibility(managingTimetables ? View.GONE : View.VISIBLE);
                    buttons.addView(edit);
                    edit.setOnClickListener(v -> open(PAGE_SETTINGS, row.id, 0));
                    ImageButton select =
                        iconButton(R.drawable.ic_check, R.string.settings_course_timetable_switch);
                    select.setVisibility(managingTimetables ? View.GONE : View.VISIBLE);
                    select.setEnabled(row.id != activeTimetableId);
                    select.setAlpha(row.id == activeTimetableId ? 0.35f : 1f);
                    buttons.addView(select);
                    select.setOnClickListener(
                        v -> {
                          preferences.writeActiveTimetableId(row.id);
                          activeTimetableId = row.id;
                          loadPage();
                        });
                    ImageButton delete =
                        iconButton(R.drawable.ic_delete, R.string.settings_timetable_delete_action);
                    delete.setVisibility(managingTimetables ? View.VISIBLE : View.GONE);
                    delete.setEnabled(selectableTimetableIds.contains(row.id));
                    delete.setAlpha(selectableTimetableIds.contains(row.id) ? 1f : 0.35f);
                    buttons.addView(delete);
                    delete.setOnClickListener(v -> confirmDeleteTimetable(row));
                    selection.setOnClickListener(v -> toggleTimetableSelection(row.id));
                    card.setOnClickListener(
                        v -> {
                          if (managingTimetables) toggleTimetableSelection(row.id);
                          else open(PAGE_SETTINGS, row.id, 0);
                        });
                    card.addView(heading);
                  }
                });
          } catch (RuntimeException error) {
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  showError(error);
                });
          }
        });
  }

  private void createTimetable() {
    final int generation = uiCallbackGuard.nextGeneration();
    executor.execute(
        () -> {
          try {
            String name = nextTimetableName();
            long id = repository.createTimetable(name);
            preferences.writeActiveTimetableId(id);
            postUi(
                generation,
                () -> {
                  activeTimetableId = id;
                  open(PAGE_SETTINGS, id, 0);
                  if (returnToHomeAfterCreate) finish();
                });
          } catch (RuntimeException error) {
            postUi(generation, () -> showError(error));
          }
        });
  }

  private String nextTimetableName() {
    String base = getString(R.string.settings_course_timetable_new_default);
    String candidate = base;
    int suffix = 2;
    List<TimetableEntity> rows = repository.listTimetables();
    while (containsTimetableName(rows, candidate)) {
      candidate = base + " " + suffix++;
    }
    return candidate;
  }

  private boolean containsTimetableName(List<TimetableEntity> rows, String candidate) {
    for (TimetableEntity row : rows) {
      if (row != null && candidate.equalsIgnoreCase(row.name)) return true;
    }
    return false;
  }

  private void loadTimetableSettings() {
    title.setText(R.string.settings_timetable_edit);
    action.setText(R.string.settings_timetable_save);
    action.setOnClickListener(v -> saveTimetable());
    final int generation = pageGeneration;
    executor.execute(
        () -> {
          try {
            timetable = repository.getTimetable(timetableId);
            presets = dao.findAllPresets();
            presetPeriods = dao.findPresetPeriods(timetable.presetId);
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  renderTimetableSettings();
                });
          } catch (RuntimeException error) {
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  showError(error);
                });
          }
        });
  }

  private void renderTimetableSettings() {
    LinearLayout basics = card();
    content.addView(basics, spaced(4));
    timetableName =
        addInlineInput(
            basics, R.string.settings_course_timetable_name, R.drawable.ic_edit, timetable.name);
    timetableDescription =
        addInlineInput(
            basics,
            R.string.settings_course_timetable_description,
            R.drawable.ic_note,
            timetable.description == null ? "" : timetable.description);
    timetableDescription.setSingleLine(false);
    timetableDescription.setMinLines(2);
    timetableStartDate =
        addInlineInput(
            basics,
            R.string.settings_course_timetable_start_date,
            R.drawable.ic_calendar,
            timetable.startDate);
    timetableStartDate.setOnClickListener(v -> chooseStartDate());
    timetableStartDate.setFocusable(false);
    presetChoice =
        addInlineChoice(
            basics,
            R.string.settings_course_timetable_time_preset,
            R.drawable.ic_schedule,
            presetName(timetable.presetId));
    presetChoice.setOnClickListener(v -> choosePreset());
    LinearLayout courses = card();
    content.addView(courses, spaced(16));
    LinearLayout courseHeading = new LinearLayout(this);
    courseHeading.setGravity(Gravity.CENTER_VERTICAL);
    ImageView courseIcon = new ImageView(this);
    courseIcon.setImageResource(R.drawable.ic_timetable);
    courseIcon.setColorFilter(Color.BLACK);
    courseIcon.setPadding(dp(8), dp(8), dp(8), dp(8));
    courseIcon.setBackgroundResource(R.drawable.bg_settings_icon_green);
    courseHeading.addView(courseIcon, new LinearLayout.LayoutParams(dp(40), dp(40)));
    LinearLayout courseLabels = new LinearLayout(this);
    courseLabels.setOrientation(LinearLayout.VERTICAL);
    courseLabels.setGravity(Gravity.CENTER_VERTICAL);
    TextView courseTitle =
        text(getString(R.string.settings_course_management_title), 16, R.color.settings_text);
    courseTitle.setTypeface(null, android.graphics.Typeface.BOLD);
    courseLabels.addView(courseTitle);
    TextView hint =
        text(getString(R.string.settings_course_management_summary), 13, R.color.settings_muted);
    courseLabels.addView(hint, spaced(2));
    LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(0, -2, 1);
    labelsParams.setMargins(dp(12), 0, dp(8), 0);
    courseHeading.addView(courseLabels, labelsParams);
    ImageView courseArrow = new ImageView(this);
    courseArrow.setImageResource(R.drawable.ic_arrow_right);
    courseArrow.setColorFilter(Color.BLACK);
    courseArrow.setContentDescription(getString(R.string.settings_course_management_title));
    courseHeading.addView(courseArrow, new LinearLayout.LayoutParams(dp(32), dp(32)));
    courses.addView(courseHeading);
    courses.setClickable(true);
    courses.setFocusable(true);
    courses.setContentDescription(getString(R.string.settings_course_management_title));
    courses.setOnClickListener(v -> open(PAGE_COURSES, timetableId, 0));
    addErrorSlot();
    bindingPageValues = false;
  }

  private void choosePreset() {
    String[] names = new String[presets.size()];
    for (int i = 0; i < presets.size(); i++) names[i] = presets.get(i).name;
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_course_timetable_time_preset)
        .setSingleChoiceItems(
            names,
            presetIndex(selectedPresetId == 0 ? timetable.presetId : selectedPresetId),
            (dialog, which) -> {
              selectedPresetId = presets.get(which).id;
              presetChoice.setText(presets.get(which).name);
              dirtyState.markDirty();
              dialog.dismiss();
            })
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .show();
  }

  private void saveTimetable() {
    if (savingChanges) return;
    final int generation = pageGeneration;
    try {
      long preset = selectedPresetId == 0 ? timetable.presetId : selectedPresetId;
      String name = timetableName.getText().toString();
      String description = timetableDescription.getText().toString();
      String date = timetableStartDate.getText().toString();
      savingChanges = true;
      action.setEnabled(false);
      action.setAlpha(0.55f);
      executor.execute(
          () -> {
            try {
              repository.updateTimetable(timetableId, name, description, date, preset);
              if (!uiCallbackGuard.accepts(generation)) return;
              postUi(
                  generation,
                  () -> {
                    dirtyState.markSaved();
                    finish();
                  });
            } catch (RuntimeException error) {
              postUi(
                  generation,
                  () -> {
                    savingChanges = false;
                    action.setEnabled(true);
                    action.setAlpha(1f);
                    showError(error);
                  });
            }
          });
    } catch (RuntimeException error) {
      showError(error);
    }
  }

  private void loadCourses() {
    title.setText(R.string.settings_course_management_title);
    action.setVisibility(View.VISIBLE);
    action.setText(
        managingCourses ? R.string.settings_timetable_done : R.string.settings_timetable_manage);
    action.setOnClickListener(
        v -> {
          managingCourses = !managingCourses;
          selectedCourseIds.clear();
          loadPage();
        });
    courseFab.setVisibility(managingCourses ? View.GONE : View.VISIBLE);
    courseFab.setContentDescription(getString(R.string.settings_course_add_title));
    courseFab.setOnClickListener(v -> open(PAGE_COURSE, timetableId, 0));
    if (managingCourses) showManagementHeader(true);
    final int generation = pageGeneration;
    executor.execute(
        () -> {
          try {
            timetable = repository.getTimetable(timetableId);
            List<ScheduleDao.CourseWithMeetings> courses = repository.listCourses(timetableId);
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  Set<Long> courseIds = new HashSet<>();
                  for (ScheduleDao.CourseWithMeetings item : courses) {
                    if (item != null && item.course != null) courseIds.add(item.course.id);
                  }
                  selectableCourseIds =
                      TimetableManagementSelection.selectableIds(courseIds, new HashSet<>());
                  selectedCourseIds.retainAll(selectableCourseIds);
                  updateManagementHeader();
                  if (courses.isEmpty()) {
                    LinearLayout empty = card();
                    ImageView emptyIcon = new ImageView(this);
                    emptyIcon.setImageResource(R.drawable.ic_timetable);
                    emptyIcon.setColorFilter(Color.BLACK);
                    empty.addView(emptyIcon, new LinearLayout.LayoutParams(dp(36), dp(36)));
                    TextView emptyText =
                        text(getString(R.string.settings_course_empty), 14, R.color.settings_muted);
                    empty.addView(emptyText, spaced(8));
                    content.addView(empty, spaced());
                  }
                  for (ScheduleDao.CourseWithMeetings item : courses) {
                    LinearLayout row = card();
                    content.addView(row, spaced());
                    LinearLayout heading = new LinearLayout(this);
                    heading.setGravity(Gravity.CENTER_VERTICAL);
                    CheckBox select = new CheckBox(this);
                    select.setButtonTintList(
                        android.content.res.ColorStateList.valueOf(themeAccent()));
                    select.setBackgroundColor(Color.TRANSPARENT);
                    select.setPadding(0, 0, 0, 0);
                    select.setVisibility(managingCourses ? View.VISIBLE : View.GONE);
                    select.setChecked(selectedCourseIds.contains(item.course.id));
                    heading.addView(select, new LinearLayout.LayoutParams(dp(40), dp(44)));
                    ImageView courseIcon = new ImageView(this);
                    courseIcon.setImageResource(R.drawable.ic_school);
                    courseIcon.setColorFilter(Color.BLACK);
                    courseIcon.setPadding(dp(8), dp(8), dp(8), dp(8));
                    courseIcon.setBackgroundResource(R.drawable.bg_settings_icon_blue);
                    heading.addView(courseIcon, new LinearLayout.LayoutParams(dp(40), dp(40)));
                    View swatch = new View(this);
                    swatch.setBackground(colorDrawable(item.course.color));
                    LinearLayout.LayoutParams swatchParams =
                        new LinearLayout.LayoutParams(dp(12), dp(12));
                    swatchParams.setMargins(dp(8), 0, dp(8), 0);
                    heading.addView(swatch, swatchParams);
                    TextView name = text(item.course.name, 17, R.color.settings_text);
                    name.setTypeface(null, android.graphics.Typeface.BOLD);
                    name.setSingleLine(true);
                    name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1);
                    nameParams.setMargins(dp(10), 0, 0, 0);
                    heading.addView(name, nameParams);
                    row.addView(heading);
                    TextView detail =
                        text(
                            getString(
                                R.string.settings_course_meeting_count,
                                item.meetings == null ? 0 : item.meetings.size()),
                            13,
                            R.color.settings_muted);
                    row.addView(detail, spaced(4));
                    LinearLayout controls = new LinearLayout(this);
                    controls.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                    heading.addView(controls, new LinearLayout.LayoutParams(-2, -2));
                    ImageButton edit = new ImageButton(this);
                    edit.setImageResource(R.drawable.ic_edit);
                    edit.setContentDescription(getString(R.string.settings_course_edit_action));
                    edit.setBackgroundColor(Color.TRANSPARENT);
                    edit.setPadding(dp(10), dp(10), dp(10), dp(10));
                    edit.setVisibility(managingCourses ? View.GONE : View.VISIBLE);
                    controls.addView(edit, new LinearLayout.LayoutParams(dp(44), dp(44)));
                    edit.setOnClickListener(v -> open(PAGE_COURSE, timetableId, item.course.id));
                    ImageButton delete = new ImageButton(this);
                    delete.setImageResource(R.drawable.ic_delete);
                    delete.setContentDescription(getString(R.string.settings_course_delete_action));
                    delete.setBackgroundColor(Color.TRANSPARENT);
                    delete.setPadding(dp(10), dp(10), dp(10), dp(10));
                    delete.setVisibility(managingCourses ? View.GONE : View.VISIBLE);
                    controls.addView(delete, new LinearLayout.LayoutParams(dp(44), dp(44)));
                    delete.setOnClickListener(v -> confirmDeleteCourse(item.course));
                    select.setOnClickListener(v -> toggleCourseSelection(item.course.id));
                    row.setOnClickListener(
                        v -> {
                          if (managingCourses) toggleCourseSelection(item.course.id);
                          else open(PAGE_COURSE, timetableId, item.course.id);
                        });
                  }
                });
          } catch (RuntimeException error) {
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  showError(error);
                });
          }
        });
  }

  private void loadCourseEditor() {
    title.setText(
        courseId == 0 ? R.string.settings_course_add_title : R.string.settings_course_edit_title);
    action.setText(R.string.settings_timetable_save);
    action.setOnClickListener(v -> saveCourse());
    courseFab.setVisibility(View.GONE);
    final int generation = pageGeneration;
    executor.execute(
        () -> {
          try {
            timetable = repository.getTimetable(timetableId);
            presetPeriods = dao.findPresetPeriods(timetable.presetId);
            ScheduleDao.CourseWithMeetings loaded =
                courseId == 0 ? null : repository.getCourse(courseId);
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  renderCourseEditor(loaded);
                });
          } catch (RuntimeException error) {
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  showError(error);
                });
          }
        });
  }

  private void renderCourseEditor(ScheduleDao.CourseWithMeetings loaded) {
    CourseEntity course = loaded == null ? null : loaded.course;
    courseCreatedAt = course == null ? 0 : course.createdAt;
    selectedColor = course == null ? "#3D8BFF" : course.color;
    LinearLayout basics = card();
    content.addView(basics, spaced(4));
    courseName =
        addInlineInput(
            basics,
            R.string.settings_course_name,
            R.drawable.ic_school,
            course == null ? "" : course.name);
    addColorPickerRow(basics);
    courseCredit =
        addInlineInput(
            basics,
            R.string.settings_course_credit,
            R.drawable.ic_credit,
            course == null || course.credit == null ? "" : String.valueOf(course.credit));
    courseCredit.setInputType(
        android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
    courseCategory =
        addInlineInput(
            basics,
            R.string.settings_course_category,
            R.drawable.ic_timetable,
            value(course == null ? null : course.category));
    courseTeacher =
        addInlineInput(
            basics,
            R.string.settings_course_teacher,
            R.drawable.ic_person,
            value(course == null ? null : course.defaultTeacher));
    courseLocation =
        addInlineInput(
            basics,
            R.string.settings_course_location,
            R.drawable.ic_location,
            value(course == null ? null : course.defaultLocation));
    courseRemarks =
        addInlineInput(
            basics,
            R.string.settings_course_remarks,
            R.drawable.ic_note,
            value(course == null ? null : course.remarks));
    courseRemarks.setSingleLine(false);
    courseRemarks.setMinLines(2);
    LinearLayout meetings = card();
    content.addView(meetings, spaced(16));
    LinearLayout meetingHeader = new LinearLayout(this);
    meetingHeader.setGravity(Gravity.CENTER_VERTICAL);
    ImageView meetingIcon = new ImageView(this);
    meetingIcon.setImageResource(R.drawable.ic_schedule);
    meetingIcon.setColorFilter(Color.BLACK);
    meetingIcon.setPadding(dp(7), dp(7), dp(7), dp(7));
    meetingIcon.setBackgroundResource(R.drawable.bg_settings_icon_green);
    meetingHeader.addView(meetingIcon, new LinearLayout.LayoutParams(dp(40), dp(40)));
    LinearLayout meetingText = new LinearLayout(this);
    meetingText.setOrientation(LinearLayout.VERTICAL);
    meetingText.setPadding(dp(10), 0, 0, 0);
    TextView meetingTitle =
        text(getString(R.string.settings_course_meetings_title), 16, R.color.settings_text);
    meetingTitle.setTypeface(null, android.graphics.Typeface.BOLD);
    meetingText.addView(meetingTitle);
    TextView meetingSummary =
        text(
            getString(
                R.string.settings_course_meeting_count,
                TimetableManagerDisplay.meetingCount(
                    courseId == 0, loaded == null ? null : loaded.meetings)),
            13,
            R.color.settings_muted);
    meetingText.addView(meetingSummary);
    meetingHeader.addView(meetingText, new LinearLayout.LayoutParams(0, -2, 1));
    meetings.addView(meetingHeader);
    meetings.setClickable(true);
    meetings.setFocusable(true);
    meetings.setOnClickListener(v -> openMeetingsFromCourseEditor());
    addErrorSlot();
    bindingPageValues = false;
  }

  private void openMeetingsFromCourseEditor() {
    boolean isNewCourse = courseId == 0;
    if (isNewCourse && (courseName == null || courseName.getText().toString().trim().isEmpty())) {
      showError(new IllegalArgumentException(getString(R.string.settings_course_invalid)));
      return;
    }
    if (TimetableManagerDisplay.shouldSaveCourseBeforeOpeningMeetings(
        isNewCourse, dirtyState.shouldConfirmBack())) {
      openMeetingsAfterSave = true;
      saveCourse();
    } else {
      open(PAGE_MEETINGS, timetableId, courseId);
    }
  }

  private void loadMeetings() {
    title.setText(R.string.settings_course_meetings_title);
    action.setText(R.string.settings_timetable_save);
    action.setOnClickListener(v -> saveMeetings());
    courseFab.setVisibility(View.VISIBLE);
    courseFab.setContentDescription(getString(R.string.settings_course_add_meeting));
    courseFab.setOnClickListener(
        v -> {
          addMeetingForm(null);
          dirtyState.markDirty();
        });
    final int generation = pageGeneration;
    executor.execute(
        () -> {
          try {
            timetable = repository.getTimetable(timetableId);
            presetPeriods = dao.findPresetPeriods(timetable.presetId);
            ScheduleDao.CourseWithMeetings loaded = repository.getCourse(courseId);
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  meetingContainer = new LinearLayout(this);
                  meetingContainer.setOrientation(LinearLayout.VERTICAL);
                  content.addView(meetingContainer, new LinearLayout.LayoutParams(-1, -2));
                  meetingForms.clear();
                  if (loaded.meetings == null || loaded.meetings.isEmpty()) {
                    addMeetingForm(null);
                  } else {
                    for (ScheduleDao.MeetingWithWeeks value : loaded.meetings)
                      addMeetingForm(value);
                  }
                  addErrorSlot();
                  bindingPageValues = false;
                });
          } catch (RuntimeException error) {
            postUi(
                generation,
                () -> {
                  if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed())
                    return;
                  showError(error);
                });
          }
        });
  }

  private void applyMeetingModeVisibility(MeetingForm form, int position) {
    boolean usesPeriods = position == 0;
    setMeetingFieldVisibility(form.startPeriod, usesPeriods);
    setMeetingFieldVisibility(form.endPeriod, usesPeriods);
    setMeetingFieldVisibility(form.startTime, !usesPeriods);
    setMeetingFieldVisibility(form.endTime, !usesPeriods);
  }

  private void setMeetingFieldVisibility(View field, boolean visible) {
    View parent = field.getParent() instanceof View ? (View) field.getParent() : field;
    parent.setVisibility(visible ? View.VISIBLE : View.GONE);
  }

  private void addMeetingForm(ScheduleDao.MeetingWithWeeks loaded) {
    LinearLayout box = card();
    meetingContainer.addView(box, spaced());
    MeetingForm form = new MeetingForm(box);
    LinearLayout details = new LinearLayout(this);
    details.setOrientation(LinearLayout.VERTICAL);
    details.setPadding(0, dp(6), 0, 0);
    LinearLayout header = new LinearLayout(this);
    header.setGravity(Gravity.CENTER_VERTICAL);
    TextView heading =
        text(
            getString(R.string.settings_course_meeting_index, meetingForms.size() + 1),
            16,
            R.color.settings_text);
    form.heading = heading;
    heading.setGravity(Gravity.CENTER_VERTICAL);
    heading.setTypeface(null, android.graphics.Typeface.BOLD);
    LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(0, dp(44), 1);
    headingParams.setMargins(0, 0, 0, 0);
    header.addView(heading, headingParams);
    ImageButton collapseButton =
        iconButton(R.drawable.ic_arrow_down, R.string.settings_course_meetings_title);
    collapseButton.setColorFilter(Color.BLACK);
    header.addView(collapseButton, new LinearLayout.LayoutParams(dp(44), dp(44)));
    ImageButton removeButton = new ImageButton(this);
    removeButton.setImageResource(R.drawable.ic_delete);
    removeButton.setContentDescription(getString(R.string.settings_course_remove_meeting));
    removeButton.setBackgroundColor(Color.TRANSPARENT);
    removeButton.setPadding(dp(10), dp(10), dp(10), dp(10));
    header.addView(removeButton, new LinearLayout.LayoutParams(dp(44), dp(44)));
    box.addView(header);
    box.addView(details);
    View.OnClickListener toggleDetails =
        v -> {
          boolean expanded = details.getVisibility() == View.VISIBLE;
          details.setVisibility(expanded ? View.GONE : View.VISIBLE);
          collapseButton.setRotation(expanded ? -90f : 0f);
        };
    collapseButton.setOnClickListener(toggleDetails);
    header.setOnClickListener(toggleDetails);
    form.day =
        addInlineSpinner(
            details,
            R.string.settings_course_day,
            R.drawable.ic_calendar,
            Arrays.asList(
                getString(R.string.settings_course_day_mon),
                getString(R.string.settings_course_day_tue),
                getString(R.string.settings_course_day_wed),
                getString(R.string.settings_course_day_thu),
                getString(R.string.settings_course_day_fri),
                getString(R.string.settings_course_day_sat),
                getString(R.string.settings_course_day_sun)),
            loaded == null ? 0 : Math.max(0, loaded.meeting.dayOfWeek - 1));
    form.mode =
        addInlineSpinner(
            details,
            R.string.settings_course_time_mode,
            R.drawable.ic_schedule,
            Arrays.asList(
                getString(R.string.settings_course_periods_mode),
                getString(R.string.settings_course_clock_mode)),
            loaded != null && CourseMeetingEntity.MODE_CLOCK_RANGE.equals(loaded.meeting.mode)
                ? 1
                : 0);
    List<String> periodNames = new ArrayList<>();
    for (TimetablePresetPeriodEntity period : presetPeriods)
      periodNames.add(getString(R.string.settings_timetable_period_number, period.number));
    if (periodNames.isEmpty()) periodNames.add("1");
    form.startPeriod =
        addInlineSpinner(
            details,
            R.string.settings_course_start_period,
            R.drawable.ic_schedule,
            periodNames,
            loaded == null || loaded.meeting.startPeriod == null
                ? 0
                : loaded.meeting.startPeriod - 1);
    form.endPeriod =
        addInlineSpinner(
            details,
            R.string.settings_course_end_period,
            R.drawable.ic_schedule,
            periodNames,
            loaded == null || loaded.meeting.endPeriod == null
                ? Math.min(1, periodNames.size() - 1)
                : loaded.meeting.endPeriod - 1);
    form.startTime =
        addInlineTimeChip(
            details,
            R.string.settings_course_start_time,
            R.drawable.ic_schedule,
            loaded == null || loaded.meeting.startTime == null
                ? "08:00"
                : loaded.meeting.startTime);
    form.endTime =
        addInlineTimeChip(
            details,
            R.string.settings_course_end_time,
            R.drawable.ic_schedule,
            loaded == null || loaded.meeting.endTime == null ? "08:45" : loaded.meeting.endTime);
    form.weeks =
        addInlineInput(
            details,
            R.string.settings_course_weeks,
            R.drawable.ic_calendar,
            loaded == null ? "1-" + timetable.totalWeeks : weeksText(loaded.weeks));
    form.weeks.setFocusable(false);
    form.weeks.setOnClickListener(v -> showWeekPicker(form.weeks));
    form.teacher =
        addInlineInput(
            details,
            R.string.settings_course_meeting_teacher,
            R.drawable.ic_person,
            value(loaded == null ? null : loaded.meeting.teacher));
    form.location =
        addInlineInput(
            details,
            R.string.settings_course_meeting_location,
            R.drawable.ic_location,
            value(loaded == null ? null : loaded.meeting.location));
    form.remarks =
        addInlineInput(
            details,
            R.string.settings_course_meeting_remarks,
            R.drawable.ic_note,
            value(loaded == null ? null : loaded.meeting.remarks));
    form.mode.setOnItemSelectedListener(
        new android.widget.AdapterView.OnItemSelectedListener() {
          @Override
          public void onItemSelected(
              android.widget.AdapterView<?> parent, View view, int position, long id) {
            applyMeetingModeVisibility(form, position);
            if (!bindingPageValues) dirtyState.markDirty();
          }

          @Override
          public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    applyMeetingModeVisibility(form, form.mode.getSelectedItemPosition());
    removeButton.setOnClickListener(
        v -> {
          if (meetingForms.size() <= 1) {
            showError(
                new IllegalArgumentException(
                    getString(R.string.settings_course_at_least_one_meeting)));
            return;
          }
          meetingForms.remove(form);
          meetingContainer.removeView(box);
          renumberMeetingHeadings();
          dirtyState.markDirty();
        });
    meetingForms.add(form);
  }

  private void renumberMeetingHeadings() {
    for (int index = 0; index < meetingForms.size(); index++) {
      meetingForms
          .get(index)
          .heading
          .setText(getString(R.string.settings_course_meeting_index, index + 1));
    }
  }

  private void saveCourse() {
    if (savingChanges) return;
    final int generation = pageGeneration;
    try {
      CourseEntity course = buildCourseFromFields();
      final boolean wasNewCourse = courseId == 0;
      savingChanges = true;
      action.setEnabled(false);
      action.setAlpha(0.55f);
      executor.execute(
          () -> {
            try {
              List<CourseMeetingEntity> meetings = new ArrayList<>();
              List<List<Integer>> weeks = new ArrayList<>();
              if (courseId == 0) {
                meetings.add(
                    new CourseMeetingEntity(
                        0,
                        0,
                        1,
                        CourseMeetingEntity.MODE_PERIODS,
                        1,
                        Math.min(2, Math.max(1, presetPeriods.size())),
                        null,
                        null,
                        null,
                        null,
                        null));
                weeks.add(allWeeks());
              } else {
                ScheduleDao.CourseWithMeetings existing = repository.getCourse(courseId);
                for (ScheduleDao.MeetingWithWeeks value : existing.meetings) {
                  meetings.add(value.meeting);
                  weeks.add(toWeekNumbers(value.weeks));
                }
              }
              long savedId = repository.saveCourse(course, meetings, weeks, timetable.totalWeeks);
              postUi(
                  generation,
                  () -> {
                    dirtyState.markSaved();
                    if (wasNewCourse || openMeetingsAfterSave) {
                      courseId = savedId;
                      openMeetingsAfterSave = false;
                      open(PAGE_MEETINGS, timetableId, savedId);
                    } else {
                      finish();
                    }
                  });
            } catch (RuntimeException error) {
              postUi(
                  generation,
                  () -> {
                    savingChanges = false;
                    action.setEnabled(true);
                    action.setAlpha(1f);
                    showError(error);
                  });
            }
          });
    } catch (RuntimeException error) {
      showError(error);
    }
  }

  private CourseEntity buildCourseFromFields() {
    String name = courseName.getText().toString().trim();
    Double credit =
        courseCredit.getText().toString().trim().isEmpty()
            ? null
            : Double.parseDouble(courseCredit.getText().toString().trim());
    return new CourseEntity(
        courseId,
        timetableId,
        name,
        selectedColor,
        credit,
        nullable(courseCategory),
        nullable(courseTeacher),
        nullable(courseLocation),
        nullable(courseRemarks),
        courseCreatedAt,
        System.currentTimeMillis(),
        false);
  }

  private List<Integer> allWeeks() {
    List<Integer> weeks = new ArrayList<>();
    for (int week = 1; week <= timetable.totalWeeks; week++) weeks.add(week);
    return weeks;
  }

  private List<Integer> toWeekNumbers(List<MeetingWeekEntity> rows) {
    List<Integer> weeks = new ArrayList<>();
    if (rows != null) {
      for (MeetingWeekEntity row : rows) weeks.add(row.weekNumber);
    }
    return weeks.isEmpty() ? allWeeks() : weeks;
  }

  private void saveMeetings() {
    if (savingChanges) return;
    final int generation = pageGeneration;
    try {
      List<CourseMeetingEntity> meetings = new ArrayList<>();
      List<List<Integer>> weeks = new ArrayList<>();
      for (MeetingForm form : meetingForms) {
        List<Integer> parsedWeeks =
            parseWeeks(form.weeks.getText().toString(), timetable.totalWeeks);
        int day = form.day.getSelectedItemPosition() + 1;
        CourseMeetingEntity meeting =
            form.mode.getSelectedItemPosition() == 0
                ? new CourseMeetingEntity(
                    0,
                    courseId,
                    day,
                    CourseMeetingEntity.MODE_PERIODS,
                    form.startPeriod.getSelectedItemPosition() + 1,
                    form.endPeriod.getSelectedItemPosition() + 1,
                    null,
                    null,
                    nullable(form.teacher),
                    nullable(form.location),
                    nullable(form.remarks))
                : new CourseMeetingEntity(
                    0,
                    courseId,
                    day,
                    CourseMeetingEntity.MODE_CLOCK_RANGE,
                    null,
                    null,
                    form.startTime.getText().toString(),
                    form.endTime.getText().toString(),
                    nullable(form.teacher),
                    nullable(form.location),
                    nullable(form.remarks));
        meetings.add(meeting);
        weeks.add(parsedWeeks);
      }
      savingChanges = true;
      action.setEnabled(false);
      action.setAlpha(0.55f);
      executor.execute(
          () -> {
            try {
              ScheduleDao.CourseWithMeetings existing = repository.getCourse(courseId);
              repository.saveCourse(existing.course, meetings, weeks, timetable.totalWeeks);
              postUi(
                  generation,
                  () -> {
                    dirtyState.markSaved();
                    finish();
                  });
            } catch (RuntimeException error) {
              postUi(
                  generation,
                  () -> {
                    savingChanges = false;
                    action.setEnabled(true);
                    action.setAlpha(1f);
                    showError(error);
                  });
            }
          });
    } catch (RuntimeException error) {
      showError(error);
    }
  }

  private void toggleTimetableSelection(long id) {
    if (!selectableTimetableIds.contains(id)) return;
    if (!selectedTimetableIds.add(id)) selectedTimetableIds.remove(id);
    loadPage();
  }

  private void confirmDeleteTimetable(TimetableEntity timetable) {
    final int generation = pageGeneration;
    if (!selectableTimetableIds.contains(timetable.id)) {
      showError(
          new IllegalArgumentException(getString(R.string.settings_timetable_delete_protected)));
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_course_timetable_delete_title)
        .setMessage(getString(R.string.settings_course_timetable_delete_message, timetable.name))
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(
            R.string.settings_timetable_delete_action,
            (dialog, which) ->
                executor.execute(
                    () -> {
                      try {
                        repository.deleteTimetables(
                            java.util.Collections.singletonList(timetable.id), activeTimetableId);
                        selectedTimetableIds.remove(timetable.id);
                        postUi(generation, this::loadPage);
                      } catch (RuntimeException error) {
                        postUi(generation, () -> showError(error));
                      }
                    }))
        .show();
  }

  private void confirmDeleteSelectedTimetables(List<Long> ids) {
    final int generation = pageGeneration;
    if (!TimetableManagementSelection.canDeleteSelected(
        selectableTimetableIds, new HashSet<>(ids))) {
      showError(new IllegalArgumentException(getString(R.string.settings_timetable_no_selection)));
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_course_timetable_delete_batch_title)
        .setMessage(getString(R.string.settings_course_timetable_delete_batch_message, ids.size()))
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(
            R.string.settings_timetable_delete_action,
            (dialog, which) ->
                executor.execute(
                    () -> {
                      try {
                        repository.deleteTimetables(ids, activeTimetableId);
                        selectedTimetableIds.clear();
                        postUi(generation, this::loadPage);
                      } catch (RuntimeException error) {
                        postUi(generation, () -> showError(error));
                      }
                    }))
        .show();
  }

  private void confirmDeleteCourse(CourseEntity course) {
    final int generation = pageGeneration;
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_course_delete_title)
        .setMessage(getString(R.string.settings_course_delete_message, course.name))
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(
            R.string.settings_timetable_delete_action,
            (dialog, which) ->
                executor.execute(
                    () -> {
                      dao.deleteCourse(course.id);
                      postUi(generation, this::loadPage);
                    }))
        .show();
  }

  private void toggleCourseSelection(long id) {
    if (!selectedCourseIds.add(id)) selectedCourseIds.remove(id);
    loadPage();
  }

  private void confirmDeleteSelectedCourses(List<Long> ids) {
    final int generation = pageGeneration;
    if (ids == null || ids.isEmpty()) {
      showError(new IllegalArgumentException(getString(R.string.settings_course_no_selection)));
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_course_delete_selected_title)
        .setMessage(getString(R.string.settings_course_delete_selected_message, ids.size()))
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(
            R.string.settings_timetable_delete_action,
            (dialog, which) ->
                executor.execute(
                    () -> {
                      for (Long id : ids) dao.deleteCourse(id);
                      selectedCourseIds.clear();
                      postUi(generation, this::loadPage);
                    }))
        .show();
  }

  private EditText addInput(int label, String value, boolean numericOrReadonly) {
    addLabel(label);
    EditText input = input(value);
    content.addView(input, spaced(4));
    return input;
  }

  private EditText addInputIn(LinearLayout parent, int label, String value) {
    TextView caption = text(getString(label), 13, R.color.settings_muted);
    parent.addView(caption, spaced(5));
    EditText edit = input(value);
    parent.addView(edit, spaced(3));
    return edit;
  }

  private TextView addInlineChoice(LinearLayout parent, int label, int iconRes, String value) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(4), 0, dp(4));
    ImageView icon = new ImageView(this);
    icon.setImageResource(iconRes);
    icon.setColorFilter(Color.BLACK);
    icon.setBackgroundResource(R.drawable.bg_settings_icon_blue);
    icon.setPadding(dp(8), dp(8), dp(8), dp(8));
    row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
    TextView caption = text(getString(label), 14, R.color.settings_muted);
    caption.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(0, dp(52), 0.85f);
    captionParams.setMargins(dp(10), 0, dp(8), 0);
    row.addView(caption, captionParams);
    TextView choice = text(value, 16, R.color.settings_text);
    choice.setGravity(Gravity.CENTER);
    choice.setSingleLine(true);
    choice.setEllipsize(android.text.TextUtils.TruncateAt.END);
    choice.setPadding(dp(12), 0, dp(36), 0);
    choice.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(16)));
    row.addView(choice, new LinearLayout.LayoutParams(0, dp(52), 1.55f));
    parent.addView(row, spaced(2));
    return choice;
  }

  private EditText addInlineInput(LinearLayout parent, int label, int iconRes, String value) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(4), 0, dp(4));
    ImageView icon = new ImageView(this);
    icon.setImageResource(iconRes);
    icon.setColorFilter(Color.BLACK);
    icon.setBackgroundResource(R.drawable.bg_settings_icon_blue);
    icon.setPadding(dp(8), dp(8), dp(8), dp(8));
    row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
    String labelText = getString(label);
    String[] labelParts = labelText.split("\\n", 2);
    TextView caption = text(labelParts[0], 14, R.color.settings_muted);
    caption.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(0, dp(52), 0.85f);
    captionParams.setMargins(dp(10), 0, dp(8), 0);
    row.addView(caption, captionParams);
    EditText edit = input(value);
    if (labelParts.length == 2 && value.trim().isEmpty()) edit.setHint(labelParts[1]);
    watchDirty(edit);
    edit.setMinHeight(dp(48));
    edit.setPadding(dp(10), 0, dp(10), 0);
    row.addView(edit, new LinearLayout.LayoutParams(0, dp(52), 1.55f));
    parent.addView(row, spaced(2));
    return edit;
  }

  private void addColorPickerRow(LinearLayout parent) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(6), 0, dp(6));
    ImageView icon = new ImageView(this);
    icon.setImageResource(R.drawable.ic_palette);
    icon.setColorFilter(Color.BLACK);
    icon.setBackgroundResource(R.drawable.bg_settings_icon_blue);
    icon.setPadding(dp(8), dp(8), dp(8), dp(8));
    row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
    TextView label = text(getString(R.string.settings_course_color), 14, R.color.settings_muted);
    label.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams colorLabelParams = new LinearLayout.LayoutParams(0, dp(48), 1);
    colorLabelParams.setMargins(dp(10), 0, 0, 0);
    row.addView(label, colorLabelParams);
    courseColorSwatch = new View(this);
    courseColorSwatch.setBackground(colorDrawable(selectedColor));
    LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(dp(32), dp(32));
    swatchParams.setMargins(dp(8), 0, dp(8), 0);
    row.addView(courseColorSwatch, swatchParams);
    row.setClickable(true);
    row.setFocusable(true);
    row.setOnClickListener(v -> showColorPicker());
    parent.addView(row, spaced(4));
  }

  private GradientDrawable colorDrawable(String color) {
    GradientDrawable drawable = new GradientDrawable();
    try {
      drawable.setColor(Color.parseColor(color));
    } catch (IllegalArgumentException error) {
      drawable.setColor(themeAccent());
    }
    drawable.setShape(GradientDrawable.OVAL);
    drawable.setStroke(dp(1), getColor(R.color.settings_muted));
    return drawable;
  }

  private void showColorPicker() {
    ColorPickerView picker = new ColorPickerView(this, selectedColor);
    LinearLayout wrapper = new LinearLayout(this);
    wrapper.setOrientation(LinearLayout.VERTICAL);
    wrapper.setPadding(dp(12), dp(12), dp(12), dp(8));
    wrapper.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(20)));
    wrapper.addView(picker, new LinearLayout.LayoutParams(-1, dp(230)));
    View preview = new View(this);
    preview.setBackground(colorDrawable(picker.getColorHex()));
    LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, dp(36));
    previewParams.topMargin = dp(10);
    wrapper.addView(preview, previewParams);
    TextView hex = text(picker.getColorHex(), 14, R.color.settings_muted);
    hex.setGravity(Gravity.CENTER);
    wrapper.addView(hex, new LinearLayout.LayoutParams(-1, dp(28)));
    picker.setOnColorChanged(
        color -> {
          preview.setBackground(colorDrawable(color));
          hex.setText(color);
        });
    showStyledDialog(
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_course_color)
            .setView(wrapper)
            .setNegativeButton(R.string.settings_timetable_cancel, null)
            .setPositiveButton(
                R.string.settings_timetable_confirm,
                (dialog, which) -> {
                  selectedColor = picker.getColorHex();
                  if (courseColorSwatch != null)
                    courseColorSwatch.setBackground(colorDrawable(selectedColor));
                  dirtyState.markDirty();
                })
            .create());
  }

  private Spinner addInlineSpinner(
      LinearLayout parent, int label, int iconRes, List<String> values, int selection) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    ImageView icon = new ImageView(this);
    icon.setImageResource(iconRes);
    icon.setColorFilter(Color.BLACK);
    icon.setBackgroundResource(R.drawable.bg_settings_icon_blue);
    icon.setPadding(dp(8), dp(8), dp(8), dp(8));
    row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
    TextView caption = text(getString(label), 14, R.color.settings_muted);
    caption.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(0, dp(52), 1);
    captionParams.setMargins(dp(10), 0, dp(8), 0);
    row.addView(caption, captionParams);
    Spinner spinner = new Spinner(this);
    ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.item_settings_spinner, values);
    adapter.setDropDownViewResource(R.layout.item_settings_spinner_dropdown);
    spinner.setAdapter(adapter);
    spinner.setPopupBackgroundDrawable(getDrawable(R.drawable.bg_settings_spinner_popup));
    spinner.setDropDownVerticalOffset(dp(4));
    spinner.setSelection(Math.min(Math.max(selection, 0), values.size() - 1));
    spinner.setOnItemSelectedListener(
        new android.widget.AdapterView.OnItemSelectedListener() {
          @Override
          public void onItemSelected(
              android.widget.AdapterView<?> parent, View view, int position, long id) {
            if (!bindingPageValues) dirtyState.markDirty();
          }

          @Override
          public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    spinner.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(16)));
    row.addView(spinner, new LinearLayout.LayoutParams(0, dp(52), 1.55f));
    parent.addView(row, spaced(2));
    return spinner;
  }

  private TextView addInlineTimeChip(LinearLayout parent, int label, int iconRes, String time) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    ImageView icon = new ImageView(this);
    icon.setImageResource(iconRes);
    icon.setColorFilter(Color.BLACK);
    icon.setBackgroundResource(R.drawable.bg_settings_icon_blue);
    icon.setPadding(dp(8), dp(8), dp(8), dp(8));
    row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
    TextView caption = text(getString(label), 14, R.color.settings_muted);
    caption.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(0, dp(52), 1);
    captionParams.setMargins(dp(10), 0, dp(8), 0);
    row.addView(caption, captionParams);
    TextView chip = text(time, 15, R.color.settings_text);
    chip.setGravity(Gravity.CENTER);
    chip.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(16)));
    chip.setFocusable(true);
    chip.setClickable(true);
    chip.setContentDescription(getString(label));
    row.addView(chip, new LinearLayout.LayoutParams(0, dp(52), 1.55f));
    parent.addView(row, spaced(2));
    chip.setOnClickListener(
        v -> {
          String[] split = chip.getText().toString().split(":");
          View pickerContent =
              getLayoutInflater().inflate(R.layout.dialog_time_picker, null, false);
          TimePicker picker = pickerContent.findViewById(R.id.timetable_time_picker);
          picker.setIs24HourView(true);
          picker.setHour(Integer.parseInt(split[0]));
          picker.setMinute(Integer.parseInt(split[1]));
          showStyledDialog(
              new AlertDialog.Builder(this)
                  .setTitle(R.string.settings_timetable_select_time)
                  .setView(pickerContent)
                  .setNegativeButton(R.string.settings_timetable_cancel, null)
                  .setPositiveButton(
                      R.string.settings_timetable_confirm,
                      (dialog, which) -> {
                        chip.setText(
                            String.format(
                                Locale.ROOT, "%02d:%02d", picker.getHour(), picker.getMinute()));
                        dirtyState.markDirty();
                      })
                  .create());
        });
    return chip;
  }

  private Spinner addSpinner(LinearLayout parent, int label, List<String> values, int selection) {
    TextView caption = text(getString(label), 13, R.color.settings_muted);
    parent.addView(caption, spaced(5));
    Spinner spinner = new Spinner(this);
    ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.item_settings_spinner, values);
    adapter.setDropDownViewResource(R.layout.item_settings_spinner_dropdown);
    spinner.setAdapter(adapter);
    spinner.setPopupBackgroundDrawable(getDrawable(R.drawable.bg_settings_spinner_popup));
    spinner.setDropDownVerticalOffset(dp(4));
    spinner.setSelection(Math.min(Math.max(selection, 0), values.size() - 1));
    spinner.setOnItemSelectedListener(
        new android.widget.AdapterView.OnItemSelectedListener() {
          @Override
          public void onItemSelected(
              android.widget.AdapterView<?> parent, View view, int position, long id) {
            if (!bindingPageValues) dirtyState.markDirty();
          }

          @Override
          public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    spinner.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(16)));
    parent.addView(spinner, spaced(3));
    return spinner;
  }

  private TextView addTimeChip(LinearLayout parent, int label, String time) {
    TextView caption = text(getString(label), 13, R.color.settings_muted);
    parent.addView(caption, spaced(5));
    TextView chip = text(time, 16, R.color.settings_text);
    chip.setGravity(Gravity.CENTER);
    chip.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(16)));
    parent.addView(chip, spaced(3));
    chip.setOnClickListener(
        v -> {
          String[] split = chip.getText().toString().split(":");
          View pickerContent =
              getLayoutInflater().inflate(R.layout.dialog_time_picker, null, false);
          TimePicker picker = pickerContent.findViewById(R.id.timetable_time_picker);
          picker.setIs24HourView(true);
          picker.setHour(Integer.parseInt(split[0]));
          picker.setMinute(Integer.parseInt(split[1]));
          showStyledDialog(
              new AlertDialog.Builder(this)
                  .setTitle(R.string.settings_timetable_select_time)
                  .setView(pickerContent)
                  .setNegativeButton(R.string.settings_timetable_cancel, null)
                  .setPositiveButton(
                      R.string.settings_timetable_confirm,
                      (dialog, which) -> {
                        chip.setText(
                            String.format(
                                Locale.ROOT, "%02d:%02d", picker.getHour(), picker.getMinute()));
                        dirtyState.markDirty();
                      })
                  .create());
        });
    return chip;
  }

  private void chooseStartDate() {
    try {
      LocalDate current = LocalDate.parse(timetableStartDate.getText().toString());
      new DatePickerDialog(
              this,
              (picker, year, month, day) -> {
                LocalDate chosen = LocalDate.of(year, month + 1, day);
                LocalDate monday = chosen.with(java.time.DayOfWeek.MONDAY);
                timetableStartDate.setText(monday.toString());
              },
              current.getYear(),
              current.getMonthValue() - 1,
              current.getDayOfMonth())
          .show();
    } catch (RuntimeException error) {
      showError(error);
    }
  }

  private void open(String targetPage, long targetTimetable, long targetCourse) {
    Intent intent = new Intent(this, TimetableManagerActivity.class);
    intent.putExtra(EXTRA_PAGE, targetPage);
    intent.putExtra(EXTRA_TIMETABLE_ID, targetTimetable);
    intent.putExtra(EXTRA_COURSE_ID, targetCourse);
    startActivity(intent);
  }

  private String presetName(long id) {
    for (TimetablePresetEntity preset : presets) if (preset.id == id) return preset.name;
    return getString(R.string.settings_timetable_builtin_name);
  }

  private int presetIndex(long id) {
    for (int i = 0; i < presets.size(); i++) if (presets.get(i).id == id) return i;
    return 0;
  }

  private String weeksText(List<MeetingWeekEntity> weeks) {
    if (weeks == null || weeks.isEmpty()) return "1-" + timetable.totalWeeks;
    List<Integer> sorted = new ArrayList<>();
    for (MeetingWeekEntity week : weeks) sorted.add(week.weekNumber);
    java.util.Collections.sort(sorted);
    boolean range = true;
    for (int i = 1; i < sorted.size(); i++)
      if (sorted.get(i) != sorted.get(i - 1) + 1) range = false;
    if (range) return sorted.get(0) + "-" + sorted.get(sorted.size() - 1);
    StringBuilder value = new StringBuilder();
    for (Integer week : sorted) {
      if (value.length() > 0) value.append(',');
      value.append(week);
    }
    return value.toString();
  }

  private static String value(String value) {
    return value == null ? "" : value;
  }

  private static String nullable(EditText input) {
    return input == null ? null : nullable(input.getText().toString());
  }

  private static String nullable(String value) {
    return value == null || value.trim().isEmpty() ? null : value.trim();
  }

  private void showWeekPicker(EditText target) {
    int totalWeeks = timetable.totalWeeks;
    Set<Integer> selected = new HashSet<>();
    try {
      selected.addAll(parseWeeks(target.getText().toString(), totalWeeks));
    } catch (RuntimeException ignored) {
      selected.clear();
    }
    LinearLayout wrapper = new LinearLayout(this);
    wrapper.setOrientation(LinearLayout.VERTICAL);
    wrapper.setPadding(dp(12), dp(8), dp(12), dp(4));
    wrapper.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(20)));
    RadioGroup presets = new RadioGroup(this);
    presets.setOrientation(LinearLayout.HORIZONTAL);
    RadioButton odd = weekPresetButton(R.string.settings_course_weeks_odd);
    RadioButton even = weekPresetButton(R.string.settings_course_weeks_even);
    RadioButton all = weekPresetButton(R.string.settings_course_weeks_all);
    presets.addView(odd, new RadioGroup.LayoutParams(0, dp(48), 1));
    presets.addView(even, new RadioGroup.LayoutParams(0, dp(48), 1));
    presets.addView(all, new RadioGroup.LayoutParams(0, dp(48), 1));
    wrapper.addView(presets);
    GridLayout grid = new GridLayout(this);
    grid.setColumnCount(Math.min(5, Math.max(1, totalWeeks)));
    grid.setUseDefaultMargins(false);
    CheckBox[] boxes = new CheckBox[totalWeeks];
    boolean[] applyingPreset = {false};
    for (int week = 1; week <= totalWeeks; week++) {
      final int currentWeek = week;
      CheckBox box = new CheckBox(this);
      box.setText(String.valueOf(currentWeek));
      box.setTextSize(14);
      box.setTextColor(getColor(R.color.settings_text));
      box.setButtonTintList(android.content.res.ColorStateList.valueOf(themeAccent()));
      box.setBackgroundColor(Color.TRANSPARENT);
      box.setPadding(dp(4), 0, dp(4), 0);
      box.setGravity(Gravity.CENTER);
      box.setContentDescription(String.valueOf(currentWeek));
      box.setChecked(selected.contains(currentWeek));
      box.setOnCheckedChangeListener(
          (button, checked) -> {
            if (applyingPreset[0]) return;
            if (checked) selected.add(currentWeek);
            else selected.remove(currentWeek);
            applyingPreset[0] = true;
            presets.clearCheck();
            applyingPreset[0] = false;
          });
      boxes[week - 1] = box;
      grid.addView(box, new GridLayout.LayoutParams());
    }
    wrapper.addView(grid, new LinearLayout.LayoutParams(-1, -2));
    presets.setOnCheckedChangeListener(
        (group, checkedId) -> {
          if (checkedId == -1) return;
          applyingPreset[0] = true;
          selected.clear();
          for (int i = 0; i < boxes.length; i++) {
            boolean checked =
                checkedId == odd.getId()
                    ? (i % 2 == 0)
                    : checkedId == even.getId() ? (i % 2 == 1) : true;
            if (checked) selected.add(i + 1);
            boxes[i].setChecked(checked);
          }
          applyingPreset[0] = false;
        });
    if (selected.size() == totalWeeks) all.setChecked(true);
    else if (isOddWeeks(selected, totalWeeks)) odd.setChecked(true);
    else if (isEvenWeeks(selected, totalWeeks)) even.setChecked(true);
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_course_weeks_picker_title)
            .setView(wrapper)
            .setNegativeButton(R.string.settings_timetable_cancel, null)
            .setPositiveButton(
                R.string.settings_timetable_confirm,
                (ignored, which) -> {
                  target.setText(formatWeeks(selected));
                })
            .create();
    showStyledDialog(dialog);
  }

  private RadioButton weekPresetButton(int label) {
    RadioButton button = new RadioButton(this);
    button.setId(View.generateViewId());
    button.setText(label);
    button.setTextSize(14);
    button.setTextColor(getColor(R.color.settings_muted));
    button.setButtonTintList(android.content.res.ColorStateList.valueOf(themeAccent()));
    button.setBackgroundColor(Color.TRANSPARENT);
    button.setPadding(0, 0, 0, 0);
    button.setGravity(Gravity.CENTER);
    return button;
  }

  private boolean isOddWeeks(Set<Integer> selected, int total) {
    if (selected.isEmpty()) return false;
    for (int week = 1; week <= total; week++)
      if ((week % 2 == 1) != selected.contains(week)) return false;
    return true;
  }

  private boolean isEvenWeeks(Set<Integer> selected, int total) {
    if (selected.isEmpty()) return false;
    for (int week = 1; week <= total; week++)
      if ((week % 2 == 0) != selected.contains(week)) return false;
    return true;
  }

  private String formatWeeks(Set<Integer> weeks) {
    if (weeks.isEmpty()) return "";
    List<Integer> sorted = new ArrayList<>(weeks);
    java.util.Collections.sort(sorted);
    StringBuilder result = new StringBuilder();
    int start = sorted.get(0);
    int previous = start;
    for (int i = 1; i <= sorted.size(); i++) {
      int current = i == sorted.size() ? Integer.MIN_VALUE : sorted.get(i);
      if (current != previous + 1) {
        if (result.length() > 0) result.append(',');
        if (start == previous) result.append(start);
        else result.append(start).append('-').append(previous);
        if (i < sorted.size()) {
          start = current;
          previous = current;
        }
      } else {
        previous = current;
      }
    }
    return result.toString();
  }

  private List<Integer> parseWeeks(String raw, int total) {
    List<Integer> result = new ArrayList<>();
    try {
      for (String token : raw.split(",")) {
        String part = token.trim();
        if (part.isEmpty()) continue;
        if (part.contains("-")) {
          String[] ends = part.split("-", -1);
          if (ends.length != 2)
            throw new IllegalArgumentException(getString(R.string.settings_course_weeks_invalid));
          int first = Integer.parseInt(ends[0].trim()), last = Integer.parseInt(ends[1].trim());
          if (first < 1 || last > total || last < first)
            throw new IllegalArgumentException(getString(R.string.settings_course_weeks_invalid));
          for (int week = first; week <= last; week++) if (!result.contains(week)) result.add(week);
        } else {
          int week = Integer.parseInt(part);
          if (week < 1 || week > total)
            throw new IllegalArgumentException(getString(R.string.settings_course_weeks_invalid));
          if (!result.contains(week)) result.add(week);
        }
      }
    } catch (NumberFormatException error) {
      throw new IllegalArgumentException(getString(R.string.settings_course_weeks_invalid));
    }
    if (result.isEmpty())
      throw new IllegalArgumentException(getString(R.string.settings_course_weeks_invalid));
    return result;
  }

  private LinearLayout card() {
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(16), dp(14), dp(16), dp(14));
    card.setBackgroundResource(R.drawable.bg_settings_card);
    return card;
  }

  private void addLabel(int res) {
    TextView label = text(getString(res), 14, R.color.settings_muted);
    content.addView(label, spaced(10));
  }

  private void watchDirty(EditText edit) {
    edit.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence value, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence value, int start, int before, int count) {
            if (!bindingPageValues) dirtyState.markDirty();
          }

          @Override
          public void afterTextChanged(Editable value) {}
        });
  }

  private EditText input(String hint) {
    EditText edit = new EditText(this);
    edit.setSingleLine(true);
    edit.setText(hint);
    edit.setTextSize(15);
    edit.setGravity(Gravity.CENTER);
    edit.setTextColor(getColor(R.color.settings_text));
    edit.setHintTextColor(getColor(R.color.settings_muted));
    edit.setPadding(dp(16), 0, dp(16), 0);
    edit.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(16)));
    edit.setMinHeight(dp(52));
    return edit;
  }

  private View wrapDialog(View child) {
    LinearLayout wrapper = new LinearLayout(this);
    wrapper.setPadding(dp(20), dp(12), dp(20), 0);
    wrapper.addView(child, new LinearLayout.LayoutParams(-1, dp(56)));
    return wrapper;
  }

  private TextView text(String value, int size, int color) {
    TextView text = new TextView(this);
    text.setText(value);
    text.setTextSize(size);
    text.setTextColor(color == R.color.settings_accent ? themeAccent() : getColor(color));
    return text;
  }

  private ImageButton iconButton(int iconRes, int descriptionRes) {
    ImageButton button = new ImageButton(this);
    button.setImageResource(iconRes);
    button.setContentDescription(getString(descriptionRes));
    button.setBackgroundResource(android.R.color.transparent);
    button.setColorFilter(Color.BLACK);
    button.setPadding(dp(10), dp(10), dp(10), dp(10));
    button.setMinimumWidth(dp(44));
    button.setMinimumHeight(dp(44));
    return button;
  }

  private LinearLayout.LayoutParams spaced() {
    return spaced(8);
  }

  private LinearLayout.LayoutParams spaced(int top) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.topMargin = dp(top);
    return p;
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private int parseThemeColor(@androidx.annotation.Nullable String value) {
    if (value == null || value.trim().isEmpty()) {
      return getColor(R.color.settings_accent);
    }
    try {
      return Color.parseColor(value);
    } catch (IllegalArgumentException error) {
      return getColor(R.color.settings_accent);
    }
  }

  private int themeAccent() {
    return themeColor == 0 ? getColor(R.color.settings_accent) : themeColor;
  }

  private void applyThemeColor() {
    int color = themeAccent();
    int background = ColorUtils.blendARGB(getColor(R.color.settings_background), color, 0.08f);
    rootContainer.setBackgroundColor(background);
    if (rootView != null) {
      rootView.setBackgroundColor(background);
    }
    getWindow().setStatusBarColor(background);
    getWindow().setNavigationBarColor(background);
    if (action != null) {
      action.setTextColor(color);
      action.setBackground(
          createRoundedColorBackground(ColorUtils.setAlphaComponent(color, 24), dp(20)));
    }
    if (courseFab != null) {
      courseFab.setBackground(createRoundedColorBackground(color, dp(28)));
      courseFab.setColorFilter(Color.BLACK);
    }
    if (managementDeleteFab != null) {
      managementDeleteFab.setBackground(createRoundedColorBackground(color, dp(28)));
      managementDeleteFab.setColorFilter(Color.BLACK);
    }
    applyThemeToViewTree(rootContainer);
    if (courseFab != null) {
      courseFab.setBackground(createRoundedColorBackground(color, dp(28)));
      courseFab.setColorFilter(Color.BLACK);
    }
    if (managementDeleteFab != null) {
      managementDeleteFab.setBackground(createRoundedColorBackground(color, dp(28)));
      managementDeleteFab.setColorFilter(Color.BLACK);
    }
  }

  private int contrastColor(int color) {
    return ColorUtils.calculateLuminance(color) > 0.55 ? Color.DKGRAY : Color.WHITE;
  }

  private int inputBackgroundColor() {
    return ColorUtils.blendARGB(getColor(R.color.settings_background), themeAccent(), 0.10f);
  }

  private void applyThemeToViewTree(View view) {
    if (view == null) return;
    if (view instanceof EditText) {
      ((EditText) view).setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(16)));
      ((EditText) view).setGravity(Gravity.CENTER);
      ((EditText) view)
          .setTextColor(
              ColorUtils.blendARGB(getColor(R.color.settings_text), themeAccent(), 0.16f));
      ((EditText) view)
          .setHintTextColor(
              ColorUtils.blendARGB(getColor(R.color.settings_muted), themeAccent(), 0.24f));
    } else if (view instanceof Spinner) {
      view.setBackground(createRoundedColorBackground(inputBackgroundColor(), dp(16)));
    } else if (view instanceof ImageView && view != courseFab && view != managementDeleteFab) {
      ((ImageView) view).setColorFilter(Color.BLACK);
    } else if (view instanceof CheckBox) {
      ((CheckBox) view)
          .setButtonTintList(android.content.res.ColorStateList.valueOf(themeAccent()));
    }
    if (view instanceof android.view.ViewGroup) {
      android.view.ViewGroup group = (android.view.ViewGroup) view;
      for (int index = 0; index < group.getChildCount(); index++) {
        applyThemeToViewTree(group.getChildAt(index));
      }
    }
  }

  private GradientDrawable createRoundedColorBackground(int color, int radiusDp) {
    GradientDrawable background = new GradientDrawable();
    background.setColor(color);
    background.setCornerRadius(radiusDp);
    return background;
  }

  private AlertDialog showStyledDialog(AlertDialog dialog) {
    dialog.show();
    styleDialog(dialog);
    return dialog;
  }

  private void styleDialog(AlertDialog dialog) {
    android.view.Window window = dialog.getWindow();
    if (window != null) {
      window.setBackgroundDrawable(
          createRoundedColorBackground(
              ColorUtils.blendARGB(getColor(R.color.settings_card), themeAccent(), 0.06f), dp(28)));
      window.setDimAmount(0.28f);
    }
    int titleId = dialog.getContext().getResources().getIdentifier("alertTitle", "id", "android");
    TextView titleView = titleId == 0 ? null : dialog.findViewById(titleId);
    if (titleView != null) {
      titleView.setTextColor(getColor(R.color.settings_text));
      titleView.setTextSize(20);
    }
    for (int which :
        new int[] {
          AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL
        }) {
      TextView button = dialog.getButton(which);
      if (button != null) {
        button.setAllCaps(false);
        button.setTextColor(themeAccent());
        button.setMinHeight(dp(48));
      }
    }
  }

  private void addErrorSlot() {
    errorText = text("", 14, R.color.settings_muted);
    content.addView(errorText, spaced(8));
  }

  private void showError(RuntimeException error) {
    if (errorText == null) addErrorSlot();
    bindingPageValues = false;
    String message = error.getMessage() == null ? "" : error.getMessage();
    if (message.equals(getString(R.string.settings_course_at_least_one_meeting))
        || message.equals(getString(R.string.settings_course_weeks_invalid))) {
      errorText.setText(message);
      return;
    }
    int resource = R.string.settings_timetable_invalid;
    if (message.contains("Timetable name"))
      resource = R.string.settings_course_timetable_name_invalid;
    else if (message.contains("date"))
      resource = R.string.settings_course_timetable_start_date_invalid;
    else if (message.contains("week") || message.contains("Week"))
      resource = R.string.settings_course_weeks_invalid;
    else if (message.contains("preset") || message.contains("Preset"))
      resource = R.string.settings_course_preset_invalid;
    else if (message.contains("course")
        || message.contains("meeting")
        || message.contains("period")
        || message.contains("For input string")) resource = R.string.settings_course_invalid;
    else if (message.contains("At least one class meeting"))
      resource = R.string.settings_course_at_least_one_meeting;
    errorText.setText(getString(resource));
  }

  @Override
  protected void onDestroy() {
    uiCallbackGuard.destroy();
    if (keyboardVisibilityHelper != null) keyboardVisibilityHelper.detachFocusListener();
    executor.shutdownNow();
    preferences.close();
    super.onDestroy();
  }

  private interface ColorChangedListener {
    void onChanged(String color);
  }

  private static final class ColorPickerView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] hsv = new float[] {210f, 0.75f, 1f};
    private float hueHeight;
    private ColorChangedListener listener;

    ColorPickerView(android.content.Context context, String initial) {
      super(context);
      try {
        Color.colorToHSV(Color.parseColor(initial), hsv);
      } catch (IllegalArgumentException ignored) {
      }
      setFocusable(true);
    }

    @Override
    protected void onDraw(Canvas canvas) {
      super.onDraw(canvas);
      float width = getWidth();
      float height = getHeight();
      float squareHeight = Math.max(dp(150), height - dp(46));
      hueHeight = squareHeight + dp(16);
      paint.setShader(
          new LinearGradient(
              0,
              0,
              width,
              0,
              Color.WHITE,
              Color.HSVToColor(new float[] {hsv[0], 1f, 1f}),
              Shader.TileMode.CLAMP));
      canvas.drawRect(0, 0, width, squareHeight, paint);
      paint.setShader(
          new LinearGradient(
              0, 0, 0, squareHeight, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP));
      canvas.drawRect(0, 0, width, squareHeight, paint);
      paint.setShader(
          new LinearGradient(
              0,
              0,
              width,
              0,
              new int[] {
                Color.RED,
                Color.YELLOW,
                Color.GREEN,
                Color.CYAN,
                Color.BLUE,
                Color.MAGENTA,
                Color.RED
              },
              null,
              Shader.TileMode.CLAMP));
      canvas.drawRect(0, hueHeight, width, height, paint);
      paint.setShader(null);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(dp(2));
      paint.setColor(Color.WHITE);
      canvas.drawCircle(hsv[1] * width, (1f - hsv[2]) * squareHeight, dp(8), paint);
      float hueX = hsv[0] / 360f * width;
      canvas.drawCircle(hueX, hueHeight + (height - hueHeight) / 2f, dp(8), paint);
      paint.setStyle(Paint.Style.FILL);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent event) {
      if (event.getAction() != android.view.MotionEvent.ACTION_DOWN
          && event.getAction() != android.view.MotionEvent.ACTION_MOVE
          && event.getAction() != android.view.MotionEvent.ACTION_UP) return true;
      float squareHeight = Math.max(dp(150), getHeight() - dp(46));
      if (event.getY() <= squareHeight) {
        hsv[1] = clamp(event.getX() / Math.max(1f, getWidth()));
        hsv[2] = clamp(1f - event.getY() / Math.max(1f, squareHeight));
      } else {
        hsv[0] = clamp(event.getX() / Math.max(1f, getWidth())) * 360f;
      }
      invalidate();
      if (listener != null) listener.onChanged(getColorHex());
      return true;
    }

    void setOnColorChanged(ColorChangedListener listener) {
      this.listener = listener;
    }

    String getColorHex() {
      return String.format(Locale.ROOT, "#%06X", 0xFFFFFF & Color.HSVToColor(hsv));
    }

    private float clamp(float value) {
      return Math.max(0f, Math.min(1f, value));
    }

    private int dp(int value) {
      return Math.round(value * getResources().getDisplayMetrics().density);
    }
  }

  private final class MeetingForm {
    final LinearLayout box;
    Spinner day, mode, startPeriod, endPeriod;
    EditText weeks, teacher, location, remarks;
    TextView heading, startTime, endTime;

    MeetingForm(LinearLayout box) {
      this.box = box;
    }
  }
}
