package com.personal.studytracker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.content.ContextCompat;

final class WeeklyReviewReceiver extends BroadcastReceiver {
    private static final String TAG = "StudyTrackerReminder";
    private static final String CHANNEL_ID = "weekly_review";
    private static final int NOTIFICATION_ID = 5101;

    static void ensureNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            Log.e(TAG, "NotificationManager unavailable; weekly reminder channel was not created");
            return;
        }
        manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                "Weekly review", NotificationManager.IMPORTANCE_DEFAULT));
    }

    @Override public void onReceive(Context context, Intent intent) {
        WeeklyReviewScheduler.scheduleNextAfterDelivery(context);
        if (!context.getSharedPreferences(WeeklyReviewScheduler.PREFS, Context.MODE_PRIVATE)
                .getBoolean(WeeklyReviewScheduler.KEY_ENABLED, false)) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context,
                android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Notification permission is unavailable; weekly reminder was not shown");
            return;
        }
        ensureNotificationChannel(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            Log.e(TAG, "NotificationManager unavailable; weekly reminder was not shown");
            return;
        }
        Intent openReview = new Intent(context, MainActivity.class);
        openReview.putExtra(MainActivity.EXTRA_OPEN_REVIEW, true);
        openReview.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPendingIntent = PendingIntent.getActivity(context, NOTIFICATION_ID,
                openReview, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder notification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        notification.setSmallIcon(R.drawable.ic_tab_reviews)
                .setContentTitle("Time for your weekly review")
                .setContentText("Take a few minutes to reflect on your week.")
                .setContentIntent(openPendingIntent)
                .setAutoCancel(true);
        manager.notify(NOTIFICATION_ID, notification.build());
    }
}
