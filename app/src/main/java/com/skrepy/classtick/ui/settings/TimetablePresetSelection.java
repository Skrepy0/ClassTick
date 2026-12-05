package com.skrepy.classtick.ui.settings;

import com.skrepy.classtick.data.local.TimetablePresetEntity;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class TimetablePresetSelection {
  private TimetablePresetSelection() {}

  static Set<Long> selectableIds(List<TimetablePresetEntity> presets, Set<Long> referencedIds) {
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
    return selectableIds != null
        && !selectableIds.isEmpty()
        && selectedIds != null
        && selectedIds.containsAll(selectableIds);
  }

  static Set<Long> toggleOne(Set<Long> selectableIds, Set<Long> selectedIds, long presetId) {
    Set<Long> result = new HashSet<>(selectedIds == null ? Collections.emptySet() : selectedIds);
    if (selectableIds == null || !selectableIds.contains(presetId)) {
      return Collections.unmodifiableSet(result);
    }
    if (!result.add(presetId)) result.remove(presetId);
    return Collections.unmodifiableSet(result);
  }

  static Set<Long> toggleAll(Set<Long> selectableIds, Set<Long> selectedIds) {
    Set<Long> selectable = selectableIds == null ? Collections.emptySet() : selectableIds;
    if (isAllSelected(selectable, selectedIds)) {
      return Collections.emptySet();
    }
    return Collections.unmodifiableSet(new HashSet<>(selectable));
  }

  static boolean canDeleteSelected(Set<Long> selectableIds, Set<Long> selectedIds) {
    return selectedIds != null
        && !selectedIds.isEmpty()
        && selectableIds != null
        && selectableIds.containsAll(selectedIds);
  }
}
