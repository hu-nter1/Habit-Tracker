package com.personal.studytracker;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlSerializer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** XML schema: tracker sections; plans may store weekly weekdays and session items may store notes. */
final class TrackerStore {
    static final String STUDY_MORE = "more";
    static final String STUDY_SAME = "same";
    static final String STUDY_LESS = "less";
    static final String STUDY_NONE = "none";

    static final class Habit {
        final String id;
        String name;
        boolean core;
        boolean archived;
        int scheduleMask;
        Habit(String id, String name, boolean core) {
            this(id, name, core, false, 127);
        }
        Habit(String id, String name, boolean core, boolean archived, int scheduleMask) {
            this.id = id;
            this.name = name;
            this.core = core;
            this.archived = archived;
            this.scheduleMask = scheduleMask;
        }
    }

    static final class TargetEntry {
        String id;
        String date, habit, target, actual, hit, notes;
    }

    static final class PlanItem {
        final String id;
        String date;
        String time;
        String endTime;
        String text;
        boolean done;
        int repeatDaysMask;
        int priority;
        final Set<String> completedDates = new HashSet<>();

        PlanItem(String id, String date, String time, String endTime,
                 String text, boolean done) {
            this(id, date, time, endTime, text, done, 0);
        }

        PlanItem(String id, String date, String time, String endTime,
                 String text, boolean done, int repeatDaysMask) {
            this.id = id;
            this.date = date;
            this.time = time;
            this.endTime = endTime;
            this.text = text;
            this.done = done;
            this.repeatDaysMask = repeatDaysMask;
        }

        boolean occursOn(LocalDate day) {
            return !day.isBefore(LocalDate.parse(date))
                    && (repeatDaysMask == 0
                    ? day.toString().equals(date)
                    : (repeatDaysMask & (1 << (day.getDayOfWeek().getValue() - 1))) != 0);
        }

        boolean isDoneOn(LocalDate day) {
            return repeatDaysMask == 0 ? done : completedDates.contains(day.toString());
        }
    }

    static final class Session {
        String id;
        String date, start, end, topicId, topic, interrupted;
        String intention = "", recap = "", distractions = "";
        int durationSeconds;
    }

    static final class ReadingLog {
        String id;
        String date, topicId, topic, notes;
        int durationMinutes, pagesRead;
        long loggedAtMillis;
        boolean deleted;
    }

    static final class JobApplication {
        String id;
        String company, role, date, status, notes;
    }

    static final class Achievement {
        String id;
        String sourceKey, text, date;
        long completedAtMillis;
        boolean postedToLinkedIn;
    }

    static final class Review {
        String blocker = "", change = "", notes = "";
        String studyComparison = "";
    }

    static final class Topic {
        final String id;
        String name;
        String guidance;
        final List<TopicItem> items = new ArrayList<>();

        Topic(String id, String name, String guidance) {
            this.id = id;
            this.name = name;
            this.guidance = guidance;
        }
    }

    static final class TopicItem {
        final String id;
        String text;
        boolean done;
        boolean milestone;

        TopicItem(String id, String text, boolean done) {
            this(id, text, done, false);
        }

        TopicItem(String id, String text, boolean done, boolean milestone) {
            this.id = id;
            this.text = text;
            this.done = done;
            this.milestone = milestone;
        }
    }

    private final File file;
    private final List<Habit> habits = new ArrayList<>();
    private final Map<String, Map<String, Boolean>> checks = new LinkedHashMap<>();
    private final Map<String, Set<String>> habitScheduleOverrides = new LinkedHashMap<>();
    private final List<PlanItem> plans = new ArrayList<>();
    private final List<TargetEntry> targets = new ArrayList<>();
    private final List<Session> sessions = new ArrayList<>();
    private final List<ReadingLog> readingLogs = new ArrayList<>();
    private final List<JobApplication> jobApplications = new ArrayList<>();
    private final List<Achievement> achievements = new ArrayList<>();
    private final Map<String, Review> reviews = new LinkedHashMap<>();
    private final Map<String, String> studyComparisons = new LinkedHashMap<>();
    private final Map<String, String> studyComparisonReasons = new LinkedHashMap<>();
    private final Map<String, String> dailyEvents = new LinkedHashMap<>();
    private final List<Topic> topics = new ArrayList<>();
    private boolean topicsSectionFound;
    private int topicsCurriculumVersion;
    private int curriculumAdditionsVersion;
    private boolean curriculumMigrationPending;

    TrackerStore(File filesDir) throws IOException {
        file = new File(filesDir, "tracker.xml");
        if (file.exists()) {
            load();
            if (!topicsSectionFound) {
                seedTopics();
                save();
            } else {
                prepareCurriculumMigration();
            }
        } else {
            seedTopics();
            topicsCurriculumVersion = Curriculum.VERSION;
            save();
        }
        if (!curriculumMigrationPending && appendMissingCurriculumAdditions()) save();
        if (!curriculumMigrationPending && synchronizeTopicAchievements()) save();
        createAutomaticBackup(filesDir);
    }

    File getFile() { return file; }

    void createAutomaticBackup(File filesDir) throws IOException {
        File backupDir = new File(filesDir, "backups");
        if (!backupDir.exists() && !backupDir.mkdirs()) {
            throw new IOException("Could not create automatic backup folder.");
        }
        String name = "tracker-" + LocalDate.now() + ".xml";
        File backup = new File(backupDir, name);
        if (!backup.exists()) Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
        File[] backups = backupDir.listFiles((dir, child) -> child.startsWith("tracker-") && child.endsWith(".xml"));
        if (backups != null && backups.length > 30) {
            java.util.Arrays.sort(backups, (left, right) -> Long.compare(left.lastModified(), right.lastModified()));
            for (int i = 0; i < backups.length - 30; i++) backups[i].delete();
        }
    }

