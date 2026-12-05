package com.skrepy.classtick.ui.settings;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

final class TimetableManagementSelection {
  private TimetableManagementSelection() {}

  static Set<Long> selectableIds(Set<Long> rowIds, Set<Long> protectedIds) {
    Set<Long> result = new HashSet<>(rowIds == null ? Collections.emptySet() : rowIds);
    if (protectedIds != null) result.removeAll(protectedIds);
    return Collections.unmodifiableSet(result);
  }

  static boolean isAllSelected(Set<Long> selectableIds, Set<Long> selectedIds) {
    return selectableIds != null
        && !selectableIds.isEmpty()
        && selectedIds != null
        && selectedIds.containsAll(selectableIds);
  }

  static Set<Long> toggleAll(Set<Long> selectableIds, Set<Long> selectedIds) {
    Set<Long> selectable = selectableIds == null ? Collections.emptySet() : selectableIds;
    if (isAllSelected(selectable, selectedIds)) return Collections.emptySet();
    return Collections.unmodifiableSet(new HashSet<>(selectable));
  }

  static boolean canDeleteSelected(Set<Long> selectableIds, Set<Long> selectedIds) {
    return selectedIds != null
        && !selectedIds.isEmpty()
        && selectableIds != null
        && selectableIds.containsAll(selectedIds);
  }
}
