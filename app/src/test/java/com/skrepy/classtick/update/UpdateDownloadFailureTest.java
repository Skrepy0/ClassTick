package com.skrepy.classtick.update;

import static org.junit.Assert.*;

import com.skrepy.classtick.R;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.URL;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class UpdateDownloadFailureTest {
  @Test
  public void reportsSignatureMismatchSeparatelyFromNetworkFailures() {
    assertEquals(
        R.string.update_signature_mismatch,
        UpdateController.downloadErrorMessage(new UpdateSignatureException()));
    assertEquals(
        R.string.update_download_failed,
        UpdateController.downloadErrorMessage(new IOException("Network unavailable")));
  }

  @Test
  public void signingMismatchDoesNotRedownloadThroughAnotherRoute() throws Exception {
    Proxy proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", 7890));
    ProxySelector selector =
        new ProxySelector() {
          @Override
          public List<Proxy> select(URI uri) {
            return Collections.singletonList(proxy);
          }

          @Override
          public void connectFailed(URI uri, SocketAddress address, IOException error) {}
        };
    AtomicInteger attempts = new AtomicInteger();
    assertThrows(
        UpdateSignatureException.class,
        () ->
            UpdateProxyFallback.execute(
                new URL(
                    "https://github.com/Skrepy0/ClassTick/releases/latest/download/update.json"),
                selector,
                route -> {
                  attempts.incrementAndGet();
                  throw new UpdateSignatureException();
                },
                () -> {}));
    assertEquals(1, attempts.get());
  }
}
