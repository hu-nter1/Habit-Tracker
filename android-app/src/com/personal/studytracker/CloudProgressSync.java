package com.personal.studytracker;

import android.content.Context;
import android.util.Base64;
import android.util.Xml;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.json.JSONException;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlSerializer;

final class CloudProgressSync {
    static final int MAX_TRACKER_BYTES = 700 * 1024;
    private static final String COLLECTION_USERS = "users";
    private static final String COLLECTION_SYNC = "sync";
    private static final String DOCUMENT_STATE = "state";
    private static final String BASE_FILE_PREFIX = "cloud-sync-base-";

    private static final class TrackerNode {
        final String name;
        final Map<String, String> attributes;
        final List<TrackerNode> children = new ArrayList<>();

        TrackerNode(String name, Map<String, String> attributes) {
            this.name = name;
            this.attributes = attributes;
        }
    }

    private static final class NodeEntry {
        final String parentPath;
        final TrackerNode node;
        final int index;

        NodeEntry(String parentPath, TrackerNode node, int index) {
            this.parentPath = parentPath;
            this.node = node;
            this.index = index;
        }
    }

    static final class Snapshot {
        final String trackerXml;
        final Map<String, Long> topicCredits;
        final String sha256;

        Snapshot(String trackerXml, Map<String, Long> topicCredits) throws IOException {
            this.trackerXml = trackerXml;
            this.topicCredits = Collections.unmodifiableMap(
                    normalizeTopicCredits(trackerXml, topicCredits));
            validateSize(trackerXml, this.topicCredits);
            sha256 = fingerprint(trackerXml, this.topicCredits);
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
        Object storedHash = document.get("sha256");
        if (!(storedHash instanceof String)
                || !fingerprint((String) xmlValue, credits).equals(storedHash)) {
            throw new IOException("Cloud progress failed its integrity check.");
        }
        return new Snapshot((String) xmlValue, credits);
    }

    private static Map<String, Long> normalizeTopicCredits(
            String trackerXml, Map<String, Long> credits) throws IOException {
        Set<String> topicIds = new HashSet<>();
        TrackerNode root = parse(trackerXml);
        for (TrackerNode section : root.children) {
            if (!"topics".equals(section.name)) continue;
            for (TrackerNode topic : section.children) {
                if (!"topic".equals(topic.name)) continue;
                String id = topic.attributes.get("id");
                if (id != null && !id.isEmpty()) topicIds.add(id);
            }
        }

        Map<String, Long> normalized = new HashMap<>();
        for (Map.Entry<String, Long> entry : credits.entrySet()) {
            String topicId = entry.getKey();
            if (topicId == null || entry.getValue() == null) {
                throw new IOException("Topic-time data is invalid.");
            }
            String originalId = topicId;
            Set<String> visited = new HashSet<>();
            for (int attempt = 0; attempt < 32 && !topicIds.contains(topicId); attempt++) {
                if (!visited.add(topicId)) break;
                final byte[] decoded;
                try {
                    decoded = Base64.decode(topicId, Base64.URL_SAFE | Base64.NO_WRAP);
                } catch (IllegalArgumentException exception) {
                    break;
                }
                final String candidate;
                try {
                    candidate = StandardCharsets.UTF_8.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(decoded)).toString();
                } catch (CharacterCodingException exception) {
                    break;
                }
                if (candidate.isEmpty() || candidate.equals(topicId)) break;
                topicId = candidate;
            }
            if (topicIds.contains(topicId)) {
                normalized.put(topicId, normalized.getOrDefault(topicId, 0L)
                        + entry.getValue());
            } else if (originalId.getBytes(StandardCharsets.UTF_8).length <= 1200) {
                normalized.put(originalId, normalized.getOrDefault(originalId, 0L)
                        + entry.getValue());
            } else if (!topicId.equals(originalId)
                    && topicId.getBytes(StandardCharsets.UTF_8).length <= 1200) {
                normalized.put(topicId, normalized.getOrDefault(topicId, 0L)
                        + entry.getValue());
            } else {
                throw new IOException("Topic-time data contains an invalid topic identifier. "
                        + "The saved data was preserved; update Sylvara and sync again.");
            }
        }
        return normalized;
    }

