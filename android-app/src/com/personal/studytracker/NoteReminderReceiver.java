package com.personal.studytracker;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import androidx.core.content.ContextCompat;

final class NoteReminderReceiver extends BroadcastReceiver {
    private static final String TAG = "StudyTrackerNotes";
    private static final String CHANNEL_ID = "note_reminders";

    @Override public void onReceive(Context context, Intent intent) {
        String noteId = intent == null ? null
                : intent.getStringExtra(NoteReminderScheduler.EXTRA_NOTE_ID);
        if (TextUtils.isEmpty(noteId)) {
            Log.e(TAG, "Received a note reminder without a note ID");
            return;
        }
        NoteStore.Note note = NoteStore.find(context, noteId);
        if (note == null || note.reminderAt <= 0L) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Notification permission is unavailable; note reminder was not shown");
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            Log.e(TAG, "NotificationManager unavailable; note reminder was not shown");
            return;
        }
        note = NoteStore.clearReminder(context, noteId);
        if (note == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                    "Note reminders", NotificationManager.IMPORTANCE_DEFAULT));
        }
        int notificationId = NoteReminderScheduler.notificationId(noteId);
        Intent open = new Intent(context, MainActivity.class)
                .putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, noteId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(context, notificationId, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder notification = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        String title = note.title.trim().isEmpty() ? "Note reminder" : note.title.trim();
        notification.setSmallIcon(R.drawable.ic_tab_notes)
                .setContentTitle(title)
                .setContentText("You set a reminder for this note.")
                .setContentIntent(content)
                .setAutoCancel(true);
        manager.notify(notificationId, notification.build());
    }
}
