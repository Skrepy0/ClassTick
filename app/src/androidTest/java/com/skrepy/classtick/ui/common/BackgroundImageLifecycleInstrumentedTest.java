package com.skrepy.classtick.ui.common;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.util.Log;
import android.widget.ImageView;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class BackgroundImageLifecycleInstrumentedTest {
  @Test
  public void stoppedScreenReleasesItsImageAndDefersDecodingUntilStarted() throws Exception {
    Context context = ApplicationProvider.getApplicationContext();
    File photo = File.createTempFile("background-lifecycle-", ".png", context.getCacheDir());
    Bitmap fixture = Bitmap.createBitmap(2048, 1536, Bitmap.Config.ARGB_8888);
    try (FileOutputStream output = new FileOutputStream(photo)) {
      assertTrue(fixture.compress(Bitmap.CompressFormat.PNG, 100, output));
    } finally {
      fixture.recycle();
    }
    TestScreen screen = new TestScreen();
    RecordingImageView[] image = new RecordingImageView[1];
    BackgroundImageLoader[] loader = new BackgroundImageLoader[1];
    String uri = Uri.fromFile(photo).toString();
    try {
      onMain(
          () -> {
            screen.lifecycle.setCurrentState(Lifecycle.State.CREATED);
            image[0] = new RecordingImageView(context);
            loader[0] = new BackgroundImageLoader(image[0], screen);
            loader[0].load(uri);
            assertNull(image[0].getDrawable());
            screen.lifecycle.setCurrentState(Lifecycle.State.STARTED);
          });
      assertTrue(image[0].decoded.await(5, TimeUnit.SECONDS));
      onMain(
          () -> {
            assertNotNull(image[0].getDrawable());
            int displayedBytes =
                ((BitmapDrawable) image[0].getDrawable()).getBitmap().getAllocationByteCount();
            screen.lifecycle.setCurrentState(Lifecycle.State.CREATED);
            assertNull(image[0].getDrawable());
            Log.i(
                "BackgroundResourcesTest",
                "Stopped screen drawable bitmap bytes: " + displayedBytes + " -> 0");
            image[0].decoded = new CountDownLatch(1);
            // Settings callbacks can still arrive after a screen stops.
            loader[0].load(uri);
          });
      InstrumentationRegistry.getInstrumentation().waitForIdleSync();
      onMain(
          () -> {
            assertNull(image[0].getDrawable());
            screen.lifecycle.setCurrentState(Lifecycle.State.STARTED);
          });
      assertTrue(image[0].decoded.await(5, TimeUnit.SECONDS));
      onMain(
          () -> {
            assertNotNull(image[0].getDrawable());
            screen.lifecycle.setCurrentState(Lifecycle.State.DESTROYED);
            assertNull(image[0].getDrawable());
            loader[0].load(uri);
            assertNull(image[0].getDrawable());
          });
    } finally {
      onMain(
          () -> {
            if (loader[0] != null) loader[0].close();
          });
      photo.delete();
    }
  }

  private static void onMain(Runnable action) {
    InstrumentationRegistry.getInstrumentation().runOnMainSync(action);
  }

  private static final class TestScreen implements LifecycleOwner {
    final LifecycleRegistry lifecycle = new LifecycleRegistry(this);

    @Override
    public Lifecycle getLifecycle() {
      return lifecycle;
    }
  }

  private static final class RecordingImageView extends ImageView {
    CountDownLatch decoded = new CountDownLatch(1);

    RecordingImageView(Context context) {
      super(context);
    }

    @Override
    public void setImageBitmap(Bitmap bitmap) {
      super.setImageBitmap(bitmap);
      decoded.countDown();
    }
  }
}
