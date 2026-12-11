package com.skrepy.classtick.update;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Blocking IO; callers must use a worker thread. Never accepts arbitrary update origins. */
public final class UpdateRepository {
  private static final String API =
      "https://api.github.com/repos/Skrepy0/ClassTick/releases/latest";
  private static final String DOWNLOAD = "https://github.com/Skrepy0/ClassTick/releases/download/";
  private final Context context;
  private volatile boolean cancelled;
  private volatile HttpURLConnection active;

  public interface Progress {
    void update(int percent);
  }

  public static final class Available {
    public final UpdateRelease release;
    public final String apkUrl;

    Available(UpdateRelease release, String apkUrl) {
      this.release = release;
      this.apkUrl = apkUrl;
    }
  }

  public UpdateRepository(Context context) {
    this.context = context.getApplicationContext();
  }

  public Available check() throws IOException, JSONException, PackageManager.NameNotFoundException {
    JSONObject github;
    try {
      github = new JSONObject(readText(API, 1024 * 1024));
    } catch (NoReleaseException noRelease) {
      return null;
    }
    String metadataUrl = assetUrl(github, "update.json");
    UpdateRelease release =
        UpdateRelease.parse(
            new JSONObject(readText(metadataUrl, 65536)),
            github.getString("tag_name"),
            github.optString("body", ""));
    String apkUrl = assetUrl(github, release.apkName);
    PackageInfo installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
    long installedCode =
        Build.VERSION.SDK_INT >= 28 ? installed.getLongVersionCode() : installed.versionCode;
    return release.isNewerThan(installedCode, Build.VERSION.SDK_INT)
        ? new Available(release, apkUrl)
        : null;
  }

  public static String assetUrl(JSONObject github, String name) throws IOException, JSONException {
    if (github.getBoolean("draft") || github.getBoolean("prerelease")) {
      throw new IOException("Not a stable release");
    }
    String tag = github.getString("tag_name");
    if (!tag.matches("v\\d+\\.\\d+(?:\\.\\d+)?")) throw new IOException("Invalid release tag");
    JSONArray assets = github.getJSONArray("assets");
    String found = null;
    for (int i = 0; i < assets.length(); i++) {
      JSONObject asset = assets.getJSONObject(i);
      if (name.equals(asset.getString("name"))) {
        String url = asset.getString("browser_download_url");
        if (found != null
            || !"uploaded".equals(asset.getString("state"))
            || !url.equals(DOWNLOAD + tag + "/" + name)) {
          throw new IOException("Invalid release asset");
        }
        found = url;
      }
    }
    if (found == null) throw new IOException("Release asset missing: " + name);
    return found;
  }

  public File download(Available available, Progress progress)
      throws IOException, PackageManager.NameNotFoundException {
    return UpdateProxyFallback.execute(
        new URL(available.apkUrl),
        route -> {
          try {
            return downloadOnRoute(available, progress, route);
          } catch (PackageManager.NameNotFoundException error) {
            throw new IOException(error);
          }
        },
        this::checkCancelled);
  }

  private File downloadOnRoute(Available available, Progress progress, Proxy route)
      throws IOException, PackageManager.NameNotFoundException {
    File directory = new File(context.getCacheDir(), "updates");
    if (!directory.isDirectory() && !directory.mkdirs())
      throw new IOException("Cannot create update cache");
    File file = File.createTempFile("update-", ".apk", directory);
    boolean complete = false;
    HttpURLConnection connection = null;
    try {
      connection = open(available.apkUrl, route);
      long expected = available.release.size;
      long received = 0;
      int previousPercent = -1;
      try (InputStream input = connection.getInputStream();
          FileOutputStream output = new FileOutputStream(file)) {
        byte[] buffer = new byte[32768];
        int count;
        while ((count = input.read(buffer)) != -1) {
          checkCancelled();
          received += count;
          if (received > expected) throw new IOException("APK exceeds expected size");
          output.write(buffer, 0, count);
          int percent = (int) (received * 100 / expected);
          if (percent != previousPercent) {
            progress.update(percent);
            previousPercent = percent;
          }
        }
      }
      available.release.verify(file);
      verifyPackage(file, available.release.versionCode);
      checkCancelled();
      complete = true;
      return file;
    } finally {
      if (connection != null) connection.disconnect();
      active = null;
      if (!complete) file.delete();
    }
  }

