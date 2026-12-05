package com.personal.studytracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.function.IntConsumer;

public final class TimerAlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "StudyTrackerAlarm";

    @Override public void onReceive(Context context, Intent intent) {
        String kind = intent == null ? "" : intent.getStringExtra(TimerAlarmScheduler.EXTRA_KIND);
        if (TimerAlarmScheduler.KIND_SNOOZE.equals(kind)) {
            context.getSharedPreferences(TimerAlarmScheduler.PREFS, Context.MODE_PRIVATE)
                    .edit().remove(TimerAlarmScheduler.KEY_SNOOZE_END_MILLIS)
                    .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, true).apply();
            startAlarmService(context, "Focus timer", "Your 5-minute snooze is over.");
            notifyActivity(context);
            return;
        }

        SharedPreferences prefs = context.getSharedPreferences(
                TimerAlarmScheduler.PREFS, Context.MODE_PRIVATE);
        String expectedToken = intent == null ? "" :
                intent.getStringExtra(TimerAlarmScheduler.EXTRA_TOKEN);
        if (!prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                || prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                || prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                || expectedToken == null
                || !expectedToken.equals(prefs.getString(TimerAlarmScheduler.KEY_TOKEN, ""))) {
            return;
        }

        if (prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                && prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)) {
            startNextFocusRound(context, prefs);
            return;
        }

        long startMillis = prefs.getLong(TimerAlarmScheduler.KEY_SESSION_START_MILLIS,
                prefs.getLong(TimerAlarmScheduler.KEY_START_MILLIS, 0L));
        int durationSeconds = prefs.getInt(TimerAlarmScheduler.KEY_DURATION_SECONDS, 0);
        String topic = prefs.getString(TimerAlarmScheduler.KEY_TOPIC, "");
        String topicId = prefs.getString(TimerAlarmScheduler.KEY_TOPIC_ID, "");
        boolean interrupted = prefs.getBoolean(TimerAlarmScheduler.KEY_INTERRUPTED, false);
        boolean cycleEnabled = prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false);

        if (!cycleEnabled) {
            finishTimerWithoutBlockingAlarm(context, prefs, startMillis, durationSeconds,
                    topic, topicId, interrupted);
            return;
        }

        boolean saved = true;
        try {
            LocalDateTime start = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(startMillis), ZoneId.systemDefault());
            LocalDateTime end = LocalDateTime.now();
            TrackerStore store = new TrackerStore(context.getFilesDir());
            store.addSession(start.toLocalDate().toString(),
                    start.format(DateTimeFormatter.ofPattern("HH:mm")),
                    end.format(DateTimeFormatter.ofPattern("HH:mm")),
                    durationSeconds, topicId, topic, interrupted,
                    prefs.getString(TimerAlarmScheduler.KEY_INTENTION, ""),
                    prefs.getString(TimerAlarmScheduler.KEY_RECAP, ""),
                    prefs.getString(TimerAlarmScheduler.KEY_DISTRACTIONS, ""));
        } catch (IOException | RuntimeException exception) {
            saved = false;
            Log.e(TAG, "Could not save completed focus session", exception);
        }
        if (!saved) {
            MultiTimerStore.creditTopicTime(context, topicId, durationSeconds);
        }

        if (saved && cycleEnabled) {
            int completedRounds = prefs.getInt(
                    TimerAlarmScheduler.KEY_CYCLE_FOCUS_COUNT, 0) + 1;
            int remainingSeconds = prefs.getInt(
                    TimerAlarmScheduler.KEY_CYCLE_REMAINING_SECONDS, 0);
            int roundSeconds = durationSeconds;
            remainingSeconds = Math.max(0, remainingSeconds - roundSeconds);
            SharedPreferences.Editor cycleProgress = prefs.edit()
                    .putInt(TimerAlarmScheduler.KEY_CYCLE_REMAINING_SECONDS, remainingSeconds)
                    .putInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_COUNT, completedRounds)
                    .putInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_COMPLETIONS,
                            prefs.getInt(
                                    TimerAlarmScheduler.KEY_CYCLE_FOCUS_COMPLETIONS, 0) + 1);
            cycleProgress.apply();
            boolean configuredPlan = prefs.getInt(
                    TimerAlarmScheduler.KEY_CYCLE_CONFIG_VERSION, 0) >= 2;
            int focusPlanSize = TimerAlarmScheduler.cyclePlanSize(
                    prefs.getString(TimerAlarmScheduler.KEY_CYCLE_FOCUS_PLAN, ""), true);
            int breakPlanSize = TimerAlarmScheduler.cyclePlanSize(
                    prefs.getString(TimerAlarmScheduler.KEY_CYCLE_BREAK_PLAN, ""), false);
            if (configuredPlan && (focusPlanSize == 0 || focusPlanSize != breakPlanSize
                    || (completedRounds < focusPlanSize) != (remainingSeconds > 0))) {
                Log.e(TAG, "Cannot continue focus cycle: the saved visual plan is inconsistent");
                finishInvalidCycle(context, prefs);
                return;
            }
            boolean hasNextFocus = configuredPlan
                    ? completedRounds < focusPlanSize
                    : remainingSeconds > 0;
            if (hasNextFocus && remainingSeconds > 0) {
                startBreak(context, prefs, completedRounds);
            } else {
                prefs.edit()
                        .putBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                        .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                        .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, true)
                        .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)
                        .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                        .remove(TimerAlarmScheduler.KEY_PENDING_RECAP_ID)
                        .putString(TimerAlarmScheduler.KEY_INTENTION, "")
                        .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                        .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, "")
                        .apply();
                TimerAlarmScheduler.cancelTimer(context);
                FocusTimerNotificationService.sync(context);
                startAlarmService(context, "Cycle complete", "All focus rounds are complete.");
                notifyActivity(context);
            }
            return;
        }

        prefs.edit()
                .putBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, true)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                .remove(TimerAlarmScheduler.KEY_PENDING_RECAP_ID)
                .putString(TimerAlarmScheduler.KEY_INTENTION, "")
                .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, "")
                .apply();
        TimerAlarmScheduler.cancelTimer(context);
        FocusTimerNotificationService.sync(context);
        String message = saved
                ? (topic.isEmpty() ? "Your study session is complete." : "Finished: " + topic)
                : "Timer ended, but the session could not be saved. Please check tracker data.";
        startAlarmService(context, "Focus timer complete", message);
        notifyActivity(context);
    }

    private void finishTimerWithoutBlockingAlarm(Context context, SharedPreferences prefs,
            long startMillis, int durationSeconds, String topic, String topicId,
            boolean interrupted) {
        String intention = prefs.getString(TimerAlarmScheduler.KEY_INTENTION, "");
        String recap = prefs.getString(TimerAlarmScheduler.KEY_RECAP, "");
        String distractions = prefs.getString(TimerAlarmScheduler.KEY_DISTRACTIONS, "");
        prefs.edit()
                .putBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, true)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                .remove(TimerAlarmScheduler.KEY_PENDING_RECAP_ID)
                .putString(TimerAlarmScheduler.KEY_INTENTION, "")
                .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, "")
                .apply();
        TimerAlarmScheduler.cancelTimer(context);
        String message = topic.isEmpty() ? "Your study session is complete."
                : "Finished: " + topic;
        startAlarmService(context, "Focus timer complete", message);
        try {
            FocusTimerNotificationService.sync(context);
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not stop the completed timer notification service", exception);
        }

        BroadcastReceiver.PendingResult pendingResult = goAsync();
        Thread saveThread = new Thread(() -> {
            try {
                saveCompletedSession(context, startMillis, durationSeconds,
                        topic, topicId, interrupted, intention, recap, distractions);
            } finally {
                try {
                    notifyActivity(context);
                } finally {
                    pendingResult.finish();
                }
            }
        }, "focus-session-save");
        try {
            saveThread.start();
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not start background session save", exception);
            try {
                saveCompletedSession(context, startMillis, durationSeconds,
                        topic, topicId, interrupted, intention, recap, distractions);
            } finally {
                try {
                    notifyActivity(context);
                } finally {
                    pendingResult.finish();
                }
            }
        }
    }

    private void saveCompletedSession(Context context, long startMillis, int durationSeconds,
            String topic, String topicId, boolean interrupted, String intention,
            String recap, String distractions) {
        try {
            LocalDateTime start = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(startMillis), ZoneId.systemDefault());
            LocalDateTime end = LocalDateTime.now();
            new TrackerStore(context.getFilesDir()).addSession(
                    start.toLocalDate().toString(),
                    start.format(DateTimeFormatter.ofPattern("HH:mm")),
                    end.format(DateTimeFormatter.ofPattern("HH:mm")),
                    durationSeconds, topicId, topic, interrupted, intention, recap, distractions);
        } catch (IOException | RuntimeException exception) {
            Log.e(TAG, "Could not save completed focus session", exception);
            try {
                MultiTimerStore.creditTopicTime(context, topicId, durationSeconds);
            } catch (RuntimeException creditException) {
                Log.e(TAG, "Could not preserve completed focus time", creditException);
            }
        }
    }

    private void startBreak(Context context, SharedPreferences prefs, int completedRounds) {
        boolean legacyCycle = prefs.getInt(
                TimerAlarmScheduler.KEY_CYCLE_CONFIG_VERSION, 0) < 1;
        boolean configuredPlan = prefs.getInt(
                TimerAlarmScheduler.KEY_CYCLE_CONFIG_VERSION, 0) >= 2;
        int breakMinutes = configuredPlan
                ? TimerAlarmScheduler.cyclePlanMinutes(
                        prefs.getString(TimerAlarmScheduler.KEY_CYCLE_BREAK_PLAN, ""),
                        completedRounds - 1, false)
                : legacyCycle ? 5 : prefs.getInt(
                        TimerAlarmScheduler.KEY_CYCLE_BREAK_MINUTES, 0);
        if (!TimerAlarmScheduler.isValidCycleBreakMinutes(breakMinutes)) {
            Log.e(TAG, "Cannot continue focus cycle: saved break duration is invalid");
            finishInvalidCycle(context, prefs);
            return;
        }
        long now = System.currentTimeMillis();
        int durationSeconds = breakMinutes * 60;
        String token = UUID.randomUUID().toString();
        prefs.edit()
                .putBoolean(TimerAlarmScheduler.KEY_RUNNING, true)
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, true)
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                .putString(TimerAlarmScheduler.KEY_TOKEN, token)
                .putLong(TimerAlarmScheduler.KEY_START_MILLIS, now)
                .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS,
                        SystemClock.elapsedRealtime())
                .putLong(TimerAlarmScheduler.KEY_SESSION_START_MILLIS, now)
                .putLong(TimerAlarmScheduler.KEY_END_MILLIS, now + durationSeconds * 1000L)
                .putLong(TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L)
                .putInt(TimerAlarmScheduler.KEY_DURATION_SECONDS, durationSeconds)
                .putInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0)
                .putInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_COUNT, completedRounds)
                .remove(TimerAlarmScheduler.KEY_PENDING_RECAP_ID)
                .putString(TimerAlarmScheduler.KEY_INTENTION, "")
                .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, "")
                .apply();
        TimerAlarmScheduler.scheduleTimer(context, now + durationSeconds * 1000L, token);
        FocusTimerNotificationService.sync(context);
        cuePhaseTransition(context);
        notifyActivity(context);
    }

    private void startNextFocusRound(Context context, SharedPreferences prefs) {
        int remainingSeconds = prefs.getInt(
                TimerAlarmScheduler.KEY_CYCLE_REMAINING_SECONDS, 0);
        int configVersion = prefs.getInt(
                TimerAlarmScheduler.KEY_CYCLE_CONFIG_VERSION, 0);
        boolean configuredPlan = configVersion >= 2;
        boolean legacyCycle = configVersion < 1;
        int focusMinutes = configuredPlan
                ? TimerAlarmScheduler.cyclePlanMinutes(
                        prefs.getString(TimerAlarmScheduler.KEY_CYCLE_FOCUS_PLAN, ""),
                        prefs.getInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_COUNT, 0), true)
                : legacyCycle ? 30 : prefs.getInt(
                        TimerAlarmScheduler.KEY_CYCLE_FOCUS_MINUTES, 0);
        if (!TimerAlarmScheduler.isValidCycleFocusMinutes(focusMinutes)
                || remainingSeconds <= 0) {
            Log.e(TAG, "Cannot continue focus cycle: saved focus duration is invalid");
            finishInvalidCycle(context, prefs);
            return;
        }
        int durationSeconds = TimerAlarmScheduler.cycleRoundSeconds(
                remainingSeconds, focusMinutes);
        long now = System.currentTimeMillis();
        String token = UUID.randomUUID().toString();
        prefs.edit()
                .putBoolean(TimerAlarmScheduler.KEY_RUNNING, true)
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                .putString(TimerAlarmScheduler.KEY_TOKEN, token)
                .putLong(TimerAlarmScheduler.KEY_START_MILLIS, now)
                .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS,
                        SystemClock.elapsedRealtime())
                .putLong(TimerAlarmScheduler.KEY_SESSION_START_MILLIS, now)
                .putLong(TimerAlarmScheduler.KEY_END_MILLIS, now + durationSeconds * 1000L)
                .putLong(TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L)
                .putInt(TimerAlarmScheduler.KEY_DURATION_SECONDS, durationSeconds)
                .putInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0)
                .putString(TimerAlarmScheduler.KEY_INTENTION, "")
                .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, "")
                .apply();
        TimerAlarmScheduler.scheduleTimer(context, now + durationSeconds * 1000L, token);
        FocusTimerNotificationService.sync(context);
        cuePhaseTransition(context);
        notifyActivity(context);
    }

    private void finishInvalidCycle(Context context, SharedPreferences prefs) {
        prefs.edit()
                .putBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, true)
                .apply();
        TimerAlarmScheduler.cancelTimer(context);
        FocusTimerNotificationService.sync(context);
        startAlarmService(context, "Focus cycle stopped",
                "The saved cycle settings are incomplete. Your completed focus rounds remain saved.");
        notifyActivity(context);
    }

    private void cuePhaseTransition(Context context) {
        BroadcastReceiver.PendingResult pendingResult = goAsync();
        playPhaseTransitionCue(beepCount -> {
            if (beepCount != 2) {
                Log.e(TAG, "Focus phase transition played " + beepCount + " of 2 beeps");
            }
            pendingResult.finish();
        });
    }

    static void playPhaseTransitionCue(IntConsumer onComplete) {
        Thread beepThread = new Thread(() -> {
            ToneGenerator toneGenerator = null;
            int beepCount = 0;
            try {
                toneGenerator = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
                for (int beep = 0; beep < 3; beep++) {
                    if (toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 220)) {
                        beepCount++;
                    }
                    Thread.sleep(220);
                    toneGenerator.stopTone();
                    if (beep < 2) Thread.sleep(180);
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                Log.w(TAG, "Focus phase transition beeps were interrupted after "
                        + beepCount + " beeps", exception);
            } catch (RuntimeException exception) {
                Log.e(TAG, "Could not play focus phase transition beeps", exception);
            } finally {
                if (toneGenerator != null) toneGenerator.release();
                onComplete.accept(beepCount);
            }
        }, "focus-phase-beep");
        beepThread.start();
    }

    private void notifyActivity(Context context) {
        context.sendBroadcast(new Intent(FocusTimerActionReceiver.ACTION_STATE_CHANGED)
                .setPackage(context.getPackageName()));
    }

    static void startAlarmService(Context context, String title, String message) {
        Intent service = new Intent(context, AlarmSoundService.class)
                .putExtra(AlarmSoundService.EXTRA_TITLE, title)
                .putExtra(AlarmSoundService.EXTRA_MESSAGE, message)
                .putExtra(DailyReminderScheduler.EXTRA_SOUND,
                        context.getSharedPreferences(TimerAlarmScheduler.PREFS,
                                Context.MODE_PRIVATE)
                                .getString(TimerAlarmScheduler.KEY_SOUND, ""));
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(service);
            } else {
                context.startService(service);
            }
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not start focus alarm service", exception);
            AlarmSoundService.postMissedAlarmNotification(context, null, title,
                    "Could not start alarm sound. Check notification and battery settings.");
        }
    }
}
