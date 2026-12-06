package com.skrepy.classtick.ui.settings;

import java.util.Objects;

/** Coordinates course-editor intents while persistence remains owned by the activity. */
final class CourseEditorController {
  private final CourseEditorCallbacks callbacks;
  private CourseDraft draft;

  CourseEditorController(CourseDraft draft, CourseEditorCallbacks callbacks) {
    this.draft = Objects.requireNonNull(draft, "draft");
    this.callbacks = Objects.requireNonNull(callbacks, "callbacks");
  }

  CourseDraft draft() {
    return draft;
  }

  void updateDraft(CourseDraft draft) {
    this.draft = Objects.requireNonNull(draft, "draft");
  }

  void save() {
    callbacks.onSaveRequested(draft, false);
  }

  void openMeetings() {
    if (draft.isNew() || draft.dirty) callbacks.onSaveRequested(draft, true);
    else callbacks.onOpenMeetings(draft);
  }

  void delete() {
    callbacks.onDeleteRequested(draft);
  }

  void cancel() {
    callbacks.onCancelRequested();
  }
}

interface CourseEditorCallbacks {
  default void onSaveRequested(CourseDraft draft, boolean openMeetingsAfterSave) {}

  default void onOpenMeetings(CourseDraft draft) {}

  default void onDeleteRequested(CourseDraft draft) {}

  default void onCancelRequested() {}
}

final class CourseDraft {
  final long id;
  final long timetableId;
  final String name;
  final String color;
  final Double credit;
  final String category;
  final String defaultTeacher;
  final String defaultLocation;
  final String remarks;
  final long createdAt;
  final long updatedAt;
  final boolean archived;
  final boolean dirty;

  CourseDraft(long id, String name, boolean dirty) {
    this(id, 0L, name, "#607D8B", null, null, null, null, null, 0L, 0L, false, dirty);
  }

  CourseDraft(
      long id,
      long timetableId,
      String name,
      String color,
      Double credit,
      String category,
      String defaultTeacher,
      String defaultLocation,
      String remarks,
      long createdAt,
      long updatedAt,
      boolean archived,
      boolean dirty) {
    this.id = id;
    this.timetableId = timetableId;
    this.name = name;
    this.color = color;
    this.credit = credit;
    this.category = category;
    this.defaultTeacher = defaultTeacher;
    this.defaultLocation = defaultLocation;
    this.remarks = remarks;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.archived = archived;
    this.dirty = dirty;
  }

  boolean isNew() {
    return id <= 0L;
  }

  CourseDraft withDirty(boolean dirty) {
    return new CourseDraft(
        id,
        timetableId,
        name,
        color,
        credit,
        category,
        defaultTeacher,
        defaultLocation,
        remarks,
        createdAt,
        updatedAt,
        archived,
        dirty);
  }
}
