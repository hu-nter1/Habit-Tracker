package com.personal.studytracker;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.Calendar;

final class WeeklyReviewScheduler {
    static final String PREFS = "weekly_review_reminder";
    static final String KEY_ENABLED = "enabled";
    static final String KEY_DAY = "day";
    static final String KEY_HOUR = "hour";
    static final String KEY_MINUTE = "minute";
    private static final String TAG = "StudyTrackerReminder";
    private static final int REQUEST_CODE = 4111;

    private WeeklyReviewScheduler() {}

    static void scheduleIfEnabled(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!preferences.getBoolean(KEY_ENABLED, false)) {
            cancel(context);
            return;
        }
        Calendar next = Calendar.getInstance();
        next.set(Calendar.DAY_OF_WEEK, preferences.getInt(KEY_DAY, Calendar.SUNDAY));
        next.set(Calendar.HOUR_OF_DAY, preferences.getInt(KEY_HOUR, 18));
        next.set(Calendar.MINUTE, preferences.getInt(KEY_MINUTE, 0));
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (!next.after(Calendar.getInstance())) next.add(Calendar.DAY_OF_YEAR, 7);
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) {
            Log.e(TAG, "AlarmManager unavailable; weekly review reminder was not scheduled");
            return;
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(),
                pendingIntent(context));
    }

    static void cancel(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms != null) alarms.cancel(pendingIntent(context));
    }

    static void scheduleNextAfterDelivery(Context context) {
        scheduleIfEnabled(context);
    }

    private static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, WeeklyReviewReceiver.class);
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
