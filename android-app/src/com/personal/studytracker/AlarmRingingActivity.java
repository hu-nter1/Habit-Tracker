package com.personal.studytracker;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.animation.DecelerateInterpolator;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class AlarmRingingActivity extends Activity {
    private static final String BACKGROUND = "#102F2A";
    private static final String FOREGROUND = "#F2F7F1";
    private static final String MUTED = "#B6CCBD";
    private static final String ACTION_COLOR = "#B8E3C5";

    private Intent alarmIntent;
    private LinearLayout alarmScreen;
    private TextView swipeHint;
    private float downX;
    private float downY;
    private float lastY;
    private long lastEventTime;
    private float swipeVelocityY;
    private int minimumFlingVelocity;
    private boolean actionCommitted;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showOverLockScreen();
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        minimumFlingVelocity = ViewConfiguration.get(this).getScaledMinimumFlingVelocity();
        render(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        actionCommitted = false;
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

        LinearLayout root = new LinearLayout(this);
        alarmScreen = root;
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

        TextView swipeHint = label("Swipe up to dismiss · down to snooze",
                13, false, MUTED);
        this.swipeHint = swipeHint;
        LinearLayout.LayoutParams hintParams = centeredParams(dp(40));
        hintParams.topMargin = dp(20);
        root.addView(swipeHint, hintParams);

        root.setOnTouchListener(this::handleSwipe);
        setContentView(root);
    }

    private boolean handleSwipe(View view, MotionEvent event) {
        if (actionCommitted) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX();
                downY = event.getRawY();
                lastY = downY;
                lastEventTime = event.getEventTime();
                swipeVelocityY = 0f;
                return true;
            case MotionEvent.ACTION_MOVE:
                float currentY = event.getRawY();
                updateSwipeVelocity(currentY, event.getEventTime());
                float deltaY = currentY - downY;
                float deltaX = event.getRawX() - downX;
                if (Math.abs(deltaY) > dp(12)
                        && Math.abs(deltaY) > Math.abs(deltaX) * 1.1f) {
                    alarmScreen.setTranslationY(deltaY);
                    alarmScreen.setRotation(deltaY / Math.max(1, alarmScreen.getHeight()) * 3f);
                    updateSwipeHint(deltaY);
                }
                return true;
            case MotionEvent.ACTION_UP:
                float endY = event.getRawY();
                updateSwipeVelocity(endY, event.getEventTime());
                float distanceY = endY - downY;
                float distanceX = event.getRawX() - downX;
                boolean verticalFling = Math.abs(swipeVelocityY) >= minimumFlingVelocity
                        && Math.abs(distanceY) > Math.abs(distanceX) * 1.1f;
                boolean passedDistance = Math.abs(distanceY)
                        >= Math.max(dp(72), alarmScreen.getHeight() * 0.18f);
                if ((passedDistance && Math.abs(distanceY) > Math.abs(distanceX) * 1.1f)
                        || verticalFling) {
                    animateSwipeAway(verticalFling
                            ? swipeVelocityY > 0 : distanceY > 0);
                } else {
                    resetSwipe();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                resetSwipe();
                return true;
            default:
                return true;
        }
    }

    private void updateSwipeVelocity(float currentY, long eventTime) {
        long elapsed = eventTime - lastEventTime;
        if (elapsed > 0) swipeVelocityY = (currentY - lastY) * 1000f / elapsed;
        lastY = currentY;
        lastEventTime = eventTime;
    }

    private void updateSwipeHint(float deltaY) {
        boolean snoozing = deltaY > 0;
        String text = snoozing ? "↓ Snooze alarm" : "↑ Dismiss alarm";
        if (!text.contentEquals(swipeHint.getText())) {
            swipeHint.setText(text);
            swipeHint.setTextColor(Color.parseColor(ACTION_COLOR));
        }
        float progress = Math.min(1f, Math.abs(deltaY) / Math.max(1, dp(160)));
        swipeHint.setAlpha(0.65f + progress * 0.35f);
        swipeHint.setScaleX(0.96f + progress * 0.04f);
        swipeHint.setScaleY(0.96f + progress * 0.04f);
    }

    private void animateSwipeAway(boolean snooze) {
        actionCommitted = true;
        swipeHint.setText(snooze ? "Snoozing…" : "Dismissed");
        float direction = snooze ? 1f : -1f;
        alarmScreen.animate()
                .translationY(direction * alarmScreen.getHeight())
                .rotation(direction * 3f)
                .alpha(0.25f)
                .setDuration(240)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(() -> sendAlarmAction(snooze))
                .start();
    }

    private void resetSwipe() {
        alarmScreen.animate().cancel();
        alarmScreen.animate()
                .translationY(0f)
                .rotation(0f)
                .alpha(1f)
                .setDuration(200)
                .setInterpolator(new DecelerateInterpolator())
                .start();
        swipeHint.setText("Swipe up to dismiss · down to snooze");
        swipeHint.setTextColor(Color.parseColor(MUTED));
        swipeHint.setAlpha(1f);
        swipeHint.setScaleX(1f);
        swipeHint.setScaleY(1f);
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

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
