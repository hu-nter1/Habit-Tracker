package com.personal.studytracker;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

final class TodoStore {
    private static final String TAG = "StudyTrackerTodos";
    private static final String PREFS = "todos";
    private static final String KEY_TODOS = "items";
    private static final Object LOCK = new Object();

    static final class Task {
        final String id;
        final String title;
        final long createdAt;
        final long completedAt;

        Task(String id, String title, long createdAt, long completedAt) {
            this.id = id;
            this.title = title;
            this.createdAt = createdAt;
            this.completedAt = completedAt;
        }

        boolean isComplete() {
            return completedAt > 0L;
        }
    }

    static List<Task> getTasks(Context context) {
        synchronized (LOCK) {
            List<Task> tasks = read(context);
            if (normalizeCompletionSelection(tasks)) write(context, tasks);
            tasks.sort(Comparator.comparingLong(
                    (Task task) -> task.createdAt).reversed());
            return tasks;
        }
    }

    static Task create(Context context, String title) {
        String normalized = title == null ? "" : title.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException("Task name is required.");
        synchronized (LOCK) {
            long now = System.currentTimeMillis();
            Task task = new Task(UUID.randomUUID().toString(), normalized, now, 0L);
            List<Task> tasks = read(context);
            tasks.add(task);
            write(context, tasks);
            return task;
        }
    }

    static void rename(Context context, String id, String title) {
        String normalized = title == null ? "" : title.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException("Task name is required.");
        synchronized (LOCK) {
            List<Task> tasks = read(context);
            for (int i = 0; i < tasks.size(); i++) {
                Task task = tasks.get(i);
                if (!task.id.equals(id)) continue;
                tasks.set(i, new Task(task.id, normalized, task.createdAt, task.completedAt));
                write(context, tasks);
                return;
            }
            throw new IllegalArgumentException("Unknown task: " + id);
        }
    }

    static void setCompleted(Context context, String id, boolean completed) {
        synchronized (LOCK) {
            List<Task> tasks = read(context);
            boolean found = false;
            long completedAt = completed ? System.currentTimeMillis() : 0L;
            for (int i = 0; i < tasks.size(); i++) {
                Task task = tasks.get(i);
                if (task.id.equals(id)) {
                    tasks.set(i, new Task(task.id, task.title, task.createdAt, completedAt));
                    found = true;
                } else if (completed && task.isComplete()) {
                    tasks.set(i, new Task(task.id, task.title, task.createdAt, 0L));
                }
            }
            if (!found) throw new IllegalArgumentException("Unknown task: " + id);
            if (!completed) normalizeCompletionSelection(tasks);
            write(context, tasks);
        }
    }

    private static boolean normalizeCompletionSelection(List<Task> tasks) {
        Task latestCompletion = null;
        int completedCount = 0;
        for (Task task : tasks) {
            if (!task.isComplete()) continue;
            completedCount++;
            if (latestCompletion == null || task.completedAt > latestCompletion.completedAt) {
                latestCompletion = task;
            }
        }
        if (completedCount <= 1) return false;
        for (int i = 0; i < tasks.size(); i++) {
            Task task = tasks.get(i);
            if (task.isComplete() && task != latestCompletion) {
                tasks.set(i, new Task(task.id, task.title, task.createdAt, 0L));
            }
        }
        return true;
    }

    static void delete(Context context, String id) {
        synchronized (LOCK) {
            List<Task> tasks = read(context);
            tasks.removeIf(task -> task.id.equals(id));
            write(context, tasks);
        }
    }

    private static List<Task> read(Context context) {
        String encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_TODOS, "[]");
        List<Task> tasks = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(encoded);
            for (int i = 0; i < array.length(); i++) {
                JSONObject value = array.getJSONObject(i);
                tasks.add(new Task(value.getString("id"), value.getString("title"),
                        value.getLong("created_at"), value.optLong("completed_at", 0L)));
            }
        } catch (JSONException exception) {
            Log.e(TAG, "Saved to-do items are invalid", exception);
            throw new IllegalStateException("Could not read saved to-do items.", exception);
        }
        return tasks;
    }

    private static void write(Context context, List<Task> tasks) {
        JSONArray array = new JSONArray();
        for (Task task : tasks) {
            JSONObject value = new JSONObject();
            try {
                value.put("id", task.id);
                value.put("title", task.title);
                value.put("created_at", task.createdAt);
                value.put("completed_at", task.completedAt);
            } catch (JSONException exception) {
                Log.e(TAG, "Could not encode a to-do item", exception);
                throw new IllegalStateException("Could not save to-do items.", exception);
            }
            array.put(value);
        }
        SharedPreferences preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!preferences.edit().putString(KEY_TODOS, array.toString()).commit()) {
            throw new IllegalStateException("Could not save to-do items to device storage.");
        }
    }

    private TodoStore() {}
}
