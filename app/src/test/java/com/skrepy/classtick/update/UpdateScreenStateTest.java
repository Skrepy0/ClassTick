package com.skrepy.classtick.update;

import static org.junit.Assert.*;

import org.junit.Test;

public class UpdateScreenStateTest {
  @Test
  public void versionPanelChangesFromCheckToDownloadOnlyAfterFindingRelease() {
    UpdateScreenState state = new UpdateScreenState();
    assertEquals(UpdateScreenState.Action.CHECK, state.action());
    state.checking();
    assertEquals(UpdateScreenState.Action.NONE, state.action());
    state.checked(true);
    assertEquals(UpdateScreenState.Action.DOWNLOAD, state.action());
    state.downloading(45);
    assertEquals(UpdateScreenState.Action.NONE, state.action());
    assertEquals(45, state.progress());
    state.failed();
    assertEquals(UpdateScreenState.Action.RETRY, state.action());
  }

  @Test
  public void currentVersionAndRetryAreShownWithinSameState() {
    UpdateScreenState state = new UpdateScreenState();
    state.checking();
    state.checked(false);
    assertEquals(UpdateScreenState.Phase.CURRENT, state.phase());
    assertEquals(UpdateScreenState.Action.CHECK, state.action());
    state.failed();
    state.checking();
    assertEquals(UpdateScreenState.Phase.CHECKING, state.phase());
    assertEquals(0, state.progress());
  }
}
