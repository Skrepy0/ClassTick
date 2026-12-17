package com.skrepy.classtick.update;

import static org.junit.Assert.*;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.MetricAffectingSpan;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ReleaseNotesRendererTest {
  @Test
  public void rendersMarkdownAsNativeStyledText() {
    InstrumentationRegistry.getInstrumentation()
        .runOnMainSync(
            () -> {
              Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
              TextView text = new TextView(context);
              text.setTextIsSelectable(true);
              new ReleaseNotesRenderer(context, Color.BLUE)
                  .render(
                      text,
                      "## Changelog\n\n- **Fix** updates.\n\n[Details](https://github.com/Skrepy0/ClassTick)");
              assertTrue(text.getText() instanceof Spanned);
              assertTrue(text.getMovementMethod() instanceof LinkMovementMethod);
              Spanned content = (Spanned) text.getText();
              String plain = content.toString();
              assertTrue(plain.contains("Changelog"));
              assertTrue(plain.contains("Fix updates."));
              assertFalse(plain.contains("##"));
              assertFalse(plain.contains("**"));
              assertFalse(plain.contains("[Details]"));
              assertTrue(content.getSpans(0, content.length(), LeadingMarginSpan.class).length > 0);
              assertEquals(1, content.getSpans(0, content.length(), ClickableSpan.class).length);
              int start = plain.indexOf("Fix");
              boolean bold = false;
              for (MetricAffectingSpan span :
                  content.getSpans(start, start + 3, MetricAffectingSpan.class)) {
                TextPaint paint = new TextPaint();
                paint.setTypeface(Typeface.DEFAULT);
                span.updateDrawState(paint);
                bold |=
                    paint.isFakeBoldText()
                        || (paint.getTypeface() != null && paint.getTypeface().isBold());
              }
              assertTrue("Bold Markdown should affect the native text paint", bold);
            });
  }
}
