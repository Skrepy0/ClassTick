package com.skrepy.classtick.update;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

public final class UpdateRelease {
  public static final long MAX_APK_SIZE = 256L * 1024 * 1024;
  public final String versionName;
  public final int versionCode;
  public final int minSdk;
  public final String apkName;
  public final long size;
  public final String sha256;
  public final String notes;
  public final String tag;

  private UpdateRelease(JSONObject json, String tag, String notes) throws JSONException {
    versionName = json.getString("versionName");
    versionCode = json.getInt("versionCode");
    minSdk = json.getInt("minSdk");
    apkName = json.getString("apkName");
    size = json.getLong("size");
    sha256 = json.getString("sha256").toLowerCase(Locale.ROOT);
    this.tag = tag;
    this.notes = notes;
  }

  public static UpdateRelease parse(JSONObject json, String tag, String notes)
      throws JSONException, IOException {
    UpdateRelease release = new UpdateRelease(json, tag, notes);
    if (!release.versionName.matches("\\d+\\.\\d+(?:\\.\\d+)?")
        || !tag.equals("v" + release.versionName)
        || release.versionCode < 1
        || release.minSdk < 26
        || !release.apkName.matches("[A-Za-z0-9._-]+\\.apk")
        || release.size < 1
        || release.size > MAX_APK_SIZE
        || !release.sha256.matches("[a-f0-9]{64}")) {
      throw new IOException("Invalid release metadata");
    }
    return release;
  }

  public boolean isNewerThan(long installedCode, int sdk) {
    return versionCode > installedCode && minSdk <= sdk;
  }

  public void verify(File file) throws IOException {
    if (file.length() != size) throw new IOException("APK size mismatch");
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      try (FileInputStream input = new FileInputStream(file)) {
        byte[] buffer = new byte[32768];
        int count;
        while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
      }
      StringBuilder actual = new StringBuilder();
      for (byte value : digest.digest())
        actual.append(String.format(Locale.ROOT, "%02x", value & 255));
      if (!sha256.equals(actual.toString())) throw new IOException("APK checksum mismatch");
    } catch (NoSuchAlgorithmException exception) {
      throw new IOException(exception);
    }
  }
}
