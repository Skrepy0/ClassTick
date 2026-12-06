package com.skrepy.classtick.ui.settings;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.skrepy.classtick.R;
import com.skrepy.classtick.data.preferences.SchedulePreferences;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;

public final class SettingsActivity extends AppCompatActivity {
  static final String EXTRA_SECTION = "settings_section";
  static final String SECTION_LANGUAGE = "language";
  static final String SECTION_INTERFACE = "interface";
  static final String SECTION_APPEARANCE = SECTION_LANGUAGE;
  static final String SECTION_TIMETABLE = "timetable";
  static final String SECTION_TIMETABLE_MANAGEMENT = "timetable_management";
  static final String SECTION_STRUCTURE = "structure";
  static final String SECTION_DATA = "data";
  static final String SECTION_ABOUT = "about";
  private SchedulePreferencesStore preferencesStore;
  private int themeColor;
  private View settingsRoot;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    setContentView(R.layout.activity_settings);
    View root = findViewById(R.id.settings_root);
    settingsRoot = root;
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
    bindRow(R.id.settings_course_timetable_row, SECTION_TIMETABLE_MANAGEMENT);
    bindRow(R.id.settings_data_row, SECTION_DATA);
    bindRow(R.id.settings_about_row, SECTION_ABOUT);
    preferencesStore = new SchedulePreferencesStore(this);
    loadThemeColor();
  }

  @Override
  protected void onResume() {
    super.onResume();
    android.widget.TextView summary = findViewById(R.id.settings_language_summary);
    if (summary != null) {
      summary.setText(localeSummaryResource(currentLocaleMode()));
    }
    loadThemeColor();
  }

  private void loadThemeColor() {
    if (preferencesStore == null) return;
    preferencesStore.readInterfaceSettings(
        new SchedulePreferencesStore.InterfaceSettingsCallback() {
          @Override
          public void onLoaded(SchedulePreferencesStore.InterfaceSettings settings) {
            runOnUiThread(
                () -> {
                  themeColor =
                      parseThemeColor(
                          settings.themeColor == null ? "#806500" : settings.themeColor);
                  applyThemeColor();
                });
          }

          @Override
          public void onError(Throwable error) {}
        });
  }

  private int parseThemeColor(String value) {
    try {
      return Color.parseColor(value);
    } catch (IllegalArgumentException error) {
      return getColor(R.color.settings_accent);
    }
  }

  private void applyThemeColor() {
    int color = themeColor == 0 ? getColor(R.color.settings_accent) : themeColor;
    int background = ColorUtils.blendARGB(getColor(R.color.settings_background), color, 0.08f);
    if (settingsRoot != null) {
      settingsRoot.setBackgroundColor(background);
    }
    getWindow().setStatusBarColor(background);
    getWindow().setNavigationBarColor(background);
    int[] labels = {
      R.id.settings_group_general_label,
      R.id.settings_group_timetable_label,
      R.id.settings_group_data_label,
      R.id.settings_group_about_label
    };
    for (int id : labels) {
      View view = findViewById(id);
      if (view instanceof android.widget.TextView) {
        ((android.widget.TextView) view).setTextColor(color);
      }
    }
    int[] cards = {
      R.id.settings_language_row,
      R.id.settings_interface_row,
      R.id.settings_course_timetable_row,
      R.id.settings_timetable_row,
      R.id.settings_data_row,
      R.id.settings_about_row
    };
    int surface = ColorUtils.blendARGB(getColor(R.color.settings_card), color, 0.10f);
    for (int id : cards) {
      View view = findViewById(id);
      if (view != null) view.setBackground(createRoundedColorBackground(surface, dp(28)));
    }
    applyThemeToViewTree(settingsRoot, color);
  }

  private GradientDrawable createRoundedColorBackground(int color, int radiusDp) {
    GradientDrawable background = new GradientDrawable();
    background.setColor(color);
    background.setCornerRadius(radiusDp);
    return background;
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private void applyThemeToViewTree(View view, int color) {
    if (view == null) return;
    if (view instanceof android.widget.ImageView) {
      ((android.widget.ImageView) view).setColorFilter(color);
    } else if (view instanceof android.widget.TextView
        && view.getId() != R.id.settings_title
        && view.getId() != R.id.settings_language_summary) {
      android.widget.TextView text = (android.widget.TextView) view;
      if ("›".contentEquals(text.getText())) {
        text.setTextColor(color);
      }
    }
    if (view instanceof android.view.ViewGroup) {
      android.view.ViewGroup group = (android.view.ViewGroup) view;
      for (int index = 0; index < group.getChildCount(); index++) {
        applyThemeToViewTree(group.getChildAt(index), color);
      }
    }
  }

  @Override
  protected void onDestroy() {
    if (preferencesStore != null) {
      preferencesStore.close();
    }
    super.onDestroy();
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