    static Snapshot merge(Snapshot base, Snapshot local, Snapshot cloud) throws IOException {
        boolean matchLogicalTopicRecords = base == null;
        TrackerNode baseRoot = parse(base == null
                ? "<tracker version=\"1\"/>" : base.trackerXml);
        TrackerNode localRoot = parse(local.trackerXml);
        TrackerNode cloudRoot = parse(cloud.trackerXml);
        List<TrackerNode> topicRoots = new ArrayList<>();
        if (base != null) topicRoots.add(baseRoot);
        topicRoots.add(localRoot);
        topicRoots.add(cloudRoot);
        Map<String, String> canonicalTopicIds = canonicalTopicIds(topicRoots);
        Map<String, String> canonicalItemIds = canonicalItemIds(topicRoots);
        Map<String, String> canonicalHabitIds = canonicalHabitIds(topicRoots);
        Map<String, String> topicIdAliases = topicIdAliases(
                topicRoots, canonicalTopicIds);
        Map<String, String> itemIdAliases = itemIdAliases(
                topicRoots, canonicalItemIds);
        Map<String, String> habitIdAliases = habitIdAliases(
                topicRoots, canonicalHabitIds);
        boolean matchLogicalHabitRecords = !habitIdAliases.isEmpty();
        if (matchLogicalHabitRecords) {
            for (TrackerNode root : topicRoots) {
                remapHabitReferences(root, habitIdAliases);
                deduplicateDailyChecks(root);
            }
        }

        Map<String, NodeEntry> baseNodes = flatten(
                baseRoot, matchLogicalTopicRecords, matchLogicalHabitRecords);
        Map<String, NodeEntry> localNodes = flatten(
                localRoot, matchLogicalTopicRecords, matchLogicalHabitRecords);
        Map<String, NodeEntry> cloudNodes = flatten(
                cloudRoot, matchLogicalTopicRecords, matchLogicalHabitRecords);

        List<String> paths = new ArrayList<>(baseNodes.keySet());
        Set<String> uniquePaths = new HashSet<>(paths);
        for (String path : localNodes.keySet()) if (uniquePaths.add(path)) paths.add(path);
        for (String path : cloudNodes.keySet()) if (uniquePaths.add(path)) paths.add(path);
        Collections.sort(paths, (left, right) -> {
            int depthDifference = depth(left) - depth(right);
            return depthDifference == 0 ? left.compareTo(right) : depthDifference;
        });

        Map<String, NodeEntry> mergedNodes = new LinkedHashMap<>();
        for (String path : paths) {
            NodeEntry baseEntry = baseNodes.get(path);
            NodeEntry localEntry = localNodes.get(path);
            NodeEntry cloudEntry = cloudNodes.get(path);
            NodeEntry selected;
            if (base == null) {
                selected = cloudEntry != null ? cloudEntry : localEntry;
                if (isCompletedCheck(localEntry == null ? null : localEntry.node)
                        && !isCompletedCheck(cloudEntry == null ? null : cloudEntry.node)) {
                    selected = localEntry;
                }
            } else {
                boolean localChanged = !sameNode(
                        baseEntry == null ? null : baseEntry.node,
                        localEntry == null ? null : localEntry.node);
                selected = localChanged ? localEntry : cloudEntry;
            }
            if (selected != null) {
                mergedNodes.put(path, new NodeEntry(selected.parentPath,
                        copyShallow(selected.node), selected.index));
            }
        }

        ensureSelectedParents(mergedNodes, baseNodes, localNodes, cloudNodes);
        pruneEmptyCheckContainers(mergedNodes);
        TrackerNode mergedRoot = buildTree(mergedNodes,
                chooseRoot(baseRoot, localRoot, cloudRoot));
        replaceDailyChecks(mergedRoot, mergeDailyChecks(
                baseRoot, localRoot, cloudRoot, base != null));
        normalizeTopics(mergedRoot, canonicalTopicIds, canonicalItemIds);
        deduplicateTopicRecords(mergedRoot);
        if (matchLogicalHabitRecords) deduplicateHabitRecords(mergedRoot);
        remapTopicReferences(mergedRoot, topicIdAliases, itemIdAliases);
        Map<String, Long> mergedCredits = mergeCredits(
                base == null ? Collections.emptyMap()
                        : remapCredits(base.topicCredits, topicIdAliases),
                remapCredits(local.topicCredits, topicIdAliases),
                remapCredits(cloud.topicCredits, topicIdAliases), base != null);
        return new Snapshot(serialize(mergedRoot), mergedCredits);
    }

    private static void replaceDailyChecks(
            TrackerNode root, TrackerNode mergedChecks) {
        int sectionIndex = -1;
        for (int i = 0; i < root.children.size(); i++) {
            if ("daily_checks".equals(root.children.get(i).name)) {
                sectionIndex = i;
                break;
            }
        }
        if (mergedChecks == null) return;
        if (sectionIndex >= 0) root.children.set(sectionIndex, mergedChecks);
        else root.children.add(mergedChecks);
    }

