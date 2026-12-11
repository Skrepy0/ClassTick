package com.skrepy.classtick.ui.settings;

import android.Manifest;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.TimePicker;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.skrepy.classtick.AppExecutors;
import com.skrepy.classtick.R;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.ScheduleDatabase;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferences;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
import com.skrepy.classtick.data.reminders.ClassReminderAccess;
import com.skrepy.classtick.data.reminders.ClassReminderCoordinator;
import com.skrepy.classtick.data.settings.TimetableJsonImportRepository;
import com.skrepy.classtick.data.settings.TimetablePresetRepository;
import com.skrepy.classtick.data.settings.TimetableTransferController;
import com.skrepy.classtick.ui.common.BackgroundImageLoader;
import com.skrepy.classtick.ui.common.KeyboardVisibilityHelper;
import com.skrepy.classtick.ui.common.UiCallbackGuard;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

public final class SettingsDetailActivity extends AppCompatActivity {
  static final String EXTRA_PRESET_ID = "timetable_preset_id";
  static final String EXTRA_TIMETABLE_PAGE = "timetable_page";
  static final String PAGE_BASE = "base";
  static final String PAGE_PERIODS = "periods";
  private static final int REQUEST_IMPORT_JSON = 4101;
  private static final int REQUEST_BACKGROUND_IMAGE = 4102;
  private static final int REQUEST_EXPORT_JSON = 4103;
  private static final int REQUEST_POST_NOTIFICATIONS = 4104;
  private static final String STATE_PENDING_EXPORT_TIMETABLE_ID = "pending_export_timetable_id";
  private static final String THEME_SURFACE_TAG = "settings_theme_surface";
  private static final String THEME_TEXT_TAG = "settings_theme_text";
  private static final String THEME_MUTED_TAG = "settings_theme_muted";
  private SchedulePreferencesStore preferencesStore;
  private TimetablePresetRepository presetRepository;
  private TimetableTransferController transferController;
  private ScheduleDao scheduleDao;
  private long pendingExportTimetableId;
  private final ExecutorService executor = AppExecutors.newSerialExecutor();
  private final UiCallbackGuard uiCallbackGuard = new UiCallbackGuard();
  private KeyboardVisibilityHelper keyboardVisibilityHelper;
  private LinearLayout content;
  private View detailRoot;
  private ScrollView detailScroll;
  private View detailScrollContent;
  private int detailScrollContentBaseBottom;
  private int detailImeBottomInset;
  private TextView title;
  private com.skrepy.classtick.update.UpdateController updates;
  private final EditorDirtyState dirtyState = new EditorDirtyState();
  private boolean bindingPageValues;
  private boolean savingChanges;
  private boolean firstResume = true;
  private boolean externalActivityInFlight;
  private boolean resumedWhileExternalActivityInFlight;
  private boolean suppressNextResumeInvalidation;

