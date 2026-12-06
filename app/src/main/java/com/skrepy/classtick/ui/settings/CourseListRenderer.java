package com.skrepy.classtick.ui.settings;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/** Renders course rows and reports row intents without owning course data or persistence. */
final class CourseListRenderer {
  void render(ViewGroup container, List<CourseRowModel> rows, CourseListCallbacks callbacks) {
    container.removeAllViews();
    if (rows == null) return;
    CourseListCallbacks listener = callbacks == null ? new CourseListCallbacks() {} : callbacks;
    for (CourseRowModel row : rows) {
      container.addView(rowView(container.getContext(), row, listener));
    }
  }

  private View rowView(Context context, CourseRowModel row, CourseListCallbacks callbacks) {
    LinearLayout item = new LinearLayout(context);
    item.setGravity(Gravity.CENTER_VERTICAL);
    item.setPadding(20, 12, 12, 12);
    item.setOrientation(LinearLayout.HORIZONTAL);

    TextView title = new TextView(context);
    title.setText(row.name);
    title.setTextColor(Color.DKGRAY);
    title.setTextSize(16);
    title.setContentDescription(row.name);
    item.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

    if (row.meetingSummary != null && !row.meetingSummary.isEmpty()) {
      TextView summary = new TextView(context);
      summary.setText(row.meetingSummary);
      summary.setTextSize(12);
      item.addView(
          summary,
          new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    CheckBox active = new CheckBox(context);
    active.setChecked(row.active);
    active.setContentDescription(row.name + " active");
    active.setOnCheckedChangeListener(
        (button, checked) -> callbacks.onActiveStateChanged(row, checked));
    item.addView(
        active,
        new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    TextView delete = new TextView(context);
    delete.setText("×");
    delete.setTextSize(22);
    delete.setContentDescription(row.name + " delete");
    delete.setPadding(16, 0, 8, 0);
    delete.setOnClickListener(view -> callbacks.onCourseDeleted(row));
    item.addView(
        delete,
        new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    item.setOnClickListener(view -> callbacks.onCourseOpened(row));
    item.setOnLongClickListener(
        view -> {
          callbacks.onCourseSelected(row);
          return true;
        });
    return item;
  }
}

interface CourseListCallbacks {
  default void onCourseOpened(CourseRowModel row) {}

  default void onCourseSelected(CourseRowModel row) {}

  default void onCourseDeleted(CourseRowModel row) {}

  default void onActiveStateChanged(CourseRowModel row, boolean active) {}
}

final class CourseRowModel {
  final long id;
  final String name;
  final String color;
  final String meetingSummary;
  final boolean active;

  CourseRowModel(long id, String name, String color, String meetingSummary, boolean active) {
    this.id = id;
    this.name = name == null ? "" : name;
    this.color = color;
    this.meetingSummary = meetingSummary;
    this.active = active;
  }

  CourseRowModel(long id, String name, boolean active) {
    this(id, name, null, null, active);
  }
}
