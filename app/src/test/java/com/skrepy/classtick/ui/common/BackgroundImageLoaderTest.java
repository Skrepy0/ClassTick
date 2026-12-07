package com.skrepy.classtick.ui.common;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BackgroundImageLoaderTest {
  @Test
  public void largePhotoHasBoundedDecodedPixelBudget() {
    int[] size = BackgroundImageLoader.targetSize(8000, 6000, 1080, 2400);
    assertArrayEquals(new int[] {2048, 1536}, size);
    long originalArgbBytes = 8000L * 6000 * 4;
    long decodedArgbBytes = (long) size[0] * size[1] * 4;
    assertTrue(decodedArgbBytes <= 16L * 1024 * 1024);
    assertTrue(decodedArgbBytes < originalArgbBytes / 10);
  }

  @Test
  public void previewKeepsEnoughDetailForCenterCrop() {
    assertArrayEquals(new int[] {400, 300}, BackgroundImageLoader.targetSize(3200, 2400, 400, 200));
  }

  @Test
  public void smallImagesAreNotUpscaledDuringDecoding() {
    assertArrayEquals(new int[] {100, 50}, BackgroundImageLoader.targetSize(100, 50, 1080, 2400));
  }

  @Test
  public void panoramaAndUnmeasuredViewCannotCreateUnboundedAllocations() {
    assertArrayEquals(
        new int[] {2048, 1}, BackgroundImageLoader.targetSize(Integer.MAX_VALUE, 1, 1080, 2400));
    assertArrayEquals(new int[] {1, 1}, BackgroundImageLoader.targetSize(1000, 1000, 0, 0));
  }

  @Test
  public void corruptDimensionsAreRejectedBeforeDecodingPixels() {
    assertThrows(
        IllegalArgumentException.class,
        () -> BackgroundImageLoader.targetSize(-1, 3000, 1080, 2400));
    assertThrows(
        IllegalArgumentException.class,
        () -> BackgroundImageLoader.targetSize(4000, 0, 1080, 2400));
  }
}
