package com.skrepy.classtick.ui.home;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.skrepy.classtick.R;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TimetableHomeLayoutInstrumentedTest {
  @Test
  public void homeLayoutContainsStableScheduleControlsAndStates() {
    Context context = ApplicationProvider.getApplicationContext();
    Context themedContext = new ContextThemeWrapper(context, R.style.Theme_ClassTick);
    View root = LayoutInflater.from(themedContext).inflate(R.layout.activity_main, null, false);

    assertNotNull(root.findViewById(R.id.home_timetable_name));
    assertNotNull(root.findViewById(R.id.home_week_label));
    assertNotNull(root.findViewById(R.id.home_week_range));
    assertNotNull(root.findViewById(R.id.home_previous_week));
    assertNotNull(root.findViewById(R.id.home_next_week));
    assertNotNull(root.findViewById(R.id.home_show_all_courses));
    assertNotNull(root.findViewById(R.id.home_days_container));
    assertNotNull(root.findViewById(R.id.home_empty_state));
    assertNotNull(root.findViewById(R.id.home_create_timetable));
    assertNotNull(root.findViewById(R.id.home_error_state));
    assertFalse(containsText(root, "Hello World!"));
  }

  private static boolean containsText(View view, String expected) {
    if (view instanceof TextView && expected.contentEquals(((TextView) view).getText())) {
      return true;
    }
    if (view instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) view;
      for (int index = 0; index < group.getChildCount(); index++) {
        if (containsText(group.getChildAt(index), expected)) {
          return true;
        }
      }
    }
    return false;
  }
}
