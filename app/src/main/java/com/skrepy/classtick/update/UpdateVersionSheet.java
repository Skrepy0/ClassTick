package com.skrepy.classtick.update;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.NestedScrollView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.skrepy.classtick.R;

/** Version details and all update feedback share the same settings-style sheet. */
final class UpdateVersionSheet {
  interface Toggle {
    void set(boolean enabled);
  }

  private final BottomSheetDialog dialog;
  private final TextView status;
  private final TextView notes;
  private final ProgressBar progress;
  private final MaterialButton primary;
  private final ReleaseNotesRenderer notesRenderer;
  private String renderedNotes;

  UpdateVersionSheet(
      AppCompatActivity activity,
      String version,
      int accent,
      boolean automatic,
      Toggle toggle,
      Runnable action,
      Runnable dismissed) {
    int surface = ColorUtils.blendARGB(activity.getColor(R.color.settings_card), accent, 0.10f);
    int input = ColorUtils.blendARGB(activity.getColor(R.color.settings_background), accent, 0.10f);
    int text = ColorUtils.blendARGB(activity.getColor(R.color.settings_text), accent, 0.16f);
    int muted = ColorUtils.blendARGB(activity.getColor(R.color.settings_muted), accent, 0.24f);
    float density = activity.getResources().getDisplayMetrics().density;
    int spacing = Math.round(20 * density);
    dialog = new BottomSheetDialog(activity);
    notesRenderer = new ReleaseNotesRenderer(activity, accent);
    NestedScrollView scroll =
        new NestedScrollView(activity) {
          @Override
          protected void onMeasure(int widthSpec, int heightSpec) {
            int cap = Math.round(getResources().getDisplayMetrics().heightPixels * 0.82f);
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
          }
        };
    LinearLayout body = new LinearLayout(activity);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(spacing, Math.round(12 * density), spacing, spacing);
    GradientDrawable background = rounded(surface, 28 * density);
    background.setCornerRadii(
        new float[] {28 * density, 28 * density, 28 * density, 28 * density, 0, 0, 0, 0});
    body.setBackground(background);
    View handle = new View(activity);
    handle.setBackground(rounded(ColorUtils.setAlphaComponent(accent, 72), 6 * density));
    LinearLayout.LayoutParams handleParams =
        new LinearLayout.LayoutParams(Math.round(64 * density), Math.round(6 * density));
    handleParams.gravity = Gravity.CENTER_HORIZONTAL;
    handleParams.bottomMargin = Math.round(16 * density);
    body.addView(handle, handleParams);
    LinearLayout header = new LinearLayout(activity);
    header.setGravity(Gravity.CENTER_VERTICAL);
    TextView title = label(activity, activity.getString(R.string.update_version_details), text, 22);
    title.setTypeface(null, Typeface.BOLD);
    header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    ImageButton close = new ImageButton(activity);
    close.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
    close.setImageTintList(ColorStateList.valueOf(text));
    close.setBackground(rounded(input, 24 * density));
    close.setPadding(
        Math.round(12 * density),
        Math.round(12 * density),
        Math.round(12 * density),
        Math.round(12 * density));
    close.setContentDescription(activity.getString(android.R.string.cancel));
    close.setOnClickListener(v -> dialog.dismiss());
    header.addView(
        close, new LinearLayout.LayoutParams(Math.round(48 * density), Math.round(48 * density)));
    body.addView(header);
    TextView installed =
        label(activity, activity.getString(R.string.settings_about_version, version), muted, 14);
    installed.setPadding(0, Math.round(8 * density), 0, spacing);
    body.addView(installed);
    LinearLayout card = new LinearLayout(activity);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(
        Math.round(16 * density),
        Math.round(16 * density),
        Math.round(16 * density),
        Math.round(16 * density));
    card.setBackground(rounded(input, 20 * density));
    status = label(activity, "", text, 16);
    status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    card.addView(status);
    notes = label(activity, "", muted, 14);
    notes.setPadding(0, Math.round(12 * density), 0, 0);
    notes.setTextIsSelectable(true);
    notes.setLineSpacing(0, 1.15f);
    card.addView(notes);
    progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
    progress.setProgressTintList(ColorStateList.valueOf(accent));
    LinearLayout.LayoutParams progressParams =
        new LinearLayout.LayoutParams(-1, Math.round(8 * density));
    progressParams.topMargin = Math.round(16 * density);
    card.addView(progress, progressParams);
    body.addView(card, new LinearLayout.LayoutParams(-1, -2));
    SwitchCompat auto = new SwitchCompat(activity);
    auto.setText(R.string.update_automatic);
    auto.setTextColor(text);
    auto.setTextSize(15);
    auto.setChecked(automatic);
    auto.setMinHeight(Math.round(64 * density));
    auto.setThumbTintList(ColorStateList.valueOf(accent));
    auto.setTrackTintList(
        new ColorStateList(
            new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
            new int[] {
              ColorUtils.setAlphaComponent(accent, 96), ColorUtils.setAlphaComponent(muted, 72)
            }));
    auto.setOnCheckedChangeListener((button, enabled) -> toggle.set(enabled));
    body.addView(auto, new LinearLayout.LayoutParams(-1, -2));
    primary = new MaterialButton(activity);
    primary.setCornerRadius(Math.round(20 * density));
    primary.setBackgroundTintList(ColorStateList.valueOf(accent));
    primary.setTextColor(ColorUtils.calculateLuminance(accent) > .55 ? Color.DKGRAY : Color.WHITE);
    primary.setTextSize(16);
    primary.setAllCaps(false);
    primary.setInsetTop(0);
    primary.setInsetBottom(0);
    primary.setOnClickListener(v -> action.run());
    body.addView(primary, new LinearLayout.LayoutParams(-1, Math.round(56 * density)));
    scroll.addView(body);
    dialog.setContentView(scroll);
    dialog.setOnDismissListener(ignored -> dismissed.run());
  }

