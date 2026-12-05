package com.skrepy.classtick.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.skrepy.classtick.R;
import com.skrepy.classtick.data.preferences.SchedulePreferences;

public final class SettingsActivity extends AppCompatActivity {
  static final String EXTRA_SECTION = "settings_section";
  static final String SECTION_LANGUAGE = "language";
  static final String SECTION_INTERFACE = "interface";
  static final String SECTION_APPEARANCE = SECTION_LANGUAGE;
  static final String SECTION_TIMETABLE = "timetable";
  static final String SECTION_STRUCTURE = "structure";
  static final String SECTION_DATA = "data";
  static final String SECTION_ABOUT = "about";

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    setContentView(R.layout.activity_settings);
    View root = findViewById(R.id.settings_root);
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
    ((android.widget.TextView) findViewById(R.id.settings_language_summary))
        .setText(localeSummaryResource(currentLocaleMode()));
    findViewById(R.id.settings_back).setOnClickListener(view -> finish());
    bindRow(R.id.settings_language_row, SECTION_LANGUAGE);
    bindRow(R.id.settings_interface_row, SECTION_INTERFACE);
    bindRow(R.id.settings_timetable_row, SECTION_TIMETABLE);
    bindRow(R.id.settings_structure_row, SECTION_STRUCTURE);
    bindRow(R.id.settings_data_row, SECTION_DATA);
    bindRow(R.id.settings_about_row, SECTION_ABOUT);
  }

  @Override
  protected void onResume() {
    super.onResume();
    android.widget.TextView summary = findViewById(R.id.settings_language_summary);
    if (summary != null) {
      summary.setText(localeSummaryResource(currentLocaleMode()));
    }
  }

  static int localeSummaryResource(String mode) {
    if (SchedulePreferences.LOCALE_ZH_CN.equals(mode)) {
      return R.string.settings_language_zh;
    }
    if (SchedulePreferences.LOCALE_EN.equals(mode)) {
      return R.string.settings_language_en;
    }
    return R.string.settings_language_system;
  }

  private String currentLocaleMode() {
    LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
    if (locales.isEmpty()) {
      return SchedulePreferences.LOCALE_SYSTEM;
    }
    return locales.get(0).toLanguageTag().startsWith("zh")
        ? SchedulePreferences.LOCALE_ZH_CN
        : SchedulePreferences.LOCALE_EN;
  }

  private void bindRow(int rowId, String section) {
    View row = findViewById(rowId);
    row.setOnClickListener(
        view -> {
          Intent intent = new Intent(this, SettingsDetailActivity.class);
          intent.putExtra(EXTRA_SECTION, section);
          startActivity(intent);
        });
  }
}
