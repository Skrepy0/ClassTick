package com.skrepy.classtick.update;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.method.LinkMovementMethod;
import android.widget.TextView;
import androidx.annotation.NonNull;
import io.noties.markwon.AbstractMarkwonPlugin;
import io.noties.markwon.Markwon;
import io.noties.markwon.MarkwonConfiguration;
import io.noties.markwon.core.MarkwonTheme;

/** CommonMark rendered to native spans; no WebView, script execution, or remote images. */
final class ReleaseNotesRenderer {
  private final Markwon markwon;

  ReleaseNotesRenderer(Context context, int accent) {
    markwon =
        Markwon.builder(context.getApplicationContext())
            .usePlugin(
                new AbstractMarkwonPlugin() {
                  @Override
                  public void configureTheme(@NonNull MarkwonTheme.Builder builder) {
                    builder
                        .linkColor(accent)
                        .headingBreakHeight(0)
                        .headingTextSizeMultipliers(
                            new float[] {1.4f, 1.25f, 1.15f, 1.08f, 1f, 1f});
                  }

                  @Override
                  public void configureConfiguration(
                      @NonNull MarkwonConfiguration.Builder builder) {
                    builder.linkResolver(
                        (view, link) -> {
                          Uri uri = Uri.parse(link);
                          String scheme = uri.getScheme();
                          if (uri.getHost() == null
                              || uri.getUserInfo() != null
                              || !("https".equalsIgnoreCase(scheme)
                                  || "http".equalsIgnoreCase(scheme))) return;
                          try {
                            view.getContext()
                                .startActivity(
                                    new Intent(Intent.ACTION_VIEW, uri)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                          } catch (ActivityNotFoundException | SecurityException ignored) {
                            // Reading release notes remains usable without an installed web
                            // browser.
                          }
                        });
                  }
                })
            .build();
  }

  void render(TextView view, String markdown) {
    // Selectable TextViews otherwise keep ArrowKeyMovementMethod, making links inert.
    view.setMovementMethod(LinkMovementMethod.getInstance());
    markwon.setMarkdown(view, markdown);
  }
}
