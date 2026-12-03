package com.personal.studytracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.io.IOException;

public final class UserAlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "StudyTrackerUserAlarm";

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        try {
            UserAlarmScheduler.onAlarm(context, intent);
        } catch (IOException | RuntimeException exception) {
            Log.e(TAG, "Could not deliver the scheduled alarm", exception);
            String id = intent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_ID);
            String title = "Your alarm";
            try {
                for (UserAlarmScheduler.Alarm alarm : UserAlarmScheduler.getAlarms(context)) {
                    if (alarm.id.equals(id)) {
                        title = alarm.title;
                        break;
                    }
                }
            } catch (IOException readException) {
                exception.addSuppressed(readException);
            }
            AlarmSoundService.postMissedAlarmNotification(context, id, title,
                    "Sylvara could not deliver this alarm. Check alarm permissions.");
        }
    }
}
