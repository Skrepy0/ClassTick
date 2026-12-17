package com.skrepy.classtick.update;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import com.skrepy.classtick.AppExecutors;
import com.skrepy.classtick.R;
import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/** One lifecycle-bound owner; worker tasks retain only this owner, never a destroyed activity. */
public final class UpdateController implements DefaultLifecycleObserver {
  private static final AtomicBoolean OPERATION = new AtomicBoolean();
  private static final String STATE_KEY = "classtick.update";
  private final WeakReference<AppCompatActivity> owner;
  private final SharedPreferences preferences;
  private final UpdateRepository repository;
  private final ExecutorService executor = AppExecutors.newSerialExecutor();
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final UpdateCallbacks callbacks = new UpdateCallbacks();
  private final ActivityResultLauncher<Intent> permissionLauncher;
  private volatile boolean closed;
  private UpdateVersionSheet versionSheet;
  private final UpdateScreenState screenState = new UpdateScreenState();
  private UpdateRepository.Available availableUpdate;
  private String updateMessage = "";
  private String releaseNotes = "";
  private int accentColor;
  private Runnable retryAction = () -> check(false);
  private File pendingFile;
  private UpdateRelease pendingRelease;
  private boolean verifyingPending;
  private boolean awaitingPermission;

  public UpdateController(AppCompatActivity activity) {
    owner = new WeakReference<>(activity);
    preferences = activity.getSharedPreferences("updates", Context.MODE_PRIVATE);
    repository = new UpdateRepository(activity);
    accentColor = activity.getColor(R.color.settings_accent);
    permissionLauncher =
        activity.registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
              awaitingPermission = false;
              AppCompatActivity current = owner.get();
              if (current == null) return;
              if (current.getPackageManager().canRequestPackageInstalls()) {
                installPending();
              } else {
                clearPending();
                showFailure(R.string.update_permission_denied, () -> check(false));
              }
            });
    Bundle saved = activity.getSavedStateRegistry().consumeRestoredStateForKey(STATE_KEY);
    if (saved != null) {
      try {
        String filename = saved.getString("file", "");
        if (!filename.matches("update-[A-Za-z0-9-]+\\.apk"))
          throw new IOException("Invalid cache path");
        pendingFile = new File(new File(activity.getCacheDir(), "updates"), filename);
        pendingRelease =
            UpdateRelease.parse(
                new JSONObject(saved.getString("metadata", "")), saved.getString("tag", ""), "");
        awaitingPermission = saved.getBoolean("awaitingPermission", false);
      } catch (Exception invalidState) {
        clearPending();
      }
    }
    activity
        .getSavedStateRegistry()
        .registerSavedStateProvider(
            STATE_KEY,
            () -> {
              Bundle state = new Bundle();
              if (pendingFile != null && pendingRelease != null) {
                state.putString("file", pendingFile.getName());
                state.putString("metadata", metadata(pendingRelease).toString());
                state.putString("tag", pendingRelease.tag);
                state.putBoolean("awaitingPermission", awaitingPermission);
              }
              return state;
            });
    activity.getLifecycle().addObserver(this);
  }

  private static JSONObject metadata(UpdateRelease release) {
    JSONObject json = new JSONObject();
    try {
      json.put("versionName", release.versionName)
          .put("versionCode", release.versionCode)
          .put("minSdk", release.minSdk)
          .put("apkName", release.apkName)
          .put("size", release.size)
          .put("sha256", release.sha256);
    } catch (org.json.JSONException impossible) {
      throw new IllegalStateException(impossible);
    }
    return json;
  }

  public void setAccentColor(int accent) {
    if (accent != 0) accentColor = accent;
  }

  public void showVersionInformation() {
    AppCompatActivity activity = usableActivity();
    if (activity == null) return;
    if (versionSheet != null && versionSheet.isShowing()) {
      renderVersion();
      return;
    }
    String version = "—";
    try {
      version =
          activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
    } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
    }
    versionSheet =
        new UpdateVersionSheet(
            activity,
            version,
            accentColor,
            preferences.getBoolean("automatic", true),
            enabled -> preferences.edit().putBoolean("automatic", enabled).apply(),
            () -> {
              switch (screenState.action()) {
                case DOWNLOAD:
                  if (availableUpdate != null) download(availableUpdate);
                  break;
                case RETRY:
                  retryAction.run();
                  break;
                case SETTINGS:
                  openInstallSettings();
                  break;
                case CHECK:
                  check(false);
                  break;
                default:
                  break;
              }
            },
            () -> {
              versionSheet = null;
              if (screenState.phase() == UpdateScreenState.Phase.PERMISSION
                  && !awaitingPermission) {
                clearPending();
                screenState.checked(availableUpdate != null);
                updateMessage = activity.getString(R.string.update_ready);
              }
            });
    if (updateMessage.isEmpty()) updateMessage = activity.getString(R.string.update_ready);
    renderVersion();
    versionSheet.show();
  }

  private void renderVersion() {
    if (versionSheet != null) versionSheet.render(screenState, updateMessage, releaseNotes);
  }

  private void status(int message) {
    AppCompatActivity activity = owner.get();
    if (activity != null) updateMessage = activity.getString(message);
    renderVersion();
  }

  public void checkAutomatically() {
    long now = System.currentTimeMillis();
    if (UpdatePolicy.shouldCheck(
        preferences.getBoolean("automatic", true), preferences.getLong("lastCheck", 0), now))
      check(true);
  }

  public void check(boolean automatic) {
    if (closed || !OPERATION.compareAndSet(false, true)) {
      if (!automatic) status(R.string.update_busy);
      return;
    }
    if (automatic) preferences.edit().putLong("lastCheck", System.currentTimeMillis()).apply();
    screenState.checking();
    status(R.string.update_checking);
    executor.execute(
        () -> {
          try {
            UpdateRepository.Available available = repository.check();
            post(
                () -> {
                  if (available == null) {
                    availableUpdate = null;
                    releaseNotes = "";
                    screenState.checked(false);
                    status(R.string.update_current);
                  } else offer(available);
                });
          } catch (Exception error) {
            post(
                () -> {
                  if (!automatic) showFailure(R.string.update_check_failed, () -> check(false));
                  else {
                    screenState.failed();
                    retryAction = () -> check(false);
                    status(R.string.update_check_failed);
                  }
                });
          } finally {
            OPERATION.set(false);
          }
        });
  }

  private void offer(UpdateRepository.Available available) {
    AppCompatActivity activity = usableActivity();
    if (activity == null) return;
    availableUpdate = available;
    screenState.checked(true);
    updateMessage = activity.getString(R.string.update_available, available.release.versionName);
    releaseNotes =
        available.release.notes.isEmpty()
            ? activity.getString(R.string.update_no_notes)
            : available.release.notes;
    showVersionInformation();
    renderVersion();
  }

  private void download(UpdateRepository.Available available) {
    AppCompatActivity activity = usableActivity();
    if (activity == null) return;
    if (!OPERATION.compareAndSet(false, true)) {
      status(R.string.update_busy);
      return;
    }
    screenState.downloading(0);
    status(R.string.update_downloading);
    showVersionInformation();
    executor.execute(
        () -> {
          try {
            File file =
                repository.download(
                    available,
                    percent ->
                        post(
                            () -> {
                              screenState.downloading(percent);
                              renderVersion();
                            }));
            if (closed) {
              file.delete();
              return;
            }
            post(
                () -> {
                  pendingFile = file;
                  pendingRelease = available.release;
                  screenState.downloading(100);
                  status(R.string.update_download_complete);
                  requestInstall();
                },
                () -> file.delete());
          } catch (Exception error) {
            post(
                () -> {
                  showFailure(downloadErrorMessage(error), () -> download(available));
                });
          } finally {
            OPERATION.set(false);
          }
        });
  }

  private void requestInstall() {
    AppCompatActivity activity = usableActivity();
    if (activity == null) return;
    if (activity.getPackageManager().canRequestPackageInstalls()) {
      installPending();
      return;
    }
    screenState.permission();
    status(R.string.update_install_permission_message);
    showVersionInformation();
  }

  private void openInstallSettings() {
    AppCompatActivity activity = usableActivity();
    if (activity == null || pendingFile == null) return;
    try {
      awaitingPermission = true;
      permissionLauncher.launch(
          new Intent(
              Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
              Uri.parse("package:" + activity.getPackageName())));
    } catch (ActivityNotFoundException error) {
      awaitingPermission = false;
      clearPending();
      showFailure(R.string.update_installer_failed, () -> check(false));
    }
  }

  private void installPending() {
    if (closed || verifyingPending || pendingFile == null || pendingRelease == null) return;
    verifyingPending = true;
    screenState.downloading(100);
    status(R.string.update_download_complete);
    File file = pendingFile;
    UpdateRelease release = pendingRelease;
    executor.execute(
        () -> {
          try {
            release.verify(file);
            repository.verifyPackage(file, release.versionCode);
            post(
                () -> {
                  verifyingPending = false;
                  AppCompatActivity activity = usableActivity();
                  if (activity == null) return;
                  // Consume pending state before opening the installer: onResume must not loop.
                  pendingFile = null;
                  pendingRelease = null;
                  screenState.checked(false);
                  status(R.string.update_download_complete);
                  try {
                    Uri uri =
                        FileProvider.getUriForFile(
                            activity, activity.getPackageName() + ".updates", file);
                    activity.startActivity(
                        new Intent(Intent.ACTION_VIEW)
                            .setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                  } catch (ActivityNotFoundException | SecurityException error) {
                    file.delete();
                    showMessage(R.string.update_installer_failed);
                  }
                });
          } catch (Exception error) {
            post(
                () -> {
                  verifyingPending = false;
                  clearPending();
                  showFailure(downloadErrorMessage(error), () -> check(false));
                });
          }
        });
  }

  @Override
  public void onResume(@NonNull LifecycleOwner source) {
    callbacks.resume();
    AppCompatActivity activity = usableActivity();
    // A restored permission request may return through the activity-result callback.
    // The callback consumes the pending state, including after process recreation.
    if (activity != null && pendingFile != null && !verifyingPending) {
      if (activity.getPackageManager().canRequestPackageInstalls()) installPending();
      else if (!awaitingPermission) requestInstall();
    }
  }

  @Override
  public void onPause(@NonNull LifecycleOwner source) {
    callbacks.pause();
  }

  private void showFailure(int message, Runnable retry) {
    AppCompatActivity activity = usableActivity();
    if (activity == null) return;
    screenState.failed();
    retryAction = retry;
    status(message);
    showVersionInformation();
  }

  static int downloadErrorMessage(Throwable error) {
    return error instanceof UpdateSignatureException
        ? R.string.update_signature_mismatch
        : R.string.update_download_failed;
  }

  private AppCompatActivity usableActivity() {
    AppCompatActivity activity = owner.get();
    return closed
            || activity == null
            || activity.isFinishing()
            || activity.isDestroyed()
            || !activity.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)
        ? null
        : activity;
  }

  private void post(Runnable action) {
    post(action, () -> {});
  }

  private void post(Runnable action, Runnable discard) {
    // Always enqueue even after destruction so resource-bearing completions are disposed.
    handler.post(() -> callbacks.enqueue(action, discard));
  }

  private void showMessage(int message) {
    AppCompatActivity activity = owner.get();
    if (!closed && activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
      status(message);
      if (versionSheet == null) showVersionInformation();
    }
  }

  private void clearPending() {
    if (pendingFile != null) pendingFile.delete();
    pendingFile = null;
    pendingRelease = null;
    awaitingPermission = false;
  }

  @Override
  public void onDestroy(@NonNull LifecycleOwner source) {
    closed = true;
    repository.cancel();
    // Drain cancelled queued tasks so their finally blocks release OPERATION.
    executor.shutdown();
    callbacks.close();
    if (versionSheet != null) versionSheet.dismiss();
    owner.clear();
  }
}
