package com.personal.studytracker;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import android.util.Base64;

final class MultiTimerStore {
    private static final String TAG = "StudyTrackerClocks";
    private static final String PREFS = "multi_clocks";
    private static final String KEY_CLOCKS = "clocks";
    private static final String KEY_TOPIC_CREDIT_PREFIX = "topic_credit_";
    private static final Object LOCK = new Object();
    static final String EXTRA_CLOCK_ID = "clock_id";
    private static final int REQUEST_BASE = 19000;

    static final class Clock {
        final String id;
        final String title;
        final boolean stopwatch;
        final String topicId;
        final String topicName;
        final long durationMillis;
        final long accumulatedMillis;
        final long startedAtMillis;
        final boolean paused;
        final boolean complete;
        final boolean logged;
        final List<Long> laps;

        Clock(String id, String title, boolean stopwatch, String topicId, String topicName,
                long durationMillis, long accumulatedMillis, long startedAtMillis,
                boolean paused, boolean complete, boolean logged, List<Long> laps) {
            this.id = id;
            this.title = title;
            this.stopwatch = stopwatch;
            this.topicId = topicId;
            this.topicName = topicName;
            this.durationMillis = durationMillis;
            this.accumulatedMillis = accumulatedMillis;
            this.startedAtMillis = startedAtMillis;
            this.paused = paused;
            this.complete = complete;
            this.logged = logged;
            this.laps = laps;
        }

        boolean isRunning() {
            return !paused && !complete;
        }

        long elapsedMillis(long now) {
            if (stopwatch) {
                return accumulatedMillis
                        + (isRunning() ? Math.max(0L, now - startedAtMillis) : 0L);
            }
            return durationMillis - remainingMillis(now);
        }

        long remainingMillis(long now) {
            if (stopwatch) return 0L;
            if (complete) return 0L;
            return Math.max(0L, accumulatedMillis
                    - (isRunning() ? Math.max(0L, now - startedAtMillis) : 0L));
        }
    }

    static List<Clock> getClocks(Context context) {
        synchronized (LOCK) {
            return read(context);
        }
    }

    static Clock create(Context context, String title, boolean stopwatch, int minutes,
            String topicId, String topicName, long now) {
        return createWithDurationSeconds(context, title, stopwatch, minutes * 60,
                topicId, topicName, now);
    }

    static Clock createWithDurationSeconds(Context context, String title, boolean stopwatch,
            int durationSeconds, String topicId, String topicName, long now) {
        synchronized (LOCK) {
            List<Clock> clocks = read(context);
            for (Clock clock : clocks) {
                if (clock.stopwatch == stopwatch) {
                    throw new IllegalStateException(stopwatch
                            ? "A stopwatch is already running or saved."
                            : "A timer is already running or saved.");
                }
            }
            String id = UUID.randomUUID().toString();
            Clock clock = new Clock(id, title, stopwatch, topicId, topicName,
                    stopwatch ? 0L : durationSeconds * 1000L,
                    stopwatch ? 0L : durationSeconds * 1000L,
                    now, false, false, false, new ArrayList<>());
            clocks.add(clock);
            write(context, clocks);
            if (!stopwatch) schedule(context, clock);
            FocusTimerNotificationService.sync(context);
            return clock;
        }
    }

    static Clock pause(Context context, String id, long now) {
        Clock clock = update(context, id, value -> new Clock(value.id, value.title, value.stopwatch,
                value.topicId, value.topicName, value.durationMillis,
                value.stopwatch ? value.elapsedMillis(now) : value.remainingMillis(now),
                value.startedAtMillis, true, value.complete, value.logged,
                new ArrayList<>(value.laps)));
        if (!clock.stopwatch) cancel(context, clock.id);
        FocusTimerNotificationService.sync(context);
        return clock;
    }

    static Clock resume(Context context, String id, long now) {
        Clock clock = update(context, id, value -> new Clock(value.id, value.title,
                value.stopwatch, value.topicId, value.topicName, value.durationMillis,
                value.accumulatedMillis, now, false, value.complete,
                value.logged,
                new ArrayList<>(value.laps)));
        if (!clock.stopwatch) schedule(context, clock);
        FocusTimerNotificationService.sync(context);
        return clock;
    }

    static Clock addLap(Context context, String id, long now) {
        return update(context, id, clock -> {
            List<Long> laps = new ArrayList<>(clock.laps);
            laps.add(clock.elapsedMillis(now));
            return new Clock(clock.id, clock.title, true, clock.topicId, clock.topicName,
                    0L, clock.accumulatedMillis, clock.startedAtMillis,
                    clock.paused, clock.complete, clock.logged, laps);
        });
    }

    static Clock complete(Context context, String id) {
        return complete(context, id, false);
    }

    static Clock complete(Context context, String id, boolean logged) {
        long now = System.currentTimeMillis();
        Clock clock = update(context, id, value -> new Clock(value.id, value.title,
                value.stopwatch, value.topicId, value.topicName, value.durationMillis,
                value.stopwatch ? value.elapsedMillis(now) : value.durationMillis,
                value.startedAtMillis, true, true, logged,
                new ArrayList<>(value.laps)));
        cancel(context, clock.id);
        FocusTimerNotificationService.sync(context);
        return clock;
    }

