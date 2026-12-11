package com.skrepy.classtick.update;

import static org.junit.Assert.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class UpdateProxyFallbackTest {
  private final Proxy proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", 7890));
  private final URL target;

  public UpdateProxyFallbackTest() throws Exception {
    target = new URL("https://api.github.com/repos/Skrepy0/ClassTick/releases/latest");
  }

  private ProxySelector selector(Proxy route) {
    return new ProxySelector() {
      @Override
      public List<Proxy> select(URI uri) {
        return Collections.singletonList(route);
      }

      @Override
      public void connectFailed(URI uri, SocketAddress address, IOException error) {}
    };
  }

  @Test
  public void brokenSystemProxyFallsBackToDirect() throws Exception {
    List<Proxy> attempts = new ArrayList<>();
    String result =
        UpdateProxyFallback.execute(
            target,
            selector(proxy),
            route -> {
              attempts.add(route);
              if (route.type() != Proxy.Type.DIRECT)
                throw new SocketTimeoutException("Proxy tunnel timeout");
              return "release";
            },
            () -> {});
    assertEquals("release", result);
    assertEquals(java.util.Arrays.asList(proxy, Proxy.NO_PROXY), attempts);
  }

  @Test
  public void successfulProxyNeverBypassesIt() throws Exception {
    List<Proxy> attempts = new ArrayList<>();
    assertEquals(
        "proxied",
        UpdateProxyFallback.execute(
            target,
            selector(proxy),
            route -> {
              attempts.add(route);
              return "proxied";
            },
            () -> {}));
    assertEquals(Collections.singletonList(proxy), attempts);
  }

  @Test
  public void proxyAuthenticationAndGatewayErrorsCanUseDirect() throws Exception {
    for (int code : new int[] {407, 502, 503, 504}) {
      assertEquals(
          "direct",
          UpdateProxyFallback.execute(
              target,
              selector(proxy),
              route -> {
                if (route.type() != Proxy.Type.DIRECT)
                  throw new UpdateProxyFallback.HttpFailure(code);
                return "direct";
              },
              () -> {}));
    }
  }

  @Test
  public void repositoryErrorsAreNotRetriedAsProxyFailures() throws Exception {
    for (int code : new int[] {403, 404, 429}) {
      List<Proxy> attempts = new ArrayList<>();
      UpdateProxyFallback.HttpFailure error =
          assertThrows(
              UpdateProxyFallback.HttpFailure.class,
              () ->
                  UpdateProxyFallback.execute(
                      target,
                      selector(proxy),
                      route -> {
                        attempts.add(route);
                        throw new UpdateProxyFallback.HttpFailure(code);
                      },
                      () -> {}));
      assertEquals(code, error.status);
      assertEquals(1, attempts.size());
    }
  }

  @Test
  public void interruptedResponseBodyCanRetryWholeRequestDirectly() throws Exception {
    assertEquals(
        "complete",
        UpdateProxyFallback.execute(
            target,
            selector(proxy),
            route -> {
              if (route.type() != Proxy.Type.DIRECT)
                throw new IOException("Truncated proxy response");
              return "complete";
            },
            () -> {}));
  }

  @Test
  public void noProxyDoesNotDuplicateFailedRequests() {
    List<Proxy> attempts = new ArrayList<>();
    assertThrows(
        IOException.class,
        () ->
            UpdateProxyFallback.execute(
                target,
                selector(Proxy.NO_PROXY),
                route -> {
                  attempts.add(route);
                  throw new IOException("Offline");
                },
                () -> {}));
    assertEquals(Collections.singletonList(Proxy.NO_PROXY), attempts);
  }

  @Test
  public void cancellationPreventsFallback() {
    List<Proxy> attempts = new ArrayList<>();
    assertThrows(
        IOException.class,
        () ->
            UpdateProxyFallback.execute(
                target,
                selector(proxy),
                route -> {
                  attempts.add(route);
                  throw new IOException("Disconnected");
                },
                () -> {
                  if (!attempts.isEmpty()) throw new IOException("Cancelled");
                }));
    assertEquals(1, attempts.size());
  }
}
