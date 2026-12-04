package com.personal.studytracker;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class AlarmRingingActivity extends Activity {
    private static final String BACKGROUND = "#102F2A";
    private static final String FOREGROUND = "#F2F7F1";
    private static final String MUTED = "#B6CCBD";
    private static final String MINT = "#B8E3C5";

    private Intent alarmIntent;
    private GestureDetector gestureDetector;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showOverLockScreen();
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        gestureDetector = new GestureDetector(this,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onDown(MotionEvent event) {
                        return true;
                    }

                    @Override public boolean onFling(MotionEvent start, MotionEvent end,
                            float velocityX, float velocityY) {
                        float deltaX = end.getX() - start.getX();
                        float deltaY = end.getY() - start.getY();
                        if (Math.abs(deltaX) < dp(96)
                                || Math.abs(deltaX) <= Math.abs(deltaY) * 1.25f
                                || Math.abs(velocityX) < dp(500)) {
                            return false;
                        }
                        sendAlarmAction(deltaX < 0);
                        return true;
                    }
                });
        render(getIntent());
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        gestureDetector.onTouchEvent(event);
        return super.dispatchTouchEvent(event);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        render(intent);
    }

    private void showOverLockScreen() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
    }

    private void render(Intent intent) {
        alarmIntent = intent == null ? new Intent() : intent;
        String title = alarmIntent.getStringExtra(AlarmSoundService.EXTRA_TITLE);
        String message = alarmIntent.getStringExtra(AlarmSoundService.EXTRA_MESSAGE);
        String alarmId = alarmIntent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_ID);
        boolean userAlarm = alarmId != null && !alarmId.isEmpty();
        int snoozeMinutes = userAlarm ? alarmIntent.getIntExtra(
                UserAlarmScheduler.EXTRA_SNOOZE_MINUTES, 10) : 5;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(32));
        root.setBackgroundColor(Color.parseColor(BACKGROUND));

        TextView brand = label("SYLVARA", 13, true, MUTED);
        brand.setLetterSpacing(0.16f);
        root.addView(brand, centeredParams(dp(36)));

        String clock = LocalTime.now().format(DateTimeFormatter.ofPattern(
                android.text.format.DateFormat.is24HourFormat(this)
                        ? "HH:mm" : "h:mm", Locale.getDefault()));
        TextView time = label(clock, 68, false, FOREGROUND);
        time.setContentDescription("Current time " + clock);
        root.addView(time, centeredParams(dp(92)));

        TextView heading = label(userAlarm
                ? (title == null || title.trim().isEmpty() ? "Alarm" : title)
                : "Timer complete", 26, true, FOREGROUND);
        root.addView(heading, centeredParams(LinearLayout.LayoutParams.WRAP_CONTENT));

        if (message != null && !message.trim().isEmpty()) {
            TextView detail = label(message, 15, false, MUTED);
            detail.setPadding(0, dp(12), 0, dp(28));
            root.addView(detail, centeredParams(LinearLayout.LayoutParams.WRAP_CONTENT));
        } else {
            root.addView(new TextView(this), centeredParams(dp(28)));
        }

        Button snooze = new Button(this);
        snooze.setText("Snooze · " + snoozeMinutes + " min");
        snooze.setTextColor(Color.parseColor(BACKGROUND));
        snooze.setTextSize(16);
        snooze.setAllCaps(false);
        snooze.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor(MINT)));
        snooze.setOnClickListener(view -> sendAlarmAction(true));
        root.addView(snooze, matchWidthParams(dp(56)));

        Button dismiss = new Button(this);
        dismiss.setText("Dismiss");
        dismiss.setTextColor(Color.parseColor(FOREGROUND));
        dismiss.setTextSize(15);
        dismiss.setAllCaps(false);
        dismiss.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor("#31584D")));
        dismiss.setOnClickListener(view -> sendAlarmAction(false));
        LinearLayout.LayoutParams dismissParams = matchWidthParams(dp(52));
        dismissParams.topMargin = dp(12);
        root.addView(dismiss, dismissParams);

        TextView swipeHint = label("Swipe left to snooze · right to dismiss",
                13, false, MUTED);
        LinearLayout.LayoutParams hintParams = centeredParams(dp(40));
        hintParams.topMargin = dp(20);
        root.addView(swipeHint, hintParams);

        setContentView(root);
    }

    private void sendAlarmAction(boolean snooze) {
        String alarmId = alarmIntent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_ID);
        boolean userAlarm = alarmId != null && !alarmId.isEmpty();
        Intent action = new Intent(this, AlarmActionReceiver.class)
                .setAction(userAlarm
                        ? snooze ? AlarmActionReceiver.ACTION_SNOOZE_USER_ALARM
                                : AlarmActionReceiver.ACTION_STOP_USER_ALARM
                        : snooze ? AlarmActionReceiver.ACTION_SNOOZE
                                : AlarmActionReceiver.ACTION_STOP);
        if (userAlarm) {
            action.putExtra(UserAlarmScheduler.EXTRA_ALARM_ID, alarmId)
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_TITLE,
                            alarmIntent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_TITLE))
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_TIME,
                            alarmIntent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_TIME))
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_DATE,
                            alarmIntent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_DATE))
                    .putExtra(UserAlarmScheduler.EXTRA_REPEAT_DAYS,
                            alarmIntent.getIntExtra(UserAlarmScheduler.EXTRA_REPEAT_DAYS, 0))
                    .putExtra(UserAlarmScheduler.EXTRA_ALARM_SOUND,
                            alarmIntent.getStringExtra(UserAlarmScheduler.EXTRA_ALARM_SOUND))
                    .putExtra(UserAlarmScheduler.EXTRA_SNOOZE_MINUTES,
                            alarmIntent.getIntExtra(UserAlarmScheduler.EXTRA_SNOOZE_MINUTES, 10))
                    .putExtra(UserAlarmScheduler.EXTRA_DELETE_AFTER_RINGING,
                            alarmIntent.getBooleanExtra(
                                    UserAlarmScheduler.EXTRA_DELETE_AFTER_RINGING, false));
        }
        sendBroadcast(action);
        finish();
    }

    private TextView label(String value, int sizeSp, boolean medium, String color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(sizeSp);
        text.setTextColor(Color.parseColor(color));
        text.setGravity(Gravity.CENTER);
        if (medium) {
            text.setTypeface(android.graphics.Typeface.create(
                    "sans-serif-medium", android.graphics.Typeface.NORMAL));
        }
        return text;
    }

    private LinearLayout.LayoutParams centeredParams(int height) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, height);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        return params;
    }

    private LinearLayout.LayoutParams matchWidthParams(int height) {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, height);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
