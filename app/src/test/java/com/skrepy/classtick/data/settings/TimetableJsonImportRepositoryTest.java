package com.skrepy.classtick.data.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class TimetableJsonImportRepositoryTest {
  @Test
  public void usesTheVersionedImportContract() {
    assertEquals(1, TimetableJsonImportRepository.SUPPORTED_SCHEMA_VERSION);
  }

  @Test
  public void rejectsEmptyInputBeforeJsonParsing() {
    TimetableJsonImportRepository repository = new TimetableJsonImportRepository(null);
    assertThrows(TimetableJsonImportRepository.ImportException.class, () -> repository.parse(null));
    assertThrows(TimetableJsonImportRepository.ImportException.class, () -> repository.parse("  "));
  }
}
