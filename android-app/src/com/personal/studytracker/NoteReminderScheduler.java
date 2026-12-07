package com.personal.studytracker;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import java.util.List;

final class NoteReminderScheduler {
    static final String EXTRA_NOTE_ID = "note_reminder_id";
    private static final String TAG = "StudyTrackerNotes";

    static void schedule(Context context, String noteId, long reminderAt) {
        cancel(context, noteId);
        if (reminderAt <= 0L) return;
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        if (alarms == null) {
            Log.e(TAG, "AlarmManager unavailable; note reminder was not scheduled");
            return;
        }
        PendingIntent pending = pendingIntent(context, noteId, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                        Math.max(System.currentTimeMillis(), reminderAt), pending);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                        Math.max(System.currentTimeMillis(), reminderAt), pending);
            } else {
                alarms.setExact(AlarmManager.RTC_WAKEUP,
                        Math.max(System.currentTimeMillis(), reminderAt), pending);
            }
        } catch (SecurityException exception) {
            Log.w(TAG, "Exact alarm access unavailable; using an inexact note reminder", exception);
            alarms.set(AlarmManager.RTC_WAKEUP,
                    Math.max(System.currentTimeMillis(), reminderAt), pending);
        }
    }

    static void scheduleAll(Context context) {
        List<NoteStore.Note> notes = NoteStore.getNotes(context);
        for (NoteStore.Note note : notes) {
            if (note.reminderAt > 0L) schedule(context, note.id, note.reminderAt);
        }
    }

    static void cancel(Context context, String noteId) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent pending = pendingIntent(context, noteId, PendingIntent.FLAG_NO_CREATE);
        if (pending != null) {
            if (alarms != null) alarms.cancel(pending);
            pending.cancel();
        }
        android.app.NotificationManager notifications =
                context.getSystemService(android.app.NotificationManager.class);
        if (notifications != null) notifications.cancel(notificationId(noteId));
    }

    static int notificationId(String noteId) {
        int id = noteId.hashCode() & Integer.MAX_VALUE;
        return id == 0 ? 1 : id;
    }

    private static PendingIntent pendingIntent(Context context, String noteId, int flag) {
        Intent intent = new Intent(context, NoteReminderReceiver.class)
                .setData(Uri.parse("sylvara://note-reminder/" + Uri.encode(noteId)))
                .putExtra(EXTRA_NOTE_ID, noteId);
        return PendingIntent.getBroadcast(context, 0, intent,
                flag | PendingIntent.FLAG_IMMUTABLE);
    }

    private NoteReminderScheduler() {}
}
