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
    private static final String KEY_FOLDERS = "folders";
    static final String DEFAULT_FOLDER = "Untitled";
    private static final Object LOCK = new Object();

    static final class Note {
        final String id;
        final String title;
        final String body;
        final String folder;
        final String imageUri;
        final long reminderAt;
        final long createdAt;
        final long updatedAt;

        Note(String id, String title, String body, String folder, String imageUri,
                long reminderAt, long createdAt, long updatedAt) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.folder = folder;
            this.imageUri = imageUri;
            this.reminderAt = reminderAt;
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

    static List<Note> getNotes(Context context, String folder) {
        List<Note> notes = getNotes(context);
        if (folder == null || folder.isEmpty() || "All Notes".equals(folder)) return notes;
        notes.removeIf(note -> !note.folder.equals(folder));
        return notes;
    }

    static List<String> getFolders(Context context) {
        synchronized (LOCK) {
            List<String> folders = new ArrayList<>();
            folders.add(DEFAULT_FOLDER);
            String encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_FOLDERS, "[]");
            try {
                JSONArray array = new JSONArray(encoded);
                for (int i = 0; i < array.length(); i++) {
                    String folder = array.getString(i).trim();
                    if (!folder.isEmpty() && !folders.contains(folder)) folders.add(folder);
                }
            } catch (JSONException exception) {
                Log.e(TAG, "Saved note folders are invalid", exception);
                throw new IllegalStateException("Could not read saved note folders.", exception);
            }
            for (Note note : read(context)) {
                if (!note.folder.isEmpty() && !folders.contains(note.folder)) {
                    folders.add(note.folder);
                }
            }
            return folders;
        }
    }

    static void createFolder(Context context, String folder) {
        String normalized = folder == null ? "" : folder.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException("Folder name is required.");
        synchronized (LOCK) {
            List<String> folders = getFolders(context);
            if (folders.contains(normalized)) return;
            folders.add(normalized);
            JSONArray array = new JSONArray();
            for (String value : folders) array.put(value);
            if (!context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_FOLDERS, array.toString()).commit()) {
                throw new IllegalStateException("Could not save note folders.");
            }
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
        return new Note(UUID.randomUUID().toString(), "", "", DEFAULT_FOLDER, "", 0L,
                now, now);
    }

    static Note save(Context context, String id, String title, String body,
            String folder, String imageUri, long reminderAt) {
        synchronized (LOCK) {
            List<Note> notes = read(context);
            for (int i = 0; i < notes.size(); i++) {
                Note existing = notes.get(i);
                if (!existing.id.equals(id)) continue;
                String savedFolder = folder == null || folder.trim().isEmpty()
                        ? DEFAULT_FOLDER : folder.trim();
                Note updated = new Note(id, title, body, savedFolder, imageUri, reminderAt,
                        existing.createdAt,
                        System.currentTimeMillis());
                notes.set(i, updated);
                write(context, notes);
                if (!getFolders(context).contains(savedFolder)) createFolder(context, savedFolder);
                return updated;
            }
            throw new IllegalArgumentException("Unknown note: " + id);
        }
    }

    static Note saveNew(Context context, Note draft, String title, String body,
            String folder, String imageUri, long reminderAt) {
        synchronized (LOCK) {
            List<Note> notes = read(context);
            for (Note note : notes) {
                if (note.id.equals(draft.id)) {
                    throw new IllegalStateException("Note draft already exists: " + draft.id);
                }
            }
            long now = System.currentTimeMillis();
            String savedFolder = folder == null || folder.trim().isEmpty()
                    ? DEFAULT_FOLDER : folder.trim();
            Note created = new Note(draft.id, title, body, savedFolder, imageUri, reminderAt,
                    draft.createdAt, now);
            notes.add(created);
            write(context, notes);
            if (!getFolders(context).contains(savedFolder)) createFolder(context, savedFolder);
            return created;
        }
    }

    static Note clearReminder(Context context, String id) {
        synchronized (LOCK) {
            List<Note> notes = read(context);
            for (int i = 0; i < notes.size(); i++) {
                Note existing = notes.get(i);
                if (!existing.id.equals(id)) continue;
                Note updated = new Note(existing.id, existing.title, existing.body,
                        existing.folder, existing.imageUri, 0L, existing.createdAt,
                        System.currentTimeMillis());
                notes.set(i, updated);
                write(context, notes);
                return updated;
            }
            return null;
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
        boolean removedEmptyDraft = false;
        try {
            JSONArray array = new JSONArray(encoded);
            for (int i = 0; i < array.length(); i++) {
                JSONObject value = array.getJSONObject(i);
                Note note = new Note(value.getString("id"), value.optString("title", ""),
                        value.optString("body", ""), value.optString("folder", DEFAULT_FOLDER),
                        value.optString("image_uri", ""), value.optLong("reminder_at", 0L),
                        value.getLong("created_at"), value.getLong("updated_at"));
                if (isEmptyDraft(note)) removedEmptyDraft = true;
                else notes.add(note);
            }
        } catch (JSONException exception) {
            Log.e(TAG, "Saved notes are invalid", exception);
            throw new IllegalStateException("Could not read saved notes.", exception);
        }
        if (removedEmptyDraft) write(context, notes);
        return notes;
    }

    private static boolean isEmptyDraft(Note note) {
        String bodyText = android.text.Html.fromHtml(note.body,
                android.text.Html.FROM_HTML_MODE_LEGACY).toString()
                .replace("☐", "")
                .replace("☑", "")
                .replace("○", "")
                .replace("◉", "")
                .trim();
        return note.title.trim().isEmpty()
                && bodyText.isEmpty()
                && note.imageUri.isEmpty()
                && note.reminderAt <= 0L;
    }

    private static void write(Context context, List<Note> notes) {
        JSONArray array = new JSONArray();
        for (Note note : notes) {
            JSONObject value = new JSONObject();
            try {
                value.put("id", note.id);
                value.put("title", note.title);
                value.put("body", note.body);
                value.put("folder", note.folder);
                value.put("image_uri", note.imageUri);
                value.put("reminder_at", note.reminderAt);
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
