package com.skrepy.classtick.ui.common;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.ScrollView;
import java.util.function.LongConsumer;

public final class KeyboardVisibilityHelper {
  private final View root;
  private final ScrollView scrollView;
  private final View content;
  private final int baseBottomPadding;
  private final LongConsumer postTask;
  private final ViewTreeObserver.OnGlobalFocusChangeListener focusListener;
  private int imeBottomInset;

  public KeyboardVisibilityHelper(
      View root,
      ScrollView scrollView,
      View content,
      int baseBottomPadding,
      LongConsumer postTask) {
    this.root = root;
    this.scrollView = scrollView;
    this.content = content;
    this.baseBottomPadding = baseBottomPadding;
    this.postTask = postTask;
    this.focusListener =
        (oldFocus, newFocus) -> {
          if (newFocus instanceof EditText) {
            schedule(newFocus);
          }
        };
  }

  public void onImeInsetChanged(int imeBottomInset) {
    this.imeBottomInset = imeBottomInset;
    int bottom = imeBottomInset > 0 ? imeBottomInset + 96 : baseBottomPadding;
    content.setPadding(
        content.getPaddingLeft(),
        content.getPaddingTop(),
        content.getPaddingRight(),
        Math.max(baseBottomPadding, bottom));
    View focused = root.findFocus();
    if (imeBottomInset > 0 && focused != null) schedule(focused);
  }

  public void attachFocusListener() {
    root.getViewTreeObserver().addOnGlobalFocusChangeListener(focusListener);
  }

  public void detachFocusListener() {
    root.getViewTreeObserver().removeOnGlobalFocusChangeListener(focusListener);
  }

  private void schedule(View focused) {
    long[] delays =
        KeyboardVisibilityPolicy.retryDelays(needsScroll(focused), imeBottomInset > 0);
    for (long delay : delays) {
      postTask.accept(delay);
    }
  }

  private boolean needsScroll(View focused) {
    if (scrollView == null || focused.getWindowVisibility() != View.VISIBLE) return false;
    int[] location = new int[2];
    focused.getLocationOnScreen(location);
    int focusTop = location[1];
    int focusBottom = focusTop + focused.getHeight();
    Rect visible = new Rect();
    scrollView.getGlobalVisibleRect(visible);
    int visibleBottom = visible.bottom;
    return focusBottom > visibleBottom - 32 || focusTop < visible.top + 32;
  }
}
