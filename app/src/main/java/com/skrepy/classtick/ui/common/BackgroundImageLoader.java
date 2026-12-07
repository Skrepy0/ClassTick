package com.skrepy.classtick.ui.common;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import com.skrepy.classtick.AppExecutors;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;

/** Screen-sized decoding that releases images while the owning screen is stopped. */
public final class BackgroundImageLoader implements AutoCloseable, DefaultLifecycleObserver {
  private static final int MAX_DIMENSION = 2048;
  private final Context context;
  private final WeakReference<ImageView> target;
  private final Lifecycle lifecycle;
  private final Handler mainHandler = new Handler(Looper.getMainLooper());
  private final ThreadPoolExecutor executor = AppExecutors.newSerialExecutor();
  private volatile int generation;
  @Nullable private volatile String loadedKey;
  @Nullable private String requestedUri;
  @Nullable private Future<?> pending;
  private boolean stopped;
  private boolean closed;

  public BackgroundImageLoader(ImageView target, LifecycleOwner owner) {
    this.context = target.getContext().getApplicationContext();
    this.target = new WeakReference<>(target);
    this.lifecycle = owner.getLifecycle();
    this.stopped = !lifecycle.getCurrentState().isAtLeast(Lifecycle.State.STARTED);
    lifecycle.addObserver(this);
  }

  /**
   * Called on the UI thread. Repeated requests reuse the displayed image if the file is unchanged.
   */
  public void load(@Nullable String uriString) {
    if (closed) return;
    ImageView image = target.get();
    if (image == null) return;
    if (stopped) {
      requestedUri = uriString;
      return;
    }
    if (uriString == null || uriString.trim().isEmpty()) {
      invalidate();
      image.setImageDrawable(null);
      image.setVisibility(View.GONE);
      return;
    }
    if (uriString.equals(requestedUri) && pending != null && !pending.isDone()) return;
    int request = ++generation;
    if (pending != null) pending.cancel(true);
    executor.purge();
    requestedUri = uriString;
    int width =
        image.getWidth() > 0
            ? image.getWidth()
            : context.getResources().getDisplayMetrics().widthPixels;
    int height =
        image.getHeight() > 0
            ? image.getHeight()
            : context.getResources().getDisplayMetrics().heightPixels;
    pending =
        executor.submit(
            () -> {
              try {
                Uri uri = Uri.parse(uriString);
                String key = uriString + "|" + width + "|" + height;
                if ("file".equals(uri.getScheme()) && uri.getPath() != null) {
                  File source = new File(uri.getPath());
                  key += "|" + source.lastModified() + "|" + source.length();
                }
                if (request != generation || key.equals(loadedKey)) return;
                Bitmap bitmap = decode(uri, width, height);
                if (bitmap == null) throw new IOException("Image could not be decoded");
                if (request != generation) {
                  bitmap.recycle();
                  return;
                }
                String decodedKey = key;
                mainHandler.post(
                    () -> {
                      if (request != generation) {
                        bitmap.recycle();
                        return;
                      }
                      ImageView current = target.get();
                      if (current == null) {
                        bitmap.recycle();
                        return;
                      }
                      loadedKey = decodedKey;
                      current.setImageBitmap(bitmap);
                      current.setVisibility(View.VISIBLE);
                    });
              } catch (IOException | RuntimeException error) {
                if (request != generation) return;
                Log.w("BackgroundImageLoader", "Unable to load timetable background", error);
                mainHandler.post(
                    () -> {
                      if (request != generation) return;
                      loadedKey = null;
                      ImageView current = target.get();
                      if (current != null) {
                        current.setImageDrawable(null);
                        current.setVisibility(View.GONE);
                      }
                    });
              }
            });
  }

  /** Call when replacing a file at the same URI, including while a decode is in flight. */
  public void invalidate() {
    generation++;
    loadedKey = null;
    requestedUri = null;
    if (pending != null) pending.cancel(true);
    executor.purge();
  }

  @Override
  public void onStart(LifecycleOwner owner) {
    if (closed) return;
    stopped = false;
    load(requestedUri);
  }

  @Override
  public void onStop(LifecycleOwner owner) {
    stopped = true;
    String uri = requestedUri;
    invalidate();
    requestedUri = uri;
    ImageView image = target.get();
    if (image != null) {
      image.setImageDrawable(null);
      image.setVisibility(View.GONE);
    }
  }

  @Override
  public void onDestroy(LifecycleOwner owner) {
    close();
  }

  @Nullable
  private Bitmap decode(Uri uri, int width, int height) throws IOException {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      return ImageDecoder.decodeBitmap(
          ImageDecoder.createSource(context.getContentResolver(), uri),
          (decoder, info, source) -> {
            int[] size =
                targetSize(info.getSize().getWidth(), info.getSize().getHeight(), width, height);
            decoder.setTargetSize(size[0], size[1]);
          });
    }
    BitmapFactory.Options options = new BitmapFactory.Options();
    options.inJustDecodeBounds = true;
    try (InputStream input = context.getContentResolver().openInputStream(uri)) {
      if (input == null) throw new IOException("Image is unavailable");
      BitmapFactory.decodeStream(input, null, options);
    }
    int[] size = targetSize(options.outWidth, options.outHeight, width, height);
    options.inSampleSize = 1;
    while (options.inSampleSize < (1 << 30)
        && ((long) options.outWidth > (long) size[0] * options.inSampleSize
            || (long) options.outHeight > (long) size[1] * options.inSampleSize)) {
      options.inSampleSize *= 2;
    }
    options.inJustDecodeBounds = false;
    try (InputStream input = context.getContentResolver().openInputStream(uri)) {
      if (input == null) throw new IOException("Image is unavailable");
      return BitmapFactory.decodeStream(input, null, options);
    }
  }

  static int[] targetSize(int sourceWidth, int sourceHeight, int width, int height) {
    if (sourceWidth <= 0 || sourceHeight <= 0) {
      throw new IllegalArgumentException("Invalid image dimensions");
    }
    // Keep enough detail for centerCrop where possible, but cap the entire allocation,
    // including very wide panoramas. Never upscale a small source during decoding.
    double coverScale =
        Math.max(
            Math.max(1, width) / (double) sourceWidth, Math.max(1, height) / (double) sourceHeight);
    double scale =
        Math.min(
            1d, Math.min(coverScale, MAX_DIMENSION / (double) Math.max(sourceWidth, sourceHeight)));
    return new int[] {
      Math.max(1, (int) (sourceWidth * scale)), Math.max(1, (int) (sourceHeight * scale))
    };
  }

  @Override
  public void close() {
    if (closed) return;
    closed = true;
    lifecycle.removeObserver(this);
    invalidate();
    executor.shutdownNow();
    ImageView image = target.get();
    if (image != null) image.setImageDrawable(null);
    target.clear();
  }
}
