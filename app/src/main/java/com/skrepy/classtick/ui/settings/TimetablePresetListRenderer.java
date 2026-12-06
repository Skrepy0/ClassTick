package com.skrepy.classtick.ui.settings;

import com.skrepy.classtick.data.local.TimetablePresetEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

final class TimetablePresetListRenderer {
  private TimetablePresetListRenderer() {}

  static List<Row> render(
      List<TimetablePresetEntity> presets,
      List<Integer> periodCounts,
      Set<Long> referencedIds,
      Set<Long> selectedIds,
      boolean managing) {
    List<TimetablePresetEntity> source = presets == null ? Collections.emptyList() : presets;
    Set<Long> referenced = referencedIds == null ? Collections.emptySet() : referencedIds;
    Set<Long> selectable = TimetablePresetSelection.selectableIds(source, referenced);
    Set<Long> selected = selectedIds == null ? Collections.emptySet() : selectedIds;
    List<Row> rows = new ArrayList<>(source.size());
    for (int index = 0; index < source.size(); index++) {
      TimetablePresetEntity preset = source.get(index);
      if (preset == null) continue;
      boolean canSelect = selectable.contains(preset.id);
      Integer count =
          periodCounts == null || index >= periodCounts.size() ? null : periodCounts.get(index);
      rows.add(
          new Row(
              preset.id,
              preset.builtIn,
              referenced.contains(preset.id),
              canSelect,
              canSelect && selected.contains(preset.id),
              !managing && canSelect,
              !managing,
              count == null ? 0 : count));
    }
    return Collections.unmodifiableList(rows);
  }

  static final class Row {
    final long id;
    final boolean builtIn;
    final boolean referenced;
    final boolean selectable;
    final boolean selected;
    final boolean showDelete;
    final boolean showArrow;
    final int periodCount;

    Row(
        long id,
        boolean builtIn,
        boolean referenced,
        boolean selectable,
        boolean selected,
        boolean showDelete,
        boolean showArrow,
        int periodCount) {
      this.id = id;
      this.builtIn = builtIn;
      this.referenced = referenced;
      this.selectable = selectable;
      this.selected = selected;
      this.showDelete = showDelete;
      this.showArrow = showArrow;
      this.periodCount = periodCount;
    }
  }
}
