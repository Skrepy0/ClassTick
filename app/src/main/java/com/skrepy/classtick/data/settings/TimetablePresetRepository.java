package com.skrepy.classtick.data.settings;

import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TimetablePresetRepository {
  private static final int MIN_WEEKS = 1;
  private static final int MAX_WEEKS = 52;

  private final ScheduleDao scheduleDao;

  public TimetablePresetRepository(ScheduleDao scheduleDao) {
    this.scheduleDao = scheduleDao;
  }

  public List<TimetablePresetEntity> listPresets() {
    return scheduleDao.findAllPresets();
  }

  public TimetablePresetEntity createPreset(
      String name, int totalWeeks, List<PeriodDraft> periods) {
    String normalizedName = validate(name, totalWeeks, periods);
    ensureNameAvailable(normalizedName, 0L);
    long now = System.currentTimeMillis();
    TimetablePresetEntity preset =
        new TimetablePresetEntity(0L, normalizedName, totalWeeks, false, now, now);
    return scheduleDao.findPresetById(
        scheduleDao.insertPresetWithPeriods(preset, toEntities(0L, periods)));
  }

  public void updatePreset(long presetId, String name, int totalWeeks, List<PeriodDraft> periods) {
    TimetablePresetEntity existing = requirePreset(presetId);
    String normalizedName = validate(name, totalWeeks, periods);
    if (existing.builtIn && !existing.name.equals(normalizedName)) {
      throw new IllegalArgumentException("Built-in preset cannot be renamed");
    }
    ensureNameAvailable(normalizedName, presetId);
    validateReferencedWeeks(totalWeeks, scheduleDao.findMaxMeetingWeekForPreset(presetId));
    PresetSnapshot existingSnapshot = loadPreset(presetId);
    List<Integer> deletedNumbers = findDeletedNumbers(existingSnapshot.periods, periods);
    existing.name = normalizedName;
    existing.totalWeeks = totalWeeks;
    existing.updatedAt = System.currentTimeMillis();
    scheduleDao.updatePresetWithPeriodsAndRemapMeetings(
        existing, toEntities(presetId, periods), deletedNumbers, existingSnapshot.periods.size());
  }

  public void updatePresetDetails(long presetId, String name, int totalWeeks) {
    TimetablePresetEntity existing = requirePreset(presetId);
    String normalizedName = validateDetails(name, totalWeeks);
    if (existing.builtIn && !existing.name.equals(normalizedName)) {
      throw new IllegalArgumentException("Built-in preset cannot be renamed");
    }
    ensureNameAvailable(normalizedName, presetId);
    validateReferencedWeeks(totalWeeks, scheduleDao.findMaxMeetingWeekForPreset(presetId));
    long updatedAt = System.currentTimeMillis();
    if (scheduleDao.updatePresetDetailsAndTimetableWeeks(
            presetId, normalizedName, totalWeeks, updatedAt)
        == 0) {
      throw new IllegalArgumentException("Unknown preset");
    }
  }

  public void bindTimetablePreset(long timetableId, long presetId) {
    requirePreset(presetId);
    if (scheduleDao.bindTimetableToPreset(timetableId, presetId, System.currentTimeMillis()) == 0) {
      throw new IllegalArgumentException("Unknown timetable");
    }
  }

  public boolean isPresetReferenced(long presetId) {
    requirePreset(presetId);
    return scheduleDao.countTimetablesUsingPreset(presetId) > 0;
  }

  public void deletePreset(long presetId) {
    deletePresets(Collections.singletonList(presetId));
  }

  public void deletePresets(List<Long> presetIds) {
    if (scheduleDao == null) {
      throw new IllegalArgumentException("Preset store unavailable");
    }
    List<TimetablePresetEntity> presets = new ArrayList<>();
    List<Long> boundPresetIds = new ArrayList<>();
    for (Long presetId : presetIds == null ? Collections.<Long>emptyList() : presetIds) {
      if (presetId == null) {
        throw new IllegalArgumentException("Unknown preset");
      }
      TimetablePresetEntity preset = requirePreset(presetId);
      presets.add(preset);
      if (scheduleDao.countTimetablesUsingPreset(presetId) > 0) {
        boundPresetIds.add(presetId);
      }
    }
    validateDeletionRequest(presets, boundPresetIds, presetIds);
    scheduleDao.deletePresetsWithPeriods(presetIds);
  }

  static void validateDeletionRequest(
      List<TimetablePresetEntity> presets, List<Long> boundPresetIds, List<Long> requestedIds) {
    if (requestedIds == null
        || requestedIds.isEmpty()
        || presets == null
        || presets.size() != requestedIds.size()) {
      throw new IllegalArgumentException("Unknown preset");
    }
    for (int index = 0; index < requestedIds.size(); index++) {
      Long requestedId = requestedIds.get(index);
      TimetablePresetEntity preset = presets.get(index);
      if (requestedId == null
          || preset == null
          || preset.id != requestedId
          || preset.builtIn
          || boundPresetIds.contains(requestedId)) {
        throw new IllegalArgumentException("Preset cannot be deleted");
      }
      for (int previous = 0; previous < index; previous++) {
        if (requestedIds.get(previous).equals(requestedId)) {
          throw new IllegalArgumentException("Duplicate preset");
        }
      }
    }
  }

  public PresetSnapshot loadPreset(long presetId) {
    TimetablePresetEntity preset = requirePreset(presetId);
    return new PresetSnapshot(preset, scheduleDao.findPresetPeriods(presetId));
  }

  private TimetablePresetEntity requirePreset(long presetId) {
    TimetablePresetEntity preset = scheduleDao.findPresetById(presetId);
    if (preset == null) {
      throw new IllegalArgumentException("Unknown preset");
    }
    return preset;
  }

  private void ensureNameAvailable(String name, long ignoredId) {
    for (TimetablePresetEntity preset : scheduleDao.findAllPresets()) {
      if (preset.id != ignoredId && preset.name.equalsIgnoreCase(name)) {
        throw new IllegalArgumentException("Preset name already exists");
      }
    }
  }

  private static String validate(String name, int totalWeeks, List<PeriodDraft> periods) {
    String normalizedName = validateDetails(name, totalWeeks);
    if (periods == null || periods.isEmpty()) {
      throw new IllegalArgumentException("At least one period is required");
    }
    for (int index = 0; index < periods.size(); index++) {
      PeriodDraft period = periods.get(index);
      if (period == null || period.number != index + 1 || !period.hasValidTimeRange()) {
        throw new IllegalArgumentException("Periods must be contiguous and valid");
      }
    }
    return normalizedName;
  }

  static void validateReferencedWeeks(int totalWeeks, Integer maxMeetingWeek) {
    if (maxMeetingWeek != null && maxMeetingWeek > totalWeeks) {
      throw new IllegalArgumentException("Preset has meetings outside total weeks");
    }
  }

  private static String validateDetails(String name, int totalWeeks) {
    if (name == null || name.trim().isEmpty() || name.trim().length() > 80) {
      throw new IllegalArgumentException("Invalid preset name");
    }
    if (totalWeeks < MIN_WEEKS || totalWeeks > MAX_WEEKS) {
      throw new IllegalArgumentException("Invalid total weeks");
    }
    return name.trim();
  }

  private static List<Integer> findDeletedNumbers(
      List<TimetablePresetPeriodEntity> existingPeriods, List<PeriodDraft> periods) {
    List<Integer> remainingNumbers = new ArrayList<>();
    for (PeriodDraft period : periods) {
      if (period.originalNumber > 0) remainingNumbers.add(period.originalNumber);
    }
    List<Integer> deletedNumbers = new ArrayList<>();
    for (TimetablePresetPeriodEntity period : existingPeriods) {
      if (!remainingNumbers.contains(period.number)) deletedNumbers.add(period.number);
    }
    return deletedNumbers;
  }

  private static List<TimetablePresetPeriodEntity> toEntities(
      long presetId, List<PeriodDraft> periods) {
    List<TimetablePresetPeriodEntity> entities = new ArrayList<>(periods.size());
    for (PeriodDraft period : periods) {
      entities.add(
          new TimetablePresetPeriodEntity(
              0L, presetId, period.number, period.startTime, period.endTime));
    }
    return entities;
  }

  public static final class PeriodDraft {
    public final int number;
    public final int originalNumber;
    public final String startTime;
    public final String endTime;

    public PeriodDraft(int number, String startTime, String endTime) {
      this(number, number, startTime, endTime);
    }

    public PeriodDraft(int number, int originalNumber, String startTime, String endTime) {
      this.number = number;
      this.originalNumber = originalNumber;
      this.startTime = startTime;
      this.endTime = endTime;
    }

    public boolean hasValidTimeRange() {
      if (!isClockTime(startTime) || !isClockTime(endTime)) {
        return false;
      }
      return toMinutes(endTime) > toMinutes(startTime);
    }

    private static boolean isClockTime(String value) {
      return value != null && value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d");
    }

    private static int toMinutes(String value) {
      return Integer.parseInt(value.substring(0, 2)) * 60 + Integer.parseInt(value.substring(3, 5));
    }
  }

  public static final class PresetSnapshot {
    public final TimetablePresetEntity preset;
    public final List<TimetablePresetPeriodEntity> periods;

    public PresetSnapshot(TimetablePresetEntity preset, List<TimetablePresetPeriodEntity> periods) {
      this.preset = preset;
      this.periods = Collections.unmodifiableList(new ArrayList<>(periods));
    }
  }
}