    private static TrackerNode mergeDailyChecks(
            TrackerNode base, TrackerNode local, TrackerNode cloud, boolean hasBase) {
        TrackerNode baseSection = findSection(base, "daily_checks");
        TrackerNode localSection = findSection(local, "daily_checks");
        TrackerNode cloudSection = findSection(cloud, "daily_checks");
        if (baseSection == null && localSection == null && cloudSection == null) return null;

        Map<String, Map<String, TrackerNode>> baseChecks = dailyChecksByDate(baseSection);
        Map<String, Map<String, TrackerNode>> localChecks = dailyChecksByDate(localSection);
        Map<String, Map<String, TrackerNode>> cloudChecks = dailyChecksByDate(cloudSection);
        Set<String> dates = new HashSet<>();
        dates.addAll(baseChecks.keySet());
        dates.addAll(localChecks.keySet());
        dates.addAll(cloudChecks.keySet());

        TrackerNode result = new TrackerNode("daily_checks", new LinkedHashMap<>());
        Map<String, TrackerNode> weeks = new TreeMap<>();
        for (String date : dates) {
            Map<String, TrackerNode> baseDay = baseChecks.getOrDefault(
                    date, Collections.emptyMap());
            Map<String, TrackerNode> localDay = localChecks.getOrDefault(
                    date, Collections.emptyMap());
            Map<String, TrackerNode> cloudDay = cloudChecks.getOrDefault(
                    date, Collections.emptyMap());
            Set<String> habitIds = new HashSet<>();
            habitIds.addAll(baseDay.keySet());
            habitIds.addAll(localDay.keySet());
            habitIds.addAll(cloudDay.keySet());

            Map<String, TrackerNode> selectedChecks = new TreeMap<>();
            for (String habitId : habitIds) {
                TrackerNode baseCheck = baseDay.get(habitId);
                TrackerNode localCheck = localDay.get(habitId);
                TrackerNode cloudCheck = cloudDay.get(habitId);
                TrackerNode selected;
                if (hasBase) {
                    boolean localChanged = !sameNode(baseCheck, localCheck);
                    selected = localChanged ? localCheck : cloudCheck;
                } else if (isCompletedCheck(localCheck)
                        && !isCompletedCheck(cloudCheck)) {
                    selected = localCheck;
                } else {
                    selected = cloudCheck != null ? cloudCheck : localCheck;
                }
                if (selected != null) {
                    selectedChecks.put(habitId, copyShallow(selected));
                }
            }
            if (selectedChecks.isEmpty()) continue;

            LocalDate parsedDate = LocalDate.parse(date);
            String weekStart = parsedDate.with(DayOfWeek.MONDAY).toString();
            TrackerNode week = weeks.get(weekStart);
            if (week == null) {
                Map<String, String> weekAttributes = new LinkedHashMap<>();
                weekAttributes.put("start", weekStart);
                week = new TrackerNode("week", weekAttributes);
                weeks.put(weekStart, week);
            }
            Map<String, String> dayAttributes = new LinkedHashMap<>();
            dayAttributes.put("date", date);
            TrackerNode day = new TrackerNode("day", dayAttributes);
            day.children.addAll(selectedChecks.values());
            week.children.add(day);
        }
        result.children.addAll(weeks.values());
        return result;
    }

    private static TrackerNode findSection(TrackerNode root, String name) {
        for (TrackerNode child : root.children) {
            if (name.equals(child.name)) return child;
        }
        return null;
    }

    private static Map<String, Map<String, TrackerNode>> dailyChecksByDate(
            TrackerNode section) {
        Map<String, Map<String, TrackerNode>> result = new TreeMap<>();
        if (section == null) return result;
        for (TrackerNode week : section.children) {
            if (!"week".equals(week.name)) continue;
            for (TrackerNode day : week.children) {
                if (!"day".equals(day.name)) continue;
                String date = day.attributes.get("date");
                if (date == null) continue;
                Map<String, TrackerNode> checks = result.computeIfAbsent(
                        date, ignored -> new TreeMap<>());
                for (TrackerNode check : day.children) {
                    if (!"check".equals(check.name)) continue;
                    String habitId = check.attributes.get("habit_id");
                    if (habitId == null) continue;
                    TrackerNode previous = checks.get(habitId);
                    if (previous == null || (!isCompletedCheck(previous)
                            && isCompletedCheck(check))) {
                        checks.put(habitId, check);
                    }
                }
            }
        }
        return result;
    }