    static Clock find(Context context, String id) {
        synchronized (LOCK) {
            for (Clock clock : read(context)) if (clock.id.equals(id)) return clock;
            return null;
        }
    }

    static void remove(Context context, String id) {
        synchronized (LOCK) {
            List<Clock> clocks = read(context);
            for (int i = 0; i < clocks.size(); i++) {
                Clock clock = clocks.get(i);
                if (!clock.id.equals(id)) continue;
                if (!clock.logged) credit(context, clock.topicId,
                        clock.elapsedMillis(System.currentTimeMillis()) / 1000L);
                clocks.remove(i);
                break;
            }
            write(context, clocks);
            cancel(context, id);
        }
    }

    static void removeIndependentTimers(Context context) {
        synchronized (LOCK) {
            List<Clock> clocks = read(context);
            boolean changed = false;
            long now = System.currentTimeMillis();
            for (int i = clocks.size() - 1; i >= 0; i--) {
                Clock clock = clocks.get(i);
                if (clock.stopwatch) continue;
                if (!clock.logged) {
                    credit(context, clock.topicId, clock.elapsedMillis(now) / 1000L);
                }
                cancel(context, clock.id);
                clocks.remove(i);
                changed = true;
            }
            if (changed) write(context, clocks);
        }
        FocusTimerNotificationService.sync(context);
    }

    static long topicStudySeconds(Context context, String topicId) {
        synchronized (LOCK) {
            long seconds = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getLong(topicCreditKey(topicId), 0L);
            long now = System.currentTimeMillis();
            for (Clock clock : read(context)) {
                if (!clock.logged && topicId.equals(clock.topicId)) {
                    seconds += clock.elapsedMillis(now) / 1000L;
                }
            }
            return seconds;
        }
    }

    static void creditTopicTime(Context context, String topicId, long seconds) {
        synchronized (LOCK) {
            credit(context, topicId, seconds);
        }
    }

    static long creditedTopicSeconds(Context context, String topicId) {
        synchronized (LOCK) {
            return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getLong(topicCreditKey(topicId), 0L);
        }
    }

    static Map<String, Long> exportTopicCredits(Context context) {
        synchronized (LOCK) {
            Map<String, ?> values = context.getSharedPreferences(
                    PREFS, Context.MODE_PRIVATE).getAll();
            Map<String, Long> credits = new HashMap<>();
            for (Map.Entry<String, ?> entry : values.entrySet()) {
                if (!entry.getKey().startsWith(KEY_TOPIC_CREDIT_PREFIX)) continue;
                if (!(entry.getValue() instanceof Long)) {
                    throw new IllegalStateException("Saved topic-time data is invalid.");
                }
                credits.put(entry.getKey().substring(KEY_TOPIC_CREDIT_PREFIX.length()),
                        (Long) entry.getValue());
            }
            return credits;
        }
    }

    static void restoreTopicCredits(Context context, Map<String, Long> credits) {
        synchronized (LOCK) {
            android.content.SharedPreferences prefs = context.getSharedPreferences(
                    PREFS, Context.MODE_PRIVATE);
            android.content.SharedPreferences.Editor editor = prefs.edit();
            for (String key : prefs.getAll().keySet()) {
                if (key.startsWith(KEY_TOPIC_CREDIT_PREFIX)) editor.remove(key);
            }
            for (Map.Entry<String, Long> entry : credits.entrySet()) {
                editor.putLong(topicCreditKey(entry.getKey()), entry.getValue());
            }
            editor.apply();
        }
    }

    static void restoreAlarms(Context context) {
        removeIndependentTimers(context);
        synchronized (LOCK) {
            long now = System.currentTimeMillis();
            for (Clock clock : read(context)) {
                if (!clock.stopwatch && clock.isRunning()) {
                    if (clock.remainingMillis(now) == 0L) {
                        complete(context, clock.id);
                        TimerAlarmReceiver.startAlarmService(context,
                                clock.title, "Your timer is complete.");
                    } else {
                        schedule(context, clock);
                    }
                }
            }
        }
        FocusTimerNotificationService.sync(context);
    }

    private interface ClockUpdate {
        Clock apply(Clock clock);
    }

    private static Clock update(Context context, String id, ClockUpdate update) {
        synchronized (LOCK) {
            List<Clock> clocks = read(context);
            for (int i = 0; i < clocks.size(); i++) {
                if (clocks.get(i).id.equals(id)) {
                    Clock changed = update.apply(clocks.get(i));
                    clocks.set(i, changed);
                    write(context, clocks);
                    return changed;
                }
            }
            throw new IllegalArgumentException("Unknown timer or stopwatch: " + id);
        }
    }

