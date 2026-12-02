package com.personal.studytracker;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(AndroidJUnit4.class)
public final class TrackerStoreIntegrationTest {
    private File directory;

    @Before public void createTemporaryStoreDirectory() throws IOException {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        directory = Files.createTempDirectory(
                context.getCacheDir().toPath(), "tracker-store-test-").toFile();
    }

    @After public void removeTemporaryStoreDirectory() throws IOException {
        if (directory == null || !directory.exists()) return;
        deleteTestFiles(directory);
        if (!directory.delete()) throw new IOException("Could not remove test directory");
    }

    private static void deleteTestFiles(File parent) throws IOException {
        File[] files = parent.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.isDirectory()) deleteTestFiles(file);
            if (!file.delete()) throw new IOException("Could not remove test file " + file);
        }
    }

    @Test public void curriculumDefinitionsHaveUniqueNamesAndSteps() {
        Set<String> names = new HashSet<>();
        List<String> topicNames = new ArrayList<>();
        int stepCount = 0;
        int powerShellStepCount = 0;
        for (Curriculum.Definition definition : Curriculum.all()) {
            assertTrue("Duplicate curriculum topic: " + definition.name,
                    names.add(definition.name));
            topicNames.add(definition.name);
            assertFalse(definition.name.trim().isEmpty());
            assertFalse(definition.guidance.trim().isEmpty());
            assertFalse(definition.items.isEmpty());
            Set<String> steps = new HashSet<>();
            for (String item : definition.items) {
                assertFalse(item.trim().isEmpty());
                assertTrue("Duplicate step in " + definition.name, steps.add(item));
                stepCount++;
                if (item.startsWith("PowerShell:")) powerShellStepCount++;
            }
        }
        assertEquals(Curriculum.all().size(), names.size());
        assertEquals(java.util.Arrays.asList(
                "Networking", "Linux", "OS (Windows-focused)", "PowerShell",
                "Scripting", "Cybersecurity Frameworks", "Cloud", "Labs", "CTFs",
                "Choose a Domain", "Tools for That Domain",
                "Free Certifications for That Domain", "Post Achievements on LinkedIn",
                "Apply for Jobs"), topicNames);
        assertEquals(14, names.size());
        assertEquals(166, stepCount);
        assertEquals(23, powerShellStepCount);
        assertTrue(hasCurriculumItem("PowerShell",
                "PowerShell: objects, properties, methods, and the pipeline"));
        assertTrue(hasCurriculumItem("PowerShell",
                "PowerShell: write and test a read-only system inventory script"));
        assertFalse(hasCurriculumItem("OS (Windows-focused)",
                "PowerShell: objects, properties, methods, and the pipeline"));
    }

    @Test public void snapshotNormalizesRepeatedlyEncodedTopicCreditIds()
            throws IOException {
        String topicId = "f9be2534-a1f8-4423-a13c-f018d6730001";
        String xml = "<tracker><topics><topic id=\"" + topicId
                + "\" name=\"PowerShell\"/></topics></tracker>";
        String encodedId = topicId;
        for (int i = 0; i < 13; i++) {
            encodedId = android.util.Base64.encodeToString(
                    encodedId.getBytes(StandardCharsets.UTF_8),
                    android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP);
        }
        Map<String, Long> credits = new HashMap<>();
        credits.put(encodedId, 120L);

        CloudProgressSync.Snapshot normalized =
                new CloudProgressSync.Snapshot(xml, credits);
        assertEquals(1, normalized.topicCredits.size());
        assertEquals(Long.valueOf(120L), normalized.topicCredits.get(topicId));
        assertEquals(normalized.sha256,
                CloudProgressSync.fromDocument(normalized.toDocument()).sha256);
    }

    @Test public void snapshotRetainsDecodedLegacyCreditIdsOutsideCurrentTopics()
            throws IOException {
        String legacyId = "02198cc8-f135-4522-8123-3f3afb5b54d3";
        String xml = "<tracker><topics><topic id=\"current-topic\" "
                + "name=\"Networking\"/></topics></tracker>";
        String encodedId = legacyId;
        for (int i = 0; i < 13; i++) {
            encodedId = android.util.Base64.encodeToString(
                    encodedId.getBytes(StandardCharsets.UTF_8),
                    android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP);
        }
        Map<String, Long> credits = new HashMap<>();
        credits.put(encodedId, 103320L);

        CloudProgressSync.Snapshot normalized =
                new CloudProgressSync.Snapshot(xml, credits);
        assertEquals(1, normalized.topicCredits.size());
        assertEquals(Long.valueOf(103320L), normalized.topicCredits.get(legacyId));
        assertEquals(normalized.sha256,
                CloudProgressSync.fromDocument(normalized.toDocument()).sha256);
    }

    @Test public void supplementalCurriculumAddsMissingStepsWithoutChangingProgress()
            throws IOException {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<tracker version=\"1\"><topics curriculum_version=\"5\" "
                + "additions_version=\"0\">"
                + "<topic id=\"networking\" name=\"Networking\" guidance=\"existing note\">"
                + "<item id=\"done-osi\" text=\"OSI model (7 layers)\" done=\"true\"/>"
                + "<item id=\"todo-firewall\" text=\"Firewalls &amp; ACLs\" done=\"false\"/>"
                + "</topic>"
                + "<topic id=\"windows\" name=\"OS (Windows-focused)\" guidance=\"\">"
                + "<item id=\"done-powershell\" text=\"PowerShell: splatting\" done=\"true\"/>"
                + "</topic></topics></tracker>";
        Files.write(new File(directory, "tracker.xml").toPath(),
                xml.getBytes(StandardCharsets.UTF_8));

        TrackerStore updated = new TrackerStore(directory);
        TrackerStore.Topic powerShell = findTopic(updated, "PowerShell");
        assertTrue(hasTopicItem(updated, "networking", "OSI model (7 layers)", true));
        assertTrue(hasTopicItem(updated, "networking", "Firewalls & ACLs", false));
        assertTrue(hasTopicItem(updated, "networking", "What is a network", false));
        assertTrue(hasTopicItem(updated, "networking",
                "Network scanning with Nmap (own lab)", false));
        assertTrue(hasTopicItem(updated, powerShell.id, "PowerShell: splatting", true));
        assertTrue(hasTopicItem(updated, powerShell.id,
                "PowerShell: Pester testing", false));
        assertTrue(hasTopicItem(updated, "windows", "BitLocker", false));
        assertEquals(1, countTopicItem(updated, "networking", "What is a network"));

        TrackerStore reloaded = new TrackerStore(directory);
        assertTrue(hasTopicItem(reloaded, "networking", "OSI model (7 layers)", true));
        assertTrue(hasTopicItem(reloaded, "networking", "Firewalls & ACLs", false));
        assertTrue(hasTopicItem(reloaded, powerShell.id,
                "PowerShell: splatting", true));
        assertTrue(hasTopicItem(reloaded, "windows", "BitLocker", false));
        assertEquals(1, countTopicItem(reloaded, "networking", "What is a network"));
        assertEquals(1, countTopicItem(reloaded, powerShell.id,
                "PowerShell: Pester testing"));
    }

    @Test public void powerShellStepsMoveToOwnTopicAndKeepCompletion()
            throws IOException {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<tracker version=\"1\"><topics curriculum_version=\"5\" "
                + "additions_version=\"1\">"
                + "<topic id=\"windows\" name=\"OS (Windows-focused)\" guidance=\"\">"
                + "<item id=\"done-windows\" text=\"Windows Event Logs\" done=\"true\"/>"
                + "<item id=\"done-powershell\" text=\"PowerShell: cmdlets, verbs, parameters, "
                + "and Get-Help\" done=\"true\"/>"
                + "<item id=\"todo-powershell\" text=\"PowerShell: splatting\" done=\"false\"/>"
                + "</topic></topics></tracker>";
        Files.write(new File(directory, "tracker.xml").toPath(),
                xml.getBytes(StandardCharsets.UTF_8));

        TrackerStore updated = new TrackerStore(directory);
        assertTrue(hasTopic(updated, null, "PowerShell"));
        TrackerStore.Topic powerShell = findTopic(updated, "PowerShell");
        TrackerStore.Topic windows = findTopic(updated, "OS (Windows-focused)");
        assertEquals(updated.getTopics().indexOf(windows) + 1,
                updated.getTopics().indexOf(powerShell));
        assertTrue(hasTopicItem(updated, powerShell.id,
                "PowerShell: cmdlets, verbs, parameters, and Get-Help", true));
        assertTrue(hasTopicItem(updated, powerShell.id, "PowerShell: splatting", false));
        assertEquals("done-powershell", findTopicItemId(powerShell,
                "PowerShell: cmdlets, verbs, parameters, and Get-Help"));
        assertTrue(hasTopicItem(updated, "windows", "Windows Event Logs", true));
        assertEquals(0, countTopicItem(updated, windows.id,
                "PowerShell: cmdlets, verbs, parameters, and Get-Help"));

        TrackerStore reloaded = new TrackerStore(directory);
        assertTrue(hasTopicItem(reloaded, powerShell.id,
                "PowerShell: cmdlets, verbs, parameters, and Get-Help", true));
        assertEquals(0, countTopicItem(reloaded, windows.id, "PowerShell: splatting"));
    }

    @Test public void cloudSnapshotFingerprintCoversTrackerAndTopicCredits()
            throws IOException {
        Map<String, Long> credits = new HashMap<>();
        credits.put("linux", 3600L);
        credits.put("networking", 120L);
        CloudProgressSync.Snapshot first =
                new CloudProgressSync.Snapshot("<tracker/>", credits);
        Map<String, Long> reorderedCredits = new HashMap<>();
        reorderedCredits.put("networking", 120L);
        reorderedCredits.put("linux", 3600L);
        CloudProgressSync.Snapshot reordered =
                new CloudProgressSync.Snapshot("<tracker/>", reorderedCredits);
        assertEquals(first.sha256, reordered.sha256);

        Map<String, Object> document = new HashMap<>();
        document.put("formatVersion", 1L);
        document.put("trackerXml", first.trackerXml);
        document.put("topicCredits", credits);
        document.put("sha256", first.sha256);
        assertEquals(first.sha256,
                CloudProgressSync.fromDocument(document).sha256);

        document.put("sha256", "modified");
        try {
            CloudProgressSync.fromDocument(document);
            fail("Modified cloud progress must fail its integrity check");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("integrity"));
        }
        credits.put("linux", 3601L);
        assertFalse(first.sha256.equals(
                new CloudProgressSync.Snapshot("<tracker/>", credits).sha256));
    }

    @Test public void cloudMergeCombinesChangesAndUsesLastSyncForSameRecord()
            throws IOException {
        String baseXml = "<tracker version=\"1\"><habits>"
                + "<habit id=\"h1\" name=\"Habit\"/>"
                + "</habits><plans><plan id=\"p1\" text=\"Remove me\"/>"
                + "</plans></tracker>";
        String localXml = "<tracker version=\"1\"><habits>"
                + "<habit id=\"h1\" name=\"Local edit\"/>"
                + "</habits><plans/></tracker>";
        String cloudXml = "<tracker version=\"1\"><habits>"
                + "<habit id=\"h1\" name=\"Cloud edit\"/>"
                + "</habits><plans><plan id=\"p1\" text=\"Remove me\"/>"
                + "<plan id=\"p2\" text=\"Cloud addition\"/>"
                + "</plans></tracker>";
        Map<String, Long> baseCredits = new HashMap<>();
        baseCredits.put("topic", 100L);
        Map<String, Long> localCredits = new HashMap<>();
        localCredits.put("topic", 150L);
        Map<String, Long> cloudCredits = new HashMap<>();
        cloudCredits.put("topic", 130L);

        CloudProgressSync.Snapshot merged = CloudProgressSync.merge(
                new CloudProgressSync.Snapshot(baseXml, baseCredits),
                new CloudProgressSync.Snapshot(localXml, localCredits),
                new CloudProgressSync.Snapshot(cloudXml, cloudCredits));

        assertTrue(merged.trackerXml.contains("name=\"Local edit\""));
        assertTrue(merged.trackerXml.contains("id=\"p2\""));
        assertFalse(merged.trackerXml.contains("id=\"p1\""));
        assertEquals(Long.valueOf(180L), merged.topicCredits.get("topic"));
    }

    @Test public void cloudMergePropagatesRemoteDeletions()
            throws IOException {
        String baseXml = "<tracker version=\"1\"><habits>"
                + "<habit id=\"h1\" name=\"Delete remotely\"/>"
                + "</habits></tracker>";
        CloudProgressSync.Snapshot base =
                new CloudProgressSync.Snapshot(baseXml, new HashMap<>());
        CloudProgressSync.Snapshot merged = CloudProgressSync.merge(
                base, base,
                new CloudProgressSync.Snapshot(
                        "<tracker version=\"1\"><habits/></tracker>",
                        new HashMap<>()));

        assertFalse(merged.trackerXml.contains("h1"));
    }

    @Test public void firstCloudMergeKeepsUniqueLocalAdditionsAndLatestCloudEdits()
            throws IOException {
        CloudProgressSync.Snapshot local = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><habits>"
                        + "<habit id=\"shared\" name=\"Local version\"/>"
                        + "<habit id=\"local-only\" name=\"Local addition\"/>"
                        + "</habits></tracker>", new HashMap<>());
        CloudProgressSync.Snapshot cloud = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><habits>"
                        + "<habit id=\"shared\" name=\"Latest cloud version\"/>"
                        + "<habit id=\"cloud-only\" name=\"Cloud addition\"/>"
                        + "</habits></tracker>", new HashMap<>());

        CloudProgressSync.Snapshot merged =
                CloudProgressSync.merge(null, local, cloud);

        assertTrue(merged.trackerXml.contains("Latest cloud version"));
        assertTrue(merged.trackerXml.contains("local-only"));
        assertTrue(merged.trackerXml.contains("cloud-only"));
    }

    @Test public void firstCloudMergePreservesLocallyCheckedHabitWithMatchingId()
            throws IOException {
        String day = "2026-12-02";
        CloudProgressSync.Snapshot local = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><habits><habit id=\"read\" "
                        + "name=\"Read\" core=\"false\"/></habits><daily_checks>"
                        + "<week start=\"2026-11-30\"><day date=\"" + day
                        + "\"><check habit_id=\"read\" done=\"true\"/>"
                        + "</day></week></daily_checks></tracker>",
                new HashMap<>());
        CloudProgressSync.Snapshot cloud = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><habits><habit id=\"read\" "
                        + "name=\"Read\" core=\"false\"/></habits><daily_checks>"
                        + "<week start=\"2026-11-30\"><day date=\"" + day
                        + "\"><check habit_id=\"read\" done=\"false\"/>"
                        + "</day></week></daily_checks></tracker>",
                new HashMap<>());

        CloudProgressSync.Snapshot merged =
                CloudProgressSync.merge(null, local, cloud);

        TrackerStore restored = storeFromXml(merged.trackerXml);
        assertEquals(Boolean.TRUE, restored.getChecks().get(day).get("read"));
    }

    @Test public void cloudMergeDoesNotClearLocallyCheckedHabitWhenCloudIsUnchecked()
            throws IOException {
        String day = "2026-12-02";
        String baseXml = "<tracker version=\"1\"><habits><habit id=\"read\" "
                + "name=\"Read\" core=\"false\"/></habits><daily_checks>"
                + "<week start=\"2026-11-30\"><day date=\"" + day
                + "\"><check habit_id=\"read\" done=\"false\"/>"
                + "</day></week></daily_checks></tracker>";
        String localXml = baseXml.replace("done=\"false\"", "done=\"true\"");
        CloudProgressSync.Snapshot base =
                new CloudProgressSync.Snapshot(baseXml, new HashMap<>());
        CloudProgressSync.Snapshot local =
                new CloudProgressSync.Snapshot(localXml, new HashMap<>());
        CloudProgressSync.Snapshot cloud =
                new CloudProgressSync.Snapshot(baseXml, new HashMap<>());

        CloudProgressSync.Snapshot merged =
                CloudProgressSync.merge(base, local, cloud);

        TrackerStore restored = storeFromXml(merged.trackerXml);
        assertEquals(Boolean.TRUE, restored.getChecks().get(day).get("read"));
    }

    @Test public void firstCloudMergePreservesCheckInsAcrossDifferentHabitIds()
            throws IOException {
        String day = "2026-12-02";
        CloudProgressSync.Snapshot local = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><habits><habit id=\"local-id\" "
                        + "name=\"Read\" core=\"false\"/></habits><daily_checks/></tracker>",
                new HashMap<>());
        CloudProgressSync.Snapshot cloud = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><habits><habit id=\"cloud-id\" "
                        + "name=\"Read\" core=\"false\"/></habits><daily_checks>"
                        + "<week start=\"2026-11-30\"><day date=\"" + day
                        + "\"><check habit_id=\"cloud-id\" done=\"true\"/>"
                        + "</day></week></daily_checks></tracker>",
                new HashMap<>());

        CloudProgressSync.Snapshot merged =
                CloudProgressSync.merge(null, local, cloud);

        assertEquals(1, countOccurrences(merged.trackerXml, "<habit "));
        assertTrue(merged.trackerXml.contains("id=\"local-id\""));
        TrackerStore restored = storeFromXml(merged.trackerXml);
        assertEquals(Boolean.TRUE, restored.getChecks().get(day).get("local-id"));
    }

    @Test public void firstCloudMergeKeepsLocalCheckAcrossDifferentHabitIds()
            throws IOException {
        String day = "2026-12-02";
        CloudProgressSync.Snapshot local = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><habits><habit id=\"local-id\" "
                        + "name=\"Read\" core=\"false\"/></habits><daily_checks>"
                        + "<week start=\"2026-11-30\"><day date=\"" + day
                        + "\"><check habit_id=\"local-id\" done=\"true\"/>"
                        + "</day></week></daily_checks></tracker>",
                new HashMap<>());
        CloudProgressSync.Snapshot cloud = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><habits><habit id=\"cloud-id\" "
                        + "name=\"Read\" core=\"false\"/></habits><daily_checks>"
                        + "<week start=\"2026-11-30\"><day date=\"" + day
                        + "\"><check habit_id=\"cloud-id\" done=\"false\"/>"
                        + "</day></week></daily_checks></tracker>",
                new HashMap<>());

        CloudProgressSync.Snapshot merged =
                CloudProgressSync.merge(null, local, cloud);

        TrackerStore restored = storeFromXml(merged.trackerXml);
        assertEquals(Boolean.TRUE, restored.getChecks().get(day).get("local-id"));
    }

    @Test public void cloudMergeRepairsExistingDuplicateHabitIdsAndCheckIns()
            throws IOException {
        String baseXml = "<tracker version=\"1\"><habits>"
                + "<habit id=\"local-id\" name=\"Read\" core=\"false\"/>"
                + "<habit id=\"cloud-id\" name=\"Read\" core=\"false\"/>"
                + "</habits><daily_checks><week start=\"2026-11-30\"><day "
                + "date=\"2026-12-02\"><check habit_id=\"local-id\" done=\"false\"/>"
                + "<check habit_id=\"cloud-id\" done=\"true\"/></day></week>"
                + "</daily_checks></tracker>";
        CloudProgressSync.Snapshot base =
                new CloudProgressSync.Snapshot(baseXml, new HashMap<>());
        CloudProgressSync.Snapshot merged =
                CloudProgressSync.merge(base, base, base);

        assertEquals(1, countOccurrences(merged.trackerXml, "<habit "));
        assertEquals(1, countOccurrences(merged.trackerXml, "<check "));
        TrackerStore restored = storeFromXml(merged.trackerXml);
        assertEquals(Boolean.TRUE, restored.getChecks().get("2026-12-02").get("local-id"));
    }

    @Test public void firstCloudMergeMatchesTopicsByNameAndStepsByText()
            throws IOException {
        CloudProgressSync.Snapshot local = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><topics><topic id=\"local-topic\" "
                        + "name=\"Linux\" guidance=\"Local note\"><item id=\"local-step\" "
                        + "text=\"Install Linux\" done=\"false\"/></topic></topics></tracker>",
                new HashMap<>());
        CloudProgressSync.Snapshot cloud = new CloudProgressSync.Snapshot(
                "<tracker version=\"1\"><topics><topic id=\"cloud-topic\" "
                        + "name=\"Linux\" guidance=\"Cloud note\"><item id=\"cloud-step\" "
                        + "text=\"Install Linux\" done=\"true\"/></topic>"
                        + "<topic id=\"cloud-backup\" name=\"Linux\" "
                        + "guidance=\"Latest cloud note\"><item id=\"cloud-backup-step\" "
                        + "text=\"Install Linux\" done=\"false\"/></topic></topics></tracker>",
                new HashMap<>());

        CloudProgressSync.Snapshot merged =
                CloudProgressSync.merge(null, local, cloud);

        assertEquals(1, countOccurrences(merged.trackerXml, "<topic "));
        assertEquals(1, countOccurrences(merged.trackerXml, "<item "));
        assertTrue(merged.trackerXml.contains("id=\"local-topic\""));
        assertTrue(merged.trackerXml.contains("id=\"local-step\""));
        assertTrue(merged.trackerXml.contains("guidance=\"Latest cloud note\""));
    }

    @Test public void existingDuplicateTopicsCollapseToOneUpdatedTopic()
            throws IOException {
        String baseXml = "<tracker version=\"1\"><topics>"
                + "<topic id=\"original\" name=\"Linux\" guidance=\"Old note\"/>"
                + "</topics></tracker>";
        String cloudXml = "<tracker version=\"1\"><topics>"
                + "<topic id=\"original\" name=\"Linux\" guidance=\"Old note\"/>"
                + "<topic id=\"backup\" name=\"Linux\" guidance=\"Updated note\"/>"
                + "</topics></tracker>";
        Map<String, Long> baseCredits = new HashMap<>();
        baseCredits.put("original", 60L);
        Map<String, Long> cloudCredits = new HashMap<>();
        cloudCredits.put("original", 60L);
        cloudCredits.put("backup", 15L);
        CloudProgressSync.Snapshot base =
                new CloudProgressSync.Snapshot(baseXml, baseCredits);
        CloudProgressSync.Snapshot local =
                new CloudProgressSync.Snapshot(baseXml, baseCredits);
        CloudProgressSync.Snapshot cloud =
                new CloudProgressSync.Snapshot(cloudXml, cloudCredits);

        CloudProgressSync.Snapshot merged =
                CloudProgressSync.merge(base, local, cloud);

        assertEquals(1, countOccurrences(merged.trackerXml, "<topic "));
        assertTrue(merged.trackerXml.contains("id=\"original\""));
        assertTrue(merged.trackerXml.contains("guidance=\"Updated note\""));
        assertEquals(Long.valueOf(75L), merged.topicCredits.get("original"));
    }

    private static int countOccurrences(String value, String target) {
        int count = 0;
        int index = 0;
        while ((index = value.indexOf(target, index)) >= 0) {
            count++;
            index += target.length();
        }
        return count;
    }

    private TrackerStore storeFromXml(String xml) throws IOException {
        Files.write(new File(directory, "tracker.xml").toPath(),
                xml.getBytes(StandardCharsets.UTF_8));
        return new TrackerStore(directory);
    }

    @Test public void curriculumTopicsUnlockFromCurrentChecklistProgress() throws IOException {
        TrackerStore store = new TrackerStore(directory);
        TrackerStore.Topic linux = store.getTopics().get(0);
        TrackerStore.Topic scripting = store.getTopics().get(2);
        TrackerStore.Topic finalTopic = store.getTopics().get(
                store.getTopics().size() - 1);

        assertTrue(TrackerMetrics.isTopicUnlocked(store, linux));
        assertTrue(TrackerMetrics.isTopicUnlocked(store, scripting));
        assertTrue(TrackerMetrics.isTopicUnlocked(store, finalTopic));
        assertEquals(linux, TrackerMetrics.currentActiveTopic(store));

        for (TrackerStore.TopicItem item : linux.items) {
            store.setTopicItemDone(linux.id, item.id, true);
        }
        store.setTopicItemDone(linux.id, linux.items.get(0).id, false);
        assertTrue(TrackerMetrics.isTopicUnlocked(store, finalTopic));
        assertEquals(linux, TrackerMetrics.currentActiveTopic(store));
    }

    @Test public void topicCompletionAchievementTracksCheckStateAndFinishTime()
            throws IOException, InterruptedException {
        TrackerStore store = new TrackerStore(directory);
        store.addTopic("Achievement test", "");
        TrackerStore.Topic topic = store.getTopics().get(store.getTopics().size() - 1);
        store.addTopicItem(topic.id, "Complete this step", true);
        TrackerStore.TopicItem item = topic.items.get(0);

        store.setTopicItemDone(topic.id, item.id, true);
        TrackerStore.Achievement completed = findAchievement(
                store, "topic:" + topic.id);
        assertTrue(completed.completedAtMillis > 0L);
        long firstCompletion = completed.completedAtMillis;
        assertTrue(findAchievement(store, "milestone:" + topic.id + ":" + item.id)
                .completedAtMillis > 0L);

        store.setTopicItemDone(topic.id, item.id, false);
        assertFalse(hasAchievement(store, "topic:" + topic.id));
        assertFalse(hasAchievement(store, "milestone:" + topic.id + ":" + item.id));

        Thread.sleep(5L);
        store.setTopicItemDone(topic.id, item.id, true);
        TrackerStore.Achievement recompleted = findAchievement(store, "topic:" + topic.id);
        assertTrue(recompleted.completedAtMillis > firstCompletion);
        assertTrue(recompleted.date.equals(LocalDate.now().toString()));

        TrackerStore persisted = new TrackerStore(directory);
        assertEquals(recompleted.completedAtMillis,
                findAchievement(persisted, "topic:" + topic.id).completedAtMillis);
        persisted.addTopicItem(topic.id, "A new step");

        TrackerStore reloaded = new TrackerStore(directory);
        assertFalse(hasAchievement(reloaded, "topic:" + topic.id));
        assertFalse(hasAchievement(reloaded, "milestone:" + topic.id + ":" + item.id));
    }

    @Test public void topicStudyTimeIncludesSessionsAndReadingLogs() throws IOException {
        TrackerStore store = new TrackerStore(directory);
        TrackerStore.Topic topic = store.getTopics().get(0);
        String today = LocalDate.now().toString();
        store.addSession(today, "09:00", "09:30", 1800,
                topic.id, topic.name, false);
        store.addReadingLog(today, topic.id, 30, 0, "Study notes");
        assertEquals(3600L, TrackerMetrics.topicStudySeconds(store, topic.id));
        assertEquals(0L, TrackerMetrics.topicStudySeconds(store, "unrelated-topic"));
    }

    @Test public void deletingReadingLogHidesItButPreservesTopicAndGraphTime()
            throws IOException {
        TrackerStore store = new TrackerStore(directory);
        TrackerStore.Topic topic = store.getTopics().get(0);
        LocalDate day = LocalDate.now();
        store.addReadingLog(day.toString(), topic.id, 30, 4, "Keep credited time");
        String readingId = store.getReadingLogs().get(0).id;

        store.deleteReadingLog(readingId);

        assertTrue(store.getReadingLogs().isEmpty());
        assertEquals(1800L, TrackerMetrics.topicStudySeconds(store, topic.id));
        assertEquals(1800L, TrackerMetrics.studySecondsOnDay(store, day));
        assertEquals(1800, TrackerMetrics.week(
                store, day.with(DayOfWeek.MONDAY)).sessionSeconds);

        TrackerStore reloaded = new TrackerStore(directory);
        assertTrue(reloaded.getReadingLogs().isEmpty());
        assertEquals(1, reloaded.getReadingTimeEntries().size());
        assertEquals(1800L, TrackerMetrics.topicStudySeconds(reloaded, topic.id));
        assertEquals(1800L, TrackerMetrics.studySecondsOnDay(reloaded, day));
    }

    @Test public void earlierTopicTimeDoesNotChangeDatedStudyTotals() throws IOException {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "multi_clocks", Context.MODE_PRIVATE);
        Map<String, ?> original = new HashMap<>(prefs.getAll());
        try {
            TrackerStore store = new TrackerStore(directory);
            store.addTopic("Prior time test " + UUID.randomUUID(), "");
            TrackerStore.Topic topic = store.getTopics().get(store.getTopics().size() - 1);
            store.addSession(LocalDate.now().toString(), "09:00", "09:30",
                    1800, topic.id, topic.name, false);
            LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
            long datedStudyBefore = TrackerMetrics.week(store, monday).sessionSeconds;
            long totalBefore = MultiTimerStore.topicStudySeconds(context, topic.id);

            MultiTimerStore.creditTopicTime(context, topic.id, 3 * 3600L + 20 * 60L);

            assertEquals(1800L, TrackerMetrics.topicStudySeconds(store, topic.id));
            assertEquals(datedStudyBefore, TrackerMetrics.week(store, monday).sessionSeconds);
            assertEquals(totalBefore + 3 * 3600L + 20 * 60L,
                    MultiTimerStore.topicStudySeconds(context, topic.id));
            assertEquals(3 * 3600L + 20 * 60L,
                    MultiTimerStore.creditedTopicSeconds(context, topic.id));
            MultiTimerStore.creditTopicTime(context, topic.id, -3600L);
            assertEquals(3 * 3600L + 20 * 60L,
                    MultiTimerStore.creditedTopicSeconds(context, topic.id));
        } finally {
            android.content.SharedPreferences.Editor restore = prefs.edit();
            for (String key : prefs.getAll().keySet()) {
                if (key.startsWith("topic_credit_")) restore.remove(key);
            }
            for (Map.Entry<String, ?> entry : original.entrySet()) {
                if (entry.getKey().startsWith("topic_credit_")) {
                    restore.putLong(entry.getKey(), (Long) entry.getValue());
                }
            }
            restore.apply();
        }
    }

    @Test public void cycleDurationsValidateAndFitTotalFocusTime() {
        assertFalse(TimerAlarmScheduler.isValidCycleFocusMinutes(4));
        assertTrue(TimerAlarmScheduler.isValidCycleFocusMinutes(5));
        assertTrue(TimerAlarmScheduler.isValidCycleBreakMinutes(1));
        assertFalse(TimerAlarmScheduler.isValidCycleBreakMinutes(0));
        assertEquals(5, TimerAlarmScheduler.cycleRoundCount(120, 25));
        assertEquals(25 * 60, TimerAlarmScheduler.cycleRoundSeconds(120 * 60, 25));
        assertEquals(20 * 60, TimerAlarmScheduler.cycleRoundSeconds(20 * 60, 25));
        assertEquals(0, TimerAlarmScheduler.cycleRoundSeconds(0, 25));
        assertEquals(4, TimerAlarmScheduler.cyclePlanSize("25,25,25,25", true));
        assertEquals(5, TimerAlarmScheduler.cyclePlanMinutes("25,50,90", 0, true));
        assertEquals(50, TimerAlarmScheduler.cyclePlanMinutes("25,50,90", 1, true));
        assertEquals(1, TimerAlarmScheduler.cyclePlanSize("0", true));
        assertEquals(0, TimerAlarmScheduler.cyclePlanSize("5,ten,5", false));
    }

    @Test public void weeklyComparisonDoesNotOverwriteDailyComparisonsOrNotes()
            throws IOException {
        TrackerStore store = new TrackerStore(directory);
        LocalDate today = LocalDate.now();
        String monday = today.with(DayOfWeek.MONDAY).toString();
        store.setStudyComparison(today.toString(), TrackerStore.STUDY_LESS);
        store.setWeeklyStudyComparison(monday, TrackerStore.STUDY_MORE);
        store.saveReview(monday, "blocker", "change", "notes");

        TrackerStore reloaded = new TrackerStore(directory);
        assertEquals(TrackerStore.STUDY_LESS,
                reloaded.getStudyComparisons().get(today.toString()));
        assertEquals(TrackerStore.STUDY_MORE,
                reloaded.getReview(monday).studyComparison);
        assertEquals("blocker", reloaded.getReview(monday).blocker);
        assertEquals("notes", reloaded.getReview(monday).notes);
    }

    @Test public void dailyLogPersistsComparisonReasonAndPastDayEvents() throws IOException {
        TrackerStore store = new TrackerStore(directory);
        LocalDate yesterday = LocalDate.now().minusDays(1);
        String yesterdayText = yesterday.toString();
        store.saveDailyLog(yesterdayText, TrackerStore.STUDY_LESS,
                "I had family commitments", "Visited my parents and took a long walk.");

        TrackerStore reloaded = new TrackerStore(directory);
        assertEquals(TrackerStore.STUDY_LESS,
                reloaded.getStudyComparisons().get(yesterdayText));
        assertEquals("I had family commitments",
                reloaded.getStudyComparisonReasons().get(yesterdayText));
        assertEquals("Visited my parents and took a long walk.",
                reloaded.getDailyEvents().get(yesterdayText));

        reloaded.saveDailyLog(yesterdayText, "", "", "Updated day notes.");
        TrackerStore updated = new TrackerStore(directory);
        assertFalse(updated.getStudyComparisons().containsKey(yesterdayText));
        assertFalse(updated.getStudyComparisonReasons().containsKey(yesterdayText));
        assertEquals("Updated day notes.", updated.getDailyEvents().get(yesterdayText));
    }

    @Test public void dailyLogRejectsFutureDatesWithoutChangingExistingData()
            throws IOException {
        TrackerStore store = new TrackerStore(directory);
        String today = LocalDate.now().toString();
        store.saveDailyLog(today, TrackerStore.STUDY_MORE, "Had extra time", "Studied.");
        try {
            store.saveDailyLog(LocalDate.now().plusDays(1).toString(),
                    TrackerStore.STUDY_LESS, "Future", "Future event");
            fail("Expected future daily logs to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("today or an earlier day"));
        }
        TrackerStore reloaded = new TrackerStore(directory);
        assertEquals(TrackerStore.STUDY_MORE,
                reloaded.getStudyComparisons().get(today));
        assertEquals("Had extra time", reloaded.getStudyComparisonReasons().get(today));
        assertEquals("Studied.", reloaded.getDailyEvents().get(today));
    }

    @Test public void jobApplicationsAndAchievementsPersistWithoutDuplicates()
            throws IOException {
        TrackerStore store = new TrackerStore(directory);
        store.addJobApplication("Example Co", "SOC Analyst", LocalDate.now().toString(),
                "Applied", "Follow up next week");
        TrackerStore.Topic topic = store.getTopics().get(0);
        TrackerStore.TopicItem milestone = topic.items.get(0);
        store.setTopicItemMilestone(topic.id, milestone.id, true);
        store.setTopicItemDone(topic.id, milestone.id, true);
        store.setTopicItemDone(topic.id, milestone.id, false);
        store.setTopicItemDone(topic.id, milestone.id, true);

        store.addTopic("One-step topic", "");
        TrackerStore.Topic custom = store.getTopics().get(store.getTopics().size() - 1);
        store.addTopicItem(custom.id, "Finish");
        TrackerStore.TopicItem finalItem = custom.items.get(0);
        store.setTopicItemDone(custom.id, finalItem.id, true);
        assertEquals(2, store.getAchievements().size());

        TrackerStore.Achievement postedAchievement = store.getAchievements().get(0);
        store.setAchievementPosted(postedAchievement.id, true);
        TrackerStore reloaded = new TrackerStore(directory);
        assertEquals(1, reloaded.getJobApplications().size());
        TrackerStore.JobApplication application = reloaded.getJobApplications().get(0);
        assertEquals("Example Co", application.company);
        assertEquals("SOC Analyst", application.role);
        assertEquals("Follow up next week", application.notes);
        assertEquals(2, reloaded.getAchievements().size());
        assertTrue(reloaded.getAchievements().get(0).postedToLinkedIn);
        assertTrue(reloaded.getTopics().get(0).items.get(0).milestone);
        assertTrue(reloaded.getTopics().get(0).items.get(0).done);
    }

    @Test public void invalidJobApplicationsAreRejectedWithoutSaving() throws IOException {
        TrackerStore store = new TrackerStore(directory);
        try {
            store.addJobApplication("", "Analyst", LocalDate.now().toString(),
                    "Applied", "");
            fail("Expected the company name to be required");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("Company name"));
        }
        try {
            store.addJobApplication("Example Co", "Analyst",
                    LocalDate.now().plusDays(1).toString(), "Applied", "");
            fail("Expected future application dates to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("future"));
        }
        assertTrue(store.getJobApplications().isEmpty());
    }

    @Test public void storeRoundTripFeedsReviewMetrics() throws IOException {
        TrackerStore store = new TrackerStore(directory);
        LocalDate today = LocalDate.now();
        String day = today.toString();
        String monday = today.with(DayOfWeek.MONDAY).toString();

        assertEquals(13, store.getTopics().size());
        TrackerStore.Topic topic = store.getTopics().get(0);
        TrackerStore.TopicItem item = topic.items.get(0);
        store.setTopicItemDone(topic.id, item.id, true);

        store.addHabit("Test habit", true);
        TrackerStore.Habit habit = store.getHabits().get(0);
        store.setCheck(habit.id, day, true);
        store.addTarget(day, "Test goal", 3, 3, "met");
        store.addPlan(day, "14:00", "14:30", "Test plan");
        int repeatMask = 1 << (today.getDayOfWeek().getValue() - 1);
        store.addPlan(day, "15:00", "15:30", "Weekly plan", repeatMask);
        store.setPlanDone(store.getPlans().get(1).id, today, true);
        store.addSession(day, "09:00", "09:25", 25 * 60, topic.id, topic.name, false,
                "Finish the first section", "Completed the reading", "Check my messages");
        store.setStudyComparison(day, TrackerStore.STUDY_MORE);
        store.setStudyComparison(today.minusDays(1).toString(), TrackerStore.STUDY_LESS);
        store.addReadingLog(day, topic.id, 15, 3, "Test reading");
        store.addReadingLogForTarget(day, "Philosophy", 90, 0, "");
        store.saveReview(monday, "distraction", "shorter sessions", "test note");

        TrackerStore reloaded = new TrackerStore(directory);
        assertEquals(1, reloaded.getHabits().size());
        assertTrue(TrackerMetrics.isDone(reloaded.getChecks(), habit.id, today));
        assertEquals(2, reloaded.getPlans().size());
        TrackerStore.PlanItem recurring = reloaded.getPlans().get(1);
        assertTrue(recurring.occursOn(today));
        assertTrue(recurring.isDoneOn(today));
        assertFalse(recurring.done);
        assertFalse(recurring.occursOn(today.plusDays(1)));
        assertEquals(1, reloaded.getSessions().size());
        assertEquals("Finish the first section", reloaded.getSessions().get(0).intention);
        assertEquals("Completed the reading", reloaded.getSessions().get(0).recap);
        assertEquals("Check my messages", reloaded.getSessions().get(0).distractions);
        assertEquals(TrackerStore.STUDY_MORE,
                reloaded.getStudyComparisons().get(day));
        assertEquals(TrackerStore.STUDY_LESS,
                reloaded.getStudyComparisons().get(today.minusDays(1).toString()));
        assertEquals(2, reloaded.getReadingLogs().size());
        assertEquals(3, reloaded.getReadingLogs().get(0).pagesRead);
        assertEquals("Philosophy", reloaded.getReadingLogs().get(1).topic);
        assertEquals("", reloaded.getReadingLogs().get(1).topicId);
        assertEquals("distraction", reloaded.getReview(monday).blocker);
        assertTrue(reloaded.getTopics().get(0).items.get(0).done);

        TrackerMetrics.Week week = TrackerMetrics.week(
                reloaded, today.with(DayOfWeek.MONDAY));
        assertEquals(1, week.allHabitsDays);
        assertEquals(1, week.longestStreak);
        assertEquals(1.0, week.targetSuccessRate, 0.0);
        assertEquals(130 * 60, week.sessionSeconds);
        TrackerMetrics.CurriculumProgress progress = TrackerMetrics.curriculum(reloaded);
        assertEquals(1, progress.completedItems);
        assertEquals(curriculumItemCount(), progress.totalItems);

        reloaded.updateReadingLogForTarget(reloaded.getReadingLogs().get(1).id,
                today.minusDays(1).toString(), "Computer Science", 60, 0, "");
        TrackerStore targetReloaded = new TrackerStore(directory);
        assertEquals(today.minusDays(1).toString(), targetReloaded.getReadingLogs().get(1).date);
        assertEquals("Computer Science", targetReloaded.getReadingLogs().get(1).topic);
    }

    @Test public void invalidPlansAndFutureCompletionAreRejected() throws IOException {
        TrackerStore store = new TrackerStore(directory);
        try {
            store.addPlan(LocalDate.now().toString(), "14:00", "13:00", "Invalid plan");
            fail("Expected an invalid plan time range to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("later"));
        }
        try {
            store.addPlan(LocalDate.now().toString(), "", "", "Invalid repeat", 128);
            fail("Expected an invalid weekday mask to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("weekdays"));
        }
        try {
            store.setStudyComparison(LocalDate.now().plusDays(1).toString(),
                    TrackerStore.STUDY_MORE);
            fail("Expected future study comparisons to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("today or an earlier date"));
        }

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        store.addPlan(tomorrow.toString(), "", "", "Future plan");
        try {
            store.setPlanDone(store.getPlans().get(0).id, true);
            fail("Expected a future plan to remain incomplete");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("future"));
        }
        assertFalse(store.getPlans().get(0).done);
    }

    @Test public void appendingCurriculumPreservesLegacyProgressAndCustomTopics()
            throws IOException {
        String legacyXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<tracker version=\"1\"><topics curriculum_version=\"1\">"
                + "<topic id=\"legacy-networking\" name=\"Networking\" guidance=\"\">"
                + "<item id=\"legacy-networking-item\" text=\"checked step\" done=\"true\"/>"
                + "</topic>"
                + "<topic id=\"legacy-os\" name=\"Operating Systems\" guidance=\"\">"
                + "<item id=\"legacy-os-item\" text=\"old step\" done=\"false\"/>"
                + "</topic>"
                + "<topic id=\"custom-topic\" name=\"My topic\" guidance=\"custom\">"
                + "<item id=\"custom-item\" text=\"keep me\" done=\"true\"/>"
                + "</topic>"
                + "</topics></tracker>";
        Files.write(new File(directory, "tracker.xml").toPath(),
                legacyXml.getBytes(StandardCharsets.UTF_8));

        TrackerStore store = new TrackerStore(directory);
        assertTrue(store.isCurriculumMigrationPending());
        store.migrateCurriculum(true);

        TrackerStore reloaded = new TrackerStore(directory);
        assertFalse(reloaded.isCurriculumMigrationPending());
        assertEquals(Curriculum.all().size() + 1, reloaded.getTopics().size());
        assertTrue(hasTopic(reloaded, "legacy-networking", "Networking"));
        assertTrue(hasTopic(reloaded, "legacy-os", "OS (Windows-focused)"));
        assertTrue(hasTopic(reloaded, "custom-topic", "My topic"));
        assertTrue(hasTopicItem(reloaded, "legacy-networking",
                "Completed previously: Networking — checked step", true));
        assertTrue(hasTopicItem(reloaded, "legacy-os",
                "Completed previously: Operating Systems — old step", true));
        assertTrue(hasTopicItem(reloaded, "legacy-networking",
                "Subnetting & CIDR", false));
        assertTrue(hasTopic(reloaded, null, "Choose a Domain"));
    }

    @Test public void currentCurriculumUpgradeBuildsPathAndKeepsCompletedSteps()
            throws IOException {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<tracker version=\"1\"><topics curriculum_version=\"4\">"
                + "<topic id=\"old-it\" name=\"Computer &amp; IT Fundamentals\" guidance=\"\">"
                + "<item id=\"done-it\" "
                + "text=\"Computer hardware: CPU, memory, storage, and peripherals\" "
                + "done=\"true\"/>"
                + "</topic>"
                + "<topic id=\"old-os\" name=\"Operating Systems &amp; Command Line\" "
                + "guidance=\"\">"
                + "<item id=\"done-powershell\" text=\"PowerShell objects, properties, "
                + "and the pipeline\" done=\"true\"/>"
                + "</topic>"
                + "<topic id=\"custom-topic\" name=\"My custom security topic\" "
                + "guidance=\"Keep this custom guidance.\"/>"
                + "</topics><sessions>"
                + "<session id=\"old-session\" date=\"2026-01-01\" start=\"09:00\" "
                + "end=\"09:30\" duration_seconds=\"1800\" topic_id=\"old-os\" "
                + "topic=\"Operating Systems &amp; Command Line\" interrupted=\"false\"/>"
                + "</sessions></tracker>";
        Files.write(new File(directory, "tracker.xml").toPath(),
                xml.getBytes(StandardCharsets.UTF_8));

        TrackerStore upgraded = new TrackerStore(directory);
        assertFalse(upgraded.isCurriculumMigrationPending());
        assertEquals(Curriculum.all().size() + 1, upgraded.getTopics().size());
        assertTrue(hasTopic(upgraded, "old-it", "Linux"));
        assertTrue(hasTopicItem(upgraded, "old-it",
                "Completed previously: Computer & IT Fundamentals — Computer hardware: CPU, "
                        + "memory, storage, and peripherals", true));
        assertTrue(hasTopic(upgraded, "old-os", "OS (Windows-focused)"));
        assertTrue(hasTopicItem(upgraded, "old-os",
                "Completed previously: Operating Systems & Command Line — PowerShell objects, "
                        + "properties, and the pipeline",
                true));
        assertTrue(hasTopic(upgraded, null, "My custom security topic"));
        assertEquals("old-os", upgraded.getSessions().get(0).topicId);
        assertEquals("Operating Systems & Command Line",
                upgraded.getSessions().get(0).topic);
    }

    @Test public void independentStopwatchesPersistPauseResumeAndLaps() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "multi_clocks", Context.MODE_PRIVATE);
        Map<String, ?> original = new HashMap<>(prefs.getAll());
        MultiTimerStore.Clock first = null;
        MultiTimerStore.Clock second = null;
        String firstTopic = "test-topic-" + UUID.randomUUID();
        String secondTopic = "test-topic-" + UUID.randomUUID();
        String countdownTopic = "test-topic-" + UUID.randomUUID();
        try {
            long now = System.currentTimeMillis() - 60_000L;
            first = MultiTimerStore.create(context, "First", true, 0,
                    firstTopic, "Topic A", now);
            second = MultiTimerStore.create(context, "Second", true, 0,
                    secondTopic, "Topic B", now);
            assertTrue(first.isRunning());
            assertTrue(second.isRunning());

            MultiTimerStore.addLap(context, first.id, now + 15_000L);
            MultiTimerStore.Clock paused = MultiTimerStore.pause(
                    context, first.id, now + 20_000L);
            assertTrue(paused.paused);
            assertEquals(20_000L, paused.elapsedMillis(now + 50_000L));
            assertEquals(20L, MultiTimerStore.topicStudySeconds(context, firstTopic));

            MultiTimerStore.resume(context, first.id, now + 25_000L);
            MultiTimerStore.Clock restored = MultiTimerStore.find(context, first.id);
            assertEquals(1, restored.laps.size());
            assertEquals(15_000L, restored.laps.get(0).longValue());
            assertEquals(25_000L, restored.elapsedMillis(now + 30_000L));
            assertTrue(MultiTimerStore.find(context, second.id).isRunning());
            assertTrue(MultiTimerStore.topicStudySeconds(context, firstTopic) >= 25L);

            MultiTimerStore.remove(context, first.id);
            assertTrue(MultiTimerStore.topicStudySeconds(context, firstTopic) >= 25L);

            MultiTimerStore.Clock countdown = MultiTimerStore.create(context, "Finished",
                    false, 1, countdownTopic, "Topic C", System.currentTimeMillis());
            MultiTimerStore.complete(context, countdown.id);
            assertEquals(60L, MultiTimerStore.topicStudySeconds(context, countdownTopic));
            MultiTimerStore.remove(context, countdown.id);
            assertEquals(60L, MultiTimerStore.topicStudySeconds(context, countdownTopic));
        } finally {
            if (first != null) MultiTimerStore.remove(context, first.id);
            if (second != null) MultiTimerStore.remove(context, second.id);
            android.content.SharedPreferences.Editor restore = prefs.edit();
            for (String key : prefs.getAll().keySet()) {
                if (key.startsWith("topic_credit_")) restore.remove(key);
            }
            for (Map.Entry<String, ?> entry : original.entrySet()) {
                if (entry.getKey().startsWith("topic_credit_")) {
                    restore.putLong(entry.getKey(), (Long) entry.getValue());
                }
            }
            if (original.containsKey("clocks")) {
                restore.putString("clocks", (String) original.get("clocks"));
            } else {
                restore.remove("clocks");
            }
            restore.apply();
        }
    }

    @Test public void focusPhaseTransitionPlaysTwoBeepTonesOnDevice() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountDownLatch completed = new CountDownLatch(1);
        AtomicInteger beepCount = new AtomicInteger(-1);
        TimerAlarmReceiver.playPhaseTransitionCue(context, count -> {
            beepCount.set(count);
            completed.countDown();
        });

        assertTrue("Transition cue did not finish in time",
                completed.await(3, TimeUnit.SECONDS));
        assertEquals(2, beepCount.get());
    }

    private static boolean hasTopic(TrackerStore store, String id, String name) {
        for (TrackerStore.Topic topic : store.getTopics()) {
            if ((id == null || id.equals(topic.id)) && name.equals(topic.name)) return true;
        }
        return false;
    }

    private static TrackerStore.Achievement findAchievement(
            TrackerStore store, String sourceKey) {
        for (TrackerStore.Achievement achievement : store.getAchievements()) {
            if (sourceKey.equals(achievement.sourceKey)) return achievement;
        }
        throw new AssertionError("Missing achievement " + sourceKey);
    }

    private static boolean hasAchievement(TrackerStore store, String sourceKey) {
        for (TrackerStore.Achievement achievement : store.getAchievements()) {
            if (sourceKey.equals(achievement.sourceKey)) return true;
        }
        return false;
    }

    private static boolean hasTopicItem(
            TrackerStore store, String topicId, String text, boolean done) {
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (!topicId.equals(topic.id)) continue;
            for (TrackerStore.TopicItem item : topic.items) {
                if (text.equals(item.text)) return item.done == done;
            }
        }
        return false;
    }

    private static int countTopicItem(
            TrackerStore store, String topicId, String text) {
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (!topicId.equals(topic.id)) continue;
            int count = 0;
            for (TrackerStore.TopicItem item : topic.items) {
                if (text.equals(item.text)) count++;
            }
            return count;
        }
        return 0;
    }

    private static TrackerStore.Topic findTopic(TrackerStore store, String name) {
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (name.equals(topic.name)) return topic;
        }
        throw new AssertionError("Missing topic " + name);
    }

    private static String findTopicItemId(TrackerStore.Topic topic, String text) {
        for (TrackerStore.TopicItem item : topic.items) {
            if (text.equals(item.text)) return item.id;
        }
        throw new AssertionError("Missing topic item " + text);
    }

    private static boolean hasCurriculumItem(String topicName, String itemText) {
        for (Curriculum.Definition definition : Curriculum.all()) {
            if (!topicName.equals(definition.name)) continue;
            return definition.items.contains(itemText);
        }
        return false;
    }

    private static int curriculumItemCount() {
        int count = 0;
        for (Curriculum.Definition definition : Curriculum.all()) {
            count += definition.items.size();
        }
        count += Curriculum.additions().size();
        return count;
    }
}
