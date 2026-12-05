package com.skrepy.classtick.ui.settings;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import com.skrepy.classtick.R;
import com.skrepy.classtick.data.preferences.SchedulePreferences;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;

public final class SettingsDetailActivity extends AppCompatActivity {
  private SchedulePreferencesStore preferencesStore;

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
    ViewCompat.setOnApplyWindowInsetsListener(
        root,
        (view, insets) -> {
          Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
          view.setPadding(
              initialLeft,
              initialTop + systemBars.top,
              initialRight,
              initialBottom + systemBars.bottom);
          return insets;
        });
    ViewCompat.requestApplyInsets(root);
    preferencesStore = new SchedulePreferencesStore(this);
    findViewById(R.id.settings_detail_back).setOnClickListener(view -> finish());

    String section = getIntent().getStringExtra(SettingsActivity.EXTRA_SECTION);
    if (section == null) {
      section = SettingsActivity.SECTION_ABOUT;
    }
    renderSection(section);
  }

  private void renderSection(String section) {
    TextView title = findViewById(R.id.settings_detail_title);
    LinearLayout content = findViewById(R.id.settings_detail_content);
    content.removeAllViews();
    if (SettingsActivity.SECTION_LANGUAGE.equals(section)) {
      title.setText(R.string.settings_language);
      addLanguageSelector(content);
    } else if (SettingsActivity.SECTION_INTERFACE.equals(section)) {
      title.setText(R.string.settings_interface);
      addRow(content, R.string.settings_appearance_theme, R.string.settings_detail_unavailable);
      addRow(content, R.string.settings_appearance_density, R.string.settings_detail_unavailable);
    } else if (SettingsActivity.SECTION_TIMETABLE.equals(section)) {
      title.setText(R.string.settings_timetable_management);
      addRow(content, R.string.settings_manage_current, R.string.settings_timetable_summary);
      addUnavailable(content);
    } else if (SettingsActivity.SECTION_STRUCTURE.equals(section)) {
      title.setText(R.string.settings_structure);
      addRow(content, R.string.settings_structure_current, R.string.settings_structure_summary);
      addUnavailable(content);
    } else if (SettingsActivity.SECTION_DATA.equals(section)) {
      title.setText(R.string.settings_data_management);
      addRow(content, R.string.settings_data_export, R.string.settings_detail_unavailable);
      addRow(content, R.string.settings_data_import, R.string.settings_detail_unavailable);
      addRow(content, R.string.settings_data_recycle, R.string.settings_detail_unavailable);
    } else {
      title.setText(R.string.settings_about);
      addRow(content, R.string.settings_about_version, R.string.settings_about_summary);
      addUnavailable(content);
    }
  }

  private void addLanguageSelector(LinearLayout content) {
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
    group.setOnCheckedChangeListener(
        (radioGroup, checkedId) -> {
          String mode;
          if (checkedId == chinese.getId()) {
            mode = SchedulePreferences.LOCALE_ZH_CN;
          } else if (checkedId == english.getId()) {
            mode = SchedulePreferences.LOCALE_EN;
          } else {
            mode = SchedulePreferences.LOCALE_SYSTEM;
          }
          preferencesStore.writeLocaleModeAndWait(mode);
          if (SchedulePreferences.LOCALE_ZH_CN.equals(mode)) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("zh-CN"));
          } else if (SchedulePreferences.LOCALE_EN.equals(mode)) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"));
          } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList());
          }
        });
    content.addView(group);

    String currentMode = currentLocaleMode();
    if (SchedulePreferences.LOCALE_ZH_CN.equals(currentMode)) {
      chinese.setChecked(true);
    } else if (SchedulePreferences.LOCALE_EN.equals(currentMode)) {
      english.setChecked(true);
    } else {
      system.setChecked(true);
    }
  }

  private RadioButton radioButton(int textRes) {
    RadioButton button = new RadioButton(this);
    button.setText(textRes);
    button.setTextColor(getColor(R.color.settings_text));
    button.setTextSize(16);
    button.setGravity(Gravity.CENTER_VERTICAL);
    button.setMinHeight(dp(56));
    button.setPadding(dp(16), 0, dp(16), 0);
    button.setBackgroundResource(R.drawable.bg_settings_card);
    RadioGroup.LayoutParams params = new RadioGroup.LayoutParams(-1, dp(56));
    params.setMargins(0, 0, 0, dp(8));
    button.setLayoutParams(params);
    return button;
  }

  private String currentLocaleMode() {
    LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
    if (locales.isEmpty()) {
      return SchedulePreferences.LOCALE_SYSTEM;
    }
    String languageTag = locales.get(0).toLanguageTag();
    return languageTag.startsWith("zh")
        ? SchedulePreferences.LOCALE_ZH_CN
        : SchedulePreferences.LOCALE_EN;
  }

  @Override
  protected void onDestroy() {
    if (preferencesStore != null) {
      preferencesStore.close();
    }
    super.onDestroy();
  }

  private void addUnavailable(LinearLayout content) {
    TextView description = new TextView(this);
    description.setText(R.string.settings_detail_unavailable);
    description.setTextSize(14);
    description.setTextColor(getColor(R.color.settings_muted));
    description.setPadding(dp(12), dp(20), dp(12), dp(12));
    content.addView(description);
  }

  private void addRow(LinearLayout content, int titleRes, int summaryRes) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setMinimumHeight(dp(64));
    row.setPadding(dp(16), dp(12), dp(16), dp(12));
    row.setBackgroundResource(R.drawable.bg_settings_card);
    LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
    rowParams.setMargins(0, 0, 0, dp(8));
    row.setLayoutParams(rowParams);

    TextView title = new TextView(this);
    title.setText(titleRes);
    title.setTextColor(getColor(R.color.settings_text));
    title.setTextSize(16);
    row.addView(title, new LinearLayout.LayoutParams(-1, -2));

    TextView summary = new TextView(this);
    summary.setText(summaryRes);
    summary.setTextColor(getColor(R.color.settings_muted));
    summary.setTextSize(13);
    row.addView(summary, new LinearLayout.LayoutParams(-1, -2));
    content.addView(row);
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
