package com.skrepy.classtick.update;

import java.io.IOException;

/** A different signing identity cannot be repaired by changing the network route. */
final class UpdateSignatureException extends IOException {
  UpdateSignatureException() {
    super("APK signing certificate mismatch");
  }
}
