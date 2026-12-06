package com.skrepy.classtick.data.local;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class BuiltInPeriodDefinitions {
  public static final List<String> PERIOD_TIMES =
      Collections.unmodifiableList(
          Arrays.asList(
              "08:00–08:45",
              "08:55–09:40",
              "10:00–10:45",
              "10:55–11:40",
              "14:30–15:15",
              "15:15–16:00",
              "16:10–16:55",
              "16:55–17:40",
              "19:00–19:45",
              "19:55–20:40",
              "20:50–21:35",
              "21:35–22:20"));

  private BuiltInPeriodDefinitions() {}
}
