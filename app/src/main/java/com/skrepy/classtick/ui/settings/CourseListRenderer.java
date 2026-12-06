package com.skrepy.classtick.ui.settings;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.skrepy.classtick.R;
import java.util.List;

/** Renders course rows and reports row intents without owning course data or persistence. */
final class CourseListRenderer {
  void render(ViewGroup container, List<CourseRowModel> rows, CourseListCallbacks callbacks) {
    render(
        container,
        rows,
        false,
        container.getResources().getColor(R.color.settings_accent),
        callbacks);
  }

  void render(
      ViewGroup container,
      List<CourseRowModel> rows,
      boolean managing,
      int accentColor,
      CourseListCallbacks callbacks) {
    container.removeAllViews();
    if (rows == null) return;
    CourseListCallbacks listener = callbacks == null ? new CourseListCallbacks() {} : callbacks;
    for (CourseRowModel row : rows) {
      container.addView(
          rowView(container.getContext(), row, managing, accentColor, listener),
          spaced(container.getContext()));
    }
  }

  private View rowView(
      Context context,
      CourseRowModel row,
      boolean managing,
      int accentColor,
      CourseListCallbacks callbacks) {
    LinearLayout card = new LinearLayout(context);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
    card.setBackgroundResource(R.drawable.bg_settings_card);

    LinearLayout heading = new LinearLayout(context);
    heading.setGravity(Gravity.CENTER_VERTICAL);
    CheckBox select = new CheckBox(context);
    select.setButtonTintList(ColorStateList.valueOf(accentColor));
    select.setBackgroundColor(Color.TRANSPARENT);
    select.setPadding(0, 0, 0, 0);
    select.setVisibility(managing ? View.VISIBLE : View.GONE);
    select.setChecked(row.selected);
    select.setEnabled(row.selectable);
    heading.addView(select, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 44)));

    ImageView courseIcon = new ImageView(context);
    courseIcon.setImageResource(R.drawable.ic_school);
    courseIcon.setColorFilter(Color.BLACK);
    courseIcon.setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8));
    courseIcon.setBackgroundResource(R.drawable.bg_settings_icon_blue);
    heading.addView(courseIcon, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)));

    View swatch = new View(context);
    swatch.setBackground(colorDrawable(context, row.color, accentColor));
    LinearLayout.LayoutParams swatchParams =
        new LinearLayout.LayoutParams(dp(context, 12), dp(context, 12));
    swatchParams.setMargins(dp(context, 8), 0, dp(context, 8), 0);
    heading.addView(swatch, swatchParams);

    TextView name = text(context, row.name, 17, R.color.settings_text);
    name.setTypeface(null, android.graphics.Typeface.BOLD);
    name.setSingleLine(true);
    name.setEllipsize(TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1);
    nameParams.setMargins(dp(context, 10), 0, 0, 0);
    heading.addView(name, nameParams);
    card.addView(heading);

    if (row.meetingSummary != null && !row.meetingSummary.isEmpty()) {
      TextView detail = text(context, row.meetingSummary, 13, R.color.settings_muted);
      card.addView(detail, spaced(context, 4));
    }

    LinearLayout controls = new LinearLayout(context);
    controls.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    heading.addView(controls, new LinearLayout.LayoutParams(-2, -2));
    ImageButton edit =
        iconButton(context, R.drawable.ic_edit, R.string.settings_course_edit_action);
    edit.setVisibility(managing ? View.GONE : View.VISIBLE);
    controls.addView(edit, new LinearLayout.LayoutParams(dp(context, 44), dp(context, 44)));
    edit.setOnClickListener(view -> callbacks.onCourseOpened(row));
    ImageButton delete =
        iconButton(context, R.drawable.ic_delete, R.string.settings_course_delete_action);
    delete.setVisibility(managing ? View.GONE : View.VISIBLE);
    controls.addView(delete, new LinearLayout.LayoutParams(dp(context, 44), dp(context, 44)));
    delete.setOnClickListener(view -> callbacks.onCourseDeleted(row));

    select.setOnClickListener(view -> callbacks.onCourseSelected(row));
    card.setOnClickListener(
        view -> {
          if (managing) callbacks.onCourseSelected(row);
          else callbacks.onCourseOpened(row);
        });
    return card;
  }

  private ImageButton iconButton(Context context, int iconRes, int descriptionRes) {
    ImageButton button = new ImageButton(context);
    button.setImageResource(iconRes);
    button.setContentDescription(context.getString(descriptionRes));
    button.setBackgroundColor(Color.TRANSPARENT);
    button.setPadding(dp(context, 10), dp(context, 10), dp(context, 10), dp(context, 10));
    return button;
  }

  private TextView text(Context context, String value, int size, int colorRes) {
    TextView text = new TextView(context);
    text.setText(value);
    text.setTextSize(size);
    text.setTextColor(context.getResources().getColor(colorRes));
    return text;
  }

  private GradientDrawable colorDrawable(Context context, String value, int fallbackColor) {
    GradientDrawable drawable = new GradientDrawable();
    try {
      drawable.setColor(Color.parseColor(value));
    } catch (IllegalArgumentException | NullPointerException error) {
      drawable.setColor(fallbackColor);
    }
    drawable.setShape(GradientDrawable.OVAL);
    drawable.setStroke(dp(context, 1), context.getResources().getColor(R.color.settings_muted));
    return drawable;
  }

  private LinearLayout.LayoutParams spaced(Context context) {
    return spaced(context, 8);
  }

  private LinearLayout.LayoutParams spaced(Context context, int top) {
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
    params.topMargin = dp(context, top);
    return params;
  }

  private int dp(Context context, int value) {
    return Math.round(value * context.getResources().getDisplayMetrics().density);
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
  final boolean selected;
  final boolean selectable;

  CourseRowModel(long id, String name, String color, String meetingSummary, boolean active) {
    this(id, name, color, meetingSummary, active, active, true);
  }

  CourseRowModel(
      long id,
      String name,
      String color,
      String meetingSummary,
      boolean active,
      boolean selected,
      boolean selectable) {
    this.id = id;
    this.name = name == null ? "" : name;
    this.color = color;
    this.meetingSummary = meetingSummary;
    this.active = active;
    this.selected = selected;
    this.selectable = selectable;
  }

  CourseRowModel(long id, String name, boolean active) {
    this(id, name, null, null, active);
  }
}
