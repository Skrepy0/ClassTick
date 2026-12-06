package com.skrepy.classtick.ui.settings;

final class EditorDirtyState {
  private boolean dirty;

  void markDirty() {
    dirty = true;
  }

  void markSaved() {
    dirty = false;
  }

  void discard() {
    dirty = false;
  }

  boolean shouldConfirmBack() {
    return dirty;
  }
}
