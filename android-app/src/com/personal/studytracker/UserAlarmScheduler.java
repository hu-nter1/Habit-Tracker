package com.personal.studytracker;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class UserAlarmScheduler {
    static final String EXTRA_ALARM_ID = "user_alarm_id";
    static final String EXTRA_EXPECTED_AT = "user_alarm_expected_at";
    static final String EXTRA_SNOOZE = "user_alarm_snooze";
    static final String EXTRA_ALARM_TITLE = "user_alarm_title";
    static final String EXTRA_ALARM_TIME = "user_alarm_time";
    static final String EXTRA_ALARM_DATE = "user_alarm_date";
    static final String EXTRA_REPEAT_DAYS = "user_alarm_repeat_days";
    static final String EXTRA_ALARM_SOUND = "user_alarm_sound";
    static final String EXTRA_SNOOZE_MINUTES = "user_alarm_snooze_minutes";
    static final String EXTRA_DELETE_AFTER_RINGING = "user_alarm_delete_after_ringing";
    static final String PREFS = "user_alarms";
    private static final String KEY_ALARMS = "alarms";
    private static final String TAG = "StudyTrackerUserAlarm";
    private static final long MISSED_GRACE_MILLIS = 5 * 60 * 1000L;

    static final class Alarm {
        final String id;
        final String title;
        final String time;
        final String date;
        final int repeatDaysMask;
        final boolean enabled;
        final long nextAtMillis;
        final String soundUri;
        final int snoozeMinutes;
        final boolean deleteAfterRinging;

        Alarm(String id, String title, String time, String date, int repeatDaysMask,
                boolean enabled, long nextAtMillis, String soundUri, int snoozeMinutes,
                boolean deleteAfterRinging) {
            this.id = id;
            this.title = title;
            this.time = time;
            this.date = date;
            this.repeatDaysMask = repeatDaysMask;
            this.enabled = enabled;
            this.nextAtMillis = nextAtMillis;
            this.soundUri = soundUri == null ? "" : soundUri;
            this.snoozeMinutes = snoozeMinutes;
            this.deleteAfterRinging = deleteAfterRinging;
        }

        String repeatDescription() {
            if (repeatDaysMask == 0) return date;
            if (repeatDaysMask == 127) return "Daily";
            String[] days = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < days.length; i++) {
                if ((repeatDaysMask & (1 << i)) == 0) continue;
                if (result.length() > 0) result.append(", ");
                result.append(days[i]);
            }
            return result.toString();
        }
    }

    static List<Alarm> getAlarms(Context context) throws IOException {
        String saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ALARMS, "[]");
        try {
            JSONArray array = new JSONArray(saved);
            List<Alarm> alarms = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                Alarm alarm = new Alarm(item.getString("id"), item.getString("title"),
                        item.getString("time"), item.optString("date", ""),
                        item.optInt("repeat_days", 0), item.optBoolean("enabled", false),
                        item.optLong("next_at", 0L), item.optString("sound_uri", ""),
                        item.optInt("snooze_minutes", 10),
                        item.optBoolean("delete_after_ringing", false));
                validate(alarm);
                alarms.add(alarm);
            }
            return alarms;
        } catch (JSONException | DateTimeParseException exception) {
            throw new IOException("Saved alarms are invalid and could not be loaded.", exception);
        }
    }

    static Alarm create(String title, LocalTime time, LocalDate date, int repeatDaysMask) {
        return new Alarm(UUID.randomUUID().toString(),
                title == null || title.trim().isEmpty() ? "Alarm" : title.trim(),
                time.toString(), date.toString(), repeatDaysMask, true, 0L,
                "", 10, repeatDaysMask == 0);
    }

    static Alarm update(Alarm alarm, String title, LocalTime time, LocalDate date,
            int repeatDaysMask, boolean enabled, String soundUri, int snoozeMinutes,
            boolean deleteAfterRinging) {
        return new Alarm(alarm.id, title == null || title.trim().isEmpty()
                ? "Alarm" : title.trim(), time.toString(), date.toString(),
                repeatDaysMask, enabled, 0L, soundUri, snoozeMinutes, deleteAfterRinging);
    }

    static Alarm withEnabled(Alarm alarm, boolean enabled) {
        return new Alarm(alarm.id, alarm.title, alarm.time, alarm.date,
                alarm.repeatDaysMask, enabled, 0L, alarm.soundUri, alarm.snoozeMinutes,
                alarm.deleteAfterRinging);
    }

    static void save(Context context, Alarm alarm) throws IOException {
        validate(alarm);
        List<Alarm> alarms = getAlarms(context);
        Alarm previous = find(alarms, alarm.id);
        if (previous != null) cancel(context, previous.id);
        Alarm scheduled = alarm;
        if (alarm.enabled) {
            long nextAt = nextOccurrence(alarm, System.currentTimeMillis());
            schedule(context, alarm, nextAt);
            scheduled = new Alarm(alarm.id, alarm.title, alarm.time, alarm.date,
                    alarm.repeatDaysMask, true, nextAt, alarm.soundUri,
                    alarm.snoozeMinutes, alarm.deleteAfterRinging);
        } else {
            cancel(context, alarm.id);
        }
        replace(alarms, scheduled);
        write(context, alarms);
    }

    static void delete(Context context, String id) throws IOException {
        List<Alarm> alarms = getAlarms(context);
        alarms.removeIf(alarm -> alarm.id.equals(id));
        cancel(context, id);
        write(context, alarms);
    }

    static void restoreAlarms(Context context) throws IOException {
        long now = System.currentTimeMillis();
        List<Alarm> alarms = getAlarms(context);
        boolean changed = false;
        for (int i = 0; i < alarms.size(); i++) {
            Alarm alarm = alarms.get(i);
            if (!alarm.enabled) {
                cancel(context, alarm.id);
                continue;
            }
            long nextAt = alarm.nextAtMillis;
            if (nextAt <= 0L) {
                nextAt = nextOccurrence(alarm, now);
            } else if (nextAt <= now - MISSED_GRACE_MILLIS) {
                AlarmSoundService.postMissedAlarmNotification(
                        context, alarm.id, alarm.title, "This alarm passed while Sylvara was unavailable.");
                if (alarm.repeatDaysMask == 0) {
                    alarms.remove(i--);
                    cancel(context, alarm.id);
                    changed = true;
                    continue;
                }
                nextAt = nextOccurrence(alarm, now);
            } else if (nextAt <= now) {
                nextAt = now + 1000L;
            }
            Alarm updated = new Alarm(alarm.id, alarm.title, alarm.time, alarm.date,
                    alarm.repeatDaysMask, true, nextAt, alarm.soundUri,
                    alarm.snoozeMinutes, alarm.deleteAfterRinging);
            schedule(context, updated, nextAt);
            if (nextAt != alarm.nextAtMillis) {
                alarms.set(i, updated);
                changed = true;
            }
        }
        if (changed) write(context, alarms);
    }

    static void onAlarm(Context context, Intent intent) throws IOException {
        String id = intent.getStringExtra(EXTRA_ALARM_ID);
        if (id == null || id.isEmpty()) return;
        if (intent.getBooleanExtra(EXTRA_SNOOZE, false)) {
            Alarm alarm = alarmFromIntent(intent);
            if (alarm == null) alarm = find(getAlarms(context), id);
            if (alarm != null) startAlarm(context, alarm, true);
            return;
        }
        List<Alarm> alarms = getAlarms(context);
        Alarm alarm = find(alarms, id);
        if (alarm == null) return;
        if (!alarm.enabled) return;
        long expectedAt = intent.getLongExtra(EXTRA_EXPECTED_AT, 0L);
        if (expectedAt <= 0L || expectedAt != alarm.nextAtMillis) return;
        long now = System.currentTimeMillis();
        if (now - expectedAt > MISSED_GRACE_MILLIS) {
            AlarmSoundService.postMissedAlarmNotification(context, alarm.id, alarm.title,
                    "This alarm was delivered late and was not sounded.");
        } else {
            startAlarm(context, alarm, false);
        }
        int index = alarms.indexOf(alarm);
        if (alarm.repeatDaysMask == 0 || alarm.deleteAfterRinging) {
            alarms.remove(index);
            cancel(context, alarm.id);
        } else {
            long nextAt = nextOccurrence(alarm, now);
            Alarm updated = new Alarm(alarm.id, alarm.title, alarm.time, alarm.date,
                    alarm.repeatDaysMask, true, nextAt, alarm.soundUri,
                    alarm.snoozeMinutes, alarm.deleteAfterRinging);
            schedule(context, updated, nextAt);
            alarms.set(index, updated);
        }
        write(context, alarms);
    }

    static void scheduleSnooze(Context context, Intent actionIntent) throws IOException {
        String id = actionIntent.getStringExtra(EXTRA_ALARM_ID);
        Alarm alarm = alarmFromIntent(actionIntent);
        if (alarm == null && id != null) alarm = find(getAlarms(context), id);
        if (alarm == null) return;
        long when = System.currentTimeMillis() + alarm.snoozeMinutes * 60_000L;
        PendingIntent pending = receiverPendingIntent(context, alarm, when, true);
        AlarmManager manager = alarmManager(context);
        if (manager == null) throw new IOException("Android alarm service is unavailable.");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && !manager.canScheduleExactAlarms()) {
            throw new IOException("Allow exact alarms in Android settings to snooze this alarm.");
        }
        try {
            setAlarmClock(manager, context, alarm, when, pending);
        } catch (SecurityException exception) {
            throw new IOException("Android denied permission to schedule the snooze.",
                    exception);
        }
    }

    private static void startAlarm(Context context, Alarm alarm, boolean snoozed) {
        android.net.Uri sound = alarm.soundUri.isEmpty()
                ? android.media.RingtoneManager.getDefaultUri(
                        android.media.RingtoneManager.TYPE_ALARM)
                : android.net.Uri.parse(alarm.soundUri);
        android.content.Intent service = new android.content.Intent(
                context, AlarmSoundService.class)
                .putExtra(AlarmSoundService.EXTRA_TITLE, alarm.title)
                .putExtra(AlarmSoundService.EXTRA_MESSAGE, snoozed
                        ? "Your snoozed alarm is ringing." : "Your alarm is ringing.")
                .putExtra(AlarmSoundService.EXTRA_USER_ALARM_ID, alarm.id)
                .putExtra(EXTRA_ALARM_TITLE, alarm.title)
                .putExtra(EXTRA_ALARM_TIME, alarm.time)
                .putExtra(EXTRA_ALARM_DATE, alarm.date)
                .putExtra(EXTRA_REPEAT_DAYS, alarm.repeatDaysMask)
                .putExtra(EXTRA_ALARM_SOUND, alarm.soundUri)
                .putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
                .putExtra(EXTRA_DELETE_AFTER_RINGING, alarm.deleteAfterRinging)
                .putExtra(DailyReminderScheduler.EXTRA_SOUND,
                        sound == null ? "" : sound.toString());
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(service);
            } else {
                context.startService(service);
            }
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not start alarm " + alarm.id, exception);
            AlarmSoundService.postMissedAlarmNotification(context, alarm.id, alarm.title,
                    "Sylvara could not start this alarm. Check alarm and notification permissions.");
        }
    }

    private static long nextOccurrence(Alarm alarm, long afterMillis) throws IOException {
        try {
            LocalTime time = LocalTime.parse(alarm.time);
            ZoneId zone = ZoneId.systemDefault();
            ZonedDateTime now = ZonedDateTime.ofInstant(
                    java.time.Instant.ofEpochMilli(afterMillis), zone);
            if (alarm.repeatDaysMask == 0) {
                ZonedDateTime candidate = ZonedDateTime.of(
                        LocalDate.parse(alarm.date), time, zone);
                if (!candidate.isAfter(now)) {
                    throw new IOException("Choose a future date and time for this alarm.");
                }
                return candidate.toInstant().toEpochMilli();
            }
            LocalDate firstDay = now.toLocalDate();
            for (int offset = 0; offset <= 7; offset++) {
                LocalDate day = firstDay.plusDays(offset);
                int dayIndex = day.getDayOfWeek().getValue() - 1;
                if ((alarm.repeatDaysMask & (1 << dayIndex)) == 0) continue;
                ZonedDateTime candidate = ZonedDateTime.of(day, time, zone);
                if (candidate.isAfter(now)) return candidate.toInstant().toEpochMilli();
            }
            throw new IOException("Could not find the next time for this repeating alarm.");
        } catch (DateTimeParseException exception) {
            throw new IOException("Alarm date or time is invalid.", exception);
        }
    }

    private static void schedule(Context context, Alarm alarm, long whenMillis)
            throws IOException {
        AlarmManager manager = alarmManager(context);
        if (manager == null) throw new IOException("Android alarm service is unavailable.");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && !manager.canScheduleExactAlarms()) {
            throw new IOException("Allow exact alarms in Android settings to schedule this alarm.");
        }
        PendingIntent pending = receiverPendingIntent(context, alarm, whenMillis, false);
        try {
            setAlarmClock(manager, context, alarm, whenMillis, pending);
        } catch (SecurityException exception) {
            throw new IOException("Android denied permission to schedule an exact alarm.",
                    exception);
        }
    }

    private static void setAlarmClock(AlarmManager manager, Context context, Alarm alarm,
            long whenMillis, PendingIntent pending) {
        Intent showIntent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent show = PendingIntent.getActivity(context, requestCode(alarm.id),
                showIntent.setData(Uri.parse("sylvara-alarm-open://" + alarm.id)),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.setAlarmClock(new AlarmManager.AlarmClockInfo(whenMillis, show), pending);
    }

    private static PendingIntent receiverPendingIntent(Context context, Alarm alarm,
            long whenMillis, boolean snooze) {
        Intent intent = new Intent(context, UserAlarmReceiver.class)
                .setAction(snooze ? "com.personal.studytracker.USER_ALARM_SNOOZE"
                        : "com.personal.studytracker.USER_ALARM")
                .setData(Uri.parse("sylvara-alarm://" + alarm.id
                        + (snooze ? "/snooze" : "")))
                .putExtra(EXTRA_ALARM_ID, alarm.id)
                .putExtra(EXTRA_EXPECTED_AT, whenMillis)
                .putExtra(EXTRA_SNOOZE, snooze)
                .putExtra(EXTRA_ALARM_TITLE, alarm.title)
                .putExtra(EXTRA_ALARM_TIME, alarm.time)
                .putExtra(EXTRA_ALARM_DATE, alarm.date)
                .putExtra(EXTRA_REPEAT_DAYS, alarm.repeatDaysMask)
                .putExtra(EXTRA_ALARM_SOUND, alarm.soundUri)
                .putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
                .putExtra(EXTRA_DELETE_AFTER_RINGING, alarm.deleteAfterRinging);
        return PendingIntent.getBroadcast(context, requestCode(alarm.id) + (snooze ? 1 : 0),
                intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Alarm alarmFromIntent(Intent intent) {
        String id = intent.getStringExtra(EXTRA_ALARM_ID);
        String title = intent.getStringExtra(EXTRA_ALARM_TITLE);
        String time = intent.getStringExtra(EXTRA_ALARM_TIME);
        String date = intent.getStringExtra(EXTRA_ALARM_DATE);
        if (id == null || title == null || time == null || date == null) return null;
        return new Alarm(id, title, time, date,
                intent.getIntExtra(EXTRA_REPEAT_DAYS, 0), true, 0L,
                intent.getStringExtra(EXTRA_ALARM_SOUND),
                intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 10),
                intent.getBooleanExtra(EXTRA_DELETE_AFTER_RINGING, false));
    }

    private static void cancel(Context context, String id) {
        AlarmManager manager = alarmManager(context);
        if (manager == null) return;
        for (boolean snooze : new boolean[]{false, true}) {
            Intent intent = new Intent(context, UserAlarmReceiver.class)
                    .setAction(snooze ? "com.personal.studytracker.USER_ALARM_SNOOZE"
                            : "com.personal.studytracker.USER_ALARM")
                    .setData(Uri.parse("sylvara-alarm://" + id + (snooze ? "/snooze" : "")));
            PendingIntent pending = PendingIntent.getBroadcast(context,
                    requestCode(id) + (snooze ? 1 : 0), intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pending != null) {
                manager.cancel(pending);
                pending.cancel();
            }
        }
    }

    private static AlarmManager alarmManager(Context context) {
        return (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    }

    private static int requestCode(String id) {
        return id.hashCode() & 0x3fffffff;
    }

    private static Alarm find(List<Alarm> alarms, String id) {
        for (Alarm alarm : alarms) if (alarm.id.equals(id)) return alarm;
        return null;
    }

    private static void replace(List<Alarm> alarms, Alarm alarm) {
        int index = -1;
        for (int i = 0; i < alarms.size(); i++) {
            if (alarms.get(i).id.equals(alarm.id)) {
                index = i;
                break;
            }
        }
        if (index < 0) alarms.add(alarm);
        else alarms.set(index, alarm);
    }

    private static void write(Context context, List<Alarm> alarms) throws IOException {
        JSONArray array = new JSONArray();
        try {
            for (Alarm alarm : alarms) {
                JSONObject item = new JSONObject();
                item.put("id", alarm.id);
                item.put("title", alarm.title);
                item.put("time", alarm.time);
                item.put("date", alarm.date);
                item.put("repeat_days", alarm.repeatDaysMask);
                item.put("enabled", alarm.enabled);
                item.put("next_at", alarm.nextAtMillis);
                item.put("sound_uri", alarm.soundUri);
                item.put("snooze_minutes", alarm.snoozeMinutes);
                item.put("delete_after_ringing", alarm.deleteAfterRinging);
                array.put(item);
            }
        } catch (JSONException exception) {
            throw new IOException("Could not save your alarms.", exception);
        }
        if (!context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_ALARMS, array.toString()).commit()) {
            throw new IOException("Could not save your alarms.");
        }
    }

    private static void validate(Alarm alarm) throws IOException {
        if (alarm.id == null || alarm.id.isEmpty() || alarm.title == null
                || alarm.title.trim().isEmpty()) {
            throw new IOException("Alarm name is required.");
        }
        if (alarm.snoozeMinutes != 5 && alarm.snoozeMinutes != 10
                && alarm.snoozeMinutes != 15 && alarm.snoozeMinutes != 20
                && alarm.snoozeMinutes != 30) {
            throw new IOException("Choose a snooze duration between 5 and 30 minutes.");
        }
        try {
            LocalTime.parse(alarm.time);
            LocalDate.parse(alarm.date);
        } catch (DateTimeParseException exception) {
            throw new IOException("Alarm date or time is invalid.", exception);
        }
        if (alarm.repeatDaysMask < 0 || alarm.repeatDaysMask > 127) {
            throw new IOException("Choose valid days for this alarm.");
        }
    }

    private UserAlarmScheduler() {}
}
