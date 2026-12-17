package com.skrepy.classtick.update;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import org.json.JSONObject;
import org.junit.Test;

public class UpdateReleaseTest {
  private JSONObject metadata() throws Exception {
    return new JSONObject(
        "{\"versionName\":\"1.1\",\"versionCode\":2,\"minSdk\":26,"
            + "\"apkName\":\"ClassTick.apk\",\"size\":3,\"sha256\":"
            + "\"ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad\"}");
  }

  @Test
  public void comparesNumericVersionAndMinimumSdk() throws Exception {
    UpdateRelease release = UpdateRelease.parse(metadata(), "v1.1", "notes");
    assertTrue(release.isNewerThan(1, 26));
    assertFalse(release.isNewerThan(2, 26));
    assertFalse(release.isNewerThan(3, 26));
    assertFalse(release.isNewerThan(1, 25));
  }

  @Test
  public void rejectsMalformedAndPathMetadata() throws Exception {
    assertThrows(
        Exception.class,
        () -> UpdateRelease.parse(metadata().put("apkName", "../bad.apk"), "v1.1", ""));
    assertThrows(
        Exception.class, () -> UpdateRelease.parse(metadata().put("sha256", "oops"), "v1.1", ""));
    assertThrows(Exception.class, () -> UpdateRelease.parse(metadata().put("size", 0), "v1.1", ""));
    assertThrows(Exception.class, () -> UpdateRelease.parse(metadata(), "v9.0", ""));
  }

  @Test
  public void verifiesSizeAndDigestAndRejectsPartialFile() throws Exception {
    UpdateRelease release = UpdateRelease.parse(metadata(), "v1.1", "");
    File file = File.createTempFile("update", ".apk");
    try {
      Files.write(file.toPath(), new byte[] {97, 98, 99});
      release.verify(file);
      Files.write(file.toPath(), new byte[] {97, 98, 100});
      assertThrows(Exception.class, () -> release.verify(file));
      Files.write(file.toPath(), new byte[] {97});
      assertThrows(Exception.class, () -> release.verify(file));
    } finally {
      file.delete();
    }
  }

  @Test
  public void automaticChecksAreDailyAndHandleClockRollback() {
    assertTrue(UpdatePolicy.shouldCheck(true, 0, 100));
    assertFalse(UpdatePolicy.shouldCheck(false, 0, 100));
    assertFalse(UpdatePolicy.shouldCheck(true, 100, 101));
    assertTrue(UpdatePolicy.shouldCheck(true, 100, 100 + 86400000L));
    assertTrue(UpdatePolicy.shouldCheck(true, 100, 50));
  }

  @Test
  public void readsReleaseMetadataWithoutGithubApiResponse() throws Exception {
    UpdateRelease release =
        UpdateRelease.parse(
            metadata().put("releaseNotes", "## Changelog\n\n- **Fix** update checks."));
    assertEquals("v1.1", release.tag);
    assertEquals("## Changelog\n\n- **Fix** update checks.", release.notes);
    assertEquals(
        "https://github.com/Skrepy0/ClassTick/releases/download/v1.1/ClassTick.apk",
        release.apkUrl());
    assertEquals(
        "https://github.com/Skrepy0/ClassTick/releases/latest/download/update.json",
        UpdateRepository.METADATA_URL);
  }

  @Test
  public void acceptsExistingMetadataWithoutReleaseNotes() throws Exception {
    assertEquals("", UpdateRelease.parse(metadata()).notes);
  }

  @Test
  public void rejectsMismatchedTagAndNonTextReleaseNotes() throws Exception {
    assertThrows(Exception.class, () -> UpdateRelease.parse(metadata().put("tag", "v9.0")));
    assertThrows(
        Exception.class,
        () -> UpdateRelease.parse(metadata().put("releaseNotes", new JSONObject())));
    assertThrows(
        Exception.class,
        () -> UpdateRelease.parse(metadata().put("releaseNotes", "a".repeat(65537))));
  }
}
