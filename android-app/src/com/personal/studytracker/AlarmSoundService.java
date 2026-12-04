package com.personal.studytracker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public final class AlarmSoundService extends Service {
    static final String EXTRA_TITLE = "title";
    static final String EXTRA_MESSAGE = "message";
    static final String EXTRA_USER_ALARM_ID = "user_alarm_id";
    static final String EXTRA_REMINDER = "daily_reminder";
    static final String EXTRA_REMINDER_KIND = "reminder_kind";
    static final String CHANNEL_ID = "focus_alarm";
    static final String MISSED_CHANNEL_ID = "missed_alarms";
    static final int NOTIFICATION_ID = 7304;
    private static final int MISSED_NOTIFICATION_ID = 7306;
    private static final long MAX_RING_DURATION_MS = 2 * 60 * 1000L;
    private static final String TAG = "StudyTrackerAlarm";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable stopAfterTimeout = this::stopAfterTimeout;
    private Ringtone ringtone;
    private PowerManager.WakeLock ringWakeLock;
    private boolean reminder;
    private String reminderKind;
    private String currentTitle;
    private String userAlarmId;
    private String userAlarmTime;
    private String userAlarmDate;
    private int userAlarmRepeatDays;
    private String userAlarmSound;
    private int userAlarmSnoozeMinutes;
    private boolean userAlarmDeleteAfterRinging;

    @Override public void onCreate() {
        super.onCreate();
        ensureNotificationChannel(this);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String title = intent == null ? "Focus timer complete"
                : intent.getStringExtra(EXTRA_TITLE);
        String message = intent == null ? "Your study session is complete."
                : intent.getStringExtra(EXTRA_MESSAGE);
        reminder = intent != null && intent.getBooleanExtra(EXTRA_REMINDER, false);
        reminderKind = intent == null ? null : intent.getStringExtra(EXTRA_REMINDER_KIND);
        userAlarmId = intent == null ? null : intent.getStringExtra(EXTRA_USER_ALARM_ID);
        currentTitle = title == null ? "Focus timer complete" : title;
        userAlarmTime = intent == null ? null
                : intent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_TIME);
        userAlarmDate = intent == null ? null
                : intent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_DATE);
        userAlarmRepeatDays = intent == null ? 0
                : intent.getIntExtra(UserAlarmScheduler.EXTRA_REPEAT_DAYS, 0);
        userAlarmSound = intent == null ? ""
                : intent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_SOUND);
        userAlarmSnoozeMinutes = intent == null ? 10
                : intent.getIntExtra(UserAlarmScheduler.EXTRA_SNOOZE_MINUTES, 10);
        userAlarmDeleteAfterRinging = intent != null && intent.getBooleanExtra(
                UserAlarmScheduler.EXTRA_DELETE_AFTER_RINGING, false);
        String soundValue = intent == null ? null
                : intent.getStringExtra(DailyReminderScheduler.EXTRA_SOUND);
        startForeground(NOTIFICATION_ID, buildNotification(title, message, reminder));
        acquireRingWakeLock();
        startAlarmFeedback(soundValue);
        handler.removeCallbacks(stopAfterTimeout);
        handler.postDelayed(stopAfterTimeout, MAX_RING_DURATION_MS);
        return START_NOT_STICKY;
    }

    private void acquireRingWakeLock() {
        PowerManager powerManager = getSystemService(PowerManager.class);
        if (powerManager == null) return;
        if (ringWakeLock == null) {
            ringWakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, getPackageName() + ":AlarmSound");
            ringWakeLock.setReferenceCounted(false);
        }
        if (ringWakeLock.isHeld()) ringWakeLock.release();
        ringWakeLock.acquire(MAX_RING_DURATION_MS);
    }

    private Notification buildNotification(String title, String message, boolean reminder) {
        Intent stopIntent = new Intent(this, AlarmActionReceiver.class)
                .setAction(userAlarmId != null ? AlarmActionReceiver.ACTION_STOP_USER_ALARM
                        : reminder ? AlarmActionReceiver.ACTION_STOP_REMINDER
                        : AlarmActionReceiver.ACTION_STOP)
                .putExtra(DailyReminderScheduler.EXTRA_KIND, reminderKind)
                .putExtra(UserAlarmScheduler.EXTRA_ALARM_ID, userAlarmId);
        int actionRequestCode = userAlarmId == null ? 1 : userAlarmId.hashCode();
        PendingIntent stop = PendingIntent.getBroadcast(this, actionRequestCode, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent openIntent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (userAlarmId != null) {
            openIntent.putExtra(MainActivity.EXTRA_OPEN_CLOCK, true)
                    .putExtra(MainActivity.EXTRA_CLOCK_SECTION, "Alarm");
        } else if (!reminder) {
            openIntent.putExtra(MainActivity.EXTRA_OPEN_CLOCK, true)
                    .putExtra(MainActivity.EXTRA_CLOCK_SECTION, "Timer");
        }
        PendingIntent open = PendingIntent.getActivity(this, 3, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent ringingIntent = new Intent(this, AlarmRingingActivity.class)
                .setAction("com.personal.studytracker.action.SHOW_RINGING_ALARM")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_MESSAGE, message)
                .putExtra(UserAlarmScheduler.EXTRA_ALARM_ID, userAlarmId)
                .putExtra(UserAlarmScheduler.EXTRA_ALARM_TITLE, currentTitle)
                .putExtra(UserAlarmScheduler.EXTRA_ALARM_TIME, userAlarmTime)
                .putExtra(UserAlarmScheduler.EXTRA_ALARM_DATE, userAlarmDate)
                .putExtra(UserAlarmScheduler.EXTRA_REPEAT_DAYS, userAlarmRepeatDays)
                .putExtra(UserAlarmScheduler.EXTRA_ALARM_SOUND, userAlarmSound)
                .putExtra(UserAlarmScheduler.EXTRA_SNOOZE_MINUTES, userAlarmSnoozeMinutes)
                .putExtra(UserAlarmScheduler.EXTRA_DELETE_AFTER_RINGING,
                        userAlarmDeleteAfterRinging);
        PendingIntent ringing = PendingIntent.getActivity(this,
                userAlarmId == null ? 4 : userAlarmId.hashCode() + 2, ringingIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title == null ? "Focus timer complete" : title)
                .setContentText(message == null ? "Your study session is complete." : message)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOngoing(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(reminder ? open : ringing)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setForegroundServiceBehavior(
                        NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Dismiss", stop);
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (!reminder && (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                || (notificationManager != null
                    && notificationManager.canUseFullScreenIntent()))) {
            notification.setFullScreenIntent(ringing, true);
        }
        if (userAlarmId != null) {
            Intent snoozeIntent = new Intent(this, AlarmActionReceiver.class)
                    .setAction(AlarmActionReceiver.ACTION_SNOOZE_USER_ALARM)
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_ID, userAlarmId)
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_TITLE, currentTitle)
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_TIME, userAlarmTime)
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_DATE, userAlarmDate)
                    .putExtra(UserAlarmScheduler.EXTRA_REPEAT_DAYS, userAlarmRepeatDays)
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_SOUND, userAlarmSound)
                    .putExtra(UserAlarmScheduler.EXTRA_SNOOZE_MINUTES, userAlarmSnoozeMinutes)
                    .putExtra(UserAlarmScheduler.EXTRA_DELETE_AFTER_RINGING,
                            userAlarmDeleteAfterRinging);
            PendingIntent snooze = PendingIntent.getBroadcast(this,
                    actionRequestCode + 1, snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            notification.addAction(android.R.drawable.ic_lock_idle_alarm, "Snooze 5 min", snooze);
        } else if (!reminder) {
            Intent snoozeIntent = new Intent(this, AlarmActionReceiver.class)
                    .setAction(AlarmActionReceiver.ACTION_SNOOZE);
            PendingIntent snooze = PendingIntent.getBroadcast(this, 2, snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            notification.addAction(android.R.drawable.ic_lock_idle_alarm, "Snooze 5 min", snooze);
        } else if (reminderKind != null) {
            Intent snoozeIntent = new Intent(this, AlarmActionReceiver.class)
                    .setAction(AlarmActionReceiver.ACTION_SNOOZE_REMINDER)
                    .putExtra(DailyReminderScheduler.EXTRA_KIND, reminderKind);
            int requestCode = DailyReminderScheduler.MORNING.equals(reminderKind) ? 4 : 5;
            PendingIntent snooze = PendingIntent.getBroadcast(this, requestCode, snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            notification.addAction(android.R.drawable.ic_lock_idle_alarm, "Snooze 5 min", snooze);
        }
        return notification.build();
    }

    static void ensureNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager =
                context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Focus timer alarms", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Sound when a focus countdown or reminder is due");
            channel.setSound(null, null);
            channel.enableVibration(false);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(MISSED_CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    MISSED_CHANNEL_ID, "Missed alarms", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Quiet notices for alarms that ended or were missed");
            channel.setSound(null, null);
            channel.enableVibration(false);
            manager.createNotificationChannel(channel);
        }
    }

    static boolean notificationsAvailable(Context context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;
        NotificationManager manager =
                context.getSystemService(NotificationManager.class);
        if (manager == null) return false;
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL_ID);
        return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static void stop(Context context) {
        context.stopService(new Intent(context, AlarmSoundService.class));
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) manager.cancel(NOTIFICATION_ID);
    }

    static void postMissedAlarmNotification(
            Context context, String alarmId, String title, String message) {
        ensureNotificationChannel(context);
        Intent openIntent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_CLOCK, true)
                .putExtra(MainActivity.EXTRA_CLOCK_SECTION, "Alarm");
        int requestCode = alarmId == null ? MISSED_NOTIFICATION_ID : alarmId.hashCode();
        PendingIntent open = PendingIntent.getActivity(context, requestCode, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new NotificationCompat.Builder(context, MISSED_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Missed alarm · "
                        + (title == null || title.trim().isEmpty() ? "Alarm" : title))
                .setContentText(message == null ? "Your alarm was not answered." : message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build();
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            Log.e(TAG, "Could not notify about a missed alarm: notification service unavailable");
            return;
        }
        try {
            manager.notify(requestCode, notification);
        } catch (SecurityException exception) {
            Log.e(TAG, "Could not show missed-alarm notification; notifications are blocked",
                    exception);
        }
    }

    private void stopAfterTimeout() {
        postMissedAlarmNotification(this, userAlarmId, currentTitle,
                "The alarm stopped after ringing for two minutes without being answered.");
        stopSelf();
    }

    private void startAlarmFeedback(String soundValue) {
        stopAlarmFeedback();
        Uri sound = soundValue == null || soundValue.isEmpty() ? null : Uri.parse(soundValue);
        if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        ringtone = createRingtone(sound);
        Uri defaultAlarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (ringtone == null && (defaultAlarm == null || !defaultAlarm.equals(sound))) {
            Log.w(TAG, "Selected reminder sound is unavailable; using the device alarm sound");
            ringtone = createRingtone(defaultAlarm);
        }
        if (ringtone != null) {
            ringtone.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ringtone.setLooping(true);
            try {
                ringtone.play();
            } catch (RuntimeException exception) {
                Log.e(TAG, "Could not play the selected alarm sound", exception);
                ringtone = null;
            }
        }
    }

    private Ringtone createRingtone(Uri sound) {
        if (sound == null) return null;
        try {
            return RingtoneManager.getRingtone(getApplicationContext(), sound);
        } catch (RuntimeException exception) {
            Log.w(TAG, "Could not load alarm sound " + sound, exception);
            return null;
        }
    }

    private void stopAlarmFeedback() {
        if (ringtone != null) {
            ringtone.stop();
            ringtone = null;
        }
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(stopAfterTimeout);
        stopAlarmFeedback();
        if (ringWakeLock != null && ringWakeLock.isHeld()) ringWakeLock.release();
        stopForeground(STOP_FOREGROUND_REMOVE);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.cancel(NOTIFICATION_ID);
        if (!reminder && userAlarmId == null) {
            getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                    .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                    .apply();
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