    void exportData(OutputStream output) throws IOException {
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
        } catch (IOException exception) {
            throw new IOException("Could not export tracker data.", exception);
        }
    }

    void importData(InputStream input) throws IOException {
        File temporary = new File(file.getParentFile(), "tracker-import.xml.tmp");
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.getFD().sync();
        } catch (IOException exception) {
            temporary.delete();
            throw new IOException("Could not read the backup file.", exception);
        }
        validateTrackerXml(temporary);
        try {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception exception) {
            if (!temporary.renameTo(file)) {
                temporary.delete();
                throw new IOException("Could not restore tracker data.", exception);
            }
        }
    }

    private void validateTrackerXml(File candidate) throws IOException {
        try (FileInputStream input = new FileInputStream(candidate)) {
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(input, "UTF-8");
            int event;
            boolean trackerRoot = false;
            while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && "tracker".equals(parser.getName())) trackerRoot = true;
            }
            if (!trackerRoot) throw new IOException("This is not a valid Sylvara backup.");
        } catch (Exception exception) {
            if (exception instanceof IOException) throw (IOException) exception;
            throw new IOException("Could not validate the backup file.", exception);
        }
    }
    List<Habit> getHabits() {
        List<Habit> active = new ArrayList<>();
        for (Habit habit : habits) if (!habit.archived) active.add(habit);
        return Collections.unmodifiableList(active);
    }

    List<Habit> getArchivedHabits() {
        List<Habit> archived = new ArrayList<>();
        for (Habit habit : habits) if (habit.archived) archived.add(habit);
        return Collections.unmodifiableList(archived);
    }
    Map<String, Map<String, Boolean>> getChecks() { return checks; }
    boolean hasHabitScheduleOverride(LocalDate day) {
        return habitScheduleOverrides.containsKey(day.toString());
    }

    boolean isHabitScheduledOn(Habit habit, LocalDate day) {
        Set<String> override = habitScheduleOverrides.get(day.toString());
        if (override != null) return override.contains(habit.id);
        int index = day.getDayOfWeek().getValue() - 1;
        return (habit.scheduleMask & (1 << index)) != 0;
    }

    List<Habit> getHabitsScheduledOn(LocalDate day) {
        List<Habit> scheduled = new ArrayList<>();
        for (Habit habit : getHabits()) {
            if (isHabitScheduledOn(habit, day)) scheduled.add(habit);
        }
        return Collections.unmodifiableList(scheduled);
    }

    Set<String> getHabitScheduleOverride(LocalDate day) {
        Set<String> override = habitScheduleOverrides.get(day.toString());
        return override == null ? Collections.emptySet()
                : Collections.unmodifiableSet(override);
    }

    void setHabitScheduleOverride(LocalDate day, Set<String> habitIds) throws IOException {
        if (day == null || habitIds == null) {
            throw new IOException("Choose a date and habits for the day.");
        }
        Set<String> available = new HashSet<>();
        for (Habit habit : getHabits()) available.add(habit.id);
        if (!available.containsAll(habitIds)) {
            throw new IOException("The day includes a habit that is no longer available.");
        }
        habitScheduleOverrides.put(day.toString(), new HashSet<>(habitIds));
        save();
    }

    void clearHabitScheduleOverride(LocalDate day) throws IOException {
        if (day != null && habitScheduleOverrides.remove(day.toString()) != null) save();
    }

    List<TargetEntry> getTargets() { return Collections.unmodifiableList(targets); }
    List<PlanItem> getPlans() { return Collections.unmodifiableList(plans); }
    List<Session> getSessions() { return Collections.unmodifiableList(sessions); }
    List<ReadingLog> getReadingLogs() {
        List<ReadingLog> active = new ArrayList<>();
        for (ReadingLog reading : readingLogs) {
            if (!reading.deleted) active.add(reading);
        }
        return Collections.unmodifiableList(active);
    }
    List<ReadingLog> getReadingTimeEntries() {
        return Collections.unmodifiableList(readingLogs);
    }
    List<JobApplication> getJobApplications() {
        return Collections.unmodifiableList(jobApplications);
    }
    List<Achievement> getAchievements() {
        return Collections.unmodifiableList(achievements);
    }
    List<Topic> getTopics() { return Collections.unmodifiableList(topics); }
    Map<String, String> getStudyComparisons() {
        return Collections.unmodifiableMap(studyComparisons);
    }

    Map<String, String> getStudyComparisonReasons() {
        return Collections.unmodifiableMap(studyComparisonReasons);
    }

    Map<String, String> getDailyEvents() {
        return Collections.unmodifiableMap(dailyEvents);
    }
    boolean isCurriculumMigrationPending() { return curriculumMigrationPending; }

    void migrateCurriculum(boolean append) throws IOException {
        if (!curriculumMigrationPending) return;
        reorganizeLearningPath(append);
        curriculumMigrationPending = false;
        topicsCurriculumVersion = Curriculum.VERSION;
        appendMissingCurriculumAdditions();
        synchronizeTopicAchievements();
        save();
    }

    private boolean appendMissingCurriculumAdditions() {
        if (curriculumAdditionsVersion >= Curriculum.ADDITIONS_VERSION) return false;
        movePowerShellStepsToOwnTopic();
        for (Curriculum.Addition addition : Curriculum.additions()) {
            Topic topic = findTopicByName(addition.topic);
            if (topic == null) continue;
            boolean alreadyPresent = false;
            for (TopicItem item : topic.items) {
                if (addition.text.equals(item.text)) {
                    alreadyPresent = true;
                    break;
                }
            }
            if (!alreadyPresent) {
                topic.items.add(new TopicItem(UUID.randomUUID().toString(),
                        addition.text, false));
            }
        }
        reorderCurriculumTopics();
        curriculumAdditionsVersion = Curriculum.ADDITIONS_VERSION;
        return true;
    }

    private void reorderCurriculumTopics() {
        List<Topic> ordered = new ArrayList<>();
        Set<Topic> included = new HashSet<>();
        for (Curriculum.Definition definition : Curriculum.all()) {
            Topic topic = findTopicByName(definition.name);
            if (topic != null && included.add(topic)) ordered.add(topic);
        }
        for (Topic topic : topics) {
            if (included.add(topic)) ordered.add(topic);
        }
        if (topics.equals(ordered)) return;
        topics.clear();
        topics.addAll(ordered);
    }

    private void movePowerShellStepsToOwnTopic() {
        Topic powerShell = findTopicByName("PowerShell");
        Curriculum.Definition powerShellDefinition = null;
        for (Curriculum.Definition candidate : Curriculum.all()) {
            if ("PowerShell".equals(candidate.name)) {
                powerShellDefinition = candidate;
                break;
            }
        }
        if (powerShell == null) {
            if (powerShellDefinition == null) return;
            powerShell = new Topic(UUID.randomUUID().toString(),
                    powerShellDefinition.name, powerShellDefinition.guidance);
            topics.add(powerShell);
        }

        Topic windows = findTopicByName("OS (Windows-focused)");
        List<TopicItem> movedItems = new ArrayList<>();
        if (windows != null) {
            for (TopicItem item : windows.items) {
                if (item.text.startsWith("PowerShell:")) movedItems.add(item);
            }
        }

        for (TopicItem moved : movedItems) {
            TopicItem existing = null;
            for (TopicItem item : powerShell.items) {
                if (moved.text.equals(item.text)) {
                    existing = item;
                    break;
                }
            }
            if (existing == null) {
                powerShell.items.add(moved);
            } else {
                existing.done |= moved.done;
                existing.milestone |= moved.milestone;
            }
            windows.items.remove(moved);
            for (Achievement achievement : achievements) {
                if (("milestone:" + windows.id + ":" + moved.id)
                        .equals(achievement.sourceKey)) {
                    achievement.sourceKey = "milestone:" + powerShell.id + ":"
                            + (existing == null ? moved.id : existing.id);
                }
            }
        }
        if (powerShellDefinition != null) {
            for (String itemText : powerShellDefinition.items) {
                boolean present = false;
                for (TopicItem item : powerShell.items) {
                    if (itemText.equals(item.text)) {
                        present = true;
                        break;
                    }
                }
                if (!present) {
                    powerShell.items.add(new TopicItem(UUID.randomUUID().toString(),
                            itemText, false));
                }
            }
        }
        if (windows != null) updateTopicCompletionAchievement(windows);
        updateTopicCompletionAchievement(powerShell);
    }

    Review getReview(String weekStart) {
        Review review = reviews.get(weekStart);
        return review == null ? new Review() : review;
    }

    void setWeeklyStudyComparison(String weekStart, String comparison) throws IOException {
        LocalDate week;
        try {
            week = LocalDate.parse(weekStart);
        } catch (DateTimeParseException exception) {
            throw new IOException("Choose a valid week for the study comparison.", exception);
        }
        if (week.getDayOfWeek().getValue() != 1 || week.isAfter(LocalDate.now())) {
            throw new IOException("Choose a current or previous week for the comparison.");
        }
        if (comparison == null || (!STUDY_MORE.equals(comparison)
                && !STUDY_SAME.equals(comparison) && !STUDY_LESS.equals(comparison)
                && !STUDY_NONE.equals(comparison))) {
            throw new IOException("Choose More, About the same, Less, or No study.");
        }
        Review review = reviews.computeIfAbsent(weekStart, key -> new Review());
        review.studyComparison = comparison;
        save();
    }

    void setStudyComparison(String day, String comparison) throws IOException {
        setStudyComparison(day, comparison,
                studyComparisonReasons.getOrDefault(day, ""));
    }

    void setStudyComparison(String day, String comparison, String reason) throws IOException {
        LocalDate date;
        try {
            date = LocalDate.parse(day);
        } catch (DateTimeParseException exception) {
            throw new IOException("Choose a valid date for the study comparison.", exception);
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IOException("You can record a comparison for today or an earlier date.");
        }
        if (comparison == null || comparison.isEmpty()) {
            studyComparisons.remove(day);
            studyComparisonReasons.remove(day);
        } else if (STUDY_MORE.equals(comparison) || STUDY_SAME.equals(comparison)
                || STUDY_LESS.equals(comparison) || STUDY_NONE.equals(comparison)) {
            studyComparisons.put(day, comparison);
            if (reason == null || reason.trim().isEmpty()) {
                studyComparisonReasons.remove(day);
            } else {
                studyComparisonReasons.put(day, reason.trim());
            }
        } else {
            throw new IOException("Choose More, About the same, Less, or No study.");
        }
        save();
    }

    void saveDailyLog(String day, String comparison, String reason, String events)
            throws IOException {
        LocalDate date;
        try {
            date = LocalDate.parse(day);
        } catch (DateTimeParseException | NullPointerException exception) {
            throw new IOException("Choose a valid date for the daily log.", exception);
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IOException("You can log today or an earlier day.");
        }
        if (comparison == null || comparison.isEmpty()) {
            studyComparisons.remove(day);
            studyComparisonReasons.remove(day);
        } else {
            if (!STUDY_MORE.equals(comparison) && !STUDY_SAME.equals(comparison)
                    && !STUDY_LESS.equals(comparison) && !STUDY_NONE.equals(comparison)) {
                throw new IOException("Choose a valid study comparison.");
            }
            studyComparisons.put(day, comparison);
            if (reason == null || reason.trim().isEmpty()) {
                studyComparisonReasons.remove(day);
            } else {
                studyComparisonReasons.put(day, reason.trim());
            }
        }
        String eventNote = events == null ? "" : events.trim();
        if (eventNote.isEmpty()) dailyEvents.remove(day);
        else dailyEvents.put(day, eventNote);
        save();
    }

    void addHabit(String name, boolean core) throws IOException {
        addHabit(name, core, 127);
    }

    void addHabit(String name, boolean core, int scheduleMask) throws IOException {
        if (scheduleMask < 1 || scheduleMask > 127) {
            throw new IOException("Choose at least one scheduled day.");
        }
        habits.add(new Habit(UUID.randomUUID().toString(), name.trim(), core,
                false, scheduleMask));
        save();
    }

    void updateHabit(String id, String name, boolean core) throws IOException {
        updateHabit(id, name, core, null, null);
    }

    void updateHabit(String id, String name, boolean core, Boolean archived,
                     Integer scheduleMask) throws IOException {
        Habit habit = findHabit(id);
        habit.name = name.trim();
        habit.core = core;
        if (archived != null) habit.archived = archived;
        if (scheduleMask != null) habit.scheduleMask = scheduleMask;
        save();
    }

    void deleteHabit(String id) throws IOException {
        Habit habit = findHabit(id);
        habits.remove(habit);
        for (Map<String, Boolean> day : checks.values()) day.remove(id);
        for (Set<String> override : habitScheduleOverrides.values()) override.remove(id);
        save();
    }

    void restoreHabit(Habit habit) throws IOException {
        if (habit == null || findHabitOptional(habit.id) != null) return;
        habits.add(habit);
        save();
    }

    private Habit findHabitOptional(String id) {
        for (Habit habit : habits) if (habit.id.equals(id)) return habit;
        return null;
    }

    void setCheck(String habitId, String day, boolean done) throws IOException {
        findHabit(habitId);
        checks.computeIfAbsent(day, key -> new LinkedHashMap<>()).put(habitId, done);
        save();
    }

    void addPlan(String day, String time, String endTime, String text) throws IOException {
        addPlan(day, time, endTime, text, 0);
    }

    void addPlan(String day, String time, String endTime, String text, int repeatDaysMask)
            throws IOException {
        addPlan(day, time, endTime, text, repeatDaysMask, 1);
    }

    void addPlan(String day, String time, String endTime, String text, int repeatDaysMask,
                 int priority) throws IOException {
        requireText(text, "Plan");
        requirePlanDay(day);
        validateRepeatDays(repeatDaysMask);
        String[] times = validatePlanTimes(time, endTime);
        PlanItem plan = new PlanItem(UUID.randomUUID().toString(), day, times[0], times[1],
                text.trim(), false, repeatDaysMask);
        plan.priority = priority < 0 || priority > 2 ? 1 : priority;
        plans.add(plan);
        save();
    }

    void updatePlan(String id, String time, String endTime, String text) throws IOException {
        updatePlan(id, time, endTime, text, 0);
    }

    void updatePlan(String id, String time, String endTime, String text, int repeatDaysMask)
            throws IOException {
        updatePlan(id, findPlan(id).date, time, endTime, text, repeatDaysMask);
    }

    void updatePlan(String id, String day, String time, String endTime, String text,
                    int repeatDaysMask) throws IOException {
        updatePlan(id, day, time, endTime, text, repeatDaysMask, 1);
    }

    void updatePlan(String id, String day, String time, String endTime, String text,
                    int repeatDaysMask, int priority) throws IOException {
        requireText(text, "Plan");
        PlanItem plan = findPlan(id);
        if (repeatDaysMask == 0) requirePlanDay(day);
        else {
            try {
                LocalDate.parse(day);
            } catch (DateTimeParseException exception) {
                throw new IOException("Choose a valid date for the recurring plan.", exception);
            }
        }
        validateRepeatDays(repeatDaysMask);
        String[] times = validatePlanTimes(time, endTime);
        plan.date = day;
        plan.time = times[0];
        plan.endTime = times[1];
        plan.text = text.trim();
        plan.repeatDaysMask = repeatDaysMask;
        plan.priority = priority < 0 || priority > 2 ? 1 : priority;
        if (repeatDaysMask == 0) plan.completedDates.clear();
        save();
    }

    void setPlanDone(String id, boolean done) throws IOException {
        PlanItem plan = findPlan(id);
        if (plan.repeatDaysMask != 0) {
            setPlanDone(id, LocalDate.now(), done);
            return;
        }
        LocalDate day = requirePlanDay(plan.date);
        if (done && day.isAfter(LocalDate.now())) {
            throw new IOException("A future plan cannot be marked complete yet.");
        }
        plan.done = done;
        save();
    }

    void setPlanDone(String id, LocalDate day, boolean done) throws IOException {
        PlanItem plan = findPlan(id);
        if (!plan.occursOn(day)) throw new IOException("That plan is not scheduled for this day.");
        if (day.isAfter(LocalDate.now())) {
            throw new IOException("A future plan cannot be marked complete yet.");
        }
        if (plan.repeatDaysMask == 0) {
            plan.done = done;
        } else if (done) {
            plan.completedDates.add(day.toString());
        } else {
            plan.completedDates.remove(day.toString());
        }
        save();
    }

    void deletePlan(String id) throws IOException {
        plans.remove(findPlan(id));
        save();
    }

    void restorePlan(PlanItem plan) throws IOException {
        if (plan == null) return;
        PlanItem restored = new PlanItem(plan.id, plan.date, plan.time, plan.endTime,
                plan.text, plan.done, plan.repeatDaysMask);
        restored.priority = plan.priority;
        restored.completedDates.clear();
        restored.completedDates.addAll(plan.completedDates);
        plans.add(restored);
        save();
    }

    void addTarget(String day, String name, double target, double actual, String notes)
            throws IOException {
        TargetEntry entry = new TargetEntry();
        entry.id = UUID.randomUUID().toString();
        entry.date = day;
        entry.habit = name.trim();
        entry.target = number(target);
        entry.actual = number(actual);
        entry.hit = Boolean.toString(actual >= target);
        entry.notes = notes.trim();
        targets.add(entry);
        save();
    }

    String addSession(String day, String start, String end, int seconds,
                      String topic, boolean interrupted) throws IOException {
        return addSession(day, start, end, seconds, "", topic, interrupted);
    }

    String addSession(String day, String start, String end, int seconds,
                      String topicId, String topic, boolean interrupted) throws IOException {
        return addSession(day, start, end, seconds, topicId, topic, interrupted, "", "", "");
    }

    String addSession(String day, String start, String end, int seconds,
                      String topicId, String topic, boolean interrupted,
                      String intention, String recap, String distractions) throws IOException {
        LocalDate date;
        try {
            date = LocalDate.parse(day);
        } catch (DateTimeParseException | NullPointerException exception) {
            throw new IOException("Choose a valid session date.", exception);
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IOException("Sessions can only be logged for today or an earlier date.");
        }
        try {
            LocalTime.parse(start);
            LocalTime.parse(end);
        } catch (DateTimeParseException | NullPointerException exception) {
            throw new IOException("Enter valid session start and end times.", exception);
        }
        if (seconds < 1 || seconds > 24 * 60 * 60) {
            throw new IOException("Session duration must be between 1 second and 24 hours.");
        }
        if (topic == null || topic.trim().isEmpty()) {
            throw new IOException("Choose a study topic for the session.");
        }
        if (topicId != null && !topicId.isEmpty()) findTopic(topicId);
        Session session = new Session();
        session.id = UUID.randomUUID().toString();
        session.date = day;
        session.start = start;
        session.end = end;
        session.durationSeconds = seconds;
        session.topicId = topicId == null ? "" : topicId;
        session.topic = topic.trim();
        session.interrupted = Boolean.toString(interrupted);
        session.intention = intention == null ? "" : intention.trim();
        session.recap = recap == null ? "" : recap.trim();
        session.distractions = distractions == null ? "" : distractions.trim();
        sessions.add(session);
        save();
        return session.id;
    }

    void updateSessionRecap(String id, String recap) throws IOException {
        findSession(id).recap = recap == null ? "" : recap.trim();
        save();
    }

    void updateSession(String id, String day, String start, String end,
                       String topicId, boolean interrupted) throws IOException {
        LocalDate date;
        try {
            date = LocalDate.parse(day);
        } catch (DateTimeParseException exception) {
            throw new IOException("Choose a valid session date.", exception);
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IOException("Sessions can only be logged for today or an earlier date.");
        }
        LocalTime startTime;
        LocalTime endTime;
        try {
            startTime = LocalTime.parse(start);
            endTime = LocalTime.parse(end);
        } catch (DateTimeParseException exception) {
            throw new IOException("Enter valid session start and end times.", exception);
        }
        if (startTime.equals(endTime)) {
            throw new IOException("Session end time must differ from its start time.");
        }
        int seconds = endTime.toSecondOfDay() - startTime.toSecondOfDay();
        if (seconds < 0) seconds += 24 * 60 * 60;
        Topic topic = findTopic(topicId);
        Session session = findSession(id);
        session.date = date.toString();
        session.start = startTime.toString();
        session.end = endTime.toString();
        session.durationSeconds = seconds;
        session.topicId = topic.id;
        session.topic = topic.name;
        session.interrupted = Boolean.toString(interrupted);
        save();
    }

    void deleteSession(String id) throws IOException {
        sessions.remove(findSession(id));
        save();
    }

    void addReadingLog(String day, String topicId, int durationMinutes,
                       int pagesRead, String notes)
            throws IOException {
        Topic topic = topicId == null || topicId.isEmpty() ? null : findTopic(topicId);
        addReadingLogForTarget(day, topic == null ? "Reading" : topic.name,
                durationMinutes, pagesRead, notes);
    }

    void addReadingLogForTarget(String day, String target, int durationMinutes,
                                int pagesRead, String notes) throws IOException {
        LocalDate date;
        try {
            date = LocalDate.parse(day);
        } catch (DateTimeParseException exception) {
            throw new IOException("Choose a valid reading date.", exception);
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IOException("Reading can only be logged for today or an earlier date.");
        }
        if (durationMinutes < 1 || durationMinutes > 720) {
            throw new IOException("Reading time must be between 1 and 720 minutes.");
        }
        validatePagesRead(pagesRead);
        String targetName = target == null ? "" : target.trim();
        if (targetName.isEmpty()) throw new IOException("Enter a reading target.");
        Topic topic = findTopicByName(targetName);
        ReadingLog reading = new ReadingLog();
        reading.id = UUID.randomUUID().toString();
        reading.date = date.toString();
        reading.topicId = topic == null ? "" : topic.id;
        reading.topic = targetName;
        reading.durationMinutes = durationMinutes;
        reading.pagesRead = pagesRead;
        reading.notes = notes == null ? "" : notes.trim();
        reading.loggedAtMillis = System.currentTimeMillis();
        readingLogs.add(reading);
        save();
    }

    void updateReadingLog(String id, String day, String topicId,
                          int durationMinutes, int pagesRead, String notes) throws IOException {
        Topic topic = findTopic(topicId);
        updateReadingLogForTarget(id, day, topic.name, durationMinutes, pagesRead, notes);
    }

    void updateReadingLogForTarget(String id, String day, String target,
                                   int durationMinutes, int pagesRead, String notes)
            throws IOException {
        LocalDate date;
        try {
            date = LocalDate.parse(day);
        } catch (DateTimeParseException exception) {
            throw new IOException("Choose a valid reading date.", exception);
        }
        if (date.isAfter(LocalDate.now())) {
            throw new IOException("Reading can only be logged for today or an earlier date.");
        }
        if (durationMinutes < 1 || durationMinutes > 720) {
            throw new IOException("Reading time must be between 1 and 720 minutes.");
        }
        validatePagesRead(pagesRead);
        String targetName = target == null ? "" : target.trim();
        if (targetName.isEmpty()) throw new IOException("Enter a reading target.");
        Topic topic = findTopicByName(targetName);
        ReadingLog reading = findReadingLog(id);
        reading.date = date.toString();
        reading.topicId = topic == null ? "" : topic.id;
        reading.topic = targetName;
        reading.durationMinutes = durationMinutes;
        reading.pagesRead = pagesRead;
        reading.notes = notes == null ? "" : notes.trim();
        save();
    }

    private Topic findTopicByName(String name) {
        for (Topic topic : topics) {
            if (topic.name.equalsIgnoreCase(name)) return topic;
        }
        return null;
    }

    private static void validatePagesRead(int pagesRead) throws IOException {
        if (pagesRead < 0 || pagesRead > 10000) {
            throw new IOException("Pages read must be between 0 and 10,000.");
        }
    }

    void deleteReadingLog(String id) throws IOException {
        findReadingLog(id).deleted = true;
        save();
    }

    void saveReview(String weekStart, String blocker, String change, String notes)
            throws IOException {
        Review review = reviews.get(weekStart);
        if (review == null) review = new Review();
        review.blocker = blocker;
        review.change = change;
        review.notes = notes;
        reviews.put(weekStart, review);
        save();
    }

    void addJobApplication(String company, String role, String date,
                           String status, String notes) throws IOException {
        validateJobApplication(company, role, date, status);
        JobApplication application = new JobApplication();
        application.id = UUID.randomUUID().toString();
        application.company = company.trim();
        application.role = role.trim();
        application.date = date;
        application.status = status;
        application.notes = notes == null ? "" : notes.trim();
        jobApplications.add(application);
        save();
    }

    void updateJobApplication(String id, String company, String role, String date,
                              String status, String notes) throws IOException {
        validateJobApplication(company, role, date, status);
        JobApplication application = findJobApplication(id);
        application.company = company.trim();
        application.role = role.trim();
        application.date = date;
        application.status = status;
        application.notes = notes == null ? "" : notes.trim();
        save();
    }

    void deleteJobApplication(String id) throws IOException {
        jobApplications.remove(findJobApplication(id));
        save();
    }

    void setAchievementPosted(String id, boolean posted) throws IOException {
        findAchievement(id).postedToLinkedIn = posted;
        save();
    }

    void addTopic(String name, String guidance) throws IOException {
        requireText(name, "Topic name");
        topics.add(new Topic(UUID.randomUUID().toString(), name.trim(), guidance.trim()));
        save();
    }

    void updateTopic(String id, String name, String guidance) throws IOException {
        requireText(name, "Topic name");
        Topic topic = findTopic(id);
        topic.name = name.trim();
        topic.guidance = guidance.trim();
        save();
    }

    void deleteTopic(String id) throws IOException {
        topics.remove(findTopic(id));
        save();
    }

    void addTopicItem(String topicId, String text) throws IOException {
        addTopicItem(topicId, text, false);
    }

    void addTopicItem(String topicId, String text, boolean milestone) throws IOException {
        requireText(text, "Step");
        Topic topic = findTopic(topicId);
        topic.items.add(new TopicItem(
                UUID.randomUUID().toString(), text.trim(), false, milestone));
        updateTopicCompletionAchievement(topic);
        save();
    }

    void updateTopicItem(String topicId, String itemId, String text) throws IOException {
        requireText(text, "Step");
        Topic topic = findTopic(topicId);
        TopicItem item = findTopicItem(topicId, itemId);
        removeAchievement("milestone:" + topic.id + ":" + item.id);
        item.text = text.trim();
        if (item.done && item.milestone) {
            recordAchievement("milestone:" + topic.id + ":" + item.id,
                    "Milestone: " + item.text);
        }
        save();
    }

    void setTopicItemDone(String topicId, String itemId, boolean done) throws IOException {
        Topic topic = findTopic(topicId);
        TopicItem item = findTopicItem(topicId, itemId);
        item.done = done;
        String milestoneKey = "milestone:" + topic.id + ":" + item.id;
        if (done && item.milestone) {
            recordAchievement(milestoneKey, "Milestone: " + item.text);
        } else {
            removeAchievement(milestoneKey);
        }
        updateTopicCompletionAchievement(topic);
        save();
    }

    void setTopicItemMilestone(String topicId, String itemId, boolean milestone)
            throws IOException {
        Topic topic = findTopic(topicId);
        TopicItem item = findTopicItem(topicId, itemId);
        item.milestone = milestone;
        if (milestone && item.done) {
            recordAchievement("milestone:" + topic.id + ":" + item.id,
                    "Milestone: " + item.text);
        } else {
            removeAchievement("milestone:" + topic.id + ":" + item.id);
        }
        save();
    }

    void deleteTopicItem(String topicId, String itemId) throws IOException {
        Topic topic = findTopic(topicId);
        TopicItem item = findTopicItem(topicId, itemId);
        topic.items.remove(item);
        removeAchievement("milestone:" + topic.id + ":" + item.id);
        updateTopicCompletionAchievement(topic);
        save();
    }

    private Habit findHabit(String id) throws IOException {
        for (Habit habit : habits) if (habit.id.equals(id)) return habit;
        throw new IOException("That habit no longer exists.");
    }

    private PlanItem findPlan(String id) throws IOException {
        for (PlanItem plan : plans) if (plan.id.equals(id)) return plan;
        throw new IOException("That plan no longer exists.");
    }

    private Topic findTopic(String id) throws IOException {
        for (Topic topic : topics) if (topic.id.equals(id)) return topic;
        throw new IOException("That topic no longer exists.");
    }

    private JobApplication findJobApplication(String id) throws IOException {
        for (JobApplication application : jobApplications) {
            if (application.id.equals(id)) return application;
        }
        throw new IOException("That job application no longer exists.");
    }

    private Achievement findAchievement(String id) throws IOException {
        for (Achievement achievement : achievements) {
            if (achievement.id.equals(id)) return achievement;
        }
        throw new IOException("That achievement no longer exists.");
    }

    private static void validateJobApplication(String company, String role, String date,
                                               String status) throws IOException {
        requireText(company, "Company name");
        requireText(role, "Role title");
        LocalDate appliedDate;
        try {
            appliedDate = LocalDate.parse(date);
        } catch (DateTimeParseException | NullPointerException exception) {
            throw new IOException("Choose a valid application date.", exception);
        }
        if (appliedDate.isAfter(LocalDate.now())) {
            throw new IOException("Application date cannot be in the future.");
        }
        if (!"Applied".equals(status) && !"Interview".equals(status)
                && !"Rejected".equals(status) && !"Offer".equals(status)
                && !"No response".equals(status)) {
            throw new IOException("Choose a valid job application status.");
        }
    }

    private void recordAchievement(String sourceKey, String text) {
        long now = System.currentTimeMillis();
        for (Achievement achievement : achievements) {
            if (!sourceKey.equals(achievement.sourceKey)) continue;
            achievement.text = text;
            achievement.completedAtMillis = now;
            achievement.date = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
                    .toLocalDate().toString();
            return;
        }
        Achievement achievement = new Achievement();
        achievement.id = UUID.randomUUID().toString();
        achievement.sourceKey = sourceKey;
        achievement.text = text;
        achievement.completedAtMillis = now;
        achievement.date = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
                .toLocalDate().toString();
        achievements.add(achievement);
    }

    private void updateTopicCompletionAchievement(Topic topic) {
        boolean complete = !topic.items.isEmpty();
        for (TopicItem item : topic.items) {
            if (!item.done) {
                complete = false;
                break;
            }
        }
        String sourceKey = "topic:" + topic.id;
        if (complete) recordAchievement(sourceKey, "Completed topic: " + topic.name);
        else removeAchievement(sourceKey);
    }

    private boolean synchronizeTopicAchievements() {
        boolean changed = false;
        for (Topic topic : topics) {
            String sourceKey = "topic:" + topic.id;
            boolean complete = !topic.items.isEmpty();
            for (TopicItem item : topic.items) {
                if (!item.done) {
                    complete = false;
                    break;
                }
            }
            Achievement existing = null;
            for (Achievement achievement : achievements) {
                if (sourceKey.equals(achievement.sourceKey)) {
                    existing = achievement;
                    break;
                }
            }
            if (complete && existing == null) {
                recordAchievement(sourceKey, "Completed topic: " + topic.name);
                changed = true;
            } else if (!complete && existing != null) {
                removeAchievement(sourceKey);
                changed = true;
            } else if (complete && existing != null
                    && !existing.text.equals("Completed topic: " + topic.name)) {
                existing.text = "Completed topic: " + topic.name;
                changed = true;
            }
        }
        return changed;
    }

    private void removeAchievement(String sourceKey) {
        achievements.removeIf(achievement -> sourceKey.equals(achievement.sourceKey));
    }

    private TopicItem findTopicItem(String topicId, String itemId) throws IOException {
        for (TopicItem item : findTopic(topicId).items) {
            if (item.id.equals(itemId)) return item;
        }
        throw new IOException("That curriculum item no longer exists.");
    }

    private Session findSession(String id) throws IOException {
        for (Session session : sessions) if (session.id.equals(id)) return session;
        throw new IOException("That study session no longer exists.");
    }

    private ReadingLog findReadingLog(String id) throws IOException {
        for (ReadingLog reading : readingLogs) {
            if (reading.id.equals(id) && !reading.deleted) return reading;
        }
        throw new IOException("That reading log no longer exists.");
    }

    private static void requireText(String value, String label) throws IOException {
        if (value == null || value.trim().isEmpty()) {
            throw new IOException(label + " is required.");
        }
    }

    private static void validateRepeatDays(int repeatDaysMask) throws IOException {
        if (repeatDaysMask < 0 || repeatDaysMask > 127) {
            throw new IOException("Choose valid weekdays for a recurring plan.");
        }
    }

    private static String[] validatePlanTimes(String start, String end) throws IOException {
        String startValue = start == null ? "" : start.trim();
        String endValue = end == null ? "" : end.trim();
        if (startValue.isEmpty() != endValue.isEmpty()) {
            throw new IOException("Enter both a start and end time, or leave both blank.");
        }
        if (startValue.isEmpty()) return new String[]{"", ""};
        try {
            LocalTime startTime = LocalTime.parse(startValue);
            LocalTime endTime = LocalTime.parse(endValue);
            if (!endTime.isAfter(startTime)) {
                throw new IOException("End time must be later than start time.");
            }
            return new String[]{startTime.toString(), endTime.toString()};
        } catch (DateTimeParseException exception) {
            throw new IOException("Enter valid plan times.", exception);
        }
    }

    private static LocalDate requirePlanDay(String value) throws IOException {
        final LocalDate day;
        try {
            day = LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new IOException("Choose a valid date for the plan.", exception);
        }
        if (day.isBefore(LocalDate.now())) {
            throw new IOException("Plans can only be saved for today or a future day.");
        }
        return day;
    }

    private void seedTopics() {
        topicsCurriculumVersion = Curriculum.VERSION;
        addCurriculumTopics(new ArrayList<>(topics), null);
    }

    private void prepareCurriculumMigration() throws IOException {
        if (topicsCurriculumVersion >= Curriculum.VERSION) return;
        if (topicsCurriculumVersion >= 2) {
            reorganizeLearningPath(true);
            topicsCurriculumVersion = Curriculum.VERSION;
            save();
            return;
        }
        if (!hasLegacyStarterTopics()) {
            topicsCurriculumVersion = Curriculum.VERSION;
            save();
            return;
        }
        for (Topic topic : topics) {
            for (TopicItem item : topic.items) {
                if (item.done) {
                    curriculumMigrationPending = true;
                    return;
                }
            }
        }
        reorganizeLearningPath(true);
        topicsCurriculumVersion = Curriculum.VERSION;
        save();
    }

    private void reorganizeLearningPath(boolean preserveProgress) {
        List<Topic> previousTopics = new ArrayList<>(topics);
        Map<String, Topic> rebuiltTopics = new LinkedHashMap<>();
        Map<String, String> migratedTopicIds = new HashMap<>();
        Set<String> curriculumNames = new HashSet<>();
        for (Curriculum.Definition definition : Curriculum.all()) {
            curriculumNames.add(definition.name);
            Topic source = null;
            for (Topic candidate : previousTopics) {
                if (definition.name.equals(
                        Curriculum.targetNameForPreviousTopic(candidate.name))) {
                    source = candidate;
                    break;
                }
            }
            Topic target = new Topic(source == null ? UUID.randomUUID().toString() : source.id,
                    definition.name, definition.guidance);
            for (String itemText : definition.items) {
                target.items.add(new TopicItem(UUID.randomUUID().toString(), itemText, false));
            }
            rebuiltTopics.put(definition.name, target);
        }

        for (Curriculum.Definition definition : Curriculum.all()) {
            Topic target = rebuiltTopics.get(definition.name);
            for (Topic source : previousTopics) {
                if (!definition.name.equals(
                        Curriculum.targetNameForPreviousTopic(source.name))) continue;
                migratedTopicIds.put(source.id, target.id);
                if (!preserveProgress) continue;
                for (TopicItem oldItem : source.items) {
                    if (!oldItem.done) continue;
                    TopicItem matchingItem = null;
                    for (TopicItem item : target.items) {
                        if (item.text.equals(oldItem.text)) {
                            matchingItem = item;
                            break;
                        }
                    }
                    if (matchingItem != null) {
                        matchingItem.done = true;
                        matchingItem.milestone = oldItem.milestone;
                    } else {
                        String historicalText = "Completed previously: " + source.name
                                + " — " + oldItem.text;
                        boolean alreadyAdded = false;
                        for (TopicItem item : target.items) {
                            if (item.text.equals(historicalText)) {
                                alreadyAdded = true;
                                break;
                            }
                        }
                        if (!alreadyAdded) {
                            target.items.add(new TopicItem(oldItem.id, historicalText,
                                    true, oldItem.milestone));
                        }
                    }
                }
            }
        }

        List<Topic> rebuilt = new ArrayList<>(rebuiltTopics.values());
        for (Topic topic : previousTopics) {
            if (Curriculum.targetNameForPreviousTopic(topic.name) == null
                    && !curriculumNames.contains(topic.name)) {
                rebuilt.add(topic);
            }
        }
        topics.clear();
        topics.addAll(rebuilt);
        for (Session session : sessions) {
            String migratedId = migratedTopicIds.get(session.topicId);
            if (migratedId != null) session.topicId = migratedId;
        }
        for (ReadingLog reading : readingLogs) {
            String migratedId = migratedTopicIds.get(reading.topicId);
            if (migratedId != null) reading.topicId = migratedId;
        }
    }

    private boolean hasLegacyStarterTopics() {
        int legacyTopicCount = 0;
        for (Topic topic : topics) {
            if (isLegacyStarterName(topic.name)) legacyTopicCount++;
        }
        return legacyTopicCount >= 2;
    }

    private static boolean isLegacyStarterName(String name) {
        return "Networking".equals(name) || "Operating Systems".equals(name)
                || "Identity".equals(name) || "Applications".equals(name)
                || "Cloud Basics".equals(name) || "Scripting".equals(name)
                || "Explore Roles".equals(name) || "Build Evidence".equals(name)
                || "Apply for Jobs".equals(name);
    }

    private void addCurriculumTopics(
            List<Topic> previousTopics, List<Topic> topicsToPreserve) {
        for (Curriculum.Definition definition : Curriculum.all()) {
            Topic existing = findExistingTopic(previousTopics, definition.name);
            Topic topic = new Topic(existing == null ? UUID.randomUUID().toString() : existing.id,
                    definition.name, definition.guidance);
            for (String itemText : definition.items) {
                topic.items.add(new TopicItem(UUID.randomUUID().toString(), itemText, false));
            }
            topics.add(topic);
        }
        if (topicsToPreserve != null) topics.addAll(topicsToPreserve);
    }

    private static Topic findExistingTopic(List<Topic> previousTopics, String newName) {
        String oldName = newName;
        if ("OS (Windows-focused)".equals(newName)) oldName = "Operating Systems";
        else if ("Cloud".equals(newName)) oldName = "Cloud Basics";
        else if ("Choose a Domain".equals(newName)) oldName = "Explore Roles";
        else if ("Labs".equals(newName)) oldName = "Build Evidence";
        for (Topic topic : previousTopics) {
            if (oldName.equals(topic.name)) return topic;
        }
        return null;
    }

    private static String number(double value) {
        if (value == (long) value) return Long.toString((long) value);
        return Double.toString(value);
    }

    private void load() throws IOException {
        try (FileInputStream input = new FileInputStream(file)) {
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(input, "UTF-8");
            int event;
            String section = "";
            String day = "";
            String currentReviewWeek = "";
            while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    String tag = parser.getName();
                    if ("habits".equals(tag) || "habit_schedule_overrides".equals(tag)
                            || "daily_checks".equals(tag)
                            || "plans".equals(tag) || "target_entries".equals(tag) || "sessions".equals(tag)
                            || "reading_logs".equals(tag) || "reviews".equals(tag)
                            || "topics".equals(tag) || "study_comparisons".equals(tag)
                            || "job_applications".equals(tag) || "achievements".equals(tag)
                            || "daily_events".equals(tag)) {
                        section = tag;
                        if ("topics".equals(tag)) {
                            topicsSectionFound = true;
                            String version = attr(parser, "curriculum_version");
                            if (!version.isEmpty()) {
                                try {
                                    topicsCurriculumVersion = Integer.parseInt(version);
                                } catch (NumberFormatException exception) {
                                    throw new IOException(
                                            "Curriculum version in tracker XML is invalid.", exception);
                                }
                            }
                            String additionsVersion = attr(parser, "additions_version");
                            if (!additionsVersion.isEmpty()) {
                                try {
                                    curriculumAdditionsVersion =
                                            Integer.parseInt(additionsVersion);
                                } catch (NumberFormatException exception) {
                                    throw new IOException(
                                            "Curriculum additions version in tracker XML is invalid.",
                                            exception);
                                }
                            }
                        }
                    } else if ("day".equals(tag)) {
                        day = parser.getAttributeValue(null, "date");
                    } else if ("topic".equals(tag) && "topics".equals(section)) {
                        topics.add(new Topic(attr(parser, "id"), attr(parser, "name"),
                                attr(parser, "guidance")));
                    } else if ("item".equals(tag) && "topics".equals(section)) {
                        if (topics.isEmpty()) {
                            throw new IOException("Curriculum item has no topic in tracker XML.");
                        }
                        topics.get(topics.size() - 1).items.add(new TopicItem(
                                attr(parser, "id"), attr(parser, "text"),
                                Boolean.parseBoolean(attr(parser, "done")),
                                Boolean.parseBoolean(attr(parser, "milestone"))));
                    } else if ("application".equals(tag)
                            && "job_applications".equals(section)) {
                        JobApplication application = new JobApplication();
                        application.id = attr(parser, "id");
                        application.company = attr(parser, "company");
                        application.role = attr(parser, "role");
                        application.date = attr(parser, "date");
                        application.status = attr(parser, "status");
                        application.notes = attr(parser, "notes");
                        validateJobApplication(application.company, application.role,
                                application.date, application.status);
                        jobApplications.add(application);
                    } else if ("achievement".equals(tag) && "achievements".equals(section)) {
                        Achievement achievement = new Achievement();
                        achievement.id = attr(parser, "id");
                        achievement.sourceKey = attr(parser, "source_key");
                        achievement.text = attr(parser, "text");
                        achievement.date = attr(parser, "date");
                        String completedAt = attr(parser, "completed_at_millis");
                        achievement.completedAtMillis = completedAt.isEmpty() ? 0L
                                : parseNonNegativeLong(completedAt);
                        achievement.postedToLinkedIn = Boolean.parseBoolean(
                                attr(parser, "posted_to_linkedin"));
                        if (achievement.id.isEmpty() || achievement.sourceKey.isEmpty()
                                || achievement.text.isEmpty()) {
                            throw new IOException("Achievement in tracker XML is invalid.");
                        }
                        LocalDate.parse(achievement.date);
                        achievements.add(achievement);
                    } else if ("habit".equals(tag) && "habits".equals(section)) {
                        habits.add(new Habit(attr(parser, "id"), attr(parser, "name"),
                                Boolean.parseBoolean(attr(parser, "core")),
                                Boolean.parseBoolean(attr(parser, "archived")),
                                parseOptionalHabitSchedule(attr(parser, "schedule_days"))));
                    } else if ("override".equals(tag)
                            && "habit_schedule_overrides".equals(section)) {
                        String date = attr(parser, "date");
                        LocalDate.parse(date);
                        habitScheduleOverrides.computeIfAbsent(date, key -> new HashSet<>());
                    } else if ("scheduled_habit".equals(tag)
                            && "habit_schedule_overrides".equals(section)) {
                        String date = attr(parser, "date");
                        LocalDate.parse(date);
                        habitScheduleOverrides.computeIfAbsent(date, key -> new HashSet<>())
                                .add(attr(parser, "id"));
                    } else if ("check".equals(tag) && "daily_checks".equals(section)) {
                        String habitId = attr(parser, "habit_id");
                        checks.computeIfAbsent(day, key -> new LinkedHashMap<>())
                                .put(habitId, Boolean.parseBoolean(attr(parser, "done")));
                    } else if ("plan".equals(tag) && "plans".equals(section)) {
                        int repeatDaysMask = parseOptionalNonNegativeInt(
                                attr(parser, "repeat_days"));
                        validateRepeatDays(repeatDaysMask);
                        PlanItem plan = new PlanItem(attr(parser, "id"), attr(parser, "date"),
                                attr(parser, "time"), attr(parser, "end_time"), attr(parser, "text"),
                                Boolean.parseBoolean(attr(parser, "done")),
                                repeatDaysMask);
                        try {
                            plan.priority = Integer.parseInt(attr(parser, "priority"));
                        } catch (NumberFormatException exception) {
                            plan.priority = 1;
                        }
                        if (plan.priority < 0 || plan.priority > 2) plan.priority = 1;
                        String completedDates = attr(parser, "completed_dates");
                        if (!completedDates.isEmpty()) {
                            Collections.addAll(plan.completedDates, completedDates.split(","));
                        }
                        plans.add(plan);
                    } else if ("entry".equals(tag) && "target_entries".equals(section)) {
                        TargetEntry entry = new TargetEntry();
                        entry.id = attr(parser, "id");
                        entry.date = attr(parser, "date");
                        entry.habit = attr(parser, "habit");
                        entry.target = attr(parser, "target");
                        entry.actual = attr(parser, "actual");
                        entry.hit = attr(parser, "hit");
                        entry.notes = attr(parser, "notes");
                        targets.add(entry);
                    } else if ("session".equals(tag) && "sessions".equals(section)) {
                        Session session = new Session();
                        session.id = attr(parser, "id");
                        session.date = attr(parser, "date");
                        session.start = attr(parser, "start");
                        session.end = attr(parser, "end");
                        session.topicId = attr(parser, "topic_id");
                        session.topic = attr(parser, "topic");
                        session.interrupted = attr(parser, "interrupted");
                        session.intention = attr(parser, "intention");
                        session.recap = attr(parser, "recap");
                        session.distractions = attr(parser, "distractions");
                        session.durationSeconds = parseNonNegativeInt(
                                attr(parser, "duration_seconds"));
                        sessions.add(session);
                    } else if ("reading".equals(tag) && "reading_logs".equals(section)) {
                        ReadingLog reading = new ReadingLog();
                        reading.id = attr(parser, "id");
                        reading.date = attr(parser, "date");
                        reading.topicId = attr(parser, "topic_id");
                        reading.topic = attr(parser, "topic");
                        reading.durationMinutes = parseNonNegativeInt(
                                attr(parser, "duration_minutes"));
                        reading.pagesRead = parseOptionalNonNegativeInt(
                                attr(parser, "pages_read"));
                        reading.notes = attr(parser, "notes");
                        reading.loggedAtMillis = parseNonNegativeLong(
                                attr(parser, "logged_at_millis"));
                        reading.deleted = Boolean.parseBoolean(attr(parser, "deleted"));
                        readingLogs.add(reading);
                    } else if ("review".equals(tag) && "reviews".equals(section)) {
                        currentReviewWeek = attr(parser, "week_start");
                        Review review = new Review();
                        review.blocker = attr(parser, "blocker");
                        review.change = attr(parser, "change");
                        review.notes = attr(parser, "notes");
                        review.studyComparison = attr(parser, "study_comparison");
                        if (!review.studyComparison.isEmpty()
                                && !STUDY_MORE.equals(review.studyComparison)
                                && !STUDY_SAME.equals(review.studyComparison)
                                && !STUDY_LESS.equals(review.studyComparison)
                                && !STUDY_NONE.equals(review.studyComparison)) {
                            throw new IOException("Weekly study comparison in tracker XML is invalid.");
                        }
                        reviews.put(currentReviewWeek, review);
                    } else if ("comparison".equals(tag)
                            && "study_comparisons".equals(section)) {
                        String date = attr(parser, "date");
                        String value = attr(parser, "value");
                        if (!STUDY_MORE.equals(value) && !STUDY_SAME.equals(value)
                                && !STUDY_LESS.equals(value) && !STUDY_NONE.equals(value)) {
                            throw new IOException("Study comparison in tracker XML is invalid.");
                        }
                        studyComparisons.put(date, value);
                        String reason = attr(parser, "reason");
                        if (!reason.isEmpty()) studyComparisonReasons.put(date, reason);
                    } else if ("event".equals(tag) && "daily_events".equals(section)) {
                        String date = attr(parser, "date");
                        String note = attr(parser, "notes");
                        if (!note.isEmpty()) dailyEvents.put(date, note);
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    String tag = parser.getName();
                    if ("day".equals(tag)) day = "";
                    if ("review".equals(tag)) {
                        currentReviewWeek = "";
                    }
                    if ("habits".equals(tag) || "habit_schedule_overrides".equals(tag)
                            || "daily_checks".equals(tag)
                            || "plans".equals(tag) || "target_entries".equals(tag) || "sessions".equals(tag)
                            || "reading_logs".equals(tag) || "reviews".equals(tag)
                            || "topics".equals(tag) || "study_comparisons".equals(tag)
                            || "job_applications".equals(tag) || "achievements".equals(tag)
                            || "daily_events".equals(tag)) {
                        section = "";
                    }
                }
            }
        } catch (Exception exception) {
            throw new IOException("Could not read tracker XML: " + exception.getMessage(), exception);
        }
    }

    private void save() throws IOException {
        File temporary = new File(file.getParentFile(), "tracker.xml.tmp");
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            XmlSerializer xml = Xml.newSerializer();
            xml.setOutput(output, "UTF-8");
            xml.startDocument("UTF-8", true);
            xml.startTag(null, "tracker");
            xml.attribute(null, "version", "1");

            xml.startTag(null, "habits");
            for (Habit habit : habits) {
                xml.startTag(null, "habit");
                xml.attribute(null, "id", habit.id);
                xml.attribute(null, "name", habit.name);
                xml.attribute(null, "core", Boolean.toString(habit.core));
                xml.attribute(null, "archived", Boolean.toString(habit.archived));
                xml.attribute(null, "schedule_days", Integer.toString(habit.scheduleMask));
                xml.endTag(null, "habit");
            }
            xml.endTag(null, "habits");

            xml.startTag(null, "habit_schedule_overrides");
            List<String> overrideDates = new ArrayList<>(habitScheduleOverrides.keySet());
            Collections.sort(overrideDates);
            for (String date : overrideDates) {
                xml.startTag(null, "override");
                xml.attribute(null, "date", date);
                List<String> scheduledIds =
                        new ArrayList<>(habitScheduleOverrides.get(date));
                Collections.sort(scheduledIds);
                for (String habitId : scheduledIds) {
                    xml.startTag(null, "scheduled_habit");
                    xml.attribute(null, "date", date);
                    xml.attribute(null, "id", habitId);
                    xml.endTag(null, "scheduled_habit");
                }
                xml.endTag(null, "override");
            }
            xml.endTag(null, "habit_schedule_overrides");

            xml.startTag(null, "daily_checks");
            List<String> days = new ArrayList<>(checks.keySet());
            Collections.sort(days);
            Map<String, String> weeks = new HashMap<>();
            for (String day : days) {
                String monday = LocalDate.parse(day).with(
                        java.time.DayOfWeek.MONDAY).toString();
                if (!monday.equals(weeks.get("current"))) {
                    if (weeks.containsKey("current")) xml.endTag(null, "week");
                    xml.startTag(null, "week");
                    xml.attribute(null, "start", monday);
                    weeks.put("current", monday);
                }
                xml.startTag(null, "day");
                xml.attribute(null, "date", day);
                Map<String, Boolean> dayChecks = checks.get(day);
                for (String habitId : dayChecks.keySet()) {
                    xml.startTag(null, "check");
                    xml.attribute(null, "habit_id", habitId);
                    xml.attribute(null, "done", Boolean.toString(dayChecks.get(habitId)));
                    xml.endTag(null, "check");
                }
                xml.endTag(null, "day");
            }
            if (weeks.containsKey("current")) xml.endTag(null, "week");
            xml.endTag(null, "daily_checks");

            xml.startTag(null, "plans");
            for (PlanItem plan : plans) {
                xml.startTag(null, "plan");
                xml.attribute(null, "id", plan.id);
                xml.attribute(null, "date", plan.date);
                xml.attribute(null, "time", plan.time);
                xml.attribute(null, "end_time", plan.endTime);
                xml.attribute(null, "text", plan.text);
                xml.attribute(null, "done", Boolean.toString(plan.done));
                if (plan.repeatDaysMask != 0) {
                    xml.attribute(null, "repeat_days", Integer.toString(plan.repeatDaysMask));
                xml.attribute(null, "priority", Integer.toString(plan.priority));
                    if (!plan.completedDates.isEmpty()) {
                        List<String> completedDates = new ArrayList<>(plan.completedDates);
                        Collections.sort(completedDates);
                        xml.attribute(null, "completed_dates",
                                android.text.TextUtils.join(",", completedDates));
                    }
                }
                xml.endTag(null, "plan");
            }
            xml.endTag(null, "plans");

            xml.startTag(null, "target_entries");
            for (TargetEntry entry : targets) {
                xml.startTag(null, "entry");
                xml.attribute(null, "id", entry.id);
                xml.attribute(null, "date", entry.date);
                xml.attribute(null, "habit", entry.habit);
                xml.attribute(null, "target", entry.target);
                xml.attribute(null, "actual", entry.actual);
                xml.attribute(null, "hit", entry.hit);
                xml.attribute(null, "notes", entry.notes);
                xml.endTag(null, "entry");
            }
            xml.endTag(null, "target_entries");

            xml.startTag(null, "sessions");
            for (Session session : sessions) {
                xml.startTag(null, "session");
                xml.attribute(null, "id", session.id);
                xml.attribute(null, "date", session.date);
                xml.attribute(null, "start", session.start);
                xml.attribute(null, "end", session.end);
                xml.attribute(null, "duration_seconds",
                        Integer.toString(session.durationSeconds));
                xml.attribute(null, "topic_id", session.topicId);
                xml.attribute(null, "topic", session.topic);
                xml.attribute(null, "interrupted", session.interrupted);
                if (!session.intention.isEmpty()) xml.attribute(null, "intention", session.intention);
                if (!session.recap.isEmpty()) xml.attribute(null, "recap", session.recap);
                if (!session.distractions.isEmpty()) {
                    xml.attribute(null, "distractions", session.distractions);
                }
                xml.endTag(null, "session");
            }
            xml.endTag(null, "sessions");

            xml.startTag(null, "reading_logs");
            for (ReadingLog reading : readingLogs) {
                xml.startTag(null, "reading");
                xml.attribute(null, "id", reading.id);
                xml.attribute(null, "date", reading.date);
                xml.attribute(null, "topic_id", reading.topicId);
                xml.attribute(null, "topic", reading.topic);
                xml.attribute(null, "duration_minutes",
                        Integer.toString(reading.durationMinutes));
                xml.attribute(null, "pages_read", Integer.toString(reading.pagesRead));
                xml.attribute(null, "notes", reading.notes);
                xml.attribute(null, "logged_at_millis",
                        Long.toString(reading.loggedAtMillis));
                if (reading.deleted) xml.attribute(null, "deleted", "true");
                xml.endTag(null, "reading");
            }
            xml.endTag(null, "reading_logs");

            xml.startTag(null, "reviews");
            for (String weekStart : reviews.keySet()) {
                Review review = reviews.get(weekStart);
                xml.startTag(null, "review");
                xml.attribute(null, "week_start", weekStart);
                xml.attribute(null, "blocker", review.blocker);
                xml.attribute(null, "change", review.change);
                xml.attribute(null, "notes", review.notes);
                xml.attribute(null, "study_comparison", review.studyComparison);
                xml.endTag(null, "review");
            }
            xml.endTag(null, "reviews");

            xml.startTag(null, "study_comparisons");
            List<String> comparisonDates = new ArrayList<>(studyComparisons.keySet());
            Collections.sort(comparisonDates);
            for (String date : comparisonDates) {
                xml.startTag(null, "comparison");
                xml.attribute(null, "date", date);
                xml.attribute(null, "value", studyComparisons.get(date));
                String reason = studyComparisonReasons.get(date);
                if (reason != null && !reason.isEmpty()) {
                    xml.attribute(null, "reason", reason);
                }
                xml.endTag(null, "comparison");
            }
            xml.endTag(null, "study_comparisons");

            xml.startTag(null, "daily_events");
            List<String> eventDates = new ArrayList<>(dailyEvents.keySet());
            Collections.sort(eventDates);
            for (String date : eventDates) {
                xml.startTag(null, "event");
                xml.attribute(null, "date", date);
                xml.attribute(null, "notes", dailyEvents.get(date));
                xml.endTag(null, "event");
            }
            xml.endTag(null, "daily_events");

            xml.startTag(null, "job_applications");
            for (JobApplication application : jobApplications) {
                xml.startTag(null, "application");
                xml.attribute(null, "id", application.id);
                xml.attribute(null, "company", application.company);
                xml.attribute(null, "role", application.role);
                xml.attribute(null, "date", application.date);
                xml.attribute(null, "status", application.status);
                xml.attribute(null, "notes", application.notes);
                xml.endTag(null, "application");
            }
            xml.endTag(null, "job_applications");

            xml.startTag(null, "achievements");
            for (Achievement achievement : achievements) {
                xml.startTag(null, "achievement");
                xml.attribute(null, "id", achievement.id);
                xml.attribute(null, "source_key", achievement.sourceKey);
                xml.attribute(null, "text", achievement.text);
                xml.attribute(null, "date", achievement.date);
                xml.attribute(null, "completed_at_millis",
                        Long.toString(achievement.completedAtMillis));
                xml.attribute(null, "posted_to_linkedin",
                        Boolean.toString(achievement.postedToLinkedIn));
                xml.endTag(null, "achievement");
            }
            xml.endTag(null, "achievements");

            xml.startTag(null, "topics");
            xml.attribute(null, "curriculum_version",
                    Integer.toString(topicsCurriculumVersion));
            xml.attribute(null, "additions_version",
                    Integer.toString(curriculumAdditionsVersion));
            for (Topic topic : topics) {
                xml.startTag(null, "topic");
                xml.attribute(null, "id", topic.id);
                xml.attribute(null, "name", topic.name);
                xml.attribute(null, "guidance", topic.guidance);
                for (TopicItem item : topic.items) {
                    xml.startTag(null, "item");
                    xml.attribute(null, "id", item.id);
                    xml.attribute(null, "text", item.text);
                    xml.attribute(null, "done", Boolean.toString(item.done));
                    xml.attribute(null, "milestone", Boolean.toString(item.milestone));
                    xml.endTag(null, "item");
                }
                xml.endTag(null, "topic");
            }
            xml.endTag(null, "topics");
            xml.endTag(null, "tracker");
            xml.endDocument();
            xml.flush();
            output.getFD().sync();
        } catch (Exception exception) {
            temporary.delete();
            throw new IOException("Could not save tracker XML: " + exception.getMessage(), exception);
        }
        try {
            Files.move(temporary.toPath(), file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception exception) {
            if (!temporary.renameTo(file)) {
                temporary.delete();
                throw new IOException("Could not replace the tracker XML file.", exception);
            }
        }
    }

    private static String attr(XmlPullParser parser, String key) {
        String value = parser.getAttributeValue(null, key);
        return value == null ? "" : value;
    }

    private static int parseNonNegativeInt(String value) throws IOException {
        try {
            int number = Integer.parseInt(value);
            if (number < 0) throw new NumberFormatException();
            return number;
        } catch (NumberFormatException exception) {
            throw new IOException("Invalid session duration in tracker XML.");
        }
    }

    private static int parseOptionalHabitSchedule(String value) throws IOException {
        if (value == null || value.isEmpty()) return 127;
        int mask = parseOptionalNonNegativeInt(value);
        if (mask < 0 || mask > 127) throw new IOException("Invalid habit schedule in tracker XML.");
        return mask;
    }

    private static int parseOptionalNonNegativeInt(String value) throws IOException {
        if (value == null || value.isEmpty()) return 0;
        return parseNonNegativeInt(value);
    }

    private static long parseNonNegativeLong(String value) throws IOException {
        if (value == null || value.isEmpty()) return 0L;
        try {
            long number = Long.parseLong(value);
            if (number < 0) throw new NumberFormatException();
            return number;
        } catch (NumberFormatException exception) {
            throw new IOException("Invalid reading log timestamp in tracker XML.");
        }
    }
}
