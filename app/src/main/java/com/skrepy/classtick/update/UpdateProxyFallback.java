package com.skrepy.classtick.update;

import java.io.IOException;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Retries an entire public update request, never a partial response, on another route. */
final class UpdateProxyFallback {
  interface Request<T> {
    T run(Proxy proxy) throws IOException;
  }

  interface Guard {
    void check() throws IOException;
  }

  static class HttpFailure extends IOException {
    final int status;

    HttpFailure(int status) {
      super("Update server HTTP " + status);
      this.status = status;
    }
  }

  static <T> T execute(URL url, Request<T> request, Guard guard) throws IOException {
    return execute(url, ProxySelector.getDefault(), request, guard);
  }

  static <T> T execute(URL url, ProxySelector selector, Request<T> request, Guard guard)
      throws IOException {
    List<Proxy> routes = new ArrayList<>();
    try {
      List<Proxy> selected = selector == null ? null : selector.select(url.toURI());
      if (selected != null) {
        for (Proxy route : selected) {
          if (route != null && !routes.contains(route)) routes.add(route);
          if (routes.size() == 3) break;
        }
      }
    } catch (URISyntaxException invalidUrl) {
      throw new IOException(invalidUrl);
    }
    if (!routes.contains(Proxy.NO_PROXY)) routes.add(Proxy.NO_PROXY);
    IOException last = null;
    for (Proxy route : routes) {
      guard.check();
      try {
        return request.run(route);
      } catch (IOException error) {
        guard.check();
        if (error instanceof UpdateSignatureException) throw error;
        if (error instanceof HttpFailure) {
          int code = ((HttpFailure) error).status;
          if (code != 407 && code != 502 && code != 503 && code != 504) throw error;
        }
        if (last != null) error.addSuppressed(last);
        last = error;
      }
    }
    throw last == null ? new IOException("No update route available") : last;
  }

  private UpdateProxyFallback() {}
}
