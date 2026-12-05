package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public class TimetableManagementSelectionTest {
  @Test
  public void activeOrInUseRowsAreExcludedFromBatchDeletion() {
    Set<Long> rows = new HashSet<>(Arrays.asList(1L, 2L, 3L));
    Set<Long> protectedIds = new HashSet<>(Arrays.asList(1L, 3L));

    Set<Long> selectable = TimetableManagementSelection.selectableIds(rows, protectedIds);

    assertEquals(new HashSet<>(Arrays.asList(2L)), selectable);
    assertFalse(
        TimetableManagementSelection.canDeleteSelected(
            selectable, new HashSet<>(Arrays.asList(1L))));
    assertTrue(
        TimetableManagementSelection.canDeleteSelected(
            selectable, new HashSet<>(Arrays.asList(2L))));
  }

  @Test
  public void selectAllOnlySelectsDeletableRows() {
    Set<Long> selectable = new HashSet<>(Arrays.asList(2L, 4L));

    assertFalse(
        TimetableManagementSelection.isAllSelected(selectable, new HashSet<>(Arrays.asList(2L))));
    assertEquals(
        selectable,
        TimetableManagementSelection.toggleAll(selectable, new HashSet<>(Arrays.asList(2L))));
    assertTrue(TimetableManagementSelection.toggleAll(selectable, selectable).isEmpty());
  }
}
