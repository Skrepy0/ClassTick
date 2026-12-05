package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.TimetablePresetEntity;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;

public class TimetablePresetSelectionTest {
  @Test
  public void selectableIdsExcludeBuiltInAndReferencedPresets() {
    List<TimetablePresetEntity> presets =
        Arrays.asList(preset(1, false), preset(2, true), preset(3, false));

    Set<Long> selectable =
        TimetablePresetSelection.selectableIds(presets, new HashSet<>(Arrays.asList(3L)));

    assertEquals(new HashSet<>(Arrays.asList(1L)), selectable);
  }

  @Test
  public void allSelectedRequiresNonEmptySelectableSet() {
    Set<Long> selectable = new HashSet<>(Arrays.asList(1L, 2L));

    assertFalse(TimetablePresetSelection.isAllSelected(new HashSet<>(), new HashSet<>()));
    assertFalse(
        TimetablePresetSelection.isAllSelected(selectable, new HashSet<>(Arrays.asList(1L))));
    assertTrue(
        TimetablePresetSelection.isAllSelected(selectable, new HashSet<>(Arrays.asList(1L, 2L))));
  }

  @Test
  public void toggleOneIgnoresProtectedIdsAndReturnsCopy() {
    Set<Long> selectable = new HashSet<>(Arrays.asList(1L, 2L));
    Set<Long> selected = new HashSet<>(Arrays.asList(1L));

    Set<Long> unchanged = TimetablePresetSelection.toggleOne(selectable, selected, 3L);
    Set<Long> removed = TimetablePresetSelection.toggleOne(selectable, selected, 1L);
    Set<Long> added = TimetablePresetSelection.toggleOne(selectable, selected, 2L);

    assertEquals(new HashSet<>(Arrays.asList(1L)), selected);
    assertEquals(selected, unchanged);
    assertTrue(removed.isEmpty());
    assertEquals(new HashSet<>(Arrays.asList(1L, 2L)), added);
  }

  @Test
  public void floatingDeleteEnabledOnlyWhenSelectedIdsAreDeletable() {
    Set<Long> selectable = new HashSet<>(Arrays.asList(1L, 2L));

    assertFalse(TimetablePresetSelection.canDeleteSelected(selectable, new HashSet<>()));
    assertTrue(
        TimetablePresetSelection.canDeleteSelected(selectable, new HashSet<>(Arrays.asList(1L))));
    assertFalse(
        TimetablePresetSelection.canDeleteSelected(
            selectable, new HashSet<>(Arrays.asList(1L, 3L))));
  }

  @Test
  public void toggleAllReturnsCopiesAndDoesNotMutateSelection() {
    Set<Long> selectable = new HashSet<>(Arrays.asList(1L, 2L));
    Set<Long> selected = new HashSet<>(Arrays.asList(1L));

    Set<Long> selectedAll = TimetablePresetSelection.toggleAll(selectable, selected);
    Set<Long> selectedNone = TimetablePresetSelection.toggleAll(selectable, selectedAll);

    assertEquals(new HashSet<>(Arrays.asList(1L)), selected);
    assertEquals(selectable, selectedAll);
    assertTrue(selectedAll != selectable);
    assertTrue(selectedNone.isEmpty());
  }

  private static TimetablePresetEntity preset(long id, boolean builtIn) {
    return new TimetablePresetEntity(id, "preset-" + id, 16, builtIn, 0L, 0L);
  }
}
