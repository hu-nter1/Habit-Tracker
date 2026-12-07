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

final class NoteStore {
    private static final String TAG = "StudyTrackerNotes";
    private static final String PREFS = "notes";
    private static final String KEY_NOTES = "notes";
    private static final Object LOCK = new Object();

    static final class Note {
        final String id;
        final String title;
        final String body;
        final long createdAt;
        final long updatedAt;

        Note(String id, String title, String body, long createdAt, long updatedAt) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
        }
    }

    static List<Note> getNotes(Context context) {
        synchronized (LOCK) {
            List<Note> notes = read(context);
            notes.sort(Comparator.comparingLong((Note note) -> note.updatedAt).reversed());
            return notes;
        }
    }

    static Note find(Context context, String id) {
        synchronized (LOCK) {
            for (Note note : read(context)) {
                if (note.id.equals(id)) return note;
            }
            return null;
        }
    }

    static Note create() {
        long now = System.currentTimeMillis();
        return new Note(UUID.randomUUID().toString(), "", "", now, now);
    }

    static Note save(Context context, String id, String title, String body) {
        synchronized (LOCK) {
            List<Note> notes = read(context);
            for (int i = 0; i < notes.size(); i++) {
                Note existing = notes.get(i);
                if (!existing.id.equals(id)) continue;
                Note updated = new Note(id, title, body, existing.createdAt,
                        System.currentTimeMillis());
                notes.set(i, updated);
                write(context, notes);
                return updated;
            }
            throw new IllegalArgumentException("Unknown note: " + id);
        }
    }

    static Note saveNew(Context context, Note draft, String title, String body) {
        synchronized (LOCK) {
            List<Note> notes = read(context);
            for (Note note : notes) {
                if (note.id.equals(draft.id)) {
                    throw new IllegalStateException("Note draft already exists: " + draft.id);
                }
            }
            long now = System.currentTimeMillis();
            Note created = new Note(draft.id, title, body, draft.createdAt, now);
            notes.add(created);
            write(context, notes);
            return created;
        }
    }

    static void delete(Context context, String id) {
        synchronized (LOCK) {
            List<Note> notes = read(context);
            notes.removeIf(note -> note.id.equals(id));
            write(context, notes);
        }
    }

    private static List<Note> read(Context context) {
        String encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_NOTES, "[]");
        List<Note> notes = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(encoded);
            for (int i = 0; i < array.length(); i++) {
                JSONObject value = array.getJSONObject(i);
                notes.add(new Note(value.getString("id"), value.optString("title", ""),
                        value.optString("body", ""), value.getLong("created_at"),
                        value.getLong("updated_at")));
            }
        } catch (JSONException exception) {
            Log.e(TAG, "Saved notes are invalid", exception);
            throw new IllegalStateException("Could not read saved notes.", exception);
        }
        return notes;
    }

    private static void write(Context context, List<Note> notes) {
        JSONArray array = new JSONArray();
        for (Note note : notes) {
            JSONObject value = new JSONObject();
            try {
                value.put("id", note.id);
                value.put("title", note.title);
                value.put("body", note.body);
                value.put("created_at", note.createdAt);
                value.put("updated_at", note.updatedAt);
            } catch (JSONException exception) {
                Log.e(TAG, "Could not encode a note", exception);
                throw new IllegalStateException("Could not save notes.", exception);
            }
            array.put(value);
        }
        SharedPreferences preferences = context.getSharedPreferences(
                PREFS, Context.MODE_PRIVATE);
        if (!preferences.edit().putString(KEY_NOTES, array.toString()).commit()) {
            throw new IllegalStateException("Could not save notes to device storage.");
        }
    }

    private NoteStore() {}
}