    private static List<Clock> read(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String encoded = prefs.getString(KEY_CLOCKS, "[]");
        List<Clock> clocks = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(encoded);
            for (int i = 0; i < array.length(); i++) {
                JSONObject value = array.getJSONObject(i);
                JSONArray encodedLaps = value.optJSONArray("laps");
                List<Long> laps = new ArrayList<>();
                if (encodedLaps != null) {
                    for (int lap = 0; lap < encodedLaps.length(); lap++) {
                        laps.add(encodedLaps.getLong(lap));
                    }
                }
                clocks.add(new Clock(value.getString("id"), value.getString("title"),
                        value.getBoolean("stopwatch"), value.optString("topic_id", ""),
                        value.optString("topic_name", ""), value.getLong("duration"),
                        value.getLong("accumulated"), value.getLong("started_at"),
                        value.getBoolean("paused"), value.getBoolean("complete"),
                        value.optBoolean("logged", false), laps));
            }
        } catch (JSONException exception) {
            Log.e(TAG, "Saved timer data is invalid", exception);
            throw new IllegalStateException("Could not read saved timers and stopwatches",
                    exception);
        }
        List<Clock> limitedClocks = new ArrayList<>();
        boolean hasTimer = false;
        boolean hasStopwatch = false;
        boolean removedDuplicates = false;
        long now = System.currentTimeMillis();
        for (Clock clock : clocks) {
            boolean alreadyHasType = clock.stopwatch ? hasStopwatch : hasTimer;
            if (alreadyHasType) {
                if (!clock.logged) {
                    credit(context, clock.topicId, clock.elapsedMillis(now) / 1000L);
                }
                cancel(context, clock.id);
                removedDuplicates = true;
                Log.w(TAG, "Removed extra saved "
                        + (clock.stopwatch ? "stopwatch" : "timer")
                        + " because only one of each is supported");
                continue;
            }
            if (clock.stopwatch) hasStopwatch = true;
            else hasTimer = true;
            limitedClocks.add(clock);
        }
        if (removedDuplicates) write(context, limitedClocks);
        return limitedClocks;
    }

    private static void write(Context context, List<Clock> clocks) {
        JSONArray array = new JSONArray();
        try {
            for (Clock clock : clocks) {
                JSONObject value = new JSONObject()
                        .put("id", clock.id)
                        .put("title", clock.title)
                        .put("stopwatch", clock.stopwatch)
                        .put("topic_id", clock.topicId)
                        .put("topic_name", clock.topicName)
                        .put("duration", clock.durationMillis)
                        .put("accumulated", clock.accumulatedMillis)
                        .put("started_at", clock.startedAtMillis)
                        .put("paused", clock.paused)
                        .put("complete", clock.complete)
                        .put("logged", clock.logged);
                JSONArray laps = new JSONArray();
                for (long lap : clock.laps) laps.put(lap);
                value.put("laps", laps);
                array.put(value);
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not save timers and stopwatches", exception);
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_CLOCKS, array.toString()).apply();
    }

    private static void credit(Context context, String topicId, long seconds) {
        if (seconds <= 0L || topicId == null || topicId.isEmpty()) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String key = topicCreditKey(topicId);
        prefs.edit().putLong(key, prefs.getLong(key, 0L) + seconds).apply();
    }

    private static String topicCreditKey(String topicId) {
        String encoded = Base64.encodeToString(topicId.getBytes(StandardCharsets.UTF_8),
                Base64.NO_WRAP | Base64.URL_SAFE);
        return KEY_TOPIC_CREDIT_PREFIX + encoded;
    }

    private static void schedule(Context context, Clock clock) {
        long endAt = System.currentTimeMillis() + clock.remainingMillis(System.currentTimeMillis());
        android.content.Intent intent = new android.content.Intent(context, MultiTimerReceiver.class)
                .putExtra(EXTRA_CLOCK_ID, clock.id)
                .setData(Uri.parse("sylvara://multi-timer/" + clock.id));
        android.app.AlarmManager manager =
                (android.app.AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        int requestCode = REQUEST_BASE + (clock.id.hashCode() & 0x3fff);
        android.app.PendingIntent pending = android.app.PendingIntent.getBroadcast(context,
                requestCode, intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
                        | android.app.PendingIntent.FLAG_IMMUTABLE);
        try {
            if (TimerAlarmScheduler.canScheduleExact(context)) {
                TimerAlarmScheduler.scheduleAlarmClock(
                        context, manager, endAt, pending, requestCode);
            } else {
                manager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP,
                        endAt, pending);
            }
        } catch (SecurityException exception) {
            Log.w(TAG, "Alarm-clock access changed; using an inexact alarm", exception);
            manager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, endAt, pending);
        }
    }

    private static void cancel(Context context, String id) {
        android.content.Intent intent = new android.content.Intent(context, MultiTimerReceiver.class)
                .putExtra(EXTRA_CLOCK_ID, id)
                .setData(Uri.parse("sylvara://multi-timer/" + id));
        android.app.PendingIntent pending = android.app.PendingIntent.getBroadcast(context,
                REQUEST_BASE + (id.hashCode() & 0x3fff), intent,
                android.app.PendingIntent.FLAG_NO_CREATE
                        | android.app.PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) {
            android.app.AlarmManager manager =
                    (android.app.AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            manager.cancel(pending);
            pending.cancel();
        }
    }

    private MultiTimerStore() {}
}
