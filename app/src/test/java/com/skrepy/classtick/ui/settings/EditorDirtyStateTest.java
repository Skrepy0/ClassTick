package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EditorDirtyStateTest {
  @Test
  public void cleanEditorDoesNotConfirmBack() {
    assertFalse(new EditorDirtyState().shouldConfirmBack());
  }

  @Test
  public void editedEditorConfirmsBackUntilSavedOrDiscarded() {
    EditorDirtyState state = new EditorDirtyState();
    state.markDirty();
    assertTrue(state.shouldConfirmBack());

    state.markSaved();
    assertFalse(state.shouldConfirmBack());

    state.markDirty();
    state.discard();
    assertFalse(state.shouldConfirmBack());
  }
}
