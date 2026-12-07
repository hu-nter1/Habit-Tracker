package com.personal.studytracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public final class MultiTimerReceiver extends BroadcastReceiver {
    private static final String TAG = "StudyTrackerClocks";

    @Override public void onReceive(Context context, Intent intent) {
        String id = intent == null ? null
                : intent.getStringExtra(MultiTimerStore.EXTRA_CLOCK_ID);
        if (id == null || id.isEmpty()) return;
        try {
            MultiTimerStore.Clock clock = MultiTimerStore.find(context, id);
            if (clock == null || clock.stopwatch || !clock.isRunning()) return;
            if (clock.remainingMillis(System.currentTimeMillis()) > 0L) {
                MultiTimerStore.restoreAlarms(context);
                FocusTimerNotificationService.sync(context);
                return;
            }
            TimerAlarmReceiver.startAlarmService(context, clock.title, "Your timer is complete.");
            MultiTimerStore.complete(context, id);
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not finish the independent timer", exception);
        }
    }
}