    private static boolean isCompletedCheck(TrackerNode node) {
        return node != null && "check".equals(node.name)
                && "true".equals(node.attributes.get("done"));
    }

    private static Map<String, String> canonicalTopicIds(List<TrackerNode> roots) {
        Map<String, String> result = new LinkedHashMap<>();
        for (TrackerNode root : roots) {
            for (TrackerNode section : root.children) {
                if (!"topics".equals(section.name)) continue;
                for (TrackerNode topic : section.children) {
                    String name = normalizedIdentity(topic.attributes.get("name"));
                    String id = topic.attributes.get("id");
                    if (id != null && !name.isEmpty()) result.putIfAbsent(name, id);
                }
            }
        }
        return result;
    }

    private static Map<String, String> canonicalItemIds(List<TrackerNode> roots) {
        Map<String, String> result = new LinkedHashMap<>();
        for (TrackerNode root : roots) {
            for (TrackerNode section : root.children) {
                if (!"topics".equals(section.name)) continue;
                for (TrackerNode topic : section.children) {
                    String topicName = normalizedIdentity(topic.attributes.get("name"));
                    for (TrackerNode item : topic.children) {
                        if (!"item".equals(item.name)) continue;
                        String text = normalizedIdentity(item.attributes.get("text"));
                        String id = item.attributes.get("id");
                        if (id != null && !topicName.isEmpty() && !text.isEmpty()) {
                            result.putIfAbsent(topicName + "\u0000" + text, id);
                        }
                    }
                }
            }
        }
        return result;
    }

    private static Map<String, String> canonicalHabitIds(List<TrackerNode> roots) {
        Map<String, String> result = new LinkedHashMap<>();
        for (TrackerNode root : roots) {
            for (TrackerNode section : root.children) {
                if (!"habits".equals(section.name)) continue;
                for (TrackerNode habit : section.children) {
                    if (!"habit".equals(habit.name)) continue;
                    String name = normalizedIdentity(habit.attributes.get("name"));
                    String id = habit.attributes.get("id");
                    if (id != null && !name.isEmpty()) result.putIfAbsent(name, id);
                }
            }
        }
        return result;
    }

    private static Map<String, String> habitIdAliases(
            List<TrackerNode> roots, Map<String, String> canonicalIds) {
        Map<String, String> result = new HashMap<>();
        for (TrackerNode root : roots) {
            for (TrackerNode section : root.children) {
                if (!"habits".equals(section.name)) continue;
                for (TrackerNode habit : section.children) {
                    if (!"habit".equals(habit.name)) continue;
                    String name = normalizedIdentity(habit.attributes.get("name"));
                    String id = habit.attributes.get("id");
                    String canonicalId = canonicalIds.get(name);
                    if (id != null && canonicalId != null && !id.equals(canonicalId)) {
                        result.put(id, canonicalId);
                    }
                }
            }
        }
        return result;
    }

    private static void remapHabitReferences(
            TrackerNode node, Map<String, String> habitIds) {
        if ("habit".equals(node.name)) {
            String id = node.attributes.get("id");
            if (habitIds.containsKey(id)) node.attributes.put("id", habitIds.get(id));
        } else if ("check".equals(node.name)) {
            String id = node.attributes.get("habit_id");
            if (habitIds.containsKey(id)) {
                node.attributes.put("habit_id", habitIds.get(id));
            }
        }
        for (TrackerNode child : node.children) remapHabitReferences(child, habitIds);
    }

    private static void deduplicateDailyChecks(TrackerNode root) {
        for (TrackerNode section : root.children) {
            if (!"daily_checks".equals(section.name)) continue;
            for (TrackerNode week : section.children) {
                if (!"week".equals(week.name)) continue;
                for (TrackerNode day : week.children) {
                    if (!"day".equals(day.name)) continue;
                    Map<String, TrackerNode> checksByHabit = new LinkedHashMap<>();
                    for (TrackerNode check : day.children) {
                        if (!"check".equals(check.name)) continue;
                        String habitId = check.attributes.get("habit_id");
                        TrackerNode previous = checksByHabit.get(habitId);
                        if (previous == null || (!"true".equals(
                                previous.attributes.get("done"))
                                && "true".equals(check.attributes.get("done")))) {
                            checksByHabit.put(habitId, check);
                        }
                    }
                    Set<TrackerNode> retained = new HashSet<>(checksByHabit.values());
                    day.children.removeIf(check -> "check".equals(check.name)
                            && !retained.contains(check));
                }
            }
        }
    }

