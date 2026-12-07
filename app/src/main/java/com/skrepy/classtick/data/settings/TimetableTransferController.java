package com.skrepy.classtick.data.settings;

import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetableEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Coordinates timetable transfer operations without retaining UI objects. */
public final class TimetableTransferController {
  public enum Operation {
    EXPORT_CANDIDATES,
    EXPORT,
    IMPORT_PREVIEW,
    IMPORT
  }

  public interface TimetableReader {
    List<TimetableEntity> listTimetables();
  }

  public interface Exporter {
    String exportJson(long timetableId);
  }

  public interface Importer {
    TimetableJsonImportRepository.ImportPreview parse(String json);

    long importJson(String json);

    long importJson(String json, long presetId);
  }

  public interface Callback {
    default void onExportCandidates(List<ExportCandidate> candidates) {}

    default void onExportReady(ExportFile export) {}

    default void onImportPreview(TimetableJsonImportRepository.ImportPreview preview) {}

    default void onImportComplete(long timetableId) {}

    default void onCancelled(Operation operation) {}

    default void onError(Operation operation, Throwable error) {}
  }

  public static final class ExportCandidate {
    public final long id;
    public final String name;
    public final String filename;

    ExportCandidate(long id, String name, String filename) {
      this.id = id;
      this.name = name;
      this.filename = filename;
    }
  }

  public static final class ExportFile {
    public final long timetableId;
    public final String filename;
    public final String content;

    ExportFile(long timetableId, String filename, String content) {
      this.timetableId = timetableId;
      this.filename = filename;
      this.content = content;
    }
  }

  private final TimetableReader timetableReader;
  private final Exporter exporter;
  private final Importer importer;

  public TimetableTransferController(TimetableReader timetableReader, Exporter exporter) {
    this(timetableReader, exporter, (Importer) null);
  }

  public TimetableTransferController(
      TimetableReader timetableReader, Exporter exporter, TimetableJsonImportRepository importer) {
    this(
        timetableReader,
        exporter,
        importer == null
            ? null
            : new Importer() {
              @Override
              public TimetableJsonImportRepository.ImportPreview parse(String json) {
                return importer.parse(json);
              }

              @Override
              public long importJson(String json) {
                return importer.importJson(json);
              }

              @Override
              public long importJson(String json, long presetId) {
                return importer.importJson(json, presetId);
              }
            });
  }

  public TimetableTransferController(ScheduleDao dao) {
    this(
        () -> dao == null ? Collections.emptyList() : dao.findAllTimetables(),
        new TimetableJsonExportRepository(dao)::exportJson,
        new TimetableJsonImportRepository(dao));
  }

  TimetableTransferController(
      TimetableReader timetableReader, Exporter exporter, Importer importer) {
    this.timetableReader = timetableReader;
    this.exporter = exporter;
    this.importer = importer;
  }

  public void loadExportCandidates(Callback callback) {
    try {
      List<TimetableEntity> rows =
          timetableReader == null ? null : timetableReader.listTimetables();
      List<ExportCandidate> candidates = new ArrayList<>();
      if (rows != null) {
        for (TimetableEntity timetable : rows) {
          if (timetable == null
              || timetable.deletedAt != null
              || timetable.name == null
              || timetable.name.trim().isEmpty()) {
            continue;
          }
          String name = timetable.name.trim();
          candidates.add(new ExportCandidate(timetable.id, name, filenameFor(name)));
        }
      }
      candidates.sort(
          Comparator.comparing((ExportCandidate item) -> item.name.toLowerCase(Locale.ROOT))
              .thenComparingLong(item -> item.id));
      callback.onExportCandidates(Collections.unmodifiableList(candidates));
    } catch (RuntimeException error) {
      callback.onError(Operation.EXPORT_CANDIDATES, error);
    }
  }

  public void exportSelected(long timetableId, Callback callback) {
    try {
      ExportCandidate selected = findCandidate(timetableId);
      if (selected == null) throw new IllegalArgumentException("Timetable is unavailable");
      if (exporter == null) throw new IllegalStateException("Timetable exporter unavailable");
      String content = exporter.exportJson(timetableId);
      if (content == null) throw new IllegalStateException("Timetable export is empty");
      callback.onExportReady(new ExportFile(timetableId, selected.filename, content));
    } catch (RuntimeException error) {
      callback.onError(Operation.EXPORT, error);
    }
  }

  public void previewImport(String json, Callback callback) {
    try {
      if (importer == null) throw new IllegalStateException("Timetable importer unavailable");
      callback.onImportPreview(importer.parse(json));
    } catch (RuntimeException error) {
      callback.onError(Operation.IMPORT_PREVIEW, error);
    }
  }

  public void importV2(String json, Callback callback) {
    try {
      if (importer == null) throw new IllegalStateException("Timetable importer unavailable");
      TimetableJsonImportRepository.ImportPreview preview = importer.parse(json);
      if (preview.schemaVersion != TimetableJsonImportRepository.SUPPORTED_SCHEMA_VERSION) {
        throw new IllegalArgumentException("Schema v2 import required");
      }
      callback.onImportComplete(importer.importJson(json));
    } catch (RuntimeException error) {
      callback.onError(Operation.IMPORT, error);
    }
  }

  public void importV1(String json, long presetId, Callback callback) {
    try {
      if (importer == null) throw new IllegalStateException("Timetable importer unavailable");
      TimetableJsonImportRepository.ImportPreview preview = importer.parse(json);
      if (preview.schemaVersion != TimetableJsonImportRepository.LEGACY_SCHEMA_VERSION) {
        throw new IllegalArgumentException("Schema v1 import required");
      }
      callback.onImportComplete(importer.importJson(json, presetId));
    } catch (RuntimeException error) {
      callback.onError(Operation.IMPORT, error);
    }
  }

  public void cancel(Operation operation, Callback callback) {
    callback.onCancelled(operation);
  }

  public static String filenameFor(String timetableName) {
    String value = timetableName == null ? "" : timetableName.trim();
    StringBuilder sanitized = new StringBuilder(value.length());
    for (int index = 0; index < value.length(); index++) {
      char character = value.charAt(index);
      if (character < 0x20 || "\\/:*?\"<>|".indexOf(character) >= 0) {
        sanitized.append('_');
      } else {
        sanitized.append(character);
      }
    }
    String result = sanitized.toString().trim();
    if (result.isEmpty() || ".".equals(result) || "..".equals(result)) result = "timetable";
    return result + ".json";
  }

  private ExportCandidate findCandidate(long timetableId) {
    List<TimetableEntity> rows = timetableReader == null ? null : timetableReader.listTimetables();
    if (rows == null) return null;
    for (TimetableEntity timetable : rows) {
      if (timetable != null
          && timetable.id == timetableId
          && timetable.deletedAt == null
          && timetable.name != null
          && !timetable.name.trim().isEmpty()) {
        String name = timetable.name.trim();
        return new ExportCandidate(timetable.id, name, filenameFor(name));
      }
    }
    return null;
  }
}
