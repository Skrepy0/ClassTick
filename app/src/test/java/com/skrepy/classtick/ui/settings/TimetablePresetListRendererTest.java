package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.TimetablePresetEntity;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import org.junit.Test;

public class TimetablePresetListRendererTest {
  @Test
  public void renderRowsPreservesOrderAndListVisibilityRules() {
    List<TimetablePresetEntity> presets =
        Arrays.asList(preset(1, false), preset(2, true), preset(3, false));

    List<TimetablePresetListRenderer.Row> rows =
        TimetablePresetListRenderer.render(
            presets,
            Arrays.asList(12, 12, 8),
            new HashSet<>(Collections.singletonList(3L)),
            new HashSet<>(Collections.singletonList(1L)),
            false);

    assertEquals(Arrays.asList(1L, 2L, 3L), ids(rows));
    assertTrue(rows.get(0).showDelete);
    assertTrue(rows.get(0).showArrow);
    assertFalse(rows.get(1).showDelete);
    assertTrue(rows.get(1).builtIn);
    assertFalse(rows.get(2).showDelete);
    assertTrue(rows.get(2).referenced);
  }

  @Test
  public void renderRowsShowsSelectionOnlyForDeletablePresetsInManagementMode() {
    List<TimetablePresetListRenderer.Row> rows =
        TimetablePresetListRenderer.render(
            Arrays.asList(preset(1, false), preset(2, true)),
            Arrays.asList(12, 12),
            Collections.emptySet(),
            new HashSet<>(Collections.singletonList(1L)),
            true);

    assertTrue(rows.get(0).selectable);
    assertTrue(rows.get(0).selected);
    assertFalse(rows.get(0).showArrow);
    assertFalse(rows.get(1).selectable);
    assertFalse(rows.get(1).selected);
    assertFalse(rows.get(1).showDelete);
  }

  private static TimetablePresetEntity preset(long id, boolean builtIn) {
    return new TimetablePresetEntity(id, "preset-" + id, 16, builtIn, 0L, 0L);
  }

  private static List<Long> ids(List<TimetablePresetListRenderer.Row> rows) {
    return Arrays.asList(rows.get(0).id, rows.get(1).id, rows.get(2).id);
  }
}
