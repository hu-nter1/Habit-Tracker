package com.personal.studytracker;

import android.content.Context;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class CloudProgressSync {
    static final int MAX_TRACKER_BYTES = 700 * 1024;
    private static final String COLLECTION_USERS = "users";
    private static final String COLLECTION_SYNC = "sync";
    private static final String DOCUMENT_STATE = "state";

    static final class Snapshot {
        final String trackerXml;
        final Map<String, Long> topicCredits;
        final String sha256;

        Snapshot(String trackerXml, Map<String, Long> topicCredits) throws IOException {
            this.trackerXml = trackerXml;
            this.topicCredits = Collections.unmodifiableMap(
                    new HashMap<>(topicCredits));
            validateSize(trackerXml, topicCredits);
            sha256 = fingerprint(trackerXml, topicCredits);
        }

        Map<String, Object> toDocument() {
            Map<String, Object> document = new HashMap<>();
            document.put("formatVersion", 1L);
            document.put("trackerXml", trackerXml);
            document.put("topicCredits", new HashMap<>(topicCredits));
            document.put("sha256", sha256);
            document.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
            return document;
        }
    }

    private CloudProgressSync() {}

    static DocumentReference document(FirebaseFirestore firestore, String userId) {
        return firestore.collection(COLLECTION_USERS).document(userId)
                .collection(COLLECTION_SYNC).document(DOCUMENT_STATE);
    }

    static Snapshot fromLocal(Context context, TrackerStore store) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        store.exportData(output);
        return new Snapshot(output.toString(StandardCharsets.UTF_8.name()),
                MultiTimerStore.exportTopicCredits(context));
    }

    static Snapshot fromDocument(Map<String, Object> document) throws IOException {
        Object versionValue = document.get("formatVersion");
        Object xmlValue = document.get("trackerXml");
        Object creditValue = document.get("topicCredits");
        if (!(versionValue instanceof Number)
                || ((Number) versionValue).intValue() != 1
                || !(xmlValue instanceof String) || !(creditValue instanceof Map)) {
            throw new IOException("Cloud progress has an unsupported format.");
        }
        Map<?, ?> sourceCredits = (Map<?, ?>) creditValue;
        Map<String, Long> credits = new HashMap<>();
        for (Map.Entry<?, ?> entry : sourceCredits.entrySet()) {
            if (!(entry.getKey() instanceof String) || !(entry.getValue() instanceof Number)) {
                throw new IOException("Cloud topic-time data is invalid.");
            }
            long seconds = ((Number) entry.getValue()).longValue();
            if (seconds < 0L
                    || ((Number) entry.getValue()).doubleValue() != (double) seconds) {
                throw new IOException("Cloud topic-time data is invalid.");
            }
            credits.put((String) entry.getKey(), seconds);
        }
        Snapshot snapshot = new Snapshot((String) xmlValue, credits);
        Object storedHash = document.get("sha256");
        if (!(storedHash instanceof String) || !snapshot.sha256.equals(storedHash)) {
            throw new IOException("Cloud progress failed its integrity check.");
        }
        return snapshot;
    }

    private static void validateSize(String xml, Map<String, Long> credits)
            throws IOException {
        if (xml == null || xml.trim().isEmpty()) {
            throw new IOException("Tracker data is empty.");
        }
        if (xml.getBytes(StandardCharsets.UTF_8).length > MAX_TRACKER_BYTES) {
            throw new IOException("Tracker data is too large for free cloud sync.");
        }
        for (Map.Entry<String, Long> entry : credits.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null
                    || entry.getValue() < 0L) {
                throw new IOException("Topic-time data is invalid.");
            }
        }
    }

    private static String fingerprint(String xml, Map<String, Long> credits)
            throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(xml.getBytes(StandardCharsets.UTF_8));
            List<String> topicIds = new ArrayList<>(credits.keySet());
            Collections.sort(topicIds);
            for (String topicId : topicIds) {
                digest.update((byte) 0);
                digest.update(topicId.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
                digest.update(Long.toString(credits.get(topicId))
                        .getBytes(StandardCharsets.UTF_8));
            }
            StringBuilder result = new StringBuilder(64);
            for (byte value : digest.digest()) {
                result.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IOException("Secure progress checks are unavailable.", exception);
        }
    }
}
