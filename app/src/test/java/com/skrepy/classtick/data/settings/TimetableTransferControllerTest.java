package com.skrepy.classtick.data.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.TimetableEntity;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class TimetableTransferControllerTest {
  @Test
  public void returnsOnlyNonDeletedExportCandidatesWithSafeNames() {
    TimetableEntity first = timetable(2L, "秋季/课表");
    TimetableEntity deleted = timetable(3L, "已删除");
    deleted.deletedAt = 10L;
    TimetableEntity second = timetable(1L, "早课表");

    TimetableTransferController controller =
        new TimetableTransferController(
            () -> Arrays.asList(first, deleted, second), timetableId -> "json");
    RecordingCallback callback = new RecordingCallback();

    controller.loadExportCandidates(callback);

    assertNull(callback.error);
    assertEquals(2, callback.candidates.size());
    assertEquals(1L, callback.candidates.get(0).id);
    assertEquals("早课表.json", callback.candidates.get(0).filename);
    assertEquals("秋季_课表.json", callback.candidates.get(1).filename);
  }

  @Test
  public void exportsSelectedTimetableAndReportsUtf8Payload() {
    TimetableTransferController controller =
        new TimetableTransferController(
            () -> Collections.singletonList(timetable(4L, "我的课表")),
            timetableId -> "{\"schemaVersion\":2}");
    RecordingCallback callback = new RecordingCallback();

    controller.exportSelected(4L, callback);

    assertEquals("我的课表.json", callback.export.filename);
    assertEquals("{\"schemaVersion\":2}", callback.export.content);
    assertEquals(4L, callback.export.timetableId);
  }

  @Test
  public void parsesBothSchemaVersionsAndKeepsPreviewVersion() {
    TimetableTransferController controller =
        new TimetableTransferController(
            Collections::emptyList, timetableId -> "json", new TimetableJsonImportRepository(null));
    RecordingCallback v1 = new RecordingCallback();
    RecordingCallback v2 = new RecordingCallback();

    controller.previewImport(v1Json(), v1);
    controller.previewImport(v2Json(), v2);

    assertEquals(1, v1.preview.schemaVersion);
    assertEquals(2, v2.preview.schemaVersion);
  }

  @Test
  public void cancelAndErrorsUseOperationCallbacks() {
    TimetableTransferController controller =
        new TimetableTransferController(() -> Collections.emptyList(), timetableId -> "json");
    RecordingCallback callback = new RecordingCallback();

    controller.cancel(TimetableTransferController.Operation.EXPORT, callback);
    assertEquals(TimetableTransferController.Operation.EXPORT, callback.cancelled);

    controller.exportSelected(99L, callback);
    assertEquals(TimetableTransferController.Operation.EXPORT, callback.errorOperation);
    assertNotNull(callback.error);
    assertTrue(callback.error.getMessage().contains("unavailable"));
    assertFalse(callback.hasSuccess());
  }

  private static String v1Json() {
    return "{\"schemaVersion\":1,\"timetable\":{\"name\":\"旧课表\",\"startDate\":\"2026-09-07\",\"totalWeeks\":2,\"periods\":[{\"number\":1,\"startTime\":\"08:00\",\"endTime\":\"08:50\"}],\"courses\":[]}}";
  }

  private static String v2Json() {
    return "{\"schemaVersion\":2,\"timetable\":{\"name\":\"新课表\",\"startDate\":\"2026-09-07\",\"totalWeeks\":2,\"preset\":{\"name\":\"作息\",\"totalWeeks\":2,\"periods\":[{\"number\":1,\"startTime\":\"08:00\",\"endTime\":\"08:50\"}]},\"courses\":[]}}";
  }

  private static TimetableEntity timetable(long id, String name) {
    return new TimetableEntity(
        id, 7L, name, null, "2026-09-07", 20, 1, null, null, false, null, null, 1L, 1L);
  }

  private static final class RecordingCallback implements TimetableTransferController.Callback {
    List<TimetableTransferController.ExportCandidate> candidates = Collections.emptyList();
    TimetableTransferController.ExportFile export;
    TimetableJsonImportRepository.ImportPreview preview;
    Throwable error;
    TimetableTransferController.Operation errorOperation;
    TimetableTransferController.Operation cancelled;
    long importedId = -1L;

    @Override
    public void onExportCandidates(List<TimetableTransferController.ExportCandidate> candidates) {
      this.candidates = candidates;
    }

    @Override
    public void onExportReady(TimetableTransferController.ExportFile export) {
      this.export = export;
    }

    @Override
    public void onImportPreview(TimetableJsonImportRepository.ImportPreview preview) {
      this.preview = preview;
    }

    @Override
    public void onImportComplete(long timetableId) {
      importedId = timetableId;
    }

    @Override
    public void onCancelled(TimetableTransferController.Operation operation) {
      cancelled = operation;
    }

    @Override
    public void onError(TimetableTransferController.Operation operation, Throwable error) {
      errorOperation = operation;
      this.error = error;
    }

    boolean hasSuccess() {
      return export != null || preview != null || importedId >= 0L;
    }
  }
}
