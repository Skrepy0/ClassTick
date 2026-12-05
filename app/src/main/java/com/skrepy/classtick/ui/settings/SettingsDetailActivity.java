package com.skrepy.classtick.ui.settings;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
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
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SettingsDetailActivity extends AppCompatActivity {
  static final String EXTRA_PRESET_ID = "timetable_preset_id";
  private SchedulePreferencesStore preferencesStore;
  private TimetablePresetRepository presetRepository;
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private LinearLayout content;
  private TextView title;
  private long presetId;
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
    content = findViewById(R.id.settings_detail_content);
    preferencesStore = new SchedulePreferencesStore(this);
    presetRepository = new TimetablePresetRepository(ScheduleDatabase.getInstance(this).scheduleDao());
    findViewById(R.id.settings_detail_back).setOnClickListener(view -> finish());
    String section = getIntent().getStringExtra(SettingsActivity.EXTRA_SECTION);
    if (SettingsActivity.SECTION_TIMETABLE.equals(section)) {
      presetId = getIntent().getLongExtra(EXTRA_PRESET_ID, 0L);
      if (presetId == 0L) renderPresetList(); else loadEditor(presetId);
    } else {
      renderSection(section == null ? SettingsActivity.SECTION_ABOUT : section);
    }
  }

  private void renderSection(String section) {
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
    content.removeAllViews();
    Button add = new Button(this);
    add.setText(R.string.settings_timetable_add);
    add.setTextColor(getColor(R.color.settings_text));
    add.setOnClickListener(view -> createPreset());
    content.addView(add, fullParams(0));
    executor.execute(() -> {
      List<TimetablePresetEntity> presets = presetRepository.listPresets();
      runOnUiThread(() -> {
        for (TimetablePresetEntity preset : presets) addPresetCard(preset);
      });
    });
  }

  private void addPresetCard(TimetablePresetEntity preset) {
    View card = getLayoutInflater().inflate(R.layout.item_timetable_preset, content, false);
    ((TextView) card.findViewById(R.id.timetable_preset_name)).setText(preset.name);
    TextView summary = card.findViewById(R.id.timetable_preset_summary);
    String summaryText = getString(R.string.settings_timetable_weeks, preset.totalWeeks);
    if (preset.builtIn) {
      summaryText += " · " + getString(R.string.settings_timetable_builtin);
    }
    summary.setText(summaryText);
    card.setContentDescription(preset.name);
    card.setOnClickListener(view -> {
      IntentBuilder.openEditor(this, preset.id);
    });
    content.addView(card);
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
    title.setText(R.string.settings_timetable_management);
    content.removeAllViews();
    executor.execute(() -> {
      try {
        TimetablePresetRepository.PresetSnapshot snapshot = presetRepository.loadPreset(id);
        runOnUiThread(() -> renderEditor(snapshot));
      } catch (RuntimeException error) {
        runOnUiThread(() -> { showError(error.getMessage()); renderPresetList(); });
      }
    });
  }

  private void renderEditor(TimetablePresetRepository.PresetSnapshot snapshot) {
    content.removeAllViews();
    nameInput = new EditText(this);
    nameInput.setHint(R.string.settings_timetable_name);
    nameInput.setText(snapshot.preset.name);
    nameInput.setTextColor(getColor(R.color.settings_text));
    content.addView(nameInput, fullParams(8));
    weeksInput = new EditText(this);
    weeksInput.setHint(R.string.settings_timetable_total_weeks);
    weeksInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    weeksInput.setText(String.valueOf(snapshot.preset.totalWeeks));
    weeksInput.setTextColor(getColor(R.color.settings_text));
    content.addView(weeksInput, fullParams(8));
    TextView heading = new TextView(this);
    heading.setText(R.string.settings_timetable_periods_title);
    heading.setTextColor(getColor(R.color.settings_accent));
    heading.setTextSize(18);
    heading.setPadding(0, dp(16), 0, dp(8));
    content.addView(heading);
    periodContainer = new LinearLayout(this);
    periodContainer.setOrientation(LinearLayout.VERTICAL);
    content.addView(periodContainer, fullParams(0));
    for (TimetablePresetPeriodEntity period : snapshot.periods) addPeriodRow(period.number, period.startTime, period.endTime);
    addEditorActions();
  }

  private void addPeriodRow(int number, String start, String end) {
    View row = getLayoutInflater().inflate(R.layout.item_timetable_period_editor, periodContainer, false);
    ((TextView) row.findViewById(R.id.timetable_period_number)).setText(String.valueOf(number));
    EditText startInput = row.findViewById(R.id.timetable_period_start);
    EditText endInput = row.findViewById(R.id.timetable_period_end);
    startInput.setText(start); endInput.setText(end);
    PeriodRow state = new PeriodRow(number, startInput, endInput, row);
    row.findViewById(R.id.timetable_period_remove).setOnClickListener(view -> removeLastPeriod());
    periodRows.add(state);
    periodContainer.addView(row);
  }

  private void removeLastPeriod() {
    if (periodRows.size() <= 1) return;
    PeriodRow last = periodRows.remove(periodRows.size() - 1);
    periodContainer.removeView(last.row);
  }

  private void addEditorActions() {
    Button add = new Button(this);
    add.setText(R.string.settings_timetable_add_period);
    add.setOnClickListener(view -> {
      int n = periodRows.size() + 1;
      int start = 8 * 60 + (n - 1) * 50;
      addPeriodRow(n, clock(start), clock(start + 45));
    });
    content.addView(add, fullParams(0));
    Button save = new Button(this);
    save.setText(R.string.settings_timetable_save);
    save.setOnClickListener(view -> saveEditor());
    content.addView(save, fullParams(8));
    errorText = new TextView(this);
    errorText.setTextColor(getColor(R.color.settings_muted));
    content.addView(errorText, fullParams(0));
  }

  private void saveEditor() {
    List<TimetablePresetRepository.PeriodDraft> drafts = new ArrayList<>();
    for (PeriodRow row : periodRows) drafts.add(new TimetablePresetRepository.PeriodDraft(
        row.number, row.start.getText().toString().trim(), row.end.getText().toString().trim()));
    try {
      int weeks = Integer.parseInt(weeksInput.getText().toString().trim());
      String name = nameInput.getText().toString();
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

  private void showError(String message) { if (errorText != null) errorText.setText(message == null ? getString(R.string.settings_timetable_invalid) : getString(R.string.settings_timetable_invalid)); }
  private LinearLayout.LayoutParams fullParams(int topMargin) { LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.setMargins(0, dp(topMargin), 0, 0); return params; }
  private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
  private static String clock(int minutes) { return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60); }

  @Override protected void onDestroy() { executor.shutdownNow(); if (preferencesStore != null) preferencesStore.close(); super.onDestroy(); }

  private static final class PeriodRow { final int number; final EditText start; final EditText end; final View row; PeriodRow(int number, EditText start, EditText end, View row) { this.number = number; this.start = start; this.end = end; this.row = row; } }
  private static final class IntentBuilder { static void openEditor(SettingsDetailActivity activity, long id) { android.content.Intent intent = new android.content.Intent(activity, SettingsDetailActivity.class); intent.putExtra(SettingsActivity.EXTRA_SECTION, SettingsActivity.SECTION_TIMETABLE); intent.putExtra(EXTRA_PRESET_ID, id); activity.startActivity(intent); } }
}
