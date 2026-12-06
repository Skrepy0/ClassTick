package com.skrepy.classtick.ui.home;

import java.util.List;

public final class EntryWeekGeometry {
  private EntryWeekGeometry() {}

  public static Geometry forWeek(List<Span> spans, int weekNumber) {
    int top = Integer.MAX_VALUE;
    int bottom = Integer.MIN_VALUE;
    for (Span span : spans) {
      if (span.weekNumber == weekNumber) {
        top = Math.min(top, span.topOffset);
        bottom = Math.max(bottom, span.topOffset + span.height);
      }
    }
    if (top == Integer.MAX_VALUE) {
      for (Span span : spans) {
        top = Math.min(top, span.topOffset);
        bottom = Math.max(bottom, span.topOffset + span.height);
      }
    }
    if (top == Integer.MAX_VALUE) {
      return new Geometry(0, 1);
    }
    return new Geometry(top, Math.max(1, bottom - top));
  }

  public static final class Span {
    public final int weekNumber;
    public final int topOffset;
    public final int height;

    public Span(int weekNumber, int topOffset, int height) {
      this.weekNumber = weekNumber;
      this.topOffset = topOffset;
      this.height = height;
    }
  }

  public static final class Geometry {
    public final int topOffset;
    public final int height;

    public Geometry(int topOffset, int height) {
      this.topOffset = topOffset;
      this.height = height;
    }
  }
}