  void show() {
    dialog.show();
    View container = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
    if (container != null) container.setBackgroundColor(Color.TRANSPARENT);
  }

  void dismiss() {
    dialog.dismiss();
  }

  boolean isShowing() {
    return dialog.isShowing();
  }

  void render(UpdateScreenState state, String message, String releaseNotes) {
    status.setText(message);
    if (!releaseNotes.equals(renderedNotes)) {
      notesRenderer.render(notes, releaseNotes);
      renderedNotes = releaseNotes;
    }
    notes.setVisibility(releaseNotes.isEmpty() ? View.GONE : View.VISIBLE);
    boolean checking = state.phase() == UpdateScreenState.Phase.CHECKING;
    boolean downloading = state.phase() == UpdateScreenState.Phase.DOWNLOADING;
    progress.setVisibility(checking || downloading ? View.VISIBLE : View.GONE);
    progress.setIndeterminate(checking);
    if (downloading) progress.setProgress(state.progress());
    int action =
        state.action() == UpdateScreenState.Action.DOWNLOAD
            ? R.string.update_download
            : state.action() == UpdateScreenState.Action.SETTINGS
                ? R.string.update_open_settings
                : state.action() == UpdateScreenState.Action.RETRY
                    ? R.string.update_retry
                    : downloading ? R.string.update_downloading : R.string.update_check;
    primary.setText(action);
    primary.setEnabled(state.action() != UpdateScreenState.Action.NONE);
  }

  private static TextView label(AppCompatActivity activity, String value, int color, int size) {
    TextView view = new TextView(activity);
    view.setText(value);
    view.setTextColor(color);
    view.setTextSize(size);
    return view;
  }

  private static GradientDrawable rounded(int color, float radius) {
    GradientDrawable drawable = new GradientDrawable();
    drawable.setColor(color);
    drawable.setCornerRadius(radius);
    return drawable;
  }
}
