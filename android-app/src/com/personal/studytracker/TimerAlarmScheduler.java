package com.personal.studytracker;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

final class TimerAlarmScheduler {
    private static final String TAG = "StudyTrackerAlarm";
    static final String PREFS = "focus_timer";
    static final String KEY_RUNNING = "running";
    static final String KEY_PAUSED = "paused";
    static final String KEY_STOPWATCH = "stopwatch";
    static final String KEY_STOPWATCH_MODE = "stopwatch_mode";
    static final String KEY_ALARM_RINGING = "alarm_ringing";
    static final String KEY_SNOOZE_END_MILLIS = "snooze_end_millis";
    static final String KEY_TOKEN = "token";
    static final String KEY_START_MILLIS = "start_millis";
    static final String KEY_START_ELAPSED_MILLIS = "start_elapsed_millis";
    static final String KEY_SESSION_START_MILLIS = "session_start_millis";
    static final String KEY_END_MILLIS = "end_millis";
    static final String KEY_DURATION_SECONDS = "duration_seconds";
    static final String KEY_ELAPSED_SECONDS = "elapsed_seconds";
    static final String KEY_ELAPSED_MILLIS = "elapsed_millis";
    static final String KEY_STOPWATCH_LAPS = "stopwatch_laps";
    static final String KEY_PAUSED_REMAINING_MILLIS = "paused_remaining_millis";
    static final String KEY_TOPIC = "topic";
    static final String KEY_TOPIC_ID = "topic_id";
    static final String KEY_INTERRUPTED = "interrupted";
    static final String KEY_CYCLE_ENABLED = "cycle_enabled";
    static final String KEY_CYCLE_BREAK = "cycle_break";
    static final String KEY_CYCLE_FOCUS_COUNT = "cycle_focus_count";
    static final String KEY_CYCLE_FOCUS_MINUTES = "cycle_focus_minutes";
    static final String KEY_CYCLE_REMAINING_SECONDS = "cycle_remaining_seconds";
    static final String KEY_CYCLE_BREAK_MINUTES = "cycle_break_minutes";
    static final String KEY_CYCLE_LONG_BREAK_MINUTES = "cycle_long_break_minutes";
    static final String KEY_CYCLE_CONFIG_VERSION = "cycle_config_version";
    static final String KEY_CYCLE_FOCUS_PLAN = "cycle_focus_plan";
    static final String KEY_CYCLE_BREAK_PLAN = "cycle_break_plan";
    static final String KEY_CYCLE_FOCUS_COMPLETIONS = "cycle_focus_completions";
    static final String KEY_INTENTION = "intention";
    static final String KEY_RECAP = "recap";
    static final String KEY_DISTRACTIONS = "distractions";
    static final String KEY_PENDING_RECAP_ID = "pending_recap_id";
    static final String KEY_CURRICULUM_STEP = "curriculum_step";
    static final String KEY_SOUND = "sound";
    static final String EXTRA_KIND = "kind";
    static final String EXTRA_TOKEN = "token";
    static final String KIND_TIMER = "timer";
    static final String KIND_SNOOZE = "snooze";
    private static final int TIMER_REQUEST = 5821;
    private static final int SNOOZE_REQUEST = 5822;

    static boolean isValidCycleFocusMinutes(int minutes) {
        return minutes >= 5 && minutes <= 720;
    }

    static boolean isValidCycleBreakMinutes(int minutes) {
        return minutes >= 1 && minutes <= 720;
    }

    static int cycleRoundSeconds(int remainingFocusSeconds, int focusMinutes) {
        if (remainingFocusSeconds <= 0 || !isValidCycleFocusMinutes(focusMinutes)) return 0;
        return Math.min(focusMinutes * 60, remainingFocusSeconds);
    }

    static int cycleRoundCount(int totalFocusMinutes, int focusMinutes) {
        if (totalFocusMinutes <= 0 || !isValidCycleFocusMinutes(focusMinutes)) return 0;
        return (totalFocusMinutes + focusMinutes - 1) / focusMinutes;
    }

    static int cyclePlanSize(String encodedPlan, boolean focusPlan) {
        if (encodedPlan == null || encodedPlan.isEmpty()) return 0;
        String[] durations = encodedPlan.split(",", -1);
        for (String value : durations) {
            try {
                int minutes = Integer.parseInt(value);
                if (focusPlan ? minutes != 0 && !isValidCycleFocusMinutes(minutes)
                        : !isValidCycleBreakMinutes(minutes)) return 0;
            } catch (NumberFormatException exception) {
                return 0;
            }
        }
        return durations.length;
    }

    static int cyclePlanMinutes(String encodedPlan, int index, boolean focusPlan) {
        int size = cyclePlanSize(encodedPlan, focusPlan);
        if (index < 0 || index >= size) return 0;
        try {
            return Integer.parseInt(encodedPlan.split(",", -1)[index]);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    static boolean canScheduleExact(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms();
    }

    static void scheduleTimer(Context context, long endAtMillis, String token) {
        Intent intent = new Intent(context, TimerAlarmReceiver.class)
                .putExtra(EXTRA_KIND, KIND_TIMER)
                .putExtra(EXTRA_TOKEN, token);
        schedule(context, endAtMillis, intent, TIMER_REQUEST, true);
    }

    static void scheduleSnooze(Context context) {
        scheduleSnooze(context, System.currentTimeMillis() + 5 * 60 * 1000L);
    }

    static void scheduleSnooze(Context context, long snoozeAtMillis) {
        Intent intent = new Intent(context, TimerAlarmReceiver.class)
                .putExtra(EXTRA_KIND, KIND_SNOOZE);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_SNOOZE_END_MILLIS, snoozeAtMillis).apply();
        schedule(context, Math.max(System.currentTimeMillis(), snoozeAtMillis),
                intent, SNOOZE_REQUEST, true);
    }

    static void cancelTimer(Context context) {
        cancel(context, TIMER_REQUEST);
    }

    static void cancelSnooze(Context context) {
        cancel(context, SNOOZE_REQUEST);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_SNOOZE_END_MILLIS).apply();
    }

    private static void cancel(Context context, int requestCode) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pending = PendingIntent.getBroadcast(
                context, requestCode, new Intent(context, TimerAlarmReceiver.class),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) manager.cancel(pending);
    }

    private static void schedule(
            Context context, long when, Intent intent, int requestCode, boolean exact) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pending = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (exact && canScheduleExact(context)) {
            try {
                scheduleAlarmClock(context, manager, when, pending, requestCode);
                return;
            } catch (SecurityException exception) {
                Log.w(TAG, "Alarm-clock access changed; scheduling an inexact fallback",
                        exception);
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
    }

    static void scheduleAlarmClock(
            Context context, AlarmManager manager, long when,
            PendingIntent operation, int requestCode) {
        Intent showAlarm = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_CLOCK, true)
                .putExtra(MainActivity.EXTRA_CLOCK_SECTION, "Timer")
                .setData(android.net.Uri.parse("sylvara://timer-alarm/" + requestCode));
        PendingIntent show = PendingIntent.getActivity(context, requestCode, showAlarm,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show), operation);
    }

    private TimerAlarmScheduler() {}
}
