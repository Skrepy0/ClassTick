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
  public void rejectsDraftsMissingAssetsAndUntrustedUrls() throws Exception {
    JSONObject json = new JSONObject("{\"draft\":true,\"prerelease\":false}");
    assertThrows(Exception.class, () -> UpdateRepository.assetUrl(json, "update.json"));
    json.put("draft", false).put("tag_name", "v1.1").put("assets", new org.json.JSONArray());
    assertThrows(Exception.class, () -> UpdateRepository.assetUrl(json, "update.json"));
    json.getJSONArray("assets")
        .put(
            new JSONObject()
                .put("name", "update.json")
                .put("browser_download_url", "https://evil.example/update.json")
                .put("state", "uploaded"));
    assertThrows(Exception.class, () -> UpdateRepository.assetUrl(json, "update.json"));
    json.getJSONArray("assets")
        .getJSONObject(0)
        .put(
            "browser_download_url",
            "https://github.com/Skrepy0/ClassTick/releases/download/v1.1/update.json");
    assertEquals(
        "https://github.com/Skrepy0/ClassTick/releases/download/v1.1/update.json",
        UpdateRepository.assetUrl(json, "update.json"));
    json.put("prerelease", true);
    assertThrows(Exception.class, () -> UpdateRepository.assetUrl(json, "update.json"));
  }
}
