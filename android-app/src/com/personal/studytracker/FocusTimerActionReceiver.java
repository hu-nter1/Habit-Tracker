package com.personal.studytracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class FocusTimerActionReceiver extends BroadcastReceiver {
    static final String ACTION_PAUSE = "com.personal.studytracker.FOCUS_TIMER_PAUSE";
    static final String ACTION_RESUME = "com.personal.studytracker.FOCUS_TIMER_RESUME";
    static final String ACTION_STOP_AND_SAVE =
            "com.personal.studytracker.FOCUS_TIMER_STOP_AND_SAVE";
    static final String ACTION_STATE_CHANGED =
            "com.personal.studytracker.FOCUS_TIMER_STATE_CHANGED";
    private static final String TAG = "StudyTrackerTimer";

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        SharedPreferences prefs = context.getSharedPreferences(
                TimerAlarmScheduler.PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false)) {
            FocusTimerNotificationService.sync(context);
            return;
        }

        long now = System.currentTimeMillis();
        long nowElapsed = SystemClock.elapsedRealtime();
        boolean paused = prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false);
        boolean stopwatch = prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false);
        boolean cycleBreak = prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false);
        String action = intent.getAction();
        if (ACTION_STOP_AND_SAVE.equals(action)) {
            if (!paused) return;
            if (!cycleBreak && !saveSession(context, prefs, now, stopwatch)) return;
            TimerAlarmScheduler.cancelTimer(context);
            TimerAlarmScheduler.cancelSnooze(context);
            prefs.edit()
                    .putBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                    .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                    .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                    .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)
                    .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                    .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                    .putString(TimerAlarmScheduler.KEY_INTENTION, "")
                    .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                    .putString(TimerAlarmScheduler.KEY_RECAP, "")
                    .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, "")
                    .apply();
            FocusTimerNotificationService.sync(context);
            Toast.makeText(context, cycleBreak
                    ? "Focus cycle stopped."
                    : "Paused session saved.", Toast.LENGTH_SHORT).show();
            notifyActivity(context);
            return;
        } else if (ACTION_PAUSE.equals(action) && !paused) {
            SharedPreferences.Editor edit = prefs.edit()
                    .putBoolean(TimerAlarmScheduler.KEY_PAUSED, true);
            if (stopwatch) {
                long elapsedMillis = StopwatchTime.elapsedMillis(
                        prefs.getLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS,
                                prefs.getInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0)
                                        * 1000L),
                        prefs.getLong(TimerAlarmScheduler.KEY_START_MILLIS, now),
                        prefs.getLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, 0L),
                        now, nowElapsed, true);
                long elapsed = elapsedMillis / 1000L;
                edit.putInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS,
                        (int) Math.min(Integer.MAX_VALUE, elapsed))
                        .putLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS, elapsedMillis);
            } else {
                long remaining = Math.max(0L, prefs.getLong(
                        TimerAlarmScheduler.KEY_END_MILLIS, now) - now);
                if (remaining == 0L) return;
                edit.putLong(TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, remaining);
                TimerAlarmScheduler.cancelTimer(context);
            }
            edit.apply();
        } else if (ACTION_RESUME.equals(action) && paused) {
            long remaining = prefs.getLong(
                    TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L);
            String token = prefs.getString(TimerAlarmScheduler.KEY_TOKEN, "");
            SharedPreferences.Editor edit = prefs.edit()
                    .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                    .putLong(TimerAlarmScheduler.KEY_START_MILLIS, now)
                    .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, nowElapsed);
            if (!stopwatch) {
                long endAt = now + remaining;
                edit.putLong(TimerAlarmScheduler.KEY_END_MILLIS, endAt);
                TimerAlarmScheduler.scheduleTimer(context, endAt, token);
            }
            edit.apply();
        } else {
            return;
        }

        FocusTimerNotificationService.sync(context);
        notifyActivity(context);
    }

    private boolean saveSession(
            Context context, SharedPreferences prefs, long now, boolean stopwatch) {
        long sessionStart = prefs.getLong(TimerAlarmScheduler.KEY_SESSION_START_MILLIS,
                prefs.getLong(TimerAlarmScheduler.KEY_START_MILLIS, now));
        long elapsedMillis;
        if (stopwatch) {
            elapsedMillis = Math.max(0L,
                    prefs.getLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS,
                            prefs.getInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0) * 1000L));
        } else {
            int durationSeconds = prefs.getInt(
                    TimerAlarmScheduler.KEY_DURATION_SECONDS, 0);
            long remainingMillis = prefs.getLong(
                    TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L);
            elapsedMillis = Math.max(0L, durationSeconds * 1000L - remainingMillis);
        }
        int seconds = (int) Math.max(1L,
                Math.min(Integer.MAX_VALUE, elapsedMillis / 1000L));
        LocalDateTime start = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(sessionStart), ZoneId.systemDefault());
        LocalDateTime end = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(now), ZoneId.systemDefault());
        try {
            new TrackerStore(context.getFilesDir()).addSession(
                    start.toLocalDate().toString(),
                    start.format(DateTimeFormatter.ofPattern("HH:mm")),
                    end.format(DateTimeFormatter.ofPattern("HH:mm")),
                    seconds,
                    prefs.getString(TimerAlarmScheduler.KEY_TOPIC_ID, ""),
                    prefs.getString(TimerAlarmScheduler.KEY_TOPIC, ""),
                    prefs.getBoolean(TimerAlarmScheduler.KEY_INTERRUPTED, false),
                    prefs.getString(TimerAlarmScheduler.KEY_INTENTION, ""),
                    prefs.getString(TimerAlarmScheduler.KEY_RECAP, ""),
                    prefs.getString(TimerAlarmScheduler.KEY_DISTRACTIONS, ""));
            return true;
        } catch (IOException | RuntimeException exception) {
            Log.e(TAG, "Could not save the paused focus session", exception);
            Toast.makeText(context,
                    "Could not save the session. It is still paused; open Sylvara and try again.",
                    Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private void notifyActivity(Context context) {
        context.sendBroadcast(new Intent(ACTION_STATE_CHANGED)
                .setPackage(context.getPackageName()));
    }
}