  private TextView action;
  private ImageButton addFab;
  private ImageButton deleteFab;
  private View managementHeader;
  private CheckBox selectAllCheck;
  private TextView selectionCount;
  private long presetId;
  private boolean timetableListMode;
  private boolean baseSettingsMode;
  private boolean periodsMode;
  private boolean managingPresets;
  private boolean editingBuiltIn;
  private final Set<Long> selectedPresetIds = new HashSet<>();
  private Set<Long> referencedPresetIds = new HashSet<>();
  private Set<Long> selectablePresetIds = new HashSet<>();
  private List<TimetablePresetEntity> displayedPresets = new ArrayList<>();
  private List<Integer> displayedPeriodCounts = new ArrayList<>();
  private int listLoadGeneration;
  private int themeLoadGeneration;
  private String pendingListError;
  private EditText nameInput;
  private EditText weeksInput;
  private LinearLayout periodContainer;
  private TextView errorText;
  private TextView periodCountView;
  private TextView activeTimetableSummary;
  private String interfaceThemeColor = "#806500";
  private String interfaceBackgroundUri;
  private int interfaceBackgroundBlur;
  private int interfaceBackgroundOpacity = 100;
  private boolean interfaceShowPeriodTimes = true;
  private boolean interfaceShowDayNumbers;
  private boolean interfaceShowCourseCategory = true;
  private boolean bindingInterfaceSettings;
  private int classReminderMinutes = SchedulePreferences.DEFAULT_CLASS_REMINDER_MINUTES;
  private boolean notificationPermissionRequestInFlight;
  private boolean exactAlarmPermissionRequestPending;
  private boolean exactAlarmSettingsOpened;
  private boolean reminderAccessSettingsOpened;
  private TextView reminderAccessSummary;
  private View interfaceThemeSwatch;
  private ImageView interfaceBackgroundPreview;
  private BackgroundImageLoader interfaceBackgroundLoader;
  private SeekBar interfaceBlurSeekBar;
  private SeekBar interfaceOpacitySeekBar;
  private TextView interfaceBlurValue;
  private TextView interfaceOpacityValue;
  private SwitchCompat interfacePeriodTimesSwitch;
  private SwitchCompat interfaceDayNumbersSwitch;
  private SwitchCompat interfaceCourseCategorySwitch;
  private final List<PeriodRow> periodRows = new ArrayList<>();
  private TimetablePresetEditorController.State periodEditorState;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    if (savedInstanceState != null) {
      pendingExportTimetableId = savedInstanceState.getLong(STATE_PENDING_EXPORT_TIMETABLE_ID, 0L);
    }
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    setContentView(R.layout.activity_settings_detail);
    View root = findViewById(R.id.settings_detail_root);
    detailRoot = root;
    WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(true);
    WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(true);
    getWindow().setStatusBarColor(getColor(R.color.settings_background));
    getWindow().setNavigationBarColor(getColor(R.color.settings_background));
    int initialLeft = root.getPaddingLeft();
    int initialTop = root.getPaddingTop();
    int initialRight = root.getPaddingRight();
    int initialBottom = root.getPaddingBottom();
    detailScroll = findViewById(R.id.settings_detail_scroll);
    detailScroll.setFillViewport(true);
    detailScroll.setSmoothScrollingEnabled(true);
    detailScrollContent = detailScroll.getChildAt(0);
    if (detailScrollContent != null) {
      detailScrollContentBaseBottom = detailScrollContent.getPaddingBottom();
    }
    keyboardVisibilityHelper =
        new KeyboardVisibilityHelper(
            root,
            detailScroll,
            detailScrollContent,
            detailScrollContentBaseBottom,
            delay -> {
              View focused = root.findFocus();
              if (focused != null && !isFinishing())
                focused.postDelayed(
                    () -> {
                      if (!isFinishing() && !isDestroyed()) ensureFocusedInputVisible(focused);
                    },
                    delay);
            });
    ViewCompat.setOnApplyWindowInsetsListener(
        root,
        (view, insets) -> {
          Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
          Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
          detailImeBottomInset = ime.bottom;
          view.setPadding(
              initialLeft, initialTop + bars.top, initialRight, initialBottom + bars.bottom);
          keyboardVisibilityHelper.onImeInsetChanged(ime.bottom);
          return insets;
        });
    keyboardVisibilityHelper.attachFocusListener();
    ViewCompat.requestApplyInsets(root);
    title = findViewById(R.id.settings_detail_title);
    action = findViewById(R.id.settings_detail_action);
    addFab = findViewById(R.id.settings_timetable_add_fab);
    deleteFab = findViewById(R.id.settings_timetable_delete_fab);
    managementHeader = findViewById(R.id.settings_detail_management_header);
    selectAllCheck = findViewById(R.id.settings_detail_select_all);
    selectionCount = findViewById(R.id.settings_detail_selection_count);
    content = findViewById(R.id.settings_detail_content);
    preferencesStore = new SchedulePreferencesStore(this);
    loadDetailThemeColor();
    scheduleDao = ScheduleDatabase.getInstance(this).scheduleDao();
    presetRepository = new TimetablePresetRepository(scheduleDao);
    transferController = new TimetableTransferController(scheduleDao);
    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                handleBackNavigation();
              }
            });
    findViewById(R.id.settings_detail_back).setOnClickListener(view -> handleBackNavigation());
    String section = getIntent().getStringExtra(SettingsActivity.EXTRA_SECTION);
    if (SettingsActivity.SECTION_TIMETABLE.equals(section)) {
      presetId = getIntent().getLongExtra(EXTRA_PRESET_ID, 0L);
      String page = getIntent().getStringExtra(EXTRA_TIMETABLE_PAGE);
      timetableListMode = presetId == 0L;
      baseSettingsMode = !timetableListMode && !PAGE_PERIODS.equals(page);
      periodsMode = !timetableListMode && PAGE_PERIODS.equals(page);
      if (timetableListMode) renderPresetList();
      else if (periodsMode) loadPeriodsPage(presetId);
      else loadBasePage(presetId);
    } else {
      renderSection(section == null ? SettingsActivity.SECTION_ABOUT : section);
    }
  }

  private void ensureFocusedInputVisible(View focused) {
    if (detailScroll == null || focused == null || focused.getWindowVisibility() != View.VISIBLE) {
      return;
    }
    if (detailRoot != null && detailRoot.findFocus() != focused) {
      return;
    }
    int[] focusLocation = new int[2];
    focused.getLocationOnScreen(focusLocation);
    int focusTop = focusLocation[1];
    int focusBottom = focusTop + focused.getHeight();
    Rect scrollRect = new Rect();
    detailScroll.getGlobalVisibleRect(scrollRect);
    int visibleBottom = scrollRect.bottom;
    if (detailImeBottomInset > 0) {
      Rect windowRect = new Rect();
      getWindow().getDecorView().getWindowVisibleDisplayFrame(windowRect);
      if (windowRect.bottom > scrollRect.top) {
        visibleBottom = Math.min(visibleBottom, windowRect.bottom);
      }
    }
    int margin = dp(32);
    if (focusBottom > visibleBottom - margin) {
      detailScroll.smoothScrollBy(0, focusBottom - (visibleBottom - margin));
    } else if (focusTop < scrollRect.top + margin) {
      detailScroll.smoothScrollBy(0, focusTop - (scrollRect.top + margin));
    }
  }

  private void postUi(int generation, Runnable action) {
    runOnUiThread(
        () -> {
          if (!uiCallbackGuard.accepts(generation) || isFinishing() || isDestroyed()) return;
          action.run();
        });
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
    if (exactAlarmSettingsOpened) {
      exactAlarmSettingsOpened = false;
      ClassReminderCoordinator.reschedule(getApplicationContext());
    }
    if (reminderAccessSettingsOpened) {
      reminderAccessSettingsOpened = false;
      ClassReminderCoordinator.reschedule(getApplicationContext());
    }
    refreshReminderAccessSummary();
    if (externalActivityInFlight) {
      // Some Android versions resume the caller before delivering onActivityResult().
      // Do not invalidate the transfer callback generation in that window.
      resumedWhileExternalActivityInFlight = true;
      return;
    }
    if (suppressNextResumeInvalidation) {
      // Other Android versions deliver onActivityResult() before onResume().
      suppressNextResumeInvalidation = false;
      return;
    }
    final int generation = uiCallbackGuard.nextGeneration();
    if (timetableListMode && !managingPresets && content != null) {
      renderPresetList();
    } else if (baseSettingsMode && periodCountView != null) {
      executor.execute(
          () -> {
            try {
              int count = presetRepository.loadPreset(presetId).periods.size();
              postUi(
                  generation,
                  () -> {
                    if (periodCountView != null) {
                      periodCountView.setText(
                          getString(R.string.settings_timetable_periods, count));
                    }
                  });
            } catch (RuntimeException error) {
              postUi(generation, () -> showError(error.getMessage()));
            }
          });
    }
  }

  private void renderSection(String section) {
    timetableListMode = false;
    managingPresets = false;
    action.setVisibility(View.GONE);
    addFab.setVisibility(View.GONE);
    deleteFab.setVisibility(View.GONE);
    managementHeader.setVisibility(View.GONE);
    content.removeAllViews();
    if (SettingsActivity.SECTION_LANGUAGE.equals(section)) {
      title.setText(R.string.settings_language);
      addLanguageSelector(content);
    } else if (SettingsActivity.SECTION_TIMETABLE_MANAGEMENT.equals(section)) {
      renderTimetableManagement();
    } else if (SettingsActivity.SECTION_INTERFACE.equals(section)) {
      renderInterfaceSettings();
    } else if (SettingsActivity.SECTION_DATA.equals(section)) {
      title.setText(R.string.settings_data_management);
      LinearLayout exportRow =
          addRow(content, R.string.settings_data_export, R.string.settings_data_export_summary);
      exportRow.setClickable(true);
      exportRow.setFocusable(true);
      exportRow.setOnClickListener(view -> chooseExportTimetable());
      LinearLayout importRow =
          addRow(content, R.string.settings_data_import, R.string.settings_data_import_summary);
      importRow.setClickable(true);
      importRow.setFocusable(true);
      importRow.setOnClickListener(view -> chooseJsonFile());
    } else {
      renderAbout();
    }
  }

  private void renderAbout() {
    title.setText(R.string.settings_about);
    if (updates == null) updates = new com.skrepy.classtick.update.UpdateController(this);
    String version = "—";
    try {
      version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
    } catch (PackageManager.NameNotFoundException error) {
      Log.w("SettingsDetailActivity", "Unable to read app version", error);
    }
    View versionRow =
        addAboutRow(
            R.string.app_name,
            getString(R.string.settings_about_version, version),
            R.drawable.ic_info,
            null);
    versionRow.setClickable(true);
    versionRow.setFocusable(true);
    versionRow.setOnClickListener(
        view -> {
          updates.setAccentColor(themeAccentColor());
          updates.showVersionInformation();
        });
    addAboutRow(
        R.string.settings_about_author, getString(R.string.settings_about_author_name),
        R.drawable.ic_person, getString(R.string.settings_about_author_url));
    addAboutRow(
        R.string.settings_about_repository, getString(R.string.settings_about_repository_url),
        R.drawable.ic_data, getString(R.string.settings_about_repository_url));
    addAboutRow(
        R.string.settings_about_issues, getString(R.string.settings_about_issues_url),
        R.drawable.ic_note, getString(R.string.settings_about_issues_url));
    addAboutRow(
        R.string.settings_about_license,
        getString(R.string.settings_about_license_name),
        R.drawable.ic_info,
        null);
  }

  private View addAboutRow(int titleRes, String summary, int iconRes, String url) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(dp(72));
    row.setPadding(dp(16), dp(12), dp(16), dp(12));
    row.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    row.setTag(THEME_SURFACE_TAG);
    ImageView icon = new ImageView(this);
    icon.setImageResource(iconRes);
    icon.setColorFilter(Color.BLACK);
    icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
    iconParams.rightMargin = dp(16);
    row.addView(icon, iconParams);
    LinearLayout labels = settingTextColumn();
    labels.addView(settingHeading(titleRes));
    TextView description = settingValueText();
    description.setText(summary);
    labels.addView(description);
    row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
    if (url != null) {
      ImageView arrow = new ImageView(this);
      arrow.setImageResource(R.drawable.ic_arrow_right);
      arrow.setColorFilter(Color.BLACK);
      arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      row.addView(arrow, new LinearLayout.LayoutParams(dp(24), dp(24)));
      row.setClickable(true);
      row.setFocusable(true);
      row.setOnClickListener(
          view -> {
            try {
              startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (android.content.ActivityNotFoundException error) {
              showError(getString(R.string.settings_about_open_failed));
            }
          });
    }
    content.addView(row, fullParams(8));
    return row;
  }

  private void addClassReminderRow(LinearLayout target) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(12), 0, 0);
    LinearLayout labels = settingTextColumn();
    labels.addView(settingHeading(R.string.settings_data_class_reminder));
    TextView summaryView = settingSummary(R.string.settings_data_class_reminder_loading);
    labels.addView(summaryView);
    row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
    ImageView arrow = new ImageView(this);
    arrow.setImageResource(R.drawable.ic_arrow_right);
    arrow.setColorFilter(themeAccentColor());
    arrow.setContentDescription(getString(R.string.settings_data_class_reminder));
    row.addView(arrow, new LinearLayout.LayoutParams(dp(32), dp(32)));
    row.setClickable(true);
    row.setFocusable(true);
    row.setOnClickListener(view -> showClassReminderDialog(summaryView));
    target.addView(row);

    final int generation = uiCallbackGuard.nextGeneration();
    executor.execute(
        () ->
            preferencesStore.readClassReminderMinutes(
                new SchedulePreferencesStore.ClassReminderMinutesCallback() {
                  @Override
                  public void onLoaded(int minutes) {
                    postUi(generation, () -> updateClassReminderSummary(summaryView, minutes));
                  }

                  @Override
                  public void onError(Throwable error) {}
                }));
  }

  private void showClassReminderDialog(TextView summaryView) {
    int normalized = SchedulePreferences.normalizeClassReminderMinutes(classReminderMinutes);
    final NumberPicker hours = createReminderNumberPicker(0, 2, normalized / 60);
    final NumberPicker minutes = createReminderNumberPicker(0, 59, normalized % 60);
    updateReminderMinuteRange(hours, minutes);
    hours.setOnValueChangedListener(
        (picker, oldValue, newValue) -> {
          refreshReminderNumberPickerText(picker);
          updateReminderMinuteRange(hours, minutes);
        });
    minutes.setOnValueChangedListener(
        (picker, oldValue, newValue) -> {
          refreshReminderNumberPickerText(picker);
          updateReminderMinuteRange(hours, minutes);
        });

    LinearLayout pickerRow = new LinearLayout(this);
    pickerRow.setOrientation(LinearLayout.HORIZONTAL);
    pickerRow.setGravity(Gravity.CENTER);
    pickerRow.setPadding(dp(12), dp(12), dp(12), dp(8));
    pickerRow.setBackground(createRoundedColorBackground(themeInputColor(), dp(20)));
    pickerRow.addView(
        reminderPickerColumn(hours, R.string.settings_data_class_reminder_hours),
        new LinearLayout.LayoutParams(0, -2, 1f));
    LinearLayout separatorColumn = new LinearLayout(this);
    separatorColumn.setOrientation(LinearLayout.VERTICAL);
    separatorColumn.setGravity(Gravity.TOP);
    TextView separator = new TextView(this);
    separator.setText(":");
    separator.setTextColor(themeTextColor());
    separator.setTextSize(21);
    separator.setIncludeFontPadding(false);
    separator.setGravity(Gravity.CENTER);
    // Keep the glyph on the wheel's center line. Its font metrics already make
    // it sit slightly lower visually, so an upward translation is incorrect.
    separator.setTranslationY(dp(4));
    separatorColumn.addView(separator, new LinearLayout.LayoutParams(dp(24), dp(112)));
    pickerRow.addView(separatorColumn, new LinearLayout.LayoutParams(dp(24), dp(140)));
    pickerRow.addView(
        reminderPickerColumn(minutes, R.string.settings_data_class_reminder_minutes),
        new LinearLayout.LayoutParams(0, -2, 1f));

    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_data_class_reminder_dialog_title)
            .setView(pickerRow)
            .setNegativeButton(R.string.settings_timetable_cancel, null)
            .setNeutralButton(
                R.string.settings_data_class_reminder_option_off,
                (dialogInterface, which) -> saveClassReminderMinutes(0, summaryView))
            .setPositiveButton(
                R.string.settings_timetable_confirm,
                (dialogInterface, which) ->
                    saveClassReminderMinutes(
                        hours.getValue() * 60 + minutes.getValue(), summaryView))
            .create();
    showStyledDialog(dialog);
  }

  private NumberPicker createReminderNumberPicker(int min, int max, int value) {
    NumberPicker picker = new ReminderNumberPicker(this);
    picker.setMinValue(min);
    picker.setMaxValue(max);
    picker.setWrapSelectorWheel(false);
    picker.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
    picker.setFormatter(
        selectedValue -> String.format(java.util.Locale.ROOT, "%02d", selectedValue));
    int clamped = Math.max(min, Math.min(max, value));
    picker.setValue(clamped);
    // NumberPicker can skip refreshing its input text when the initial value is
    // already the default minimum, which leaves the first "00" blank. Nudge
    // the value once and restore it so the initial wheel is always populated.
    if (max > min) {
      int nudge = clamped < max ? clamped + 1 : clamped - 1;
      picker.setValue(nudge);
      picker.setValue(clamped);
    }
    picker.setBackground(createRoundedColorBackground(themeInputColor(), dp(16)));
    picker.post(() -> refreshReminderNumberPickerText(picker));
    return picker;
  }

  private void refreshReminderNumberPickerText(NumberPicker picker) {
    View input = findReminderPickerInput(picker);
    if (input instanceof EditText) {
      EditText editText = (EditText) input;
      editText.setText(String.format(java.util.Locale.ROOT, "%02d", picker.getValue()));
      editText.setSelection(editText.length());
      editText.setTextColor(themeTextColor());
      editText.setGravity(Gravity.CENTER);
      editText.setIncludeFontPadding(false);
      editText.setCursorVisible(false);
    }
  }

  @androidx.annotation.Nullable
  private View findReminderPickerInput(View view) {
    if (view instanceof EditText) return view;
    if (view instanceof android.view.ViewGroup) {
      android.view.ViewGroup group = (android.view.ViewGroup) view;
      for (int index = 0; index < group.getChildCount(); index++) {
        View input = findReminderPickerInput(group.getChildAt(index));
        if (input != null) return input;
      }
    }
    return null;
  }

  /**
   * AOSP NumberPicker normally renders the selected value through its internal EditText. Some
   * device builds leave that EditText empty for the minimum value, so keep the standard wheel but
   * draw the missing two-digit value as a last-resort fallback.
   */
  private final class ReminderNumberPicker extends NumberPicker {
    private final Paint fallbackTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    ReminderNumberPicker(Context context) {
      super(context);
    }

    @Override
    protected void onAttachedToWindow() {
      super.onAttachedToWindow();
      // The internal EditText is guaranteed to exist after attachment on
      // vendor NumberPicker implementations that create it lazily.
      post(() -> refreshReminderNumberPickerText(this));
    }

    @Override
    protected void onDraw(Canvas canvas) {
      super.onDraw(canvas);
      View input = findReminderPickerInput(this);
      if (input instanceof EditText) {
        EditText editText = (EditText) input;
        String expected = String.format(java.util.Locale.ROOT, "%02d", getValue());
        if (!expected.contentEquals(editText.getText())) {
          editText.setText(expected);
          editText.setSelection(editText.length());
        }
        editText.setTextColor(themeTextColor());
      }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
      // NumberPicker draws its internal EditText after onDraw(). If a device
      // build leaves the minimum value blank, drawing the fallback in onDraw()
      // gets covered by that empty child. Draw it after children instead.
      super.dispatchDraw(canvas);
      View input = findReminderPickerInput(this);
      String expected = String.format(java.util.Locale.ROOT, "%02d", getValue());
      boolean inputBlank =
          !(input instanceof EditText)
              || ((EditText) input).getText() == null
              || !expected.contentEquals(((EditText) input).getText());
      if (!inputBlank) return;
      fallbackTextPaint.setColor(themeTextColor());
      fallbackTextPaint.setTextSize(22f * getResources().getDisplayMetrics().scaledDensity);
      fallbackTextPaint.setTextAlign(Paint.Align.CENTER);
      Paint.FontMetrics metrics = fallbackTextPaint.getFontMetrics();
      float baseline = getHeight() / 2f - (metrics.ascent + metrics.descent) / 2f;
      canvas.drawText(expected, getWidth() / 2f, baseline, fallbackTextPaint);
    }
  }

  private LinearLayout reminderPickerColumn(NumberPicker picker, int labelRes) {
    LinearLayout column = new LinearLayout(this);
    column.setOrientation(LinearLayout.VERTICAL);
    column.setGravity(Gravity.CENTER);
    column.addView(picker, new LinearLayout.LayoutParams(-1, dp(112)));
    TextView label = new TextView(this);
    label.setText(labelRes);
    label.setTextColor(themeMutedColor());
    label.setTextSize(13);
    label.setGravity(Gravity.CENTER);
    column.addView(label, new LinearLayout.LayoutParams(-1, dp(28)));
    return column;
  }

  private void updateReminderMinuteRange(NumberPicker hours, NumberPicker minutes) {
    int maxMinutes =
        hours.getValue() >= SchedulePreferences.MAX_CLASS_REMINDER_MINUTES / 60
            ? SchedulePreferences.MAX_CLASS_REMINDER_MINUTES % 60
            : 59;
    if (minutes.getValue() > maxMinutes) minutes.setValue(maxMinutes);
  }

  private void saveClassReminderMinutes(int minutes, TextView summaryView) {
    int normalized = SchedulePreferences.normalizeClassReminderMinutes(minutes);
    classReminderMinutes = normalized;
    exactAlarmPermissionRequestPending =
        normalized > SchedulePreferences.MIN_CLASS_REMINDER_MINUTES;
    updateClassReminderSummary(summaryView, normalized);
    maybeRequestExactAlarmPermission();
    try {
      executor.execute(
          () -> {
            try {
              preferencesStore.writeClassReminderMinutesAndWait(normalized);
              Log.i(
                  "SettingsDetailActivity", "Reminder lead time persisted: minutes=" + normalized);
              ClassReminderCoordinator.reschedule(getApplicationContext());
            } catch (RuntimeException error) {
              Log.e("SettingsDetailActivity", "Unable to save class reminder minutes", error);
            }
          });
    } catch (RejectedExecutionException ignored) {
      // The owning Activity may have already been destroyed.
    }
  }

  private void maybeRequestExactAlarmPermission() {
    if (notificationPermissionRequestInFlight) return;
    if (!exactAlarmPermissionRequestPending) {
      return;
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
      exactAlarmPermissionRequestPending = false;
      return;
    }
    AlarmManager alarmManager = getSystemService(AlarmManager.class);
    if (alarmManager == null || alarmManager.canScheduleExactAlarms()) {
      exactAlarmPermissionRequestPending = false;
      return;
    }
    exactAlarmPermissionRequestPending = false;
    try {
      Intent intent =
          new Intent(
              Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
              Uri.parse("package:" + getPackageName()));
      exactAlarmSettingsOpened = true;
      startActivity(intent);
    } catch (RuntimeException error) {
      // Some vendor builds do not expose the exact-alarm settings screen.
      // The coordinator still falls back to an idle-safe inexact alarm.
      exactAlarmSettingsOpened = false;
      Log.w("SettingsDetailActivity", "Unable to open exact alarm settings", error);
    }
  }

  private void addReminderAccessRow(LinearLayout parent) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(12), 0, 0);
    LinearLayout labels = settingTextColumn();
    labels.addView(settingHeading(R.string.settings_reminder_background));
    reminderAccessSummary = settingSummary(R.string.settings_reminder_background_check);
    labels.addView(reminderAccessSummary);
    row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
    ImageView arrow = new ImageView(this);
    arrow.setImageResource(R.drawable.ic_arrow_right);
    arrow.setColorFilter(Color.BLACK);
    row.addView(arrow, new LinearLayout.LayoutParams(dp(32), dp(32)));
    row.setClickable(true);
    row.setFocusable(true);
    row.setOnClickListener(
        view ->
            new AlertDialog.Builder(this)
                .setTitle(R.string.settings_reminder_background)
                .setItems(
                    new String[] {
                      getString(R.string.settings_reminder_notification_access),
                      getString(R.string.settings_reminder_exact_access),
                      getString(R.string.settings_reminder_battery_access),
                      getString(R.string.settings_reminder_app_access)
                    },
                    (dialog, which) -> openReminderAccessSettings(which))
                .setNegativeButton(R.string.settings_timetable_cancel, null)
                .show());
    parent.addView(row);
    refreshReminderAccessSummary();
  }

  private void refreshReminderAccessSummary() {
    if (reminderAccessSummary == null) return;
    Log.i(
        "SettingsDetailActivity",
        "Reminder access refreshed: backgroundRestricted="
            + ClassReminderAccess.isBackgroundRestricted(this)
            + ", batteryExempt="
            + ClassReminderAccess.isBatteryExempt(this));
    if (!androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()) {
      reminderAccessSummary.setText(R.string.settings_reminder_notifications_blocked);
      return;
    }
    AlarmManager alarms = getSystemService(AlarmManager.class);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        && alarms != null
        && !alarms.canScheduleExactAlarms()) {
      reminderAccessSummary.setText(R.string.settings_reminder_exact_blocked);
      return;
    }
    reminderAccessSummary.setText(
        ClassReminderAccess.isBackgroundRestricted(this)
            ? R.string.settings_reminder_background_restricted
            : ClassReminderAccess.isBatteryExempt(this)
                ? R.string.settings_reminder_background_exempt
                : R.string.settings_reminder_background_optimized);
  }

  private void openReminderAccessSettings(int access) {
    Intent intent;
    if (access == 0) {
      intent =
          new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
              .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
    } else if (access == 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      intent =
          new Intent(
              Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
              Uri.parse("package:" + getPackageName()));
    } else if (access == 2 && !ClassReminderAccess.isBatteryExempt(this)) {
      intent =
          new Intent(
              Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
              Uri.parse("package:" + getPackageName()));
    } else {
      intent =
          new Intent(
              Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
              Uri.parse("package:" + getPackageName()));
    }
    try {
      reminderAccessSettingsOpened = true;
      startActivity(intent);
    } catch (RuntimeException error) {
      Log.w("SettingsDetailActivity", "Unable to open reminder access settings", error);
      reminderAccessSettingsOpened = false;
      if (access != 3) openReminderAccessSettings(3);
    }
  }

  private void updateClassReminderSummary(TextView summaryView, int minutes) {
    classReminderMinutes = SchedulePreferences.normalizeClassReminderMinutes(minutes);
    if (classReminderMinutes == SchedulePreferences.MIN_CLASS_REMINDER_MINUTES) {
      summaryView.setText(R.string.settings_data_class_reminder_off);
    } else {
      summaryView.setText(
          getString(
              R.string.settings_data_class_reminder_summary,
              classReminderMinutes / 60,
              classReminderMinutes % 60));
    }
    requestNotificationPermissionIfNeeded(classReminderMinutes);
  }

  private void requestNotificationPermissionIfNeeded(int minutes) {
    if (minutes <= 0
        || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        || notificationPermissionRequestInFlight
        || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED) {
      return;
    }
    notificationPermissionRequestInFlight = true;
    requestPermissions(
        new String[] {Manifest.permission.POST_NOTIFICATIONS}, REQUEST_POST_NOTIFICATIONS);
  }

  @Override
  public void onRequestPermissionsResult(
      int requestCode, String[] permissions, int[] grantResults) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    if (requestCode == REQUEST_POST_NOTIFICATIONS) {
      notificationPermissionRequestInFlight = false;
      maybeRequestExactAlarmPermission();
    }
  }

  private void renderInterfaceSettings() {
    title.setText(R.string.settings_interface);
    content.addView(createThemeColorCard(), fullParams(8));
    content.addView(createBackgroundCard(), fullParams(8));
    content.addView(createDisplayCard(), fullParams(8));
    loadInterfaceSettingsIntoControls();
  }

  private LinearLayout createThemeColorCard() {
    LinearLayout card = settingCard();
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setClickable(true);
    row.setFocusable(true);
    row.setOnClickListener(view -> showThemeColorDialog());

    LinearLayout text = settingTextColumn();
    text.addView(settingHeading(R.string.settings_interface_theme_color));
    text.addView(settingSummary(R.string.settings_interface_theme_color_summary));
    row.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));

    interfaceThemeSwatch = new View(this);
    interfaceThemeSwatch.setContentDescription(getString(R.string.settings_interface_theme_color));
    row.addView(interfaceThemeSwatch, new LinearLayout.LayoutParams(dp(42), dp(42)));
    card.addView(row);
    updateThemeSwatch();
    return card;
  }

  private LinearLayout createBackgroundCard() {
    LinearLayout card = settingCard();
    card.addView(settingHeading(R.string.settings_interface_background));
    card.addView(settingSummary(R.string.settings_interface_background_summary));

    interfaceBackgroundPreview = new ImageView(this);
    interfaceBackgroundPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
    interfaceBackgroundPreview.setBackground(
        createRoundedColorBackground(getColor(R.color.settings_background), dp(18)));
    interfaceBackgroundPreview.setClipToOutline(true);
    interfaceBackgroundPreview.setClickable(true);
    interfaceBackgroundPreview.setFocusable(true);
    interfaceBackgroundPreview.setOnClickListener(view -> chooseBackgroundImage());
    interfaceBackgroundPreview.setContentDescription(
        getString(R.string.settings_interface_background));
    LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, dp(150));
    previewParams.topMargin = dp(12);
    card.addView(interfaceBackgroundPreview, previewParams);

    TextView cropHint = settingSummary(R.string.settings_interface_background_crop_summary);
    cropHint.setPadding(0, dp(8), 0, 0);
    card.addView(cropHint);

    LinearLayout actions = new LinearLayout(this);
    actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    actions.setPadding(0, dp(8), 0, 0);
    com.google.android.material.button.MaterialButton choose =
        new com.google.android.material.button.MaterialButton(this);
    choose.setText(R.string.settings_interface_choose_background);
    choose.setAllCaps(false);
    choose.setCornerRadius(dp(14));
    choose.setTextColor(contrastColor(parseInterfaceColor()));
    choose.setBackgroundTintList(ColorStateList.valueOf(themeSurfaceColor()));
    choose.setOnClickListener(view -> chooseBackgroundImage());
    actions.addView(choose, new LinearLayout.LayoutParams(-2, dp(42)));

    com.google.android.material.button.MaterialButton clear =
        new com.google.android.material.button.MaterialButton(this);
    clear.setText(R.string.settings_interface_clear_background);
    clear.setAllCaps(false);
    clear.setCornerRadius(dp(14));
    clear.setTextColor(themeAccentColor());
    clear.setBackgroundTintList(ColorStateList.valueOf(themeInputColor()));
    LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(-2, dp(42));
    clearParams.leftMargin = dp(8);
    actions.addView(clear, clearParams);
    clear.setOnClickListener(
        view -> {
          deleteCopiedBackgroundImage();
          interfaceBackgroundUri = null;
          preferencesStore.writeBackgroundUri(null);
          applyInterfaceBackgroundPreview();
        });
    card.addView(actions);

    card.addView(
        createSliderRow(
            R.string.settings_interface_blur, R.string.settings_interface_blur_summary, true));
    card.addView(
        createSliderRow(
            R.string.settings_interface_opacity,
            R.string.settings_interface_opacity_summary,
            false));
    return card;
  }

  private View createSliderRow(int titleRes, int summaryRes, boolean blur) {
    LinearLayout section = new LinearLayout(this);
    section.setOrientation(LinearLayout.VERTICAL);
    section.setPadding(0, dp(12), 0, 0);
    LinearLayout labelRow = new LinearLayout(this);
    labelRow.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout labels = settingTextColumn();
    labels.addView(settingHeading(titleRes));
    labels.addView(settingSummary(summaryRes));
    labelRow.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
    TextView value = settingValueText();
    labelRow.addView(value);
    section.addView(labelRow);
    SeekBar slider = new SeekBar(this);
    slider.setMax(blur ? 24 : 100);
    slider.setProgress(blur ? interfaceBackgroundBlur : interfaceBackgroundOpacity);
    slider.setProgressTintList(ColorStateList.valueOf(parseInterfaceColor()));
    slider.setThumbTintList(ColorStateList.valueOf(parseInterfaceColor()));
    slider.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          @Override
          public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            value.setText(
                blur
                    ? getString(R.string.settings_interface_blur_value, progress)
                    : getString(R.string.settings_interface_opacity_value, progress));
            if (!fromUser || bindingInterfaceSettings) return;
            if (blur) {
              interfaceBackgroundBlur = progress;
              preferencesStore.writeBackgroundBlur(progress);
            } else {
              interfaceBackgroundOpacity = progress;
              preferencesStore.writeBackgroundOpacity(progress);
            }
            applyInterfaceBackgroundPreview();
          }

          @Override
          public void onStartTrackingTouch(SeekBar seekBar) {}

          @Override
          public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    section.addView(slider);
    if (blur) {
      interfaceBlurSeekBar = slider;
      interfaceBlurValue = value;
    } else {
      interfaceOpacitySeekBar = slider;
      interfaceOpacityValue = value;
    }
    return section;
  }

  private LinearLayout createDisplayCard() {
    LinearLayout card = settingCard();
    card.addView(settingHeading(R.string.settings_interface_display));
    card.addView(settingSummary(R.string.settings_interface_display_summary));
    interfacePeriodTimesSwitch =
        addToggleRow(
            card,
            R.string.settings_interface_period_times,
            R.string.settings_interface_period_times_summary,
            interfaceShowPeriodTimes,
            checked -> {
              if (bindingInterfaceSettings) return;
              interfaceShowPeriodTimes = checked;
              preferencesStore.writeShowPeriodTimes(checked);
            });
    interfaceDayNumbersSwitch =
        addToggleRow(
            card,
            R.string.settings_interface_day_numbers,
            R.string.settings_interface_day_numbers_summary,
            interfaceShowDayNumbers,
            checked -> {
              if (bindingInterfaceSettings) return;
              interfaceShowDayNumbers = checked;
              preferencesStore.writeShowDayNumbers(checked);
            });
    interfaceCourseCategorySwitch =
        addToggleRow(
            card,
            R.string.settings_interface_course_category,
            R.string.settings_interface_course_category_summary,
            interfaceShowCourseCategory,
            checked -> {
              if (bindingInterfaceSettings) return;
              interfaceShowCourseCategory = checked;
              preferencesStore.writeShowCourseCategory(checked);
            });
    addClassReminderRow(card);
    addReminderAccessRow(card);
    return card;
  }

  private SwitchCompat addToggleRow(
      LinearLayout parent,
      int titleRes,
      int summaryRes,
      boolean checked,
      java.util.function.Consumer<Boolean> onChanged) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(12), 0, 0);
    LinearLayout labels = settingTextColumn();
    labels.addView(settingHeading(titleRes));
    labels.addView(settingSummary(summaryRes));
    row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
    SwitchCompat toggle = new SwitchCompat(this);
    toggle.setChecked(checked);
    applySwitchTint(toggle);
    toggle.setOnCheckedChangeListener((button, value) -> onChanged.accept(value));
    row.addView(toggle, new LinearLayout.LayoutParams(-2, -2));
    parent.addView(row);
    return toggle;
  }

  private LinearLayout settingCard() {
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(16), dp(16), dp(16), dp(16));
    card.setTag(THEME_SURFACE_TAG);
    card.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    return card;
  }

  private LinearLayout settingTextColumn() {
    LinearLayout column = new LinearLayout(this);
    column.setOrientation(LinearLayout.VERTICAL);
    return column;
  }

  private TextView settingHeading(int textRes) {
    TextView text = new TextView(this);
    text.setText(textRes);
    text.setTag(THEME_TEXT_TAG);
    text.setTextColor(themeTextColor());
    text.setTextSize(16);
    return text;
  }

  private TextView settingSummary(int textRes) {
    TextView text = new TextView(this);
    text.setText(textRes);
    text.setTag(THEME_MUTED_TAG);
    text.setTextColor(themeMutedColor());
    text.setTextSize(13);
    return text;
  }

  private TextView settingValueText() {
    TextView text = new TextView(this);
    text.setTag(THEME_MUTED_TAG);
    text.setTextColor(themeMutedColor());
    text.setTextSize(13);
    return text;
  }

  private void loadInterfaceSettingsIntoControls() {
    final int generation = ++themeLoadGeneration;
    preferencesStore.readInterfaceSettings(
        new SchedulePreferencesStore.InterfaceSettingsCallback() {
          @Override
          public void onLoaded(SchedulePreferencesStore.InterfaceSettings settings) {
            runOnUiThread(
                () -> {
                  if (generation != themeLoadGeneration || isFinishing() || isDestroyed()) return;
                  bindingInterfaceSettings = true;
                  interfaceThemeColor =
                      settings.themeColor == null ? "#806500" : settings.themeColor;
                  interfaceBackgroundUri = settings.backgroundUri;
                  interfaceBackgroundBlur = settings.backgroundBlur;
                  interfaceBackgroundOpacity = settings.backgroundOpacity;
                  interfaceShowPeriodTimes = settings.showPeriodTimes;
                  interfaceShowDayNumbers = settings.showDayNumbers;
                  interfaceShowCourseCategory = settings.showCourseCategory;
                  updateThemeSwatch();
                  updateInterfaceAccentControls();
                  applyDetailThemeColor();
                  applyInterfaceBackgroundPreview();
                  if (interfaceBlurSeekBar != null)
                    interfaceBlurSeekBar.setProgress(interfaceBackgroundBlur);
                  if (interfaceOpacitySeekBar != null)
                    interfaceOpacitySeekBar.setProgress(interfaceBackgroundOpacity);
                  if (interfacePeriodTimesSwitch != null)
                    interfacePeriodTimesSwitch.setChecked(interfaceShowPeriodTimes);
                  if (interfaceDayNumbersSwitch != null)
                    interfaceDayNumbersSwitch.setChecked(interfaceShowDayNumbers);
                  if (interfaceCourseCategorySwitch != null)
                    interfaceCourseCategorySwitch.setChecked(interfaceShowCourseCategory);
                  updateInterfaceSliderLabels();
                  bindingInterfaceSettings = false;
                });
          }

          @Override
          public void onError(Throwable error) {}
        });
  }

  private void loadDetailThemeColor() {
    final int generation = ++themeLoadGeneration;
    preferencesStore.readInterfaceSettings(
        new SchedulePreferencesStore.InterfaceSettingsCallback() {
          @Override
          public void onLoaded(SchedulePreferencesStore.InterfaceSettings settings) {
            runOnUiThread(
                () -> {
                  if (generation != themeLoadGeneration || isFinishing() || isDestroyed()) return;
                  interfaceThemeColor =
                      settings.themeColor == null ? "#806500" : settings.themeColor;
                  applyDetailThemeColor();
                });
          }

          @Override
          public void onError(Throwable error) {}
        });
  }

  private void updateInterfaceSliderLabels() {
    if (interfaceBlurValue != null) {
      interfaceBlurValue.setText(
          getString(R.string.settings_interface_blur_value, interfaceBackgroundBlur));
    }
    if (interfaceOpacityValue != null) {
      interfaceOpacityValue.setText(
          getString(R.string.settings_interface_opacity_value, interfaceBackgroundOpacity));
    }
  }

  private int parseInterfaceColor() {
    try {
      return Color.parseColor(interfaceThemeColor);
    } catch (IllegalArgumentException error) {
      return getColor(R.color.settings_accent);
    }
  }

  private void updateThemeSwatch() {
    if (interfaceThemeSwatch == null) return;
    GradientDrawable swatch = new GradientDrawable();
    swatch.setShape(GradientDrawable.OVAL);
    swatch.setColor(parseInterfaceColor());
    swatch.setStroke(dp(2), getColor(R.color.settings_card));
    interfaceThemeSwatch.setBackground(swatch);
  }

  private void applyDetailThemeColor() {
    int color = parseInterfaceColor();
    int background = ColorUtils.blendARGB(getColor(R.color.settings_background), color, 0.08f);
    if (detailRoot != null) {
      detailRoot.setBackgroundColor(background);
    }
    getWindow().setStatusBarColor(background);
    getWindow().setNavigationBarColor(background);
    if (action != null) {
      action.setTextColor(color);
      action.setBackground(
          createRoundedColorBackground(ColorUtils.setAlphaComponent(color, 24), dp(24)));
    }
    if (selectAllCheck != null) {
      selectAllCheck.setButtonTintList(ColorStateList.valueOf(color));
    }
    if (addFab != null) {
      addFab.setBackground(createRoundedColorBackground(color, dp(28)));
      addFab.setColorFilter(contrastColor(color));
    }
    if (deleteFab != null) {
      deleteFab.setBackground(createRoundedColorBackground(color, dp(28)));
      deleteFab.setColorFilter(contrastColor(color));
    }
    if (interfaceBackgroundPreview != null) {
      interfaceBackgroundPreview.setBackground(
          createRoundedColorBackground(themeInputColor(), dp(18)));
    }
    applyDetailThemeViews(detailRoot);
  }

  private int contrastColor(int color) {
    return ColorUtils.calculateLuminance(color) > 0.55 ? Color.DKGRAY : Color.WHITE;
  }

  private int themeAccentColor() {
    return parseInterfaceColor();
  }

  private int themeSurfaceColor() {
    return ColorUtils.blendARGB(getColor(R.color.settings_card), themeAccentColor(), 0.10f);
  }

  private int themeInputColor() {
    return ColorUtils.blendARGB(getColor(R.color.settings_background), themeAccentColor(), 0.10f);
  }

  private int themeTextColor() {
    return ColorUtils.blendARGB(getColor(R.color.settings_text), themeAccentColor(), 0.16f);
  }

  private int themeMutedColor() {
    return ColorUtils.blendARGB(getColor(R.color.settings_muted), themeAccentColor(), 0.24f);
  }

  private void applySwitchTint(SwitchCompat toggle) {
    int color = themeAccentColor();
    toggle.setThumbTintList(ColorStateList.valueOf(color));
    toggle.setTrackTintList(
        new ColorStateList(
            new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
            new int[] {
              ColorUtils.setAlphaComponent(color, 120),
              ColorUtils.setAlphaComponent(themeMutedColor(), 72)
            }));
  }

  private void applyDetailThemeViews(View view) {
    if (view == null) return;
    if (THEME_SURFACE_TAG.equals(view.getTag())) {
      view.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    }
    if (view instanceof TextView && !(view instanceof EditText)) {
      if (THEME_MUTED_TAG.equals(view.getTag())) {
        ((TextView) view).setTextColor(themeMutedColor());
      } else if (THEME_TEXT_TAG.equals(view.getTag())) {
        ((TextView) view).setTextColor(themeTextColor());
      }
    }
    if (view instanceof EditText) {
      view.setBackground(createRoundedColorBackground(themeInputColor(), dp(16)));
      ((EditText) view).setGravity(Gravity.CENTER);
      ((EditText) view).setTextColor(themeTextColor());
      ((EditText) view).setHintTextColor(themeMutedColor());
    } else if (view instanceof com.google.android.material.button.MaterialButton) {
      com.google.android.material.button.MaterialButton button =
          (com.google.android.material.button.MaterialButton) view;
      button.setBackgroundTintList(ColorStateList.valueOf(themeSurfaceColor()));
      button.setTextColor(contrastColor(themeSurfaceColor()));
    } else if (view instanceof ImageView
        && view != addFab
        && view != deleteFab
        && view != interfaceBackgroundPreview) {
      ((ImageView) view).setColorFilter(themeAccentColor());
    } else if (view instanceof SwitchCompat) {
      applySwitchTint((SwitchCompat) view);
    }
    if (view instanceof android.view.ViewGroup) {
      android.view.ViewGroup group = (android.view.ViewGroup) view;
      for (int index = 0; index < group.getChildCount(); index++) {
        applyDetailThemeViews(group.getChildAt(index));
      }
    }
  }

  private void updateInterfaceAccentControls() {
    int color = parseInterfaceColor();
    if (interfaceBlurSeekBar != null) {
      interfaceBlurSeekBar.setProgressTintList(ColorStateList.valueOf(color));
      interfaceBlurSeekBar.setThumbTintList(ColorStateList.valueOf(color));
    }
    if (interfaceOpacitySeekBar != null) {
      interfaceOpacitySeekBar.setProgressTintList(ColorStateList.valueOf(color));
      interfaceOpacitySeekBar.setThumbTintList(ColorStateList.valueOf(color));
    }
    if (interfacePeriodTimesSwitch != null) {
      interfacePeriodTimesSwitch.setThumbTintList(ColorStateList.valueOf(color));
      interfacePeriodTimesSwitch.setTrackTintList(
          new ColorStateList(
              new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
              new int[] {
                ColorUtils.setAlphaComponent(color, 120),
                ColorUtils.setAlphaComponent(getColor(R.color.settings_muted), 72)
              }));
    }
    if (interfaceDayNumbersSwitch != null) {
      interfaceDayNumbersSwitch.setThumbTintList(ColorStateList.valueOf(color));
      interfaceDayNumbersSwitch.setTrackTintList(
          new ColorStateList(
              new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
              new int[] {
                ColorUtils.setAlphaComponent(color, 120),
                ColorUtils.setAlphaComponent(getColor(R.color.settings_muted), 72)
              }));
    }
    if (interfaceCourseCategorySwitch != null) {
      applySwitchTint(interfaceCourseCategorySwitch);
    }
  }

  private void showThemeColorDialog() {
    String[] colors = {"#806500", "#3D8BFF", "#2E9B68", "#D66B2C", "#8757C7", "#D65372"};
    final AlertDialog[] dialogHolder = new AlertDialog[1];
    LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(dp(8), dp(8), dp(8), dp(8));
    container.setBackground(createRoundedColorBackground(themeInputColor(), dp(20)));
    LinearLayout palette = new LinearLayout(this);
    palette.setGravity(Gravity.CENTER_VERTICAL);
    palette.setPadding(dp(12), dp(8), dp(12), dp(8));
    for (String color : colors) {
      View swatch = new View(this);
      GradientDrawable background = new GradientDrawable();
      background.setShape(GradientDrawable.OVAL);
      background.setColor(Color.parseColor(color));
      swatch.setBackground(background);
      swatch.setContentDescription(color);
      swatch.setOnClickListener(
          view -> {
            saveInterfaceThemeColor((String) view.getTag());
            if (dialogHolder[0] != null) {
              dialogHolder[0].dismiss();
            }
          });
      swatch.setTag(color);
      LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(44), dp(44));
      params.setMargins(dp(6), 0, dp(6), 0);
      palette.addView(swatch, params);
    }
    HorizontalScrollView paletteScroll = new HorizontalScrollView(this);
    paletteScroll.setHorizontalScrollBarEnabled(false);
    paletteScroll.setFillViewport(false);
    paletteScroll.addView(palette, new HorizontalScrollView.LayoutParams(-2, -2));
    container.addView(paletteScroll, new LinearLayout.LayoutParams(-1, -2));
    com.google.android.material.button.MaterialButton custom =
        new com.google.android.material.button.MaterialButton(this);
    custom.setText(R.string.settings_interface_custom_color);
    custom.setAllCaps(false);
    custom.setCornerRadius(dp(14));
    custom.setTextColor(contrastColor(themeAccentColor()));
    custom.setBackgroundTintList(ColorStateList.valueOf(themeAccentColor()));
    custom.setOnClickListener(
        view -> {
          if (dialogHolder[0] != null) {
            dialogHolder[0].dismiss();
          }
          showCustomColorPicker();
        });
    LinearLayout.LayoutParams customParams = new LinearLayout.LayoutParams(-1, dp(44));
    customParams.setMargins(dp(12), dp(4), dp(12), dp(8));
    container.addView(custom, customParams);
    dialogHolder[0] =
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_interface_theme_color)
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .create();
    showStyledDialog(dialogHolder[0]);
  }

  private void showCustomColorPicker() {
    final float[] hsv = new float[3];
    Color.colorToHSV(parseInterfaceColor(), hsv);
    LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(dp(12), dp(12), dp(12), dp(8));
    container.setBackground(createRoundedColorBackground(themeInputColor(), dp(20)));

    TextView hint = settingSummary(R.string.settings_interface_custom_color_summary);
    container.addView(hint, new LinearLayout.LayoutParams(-1, -2));

    ColorPickerView saturationValue = new ColorPickerView(this, false, hsv, null);
    ColorPickerView hue = new ColorPickerView(this, true, hsv, null);
    container.addView(saturationValue, new LinearLayout.LayoutParams(-1, dp(190)));
    LinearLayout.LayoutParams hueParams = new LinearLayout.LayoutParams(-1, dp(28));
    hueParams.topMargin = dp(10);
    container.addView(hue, hueParams);

    View preview = new View(this);
    LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, dp(36));
    previewParams.topMargin = dp(12);
    container.addView(preview, previewParams);
    TextView hex = settingValueText();
    hex.setGravity(Gravity.CENTER);
    container.addView(hex, new LinearLayout.LayoutParams(-1, dp(32)));
    updatePickerPreview(hsv, saturationValue, hue, preview, hex);

    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_interface_custom_color_picker)
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(
                R.string.settings_interface_custom_color_apply,
                (ignored, which) ->
                    saveInterfaceThemeColor(
                        String.format(
                            java.util.Locale.ROOT, "#%06X", 0xFFFFFF & Color.HSVToColor(hsv))))
            .create();
    showStyledDialog(dialog);
    saturationValue.setOnColorChanged(
        color -> updatePickerPreview(hsv, saturationValue, hue, preview, hex));
    hue.setOnColorChanged(color -> updatePickerPreview(hsv, saturationValue, hue, preview, hex));
  }

  private void updatePickerPreview(
      float[] hsv, ColorPickerView saturationValue, ColorPickerView hue) {
    updatePickerPreview(hsv, saturationValue, hue, null, null);
  }

  private void updatePickerPreview(
      float[] hsv,
      ColorPickerView saturationValue,
      ColorPickerView hue,
      @androidx.annotation.Nullable View preview,
      @androidx.annotation.Nullable TextView hex) {
    saturationValue.invalidate();
    hue.invalidate();
    int color = Color.HSVToColor(hsv);
    if (preview != null) {
      preview.setBackground(createRoundedColorBackground(color, dp(12)));
    }
    if (hex != null) {
      hex.setText(String.format(java.util.Locale.ROOT, "#%06X", 0xFFFFFF & color));
    }
  }

  private void saveInterfaceThemeColor(String color) {
    interfaceThemeColor = color;
    preferencesStore.writeThemeColor(interfaceThemeColor);
    updateThemeSwatch();
    updateInterfaceAccentControls();
    applyDetailThemeColor();
  }

  private void chooseBackgroundImage() {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.setType("image/*");
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.addFlags(
        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    startExternalActivityForResult(intent, REQUEST_BACKGROUND_IMAGE);
  }

  private void applyInterfaceBackgroundPreview() {
    if (interfaceBackgroundPreview == null) return;
    if (interfaceBackgroundLoader == null) {
      interfaceBackgroundLoader = new BackgroundImageLoader(interfaceBackgroundPreview, this);
    }
    if (interfaceBackgroundOpacity <= 0) {
      interfaceBackgroundLoader.load(null);
      return;
    }
    try {
      interfaceBackgroundPreview.setAlpha(interfaceBackgroundOpacity / 100f);
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        float radius = interfaceBackgroundBlur * getResources().getDisplayMetrics().density;
        interfaceBackgroundPreview.setRenderEffect(
            radius <= 0
                ? null
                : android.graphics.RenderEffect.createBlurEffect(
                    radius, radius, android.graphics.Shader.TileMode.CLAMP));
      }
      interfaceBackgroundLoader.load(interfaceBackgroundUri);
    } catch (RuntimeException error) {
      interfaceBackgroundPreview.setVisibility(View.GONE);
    }
  }

  private void chooseExportTimetable() {
    final int generation = uiCallbackGuard.nextGeneration();
    executor.execute(
        () ->
            transferController.loadExportCandidates(
                new TimetableTransferController.Callback() {
                  @Override
                  public void onExportCandidates(
                      List<TimetableTransferController.ExportCandidate> candidates) {
                    postUi(generation, () -> showExportCandidates(candidates));
                  }

                  @Override
                  public void onError(
                      TimetableTransferController.Operation operation, Throwable error) {
                    postUi(
                        generation,
                        () -> showError(errorMessage(R.string.settings_data_export_failed, error)));
                  }
                }));
  }

  private void showExportCandidates(List<TimetableTransferController.ExportCandidate> candidates) {
    if (candidates == null || candidates.isEmpty()) {
      showError(getString(R.string.settings_data_export_no_timetable));
      return;
    }
    String[] names = new String[candidates.size()];
    for (int index = 0; index < candidates.size(); index++) {
      names[index] = candidates.get(index).name;
    }
    final int[] selected = {0};
    showStyledDialog(
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_data_export_choose)
            .setSingleChoiceItems(names, 0, (dialog, which) -> selected[0] = which)
            .setNegativeButton(R.string.settings_timetable_cancel, null)
            .setPositiveButton(
                R.string.settings_data_export_action,
                (dialog, which) -> {
                  TimetableTransferController.ExportCandidate candidate =
                      candidates.get(selected[0]);
                  pendingExportTimetableId = candidate.id;
                  Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                  intent.setType("application/json");
                  intent.addCategory(Intent.CATEGORY_OPENABLE);
                  intent.putExtra(Intent.EXTRA_TITLE, candidate.filename);
                  startExternalActivityForResult(intent, REQUEST_EXPORT_JSON);
                })
            .create());
  }

  private void chooseJsonFile() {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    // Some document providers expose .json files as text/plain or octet-stream.
    intent.setType("*/*");
    intent.putExtra(
        Intent.EXTRA_MIME_TYPES,
        new String[] {"application/json", "text/plain", "application/octet-stream"});
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    startExternalActivityForResult(intent, REQUEST_IMPORT_JSON);
  }

  private void startExternalActivityForResult(Intent intent, int requestCode) {
    externalActivityInFlight = true;
    resumedWhileExternalActivityInFlight = false;
    suppressNextResumeInvalidation = false;
    try {
      startActivityForResult(intent, requestCode);
    } catch (RuntimeException error) {
      externalActivityInFlight = false;
      throw error;
    }
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    boolean resumedBeforeResult = resumedWhileExternalActivityInFlight;
    externalActivityInFlight = false;
    resumedWhileExternalActivityInFlight = false;
    suppressNextResumeInvalidation = !resumedBeforeResult;
    final int generation = uiCallbackGuard.nextGeneration();
    if (requestCode == REQUEST_BACKGROUND_IMAGE
        && resultCode == RESULT_OK
        && data != null
        && data.getData() != null) {
      Uri uri = data.getData();
      try {
        int flags = data.getFlags();
        if ((flags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0) {
          getContentResolver()
              .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        if ((flags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0) {
          getContentResolver()
              .takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        }
      } catch (SecurityException ignored) {
        // Some providers do not offer persistable permissions.
      }
      executor.execute(
          () -> {
            String storedUri = uri.toString();
            try {
              storedUri = copyBackgroundImage(uri).toString();
            } catch (IOException ignored) {
              // Keep the provider URI when the app cannot copy the selected image.
            }
            String finalStoredUri = storedUri;
            postUi(
                generation,
                () -> {
                  interfaceBackgroundUri = finalStoredUri;
                  if (interfaceBackgroundLoader != null) interfaceBackgroundLoader.invalidate();
                  preferencesStore.writeBackgroundUri(interfaceBackgroundUri);
                  applyInterfaceBackgroundPreview();
                });
          });
      return;
    }
    if (requestCode == REQUEST_EXPORT_JSON) {
      if (resultCode != RESULT_OK || data == null || data.getData() == null) {
        pendingExportTimetableId = 0L;
        transferController.cancel(
            TimetableTransferController.Operation.EXPORT,
            new TimetableTransferController.Callback() {});
        return;
      }
      Uri uri = data.getData();
      long timetableId = pendingExportTimetableId;
      pendingExportTimetableId = 0L;
      executor.execute(
          () ->
              transferController.exportSelected(
                  timetableId,
                  new TimetableTransferController.Callback() {
                    @Override
                    public void onExportReady(TimetableTransferController.ExportFile export) {
                      try (OutputStream stream = getContentResolver().openOutputStream(uri)) {
                        if (stream == null) throw new IOException("Unable to open export file");
                        try (OutputStreamWriter writer =
                            new OutputStreamWriter(
                                stream, java.nio.charset.StandardCharsets.UTF_8)) {
                          writer.write(export.content);
                          writer.flush();
                        }
                        postUi(
                            generation,
                            () ->
                                showStyledDialog(
                                    new AlertDialog.Builder(SettingsDetailActivity.this)
                                        .setMessage(R.string.settings_data_export_success)
                                        .setPositiveButton(android.R.string.ok, null)
                                        .create()));
                      } catch (IOException | RuntimeException error) {
                        postUi(
                            generation,
                            () ->
                                showError(
                                    errorMessage(R.string.settings_data_export_failed, error)));
                      }
                    }

                    @Override
                    public void onError(
                        TimetableTransferController.Operation operation, Throwable error) {
                      postUi(
                          generation,
                          () ->
                              showError(errorMessage(R.string.settings_data_export_failed, error)));
                    }
                  }));
      return;
    }
    if (requestCode != REQUEST_IMPORT_JSON
        || resultCode != RESULT_OK
        || data == null
        || data.getData() == null) {
      return;
    }
    Uri uri = data.getData();
    executor.execute(
        () -> {
          try {
            String json = readText(uri);
            transferController.previewImport(
                json,
                new TimetableTransferController.Callback() {
                  @Override
                  public void onImportPreview(TimetableJsonImportRepository.ImportPreview preview) {
                    if (preview.schemaVersion
                        == TimetableJsonImportRepository.SUPPORTED_SCHEMA_VERSION) {
                      postUi(generation, () -> showImportPreview(json, preview, new ArrayList<>()));
                      return;
                    }
                    List<TimetablePresetEntity> presets = presetRepository.listPresets();
                    postUi(generation, () -> showImportPreview(json, preview, presets));
                  }

                  @Override
                  public void onError(
                      TimetableTransferController.Operation operation, Throwable error) {
                    postUi(generation, () -> showError(importErrorMessage(error)));
                  }
                });
          } catch (Exception error) {
            postUi(generation, () -> showError(importErrorMessage(error)));
          }
        });
  }

  private String readText(Uri uri) throws java.io.IOException {
    StringBuilder result = new StringBuilder();
    InputStream stream = getContentResolver().openInputStream(uri);
    if (stream == null) throw new java.io.IOException("Unable to open import file");
    try (InputStream input = stream;
        BufferedReader reader =
            new BufferedReader(
                new InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8))) {
      String line;
      while ((line = reader.readLine()) != null) result.append(line).append('\n');
    }
    String text = result.toString();
    // Remove the UTF-8 BOM emitted by some desktop editors. JSONObject does not
    // accept it as whitespace at the beginning of a document.
    return text.length() > 0 && text.charAt(0) == '\uFEFF' ? text.substring(1) : text;
  }

  private Uri copyBackgroundImage(Uri source) throws IOException {
    File directory = new File(getFilesDir(), "timetable-background");
    if (!directory.exists() && !directory.mkdirs()) {
      throw new IOException("Unable to create background directory");
    }
    File target = new File(directory, "background-image");
    try (InputStream input = getContentResolver().openInputStream(source);
        FileOutputStream output = new FileOutputStream(target)) {
      if (input == null) {
        throw new IOException("Unable to open selected image");
      }
      byte[] buffer = new byte[8192];
      int count;
      while ((count = input.read(buffer)) >= 0) {
        if (count > 0) {
          output.write(buffer, 0, count);
        }
      }
    }
    return Uri.fromFile(target);
  }

  private void deleteCopiedBackgroundImage() {
    File target = new File(new File(getFilesDir(), "timetable-background"), "background-image");
    if (target.exists()) {
      //noinspection ResultOfMethodCallIgnored
      target.delete();
    }
  }

  private void showImportPreview(
      String json,
      TimetableJsonImportRepository.ImportPreview preview,
      List<TimetablePresetEntity> presets) {
    if (preview.schemaVersion == TimetableJsonImportRepository.SUPPORTED_SCHEMA_VERSION) {
      showV2ImportPreview(json, preview);
      return;
    }
    if (presets == null || presets.isEmpty()) {
      showError(getString(R.string.settings_data_import_no_preset));
      return;
    }
    String[] names = new String[presets.size()];
    int checked = 0;
    for (int index = 0; index < presets.size(); index++) {
      TimetablePresetEntity preset = presets.get(index);
      names[index] =
          (preset.builtIn ? getString(R.string.settings_timetable_builtin_name) : preset.name)
              + " · "
              + getString(R.string.settings_timetable_weeks, preset.totalWeeks);
      if (preset.totalWeeks == preview.totalWeeks) {
        checked = index;
      }
    }
    final int[] selected = {checked};
    String summary =
        getString(
            R.string.settings_data_import_preview_summary,
            preview.name,
            preview.startDate,
            preview.totalWeeks,
            preview.courses.size(),
            preview.periods.size());
    showStyledDialog(
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_data_import_preview)
            .setMessage(summary)
            .setSingleChoiceItems(names, checked, (dialog, which) -> selected[0] = which)
            .setNegativeButton(R.string.settings_timetable_cancel, null)
            .setPositiveButton(
                R.string.settings_data_import_action,
                (dialog, which) -> {
                  TimetablePresetEntity preset = presets.get(selected[0]);
                  executeJsonImport(json, preview, preset.id);
                })
            .create());
  }

  private void showV2ImportPreview(
      String json, TimetableJsonImportRepository.ImportPreview preview) {
    String summary =
        getString(
            R.string.settings_data_import_v2_preview_summary,
            preview.name,
            preview.startDate,
            preview.totalWeeks,
            preview.courses.size(),
            preview.periods.size(),
            preview.presetName,
            getString(R.string.settings_data_import_duplicate_name));
    showStyledDialog(
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_data_import_preview)
            .setMessage(summary)
            .setNegativeButton(R.string.settings_timetable_cancel, null)
            .setPositiveButton(
                R.string.settings_data_import_action,
                (dialog, which) -> executeJsonImport(json, preview))
            .create());
  }

  private void executeJsonImport(
      String json, TimetableJsonImportRepository.ImportPreview preview, long presetId) {
    final int generation = uiCallbackGuard.nextGeneration();
    executor.execute(() -> transferController.importV1(json, presetId, importCallback(generation)));
  }

  private void executeJsonImport(String json, TimetableJsonImportRepository.ImportPreview preview) {
    final int generation = uiCallbackGuard.nextGeneration();
    executor.execute(() -> transferController.importV2(json, importCallback(generation)));
  }

  private TimetableTransferController.Callback importCallback(int generation) {
    return new TimetableTransferController.Callback() {
      @Override
      public void onImportComplete(long timetableId) {
        try {
          preferencesStore.writeActiveTimetableIdAndWait(timetableId);
          postUi(
              generation,
              () -> {
                showTransferStatus(getString(R.string.settings_data_import_success), true);
                showStyledDialog(
                    new AlertDialog.Builder(SettingsDetailActivity.this)
                        .setMessage(R.string.settings_data_import_success)
                        .setPositiveButton(android.R.string.ok, (dialog, which) -> finish())
                        .setOnCancelListener(dialog -> finish())
                        .create());
              });
        } catch (RuntimeException error) {
          postUi(generation, () -> showError(importErrorMessage(error)));
        }
      }

      @Override
      public void onError(TimetableTransferController.Operation operation, Throwable error) {
        postUi(generation, () -> showError(importErrorMessage(error)));
      }
    };
  }

  private void renderTimetableManagement() {
    title.setText(R.string.settings_course_timetable_management);
    Intent intent = new Intent(this, TimetableManagerActivity.class);
    intent.putExtra(TimetableManagerActivity.EXTRA_PAGE, "list");
    startActivity(intent);
    finish();
  }

  private void addUnavailableManagementEntry(int titleRes) {
    LinearLayout row = addRow(content, titleRes, R.string.settings_detail_unavailable);
    row.setClickable(true);
    row.setFocusable(true);
    row.setOnClickListener(
        view ->
            new AlertDialog.Builder(this)
                .setMessage(R.string.settings_detail_unavailable)
                .setPositiveButton(android.R.string.ok, null)
                .show());
  }

  private void renderPresetList() {
    title.setText(R.string.settings_timetable_management);
    action.setVisibility(View.VISIBLE);
    action.setText(
        managingPresets ? R.string.settings_timetable_done : R.string.settings_timetable_manage);
    action.setOnClickListener(view -> togglePresetManagement());
    addFab.setVisibility(managingPresets ? View.GONE : View.VISIBLE);
    addFab.setOnClickListener(view -> createPreset());
    deleteFab.setVisibility(managingPresets ? View.VISIBLE : View.GONE);
    deleteFab.setEnabled(
        TimetablePresetSelection.canDeleteSelected(selectablePresetIds, selectedPresetIds));
    deleteFab.setAlpha(deleteFab.isEnabled() ? 1f : 0.45f);
    deleteFab.setOnClickListener(
        view -> showDeleteSelectedConfirmation(new ArrayList<>(selectedPresetIds)));
    managementHeader.setVisibility(managingPresets ? View.VISIBLE : View.GONE);
    selectAllCheck.setOnClickListener(
        view -> {
          Set<Long> toggled =
              TimetablePresetSelection.toggleAll(selectablePresetIds, selectedPresetIds);
          selectedPresetIds.clear();
          selectedPresetIds.addAll(toggled);
          displayPresetList(displayedPresets, displayedPeriodCounts);
        });
    content.removeAllViews();
    errorText = null;
    final int generation = uiCallbackGuard.nextGeneration();
    listLoadGeneration = generation;
    executor.execute(
        () -> {
          try {
            List<TimetablePresetEntity> presets = presetRepository.listPresets();
            List<Integer> periodCounts = new ArrayList<>();
            Set<Long> referencedIds = new HashSet<>();
            for (TimetablePresetEntity preset : presets) {
              periodCounts.add(presetRepository.loadPreset(preset.id).periods.size());
              if (presetRepository.isPresetReferenced(preset.id)) referencedIds.add(preset.id);
            }
            postUi(
                generation,
                () -> {
                  if (uiCallbackGuard.accepts(generation)) {
                    referencedPresetIds = new HashSet<>(referencedIds);
                    selectablePresetIds =
                        new HashSet<>(
                            TimetablePresetSelection.selectableIds(presets, referencedPresetIds));
                    selectedPresetIds.retainAll(selectablePresetIds);
                    displayPresetList(presets, periodCounts);
                  }
                });
          } catch (RuntimeException error) {
            postUi(
                generation,
                () -> {
                  if (uiCallbackGuard.accepts(generation))
                    showError(getString(R.string.settings_timetable_invalid));
                });
          }
        });
  }

  private void displayPresetList(List<TimetablePresetEntity> presets, List<Integer> periodCounts) {
    displayedPresets = new ArrayList<>(presets);
    displayedPeriodCounts = new ArrayList<>(periodCounts);
    content.removeAllViews();
    managementHeader.setVisibility(managingPresets ? View.VISIBLE : View.GONE);
    deleteFab.setVisibility(managingPresets ? View.VISIBLE : View.GONE);
    deleteFab.setEnabled(
        TimetablePresetSelection.canDeleteSelected(selectablePresetIds, selectedPresetIds));
    deleteFab.setAlpha(deleteFab.isEnabled() ? 1f : 0.45f);
    selectAllCheck.setChecked(
        TimetablePresetSelection.isAllSelected(selectablePresetIds, selectedPresetIds));
    selectAllCheck.setEnabled(!selectablePresetIds.isEmpty());
    selectionCount.setText(
        getString(R.string.settings_timetable_selection_count, selectedPresetIds.size()));
    errorText = null;
    String listError = pendingListError;
    pendingListError = null;
    List<TimetablePresetListRenderer.Row> rows =
        TimetablePresetListRenderer.render(
            presets, periodCounts, referencedPresetIds, selectedPresetIds, managingPresets);
    for (TimetablePresetListRenderer.Row row : rows) {
      TimetablePresetEntity preset = findPreset(presets, row.id);
      if (preset != null) addPresetCard(preset, row);
    }
    if (listError != null) showTransferStatus(listError, false);
  }

  private TimetablePresetEntity findPreset(List<TimetablePresetEntity> presets, long id) {
    for (TimetablePresetEntity preset : presets) {
      if (preset != null && preset.id == id) return preset;
    }
    return null;
  }

  private void addPresetCard(
      TimetablePresetEntity preset, TimetablePresetListRenderer.Row renderedRow) {
    View card = getLayoutInflater().inflate(R.layout.item_timetable_preset, content, false);
    String displayName =
        preset.builtIn ? getString(R.string.settings_timetable_builtin_name) : preset.name;
    ((TextView) card.findViewById(R.id.timetable_preset_name)).setText(displayName);
    TextView summary = card.findViewById(R.id.timetable_preset_summary);
    String summaryText =
        getString(R.string.settings_timetable_weeks, preset.totalWeeks)
            + " · "
            + getString(R.string.settings_timetable_periods, renderedRow.periodCount);
    if (renderedRow.builtIn) summaryText += " · " + getString(R.string.settings_timetable_builtin);
    else if (renderedRow.referenced) {
      summaryText += " · " + getString(R.string.settings_timetable_in_use);
    }
    summary.setText(summaryText);
    CheckBox check = card.findViewById(R.id.timetable_preset_check);
    ImageButton delete = card.findViewById(R.id.timetable_preset_delete);
    View arrow = card.findViewById(R.id.timetable_preset_arrow);
    check.setVisibility(managingPresets ? View.VISIBLE : View.GONE);
    check.setChecked(renderedRow.selected);
    check.setEnabled(renderedRow.selectable);
    delete.setVisibility(renderedRow.showDelete ? View.VISIBLE : View.GONE);
    arrow.setVisibility(renderedRow.showArrow ? View.VISIBLE : View.GONE);
    check.setOnClickListener(view -> togglePresetSelection(preset.id));
    delete.setOnClickListener(view -> showDeletePresetConfirmation(preset.id, displayName));
    card.setTag(THEME_SURFACE_TAG);
    card.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    applyDetailThemeViews(card);
    card.setContentDescription(displayName);
    card.setOnClickListener(
        view -> {
          if (managingPresets) {
            if (renderedRow.selectable) togglePresetSelection(preset.id);
          } else {
            IntentBuilder.openEditor(this, preset.id);
          }
        });
    content.addView(card);
  }

  private void togglePresetSelection(long id) {
    Set<Long> toggled =
        TimetablePresetSelection.toggleOne(selectablePresetIds, selectedPresetIds, id);
    selectedPresetIds.clear();
    selectedPresetIds.addAll(toggled);
    displayPresetList(displayedPresets, displayedPeriodCounts);
  }

  private void togglePresetManagement() {
    managingPresets = !managingPresets;
    selectedPresetIds.clear();
    renderPresetList();
  }

  private void showDeletePresetConfirmation(long id, String displayName) {
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_timetable_delete_single_title)
        .setMessage(getString(R.string.settings_timetable_delete_single_message, displayName))
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(
            R.string.settings_timetable_delete_action, (dialog, which) -> executeDeletePreset(id))
        .show();
  }

  private void showDeleteSelectedConfirmation(List<Long> ids) {
    if (ids.isEmpty()) {
      showError(getString(R.string.settings_timetable_no_selection));
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_timetable_delete_batch_title)
        .setMessage(getString(R.string.settings_timetable_delete_batch_message, ids.size()))
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(
            R.string.settings_timetable_delete_action,
            (dialog, which) -> executeDeleteSelectedPresets(ids))
        .show();
  }

  private void executeDeletePreset(long id) {
    final int generation = uiCallbackGuard.nextGeneration();
    executor.execute(
        () -> {
          try {
            presetRepository.deletePreset(id);
            postUi(generation, this::renderPresetList);
          } catch (RuntimeException error) {
            postUi(
                generation,
                () -> {
                  pendingListError = getString(R.string.settings_timetable_delete_protected);
                  renderPresetList();
                });
          }
        });
  }

  private void executeDeleteSelectedPresets(List<Long> ids) {
    final int generation = uiCallbackGuard.nextGeneration();
    executor.execute(
        () -> {
          try {
            presetRepository.deletePresets(ids);
            postUi(
                generation,
                () -> {
                  selectedPresetIds.clear();
                  managingPresets = false;
                  renderPresetList();
                });
          } catch (RuntimeException error) {
            postUi(
                generation,
                () -> {
                  pendingListError = getString(R.string.settings_timetable_delete_protected);
                  renderPresetList();
                });
          }
        });
  }

  private void createPreset() {
    final int generation = uiCallbackGuard.nextGeneration();
    executor.execute(
        () -> {
          try {
            TimetablePresetEntity preset =
                presetRepository.createPreset(nextPresetName(), 16, defaultPeriodDrafts());
            postUi(generation, () -> IntentBuilder.openEditor(this, preset.id));
          } catch (RuntimeException error) {
            postUi(generation, () -> showError(error.getMessage()));
          }
        });
  }

  private void loadBasePage(long id) {
    final int generation = uiCallbackGuard.nextGeneration();
    dirtyState.discard();
    bindingPageValues = true;
    title.setText(R.string.settings_timetable_base_title);
    action.setVisibility(View.VISIBLE);
    action.setText(R.string.settings_timetable_save);
    action.setOnClickListener(view -> saveBasePage());
    addFab.setVisibility(View.GONE);
    deleteFab.setVisibility(View.GONE);
    managementHeader.setVisibility(View.GONE);
    content.removeAllViews();
    errorText = null;
    executor.execute(
        () -> {
          try {
            TimetablePresetRepository.PresetSnapshot snapshot = presetRepository.loadPreset(id);
            postUi(generation, () -> renderBasePage(snapshot));
          } catch (RuntimeException error) {
            postUi(generation, () -> showError(error.getMessage()));
          }
        });
  }

  private void renderBasePage(TimetablePresetRepository.PresetSnapshot snapshot) {
    content.removeAllViews();
    errorText = null;
    editingBuiltIn = snapshot.preset.builtIn;
    TimetablePresetEditorController.BaseState baseState =
        TimetablePresetEditorController.baseState(
            snapshot.preset.name, snapshot.preset.totalWeeks, editingBuiltIn);
    View nameRow = getLayoutInflater().inflate(R.layout.item_timetable_setting_row, content, false);
    nameRow.setTag(THEME_SURFACE_TAG);
    nameRow.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    ImageView nameIcon = nameRow.findViewById(R.id.timetable_setting_icon);
    nameIcon.setImageResource(R.drawable.ic_edit);
    nameIcon.setColorFilter(themeAccentColor());
    ((TextView) nameRow.findViewById(R.id.timetable_setting_label)).setTextColor(themeTextColor());
    ((TextView) nameRow.findViewById(R.id.timetable_setting_label))
        .setText(R.string.settings_timetable_name);
    nameInput = nameRow.findViewById(R.id.timetable_setting_input);
    nameInput.setBackground(createRoundedColorBackground(themeInputColor(), dp(16)));
    nameInput.setText(
        editingBuiltIn ? getString(R.string.settings_timetable_builtin_name) : baseState.name);
    nameInput.setEnabled(baseState.nameEditable);
    watchDirty(nameInput);
    nameInput.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    applyDetailThemeViews(nameRow);
    content.addView(nameRow, fullParams(8));

    View weeksRow =
        getLayoutInflater().inflate(R.layout.item_timetable_setting_row, content, false);
    weeksRow.setTag(THEME_SURFACE_TAG);
    weeksRow.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    ImageView weeksIcon = weeksRow.findViewById(R.id.timetable_setting_icon);
    weeksIcon.setImageResource(R.drawable.ic_calendar);
    weeksIcon.setColorFilter(themeAccentColor());
    ((TextView) weeksRow.findViewById(R.id.timetable_setting_label)).setTextColor(themeTextColor());
    ((TextView) weeksRow.findViewById(R.id.timetable_setting_label))
        .setText(R.string.settings_timetable_total_weeks);
    weeksInput = weeksRow.findViewById(R.id.timetable_setting_input);
    weeksInput.setBackground(createRoundedColorBackground(themeInputColor(), dp(16)));
    weeksInput.setText(String.valueOf(snapshot.preset.totalWeeks));
    weeksInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    watchDirty(weeksInput);
    applyDetailThemeViews(weeksRow);
    content.addView(weeksRow, fullParams(10));

    View periodsRow =
        getLayoutInflater().inflate(R.layout.item_timetable_period_summary, content, false);
    periodsRow.setTag(THEME_SURFACE_TAG);
    periodsRow.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    ImageView periodsIcon = periodsRow.findViewById(R.id.timetable_period_summary_icon);
    periodsIcon.setColorFilter(themeAccentColor());
    periodCountView = periodsRow.findViewById(R.id.timetable_period_summary_count);
    periodCountView.setTextColor(themeMutedColor());
    periodCountView.setText(
        getString(R.string.settings_timetable_periods, snapshot.periods.size()));
    periodsRow.setOnClickListener(view -> IntentBuilder.openPeriodsEditor(this, presetId));
    applyDetailThemeViews(periodsRow);
    content.addView(periodsRow, fullParams(10));
    bindingPageValues = false;
  }

  private void loadPeriodsPage(long id) {
    final int generation = uiCallbackGuard.nextGeneration();
    dirtyState.discard();
    bindingPageValues = true;
    title.setText(R.string.settings_timetable_period_page_title);
    action.setVisibility(View.VISIBLE);
    action.setText(R.string.settings_timetable_save);
    action.setOnClickListener(view -> savePeriodsPage());
    addFab.setVisibility(View.GONE);
    deleteFab.setVisibility(View.GONE);
    managementHeader.setVisibility(View.GONE);
    content.removeAllViews();
    errorText = null;
    executor.execute(
        () -> {
          try {
            TimetablePresetRepository.PresetSnapshot snapshot = presetRepository.loadPreset(id);
            postUi(generation, () -> renderPeriodsPage(snapshot));
          } catch (RuntimeException error) {
            postUi(generation, () -> showError(error.getMessage()));
          }
        });
  }

  private void renderPeriodsPage(TimetablePresetRepository.PresetSnapshot snapshot) {
    content.removeAllViews();
    errorText = null;
    editingBuiltIn = snapshot.preset.builtIn;
    TextView intro = new TextView(this);
    intro.setText(R.string.settings_timetable_periods_summary);
    intro.setTag(THEME_MUTED_TAG);
    intro.setTextColor(themeMutedColor());
    intro.setTextSize(14);
    content.addView(intro, fullParams(8));
    periodRows.clear();
    periodEditorState =
        TimetablePresetEditorController.fromPeriods(snapshot.periods, editingBuiltIn);
    periodContainer = new LinearLayout(this);
    periodContainer.setOrientation(LinearLayout.VERTICAL);
    content.addView(periodContainer, fullParams(8));
    for (TimetablePresetEditorController.PeriodState period : periodEditorState.periods()) {
      addPeriodRow(period.number, period.originalNumber, period.startTime, period.endTime);
    }
    addPeriodActions();
    bindingPageValues = false;
  }

  private TextView errorTextView() {
    TextView error = new TextView(this);
    error.setTag(THEME_MUTED_TAG);
    error.setTextColor(themeMutedColor());
    error.setTextSize(14);
    error.setPadding(dp(16), dp(12), dp(16), dp(12));
    error.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(20)));
    return error;
  }

  private void addPeriodRow(int number, int originalNumber, String start, String end) {
    View row =
        getLayoutInflater().inflate(R.layout.item_timetable_period_editor, periodContainer, false);
    row.setTag(THEME_SURFACE_TAG);
    row.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    TextView periodNumber = row.findViewById(R.id.timetable_period_number);
    periodNumber.setTextColor(themeTextColor());
    periodNumber.setText(getString(R.string.settings_timetable_period_number, number));
    EditText startInput = row.findViewById(R.id.timetable_period_start);
    EditText endInput = row.findViewById(R.id.timetable_period_end);
    startInput.setText(start);
    endInput.setText(end);
    startInput.setBackground(createRoundedColorBackground(themeInputColor(), dp(16)));
    endInput.setBackground(createRoundedColorBackground(themeInputColor(), dp(16)));
    startInput.setTextColor(themeTextColor());
    endInput.setTextColor(themeTextColor());
    startInput.setContentDescription(getString(R.string.settings_course_start_time));
    endInput.setContentDescription(getString(R.string.settings_course_end_time));
    configureTimeInput(startInput);
    configureTimeInput(endInput);
    PeriodRow state = new PeriodRow(number, originalNumber, startInput, endInput, row);
    ImageButton remove = row.findViewById(R.id.timetable_period_remove);
    remove.setColorFilter(themeAccentColor());
    remove.setOnClickListener(view -> removePeriod(state));
    periodRows.add(state);
    periodContainer.addView(row);
  }

  private void configureTimeInput(EditText input) {
    watchDirty(input);
    input.setFocusable(false);
    input.setFocusableInTouchMode(false);
    input.setClickable(true);
    input.setCursorVisible(false);
    input.setInputType(android.text.InputType.TYPE_NULL);
    input.setOnClickListener(view -> showTimePicker((EditText) view));
  }

  private void showTimePicker(EditText target) {
    int[] time = parseClock(target.getText().toString());
    View pickerView = getLayoutInflater().inflate(R.layout.dialog_time_picker, null, false);
    pickerView.setBackground(createRoundedColorBackground(themeInputColor(), dp(20)));
    TimePicker picker = pickerView.findViewById(R.id.timetable_time_picker);
    picker.setIs24HourView(true);
    picker.setHour(time[0]);
    picker.setMinute(time[1]);
    showStyledDialog(
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_timetable_select_time)
            .setView(pickerView)
            .setNegativeButton(R.string.settings_timetable_cancel, null)
            .setPositiveButton(
                R.string.settings_timetable_confirm,
                (dialog, which) ->
                    target.setText(clock(picker.getHour() * 60 + picker.getMinute())))
            .create());
  }

  private static int[] parseClock(String value) {
    if (value != null && value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) {
      return new int[] {
        Integer.parseInt(value.substring(0, 2)), Integer.parseInt(value.substring(3, 5))
      };
    }
    return new int[] {8, 0};
  }

  private void removePeriod(PeriodRow period) {
    if (periodRows.size() <= 1) return;
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_timetable_delete_period_title)
        .setMessage(getString(R.string.settings_timetable_delete_period_message, period.number))
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(
            R.string.settings_timetable_delete_action,
            (dialog, which) -> {
              int removedIndex = periodRows.indexOf(period);
              if (periodEditorState != null) periodEditorState.removePeriod(removedIndex);
              periodRows.remove(period);
              dirtyState.markDirty();
              periodContainer.removeView(period.row);
              for (int index = 0; index < periodRows.size(); index++) {
                PeriodRow row = periodRows.get(index);
                row.number = index + 1;
                ((TextView) row.row.findViewById(R.id.timetable_period_number))
                    .setText(getString(R.string.settings_timetable_period_number, row.number));
              }
            })
        .show();
  }

  private void addPeriodActions() {
    ImageButton add = new ImageButton(this);
    add.setImageResource(R.drawable.ic_add);
    add.setColorFilter(themeAccentColor());
    add.setContentDescription(getString(R.string.settings_timetable_add_period));
    add.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    add.setTag(THEME_SURFACE_TAG);
    add.setScaleType(ImageView.ScaleType.CENTER);
    add.setMinimumHeight(dp(52));
    add.setClickable(true);
    add.setFocusable(true);
    add.setOnClickListener(
        view -> {
          TimetablePresetEditorController.PeriodState added =
              periodEditorState == null ? null : periodEditorState.addPeriod();
          if (added == null) {
            showError(getString(R.string.settings_timetable_fixed_time_invalid));
            return;
          }
          addPeriodRow(added.number, added.originalNumber, added.startTime, added.endTime);
          dirtyState.markDirty();
        });
    content.addView(add, fullParams(8));
  }

  private void saveBasePage() {
    if (savingChanges) return;
    final int generation = uiCallbackGuard.nextGeneration();
    try {
      int weeks = Integer.parseInt(weeksInput.getText().toString().trim());
      TimetablePresetEditorController.BaseState baseState =
          TimetablePresetEditorController.baseState(
              nameInput.getText().toString(), weeks, editingBuiltIn);
      String name = baseState.saveName();
      savingChanges = true;
      action.setEnabled(false);
      action.setAlpha(0.55f);
      executor.execute(
          () -> {
            try {
              presetRepository.updatePresetDetails(presetId, name, weeks);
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
                    showError(error.getMessage());
                  });
            }
          });
    } catch (NumberFormatException error) {
      showError(getString(R.string.settings_timetable_invalid));
    }
  }

  private void savePeriodsPage() {
    if (savingChanges) return;
    final int generation = uiCallbackGuard.nextGeneration();
    List<TimetablePresetRepository.PeriodDraft> drafts = new ArrayList<>();
    if (periodEditorState != null) {
      List<TimetablePresetEditorController.PeriodState> states = periodEditorState.periods();
      for (int index = 0; index < periodRows.size(); index++) {
        PeriodRow row = periodRows.get(index);
        TimetablePresetEditorController.PeriodState state = states.get(index);
        state.startTime = row.start.getText().toString().trim();
        state.endTime = row.end.getText().toString().trim();
      }
      drafts.addAll(periodEditorState.toDrafts());
    }
    savingChanges = true;
    action.setEnabled(false);
    action.setAlpha(0.55f);
    executor.execute(
        () -> {
          try {
            TimetablePresetRepository.PresetSnapshot snapshot =
                presetRepository.loadPreset(presetId);
            presetRepository.updatePreset(
                presetId, snapshot.preset.name, snapshot.preset.totalWeeks, drafts);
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
                  showError(error.getMessage());
                });
          }
        });
  }

  private String nextPresetName() {
    String base = getString(R.string.settings_timetable_new_default);
    String candidate = base;
    int suffix = 2;
    boolean used;
    do {
      used = false;
      for (TimetablePresetEntity preset : presetRepository.listPresets()) {
        if (preset.name.equalsIgnoreCase(candidate)) {
          used = true;
          candidate = base + " " + suffix++;
          break;
        }
      }
    } while (used);
    return candidate;
  }

  static FixedDurationState inferFixedDuration(List<TimetablePresetPeriodEntity> periods) {
    TimetablePresetEditorController.FixedDurationState state =
        TimetablePresetEditorController.inferFixedDuration(periods);
    return new FixedDurationState(state.enabled, state.minutes);
  }

  static String updateFixedEnd(String startTime, int durationMinutes) {
    return TimetablePresetEditorController.updateFixedEnd(startTime, durationMinutes);
  }

  static List<TimetablePresetRepository.PeriodDraft> defaultPeriodDrafts() {
    return TimetablePresetEditorController.defaultPeriodDrafts();
  }

  private void addLanguageSelector(LinearLayout target) {
    RadioGroup group = new RadioGroup(this);
    group.setPadding(0, dp(8), 0, 0);
    RadioButton system = radioButton(R.string.settings_language_system);
    RadioButton chinese = radioButton(R.string.settings_language_zh);
    RadioButton english = radioButton(R.string.settings_language_en);
    system.setId(View.generateViewId());
    chinese.setId(View.generateViewId());
    english.setId(View.generateViewId());
    group.addView(system);
    group.addView(chinese);
    group.addView(english);
    final boolean[] bindingLanguage = {true};
    group.setOnCheckedChangeListener(
        (radioGroup, checkedId) -> {
          String mode =
              checkedId == chinese.getId()
                  ? SchedulePreferences.LOCALE_ZH_CN
                  : checkedId == english.getId()
                      ? SchedulePreferences.LOCALE_EN
                      : SchedulePreferences.LOCALE_SYSTEM;
          if (!shouldApplyLanguageSelection(currentLocaleMode(), mode, bindingLanguage[0])) {
            return;
          }
          preferencesStore.writeLocaleModeAndWait(mode);
          getWindow().setWindowAnimations(0);
          AppCompatDelegate.setApplicationLocales(
              SchedulePreferences.LOCALE_ZH_CN.equals(mode)
                  ? LocaleListCompat.forLanguageTags("zh-CN")
                  : SchedulePreferences.LOCALE_EN.equals(mode)
                      ? LocaleListCompat.forLanguageTags("en")
                      : LocaleListCompat.getEmptyLocaleList());
          overridePendingTransition(0, 0);
        });
    target.addView(group);
    String mode = currentLocaleMode();
    if (SchedulePreferences.LOCALE_ZH_CN.equals(mode)) chinese.setChecked(true);
    else if (SchedulePreferences.LOCALE_EN.equals(mode)) english.setChecked(true);
    else system.setChecked(true);
    bindingLanguage[0] = false;
  }

  private RadioButton radioButton(int textRes) {
    RadioButton button = new RadioButton(this);
    button.setText(textRes);
    button.setTag(THEME_TEXT_TAG);
    button.setTextColor(themeTextColor());
    button.setTextSize(16);
    button.setGravity(Gravity.CENTER_VERTICAL);
    button.setMinHeight(dp(56));
    button.setPadding(dp(16), 0, dp(16), 0);
    button.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    RadioGroup.LayoutParams params = new RadioGroup.LayoutParams(-1, dp(56));
    params.setMargins(0, 0, 0, dp(8));
    button.setLayoutParams(params);
    return button;
  }

  static boolean shouldApplyLanguageSelection(
      String currentMode, String selectedMode, boolean binding) {
    return !binding && selectedMode != null && !selectedMode.equals(currentMode);
  }

  private String currentLocaleMode() {
    LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
    if (locales.isEmpty()) return SchedulePreferences.LOCALE_SYSTEM;
    return locales.get(0).toLanguageTag().startsWith("zh")
        ? SchedulePreferences.LOCALE_ZH_CN
        : SchedulePreferences.LOCALE_EN;
  }

  private void addUnavailable(LinearLayout target) {
    addRow(target, R.string.settings_detail_unavailable, R.string.settings_detail_unavailable);
  }

  private LinearLayout addRow(LinearLayout target, int titleRes, int summaryRes) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setMinimumHeight(dp(64));
    row.setPadding(dp(16), dp(12), dp(16), dp(12));
    row.setBackground(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
    row.setTag(THEME_SURFACE_TAG);
    row.setLayoutParams(fullParams(8));
    TextView heading = new TextView(this);
    heading.setText(titleRes);
    heading.setTag(THEME_TEXT_TAG);
    heading.setTextColor(themeTextColor());
    heading.setTextSize(16);
    row.addView(heading);
    TextView summary = new TextView(this);
    summary.setText(summaryRes);
    summary.setTag(THEME_MUTED_TAG);
    summary.setTextColor(themeMutedColor());
    summary.setTextSize(13);
    row.addView(summary);
    target.addView(row);
    return row;
  }

  private String errorMessage(int titleRes, Throwable error) {
    String detail = error == null ? null : error.getMessage();
    return getString(titleRes) + (detail == null || detail.trim().isEmpty() ? "" : ": " + detail);
  }

  private String importErrorMessage(Throwable error) {
    if (error != null && "JSON file is empty".equals(error.getMessage())) {
      return getString(R.string.settings_data_import_empty);
    }
    return errorMessage(R.string.settings_data_import_failed, error);
  }

  private void showError(String message) {
    showTransferStatus(message, false);
  }

  private void showTransferStatus(String message, boolean success) {
    if (errorText == null && content != null) {
      errorText = errorTextView();
      content.addView(errorText, fullParams(8));
    }
    if (errorText != null) {
      errorText.setText(
          message == null || message.trim().isEmpty()
              ? getString(R.string.settings_timetable_invalid)
              : message);
      errorText.setTextColor(success ? themeAccentColor() : themeMutedColor());
      errorText.setVisibility(View.VISIBLE);
      if (detailScroll != null) {
        errorText.post(() -> detailScroll.fullScroll(View.FOCUS_DOWN));
      }
    }
  }

  private LinearLayout.LayoutParams fullParams(int topMargin) {
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
    params.setMargins(0, dp(topMargin), 0, 0);
    return params;
  }

  private void watchDirty(EditText input) {
    input.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {
            if (!bindingPageValues) dirtyState.markDirty();
          }

          @Override
          public void afterTextChanged(Editable s) {}
        });
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private AlertDialog showStyledDialog(AlertDialog dialog) {
    dialog.show();
    styleDialog(dialog);
    return dialog;
  }

  private void styleDialog(AlertDialog dialog) {
    android.view.Window window = dialog.getWindow();
    if (window != null) {
      window.setBackgroundDrawable(createRoundedColorBackground(themeSurfaceColor(), dp(28)));
      window.setDimAmount(0.28f);
    }
    int titleId = dialog.getContext().getResources().getIdentifier("alertTitle", "id", "android");
    TextView titleView = titleId == 0 ? null : dialog.findViewById(titleId);
    if (titleView != null) {
      titleView.setTextColor(themeTextColor());
      titleView.setTextSize(20);
    }
    TextView messageView = dialog.findViewById(android.R.id.message);
    if (messageView != null) {
      messageView.setTextColor(themeTextColor());
      messageView.setTextSize(15);
    }
    android.widget.ListView listView = dialog.getListView();
    if (listView != null) {
      for (int index = 0; index < listView.getChildCount(); index++) {
        View child = listView.getChildAt(index);
        if (child instanceof TextView) {
          ((TextView) child).setTextColor(themeTextColor());
        } else if (child instanceof android.view.ViewGroup) {
          android.view.ViewGroup group = (android.view.ViewGroup) child;
          for (int childIndex = 0; childIndex < group.getChildCount(); childIndex++) {
            View nested = group.getChildAt(childIndex);
            if (nested instanceof TextView) {
              ((TextView) nested).setTextColor(themeTextColor());
            }
          }
        }
      }
    }
    for (int which :
        new int[] {
          AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL
        }) {
      TextView button = dialog.getButton(which);
      if (button != null) {
        button.setAllCaps(false);
        button.setTextColor(themeAccentColor());
        button.setMinHeight(dp(48));
      }
    }
  }

  private GradientDrawable createRoundedColorBackground(int color, int radiusDp) {
    GradientDrawable background = new GradientDrawable();
    background.setColor(color);
    background.setCornerRadius(radiusDp);
    return background;
  }

  private static String clock(int minutes) {
    return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
  }

  @Override
  protected void onSaveInstanceState(Bundle outState) {
    outState.putLong(STATE_PENDING_EXPORT_TIMETABLE_ID, pendingExportTimetableId);
    super.onSaveInstanceState(outState);
  }

  @Override
  protected void onDestroy() {
    uiCallbackGuard.destroy();
    if (interfaceBackgroundLoader != null) interfaceBackgroundLoader.close();
    if (keyboardVisibilityHelper != null) keyboardVisibilityHelper.detachFocusListener();
    executor.shutdownNow();
    if (preferencesStore != null) preferencesStore.close();
    super.onDestroy();
  }

  static final class FixedDurationState {
    final boolean enabled;
    final int minutes;

    FixedDurationState(boolean enabled, int minutes) {
      this.enabled = enabled;
      this.minutes = minutes;
    }
  }

  private interface OnColorChanged {
    void onChanged(int color);
  }

  private final class ColorPickerView extends View {
    private final boolean hueMode;
    private final float[] hsv;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    @androidx.annotation.Nullable private OnColorChanged listener;

    ColorPickerView(
        android.content.Context context,
        boolean hueMode,
        float[] hsv,
        @androidx.annotation.Nullable OnColorChanged listener) {
      super(context);
      this.hueMode = hueMode;
      this.hsv = hsv;
      this.listener = listener;
      setFocusable(true);
      setClickable(true);
    }

    void setOnColorChanged(@androidx.annotation.Nullable OnColorChanged listener) {
      this.listener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
      super.onDraw(canvas);
      int width = getWidth();
      int height = getHeight();
      if (width <= 0 || height <= 0) return;
      if (hueMode) {
        paint.setShader(
            new LinearGradient(
                0,
                0,
                width,
                0,
                new int[] {
                  Color.RED,
                  Color.MAGENTA,
                  Color.BLUE,
                  Color.CYAN,
                  Color.GREEN,
                  Color.YELLOW,
                  Color.RED
                },
                null,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(null);
        float x = hsv[0] / 360f * width;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2));
        paint.setColor(Color.WHITE);
        canvas.drawCircle(x, height / 2f, Math.max(dp(7), height / 2f - dp(2)), paint);
        paint.setColor(Color.BLACK);
        paint.setStrokeWidth(dp(1));
        canvas.drawCircle(x, height / 2f, Math.max(dp(8), height / 2f - dp(1)), paint);
        paint.setStyle(Paint.Style.FILL);
        return;
      }

      int hueColor = Color.HSVToColor(new float[] {hsv[0], 1f, 1f});
      paint.setShader(
          new LinearGradient(0, 0, width, 0, Color.WHITE, hueColor, Shader.TileMode.CLAMP));
      canvas.drawRect(0, 0, width, height, paint);
      paint.setShader(
          new LinearGradient(0, 0, 0, height, 0x00FFFFFF, Color.BLACK, Shader.TileMode.CLAMP));
      canvas.drawRect(0, 0, width, height, paint);
      paint.setShader(null);
      float x = hsv[1] * width;
      float y = (1f - hsv[2]) * height;
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(dp(2));
      paint.setColor(Color.WHITE);
      canvas.drawCircle(x, y, dp(8), paint);
      paint.setColor(Color.BLACK);
      paint.setStrokeWidth(dp(1));
      canvas.drawCircle(x, y, dp(9), paint);
      paint.setStyle(Paint.Style.FILL);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
      if (event.getActionMasked() != MotionEvent.ACTION_DOWN
          && event.getActionMasked() != MotionEvent.ACTION_MOVE
          && event.getActionMasked() != MotionEvent.ACTION_UP) {
        return true;
      }
      float x = Math.max(0f, Math.min(getWidth(), event.getX()));
      float y = Math.max(0f, Math.min(getHeight(), event.getY()));
      if (hueMode) {
        hsv[0] = x / Math.max(1f, getWidth()) * 360f;
      } else {
        hsv[1] = x / Math.max(1f, getWidth());
        hsv[2] = 1f - y / Math.max(1f, getHeight());
      }
      invalidate();
      if (listener != null) {
        listener.onChanged(Color.HSVToColor(hsv));
      }
      return true;
    }
  }

  private static final class PeriodRow {
    int number;
    final int originalNumber;
    final EditText start;
    final EditText end;
    final View row;

    PeriodRow(int number, int originalNumber, EditText start, EditText end, View row) {
      this.number = number;
      this.originalNumber = originalNumber;
      this.start = start;
      this.end = end;
      this.row = row;
    }
  }

  private static final class IntentBuilder {
    static void openEditor(SettingsDetailActivity activity, long id) {
      openPage(activity, id, PAGE_BASE);
    }

    static void openPeriodsEditor(SettingsDetailActivity activity, long id) {
      openPage(activity, id, PAGE_PERIODS);
    }

    private static void openPage(SettingsDetailActivity activity, long id, String page) {
      android.content.Intent intent =
          new android.content.Intent(activity, SettingsDetailActivity.class);
      intent.putExtra(SettingsActivity.EXTRA_SECTION, SettingsActivity.SECTION_TIMETABLE);
      intent.putExtra(EXTRA_PRESET_ID, id);
      intent.putExtra(EXTRA_TIMETABLE_PAGE, page);
      activity.startActivity(intent);
    }
  }
}
