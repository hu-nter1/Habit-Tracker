# Sylvara for Android

This is the native Java/XML Android version of Sylvara. `MainActivity.java`
provides five focused destinations—Today, Habits, Clock, Study, and Learn—while
keeping number goals inside Study and core-habit streaks on Today.
`res/layout/activity_main.xml` defines the app shell,
and Material Components supplies the tab bar, buttons, cards, and progress
indicators. Five fixed, evenly spaced tabs use icons and compact labels. The Clock
destination contains Alarm, Timer, and Stopwatch sections. The interface
keeps its animated forest-green botanical background, with clear section
headings, compact cards, thin dividers, and mint accents. Its
date-and-location header is kept compact. The Study page has an original
sprout illustration that grows as focus time passes. Its calm, progress-led
approach takes general inspiration from focus apps such as Forest while
keeping Sylvara's own colors, artwork, and layout.
Primary actions use mint fills, secondary actions use outlined evergreen
surfaces, and buttons keep consistent 48dp touch targets with clear ripple and
disabled states. Timer pause/resume and date navigation use accessible icon
buttons. Timer start, pause, resume, stop, and reset use clear circular icon
controls inspired by familiar clock interfaces, with accessible descriptions.
Alarm sound is presented as a settings row, and independent clock actions share
a balanced two-button row.

## Build and install

With the Android SDK installed, run:

```sh
./android-app/build.sh
adb install -r android-app/build/StudyTracker.apk
adb shell am start -n com.personal.studytracker/.MainActivity
```

The build script runs Android lint before assembling the debug APK. To install
the APK after a successful build without uninstalling the existing app or
removing its data, pass `--install`:

```sh
./android-app/build.sh --install
```

The Gradle wrapper can also build directly from `android-app/`. It
uses the local Android SDK selected by `ANDROID_SDK_ROOT` or `ANDROID_HOME`.
The app compiles against Android 35 and Material Components 1.12.0.

Build the isolated storage, curriculum, and review-metrics instrumentation tests
with:

```sh
./android-app/gradlew -p android-app assembleDebugAndroidTest
```

The tests write only to a temporary directory in the app cache. Run them on a
disposable emulator or test device: the Gradle connected-test task can uninstall
the target app and erase its private data during cleanup.

## Data

The app persists data in its private app files directory as `tracker.xml`.
The file is available only to the app. Signed-in users sync tracker progress
to their Firebase account when internet access is available.