    private static void deduplicateHabitRecords(TrackerNode root) {
        for (TrackerNode section : root.children) {
            if (!"habits".equals(section.name)) continue;
            Set<String> names = new HashSet<>();
            section.children.removeIf(habit -> {
                if (!"habit".equals(habit.name)) return false;
                return !names.add(normalizedIdentity(habit.attributes.get("name")));
            });
        }
    }

    private static Map<String, String> topicIdAliases(
            List<TrackerNode> roots, Map<String, String> canonicalIds) {
        Map<String, String> result = new HashMap<>();
        for (TrackerNode root : roots) {
            for (TrackerNode section : root.children) {
                if (!"topics".equals(section.name)) continue;
                for (TrackerNode topic : section.children) {
                    String id = topic.attributes.get("id");
                    String canonical = canonicalIds.get(
                            normalizedIdentity(topic.attributes.get("name")));
                    if (id != null && canonical != null) result.put(id, canonical);
                }
            }
        }
        return result;
    }

    private static Map<String, String> itemIdAliases(
            List<TrackerNode> roots, Map<String, String> canonicalIds) {
        Map<String, String> result = new HashMap<>();
        for (TrackerNode root : roots) {
            for (TrackerNode section : root.children) {
                if (!"topics".equals(section.name)) continue;
                for (TrackerNode topic : section.children) {
                    String topicName = normalizedIdentity(topic.attributes.get("name"));
                    for (TrackerNode item : topic.children) {
                        if (!"item".equals(item.name)) continue;
                        String id = item.attributes.get("id");
                        String canonical = canonicalIds.get(topicName + "\u0000"
                                + normalizedIdentity(item.attributes.get("text")));
                        if (id != null && canonical != null) result.put(id, canonical);
                    }
                }
            }
        }
        return result;
    }

    private static void normalizeTopics(
            TrackerNode node, Map<String, String> topicIds,
            Map<String, String> itemIds) {
        if ("topic".equals(node.name)) {
            String name = normalizedIdentity(node.attributes.get("name"));
            String id = topicIds.get(name);
            if (id != null) node.attributes.put("id", id);
            for (TrackerNode child : node.children) {
                if (!"item".equals(child.name)) continue;
                String itemId = itemIds.get(name + "\u0000"
                        + normalizedIdentity(child.attributes.get("text")));
                if (itemId != null) child.attributes.put("id", itemId);
            }
        }
        for (TrackerNode child : node.children) {
            normalizeTopics(child, topicIds, itemIds);
        }
    }

    private static void deduplicateTopicRecords(TrackerNode node) {
        if ("topics".equals(node.name)) {
            deduplicateChildren(node, "topic", "name");
        } else if ("topic".equals(node.name)) {
            deduplicateChildren(node, "item", "text");
        }
        for (TrackerNode child : node.children) deduplicateTopicRecords(child);
    }

    private static void deduplicateChildren(
            TrackerNode parent, String childName, String identityAttribute) {
        Set<String> seen = new HashSet<>();
        List<TrackerNode> uniqueReversed = new ArrayList<>();
        for (int i = parent.children.size() - 1; i >= 0; i--) {
            TrackerNode child = parent.children.get(i);
            if (!childName.equals(child.name)) {
                uniqueReversed.add(child);
                continue;
            }
            String identity = normalizedIdentity(
                    child.attributes.get(identityAttribute));
            if (identity.isEmpty() || seen.add(identity)) uniqueReversed.add(child);
        }
        Collections.reverse(uniqueReversed);
        parent.children.clear();
        parent.children.addAll(uniqueReversed);
    }

    private static void remapTopicReferences(
            TrackerNode node, Map<String, String> topicIds,
            Map<String, String> itemIds) {
        String topicId = node.attributes.get("topic_id");
        if (topicId != null && topicIds.containsKey(topicId)) {
            node.attributes.put("topic_id", topicIds.get(topicId));
        }
        String sourceKey = node.attributes.get("source_key");
        if (sourceKey != null) {
            for (Map.Entry<String, String> alias : topicIds.entrySet()) {
                sourceKey = sourceKey.replace("topic:" + alias.getKey(),
                        "topic:" + alias.getValue());
                sourceKey = sourceKey.replace("milestone:" + alias.getKey() + ":",
                        "milestone:" + alias.getValue() + ":");
            }
            for (Map.Entry<String, String> alias : itemIds.entrySet()) {
                sourceKey = sourceKey.replace(":" + alias.getKey(),
                        ":" + alias.getValue());
            }
            node.attributes.put("source_key", sourceKey);
        }
        for (TrackerNode child : node.children) {
            remapTopicReferences(child, topicIds, itemIds);
        }
    }

