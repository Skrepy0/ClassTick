package com.skrepy.classtick.ui.settings;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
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
    setContentView(R.layout.activity_settings_detail);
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
    if (SettingsActivity.SECTION_APPEARANCE.equals(section)) {
      title.setText(R.string.settings_appearance);
      addLanguageSelector(content);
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
    TextView label = new TextView(this);
    label.setText(R.string.settings_language);
    label.setTextSize(16);
    label.setPadding(dp(12), dp(16), dp(12), dp(4));
    content.addView(label);

    RadioGroup group = new RadioGroup(this);
    group.setPadding(dp(12), 0, dp(12), dp(12));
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
          preferencesStore.writeLocaleMode(mode);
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
    button.setMinHeight(dp(48));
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
    description.setPadding(dp(12), dp(20), dp(12), dp(12));
    content.addView(description);
  }

  private void addRow(LinearLayout content, int titleRes, int summaryRes) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setMinimumHeight(dp(64));
    row.setPadding(dp(12), dp(8), dp(12), dp(8));

    TextView title = new TextView(this);
    title.setText(titleRes);
    title.setTextSize(16);
    row.addView(title, new LinearLayout.LayoutParams(-1, -2));

    TextView summary = new TextView(this);
    summary.setText(summaryRes);
    summary.setTextSize(13);
    row.addView(summary, new LinearLayout.LayoutParams(-1, -2));
    content.addView(row);
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
