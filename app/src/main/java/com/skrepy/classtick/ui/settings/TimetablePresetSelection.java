package com.skrepy.classtick.ui.settings;

import com.skrepy.classtick.data.local.TimetablePresetEntity;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class TimetablePresetSelection {
  private TimetablePresetSelection() {}

  static Set<Long> selectableIds(
      List<TimetablePresetEntity> presets, Set<Long> referencedIds) {
    Set<Long> result = new HashSet<>();
    Set<Long> referenced = referencedIds == null ? Collections.emptySet() : referencedIds;
    if (presets != null) {
      for (TimetablePresetEntity preset : presets) {
        if (preset != null && !preset.builtIn && !referenced.contains(preset.id)) {
          result.add(preset.id);
        }
      }
    }
    return Collections.unmodifiableSet(result);
  }

  static boolean isAllSelected(Set<Long> selectableIds, Set<Long> selectedIds) {
    return selectableIds != null && !selectableIds.isEmpty()
        && selectedIds != null && selectedIds.containsAll(selectableIds);
  }

  static Set<Long> toggleAll(Set<Long> selectableIds, Set<Long> selectedIds) {
    Set<Long> selectable = selectableIds == null ? Collections.emptySet() : selectableIds;
    if (isAllSelected(selectable, selectedIds)) {
      return Collections.emptySet();
    }
    return Collections.unmodifiableSet(new HashSet<>(selectable));
  }
}