    private static Map<String, Long> remapCredits(
            Map<String, Long> credits, Map<String, String> aliases) {
        Map<String, Long> result = new HashMap<>();
        for (Map.Entry<String, Long> entry : credits.entrySet()) {
            String id = aliases.containsKey(entry.getKey())
                    ? aliases.get(entry.getKey()) : entry.getKey();
            result.put(id, result.containsKey(id)
                    ? result.get(id) + entry.getValue() : entry.getValue());
        }
        return result;
    }

    static Snapshot loadBaseline(Context context, String userId) throws IOException {
        File file = baselineFile(context, userId);
        if (!file.exists()) return null;
        try (FileInputStream input = new FileInputStream(file);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            JSONObject stored = new JSONObject(
                    output.toString(StandardCharsets.UTF_8.name()));
            JSONObject storedCredits = stored.getJSONObject("topicCredits");
            Map<String, Long> credits = new HashMap<>();
            java.util.Iterator<String> keys = storedCredits.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                credits.put(key, storedCredits.getLong(key));
            }
            return new Snapshot(stored.getString("trackerXml"), credits);
        } catch (JSONException exception) {
            throw new IOException("The last cloud sync baseline is invalid.", exception);
        } catch (IOException exception) {
            throw new IOException("Could not read the last cloud sync baseline.", exception);
        }
    }

    static void saveBaseline(Context context, String userId, Snapshot snapshot)
            throws IOException {
        File file = baselineFile(context, userId);
        File temporary = new File(file.getPath() + ".tmp");
        JSONObject stored = new JSONObject();
        JSONObject credits = new JSONObject();
        try {
            stored.put("trackerXml", snapshot.trackerXml);
            for (Map.Entry<String, Long> entry : snapshot.topicCredits.entrySet()) {
                credits.put(entry.getKey(), entry.getValue());
            }
            stored.put("topicCredits", credits);
        } catch (JSONException exception) {
            throw new IOException("Could not save the last cloud sync baseline.", exception);
        }
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            output.write(stored.toString().getBytes(StandardCharsets.UTF_8));
            output.getFD().sync();
        } catch (IOException exception) {
            temporary.delete();
            throw new IOException("Could not save the last cloud sync baseline.", exception);
        }
        try {
            Files.move(temporary.toPath(), file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            if (!temporary.renameTo(file)) {
                temporary.delete();
                throw new IOException("Could not save the last cloud sync baseline.", exception);
            }
        }
    }

    private static File baselineFile(Context context, String userId) throws IOException {
        return new File(context.getFilesDir(), BASE_FILE_PREFIX + digest(userId));
    }

    private static TrackerNode parse(String xml) throws IOException {
        try {
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(new java.io.StringReader(xml));
            List<TrackerNode> stack = new ArrayList<>();
            TrackerNode root = null;
            int event;
            while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    Map<String, String> attributes = new LinkedHashMap<>();
                    for (int i = 0; i < parser.getAttributeCount(); i++) {
                        attributes.put(parser.getAttributeName(i),
                                parser.getAttributeValue(i));
                    }
                    TrackerNode node = new TrackerNode(parser.getName(), attributes);
                    if (stack.isEmpty()) {
                        if (root != null) throw new IOException("Tracker XML has multiple roots.");
                        root = node;
                    } else {
                        stack.get(stack.size() - 1).children.add(node);
                    }
                    stack.add(node);
                } else if (event == XmlPullParser.END_TAG) {
                    if (stack.isEmpty()) throw new IOException("Tracker XML is malformed.");
                    stack.remove(stack.size() - 1);
                } else if (event == XmlPullParser.TEXT && !parser.isWhitespace()) {
                    throw new IOException("Tracker XML contains unsupported text content.");
                }
            }
            if (root == null || !"tracker".equals(root.name) || !stack.isEmpty()) {
                throw new IOException("Tracker XML is invalid.");
            }
            return root;
        } catch (IOException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IOException("Could not parse tracker XML for cloud sync.", exception);
        }
    }

    private static Map<String, NodeEntry> flatten(
            TrackerNode root, boolean matchLogicalTopicRecords,
            boolean matchLogicalHabitRecords) throws IOException {
        Map<String, NodeEntry> result = new TreeMap<>();
        for (int i = 0; i < root.children.size(); i++) {
            TrackerNode child = root.children.get(i);
            String path = "/" + root.name + "/" + child.name;
            flattenNode(child, path, "/" + root.name, i,
                    matchLogicalTopicRecords, matchLogicalHabitRecords, false, result);
        }
        return result;
    }

    private static void flattenNode(
            TrackerNode node, String path, String parentPath, int index,
            boolean matchLogicalTopicRecords, boolean matchLogicalHabitRecords,
            boolean dedupeLogicalRecord,
            Map<String, NodeEntry> result) throws IOException {
        if (result.containsKey(path)) {
            if (!dedupeLogicalRecord) {
                throw new IOException("Tracker XML contains duplicate sync records.");
            }
            String childPrefix = path + "/";
            result.keySet().removeIf(existing -> existing.startsWith(childPrefix));
        }
        result.put(path, new NodeEntry(parentPath, node, index));
        Map<String, Integer> occurrences = new HashMap<>();
        for (int i = 0; i < node.children.size(); i++) {
            TrackerNode child = node.children.get(i);
            String identity;
            String value;
            boolean logicalRecord = matchLogicalTopicRecords
                    && ("topic".equals(child.name) || "item".equals(child.name))
                    || matchLogicalHabitRecords && "habit".equals(child.name);
            if (matchLogicalTopicRecords && "topic".equals(child.name)) {
                identity = "topic-name";
                value = normalizedIdentity(child.attributes.get("name"));
            } else if (matchLogicalHabitRecords && "habit".equals(child.name)) {
                identity = "habit-name";
                value = normalizedIdentity(child.attributes.get("name"));
            } else if (matchLogicalTopicRecords && "item".equals(child.name)) {
                identity = "item-text";
                value = normalizedIdentity(child.attributes.get("text"));
            } else {
                identity = identityAttribute(child);
                value = identity == null ? "" : child.attributes.get(identity);
                if (identity == null) identity = "index";
            }
            String occurrenceKey = child.name + "\u0000" + identity + "\u0000" + value;
            int occurrence = logicalRecord ? 0 : occurrences.containsKey(occurrenceKey)
                    ? occurrences.get(occurrenceKey) : 0;
            occurrences.put(occurrenceKey, occurrence + 1);
            String childPath = path + "/" + child.name + "[" + identity + "="
                    + digest(value) + ":" + occurrence + "]";
            flattenNode(child, childPath, path, i,
                    matchLogicalTopicRecords, matchLogicalHabitRecords,
                    logicalRecord, result);
        }
    }

    private static String normalizedIdentity(String value) {
        return value == null ? "" : value.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static String identityAttribute(TrackerNode node) {
        for (String attribute : new String[] {
                "id", "start", "date", "week_start", "habit_id"
        }) {
            if (node.attributes.containsKey(attribute)) return attribute;
        }
        return null;
    }

    private static int depth(String path) {
        int depth = 0;
        for (int i = 0; i < path.length(); i++) if (path.charAt(i) == '/') depth++;
        return depth;
    }

    private static boolean sameNode(TrackerNode first, TrackerNode second) {
        if (first == second) return true;
        return first != null && second != null
                && first.name.equals(second.name)
                && first.attributes.equals(second.attributes);
    }

    private static TrackerNode copyShallow(TrackerNode source) {
        return new TrackerNode(source.name, new LinkedHashMap<>(source.attributes));
    }

    private static void ensureSelectedParents(
            Map<String, NodeEntry> selected, Map<String, NodeEntry> base,
            Map<String, NodeEntry> local, Map<String, NodeEntry> cloud) {
        List<String> paths = new ArrayList<>(selected.keySet());
        Collections.sort(paths, (left, right) -> depth(left) - depth(right));
        for (String path : paths) {
            String parent = selected.get(path).parentPath;
            while (parent != null && !"/tracker".equals(parent)
                    && !selected.containsKey(parent)) {
                NodeEntry source = local.get(parent);
                if (source == null) source = cloud.get(parent);
                if (source == null) source = base.get(parent);
                if (source == null) break;
                selected.put(parent, new NodeEntry(source.parentPath,
                        copyShallow(source.node), source.index));
                parent = source.parentPath;
            }
        }
    }

    private static void pruneEmptyCheckContainers(Map<String, NodeEntry> nodes) {
        List<String> paths = new ArrayList<>(nodes.keySet());
        Collections.sort(paths, (left, right) -> depth(right) - depth(left));
        Map<String, Integer> childCounts = new HashMap<>();
        for (NodeEntry entry : nodes.values()) {
            childCounts.put(entry.parentPath,
                    childCounts.containsKey(entry.parentPath)
                            ? childCounts.get(entry.parentPath) + 1 : 1);
        }
        for (String path : paths) {
            if (path.contains("/week[start=") || path.contains("/day[date=")) {
                Integer children = childCounts.get(path);
                if (children == null || children == 0) {
                    NodeEntry removed = nodes.remove(path);
                    if (removed != null) {
                        Integer parentCount = childCounts.get(removed.parentPath);
                        if (parentCount != null) {
                            childCounts.put(removed.parentPath, parentCount - 1);
                        }
                    }
                }
            }
        }
    }

    private static TrackerNode chooseRoot(
            TrackerNode base, TrackerNode local, TrackerNode cloud) {
        return copyShallow(sameNode(base, local) ? cloud : local);
    }

    private static TrackerNode buildTree(
            Map<String, NodeEntry> nodes, TrackerNode root) {
        Map<String, TrackerNode> result = new HashMap<>();
        for (Map.Entry<String, NodeEntry> entry : nodes.entrySet()) {
            result.put(entry.getKey(), copyShallow(entry.getValue().node));
        }
        List<String> paths = new ArrayList<>(nodes.keySet());
        Collections.sort(paths, (left, right) -> depth(left) - depth(right));
        Map<String, List<String>> children = new HashMap<>();
        for (String path : paths) {
            NodeEntry entry = nodes.get(path);
            children.computeIfAbsent(entry.parentPath, ignored -> new ArrayList<>()).add(path);
        }
        for (Map.Entry<String, List<String>> entry : children.entrySet()) {
            Collections.sort(entry.getValue(), (left, right) -> {
                int order = Integer.compare(nodes.get(left).index, nodes.get(right).index);
                return order == 0 ? left.compareTo(right) : order;
            });
            TrackerNode parent = result.get(entry.getKey());
            if (parent == null && "/tracker".equals(entry.getKey())) parent = root;
            if (parent != null) {
                for (String childPath : entry.getValue()) {
                    parent.children.add(result.get(childPath));
                }
            }
        }
        return root;
    }

    private static Map<String, Long> mergeCredits(
            Map<String, Long> base, Map<String, Long> local,
            Map<String, Long> cloud, boolean hasBaseline) throws IOException {
        Map<String, Long> result = new HashMap<>();
        List<String> topicIds = new ArrayList<>();
        topicIds.addAll(base.keySet());
        for (String id : local.keySet()) if (!topicIds.contains(id)) topicIds.add(id);
        for (String id : cloud.keySet()) if (!topicIds.contains(id)) topicIds.add(id);
        for (String id : topicIds) {
            long baseValue = base.containsKey(id) ? base.get(id) : 0L;
            long localValue = local.containsKey(id) ? local.get(id) : 0L;
            long cloudValue = cloud.containsKey(id) ? cloud.get(id) : 0L;
            boolean localChanged = localValue != baseValue;
            boolean cloudChanged = cloudValue != baseValue;
            long merged;
            if (!hasBaseline) {
                try {
                    merged = Math.addExact(localValue, cloudValue);
                } catch (ArithmeticException exception) {
                    throw new IOException("Combined topic time is too large.", exception);
                }
            } else if (!localChanged) {
                merged = cloudValue;
            } else if (!cloudChanged) {
                merged = localValue;
            } else if (localValue >= baseValue && cloudValue >= baseValue) {
                try {
                    merged = Math.addExact(baseValue,
                            Math.addExact(localValue - baseValue, cloudValue - baseValue));
                } catch (ArithmeticException exception) {
                    throw new IOException("Combined topic time is too large.", exception);
                }
            } else {
                merged = localValue;
            }
            if (merged > 0L) result.put(id, merged);
        }
        return result;
    }

    private static String serialize(TrackerNode root) throws IOException {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            XmlSerializer serializer = Xml.newSerializer();
            serializer.setOutput(output, "UTF-8");
            serializer.startDocument("UTF-8", true);
            writeNode(serializer, root);
            serializer.endDocument();
            return output.toString(StandardCharsets.UTF_8.name());
        } catch (Exception exception) {
            throw new IOException("Could not build merged tracker data.", exception);
        }
    }

    private static void writeNode(XmlSerializer serializer, TrackerNode node)
            throws Exception {
        serializer.startTag(null, node.name);
        for (Map.Entry<String, String> attribute : node.attributes.entrySet()) {
            serializer.attribute(null, attribute.getKey(), attribute.getValue());
        }
        for (TrackerNode child : node.children) writeNode(serializer, child);
        serializer.endTag(null, node.name);
    }

    private static String digest(String value) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            StringBuilder result = new StringBuilder(64);
            for (byte item : digest.digest(value.getBytes(StandardCharsets.UTF_8))) {
                result.append(String.format(java.util.Locale.ROOT, "%02x", item & 0xff));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IOException("Secure cloud sync storage is unavailable.", exception);
        }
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
