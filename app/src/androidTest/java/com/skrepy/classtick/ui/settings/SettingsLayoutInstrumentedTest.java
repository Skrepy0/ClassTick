package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.skrepy.classtick.R;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SettingsLayoutInstrumentedTest {
  @Test
  public void settingsIndexContainsGroupedRows() {
    Context context = themedContext();
    View root = LayoutInflater.from(context).inflate(R.layout.activity_settings, null, false);

    assertNotNull(root.findViewById(R.id.settings_title));
    assertNotNull(root.findViewById(R.id.settings_back));
    assertNotNull(root.findViewById(R.id.settings_language_row));
    assertNotNull(root.findViewById(R.id.settings_timetable_row));
    assertNotNull(root.findViewById(R.id.settings_structure_row));
    assertNotNull(root.findViewById(R.id.settings_data_row));
    assertNotNull(root.findViewById(R.id.settings_about_row));
  }

  @Test
  public void settingsDetailContainsTitleAndBackControl() {
    Context context = themedContext();
    View root =
        LayoutInflater.from(context).inflate(R.layout.activity_settings_detail, null, false);

    assertNotNull(root.findViewById(R.id.settings_detail_title));
    assertNotNull(root.findViewById(R.id.settings_detail_back));
    assertNotNull(root.findViewById(R.id.settings_detail_content));
  }

  private static Context themedContext() {
    Context context = ApplicationProvider.getApplicationContext();
    return new ContextThemeWrapper(context, R.style.Theme_ClassTick);
  }
}