The XML uses `<tracker version="1">` with `<habits>`, optional
`<habit_schedule_overrides>` for date-specific habit lists, week-grouped
`<daily_checks>`, `<plans>`, `<target_entries>`, `<sessions>`, `<reading_logs>`,
`<reviews>`, and `<topics>`. `<plans>` and `<reading_logs>` are optional when
reading older files; each `<plan>` stores an `id`, `date`, optional `time` and
`end_time`, `text`, and `done` flag. Weekly plans also store a `repeat_days`
weekday bitmask (Monday is bit 0) and optional comma-separated
`completed_dates`, so each occurrence can be checked independently. Timed
plans require both start and end times, with the end later on the same day; the
start time triggers the reminder. Plans without either time remain unscheduled
tasks. Daily study comparisons are stored in the optional `<study_comparisons>`
section as dated `more`, `same`, `less`, or `none` values, separate from
measured timer totals.
Plans are separate from habit check-ins and session records.
Each `<topic>` has an `id`, `name`, and `guidance`; its `<item>` children have
an `id`, `text`, and `done` flag. The starter curriculum is inserted when the
`<topics>` section is first created and can be edited in the Topics tab. The
starter curriculum contains 14 topics and 166 original checkable steps, plus a
separately versioned set of supplemental steps for Networking, PowerShell,
Linux, Scripting, Windows, Cloud, CTFs, Labs, and cybersecurity frameworks.
Supplemental steps are appended without changing existing topic text or
completion states.
PowerShell has its own topic, separate from the Windows-focused operating
system topic. Existing PowerShell checklist entries move to the new topic with
their completion state preserved. The learning order starts with Networking
and Linux, then Windows and PowerShell, followed by scripting, security
frameworks, Cloud, safe labs, CTFs, and career preparation.
Its version is stored as the `curriculum_version` attribute on `<topics>`; the
supplemental-step version is stored separately as `additions_version`.
On curriculum upgrades, the original topics are restored while completed steps,
study history, and custom topics are preserved. Dates are `YYYY-MM-DD`; study
durations are stored in seconds.
All topics can be opened at any time. Use **Edit topics and steps** in Learn to
manage topic names, guidance, and checklist steps in one dedicated mode; topic
cards are read-only outside that mode. Each topic shows its logged focus and
reading time in hours and 24-hour days. Completing every step adds a topic
achievement with the completion date and time; unchecking any step removes it,
and completing the topic again records the new finish time.
Per-topic study time includes saved sessions and reading logs, plus active or
completed independent timers that have not been saved as sessions. The active
focus timer is reflected live while it runs; removing an independent clock
keeps its elapsed time in the topic total.
Choose **Edit topic time** once at the top of Learn to open its dedicated
editor, then select any topic. The editor only adds hours/minutes; it cannot
reduce previously logged time. This undated time is added to the topic's
all-time comparison only; it is not added to a dated session or the weekly
activity graph. The Study progress view remains based on dated activity.
Study-session topic fields are dropdowns populated from the saved curriculum,
including topics added in Learn; sessions also save the selected topic ID so
renaming a topic does not break its history. Each `<reading>` in
`<reading_logs>` stores its date, topic ID and name, duration in minutes,
optional page count and notes, and log timestamp. The `pages_read` attribute
is optional for older XML files. Reading time contributes to Today, weekly,
monthly, and per-topic study-time totals; page counts are summarized in
Reading history when provided. Deleting a reading log hides the entry while
retaining its recorded time in topic totals and study-time charts.
Study sessions can have optional `intention`, `recap`, and `distractions`
attributes. Older XML files without these attributes continue to load.
Timer-session intentions, reflections, and distraction notes are stored with
each saved session. The Study progress view includes focus sessions and any reading
records retained from earlier versions.

The Today tab brings together today's check-ins, focus time, number goals,
streaks, and a short dated plan. Its learning-progress prompt points to the
next unchecked curriculum step and opens that topic directly. Plans can be made
for today or upcoming days; they are not counted as completed activity. The
Habits tab puts the date-based checklist first and keeps the optional
Monday–Sunday overview. Study's **Progress** view shows completed activity only
through today, with a weekly chart and month summaries that exclude future dates. Learn
contains an editable curriculum with a checklist and progress indicator for
each topic. Editing topic details and steps is available from the dedicated
Edit topics and steps mode in Learn. Expanded topic cards can open Study with
the next unchecked step selected.
The Notes tab includes a searchable, device-local notes list, folders, and a
rich-text editor with undo/redo, image attachments, voice dictation, text
formatting, independently checkable radio-button checklist lines, and scheduled
reminders.
Notes are empty by default; drafts with no text, attachment, or reminder are
discarded. Note reminders require notification access and are restored after
a device restart. A separate **To-do** section supports searching, adding,
editing, deleting, and independently checkable radio-button completion, with
completed items grouped separately. Notes and To-do items are stored on this
device and are not included in tracker XML or cloud sync.

## Focus timer and device context

## Free cloud sync

Cloud sync uses Firebase Authentication (email/password or Google) and Cloud Firestore.
It is not enabled until a Firebase project is configured. To set it up:

1. Create a Firebase project on the [Firebase Console](https://console.firebase.google.com/)
   and register an Android app with package name `com.personal.studytracker`.
2. Keep the project on the no-cost Spark plan; do not add a billing account.
   The free plan has quotas, so sync may pause if a quota is reached.
3. Download `google-services.json` and place it in `android-app/`.
   This app-specific file is ignored by Git.
4. In Firebase Authentication, enable Email/Password sign-in.
5. To use Google sign-in, enable the Google provider in Firebase Authentication,
   add the SHA-1 fingerprint for the app's signing certificate in Firebase
   Project settings, then download a fresh `google-services.json`. The Google
   web OAuth client ID must be present in that file. Without this setup the
   email/password sign-in remains available.
6. Create a Cloud Firestore database and set these rules:

   ```text
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {
       match /users/{userId}/sync/{document} {
         allow read, write: if request.auth != null
                            && request.auth.uid == userId;
       }
     }
   }
   ```

Create an account in Settings on the first phone. When signed in, the app syncs
on launch, after sign-in or network restoration, and every two hours while open.
Automatic sync requires internet access and runs no more than once every two
hours per account. Failed syncs can retry on the next trigger. **Sync now**
starts a sync immediately. Settings shows the last successful sync time.
Changes are merged at the record level: additions from either phone are retained,
and removals propagate to other phones. Habit definitions and dated habit
check-ins are included, with matching habits reconciled across phones even when
their local IDs differ. If both phones change the same record, the phone syncing
later wins. A progress bar and **Sync in progress** label stay
visible above the tabs while a sync is running. You can also choose **Sync now**
in Settings. Tracker history, topics, achievements, and credited topic time are
included. Firebase stores this data in the project; use only your own account
and keep the project on Spark to avoid billing.

The Clock destination provides alarm, timer, and stopwatch sections. Timer and
stopwatch sections use the same single focus clock and study-session controls;
alarms remain separate. Timer and alarm notification taps open the relevant
Clock section.

The Clock tab includes a countdown timer set with hour, minute, and
second wheels (up to 12 hours), with Work block (2 hours), Sleep (8 hours),
and Rest block (30 minutes) starter presets. Every preset can be renamed,
edited, or deleted; new presets can be added. Presets are saved on the device.
It also includes a count-up stopwatch with hundredths of a second
and optional laps. Both can be paused and resumed; countdown sessions use the
selected curriculum topic, and stopwatch sessions can be saved to the active
topic. Stopping either timer saves the session directly without a
keep-or-discard follow-up prompt. While either mode is running, an ongoing phone notification
shows a live countdown or elapsed stopwatch, the selected topic, and a
Pause action while running. When paused, it offers both Resume and Stop & save;
stopping from either the notification or Clock screen saves the session in
the selected topic's history. Tapping the notification opens Sylvara. The notification is
quiet and remains visible while the app is in the background.
While the focus timer or stopwatch is active, Sylvara shows its name and a
compact live `HH:MM:SS` value beside the app name in the header. Its ongoing
Android notification shows the active clock in the notification shade and
keeps a notification icon in the status bar; tap either to open the matching
Timer or Stopwatch section in Clock.
Countdowns use Android alarm-clock alarms when exact-alarm access is allowed,
so their delivery is not deferred while the device is idle. The active-timer
foreground service keeps the CPU awake until the next deadline and checks for
missed timer broadcasts as a fallback. Pausing or finishing releases or updates
the wake lock. This can consume additional battery during long countdowns.
Independent timers are restored after app launch, reboot, and time changes.
A date-specific habit list can replace the normal weekday schedule for one
selected date; clearing that override restores the weekday schedule.
The Clock tab provides one focus clock at a time. Its Timer and Stopwatch
sections share the focus-session controls; the stopwatch supports laps and can
be saved as a study session. Stopwatch state persists across app restarts and
uses Android's monotonic clock so manual changes to the device time do not
change the elapsed duration.
The Study tab is for focus-session history and reading logs. Use **Open timer**
to return to the Clock page. To keep Study compact, focus-session history,
the reading-log form, and reading history start collapsed. Each section can be
shown or hidden, and its state is remembered. Settings keeps alarm management
on the Clock page and groups policies and help links in a collapsible section.
Use **Timer** and **Stopwatch** in Clock to switch between clock modes. You can
optionally add a session intention, jot distractions without pausing, and save
a short reflection when a session ends. These notes are stored with the session
in XML. Focus/break cycles are not part of the timer controls; each countdown
runs as a single timer.
When a countdown ends, Sylvara starts its alarm foreground service directly
from the timer receiver, plays the selected timer alarm sound, and logs the
session to the existing `<sessions>` XML section. Dismiss and five-minute
snooze controls are available for the ringing timer. You can also save a
separate reading log with
date, topic, minutes, and optional notes or page count. Existing reading
records remain stored and contribute to review totals without being counted as
timed focus sessions.
Alarms remain separate from countdown timers and can still be stopped or snoozed.
Active timer state is stored separately in app-private preferences and restored
after an app/device restart. Android may ask for notification and exact-alarm
access so the timer progress notification and completion alarm can work while
the app is closed. When an alarm is ringing, tapping its notification opens
the dedicated alarm screen instead of the app tabs, whether the phone is
locked or unlocked. Android may restrict automatically opening it over the lock
screen; tapping the notification still opens it. Swipe up to dismiss or down
to snooze. The screen tracks the swipe and animates away when the action
completes; it has no on-screen snooze or dismiss buttons.
Alarm playback uses the device alarm audio stream, adjusted by the hardware
volume buttons while the alarm screen is open. Some phones apply extra
manufacturer background restrictions beyond Android battery optimization. On
TECNO, Infinix, and other Transsion phones, allow Sylvara to run in the
background and auto-start in Phone Master, and exclude it from App Freeze or
hibernation. Sylvara explains this when a countdown timer is first started.
Full-screen alarm
access may also need to be enabled in Android settings; the app explains this
option once when it is unavailable. If not dismissed or snoozed, alarm sound
and its notification stop automatically after two minutes.

Study's **Progress** view lets you record whether each day involved more study, about the
same, less, or no study than the previous day. These self-reported comparisons
are shown alongside that week's activity and do not alter measured study time.
Weekly study plans can repeat on selected weekdays. Completion is tracked
separately for each occurrence, and timed repeating plans continue to schedule
the next reminder. The monthly consistency calendar combines
habit check-ins and study activity into a compact heatmap.

The Today tab also lets you enable a recurring morning planning reminder and
an evening check-in reminder. Each has its own time and selectable system alarm
sound. These settings are kept in app preferences (not in `tracker.xml`) and
are rescheduled after device restart or a time-zone change; pending snoozes are
restored too. Allow notifications and exact alarms when Android asks so
reminders can play at the chosen time.

The Clock tab supports one-time alarms, daily alarms, and alarms on selected
weekdays. Its full-screen editor lets you choose the date, label, alarm sound,
and a 5-, 10-, 15-, 20-, or 30-minute snooze. One-time alarms are always removed
from the alarm list as soon as they ring; repeating alarms can optionally be
removed after ringing. Alarms use Android's alarm-clock scheduling and ring
without vibration. They restore after a restart or time change, ring for up to
two minutes, and leave a quiet missed-alarm notification if they are unanswered
or missed while Sylvara is unavailable. Exact-alarm access and notifications
must be allowed in Android settings for reliable delivery.

Timed plans also receive their own notification at the planned time, using the
device's default notification sound. Each activity notification includes
Dismiss and five-minute Snooze actions, and a pending snooze is restored after
device restart. Leave a plan's time blank to avoid a notification. Plans cannot
be created for past dates; past target entries and study sessions remain
available as historical records.

The header displays the device's current date/time and, with location permission,
an approximate city/area derived from the device's coarse location. Location is
not written to `tracker.xml`; the system geocoder may use network access to
resolve a place name. Tap the location row to retry or change the permission.
