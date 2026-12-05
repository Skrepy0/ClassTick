package com.skrepy.classtick.ui.settings;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.TimePicker;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.skrepy.classtick.R;
import com.skrepy.classtick.data.local.ScheduleDatabase;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferences;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
import com.skrepy.classtick.data.settings.TimetablePresetRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SettingsDetailActivity extends AppCompatActivity {
  static final String EXTRA_PRESET_ID = "timetable_preset_id";
  private SchedulePreferencesStore preferencesStore;
  private TimetablePresetRepository presetRepository;
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private LinearLayout content;
  private TextView title;
  private TextView action;
  private ImageButton addFab;
  private View managementHeader;
  private CheckBox selectAllCheck;
  private TextView selectionCount;
  private long presetId;
  private boolean timetableListMode;
  private boolean managingPresets;
  private boolean editingBuiltIn;
  private final Set<Long> selectedPresetIds = new HashSet<>();
  private Set<Long> referencedPresetIds = new HashSet<>();
  private Set<Long> selectablePresetIds = new HashSet<>();
  private List<TimetablePresetEntity> displayedPresets = new ArrayList<>();
  private List<Integer> displayedPeriodCounts = new ArrayList<>();
  private int listLoadGeneration;
  private String pendingListError;
  private EditText nameInput;
  private EditText weeksInput;
  private LinearLayout periodContainer;
  private TextView errorText;
  private final List<PeriodRow> periodRows = new ArrayList<>();

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    setContentView(R.layout.activity_settings_detail);
    View root = findViewById(R.id.settings_detail_root);
    WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(true);
    WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(true);
    getWindow().setStatusBarColor(getColor(R.color.settings_background));
    getWindow().setNavigationBarColor(getColor(R.color.settings_background));
    int initialLeft = root.getPaddingLeft();
    int initialTop = root.getPaddingTop();
    int initialRight = root.getPaddingRight();
    int initialBottom = root.getPaddingBottom();
    ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
      Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
      view.setPadding(initialLeft, initialTop + bars.top, initialRight, initialBottom + bars.bottom);
      return insets;
    });
    ViewCompat.requestApplyInsets(root);
    title = findViewById(R.id.settings_detail_title);
    action = findViewById(R.id.settings_detail_action);
    addFab = findViewById(R.id.settings_timetable_add_fab);
    managementHeader = findViewById(R.id.settings_detail_management_header);
    selectAllCheck = findViewById(R.id.settings_detail_select_all);
    selectionCount = findViewById(R.id.settings_detail_selection_count);
    content = findViewById(R.id.settings_detail_content);
    preferencesStore = new SchedulePreferencesStore(this);
    presetRepository = new TimetablePresetRepository(ScheduleDatabase.getInstance(this).scheduleDao());
    findViewById(R.id.settings_detail_back).setOnClickListener(view -> finish());
    String section = getIntent().getStringExtra(SettingsActivity.EXTRA_SECTION);
    if (SettingsActivity.SECTION_TIMETABLE.equals(section)) {
      presetId = getIntent().getLongExtra(EXTRA_PRESET_ID, 0L);
      timetableListMode = presetId == 0L;
      if (timetableListMode) renderPresetList(); else loadEditor(presetId);
    } else {
      renderSection(section == null ? SettingsActivity.SECTION_ABOUT : section);
    }
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (timetableListMode && !managingPresets && content != null) {
      renderPresetList();
    }
  }

  private void renderSection(String section) {
    timetableListMode = false;
    managingPresets = false;
    action.setVisibility(View.GONE);
    addFab.setVisibility(View.GONE);
    managementHeader.setVisibility(View.GONE);
    content.removeAllViews();
    if (SettingsActivity.SECTION_LANGUAGE.equals(section)) {
      title.setText(R.string.settings_language);
      addLanguageSelector(content);
    } else if (SettingsActivity.SECTION_INTERFACE.equals(section)) {
      title.setText(R.string.settings_interface);
      addRow(content, R.string.settings_appearance_theme, R.string.settings_detail_unavailable);
      addRow(content, R.string.settings_appearance_density, R.string.settings_detail_unavailable);
    } else if (SettingsActivity.SECTION_DATA.equals(section)) {
      title.setText(R.string.settings_data_management);
      addRow(content, R.string.settings_data_export, R.string.settings_detail_unavailable);
      addRow(content, R.string.settings_data_import, R.string.settings_detail_unavailable);
      addRow(content, R.string.settings_data_recycle, R.string.settings_detail_unavailable);
    } else {
      title.setText(R.string.settings_about);
      addRow(content, R.string.settings_about_version, R.string.settings_about_summary);
    }
  }

  private void renderPresetList() {
    title.setText(R.string.settings_timetable_management);
    action.setVisibility(View.VISIBLE);
    action.setText(managingPresets ? R.string.settings_timetable_done : R.string.settings_timetable_manage);
    action.setOnClickListener(view -> togglePresetManagement());
    addFab.setVisibility(managingPresets ? View.GONE : View.VISIBLE);
    addFab.setOnClickListener(view -> createPreset());
    managementHeader.setVisibility(managingPresets ? View.VISIBLE : View.GONE);
    selectAllCheck.setOnClickListener(view -> {
      Set<Long> toggled = TimetablePresetSelection.toggleAll(selectablePresetIds, selectedPresetIds);
      selectedPresetIds.clear();
      selectedPresetIds.addAll(toggled);
      displayPresetList(displayedPresets, displayedPeriodCounts);
    });
    content.removeAllViews();
    errorText = new TextView(this);
    errorText.setTextColor(getColor(R.color.settings_muted));
    errorText.setTextSize(14);
    content.addView(errorText, fullParams(4));
    int generation = ++listLoadGeneration;
    executor.execute(() -> {
      try {
        List<TimetablePresetEntity> presets = presetRepository.listPresets();
        List<Integer> periodCounts = new ArrayList<>();
        Set<Long> referencedIds = new HashSet<>();
        for (TimetablePresetEntity preset : presets) {
          periodCounts.add(presetRepository.loadPreset(preset.id).periods.size());
          if (presetRepository.isPresetReferenced(preset.id)) referencedIds.add(preset.id);
        }
        runOnUiThread(() -> {
          if (generation == listLoadGeneration) {
            referencedPresetIds = new HashSet<>(referencedIds);
            selectablePresetIds = new HashSet<>(
                TimetablePresetSelection.selectableIds(presets, referencedPresetIds));
            selectedPresetIds.retainAll(selectablePresetIds);
            displayPresetList(presets, periodCounts);
          }
        });
      } catch (RuntimeException error) {
        runOnUiThread(() -> {
          if (generation == listLoadGeneration) showError(getString(R.string.settings_timetable_invalid));
        });
      }
    });
  }

  private void displayPresetList(List<TimetablePresetEntity> presets, List<Integer> periodCounts) {
    displayedPresets = new ArrayList<>(presets);
    displayedPeriodCounts = new ArrayList<>(periodCounts);
    content.removeAllViews();
    managementHeader.setVisibility(managingPresets ? View.VISIBLE : View.GONE);
    selectAllCheck.setChecked(
        TimetablePresetSelection.isAllSelected(selectablePresetIds, selectedPresetIds));
    selectAllCheck.setEnabled(!selectablePresetIds.isEmpty());
    selectionCount.setText(getString(R.string.settings_timetable_selection_count, selectedPresetIds.size()));
    errorText = new TextView(this);
    errorText.setTextColor(getColor(R.color.settings_muted));
    errorText.setTextSize(14);
    content.addView(errorText, fullParams(4));
    if (pendingListError != null) {
      errorText.setText(pendingListError);
      pendingListError = null;
    }
    for (int index = 0; index < presets.size(); index++) {
      addPresetCard(presets.get(index), periodCounts.get(index));
    }
    if (managingPresets) {
      Button delete = new Button(this);
      delete.setText(R.string.settings_timetable_delete_selected);
      delete.setTextColor(getColor(R.color.settings_accent));
      delete.setBackgroundResource(R.drawable.bg_settings_card);
      delete.setOnClickListener(view ->
          showDeleteSelectedConfirmation(new ArrayList<>(selectedPresetIds)));
      content.addView(delete, fullParams(8));
    }
  }

  private void addPresetCard(TimetablePresetEntity preset, int periodCount) {
    View card = getLayoutInflater().inflate(R.layout.item_timetable_preset, content, false);
    String displayName = preset.builtIn ? getString(R.string.settings_timetable_builtin_name) : preset.name;
    ((TextView) card.findViewById(R.id.timetable_preset_name)).setText(displayName);
    TextView summary = card.findViewById(R.id.timetable_preset_summary);
    String summaryText = getString(R.string.settings_timetable_weeks, preset.totalWeeks)
        + " · " + getString(R.string.settings_timetable_periods, periodCount);
    if (preset.builtIn) summaryText += " · " + getString(R.string.settings_timetable_builtin);
    else if (referencedPresetIds.contains(preset.id)) {
      summaryText += " · " + getString(R.string.settings_timetable_in_use);
    }
    summary.setText(summaryText);
    CheckBox check = card.findViewById(R.id.timetable_preset_check);
    ImageButton delete = card.findViewById(R.id.timetable_preset_delete);
    View arrow = card.findViewById(R.id.timetable_preset_arrow);
    boolean selectable = selectablePresetIds.contains(preset.id);
    check.setVisibility(managingPresets ? View.VISIBLE : View.GONE);
    check.setChecked(selectedPresetIds.contains(preset.id));
    check.setEnabled(selectable);
    delete.setVisibility(managingPresets || !selectable ? View.GONE : View.VISIBLE);
    arrow.setVisibility(managingPresets ? View.GONE : View.VISIBLE);
    check.setOnClickListener(view -> togglePresetSelection(preset.id));
    delete.setOnClickListener(view -> showDeletePresetConfirmation(preset.id, displayName));
    card.setContentDescription(displayName);
    card.setOnClickListener(view -> {
      if (managingPresets) {
        if (selectable) togglePresetSelection(preset.id);
      } else {
        IntentBuilder.openEditor(this, preset.id);
      }
    });
    content.addView(card);
  }

  private void togglePresetSelection(long id) {
    Set<Long> toggled = TimetablePresetSelection.toggleOne(
        selectablePresetIds, selectedPresetIds, id);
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
        .setPositiveButton(R.string.settings_timetable_delete_action,
            (dialog, which) -> executeDeletePreset(id))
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
        .setPositiveButton(R.string.settings_timetable_delete_action,
            (dialog, which) -> executeDeleteSelectedPresets(ids))
        .show();
  }

  private void executeDeletePreset(long id) {
    executor.execute(() -> {
      try {
        presetRepository.deletePreset(id);
        runOnUiThread(this::renderPresetList);
      } catch (RuntimeException error) {
        runOnUiThread(() -> {
          pendingListError = getString(R.string.settings_timetable_delete_protected);
          renderPresetList();
        });
      }
    });
  }

  private void executeDeleteSelectedPresets(List<Long> ids) {
    executor.execute(() -> {
      try {
        presetRepository.deletePresets(ids);
        runOnUiThread(() -> {
          selectedPresetIds.clear();
          managingPresets = false;
          renderPresetList();
        });
      } catch (RuntimeException error) {
        runOnUiThread(() -> {
          pendingListError = getString(R.string.settings_timetable_delete_protected);
          renderPresetList();
        });
      }
    });
  }

  private void createPreset() {
    executor.execute(() -> {
      try {
        TimetablePresetEntity preset = presetRepository.createPreset(
            nextPresetName(), 16, defaultPeriodDrafts());
        runOnUiThread(() -> IntentBuilder.openEditor(this, preset.id));
      } catch (RuntimeException error) {
        runOnUiThread(() -> showError(error.getMessage()));
      }
    });
  }

  private void loadEditor(long id) {
    title.setText(R.string.settings_timetable_edit);
    action.setVisibility(View.VISIBLE);
    action.setText(R.string.settings_timetable_save);
    action.setOnClickListener(view -> saveEditor());
    addFab.setVisibility(View.GONE);
    managementHeader.setVisibility(View.GONE);
    content.removeAllViews();
    executor.execute(() -> {
      try {
        TimetablePresetRepository.PresetSnapshot snapshot = presetRepository.loadPreset(id);
        runOnUiThread(() -> renderEditor(snapshot));
      } catch (RuntimeException error) {
        runOnUiThread(() -> { renderPresetList(); showError(error.getMessage()); });
      }
    });
  }

  private void renderEditor(TimetablePresetRepository.PresetSnapshot snapshot) {
    content.removeAllViews();
    editingBuiltIn = snapshot.preset.builtIn;
    content.addView(sectionHeading(R.string.settings_timetable_name), fullParams(8));
    nameInput = editorInput(
        editingBuiltIn ? getString(R.string.settings_timetable_builtin_name) : snapshot.preset.name,
        false);
    nameInput.setEnabled(!editingBuiltIn);
    content.addView(nameInput, fullParams(4));
    content.addView(sectionHeading(R.string.settings_timetable_total_weeks), fullParams(16));
    weeksInput = editorInput(String.valueOf(snapshot.preset.totalWeeks), true);
    content.addView(weeksInput, fullParams(4));
    TextView heading = sectionHeading(R.string.settings_timetable_periods_title);
    heading.setPadding(0, dp(20), 0, dp(8));
    content.addView(heading, fullParams(16));
    periodRows.clear();
    periodContainer = new LinearLayout(this);
    periodContainer.setOrientation(LinearLayout.VERTICAL);
    content.addView(periodContainer, fullParams(0));
    for (TimetablePresetPeriodEntity period : snapshot.periods) {
      addPeriodRow(period.number, period.number, period.startTime, period.endTime);
    }
    addEditorActions();
  }

  private TextView sectionHeading(int textRes) {
    TextView heading = new TextView(this);
    heading.setText(textRes);
    heading.setTextColor(getColor(R.color.settings_accent));
    heading.setTextSize(15);
    heading.setTypeface(null, android.graphics.Typeface.BOLD);
    return heading;
  }

  private EditText editorInput(String value, boolean numeric) {
    EditText input = new EditText(this);
    input.setText(value);
    input.setTextColor(getColor(R.color.settings_text));
    input.setTextSize(16);
    input.setSingleLine(true);
    input.setPadding(dp(12), 0, dp(12), 0);
    input.setBackgroundResource(R.drawable.bg_settings_input);
    if (numeric) input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    return input;
  }

  private void addPeriodRow(int number, int originalNumber, String start, String end) {
    View row = getLayoutInflater().inflate(R.layout.item_timetable_period_editor, periodContainer, false);
    ((TextView) row.findViewById(R.id.timetable_period_number)).setText(String.valueOf(number));
    EditText startInput = row.findViewById(R.id.timetable_period_start);
    EditText endInput = row.findViewById(R.id.timetable_period_end);
    startInput.setText(start); endInput.setText(end);
    configureTimeInput(startInput);
    configureTimeInput(endInput);
    PeriodRow state = new PeriodRow(number, originalNumber, startInput, endInput, row);
    row.findViewById(R.id.timetable_period_remove).setOnClickListener(view -> removePeriod(state));
    periodRows.add(state);
    periodContainer.addView(row);
  }

  private void configureTimeInput(EditText input) {
    input.setFocusable(false);
    input.setClickable(true);
    input.setCursorVisible(false);
    input.setInputType(android.text.InputType.TYPE_NULL);
    input.setOnClickListener(view -> showTimePicker((EditText) view));
  }

  private void showTimePicker(EditText target) {
    int[] time = parseClock(target.getText().toString());
    View pickerView = getLayoutInflater().inflate(R.layout.dialog_time_picker, null, false);
    TimePicker picker = pickerView.findViewById(R.id.timetable_time_picker);
    picker.setIs24HourView(true);
    picker.setHour(time[0]);
    picker.setMinute(time[1]);
    new AlertDialog.Builder(this)
        .setTitle(R.string.settings_timetable_select_time)
        .setView(pickerView)
        .setNegativeButton(R.string.settings_timetable_cancel, null)
        .setPositiveButton(R.string.settings_timetable_confirm,
            (dialog, which) -> target.setText(clock(picker.getHour() * 60 + picker.getMinute())))
        .show();
  }

  private static int[] parseClock(String value) {
    if (value != null && value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) {
      return new int[] {Integer.parseInt(value.substring(0, 2)), Integer.parseInt(value.substring(3, 5))};
    }
    return new int[] {8, 0};
  }

  private void removePeriod(PeriodRow period) {
    if (periodRows.size() <= 1) return;
    periodRows.remove(period);
    periodContainer.removeView(period.row);
    for (int index = 0; index < periodRows.size(); index++) {
      PeriodRow row = periodRows.get(index);
      row.number = index + 1;
      ((TextView) row.row.findViewById(R.id.timetable_period_number)).setText(String.valueOf(row.number));
    }
  }

  private void addEditorActions() {
    Button add = actionButton(R.string.settings_timetable_add_period, false);
    add.setBackgroundResource(android.R.color.transparent);
    add.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    add.setOnClickListener(view -> {
      int n = periodRows.size() + 1;
      int start = 8 * 60 + (n - 1) * 50;
      addPeriodRow(n, 0, clock(start), clock(start + 45));
    });
    content.addView(add, fullParams(12));
    errorText = new TextView(this);
    errorText.setTextColor(getColor(R.color.settings_muted));
    errorText.setTextSize(14);
    content.addView(errorText, fullParams(8));
  }

  private Button actionButton(int textRes, boolean primary) {
    Button button = new Button(this);
    button.setText(textRes);
    button.setAllCaps(false);
    button.setMinHeight(dp(48));
    button.setTextSize(15);
    button.setTextColor(getColor(primary ? R.color.settings_card : R.color.settings_accent));
    button.setBackgroundResource(primary ? R.drawable.bg_settings_fab : R.drawable.bg_settings_card);
    return button;
  }

  private void saveEditor() {
    List<TimetablePresetRepository.PeriodDraft> drafts = new ArrayList<>();
    for (PeriodRow row : periodRows) drafts.add(new TimetablePresetRepository.PeriodDraft(
        row.number, row.originalNumber, row.start.getText().toString().trim(), row.end.getText().toString().trim()));
    try {
      int weeks = Integer.parseInt(weeksInput.getText().toString().trim());
      String name = editingBuiltIn ? "默认" : nameInput.getText().toString();
      executor.execute(() -> {
        try { presetRepository.updatePreset(presetId, name, weeks, drafts); runOnUiThread(this::finish); }
        catch (RuntimeException error) { runOnUiThread(() -> showError(getString(R.string.settings_timetable_invalid))); }
      });
    } catch (NumberFormatException error) { showError(getString(R.string.settings_timetable_invalid)); }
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

  static List<TimetablePresetRepository.PeriodDraft> defaultPeriodDrafts() {
    List<TimetablePresetRepository.PeriodDraft> periods = new ArrayList<>();
    for (int number = 1; number <= 12; number++) {
      int start = 8 * 60 + (number - 1) * 50;
      periods.add(new TimetablePresetRepository.PeriodDraft(number, clock(start), clock(start + 45)));
    }
    return periods;
  }

  private void addLanguageSelector(LinearLayout target) {
    RadioGroup group = new RadioGroup(this);
    group.setPadding(0, dp(8), 0, 0);
    RadioButton system = radioButton(R.string.settings_language_system);
    RadioButton chinese = radioButton(R.string.settings_language_zh);
    RadioButton english = radioButton(R.string.settings_language_en);
    system.setId(View.generateViewId()); chinese.setId(View.generateViewId()); english.setId(View.generateViewId());
    group.addView(system); group.addView(chinese); group.addView(english);
    group.setOnCheckedChangeListener((radioGroup, checkedId) -> {
      String mode = checkedId == chinese.getId() ? SchedulePreferences.LOCALE_ZH_CN : checkedId == english.getId() ? SchedulePreferences.LOCALE_EN : SchedulePreferences.LOCALE_SYSTEM;
      preferencesStore.writeLocaleModeAndWait(mode);
      AppCompatDelegate.setApplicationLocales(SchedulePreferences.LOCALE_ZH_CN.equals(mode) ? LocaleListCompat.forLanguageTags("zh-CN") : SchedulePreferences.LOCALE_EN.equals(mode) ? LocaleListCompat.forLanguageTags("en") : LocaleListCompat.getEmptyLocaleList());
    });
    target.addView(group);
    String mode = currentLocaleMode();
    if (SchedulePreferences.LOCALE_ZH_CN.equals(mode)) chinese.setChecked(true); else if (SchedulePreferences.LOCALE_EN.equals(mode)) english.setChecked(true); else system.setChecked(true);
  }

  private RadioButton radioButton(int textRes) {
    RadioButton button = new RadioButton(this);
    button.setText(textRes); button.setTextColor(getColor(R.color.settings_text)); button.setTextSize(16); button.setGravity(Gravity.CENTER_VERTICAL); button.setMinHeight(dp(56)); button.setPadding(dp(16), 0, dp(16), 0); button.setBackgroundResource(R.drawable.bg_settings_card);
    RadioGroup.LayoutParams params = new RadioGroup.LayoutParams(-1, dp(56)); params.setMargins(0, 0, 0, dp(8)); button.setLayoutParams(params); return button;
  }

  private String currentLocaleMode() {
    LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
    if (locales.isEmpty()) return SchedulePreferences.LOCALE_SYSTEM;
    return locales.get(0).toLanguageTag().startsWith("zh") ? SchedulePreferences.LOCALE_ZH_CN : SchedulePreferences.LOCALE_EN;
  }

  private void addUnavailable(LinearLayout target) { addRow(target, R.string.settings_detail_unavailable, R.string.settings_detail_unavailable); }
  private void addRow(LinearLayout target, int titleRes, int summaryRes) {
    LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setOrientation(LinearLayout.VERTICAL); row.setMinimumHeight(dp(64)); row.setPadding(dp(16), dp(12), dp(16), dp(12)); row.setBackgroundResource(R.drawable.bg_settings_card); row.setLayoutParams(fullParams(8));
    TextView heading = new TextView(this); heading.setText(titleRes); heading.setTextColor(getColor(R.color.settings_text)); heading.setTextSize(16); row.addView(heading);
    TextView summary = new TextView(this); summary.setText(summaryRes); summary.setTextColor(getColor(R.color.settings_muted)); summary.setTextSize(13); row.addView(summary); target.addView(row);
  }

  private void showError(String message) {
    if (errorText != null) {
      errorText.setText(message == null || message.trim().isEmpty()
          ? getString(R.string.settings_timetable_invalid) : message);
    }
  }
  private LinearLayout.LayoutParams fullParams(int topMargin) { LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.setMargins(0, dp(topMargin), 0, 0); return params; }
  private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
  private static String clock(int minutes) { return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60); }

  @Override protected void onDestroy() { executor.shutdownNow(); if (preferencesStore != null) preferencesStore.close(); super.onDestroy(); }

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
  private static final class IntentBuilder { static void openEditor(SettingsDetailActivity activity, long id) { android.content.Intent intent = new android.content.Intent(activity, SettingsDetailActivity.class); intent.putExtra(SettingsActivity.EXTRA_SECTION, SettingsActivity.SECTION_TIMETABLE); intent.putExtra(EXTRA_PRESET_ID, id); activity.startActivity(intent); } }
}