  public void verifyPackage(File file, long expectedCode)
      throws IOException, PackageManager.NameNotFoundException {
    PackageManager pm = context.getPackageManager();
    int flags =
        Build.VERSION.SDK_INT >= 28
            ? PackageManager.GET_SIGNING_CERTIFICATES
            : PackageManager.GET_SIGNATURES;
    PackageInfo archive = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags);
    PackageInfo installed = pm.getPackageInfo(context.getPackageName(), flags);
    if (archive == null || !context.getPackageName().equals(archive.packageName)) {
      throw new IOException("APK package mismatch");
    }
    long code = Build.VERSION.SDK_INT >= 28 ? archive.getLongVersionCode() : archive.versionCode;
    long current =
        Build.VERSION.SDK_INT >= 28 ? installed.getLongVersionCode() : installed.versionCode;
    if (code != expectedCode || code <= current) throw new IOException("APK version mismatch");
    Set<Signature> archiveSigners = signers(archive);
    if (archiveSigners.isEmpty() || !archiveSigners.equals(signers(installed))) {
      throw new IOException("APK signing certificate mismatch");
    }
  }

  private static Set<Signature> signers(PackageInfo info) {
    Signature[] values;
    if (Build.VERSION.SDK_INT >= 28) {
      values = info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
    } else {
      values = info.signatures;
    }
    Set<Signature> result = new HashSet<>();
    if (values != null) java.util.Collections.addAll(result, values);
    return result;
  }

  public void cancel() {
    cancelled = true;
    HttpURLConnection connection = active;
    if (connection != null) connection.disconnect();
  }

  private void checkCancelled() throws IOException {
    if (cancelled || Thread.currentThread().isInterrupted()) throw new IOException("Cancelled");
  }

  private String readText(String url, int limit) throws IOException {
    return UpdateProxyFallback.execute(
        new URL(url), route -> readTextOnRoute(url, limit, route), this::checkCancelled);
  }

  private String readTextOnRoute(String url, int limit, Proxy route) throws IOException {
    HttpURLConnection connection = open(url, route);
    try (InputStream input = connection.getInputStream();
        ByteArrayOutputStream output = new ByteArrayOutputStream()) {
      byte[] buffer = new byte[8192];
      int count;
      while ((count = input.read(buffer)) != -1) {
        checkCancelled();
        if (output.size() + count > limit) throw new IOException("Update response too large");
        output.write(buffer, 0, count);
      }
      return new String(output.toByteArray(), StandardCharsets.UTF_8);
    } finally {
      connection.disconnect();
      active = null;
    }
  }

  private HttpURLConnection open(String address, Proxy route) throws IOException {
    URL url = new URL(address);
    for (int redirects = 0; redirects < 6; redirects++) {
      checkCancelled();
      String host = url.getHost();
      if (!"https".equals(url.getProtocol())
          || url.getUserInfo() != null
          || (url.getPort() != -1 && url.getPort() != 443)
          || !(host.equals("api.github.com")
              || host.equals("github.com")
              || host.equals("release-assets.githubusercontent.com")
              || host.equals("objects.githubusercontent.com"))) {
        throw new IOException("Untrusted update URL");
      }
      HttpURLConnection connection = (HttpURLConnection) url.openConnection(route);
      active = connection;
      connection.setConnectTimeout(15000);
      connection.setReadTimeout(30000);
      connection.setInstanceFollowRedirects(false);
      connection.setRequestProperty("User-Agent", "ClassTick-Android");
      connection.setRequestProperty(
          "Accept", "application/vnd.github+json, application/octet-stream");
      int status;
      try {
        status = connection.getResponseCode();
      } catch (IOException error) {
        connection.disconnect();
        throw error;
      }
      if (status == 200) return connection;
      if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
        String location = connection.getHeaderField("Location");
        connection.disconnect();
        if (location == null) throw new IOException("Missing redirect location");
        url = new URL(url, location);
        continue;
      }
      connection.disconnect();
      if (status == 404 && API.equals(address)) throw new NoReleaseException();
      throw new UpdateProxyFallback.HttpFailure(status);
    }
    throw new IOException("Too many update redirects");
  }

  private static final class NoReleaseException extends UpdateProxyFallback.HttpFailure {
    NoReleaseException() {
      super(404);
    }
  }
}
