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
import java.util.HashSet;
import java.util.Set;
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
        int stepCount = 0;
        for (Curriculum.Definition definition : Curriculum.all()) {
            assertTrue("Duplicate curriculum topic: " + definition.name,
                    names.add(definition.name));
            assertFalse(definition.name.trim().isEmpty());
            assertFalse(definition.guidance.trim().isEmpty());
            assertFalse(definition.items.isEmpty());
            Set<String> steps = new HashSet<>();
            for (String item : definition.items) {
                assertFalse(item.trim().isEmpty());
                assertTrue("Duplicate step in " + definition.name, steps.add(item));
                stepCount++;
            }
        }
        assertEquals(13, names.size());
        assertEquals(143, stepCount);
    }

    @Test public void curriculumTopicsUnlockFromCurrentChecklistProgress() throws IOException {
        TrackerStore store = new TrackerStore(directory);
        TrackerStore.Topic linux = store.getTopics().get(0);
        TrackerStore.Topic networking = store.getTopics().get(1);
        TrackerStore.Topic scripting = store.getTopics().get(2);

        assertTrue(TrackerMetrics.isTopicUnlocked(store, linux));
        assertFalse(TrackerMetrics.isTopicUnlocked(store, networking));
        assertFalse(TrackerMetrics.isTopicUnlocked(store, scripting));
        assertEquals(linux, TrackerMetrics.currentActiveTopic(store));

        for (TrackerStore.TopicItem item : linux.items) {
            store.setTopicItemDone(linux.id, item.id, true);
        }
        assertTrue(TrackerMetrics.isTopicUnlocked(store, networking));
        assertFalse(TrackerMetrics.isTopicUnlocked(store, scripting));
        assertEquals(networking, TrackerMetrics.currentActiveTopic(store));

        for (TrackerStore.TopicItem item : networking.items) {
            store.setTopicItemDone(networking.id, item.id, true);
        }
        assertTrue(TrackerMetrics.isTopicUnlocked(store, scripting));
        assertEquals(scripting, TrackerMetrics.currentActiveTopic(store));

        store.setTopicItemDone(linux.id, linux.items.get(0).id, false);
        assertFalse(TrackerMetrics.isTopicUnlocked(store, networking));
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
        assertEquals(143, progress.totalItems);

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
        assertEquals(14, reloaded.getTopics().size());
        assertTrue(hasTopic(reloaded, "legacy-networking", "Networking"));
        assertTrue(hasTopic(reloaded, "legacy-os", "Operating Systems"));
        assertTrue(hasTopic(reloaded, "custom-topic", "My topic"));
        assertTrue(reloaded.getTopics().get(0).items.get(0).done);
        assertTrue(reloaded.getTopics().get(2).items.get(0).done);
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
            if (id.equals(topic.id) && name.equals(topic.name)) return true;
        }
        return false;
    }
}
