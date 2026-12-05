package com.personal.studytracker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.ArrayList;
import java.util.List;

public final class FocusTimerNotificationService extends Service {
    static final String CHANNEL_ID = "focus_timer_progress";
    static final int NOTIFICATION_ID = 7305;
    private static final String TAG = "StudyTrackerTimer";
    private static final long TIMER_CHECK_INTERVAL_MS = 1000L;
    private static final long COMPLETION_RETRY_INTERVAL_MS = 5000L;
    private static final long WAKE_LOCK_COMPLETION_GRACE_MS = 2 * 60 * 1000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String lastCompletionToken = "";
    private long lastCompletionAttemptMillis;
    private String lastMultiCompletionId = "";
    private long lastMultiCompletionAttemptMillis;
    private PowerManager.WakeLock timerWakeLock;
    private long timerWakeLockExpiresAtMillis;

    private final Runnable timerWatchdog = new Runnable() {
        @Override public void run() {
            SharedPreferences prefs = getSharedPreferences(
                    TimerAlarmScheduler.PREFS, MODE_PRIVATE);
            if (!hasAnyClock(FocusTimerNotificationService.this, prefs)) {
                lastCompletionToken = "";
                lastCompletionAttemptMillis = 0L;
                releaseTimerWakeLock();
                stopSelf();
                return;
            }

            boolean focusCountdown = prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                    && !prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                    && !prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false);
            long now = System.currentTimeMillis();
            if (focusCountdown) {
                String token = prefs.getString(TimerAlarmScheduler.KEY_TOKEN, "");
                long endMillis = prefs.getLong(TimerAlarmScheduler.KEY_END_MILLIS, 0L);
                if (!token.isEmpty() && endMillis > 0L && now >= endMillis
                        && (!token.equals(lastCompletionToken)
                            || now - lastCompletionAttemptMillis
                                    >= COMPLETION_RETRY_INTERVAL_MS)) {
                    lastCompletionToken = token;
                    lastCompletionAttemptMillis = now;
                    Log.w(TAG, "Timer deadline passed; delivering completion from the active "
                            + "foreground service");
                    sendBroadcast(new Intent(FocusTimerNotificationService.this,
                            TimerAlarmReceiver.class)
                            .putExtra(TimerAlarmScheduler.EXTRA_KIND,
                                    TimerAlarmScheduler.KIND_TIMER)
                            .putExtra(TimerAlarmScheduler.EXTRA_TOKEN, token));
                }
            } else {
                lastCompletionToken = "";
                lastCompletionAttemptMillis = 0L;
            }

            List<MultiTimerStore.Clock> clocks = MultiTimerStore.getClocks(
                    FocusTimerNotificationService.this);
            boolean expiredMultiTimer = false;
            int activeClockCount = prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                    ? 1 : 0;
            for (MultiTimerStore.Clock clock : clocks) {
                if (clock.complete) continue;
                activeClockCount++;
                if (clock.stopwatch || clock.paused) continue;
                if (clock.remainingMillis(now) > 0L) continue;
                expiredMultiTimer = true;
                if (clock.id.equals(lastMultiCompletionId)
                        && now - lastMultiCompletionAttemptMillis
                                < COMPLETION_RETRY_INTERVAL_MS) {
                    continue;
                }
                lastMultiCompletionId = clock.id;
                lastMultiCompletionAttemptMillis = now;
                Log.w(TAG, "Independent timer deadline passed; delivering completion from the "
                        + "active foreground service");
                sendBroadcast(new Intent(FocusTimerNotificationService.this,
                        MultiTimerReceiver.class)
                        .putExtra(MultiTimerStore.EXTRA_CLOCK_ID, clock.id));
            }
            if (!expiredMultiTimer) {
                lastMultiCompletionId = "";
                lastMultiCompletionAttemptMillis = 0L;
            }
            if (activeClockCount > 1) {
                NotificationManagerCompat.from(FocusTimerNotificationService.this)
                        .notify(NOTIFICATION_ID, buildNotification(prefs));
            }
            handler.postDelayed(this, TIMER_CHECK_INTERVAL_MS);
        }
    };

    static void ensureNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || manager.getNotificationChannel(CHANNEL_ID) != null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Active timers and stopwatches", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Shows active countdown and stopwatch progress");
        channel.setSound(null, null);
        channel.enableVibration(false);
        manager.createNotificationChannel(channel);
    }

    static boolean notificationsAvailable(Context context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return false;
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL_ID);
        return channel != null && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static void showOrUpdate(Context context) {
        Intent service = new Intent(context, FocusTimerNotificationService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(service);
        } else {
            context.startService(service);
        }
    }

    static void sync(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(
                TimerAlarmScheduler.PREFS, Context.MODE_PRIVATE);
        if (hasAnyClock(context, prefs)) showOrUpdate(context);
        else stop(context);
    }

    private static boolean hasAnyClock(Context context, SharedPreferences prefs) {
        if (prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false)) return true;
        for (MultiTimerStore.Clock clock : MultiTimerStore.getClocks(context)) {
            if (!clock.complete) return true;
        }
        return false;
    }

    static void stop(Context context) {
        context.stopService(new Intent(context, FocusTimerNotificationService.class));
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) manager.cancel(NOTIFICATION_ID);
    }

    @Override public void onCreate() {
        super.onCreate();
        ensureNotificationChannel(this);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        SharedPreferences prefs = getSharedPreferences(
                TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        if (!hasAnyClock(this, prefs)) {
            handler.removeCallbacks(timerWatchdog);
            releaseTimerWakeLock();
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        Notification notification = buildNotification(prefs);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        updateTimerWakeLock();
        handler.removeCallbacks(timerWatchdog);
        handler.post(timerWatchdog);
        return START_STICKY;
    }

    private void updateTimerWakeLock() {
        PowerManager powerManager = getSystemService(PowerManager.class);
        if (powerManager == null) {
            Log.e(TAG, "Power manager unavailable; cannot protect the timer deadline");
            releaseTimerWakeLock();
            return;
        }
        SharedPreferences prefs = getSharedPreferences(
                TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long nextDeadline = Long.MAX_VALUE;
        boolean activeCountdown = prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                && !prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                && !prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false);
        if (activeCountdown) {
            long endMillis = prefs.getLong(TimerAlarmScheduler.KEY_END_MILLIS, 0L);
            if (endMillis > 0L) nextDeadline = Math.min(nextDeadline, endMillis);
        }
        for (MultiTimerStore.Clock clock : MultiTimerStore.getClocks(this)) {
            if (clock.stopwatch || clock.paused || clock.complete) continue;
            nextDeadline = Math.min(nextDeadline,
                    clock.startedAtMillis + clock.accumulatedMillis);
        }
        if (nextDeadline == Long.MAX_VALUE) {
            releaseTimerWakeLock();
            return;
        }
        long expiresAtMillis = nextDeadline + WAKE_LOCK_COMPLETION_GRACE_MS;
        if (timerWakeLock != null && timerWakeLock.isHeld()
                && timerWakeLockExpiresAtMillis == expiresAtMillis) return;
        if (timerWakeLock == null) {
            timerWakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, "Sylvara:FocusTimer");
            timerWakeLock.setReferenceCounted(false);
        }
        if (timerWakeLock.isHeld()) timerWakeLock.release();
        long timeoutMillis = Math.max(1L, expiresAtMillis - now);
        Log.i(TAG, "Keeping the CPU awake until the next countdown deadline");
        timerWakeLock.acquire(timeoutMillis);
        timerWakeLockExpiresAtMillis = expiresAtMillis;
    }

    private void releaseTimerWakeLock() {
        if (timerWakeLock != null && timerWakeLock.isHeld()) {
            timerWakeLock.release();
            Log.i(TAG, "Released screen-off focus timer wake lock");
        }
        timerWakeLockExpiresAtMillis = 0L;
    }

    private Notification buildNotification(SharedPreferences prefs) {
        long now = System.currentTimeMillis();
        boolean focusTimer = prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false);
        boolean focusPaused = prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false);
        MultiTimerStore.Clock primaryClock = null;
        List<MultiTimerStore.Clock> clocks = new ArrayList<>();
        for (MultiTimerStore.Clock clock : MultiTimerStore.getClocks(this)) {
            if (!clock.complete) {
                clocks.add(clock);
                if (primaryClock == null || (primaryClock.paused && !clock.paused)) {
                    primaryClock = clock;
                }
            }
        }
        boolean focusPrimary = focusTimer
                && (!focusPaused || primaryClock == null || primaryClock.paused);
        boolean stopwatch = focusPrimary
                ? prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                : primaryClock != null && primaryClock.stopwatch;
        boolean paused = focusPrimary
                ? focusPaused
                : primaryClock == null || primaryClock.paused;
        long when;
        String text;
        String title;
        if (focusPrimary) {
            boolean cycleBreak = prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false);
            long startMillis = prefs.getLong(TimerAlarmScheduler.KEY_START_MILLIS, now);
            title = prefs.getString(TimerAlarmScheduler.KEY_TOPIC, "").trim();
            if (title.isEmpty()) title = "Sylvara";
            if (stopwatch) {
                long elapsedMillis = StopwatchTime.elapsedMillis(
                        prefs.getLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS,
                                prefs.getInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0)
                                        * 1000L),
                        startMillis,
                        prefs.getLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, 0L),
                        now, SystemClock.elapsedRealtime(), !paused);
                when = StopwatchTime.notificationStartTime(elapsedMillis, now);
                text = paused ? "Stopwatch paused" : "Stopwatch";
            } else {
                long endMillis = prefs.getLong(TimerAlarmScheduler.KEY_END_MILLIS, now);
                long remainingMillis = prefs.getLong(
                        TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS,
                        Math.max(0L, endMillis - now));
                when = paused ? remainingMillis : endMillis;
                text = paused ? "Timer paused" : cycleBreak ? "Focus break" : "Focus timer";
            }
        } else if (primaryClock != null) {
            title = primaryClock.title.isEmpty() ? "Sylvara" : primaryClock.title;
            long elapsedMillis = primaryClock.elapsedMillis(now);
            long remainingMillis = primaryClock.remainingMillis(now);
            when = primaryClock.stopwatch ? now - elapsedMillis : now + remainingMillis;
            text = primaryClock.paused
                    ? (stopwatch ? "Stopwatch paused · " : "Timer paused · ")
                            + formatDuration(stopwatch ? elapsedMillis : remainingMillis)
                    : stopwatch ? "Stopwatch" : "Timer";
        } else {
            title = "Sylvara";
            when = now;
            text = "No active timer";
        }

        Intent openIntent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_CLOCK, true)
                .putExtra(MainActivity.EXTRA_CLOCK_SECTION, stopwatch ? "Stopwatch" : "Timer");
        PendingIntent open = PendingIntent.getActivity(this, 7310, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(text)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setContentIntent(open)
                .setShowWhen(true);

        if (focusPrimary && !paused) {
            addTimerAction(notification, FocusTimerActionReceiver.ACTION_PAUSE, "Pause", 7311);
            notification.setWhen(when).setUsesChronometer(true);
            if (!stopwatch) notification.setChronometerCountDown(true);
        } else if (focusPrimary) {
            addTimerAction(notification, FocusTimerActionReceiver.ACTION_RESUME, "Resume", 7312);
            addTimerAction(notification, FocusTimerActionReceiver.ACTION_STOP_AND_SAVE,
                    "Stop", 7313);
            notification.setShowWhen(false);
            if (!stopwatch) {
                notification.setContentText("Timer paused · " + formatDuration(when));
            } else {
                notification.setContentText("Stopwatch paused · "
                        + formatDuration(prefs.getLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS,
                                prefs.getInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0)
                                        * 1000L)));
            }
        } else if (!paused) {
            notification.setWhen(when).setUsesChronometer(true);
            if (!stopwatch) notification.setChronometerCountDown(true);
        } else {
            notification.setShowWhen(false);
        }

        NotificationCompat.InboxStyle clockDetails = new NotificationCompat.InboxStyle();
        int extraClockCount = 0;
        if (focusPrimary) {
            for (MultiTimerStore.Clock clock : clocks) {
                clockDetails.addLine(formatClockLine(clock, now));
                extraClockCount++;
            }
        } else {
            if (focusTimer) {
                clockDetails.addLine(formatFocusClockLine(prefs, now));
                extraClockCount++;
            }
            for (MultiTimerStore.Clock clock : clocks) {
                if (clock == primaryClock) continue;
                clockDetails.addLine(formatClockLine(clock, now));
                extraClockCount++;
            }
        }
        if (extraClockCount > 0) {
            notification.setStyle(clockDetails.setSummaryText(
                    extraClockCount + " other active clock"
                            + (extraClockCount == 1 ? "" : "s")));
        }
        return notification.build();
    }

    private String formatClockLine(MultiTimerStore.Clock clock, long now) {
        long millis = clock.stopwatch
                ? clock.elapsedMillis(now) : clock.remainingMillis(now);
        String type = clock.stopwatch ? "Stopwatch" : "Timer";
        return clock.title + " · " + (clock.paused ? "Paused · " : type + " · ")
                + formatDuration(millis);
    }

    private String formatFocusClockLine(SharedPreferences prefs, long now) {
        boolean stopwatch = prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false);
        boolean paused = prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false);
        long millis;
        if (stopwatch) {
            millis = StopwatchTime.elapsedMillis(
                    prefs.getLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS,
                            prefs.getInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0)
                                    * 1000L),
                    prefs.getLong(TimerAlarmScheduler.KEY_START_MILLIS, now),
                    prefs.getLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, 0L),
                    now, SystemClock.elapsedRealtime(), !paused);
        } else {
            millis = paused
                    ? prefs.getLong(TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L)
                    : Math.max(0L, prefs.getLong(
                            TimerAlarmScheduler.KEY_END_MILLIS, now) - now);
        }
        String topic = prefs.getString(TimerAlarmScheduler.KEY_TOPIC, "").trim();
        return "Focus" + (topic.isEmpty() ? "" : " · " + topic)
                + " · " + (paused ? "Paused · " : stopwatch ? "Stopwatch · " : "Timer · ")
                + formatDuration(millis);
    }

    private void addTimerAction(
            NotificationCompat.Builder notification, String action, String label, int requestCode) {
        Intent actionIntent = new Intent(this, FocusTimerActionReceiver.class).setAction(action);
        PendingIntent pending = PendingIntent.getBroadcast(this, requestCode, actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        int icon = FocusTimerActionReceiver.ACTION_RESUME.equals(action)
                ? android.R.drawable.ic_media_play
                : FocusTimerActionReceiver.ACTION_PAUSE.equals(action)
                    ? android.R.drawable.ic_media_pause
                    : android.R.drawable.ic_menu_save;
        notification.addAction(icon, label, pending);
    }

    private String formatDuration(long millis) {
        long seconds = Math.max(0L, (millis + 999L) / 1000L);
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long remainder = seconds % 60L;
        return hours > 0
                ? String.format("%d:%02d:%02d", hours, minutes, remainder)
                : String.format("%02d:%02d", minutes, remainder);
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(timerWatchdog);
        releaseTimerWakeLock();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
