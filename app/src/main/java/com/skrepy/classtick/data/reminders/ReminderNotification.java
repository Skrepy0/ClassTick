package com.skrepy.classtick.data.reminders;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import com.skrepy.classtick.MainActivity;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class ReminderNotification {
  public static final String CHANNEL_ID = "class_reminders";
  public static final String ACTION_OPEN_MAIN = "com.skrepy.classtick.OPEN_CLASS_REMINDER";
  public static final String EXTRA_IDENTITY_KEY = "class_reminder_identity_key";
  public static final String EXTRA_REQUEST_CODE = "class_reminder_request_code";
  public static final String EXTRA_COURSE_NAME = "class_reminder_course_name";
  public static final String EXTRA_CLASS_START = "class_reminder_class_start";
  public static final String EXTRA_TEACHER = "class_reminder_teacher";
  public static final String EXTRA_LOCATION = "class_reminder_location";

  private static final String CHANNEL_NAME = "Class reminders";
  private static final String TAG = "ReminderNotification";
  private static final DateTimeFormatter START_FORMATTER = DateTimeFormatter.ofPattern("M/d HH:mm");

  public static final class Payload {
    public final String identityKey;
    public final int requestCode;
    public final String courseName;
    public final String classStart;
    @Nullable public final String teacher;
    @Nullable public final String location;

    public Payload(
        String identityKey,
        int requestCode,
        String courseName,
        String classStart,
        @Nullable String teacher,
        @Nullable String location) {
      this.identityKey = identityKey;
      this.requestCode = requestCode;
      this.courseName = courseName;
      this.classStart = classStart;
      this.teacher = teacher;
      this.location = location;
    }
  }

  private ReminderNotification() {}

  public static String formatTitle(String courseName) {
    return courseName == null ? "" : courseName;
  }

  public static String formatContent(
      String courseName,
      LocalDateTime classStart,
      @Nullable String location,
      @Nullable String teacher) {
    String start = classStart == null ? "" : START_FORMATTER.format(classStart);
    return formatContent(courseName, start, location, teacher);
  }

  static String formatContent(
      String courseName, String classStart, @Nullable String location, @Nullable String teacher) {
    StringBuilder content = new StringBuilder(formatTitle(courseName));
    if (classStart != null && !classStart.trim().isEmpty()) {
      content.append(" · ").append(formatStart(classStart));
    }
    appendOptional(content, location);
    appendOptional(content, teacher);
    return content.toString();
  }

  public static void post(Context context, Payload payload) {
    if (context == null || payload == null || payload.courseName == null) return;
    Context appContext = context.getApplicationContext();
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        && ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
      Log.w(TAG, "Skipping class reminder because POST_NOTIFICATIONS is not granted");
      return;
    }
    ensureChannel(appContext);
    try {
      NotificationManagerCompat manager = NotificationManagerCompat.from(appContext);
      NotificationManager systemManager = appContext.getSystemService(NotificationManager.class);
      NotificationChannel channel =
          systemManager == null ? null : systemManager.getNotificationChannel(CHANNEL_ID);
      int importance = channel == null ? -1 : channel.getImportance();
      Log.i(
          TAG,
          "Posting reminder: identity="
              + payload.identityKey
              + ", notificationsEnabled="
              + manager.areNotificationsEnabled()
              + ", channelImportance="
              + importance);
      if (!manager.areNotificationsEnabled() || importance == NotificationManager.IMPORTANCE_NONE) {
        Log.w(TAG, "Notification is blocked by app or channel settings: " + payload.identityKey);
        return;
      }
      manager.notify(notificationId(payload), build(appContext, payload));
      Log.i(
          TAG,
          "Notification submitted: identity="
              + payload.identityKey
              + ", notificationId="
              + notificationId(payload)
              + ", submittedAtMillis="
              + System.currentTimeMillis());
    } catch (SecurityException error) {
      // Permission can be revoked between the check above and notify().
      Log.w(TAG, "Unable to post class reminder notification", error);
    }
  }

  static int notificationId(Payload payload) {
    if (payload == null) return 0;
    if (payload.identityKey == null || payload.identityKey.isEmpty()) {
      return payload.requestCode;
    }
    int hash = payload.identityKey.hashCode() & Integer.MAX_VALUE;
    return hash == 0 ? 1 : hash;
  }

  public static Notification build(Context context, Payload payload) {
    Intent clickIntent = new Intent(context, MainActivity.class);
    clickIntent.setAction(ACTION_OPEN_MAIN);
    if (payload.identityKey != null && !payload.identityKey.isEmpty()) {
      clickIntent.setData(Uri.parse(payload.identityKey));
    }
    clickIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    PendingIntent clickPendingIntent =
        PendingIntent.getActivity(
            context,
            payload.requestCode,
            clickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    return new NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(formatTitle(payload.courseName))
        .setContentText(
            formatContent(
                payload.courseName, payload.classStart, payload.location, payload.teacher))
        .setStyle(
            new NotificationCompat.BigTextStyle()
                .bigText(
                    formatContent(
                        payload.courseName, payload.classStart, payload.location, payload.teacher)))
        .setContentIntent(clickPendingIntent)
        .setOngoing(true)
        .setAutoCancel(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_EVENT)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .build();
  }

  public static void ensureChannel(Context context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context == null) return;
    NotificationManager manager = context.getSystemService(NotificationManager.class);
    if (manager == null) return;
    NotificationChannel channel =
        new NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH);
    channel.setDescription("Upcoming class reminders");
    manager.createNotificationChannel(channel);
  }

  private static String formatStart(String value) {
    try {
      return START_FORMATTER.format(LocalDateTime.parse(value));
    } catch (DateTimeParseException ignored) {
      return value;
    }
  }

  private static void appendOptional(StringBuilder content, @Nullable String value) {
    if (value != null && !value.trim().isEmpty()) {
      content.append(" · ").append(value.trim());
    }
  }
}
