package com.skrepy.classtick.ui.settings;

import com.skrepy.classtick.data.local.CourseMeetingEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Validates meeting drafts without coupling the editor to Room or an activity lifecycle. */
final class MeetingEditorController {
  private final int totalWeeks;
  private final MeetingEditorCallbacks callbacks;
  private final List<MeetingDraft> drafts;

  MeetingEditorController(
      List<MeetingDraft> drafts, int totalWeeks, MeetingEditorCallbacks callbacks) {
    if (totalWeeks < 1) throw new IllegalArgumentException("totalWeeks must be positive");
    this.totalWeeks = totalWeeks;
    this.callbacks = Objects.requireNonNull(callbacks, "callbacks");
    this.drafts = new ArrayList<>(Objects.requireNonNull(drafts, "drafts"));
  }

  MeetingEditorController(
      List<MeetingDraft> drafts, MeetingEditorCallbacks callbacks, int totalWeeks) {
    this(drafts, totalWeeks, callbacks);
  }

  List<MeetingDraft> drafts() {
    return Collections.unmodifiableList(drafts);
  }

  void replaceDrafts(List<MeetingDraft> drafts) {
    this.drafts.clear();
    this.drafts.addAll(Objects.requireNonNull(drafts, "drafts"));
    callbacks.onDraftsChanged(Collections.unmodifiableList(this.drafts));
  }

  void updateDraft(int index, MeetingDraft draft) {
    if (index < 0 || index >= drafts.size()) throw new IndexOutOfBoundsException("index: " + index);
    drafts.set(index, Objects.requireNonNull(draft, "draft"));
    callbacks.onDraftsChanged(Collections.unmodifiableList(drafts));
  }

  void save() {
    try {
      for (MeetingDraft draft : drafts) {
        if (!isValidWeeks(draft.weeks, totalWeeks)) {
          throw new IllegalArgumentException("Invalid weeks");
        }
        if (!draft.toEntity(0L).hasValidSchedule()) {
          throw new IllegalArgumentException("Invalid meeting schedule");
        }
      }
      callbacks.onSave(Collections.unmodifiableList(new ArrayList<>(drafts)));
    } catch (IllegalArgumentException error) {
      callbacks.onValidationError(error.getMessage());
    }
  }

  void cancel() {
    callbacks.onCancel();
  }

  static List<Integer> parseWeeks(String raw, int totalWeeks) {
    return parseWeeks(raw, totalWeeks, "Invalid weeks");
  }

  static List<Integer> parseWeeks(String raw, int totalWeeks, String invalidMessage) {
    if (raw == null || totalWeeks < 1) throw new IllegalArgumentException(invalidMessage);
    LinkedHashSet<Integer> result = new LinkedHashSet<>();
    try {
      for (String token : raw.split(",")) {
        String part = token.trim();
        if (part.isEmpty()) continue;
        if (part.contains("-")) {
          String[] ends = part.split("-", -1);
          if (ends.length != 2) throw new IllegalArgumentException(invalidMessage);
          int first = Integer.parseInt(ends[0].trim());
          int last = Integer.parseInt(ends[1].trim());
          if (first < 1 || last > totalWeeks || last < first) {
            throw new IllegalArgumentException(invalidMessage);
          }
          for (int week = first; week <= last; week++) result.add(week);
        } else {
          int week = Integer.parseInt(part);
          if (week < 1 || week > totalWeeks) throw new IllegalArgumentException(invalidMessage);
          result.add(week);
        }
      }
    } catch (NumberFormatException error) {
      throw new IllegalArgumentException(invalidMessage, error);
    }
    if (result.isEmpty()) throw new IllegalArgumentException(invalidMessage);
    return new ArrayList<>(result);
  }

  static String formatWeeks(Set<Integer> weeks) {
    if (weeks == null || weeks.isEmpty()) return "";
    List<Integer> sorted = new ArrayList<>(weeks);
    Collections.sort(sorted);
    StringBuilder result = new StringBuilder();
    int start = sorted.get(0);
    int previous = start;
    for (int index = 1; index <= sorted.size(); index++) {
      int current = index == sorted.size() ? Integer.MIN_VALUE : sorted.get(index);
      if (current != previous + 1) {
        if (result.length() > 0) result.append(',');
        if (start == previous) result.append(start);
        else result.append(start).append('-').append(previous);
        if (index < sorted.size()) {
          start = current;
          previous = current;
        }
      } else {
        previous = current;
      }
    }
    return result.toString();
  }

  private static boolean isValidWeeks(List<Integer> weeks, int totalWeeks) {
    if (weeks == null || weeks.isEmpty()) return false;
    Set<Integer> unique = new LinkedHashSet<>(weeks);
    if (unique.size() != weeks.size()) return false;
    for (Integer week : weeks) if (week == null || week < 1 || week > totalWeeks) return false;
    return true;
  }
}

interface MeetingEditorCallbacks {
  default void onDraftsChanged(List<MeetingDraft> drafts) {}

  default void onSave(List<MeetingDraft> drafts) {}

  default void onValidationError(String message) {}

  default void onCancel() {}
}

final class MeetingDraft {
  final long id;
  final int dayOfWeek;
  final String mode;
  final Integer startPeriod;
  final Integer endPeriod;
  final String startTime;
  final String endTime;
  final String teacher;
  final String location;
  final String remarks;
  final List<Integer> weeks;

  MeetingDraft(
      long id,
      int dayOfWeek,
      String mode,
      Integer startPeriod,
      Integer endPeriod,
      String startTime,
      String endTime,
      String teacher,
      String location,
      String remarks,
      List<Integer> weeks) {
    this.id = id;
    this.dayOfWeek = dayOfWeek;
    this.mode = mode;
    this.startPeriod = startPeriod;
    this.endPeriod = endPeriod;
    this.startTime = startTime;
    this.endTime = endTime;
    this.teacher = teacher;
    this.location = location;
    this.remarks = remarks;
    this.weeks =
        Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(weeks, "weeks")));
  }

  static MeetingDraft periods(
      int dayOfWeek,
      int startPeriod,
      int endPeriod,
      List<Integer> weeks,
      String teacher,
      String location,
      String remarks) {
    return new MeetingDraft(
        0L,
        dayOfWeek,
        CourseMeetingEntity.MODE_PERIODS,
        startPeriod,
        endPeriod,
        null,
        null,
        teacher,
        location,
        remarks,
        weeks);
  }

  static MeetingDraft clock(
      int dayOfWeek,
      String startTime,
      String endTime,
      List<Integer> weeks,
      String teacher,
      String location,
      String remarks) {
    return new MeetingDraft(
        0L,
        dayOfWeek,
        CourseMeetingEntity.MODE_CLOCK_RANGE,
        null,
        null,
        startTime,
        endTime,
        teacher,
        location,
        remarks,
        weeks);
  }

  CourseMeetingEntity toEntity(long courseId) {
    return new CourseMeetingEntity(
        id,
        courseId,
        dayOfWeek,
        mode,
        startPeriod,
        endPeriod,
        startTime,
        endTime,
        teacher,
        location,
        remarks);
  }
}
