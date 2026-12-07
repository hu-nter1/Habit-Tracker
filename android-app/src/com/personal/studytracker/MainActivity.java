package com.personal.studytracker;

import android.app.AlertDialog;
import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.app.AlarmManager;
import android.app.TimePickerDialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.media.RingtoneManager;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognizerIntent;
import android.text.Html;
import android.text.Spannable;
import android.text.style.StyleSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.UnderlineSpan;
import android.graphics.Typeface;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.PopupMenu;
import android.widget.PopupWindow;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;

import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.snackbar.Snackbar;
import androidx.core.content.ContextCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.slider.Slider;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class MainActivity extends AppCompatActivity {
    private static final String TAG = "StudyTracker";
    private static final char NOTE_CHECKLIST_UNCHECKED = '○';
    private static final char NOTE_CHECKLIST_CHECKED = '◉';
    private static final String GREEN = "#91C9A6";
    private static final String MUTED = "#B6CCBD";
    private static final String PAGE_TEXT = "#E9F3E9";
    private static final String PAGE_MUTED = "#B6CCBD";
    private static final String LINE = "#527466";
    private static final String LIGHT_SAGE = "#DCE8DE";
    private static final String AMBER = "#D97757";
    private static final String BUTTON_MINT = "#B8E3C5";
    private static final String BUTTON_DARK = "#173F37";
    private static final String BUTTON_SURFACE = "#214A40";
    private static final String BUTTON_OUTLINE = "#648C79";
    private static final String KEY_SELECTED_STUDY_STOPWATCH = "selected_study_stopwatch";
    private static final String PREFS_APP_ONBOARDING = "app_onboarding";
    private static final String KEY_TIMER_BATTERY_PROMPT_HANDLED =
            "timer_battery_prompt_handled";
    private static final String KEY_TIMER_FULLSCREEN_PROMPT_HANDLED =
            "timer_fullscreen_prompt_handled";
    private static final String KEY_TRANSSION_TIMER_NOTICE_HANDLED =
            "transsion_timer_notice_handled";
    private static final int REQUEST_GOOGLE_SIGN_IN = 4113;
    private static final int REQUEST_NOTE_IMAGE = 6110;
    private static final int REQUEST_NOTE_VOICE = 6111;
    private static final int REQUEST_NOTE_NOTIFICATIONS = 6112;
    private static final int ACTION_BUTTON_HEIGHT_DP = 48;
    private static final String[] TABS = {
            "Today", "Habits", "Clock", "Study", "Learn", "Notes"
    };
    private final Runnable globalTimerTick = new Runnable() {
        @Override public void run() {
            updateGlobalTimerStatus();
            if (hasRunningGlobalClock()) handler.postDelayed(this, 1000L);
        }
    };

    private final Runnable topicStudyTimeTick = new Runnable() {
        @Override public void run() {
            if (!"Learn".equals(activeTab) || topicStudyTimeViews.isEmpty()) return;
            boolean running = false;
            for (Map.Entry<String, TextView> entry : topicStudyTimeViews.entrySet()) {
                entry.getValue().setText(formatTopicStudyTime(topicStudySeconds(entry.getKey())));
            }
            if (hasRunningMultiClock() || timerRunning) running = true;
            if (running) handler.postDelayed(this, 1000L);
        }
    };
    private static final int[] TAB_ICONS = {
            R.drawable.ic_tab_today, R.drawable.ic_tab_daily,
            R.drawable.ic_tab_clock, R.drawable.ic_tab_sessions,
            R.drawable.ic_tab_topics, R.drawable.ic_tab_notes
    };
    private static final int[] TOPIC_ACCENTS = {
            R.color.topic_accent_1, R.color.topic_accent_2, R.color.topic_accent_3,
            R.color.topic_accent_4, R.color.topic_accent_5, R.color.topic_accent_6,
            R.color.topic_accent_7, R.color.topic_accent_8, R.color.topic_accent_9
    };

    private TrackerStore store;
    private FirebaseAuth cloudAuth;
    private FirebaseFirestore cloudFirestore;
    private LinearLayout content;
    private TextView headerTimerStatus;
    private TabLayout tabs;
    private ScrollView scroll;
    private TextView accountBadge;
    private AlertDialog cloudAuthDialog;
    private String activeTab = "Today";
    private String editingNoteId = "";
    private String notesMode = "Notes";
    private String noteFolderFilter = "All Notes";
    private String noteEditorFolder = NoteStore.DEFAULT_FOLDER;
    private String noteImageUri = "";
    private long noteReminderAt;
    private String pendingNoteReminderId = "";
    private long pendingNoteReminderAt;
    private boolean completedTodosExpanded;
    private boolean noteHistoryMutation;
    private final ArrayList<String> noteUndo = new ArrayList<>();
    private final ArrayList<String> noteRedo = new ArrayList<>();
    private LinearLayout notesSubnav;
    private LinearLayout notesEditorToolbar;
    private NoteStore.Note pendingNewNote;
    private EditText noteTitleInput;
    private EditText noteBodyInput;
    private Runnable pendingNoteSave;
    private String studySection = "Sessions";
    private String clockSection = "Alarm";
    private View appHeader;
    private boolean alarmEditorVisible;
    private UserAlarmScheduler.Alarm editingAlarm;
    private LocalTime alarmEditorTime;
    private LocalDate alarmEditorDate;
    private int alarmEditorRepeatDays;
    private String alarmEditorSound = "";
    private int alarmEditorSnoozeMinutes = 10;
    private boolean alarmEditorDeleteAfterRinging;
    private boolean skipFullScreenAlarmPrompt;
    private EditText alarmLabelInput;
    private String alarmEditorTitle = "";
    private TextView alarmEditorSoundValue;
    private int alarmEditorHour;
    private int alarmEditorMinute;
    private int alarmEditorRepeatMode;
    private int alarmEditorSelectedDays;
    private CheckBox[] alarmEditorWeekdays;
    private RadioGroup alarmEditorRepeatModes;
    private RadioButton alarmEditorOnceMode;
    private RadioButton alarmEditorDailyMode;
    private RadioButton alarmEditorSelectedDaysMode;
    private SwitchMaterial alarmEditorDeleteSwitch;
    private String globalTimerLabel = "";
    private LocalDate reviewWeekStart = LocalDate.now().with(DayOfWeek.MONDAY);
    private YearMonth reviewMonth = YearMonth.now();
    private LocalDate habitDate = LocalDate.now();
    private LocalDate habitWeekStart = LocalDate.now().with(DayOfWeek.MONDAY);
    private boolean showHabitWeek = false;
    private boolean showAllTodayStreaks;
    private boolean showAllHabitsForDay;
    private int sessionHistoryLimit = 20;
    private boolean remindersExpanded;
    private boolean sessionHistoryExpanded;
    private boolean readingFormExpanded;
    private boolean settingsHelpExpanded;
    private boolean reviewComparisonExpanded;
    private boolean reviewReflectionExpanded;
    private boolean reviewMonthExpanded;
    private boolean readingHistoryExpanded;
    private String settingsReturnTab = "Today";
    private boolean todayHabitsExpanded;
    private boolean todayComingUpExpanded;
    private String pendingReminderKind;
    private boolean timerRunning;
    private boolean timerPaused;
    private boolean timerStopwatch;
    private boolean stopwatchMode;
    private boolean timerCycleEnabled;
    private boolean timerCycleBreak;
    private boolean timerTopicOverridden;
    private boolean topicManagementMode;
    private boolean cycleModeSelected;
    private boolean skipBatteryOptimizationPrompt;
    private boolean startTimerAfterBatterySettings;
    private boolean skipMultiClockBatteryPrompt;
    private boolean startMultiClockAfterBatterySettings;
    private String editingTopicTimeId = "";
    private String readingHistoryQuery = "";
    private LocalDate readingHistoryFrom;
    private LocalDate readingHistoryTo;
    private String pendingMultiClockTitle = "";
    private boolean pendingMultiClockStopwatch;
    private int pendingMultiClockSeconds;
    private String pendingMultiClockTopicId = "";
    private String pendingMultiClockTopicName = "";
    private int lastGardenCycleCompletions;
    private boolean resetScrollOnRender;
    private boolean focusTimerReceiverRegistered;
    private boolean autoSyncCheckedThisForeground;
    private boolean syncInProgress;
    private static final long AUTO_SYNC_COOLDOWN_MILLIS = 2 * 60 * 60 * 1000L;
    private boolean cloudSyncIntervalActive;
    private final Runnable periodicCloudSync = new Runnable() {
        @Override public void run() {
            if (!cloudSyncIntervalActive) return;
            autoSyncCloudProgress();
            handler.postDelayed(this, AUTO_SYNC_COOLDOWN_MILLIS);
        }
    };
    private View syncProgressBanner;
    private LinearProgressIndicator syncProgressIndicator;
    private boolean cloudNetworkCallbackRegistered;
    private final ConnectivityManager.NetworkCallback cloudNetworkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override public void onCapabilitiesChanged(
                        Network network, NetworkCapabilities capabilities) {
                    if (capabilities.hasCapability(
                            NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                        handler.post(MainActivity.this::autoSyncCloudProgress);
                    }
                }
            };
    private long timerStartMillis;
    private long timerStartElapsedMillis;
    private long timerSessionStartMillis;
    private long timerEndMillis;
    private long timerPausedRemainingMillis;
    private int timerDurationSeconds;
    private int timerElapsedSeconds;
    private long timerElapsedMillis;
    private String timerToken = "";
    private String timerTopicValue = "";
    private String timerTopicIdValue = "";
    private String timerIntentionValue = "";
    private String timerRecapValue = "";
    private String timerDistractionsValue = "";
    private String timerCurriculumStep = "";
    private final Set<String> expandedTopics = new HashSet<>();
    private final Map<String, TextView> multiClockTimeViews = new HashMap<>();
    private final Map<String, TextView> globalTimerTimeViews = new HashMap<>();
    private final Map<String, TextView> topicStudyTimeViews = new HashMap<>();
    private String topicSearch = "";
    private String habitSearch = "";
    private String planSearch = "";
    private MaterialAutoCompleteTextView timerTopic;
    private NumberPicker timerHoursPicker;
    private NumberPicker timerMinutePicker;
    private NumberPicker timerSecondPicker;
    private TextView cyclePlanSummary;
    private final ArrayList<CycleBlock> cyclePlan = new ArrayList<>();
    private final ArrayList<TextView> cycleFocusViews = new ArrayList<>();
    private final ArrayList<TextView> cycleBreakViews = new ArrayList<>();
    private final ArrayList<Long> timerLaps = new ArrayList<>();
    private int selectedCycleIndex;
    private boolean selectedCycleFocus = true;
    private String cyclePreset = "Custom";
    private TextView timerStatus;
    private TextView timerCountdown;
    private FrameLayout timerActionButton;
    private FocusSproutView focusSprout;
    private TextView headerDateTime;
    private TextView durationIntro;
    private final Handler handler = new Handler();

    private static final class CycleBlock {
        int focusMinutes;
        int breakMinutes;

        CycleBlock(int focusMinutes, int breakMinutes) {
            this.focusMinutes = focusMinutes;
            this.breakMinutes = breakMinutes;
        }
    }

    private static final class CycleSegment {
        final int blockIndex;
        final boolean focus;
        final int durationMinutes;

        CycleSegment(int blockIndex, boolean focus, int durationMinutes) {
            this.blockIndex = blockIndex;
            this.focus = focus;
            this.durationMinutes = durationMinutes;
        }
    }

    private final BroadcastReceiver focusTimerStateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            restoreTimerState();
            reloadStore();
            if (!timerRunning || timerPaused) handler.removeCallbacks(timerTick);
            else if (isFocusClockVisible()) handler.post(timerTick);
            if (isFocusClockVisible() || "Clock".equals(activeTab)
                    || "Today".equals(activeTab)) render();
        }

    };
    private static final int REQUEST_NOTIFICATIONS = 4102;
    private static final int REQUEST_MULTI_CLOCK_NOTIFICATIONS = 4112;
    private static final int REQUEST_REMINDER_NOTIFICATIONS = 4103;
    private static final int REQUEST_MORNING_RINGTONE = 4104;
    private static final int REQUEST_EVENING_RINGTONE = 4105;
    private static final int REQUEST_PLAN_NOTIFICATIONS = 4106;
    private static final int REQUEST_TIMER_RINGTONE = 4107;
    private static final int REQUEST_WEEKLY_NOTIFICATIONS = 4110;
    private static final int REQUEST_USER_ALARM_NOTIFICATIONS = 4114;
    private static final int REQUEST_ALARM_RINGTONE = 4115;
    static final String EXTRA_OPEN_REVIEW = "open_weekly_review";
    static final String EXTRA_OPEN_NOTE_ID = "open_note_id";
    static final String EXTRA_OPEN_CLOCK = "open_clock";
    static final String EXTRA_CLOCK_SECTION = "clock_section";
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            if (headerDateTime != null) {
                headerDateTime.setText(LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault())));
                handler.postDelayed(this, 1000);
            }
        }
    };

    private String reminderEnabledKey(String kind) {
        return DailyReminderScheduler.MORNING.equals(kind)
                ? DailyReminderScheduler.MORNING_ENABLED
                : DailyReminderScheduler.EVENING_ENABLED;
    }

    private boolean alarmNotificationsAvailable() {
        return AlarmSoundService.notificationsAvailable(this);
    }

    private void openAlarmNotificationSettings() {
        Intent settings;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID, AlarmSoundService.CHANNEL_ID);
        } else {
            settings = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        }
        try {
            startActivity(settings);
        } catch (DateTimeParseException | NullPointerException exception) {
            Log.e(TAG, "Could not open alarm notification settings", exception);
            Toast.makeText(this, "Open Sylvara's notification settings to enable alarms.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openFocusTimerNotificationSettings() {
        Intent settings;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID,
                            FocusTimerNotificationService.CHANNEL_ID);
        } else {
            settings = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        }
        try {
            startActivity(settings);
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not open focus timer notification settings", exception);
            Toast.makeText(this, "Open Sylvara's notification settings to enable timer notifications.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openFullScreenAlarmSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not open full-screen alarm settings", exception);
            Toast.makeText(this,
                    "Allow full-screen notifications for Sylvara in app settings.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void dismissAlarm() {
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                .apply();
        TimerAlarmScheduler.cancelSnooze(this);
        AlarmSoundService.stop(this);
        render();
    }

    private void snoozeTimerAlarm() {
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                .apply();
        TimerAlarmScheduler.scheduleSnooze(this);
        AlarmSoundService.stop(this);
        Toast.makeText(this, "Focus alarm snoozed for 5 minutes.",
                Toast.LENGTH_SHORT).show();
        render();
    }

    private boolean isTimerAlarmRinging() {
        return getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE)
                .getBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false);
    }

    private void renderTimerAlarmControls() {
        if (!isTimerAlarmRinging()) return;
        LinearLayout alarmCard = addCardBody(content, Color.parseColor(AMBER));
        alarmCard.addView(text("Your focus session is complete", 16, true));
        LinearLayout actions = row();
        MaterialButton dismiss = primaryButton();
        dismiss.setText("Dismiss alarm");
        dismiss.setOnClickListener(view -> dismissAlarm());
        actions.addView(dismiss, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        MaterialButton snooze = outlinedButton();
        stylePageOutlinedButton(snooze);
        snooze.setText("Snooze 5 min");
        LinearLayout.LayoutParams snoozeParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        snoozeParams.setMarginStart(dp(8));
        actions.addView(snooze, snoozeParams);
        snooze.setOnClickListener(view -> snoozeTimerAlarm());
        alarmCard.addView(actions);
    }

    private final Runnable timerTick = new Runnable() {
        @Override public void run() {
            if (!timerRunning || timerStatus == null) return;
            if (timerPaused) return;
            boolean stopwatchPanelSelected = stopwatchMode && !timerStopwatch;
            if (timerStopwatch) {
                long elapsedMillis = activeStopwatchMillis(System.currentTimeMillis());
                if (!stopwatchPanelSelected && timerStatus != null) {
                    timerStatus.setText("Stopwatch");
                }
                if (!stopwatchPanelSelected && timerCountdown != null) {
                    String elapsedLabel = formatStopwatchPrecise(elapsedMillis);
                    timerCountdown.setText(elapsedLabel);
                    timerCountdown.setContentDescription("Elapsed time " + elapsedLabel);
                }
                handler.postDelayed(this, 50);
                return;
            }
            long remaining = remainingTimerSeconds(System.currentTimeMillis());
            if (remaining == 0) {
                boolean stillRunning = getSharedPreferences(
                        TimerAlarmScheduler.PREFS, MODE_PRIVATE)
                        .getBoolean(TimerAlarmScheduler.KEY_RUNNING, false);
                if (!stillRunning) {
                    reloadStore();
                    restoreTimerState();
                    render();
                    return;
                }
                if (!stopwatchPanelSelected) timerStatus.setText("Finishing your session…");
                handler.postDelayed(this, 300);
                return;
            }
            if (!stopwatchPanelSelected) {
                timerStatus.setText(timerCycleBreak ? "Rest and reset" : "Focusing");
            }
            if (!stopwatchPanelSelected && timerCountdown != null) {
                String countdown = formatClock((int) remaining);
                timerCountdown.setText(countdown);
                timerCountdown.setContentDescription("Time remaining " + countdown);
            }
            handler.postDelayed(this, 500);
        }
    };

    private final Runnable multiClockTick = new Runnable() {
        @Override public void run() {
            if (!"Study".equals(activeTab) && !"Clock".equals(activeTab)) return;
            long now = System.currentTimeMillis();
            boolean running = false;
            for (MultiTimerStore.Clock clock : MultiTimerStore.getClocks(MainActivity.this)) {
                TextView time = multiClockTimeViews.get(clock.id);
                if (time == null || !clock.isRunning()) continue;
                running = true;
                long elapsed = clock.stopwatch ? clock.elapsedMillis(now)
                        : ((clock.remainingMillis(now) + 999L) / 1000L) * 1000L;
                String label = clock.stopwatch ? formatStopwatchPrecise(elapsed)
                        : formatClock((int) (elapsed / 1000L));
                time.setText(label);
                time.setContentDescription(clock.stopwatch
                        ? "Elapsed time " + label : "Time remaining " + label);
            }
            MultiTimerStore.Clock selectedStopwatch = selectedStudyStopwatch();
            if (stopwatchMode && !timerStopwatch && selectedStopwatch != null
                    && selectedStopwatch.isRunning() && timerCountdown != null) {
                String label = formatStopwatchPrecise(selectedStopwatch.elapsedMillis(now));
                timerCountdown.setText(label);
                timerCountdown.setContentDescription("Elapsed time " + label);
                if (timerStatus != null) timerStatus.setText("Stopwatch");
                running = true;
            }
            if (running) handler.postDelayed(this, 50L);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            store = new TrackerStore(getFilesDir());
        } catch (IOException exception) {
            Toast.makeText(this, exception.getMessage(), Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        initializeCloudSync();
        setContentView(R.layout.activity_main);
        AlarmSoundService.ensureNotificationChannel(this);
        FocusTimerNotificationService.ensureNotificationChannel(this);
        PlanReminderReceiver.ensureNotificationChannel(this);
        content = findViewById(R.id.content);
        notesSubnav = findViewById(R.id.notes_subnav);
        notesEditorToolbar = findViewById(R.id.notes_editor_toolbar);
        MaterialButton notesNavButton = miniButton("Notes");
        MaterialButton todoNavButton = miniButton("To-do");
        notesNavButton.setOnClickListener(view -> {
            notesMode = "Notes";
            if (!editingNoteId.isEmpty()) closeNoteEditor();
            render();
        });
        todoNavButton.setOnClickListener(view -> {
            if (!editingNoteId.isEmpty()) closeNoteEditor();
            notesMode = "To-do";
            render();
        });
        notesSubnav.addView(notesNavButton, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
        notesSubnav.addView(todoNavButton, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
        notesSubnav.setTag(new MaterialButton[]{notesNavButton, todoNavButton});
        appHeader = findViewById(R.id.app_header);
        headerTimerStatus = findViewById(R.id.header_timer_status);
        headerTimerStatus.setOnClickListener(view ->
                openClockSection(timerRunning && timerStopwatch ? "Stopwatch" : "Timer"));
        tabs = findViewById(R.id.tabs);
        syncProgressBanner = findViewById(R.id.sync_progress_banner);
        syncProgressIndicator = findViewById(R.id.sync_progress_indicator);
        tabs.setMinimumHeight(dp(48));
        scroll = findViewById(R.id.main_scroll);
        scroll.setBackground(new AnimatedPageBackground(
                getDrawable(R.drawable.bg_botanical_overlay)));
        headerDateTime = findViewById(R.id.header_datetime);
        accountBadge = findViewById(R.id.account_badge);
        accountBadge.setOnClickListener(view -> showAccountMenu());
        ImageView settingsButton = findViewById(R.id.settings_button);
        settingsButton.setOnClickListener(view -> {
            if ("Settings".equals(activeTab)) closeSettings();
            else openSettings();
        });
        SharedPreferences appUiPrefs = getSharedPreferences(
                DailyReminderScheduler.PREFS, MODE_PRIVATE);
        remindersExpanded = appUiPrefs.getBoolean("settings_expanded", false);
        sessionHistoryExpanded = appUiPrefs.getBoolean(
                "session_history_expanded", false);
        readingFormExpanded = appUiPrefs.getBoolean("reading_form_expanded", false);
        readingHistoryExpanded = appUiPrefs.getBoolean(
                "reading_history_expanded", false);
        settingsHelpExpanded = appUiPrefs.getBoolean(
                "settings_help_expanded", false);
        todayHabitsExpanded = appUiPrefs.getBoolean("today_habits_expanded", false);
        todayComingUpExpanded = appUiPrefs.getBoolean("today_coming_up_expanded", false);
        restoreTimerState();
        lastGardenCycleCompletions = getSharedPreferences(
                TimerAlarmScheduler.PREFS, MODE_PRIVATE).getInt(
                TimerAlarmScheduler.KEY_CYCLE_FOCUS_COMPLETIONS, 0);
        if (getIntent().getBooleanExtra(EXTRA_OPEN_REVIEW, false)) {
            activeTab = "Study";
            studySection = "Progress";
        } else if (getIntent().getBooleanExtra(EXTRA_OPEN_CLOCK, false)) {
            activeTab = "Clock";
            String requestedSection = getIntent().getStringExtra(EXTRA_CLOCK_SECTION);
            if (java.util.Arrays.asList("Alarm", "Timer", "Stopwatch")
                    .contains(requestedSection)) {
                clockSection = requestedSection;
            }
        } else if (getIntent().hasExtra(EXTRA_OPEN_NOTE_ID)) {
            activeTab = "Notes";
            notesMode = "Notes";
            editingNoteId = getIntent().getStringExtra(EXTRA_OPEN_NOTE_ID);
        }
        clockTick.run();
        createNavigation();
        render();
        if (store.isCurriculumMigrationPending()) {
            content.post(this::showCurriculumMigrationPrompt);
        }
    }

    private void showCurriculumMigrationPrompt() {
        if (isFinishing() || !store.isCurriculumMigrationPending()) return;
        new AlertDialog.Builder(this)
                .setTitle("Update your learning path?")
                .setMessage("New topics and subtopics are available. Add them to your current "
                        + "checklists and keep your progress, or reset completed steps in the "
                        + "learning path?")
                .setPositiveButton("Reset path progress", (dialog, which) -> runStoreAction(() -> {
                    store.migrateCurriculum(false);
                    render();
                }))
                .setNegativeButton("Keep progress and add topics", (dialog, which) -> runStoreAction(() -> {
                    store.migrateCurriculum(true);
                    render();
                }))
                .setNeutralButton("Not now", null)
                .show();
    }

    @Override protected void onResume() {
        super.onResume();
        registerCloudNetworkCallback();
        try {
            MultiTimerStore.restoreAlarms(this);
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not restore independent timers", exception);
            Toast.makeText(this, "Some timers could not be restored.",
                    Toast.LENGTH_LONG).show();
        }
        try {
            UserAlarmScheduler.restoreAlarms(this);
        } catch (IOException | RuntimeException exception) {
            Log.e(TAG, "Could not restore user alarms", exception);
            Toast.makeText(this, "Some alarms could not be restored. Check alarm settings.",
                    Toast.LENGTH_LONG).show();
        }
        if (!focusTimerReceiverRegistered) {
            IntentFilter filter = new IntentFilter(FocusTimerActionReceiver.ACTION_STATE_CHANGED);
            ContextCompat.registerReceiver(this, focusTimerStateReceiver, filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED);
            focusTimerReceiverRegistered = true;
        }
        if (headerDateTime != null) {
            handler.removeCallbacks(clockTick);
            clockTick.run();
        }
        if (content != null) {
            DailyReminderScheduler.scheduleAll(this);
            PlanReminderScheduler.scheduleAll(this);
            if (canPostNoteReminders()) NoteReminderScheduler.scheduleAll(this);
            restoreTimerState();
            if ("Study".equals(activeTab) || "Clock".equals(activeTab)
                    || "Today".equals(activeTab)
                    || "Settings".equals(activeTab)) {
                reloadStore();
                render();
            }
            renderGlobalTimerStatus();
            scheduleGlobalTimerUpdates();
        }
        if (startTimerAfterBatterySettings) {
            startTimerAfterBatterySettings = false;
            skipBatteryOptimizationPrompt = true;
            handler.post(this::startTimer);
        }
        if (!autoSyncCheckedThisForeground) {
            autoSyncCheckedThisForeground = true;
            autoSyncCloudProgress();
        }
        cloudSyncIntervalActive = true;
        handler.removeCallbacks(periodicCloudSync);
        handler.postDelayed(periodicCloudSync, AUTO_SYNC_COOLDOWN_MILLIS);
    }

    @Override protected void onPause() {
        if (!editingNoteId.isEmpty()) {
            cancelPendingNoteSave();
            saveNoteEdits();
        }
        autoSyncCheckedThisForeground = false;
        cloudSyncIntervalActive = false;
        handler.removeCallbacks(periodicCloudSync);
        if (cloudNetworkCallbackRegistered) {
            ConnectivityManager connectivityManager =
                    (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (connectivityManager != null) {
                connectivityManager.unregisterNetworkCallback(cloudNetworkCallback);
            }
            cloudNetworkCallbackRegistered = false;
        }
        handler.removeCallbacks(clockTick);
        handler.removeCallbacks(timerTick);
        handler.removeCallbacks(multiClockTick);
        handler.removeCallbacks(topicStudyTimeTick);
        handler.removeCallbacks(globalTimerTick);
        if (focusTimerReceiverRegistered) {
            unregisterReceiver(focusTimerStateReceiver);
            focusTimerReceiverRegistered = false;
        }
        super.onPause();
    }

    private void registerCloudNetworkCallback() {
        if (cloudNetworkCallbackRegistered) return;
        ConnectivityManager connectivityManager =
                (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager == null) return;
        connectivityManager.registerDefaultNetworkCallback(cloudNetworkCallback);
        cloudNetworkCallbackRegistered = true;
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.hasExtra(EXTRA_OPEN_NOTE_ID)) {
            activeTab = "Notes";
            notesMode = "Notes";
            editingNoteId = intent.getStringExtra(EXTRA_OPEN_NOTE_ID);
            pendingNewNote = null;
            resetScrollOnRender = true;
            TabLayout.Tab notes = tabs.getTabAt(java.util.Arrays.asList(TABS).indexOf("Notes"));
            if (notes != null) tabs.selectTab(notes);
            render();
        } else if (intent.getBooleanExtra(EXTRA_OPEN_CLOCK, false)) {
            activeTab = "Clock";
            String requestedSection = intent.getStringExtra(EXTRA_CLOCK_SECTION);
            if (java.util.Arrays.asList("Alarm", "Timer", "Stopwatch")
                    .contains(requestedSection)) {
                clockSection = requestedSection;
            }
            resetScrollOnRender = true;
            TabLayout.Tab clock = tabs.getTabAt(java.util.Arrays.asList(TABS).indexOf("Clock"));
            if (clock != null) tabs.selectTab(clock);
            render();
        } else if (intent.getBooleanExtra(EXTRA_OPEN_REVIEW, false)) {
            activeTab = "Study";
            studySection = "Progress";
            resetScrollOnRender = true;
            TabLayout.Tab study = tabs.getTabAt(java.util.Arrays.asList(TABS).indexOf("Study"));
            if (study != null) tabs.selectTab(study);
            render();
        }
    }

    @Override public void onBackPressed() {
        if (!editingNoteId.isEmpty()) {
            closeNoteEditor();
            return;
        }
        if (alarmEditorVisible) {
            alarmEditorVisible = false;
            editingAlarm = null;
            alarmLabelInput = null;
            alarmEditorSoundValue = null;
            render();
            return;
        }
        if ("Settings".equals(activeTab)) {
            closeSettings();
            return;
        }
        if ("Learn".equals(activeTab) && !editingTopicTimeId.isEmpty()) {
            editingTopicTimeId = "";
            resetScrollOnRender = true;
            render();
            return;
        }
        super.onBackPressed();
    }

    @Override public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startTimer();
        } else if (requestCode == REQUEST_NOTIFICATIONS) {
            Toast.makeText(this, "Allow notifications to see and control your focus timer.",
                    Toast.LENGTH_LONG).show();
        } else if (requestCode == REQUEST_NOTE_NOTIFICATIONS) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (!pendingNoteReminderId.isEmpty() && pendingNoteReminderAt > 0L) {
                    NoteReminderScheduler.schedule(this, pendingNoteReminderId,
                            pendingNoteReminderAt);
                }
                Toast.makeText(this, "Note reminder scheduled.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Allow notifications to receive note reminders.",
                        Toast.LENGTH_LONG).show();
            }
            pendingNoteReminderId = "";
            pendingNoteReminderAt = 0L;
            render();
        } else if (requestCode == REQUEST_REMINDER_NOTIFICATIONS) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (pendingReminderKind != null) {
                    getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE)
                            .edit().putBoolean(reminderEnabledKey(pendingReminderKind), true)
                            .apply();
                    pendingReminderKind = null;
                }
                prepareEnabledReminders();
            } else {
                if (pendingReminderKind != null) {
                    getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE)
                            .edit().putBoolean(reminderEnabledKey(pendingReminderKind), false)
                            .apply();
                    DailyReminderScheduler.scheduleIfEnabled(this, pendingReminderKind);
                    pendingReminderKind = null;
                    render();
                }
                Toast.makeText(this, "Allow notifications so your reminder can show its check-in.",
                        Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQUEST_USER_ALARM_NOTIFICATIONS) {
            Toast.makeText(this, grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED
                    ? "Notifications enabled. Save the alarm to schedule it."
                    : "Allow notifications so alarms and missed-alarm notices can appear.",
                    Toast.LENGTH_LONG).show();
            render();
        } else if (requestCode == REQUEST_PLAN_NOTIFICATIONS) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                PlanReminderScheduler.scheduleAll(this);
                requestExactAlarmAccessIfNeeded();
            } else {
                Toast.makeText(this,
                        "Plan saved. Turn on notifications to get its scheduled reminder.",
                        Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQUEST_WEEKLY_NOTIFICATIONS) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                getSharedPreferences(WeeklyReviewScheduler.PREFS, MODE_PRIVATE).edit()
                        .putBoolean(WeeklyReviewScheduler.KEY_ENABLED, true).apply();
                WeeklyReviewScheduler.scheduleIfEnabled(this);
            } else {
                Toast.makeText(this,
                        "Allow notifications to receive your weekly review reminder.",
                        Toast.LENGTH_LONG).show();
            }
            render();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_NOTE_IMAGE && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            Uri image = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(image,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException exception) {
                Log.w(TAG, "Photo picker did not grant persistent access", exception);
            }
            noteImageUri = image.toString();
            saveNoteEdits();
            render();
        } else if (requestCode == REQUEST_NOTE_VOICE && resultCode == RESULT_OK
                && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(
                    RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty() && noteBodyInput != null) {
                int start = noteBodyInput.getSelectionStart();
                if (start < 0) start = noteBodyInput.length();
                String prefix = start > 0 && !Character.isWhitespace(
                        noteBodyInput.getText().charAt(start - 1)) ? " " : "";
                noteBodyInput.getText().insert(start, prefix + matches.get(0));
            }
        } else if (requestCode == REQUEST_GOOGLE_SIGN_IN) {
            if (resultCode == RESULT_OK && data != null && cloudAuth != null) {
                signInWithGoogleResult(data);
            }
        } else if (requestCode == REQUEST_ALARM_RINGTONE && resultCode == RESULT_OK) {
            Uri sound = data == null ? null
                    : data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            alarmEditorSound = sound == null ? "" : sound.toString();
            if (alarmEditorSoundValue != null) {
                Uri displayed = alarmEditorSound.isEmpty()
                        ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        : Uri.parse(alarmEditorSound);
                alarmEditorSoundValue.setText(getRingtoneTitle(displayed));
            }
        } else if (requestCode == REQUEST_TIMER_RINGTONE && resultCode == RESULT_OK) {
            Uri sound = data == null ? null
                    : data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                    .putString(TimerAlarmScheduler.KEY_SOUND,
                            sound == null ? "" : sound.toString())
                    .apply();
            Toast.makeText(this, "Focus timer sound saved", Toast.LENGTH_SHORT).show();
            if (isFocusClockVisible()) render();
        } else if ((requestCode == REQUEST_MORNING_RINGTONE
                || requestCode == REQUEST_EVENING_RINGTONE) && resultCode == RESULT_OK) {
            Uri sound = data == null ? null
                    : data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            String kind = requestCode == REQUEST_MORNING_RINGTONE
                    ? DailyReminderScheduler.MORNING : DailyReminderScheduler.EVENING;
            String key = DailyReminderScheduler.MORNING.equals(kind)
                    ? DailyReminderScheduler.MORNING_SOUND
                    : DailyReminderScheduler.EVENING_SOUND;
            getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE).edit()
                    .putString(key, sound == null ? "" : sound.toString()).apply();
            Toast.makeText(this, "Reminder sound saved", Toast.LENGTH_SHORT).show();
            if (isFocusClockVisible()) render();
        }
    }

    private void restoreTimerState() {
        android.content.SharedPreferences prefs = getSharedPreferences(
                TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        timerRunning = prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false);
        timerPaused = prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false);
        timerStartMillis = prefs.getLong(TimerAlarmScheduler.KEY_START_MILLIS, 0L);
        timerStartElapsedMillis = prefs.getLong(
                TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, 0L);
        timerSessionStartMillis = prefs.getLong(
                TimerAlarmScheduler.KEY_SESSION_START_MILLIS, timerStartMillis);
        timerEndMillis = prefs.getLong(TimerAlarmScheduler.KEY_END_MILLIS, 0L);
        timerPausedRemainingMillis = prefs.getLong(
                TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L);
        timerDurationSeconds = prefs.getInt(TimerAlarmScheduler.KEY_DURATION_SECONDS, 0);
        timerElapsedSeconds = prefs.getInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0);
        timerElapsedMillis = prefs.getLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS,
                timerElapsedSeconds * 1000L);
        timerLaps.clear();
        String encodedLaps = prefs.getString(TimerAlarmScheduler.KEY_STOPWATCH_LAPS, "");
        if (!encodedLaps.isEmpty()) {
            for (String value : encodedLaps.split(",")) {
                try {
                    timerLaps.add(Long.parseLong(value));
                } catch (NumberFormatException exception) {
                    Log.w(TAG, "Ignoring an invalid saved stopwatch lap", exception);
                }
            }
        }
        timerToken = prefs.getString(TimerAlarmScheduler.KEY_TOKEN, "");
        timerTopicValue = prefs.getString(TimerAlarmScheduler.KEY_TOPIC, "");
        timerTopicIdValue = prefs.getString(TimerAlarmScheduler.KEY_TOPIC_ID, "");
        timerIntentionValue = prefs.getString(TimerAlarmScheduler.KEY_INTENTION, "");
        timerRecapValue = prefs.getString(TimerAlarmScheduler.KEY_RECAP, "");
        timerDistractionsValue = prefs.getString(TimerAlarmScheduler.KEY_DISTRACTIONS, "");
        timerCurriculumStep = prefs.getString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, "");
        timerCycleEnabled = prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false);
        timerCycleBreak = prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false);
        cycleModeSelected = timerCycleEnabled;
        timerStopwatch = prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false);
        stopwatchMode = prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH_MODE, false);
        if (timerRunning && !timerPaused && timerStopwatch) {
            long nowMillis = System.currentTimeMillis();
            long nowElapsedMillis = SystemClock.elapsedRealtime();
            if (timerStartElapsedMillis <= 0L
                    || nowElapsedMillis < timerStartElapsedMillis) {
                timerElapsedMillis = StopwatchTime.elapsedMillis(timerElapsedMillis,
                        timerStartMillis, timerStartElapsedMillis, nowMillis,
                        nowElapsedMillis, true);
                timerElapsedSeconds = (int) Math.min(
                        Integer.MAX_VALUE, timerElapsedMillis / 1000L);
                timerStartMillis = nowMillis;
                timerStartElapsedMillis = nowElapsedMillis;
                prefs.edit()
                        .putLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS, timerElapsedMillis)
                        .putInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, timerElapsedSeconds)
                        .putLong(TimerAlarmScheduler.KEY_START_MILLIS, timerStartMillis)
                        .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS,
                                timerStartElapsedMillis)
                        .apply();
            }
        }
        boolean topicIdStillExists = false;
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (topic.id.equals(timerTopicIdValue)) {
                topicIdStillExists = true;
                break;
            }
        }
        if (!topicIdStillExists) {
            timerTopicIdValue = topicIdForName(timerTopicValue);
            if (timerRunning && !timerTopicIdValue.isEmpty()) {
                prefs.edit().putString(
                        TimerAlarmScheduler.KEY_TOPIC_ID, timerTopicIdValue).apply();
            }
        }
        if (!timerRunning) timerTopicOverridden = false;
        if (timerRunning && !timerPaused && !timerStopwatch && !timerToken.isEmpty()) {
            long dueAt = Math.max(System.currentTimeMillis(), timerEndMillis);
            TimerAlarmScheduler.scheduleTimer(this, dueAt, timerToken);
        }
        FocusTimerNotificationService.sync(this);
    }

    private void reloadStore() {
        try {
            store = new TrackerStore(getFilesDir());
        } catch (IOException exception) {
            Log.e(TAG, "Could not reload tracker data after the focus alarm", exception);
            showError(exception);
        }
    }

    private void createNavigation() {
        tabs.removeAllTabs();
        tabs.setTabTextColors(getColor(R.color.text_secondary),
                getColor(R.color.primary_variant));
        tabs.setTabIconTint(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_selected}, {}},
                new int[]{getColor(R.color.secondary), getColor(R.color.text_secondary)}));
        tabs.setSelectedTabIndicatorColor(getColor(R.color.secondary));
        for (int i = 0; i < TABS.length; i++) {
            TabLayout.Tab tab = tabs.newTab().setText(TABS[i])
                    .setIcon(TAB_ICONS[i]);
            tabs.addTab(tab, false);
        }
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                activeTab = TABS[tab.getPosition()];
                resetScrollOnRender = true;
                render();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        int selected = java.util.Arrays.asList(TABS).indexOf(activeTab);
        if (selected >= 0) tabs.getTabAt(selected).select();
    }

    private void render() {
        updateAccountBadge();
        appHeader.setVisibility(alarmEditorVisible ? View.GONE : View.VISIBLE);
        tabs.setVisibility(alarmEditorVisible ? View.GONE : View.VISIBLE);
        boolean notesScreen = "Notes".equals(activeTab) && !alarmEditorVisible;
        notesSubnav.setVisibility(notesScreen && editingNoteId.isEmpty()
                ? View.VISIBLE : View.GONE);
        notesEditorToolbar.setVisibility(notesScreen && !editingNoteId.isEmpty()
                ? View.VISIBLE : View.GONE);
        MaterialButton[] notesButtons = (MaterialButton[]) notesSubnav.getTag();
        styleModeButton(notesButtons[0], "Notes".equals(notesMode));
        styleModeButton(notesButtons[1], "To-do".equals(notesMode));
        if ("Settings".equals(activeTab)
                && tabs.getSelectedTabPosition() != TabLayout.Tab.INVALID_POSITION) {
            tabs.selectTab(null);
        }
        int previousScroll = scroll.getScrollY();
        boolean resetScroll = resetScrollOnRender;
        resetScrollOnRender = false;
        content.removeAllViews();
        renderGlobalTimerStatus();
        if (alarmEditorVisible) {
            renderAlarmEditor();
        } else {
            switch (activeTab) {
                case "Today": renderToday(); break;
                case "Habits": renderDaily(); break;
                case "Clock": renderClock(); break;
                case "Study": renderStudy(); break;
                case "Learn": renderTopics(); break;
                case "Notes": renderNotes(); break;
                case "Settings": renderSettings(); break;
                default: renderToday();
            }
        }
        notesScreen = "Notes".equals(activeTab) && !alarmEditorVisible;
        notesSubnav.setVisibility(notesScreen && editingNoteId.isEmpty()
                ? View.VISIBLE : View.GONE);
        notesEditorToolbar.setVisibility(notesScreen && !editingNoteId.isEmpty()
                ? View.VISIBLE : View.GONE);
        animateGardenCycleRewardIfNeeded();
        if (resetScroll) {
            scroll.post(() -> scroll.scrollTo(0, 0));
        } else {
            restoreScrollAfterLayout(previousScroll);
        }
        if (isFocusClockVisible() && timerRunning && !timerPaused) {
            handler.removeCallbacks(timerTick);
            handler.post(timerTick);
        } else {
            handler.removeCallbacks(timerTick);
        }
        handler.removeCallbacks(multiClockTick);
        if (("Study".equals(activeTab) || "Clock".equals(activeTab))
                && hasRunningMultiClock()) {
            handler.post(multiClockTick);
        }
        handler.removeCallbacks(topicStudyTimeTick);
        if ("Learn".equals(activeTab) && (hasRunningMultiClock() || timerRunning)) {
            handler.post(topicStudyTimeTick);
        }
        scheduleGlobalTimerUpdates();
    }

    private void renderGlobalTimerStatus() {
        globalTimerTimeViews.clear();
        globalTimerLabel = "";
        String clockId = null;
        if (timerRunning) {
            clockId = "focus";
            globalTimerLabel = timerTopicValue.trim().isEmpty()
                    ? "Focus" : timerTopicValue.trim();
        } else {
            for (MultiTimerStore.Clock clock : MultiTimerStore.getClocks(this)) {
                if (clock.complete) continue;
                clockId = clock.id;
                globalTimerLabel = clock.title;
                break;
            }
        }
        if (clockId == null) {
            headerTimerStatus.setVisibility(View.GONE);
            return;
        }
        headerTimerStatus.setVisibility(View.VISIBLE);
        globalTimerTimeViews.put(clockId, headerTimerStatus);
        updateGlobalTimerStatus();
    }

    private void updateGlobalTimerStatus() {
        if (globalTimerTimeViews.isEmpty()) return;
        long now = System.currentTimeMillis();
        boolean rebuild = false;
        for (Map.Entry<String, TextView> entry : globalTimerTimeViews.entrySet()) {
            String id = entry.getKey();
            String value;
            if ("focus".equals(id)) {
                if (!timerRunning) {
                    rebuild = true;
                    break;
                }
                if (timerStopwatch) {
                    value = formatClock((int) Math.min(Integer.MAX_VALUE,
                            Math.max(0L, activeStopwatchMillis(now) / 1000L)));
                } else {
                    long remaining = timerPaused ? timerPausedRemainingMillis
                            : Math.max(0L, timerEndMillis - now);
                    int seconds = (int) Math.min(Integer.MAX_VALUE,
                            Math.max(0L, (remaining + 999L) / 1000L));
                    value = formatClock(seconds);
                }
            } else {
                MultiTimerStore.Clock clock = MultiTimerStore.find(this, id);
                if (clock == null || clock.complete) {
                    rebuild = true;
                    break;
                }
                long millis = clock.stopwatch
                        ? clock.elapsedMillis(now) : clock.remainingMillis(now);
                value = clock.stopwatch
                        ? formatClock((int) Math.min(Integer.MAX_VALUE,
                                Math.max(0L, millis / 1000L)))
                        : formatClock((int) Math.min(Integer.MAX_VALUE,
                                Math.max(0L, (millis + 999L) / 1000L)));
            }
            String status = globalTimerLabel + " " + value;
            entry.getValue().setText(status);
            entry.getValue().setContentDescription("Open Study: " + status);
        }
        if (rebuild) renderGlobalTimerStatus();
    }

    private boolean hasRunningGlobalClock() {
        return (timerRunning && !timerPaused) || hasRunningMultiClock();
    }

    private void scheduleGlobalTimerUpdates() {
        handler.removeCallbacks(globalTimerTick);
        if (!globalTimerTimeViews.isEmpty() && hasRunningGlobalClock()) {
            handler.post(globalTimerTick);
        }
    }

    private void animateGardenCycleRewardIfNeeded() {
        int completed = getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE)
                .getInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_COMPLETIONS, 0);
        if (completed <= lastGardenCycleCompletions) return;
        if (!"Study".equals(activeTab) || focusSprout == null) return;
        lastGardenCycleCompletions = completed;
        focusSprout.animate().cancel();
        focusSprout.setScaleX(1f);
        focusSprout.setScaleY(1f);
        focusSprout.setTranslationY(0f);
        focusSprout.animate()
                .scaleX(1.16f)
                .scaleY(1.16f)
                .translationY(-dp(4))
                .setDuration(420)
                .withEndAction(() -> focusSprout.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(0f)
                        .setDuration(720)
                        .start())
                .start();
    }

    private void restoreScrollAfterLayout(int scrollY) {
        ViewTreeObserver observer = scroll.getViewTreeObserver();
        observer.addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                ViewTreeObserver currentObserver = scroll.getViewTreeObserver();
                if (currentObserver.isAlive()) {
                    currentObserver.removeOnGlobalLayoutListener(this);
                }
                scroll.scrollTo(0, scrollY);
            }
        });
        scroll.requestLayout();
    }

    private void renderToday() {
        LocalDate today = LocalDate.now();
        pageHeader(greeting() + ",", today.format(
                DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())));
        renderNextTopicNudge();
        renderTimerAlarmControls();

        List<TrackerStore.Habit> habits = store.getHabits();
        List<TrackerStore.Habit> scheduledHabits = store.getHabitsScheduledOn(today);
        Map<String, Boolean> checks = store.getChecks().get(today.toString());
        int completedHabits = 0;
        for (TrackerStore.Habit habit : scheduledHabits) {
            if (checks != null && Boolean.TRUE.equals(checks.get(habit.id))) completedHabits++;
        }

        int targetCount = 0;
        int targetHits = 0;
        int todayStudySeconds = 0;
        for (TrackerStore.TargetEntry entry : store.getTargets()) {
            if (today.toString().equals(entry.date)) {
                targetCount++;
                if ("true".equals(entry.hit)) targetHits++;
            }
        }
        for (TrackerStore.Session session : store.getSessions()) {
            if (today.toString().equals(session.date)) todayStudySeconds += session.durationSeconds;
        }
        for (TrackerStore.ReadingLog reading : store.getReadingTimeEntries()) {
            if (today.toString().equals(reading.date)) {
                todayStudySeconds += reading.durationMinutes * 60;
            }
        }

        LinearLayout summary = addCardBody(content, Color.parseColor(GREEN));
        summary.addView(text("A quick look at today", 15, true));
        LinearLayout firstMetrics = row();
        addMetricTile(firstMetrics, "Habits",
                scheduledHabits.isEmpty() ? "—"
                        : completedHabits + "/" + scheduledHabits.size(), GREEN);
        addMetricTile(firstMetrics, "Study time", todayStudySeconds == 0
                ? "Not yet" : formatDuration(todayStudySeconds), GREEN);
        summary.addView(firstMetrics);
        LinearLayout secondMetrics = row();
        addMetricTile(secondMetrics, "Goals hit",
                targetCount == 0 ? "—" : targetHits + "/" + targetCount, AMBER);
        TrackerMetrics.CurriculumProgress curriculum = TrackerMetrics.curriculum(store);
        addMetricTile(secondMetrics, "Curriculum", String.format(Locale.getDefault(),
                curriculum.totalItems == 0 ? "—" : "%.0f%%", curriculum.percentage()), AMBER);
        summary.addView(secondMetrics);
        if (targetCount == 0) {
            addSecondaryButton(content, "Log a goal result", this::showTargetEntryDialog);
        }
        MaterialButton focusButton = primaryButton();
        focusButton.setText(timerRunning ? "Return to your focus session" : "Start a focus session");
        focusButton.setIcon(getDrawable(R.drawable.ic_tab_sessions));
        focusButton.setIconTint(android.content.res.ColorStateList.valueOf(
                Color.parseColor(BUTTON_DARK)));
        focusButton.setIconSize(dp(20));
        focusButton.setIconPadding(dp(8));
        focusButton.setOnClickListener(view ->
                openClockSection(timerRunning && timerStopwatch ? "Stopwatch" : "Timer"));
        content.addView(focusButton, cardParams());

        renderDailyReminders();

        sectionTitle("Today's habits");
        if (habits.isEmpty()) {
            addHint("No habits yet.");
            addPrimaryButton(content, "Add your first habit", () -> {
                selectTab("Habits");
                content.post(() -> editHabit(null));
            });
        } else if (scheduledHabits.isEmpty()) {
            addHint("No habits today.");
        } else {
            LinearLayout habitProgress = addCardBody(content, Color.parseColor(GREEN));
            TextView progressLabel = text(completedHabits + " of " + scheduledHabits.size()
                    + " habits complete", 13, true);
            habitProgress.addView(progressLabel);
            LinearProgressIndicator progress = new LinearProgressIndicator(this);
            progress.setMax(100);
            progress.setProgress(completedHabits * 100 / scheduledHabits.size());
            progress.setIndicatorColor(Color.parseColor(GREEN));
            progress.setTrackColor(getColor(R.color.outline));
            progress.setTrackCornerRadius(dp(4));
            LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(8));
            progressParams.setMargins(dp(6), dp(2), dp(6), dp(4));
            habitProgress.addView(progress, progressParams);

            LinearLayout habitToggleRow = row();
            MaterialButton habitToggle = outlinedButton();
            stylePageOutlinedButton(habitToggle);
            habitToggle.setText(todayHabitsExpanded ? "Hide habit checkboxes" : "Check habits");
            habitToggle.setOnClickListener(view -> {
                todayHabitsExpanded = !todayHabitsExpanded;
                getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE).edit()
                        .putBoolean("today_habits_expanded", todayHabitsExpanded).apply();
                render();
            });
            habitToggleRow.addView(habitToggle,
                    new LinearLayout.LayoutParams(0, dp(48), 1));
            content.addView(habitToggleRow, cardParams());

            if (todayHabitsExpanded) {
                for (TrackerStore.Habit habit : scheduledHabits) {
                    LinearLayout body = addCardBody(content, Color.parseColor(
                            habit.core ? AMBER : GREEN));
                    CheckBox check = new CheckBox(this);
                    check.setText(habit.name + (habit.core ? "  ·  Core" : ""));
                    styleCheckBox(check);
                    check.setChecked(checks != null
                            && Boolean.TRUE.equals(checks.get(habit.id)));
                    check.setOnCheckedChangeListener((button, checked) -> runStoreAction(() -> {
                        button.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        store.setCheck(habit.id, today.toString(), checked);
                        render();
                    }));
                    body.addView(check);
                }
            }
        }
    }

    private void renderNextTopicNudge() {
        TrackerStore.Topic topic = TrackerMetrics.currentActiveTopic(store);
        if (topic == null) return;
        int completed = 0;
        for (TrackerStore.TopicItem item : topic.items) {
            if (item.done) completed++;
        }
        LinearLayout nudge = addCardBody(content, Color.parseColor(AMBER));
        nudge.addView(text("Next up: " + topic.name + " (" + completed + "/"
                + topic.items.size() + " steps)", 14, true));
        nudge.setFocusable(true);
        nudge.setContentDescription("Open " + topic.name
                + " in the learning path. " + completed + " of "
                + topic.items.size() + " steps complete.");
        nudge.setOnClickListener(view -> {
            expandedTopics.add(topic.id);
            selectTab("Learn");
            content.post(() -> {
                if (!"Learn".equals(activeTab)) return;
                render();
                scroll.post(() -> {
                    for (int i = 0; i < content.getChildCount(); i++) {
                        View child = content.getChildAt(i);
                        if (("topic:" + topic.id).equals(child.getTag())) {
                            scroll.smoothScrollTo(0, child.getTop());
                            break;
                        }
                    }
                });
            });
        });
    }

    private void renderDailyReminders() {
        sectionTitle("Daily reminders");
        android.content.SharedPreferences prefs = getSharedPreferences(
                DailyReminderScheduler.PREFS, MODE_PRIVATE);
        boolean morningEnabled = prefs.getBoolean(
                DailyReminderScheduler.MORNING_ENABLED, false);
        boolean eveningEnabled = prefs.getBoolean(
                DailyReminderScheduler.EVENING_ENABLED, false);
        String morningStatus = reminderStatus(DailyReminderScheduler.MORNING, morningEnabled);
        String eveningStatus = reminderStatus(DailyReminderScheduler.EVENING, eveningEnabled);
        LinearLayout body = addCardBody(content, Color.parseColor(GREEN));
        LinearLayout summary = row();
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_tab_today);
        icon.setColorFilter(Color.parseColor(GREEN));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        iconParams.setMarginEnd(dp(8));
        summary.addView(icon, iconParams);
        LinearLayout status = vertical();
        status.addView(text("A nudge for your day", 15, true));
        addCardHintTo(status, morningStatus + " · " + eveningStatus);
        summary.addView(status, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        MaterialButton settings = miniButton(remindersExpanded ? "Hide" : "Set reminders");
        settings.setTextSize(12);
        settings.setMinHeight(dp(48));
        settings.setContentDescription(remindersExpanded
                ? "Hide daily reminder settings" : "Set up daily reminders");
        settings.setOnClickListener(view -> {
            remindersExpanded = !remindersExpanded;
            prefs.edit().putBoolean("settings_expanded", remindersExpanded).apply();
            render();
        });
        summary.addView(settings);
        body.addView(summary);
        setPressableView(body, "Toggle daily reminder settings");
        body.setOnClickListener(view -> {
            remindersExpanded = !remindersExpanded;
            prefs.edit().putBoolean("settings_expanded", remindersExpanded).apply();
            render();
        });
        if (remindersExpanded) {
            renderDailyReminder(DailyReminderScheduler.MORNING, "Morning plan",
                    "Make a simple plan for the day.", R.drawable.ic_tab_today);
            renderDailyReminder(DailyReminderScheduler.EVENING, "Evening check-in",
                    "Notice what you managed to get done.", R.drawable.ic_tab_reviews);
        }
    }

    private String reminderStatus(String kind, boolean enabled) {
        String label = DailyReminderScheduler.MORNING.equals(kind) ? "Morning" : "Evening";
        if (!enabled) return label + " off";
        LocalTime time = DailyReminderScheduler.getTime(this, kind);
        return label + " " + time.format(DateTimeFormatter.ofPattern(
                DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a", Locale.getDefault()));
    }

    private void renderDailyReminder(String kind, String title, String detail, int icon) {
        boolean morning = DailyReminderScheduler.MORNING.equals(kind);
        String enabledKey = morning ? DailyReminderScheduler.MORNING_ENABLED
                : DailyReminderScheduler.EVENING_ENABLED;
        String timeKey = morning ? DailyReminderScheduler.MORNING_TIME
                : DailyReminderScheduler.EVENING_TIME;
        String soundKey = morning ? DailyReminderScheduler.MORNING_SOUND
                : DailyReminderScheduler.EVENING_SOUND;
        android.content.SharedPreferences prefs = getSharedPreferences(
                DailyReminderScheduler.PREFS, MODE_PRIVATE);
        boolean enabled = prefs.getBoolean(enabledKey, false);

        LinearLayout body = addCardBody(content, Color.parseColor(morning ? GREEN : AMBER));
        LinearLayout topRow = row();
        ImageView reminderIcon = new ImageView(this);
        reminderIcon.setImageResource(icon);
        reminderIcon.setColorFilter(Color.parseColor(morning ? GREEN : AMBER));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        iconParams.setMarginEnd(dp(8));
        topRow.addView(reminderIcon, iconParams);

        LinearLayout titleBlock = vertical();
        titleBlock.addView(text(title, 15, true));
        addCardHintTo(titleBlock, detail);
        topRow.addView(titleBlock, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        CheckBox toggle = new CheckBox(this);
        styleCheckBox(toggle);
        toggle.setChecked(enabled);
        toggle.setContentDescription((enabled ? "Turn off " : "Turn on ") + title);
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                pendingReminderKind = kind;
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQUEST_REMINDER_NOTIFICATIONS);
                return;
            }
            if (checked && !AlarmSoundService.notificationsAvailable(this)) {
                new AlertDialog.Builder(this)
                        .setTitle("Turn on notifications")
                        .setMessage("Daily reminders need notifications so you can dismiss or snooze them.")
                        .setNegativeButton("Not now", null)
                        .setPositiveButton("Open settings", (dialog, which) ->
                                openAlarmNotificationSettings())
                        .show();
                button.setChecked(false);
                return;
            }
            prefs.edit().putBoolean(enabledKey, checked).apply();
            if (checked) {
                prepareEnabledReminders();
            } else {
                DailyReminderScheduler.scheduleIfEnabled(this, kind);
            }
            render();
        });
        topRow.addView(toggle);
        body.addView(topRow);

        LinearLayout actions = row();
        LocalTime time = DailyReminderScheduler.getTime(this, kind);
        MaterialButton timeButton = outlinedButton();
        timeButton.setText(time.format(DateTimeFormatter.ofPattern(
                DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a", Locale.getDefault())));
        timeButton.setContentDescription("Set " + title + " time");
        timeButton.setOnClickListener(view -> new TimePickerDialog(this,
                (picker, hour, minute) -> {
                    String formatted = String.format(Locale.ROOT, "%02d:%02d", hour, minute);
                    prefs.edit().putString(timeKey, formatted).apply();
                    DailyReminderScheduler.scheduleIfEnabled(this, kind);
                    if (prefs.getBoolean(enabledKey, false)) prepareEnabledReminders();
                    render();
                }, time.getHour(), time.getMinute(), DateFormat.is24HourFormat(this)).show());
        actions.addView(timeButton);

        Uri savedSound = null;
        String soundValue = prefs.getString(soundKey, "");
        if (!soundValue.isEmpty()) {
            try {
                savedSound = Uri.parse(soundValue);
            } catch (RuntimeException exception) {
                Log.e(TAG, "Invalid saved " + kind + " reminder sound URI", exception);
            }
        }
        Uri defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        Uri displayedSound = savedSound == null ? defaultSound : savedSound;
        Uri chosenSound = savedSound;
        String soundLabel = "Sound: " + getRingtoneTitle(displayedSound);
        MaterialButton soundButton = outlinedButton();
        soundButton.setText(soundLabel);
        soundButton.setOnClickListener(view -> chooseReminderSound(kind, chosenSound));
        LinearLayout.LayoutParams soundParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        soundParams.setMarginStart(dp(8));
        actions.addView(soundButton, soundParams);
        body.addView(actions);
    }

    private String getRingtoneTitle(Uri sound) {
        if (sound == null) return "Device alarm";
        try {
            android.media.Ringtone ringtone = RingtoneManager.getRingtone(this, sound);
            if (ringtone == null) return "Device alarm";
            String title = ringtone.getTitle(this);
            return title == null || title.trim().isEmpty() ? "Device alarm" : title;
        } catch (RuntimeException exception) {
            Log.e(TAG, "Could not read the selected reminder sound", exception);
            return "Device alarm";
        }
    }

    private void chooseReminderSound(String kind, Uri currentSound) {
        Intent picker = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentSound);
        try {
            startActivityForResult(picker,
                    DailyReminderScheduler.MORNING.equals(kind)
                            ? REQUEST_MORNING_RINGTONE : REQUEST_EVENING_RINGTONE);
        } catch (android.content.ActivityNotFoundException exception) {
            Log.e(TAG, "No system ringtone picker is available", exception);
            Toast.makeText(this, "This device doesn't provide a ringtone picker.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void chooseTimerSound(Uri currentSound) {
        Intent picker = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentSound);
        try {
            startActivityForResult(picker, REQUEST_TIMER_RINGTONE);
        } catch (android.content.ActivityNotFoundException exception) {
            Log.e(TAG, "No system ringtone picker is available", exception);
            Toast.makeText(this, "This device doesn't provide a ringtone picker.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void prepareEnabledReminders() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_REMINDER_NOTIFICATIONS);
            return;
        }
        requestExactAlarmAccessIfNeeded();
        DailyReminderScheduler.scheduleAll(this);
    }

    private void requestExactAlarmAccessIfNeeded() {
        AlarmManager manager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && manager != null && !manager.canScheduleExactAlarms()) {
            try {
                Intent settings = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName()));
                startActivity(settings);
                Toast.makeText(this, "Allow exact alarms for reminders at the chosen time.",
                        Toast.LENGTH_LONG).show();
            } catch (RuntimeException exception) {
                Log.e(TAG, "Could not open exact alarm settings", exception);
                Toast.makeText(this, "Reminders are set, but may arrive a little late.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void renderStreakHighlights() {
        List<TrackerStore.Habit> coreHabits = new ArrayList<>();
        for (TrackerStore.Habit habit : store.getHabits()) {
            if (habit.core) coreHabits.add(habit);
        }
        if (coreHabits.isEmpty()) return;

        sectionTitle("A little momentum");
        int visibleCount = showAllTodayStreaks ? coreHabits.size()
                : Math.min(1, coreHabits.size());
        for (int i = 0; i < visibleCount; i++) {
            TrackerStore.Habit habit = coreHabits.get(i);
            TrackerMetrics.Streak streak = TrackerMetrics.streak(
                    store, habit.id, LocalDate.now());
            LinearLayout body = addCardBody(content, Color.parseColor(AMBER));
            LinearLayout streakRow = row();
            TextView value = text(Integer.toString(streak.current), 36, true);
            value.setTextColor(Color.parseColor(AMBER));
            streakRow.addView(value);
            ImageView flame = new ImageView(this);
            flame.setImageResource(R.drawable.ic_tab_streaks);
            flame.setColorFilter(Color.parseColor(AMBER));
            flame.setContentDescription("Streak");
            LinearLayout.LayoutParams flameParams = new LinearLayout.LayoutParams(dp(28), dp(28));
            flameParams.setMarginStart(dp(5));
            streakRow.addView(flame, flameParams);
            TextView label = text("day" + (streak.current == 1 ? "" : "s")
                    + " in a row · " + habit.name, 14, true);
            streakRow.addView(label);
            body.addView(streakRow);
            addCardHintTo(body, streak.current > 0
                    ? "Your best is " + streak.longest + " days. Keep it gentle and steady."
                    : "A fresh start counts. Check this habit off whenever you're ready.");
        }
        if (coreHabits.size() > 3) {
            MaterialButton moreStreaks = outlinedButton();
            stylePageOutlinedButton(moreStreaks);
            moreStreaks.setText(showAllTodayStreaks
                    ? "Show fewer streaks" : "See all " + coreHabits.size() + " core streaks");
            moreStreaks.setOnClickListener(view -> {
                showAllTodayStreaks = !showAllTodayStreaks;
                render();
            });
            content.addView(moreStreaks, cardParams());
        }
    }

    private void renderComingUp(LocalDate today) {
        sectionTitle("Coming up");
        MaterialButton comingUpToggle = outlinedButton();
        stylePageOutlinedButton(comingUpToggle);
        comingUpToggle.setText(todayComingUpExpanded ? "Hide coming days" : "Show coming days");
        comingUpToggle.setOnClickListener(view -> {
            todayComingUpExpanded = !todayComingUpExpanded;
            getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE).edit()
                    .putBoolean("today_coming_up_expanded", todayComingUpExpanded).apply();
            render();
        });
        content.addView(comingUpToggle, cardParams());
        if (!todayComingUpExpanded) return;
        LinearLayout dates = row();
        for (int i = 1; i <= 3; i++) {
            LocalDate day = today.plusDays(i);
            int count = 0;
            for (TrackerStore.PlanItem plan : store.getPlans()) {
                if (day.toString().equals(plan.date)) count++;
            }
            String label = day.getDayOfWeek().getDisplayName(
                    java.time.format.TextStyle.SHORT, Locale.getDefault())
                    + "\n" + day.getDayOfMonth()
                    + (count == 0 ? "\nPlan" : "\n" + count + " planned");
            MaterialButton dayButton = outlinedButton();
            dayButton.setText(label);
            dayButton.setTextSize(12);
            stylePageOutlinedButton(dayButton);
            dayButton.setMinHeight(dp(56));
            dayButton.setInsetTop(0);
            dayButton.setInsetBottom(0);
            dayButton.setPadding(dp(4), dp(3), dp(4), dp(3));
            dayButton.setOnClickListener(view -> {
                habitDate = day;
                selectTab("Habits");
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, dp(56), 1);
            params.setMargins(dp(3), 0, dp(3), 0);
            dates.addView(dayButton, params);
        }
        content.addView(dates, cardParams());
    }

    private void renderPlanItems(LinearLayout parent, LocalDate day) {
        List<TrackerStore.PlanItem> plans = new ArrayList<>();
        String normalizedPlanSearch = planSearch.trim().toLowerCase(Locale.ROOT);
        for (TrackerStore.PlanItem plan : store.getPlans()) {
            if (!plan.occursOn(day)) continue;
            if (!normalizedPlanSearch.isEmpty()
                    && !plan.text.toLowerCase(Locale.ROOT).contains(normalizedPlanSearch)) continue;
            plans.add(plan);
        }
        Collections.sort(plans, (first, second) -> {
            if (first.time.isEmpty()) return second.time.isEmpty() ? 0 : 1;
            if (second.time.isEmpty()) return -1;
            return first.time.compareTo(second.time);
        });
        if (plans.isEmpty()) {
            addHintTo(parent, planSearch.isEmpty()
                    ? "No plans yet. Add one small thing you'd like to make time for."
                    : "No plans match this search.");
            return;
        }
        for (TrackerStore.PlanItem plan : plans) {
            boolean planDone = plan.isDoneOn(day);
            LinearLayout body = addCardBody(parent, Color.parseColor(
                    planDone ? MUTED : GREEN));
            LinearLayout planRow = row();
            CheckBox done = new CheckBox(this);
            styleCheckBox(done);
            done.setChecked(planDone);
            done.setEnabled(!day.isAfter(LocalDate.now()));
            done.setContentDescription("Mark " + plan.text + " complete");
            done.setOnCheckedChangeListener((button, checked) -> runStoreAction(() -> {
                store.setPlanDone(plan.id, day, checked);
                if (checked && plan.repeatDaysMask == 0) {
                    PlanReminderScheduler.cancelPlan(this, plan.id);
                }
                else {
                    for (TrackerStore.PlanItem item : store.getPlans()) {
                        if (plan.id.equals(item.id)) {
                            PlanReminderScheduler.schedulePlan(this, item);
                            break;
                        }
                    }
                }
                render();
            }));
            planRow.addView(done);
            LinearLayout details = vertical();
            TextView title = text(plan.text, 14, true);
            if (planDone) title.setPaintFlags(
                    title.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            details.addView(title);
            if (!plan.time.isEmpty()) {
                DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern(
                        "h:mm a", Locale.getDefault());
                String range = LocalTime.parse(plan.time).format(timeFormat);
                if (plan.endTime != null && !plan.endTime.isEmpty()) {
                    range += " – " + LocalTime.parse(plan.endTime).format(timeFormat);
                }
                addCardHintTo(details, range);
            }
            if (plan.repeatDaysMask != 0) {
                String[] weekdays = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
                List<String> repeats = new ArrayList<>();
                for (int i = 0; i < weekdays.length; i++) {
                    if ((plan.repeatDaysMask & (1 << i)) != 0) repeats.add(weekdays[i]);
                }
                addCardHintTo(details, "Repeats " + android.text.TextUtils.join(", ", repeats));
            }
            planRow.addView(details, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            FrameLayout more = iconActionButton(
                    R.drawable.ic_action_more, "More plan actions", dp(48), dp(48));
            more.setOnClickListener(view -> {
                PopupMenu menu = new PopupMenu(this, more);
                menu.getMenu().add(day.isBefore(LocalDate.now()) ? "Reschedule" : "Edit");
                menu.getMenu().add("Remove");
                menu.setOnMenuItemClickListener(item -> {
                    if ("Edit".contentEquals(item.getTitle())
                            || "Reschedule".contentEquals(item.getTitle())) openPlanDialog(plan, day);
                    else new AlertDialog.Builder(this).setTitle("Remove this plan?")
                            .setMessage(plan.text).setNegativeButton("Keep", null)
                            .setPositiveButton("Remove", (dialog, which) ->
                                    runStoreAction(() -> {
                                        TrackerStore.PlanItem removed = new TrackerStore.PlanItem(
                                                plan.id, plan.date, plan.time, plan.endTime,
                                                plan.text, plan.done, plan.repeatDaysMask);
                                        removed.priority = plan.priority;
                                        removed.completedDates.addAll(plan.completedDates);
                                        store.deletePlan(plan.id);
                                        PlanReminderScheduler.cancelPlan(this, plan.id);
                                        render();
                                        Snackbar.make(content, "Plan removed", Snackbar.LENGTH_LONG)
                                                .setAction("Undo", undoView -> runStoreAction(() -> {
                                                    store.restorePlan(removed);
                                                    PlanReminderScheduler.schedulePlan(this, removed);
                                                    render();
                                                })).show();
                                    })).show();
                    return true;
                });
                menu.show();
            });
            LinearLayout.LayoutParams moreParams = new LinearLayout.LayoutParams(dp(48), dp(48));
            moreParams.setMarginStart(dp(8));
            planRow.addView(more, moreParams);
            body.addView(planRow);
        }
    }

    private void openPlanDialog(TrackerStore.PlanItem existing, LocalDate day) {
        LocalDate plannedDate = existing == null ? day
                : existing.repeatDaysMask != 0 ? day : safeDate(existing.date);
        if (plannedDate == null) return;
        final LocalDate planDay = existing != null && existing.repeatDaysMask == 0
                && plannedDate.isBefore(LocalDate.now())
                ? LocalDate.now() : plannedDate;
        LinearLayout form = vertical();
        form.addView(text("Planned for " + planDay.format(DateTimeFormatter.ofPattern(
                "EEEE, MMMM d", Locale.getDefault())), 13, true));
        EditText title = input("What would you like to do?", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText time = input("Start time (optional)", InputType.TYPE_CLASS_DATETIME);
        makeTimePicker(time, "Plan start time");
        EditText endTime = input("End time", InputType.TYPE_CLASS_DATETIME);
        makeTimePicker(endTime, "Plan end time");
        TextView reminderHint = text("Set both times to reserve a time block and get a reminder at its start.",
                11, false);
        reminderHint.setTextColor(Color.parseColor(MUTED));
        CheckBox repeatWeekly = new CheckBox(this);
        repeatWeekly.setText("Repeat weekly");
        styleCheckBox(repeatWeekly);
        LinearLayout weekdays = row();
        weekdays.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView weekdayScroll = new HorizontalScrollView(this);
        weekdayScroll.setHorizontalScrollBarEnabled(false);
        weekdayScroll.addView(weekdays, new HorizontalScrollView.LayoutParams(
                HorizontalScrollView.LayoutParams.WRAP_CONTENT,
                HorizontalScrollView.LayoutParams.WRAP_CONTENT));
        CheckBox[] weekdayChecks = new CheckBox[7];
        String[] dayLabels = {"M", "T", "W", "T", "F", "S", "S"};
        String[] dayNames = {"Monday", "Tuesday", "Wednesday", "Thursday",
                "Friday", "Saturday", "Sunday"};
        for (int i = 0; i < weekdayChecks.length; i++) {
            CheckBox check = new CheckBox(this);
            check.setText(dayLabels[i]);
            check.setGravity(Gravity.CENTER);
            check.setContentDescription(dayNames[i]);
            styleCheckBox(check);
            if (existing != null && (existing.repeatDaysMask & (1 << i)) != 0) {
                check.setChecked(true);
            }
            weekdayChecks[i] = check;
            weekdays.addView(check, new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        if (existing != null) {
            title.setText(existing.text);
            time.setText(existing.time);
            endTime.setText(existing.endTime);
            repeatWeekly.setChecked(existing.repeatDaysMask != 0);
        }
        weekdayScroll.setVisibility(repeatWeekly.isChecked() ? View.VISIBLE : View.GONE);
        repeatWeekly.setOnCheckedChangeListener((button, checked) ->
                weekdayScroll.setVisibility(checked ? View.VISIBLE : View.GONE));
        form.addView(title);
        addFieldLabel(form, "START");
        form.addView(time);
        addFieldLabel(form, "END");
        form.addView(endTime);
        form.addView(reminderHint);
        form.addView(repeatWeekly);
        form.addView(weekdayScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));
        CheckBox highPriority = new CheckBox(this);
        highPriority.setText("High priority");
        styleCheckBox(highPriority);
        if (existing != null) highPriority.setChecked(existing.priority == 2);
        form.addView(highPriority);
        styleDialogContent(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add to your plan" : "Edit plan")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(existing == null ? "Add plan" : "Save", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String text = title.getText().toString().trim();
                    if (text.isEmpty()) {
                        title.setError("Add a short plan");
                        return;
                    }
                    String timeValue = time.getText().toString().trim();
                    if (!timeValue.isEmpty()) {
                        try {
                            timeValue = LocalTime.parse(timeValue).toString();
                        } catch (RuntimeException exception) {
                            time.setError("Use 24-hour time, such as 14:30");
                            return;
                        }
                    }
                    String endTimeValue = endTime.getText().toString().trim();
                    if (!endTimeValue.isEmpty()) {
                        try {
                            endTimeValue = LocalTime.parse(endTimeValue).toString();
                        } catch (RuntimeException exception) {
                            endTime.setError("Use 24-hour time, such as 15:30");
                            return;
                        }
                    }
                    if (timeValue.isEmpty() != endTimeValue.isEmpty()) {
                        endTime.setError("Enter both times, or leave both blank");
                        return;
                    }
                    if (!timeValue.isEmpty()
                            && !LocalTime.parse(endTimeValue).isAfter(LocalTime.parse(timeValue))) {
                        endTime.setError("End time must be later than start time");
                        return;
                    }
                    if (!timeValue.isEmpty() && planDay.equals(LocalDate.now())
                            && (existing == null || !existing.time.equals(timeValue))) {
                        try {
                            if (!LocalTime.parse(timeValue).isAfter(LocalTime.now())) {
                                time.setError("Choose a future time today, or plan for another day");
                                return;
                            }
                        } catch (RuntimeException exception) {
                            time.setError("Use a valid time");
                            return;
                        }
                    }
                    String finalTime = timeValue;
                    String finalEndTime = endTimeValue;
                    int repeatMask = 0;
                    if (repeatWeekly.isChecked()) {
                        for (int i = 0; i < weekdayChecks.length; i++) {
                            if (weekdayChecks[i].isChecked()) repeatMask |= 1 << i;
                        }
                        if (repeatMask == 0) {
                            Toast.makeText(this, "Choose at least one weekday.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                    }
                    int finalRepeatMask = repeatMask;
                    int finalPriority = highPriority.isChecked() ? 2 : 1;
                    runStoreAction(() -> {
                        if (planDay.isBefore(LocalDate.now())) {
                            title.setError("Plans can only be saved for today or a future day");
                            return;
                        }
                        if (existing == null) {
                            store.addPlan(planDay.toString(), finalTime, finalEndTime,
                                    text, finalRepeatMask, finalPriority);
                            TrackerStore.PlanItem saved = store.getPlans().get(
                                    store.getPlans().size() - 1);
                            PlanReminderScheduler.schedulePlan(this, saved);
                        } else {
                            PlanReminderScheduler.cancelPlan(this, existing.id);
                            store.updatePlan(existing.id, planDay.toString(), finalTime,
                                    finalEndTime, text, finalRepeatMask, finalPriority);
                            for (TrackerStore.PlanItem plan : store.getPlans()) {
                                if (existing.id.equals(plan.id)) {
                                    PlanReminderScheduler.schedulePlan(this, plan);
                                    break;
                                }
                            }
                        }
                        if (!finalTime.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                != PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                                    REQUEST_PLAN_NOTIFICATIONS);
                        } else if (!finalTime.isEmpty()) {
                            requestExactAlarmAccessIfNeeded();
                        }
                        render();
                        dialog.dismiss();
                    });
                }));
        dialog.show();
    }

    private String greeting() {
        int hour = LocalTime.now().getHour();
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }

    private void selectTab(String tabName) {
        int position = java.util.Arrays.asList(TABS).indexOf(tabName);
        if (position >= 0 && tabs.getSelectedTabPosition() != position) {
            tabs.selectTab(tabs.getTabAt(position));
        }
    }

    private void renderDaily() {
        TextView heading = text("Habits", 22, true);
        heading.setPadding(dp(4), dp(8), dp(4), dp(1));
        content.addView(heading);
        TextView subtitle = text(
                "Keep a simple routine. Plan for today or choose a day ahead.", 13, false);
        subtitle.setTextColor(Color.parseColor(PAGE_MUTED));
        subtitle.setPadding(dp(4), 0, dp(4), dp(8));
        content.addView(subtitle);
        LinearLayout dateControls = row();
        MaterialButton previousDay = outlinedButton();
        previousDay.setIcon(getDrawable(R.drawable.ic_action_chevron_left));
        previousDay.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        previousDay.setContentDescription("Previous day");
        previousDay.setEnabled(true);
        dateControls.addView(previousDay, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout.LayoutParams previousDayParams =
                (LinearLayout.LayoutParams) previousDay.getLayoutParams();
        previousDayParams.setMargins(0, 0, dp(4), 0);
        previousDay.setLayoutParams(previousDayParams);
        previousDay.setOnClickListener(view -> {
            habitDate = habitDate.minusDays(1);
            render();
        });
        MaterialButton dateButton = outlinedButton();
        dateButton.setText(habitDate.equals(LocalDate.now()) ? "Today"
                : habitDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())));
        LinearLayout.LayoutParams dateButtonParams = new LinearLayout.LayoutParams(0, dp(48), 1);
        dateButtonParams.setMargins(dp(4), 0, dp(4), 0);
        dateControls.addView(dateButton, dateButtonParams);
        dateButton.setOnClickListener(view -> {
            DatePickerDialog picker = new DatePickerDialog(this,
                (DatePicker selected, int year, int month, int day) -> {
                    habitDate = LocalDate.of(year, month + 1, day);
                    render();
                }, habitDate.getYear(), habitDate.getMonthValue() - 1, habitDate.getDayOfMonth());
            picker.getDatePicker().setMaxDate(LocalDate.now().atStartOfDay(ZoneId.systemDefault())
                    .toInstant().toEpochMilli());
            picker.show();
        });
        MaterialButton nextDay = outlinedButton();
        nextDay.setIcon(getDrawable(R.drawable.ic_action_chevron_right));
        nextDay.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        nextDay.setContentDescription("Next day");
        nextDay.setEnabled(true);
        dateControls.addView(nextDay, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout.LayoutParams nextDayParams =
                (LinearLayout.LayoutParams) nextDay.getLayoutParams();
        nextDayParams.setMargins(dp(4), 0, 0, 0);
        nextDay.setLayoutParams(nextDayParams);
        nextDay.setOnClickListener(view -> {
            habitDate = habitDate.plusDays(1);
            render();
        });
        LinearLayout dateCard = addCardBody(content, Color.parseColor(GREEN), false);
        setDailyCardMargins(dateCard, 4, 8);
        dateCard.addView(dateControls);
        MaterialButton daySchedule = outlinedButton();
        stylePageOutlinedButton(daySchedule);
        boolean hasDateOverride = store.hasHabitScheduleOverride(habitDate);
        daySchedule.setText(hasDateOverride
                ? "Edit this date's custom schedule"
                : "Set a custom schedule for this date");
        daySchedule.setOnClickListener(view -> showHabitScheduleOverrideDialog(habitDate));
        content.addView(daySchedule, cardParams());
        addHint(hasDateOverride
                ? "Custom schedule · replaces the weekday plan for this date. Reset it in the editor."
                : "Using the weekly weekday schedule. A custom schedule here affects only this date.");

        List<TrackerStore.Habit> habits = store.getHabits();
        List<TrackerStore.Habit> scheduledHabits = store.getHabitsScheduledOn(habitDate);
        Map<String, Boolean> values = store.getChecks().get(habitDate.toString());
        int completed = 0;
        if (values != null) {
            for (TrackerStore.Habit habit : scheduledHabits) {
                if (Boolean.TRUE.equals(values.get(habit.id))) completed++;
            }
        }
        LinearLayout summary = addCardBody(content, Color.parseColor(GREEN), false);
        setDailyCardMargins(summary, 0, 8);
        boolean isPastDate = habitDate.isBefore(LocalDate.now());
        TextView summaryTitle = text(habitDate.equals(LocalDate.now()) ? "Today's check-in"
                : isPastDate ? "Missed-day check-in"
                : "Plan for " + habitDate.format(DateTimeFormatter.ofPattern(
                "EEEE, MMM d", Locale.getDefault())), 18, true);
        summary.addView(summaryTitle);
        TextView summaryDetail = text(habits.isEmpty() ? "Add a few habits to get started."
                : scheduledHabits.isEmpty() ? "No habits scheduled for this day."
                : habitDate.isAfter(LocalDate.now())
                ? scheduledHabits.size() + " habits to keep in mind"
                : completed + " of " + scheduledHabits.size() + " habits complete", 15, true);
        summary.addView(summaryDetail);
        if (!scheduledHabits.isEmpty() && !habitDate.isAfter(LocalDate.now())) {
            LinearProgressIndicator progress = new LinearProgressIndicator(this);
            progress.setMax(100);
            progress.setProgress(completed * 100 / scheduledHabits.size());
            progress.setIndicatorColor(Color.parseColor(GREEN));
            progress.setTrackColor(getColor(R.color.outline));
            progress.setTrackCornerRadius(dp(4));
            summary.addView(progress, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(8)));
        }
        addDailySectionTitle(habitDate.equals(LocalDate.now()) ? "Your habits"
                : habitDate.isBefore(LocalDate.now()) ? "Restore missed check-ins" : "Your plan");
        if (habits.isEmpty()) {
            renderEmptyHabitsState();
        } else if (scheduledHabits.isEmpty()) {
            addHint("No habits today.");
        }
        if (!habits.isEmpty()) {
            LinearLayout habitFilter = row();
            MaterialButton scheduledFilter = miniButton("Scheduled");
            MaterialButton allFilter = miniButton("All habits");
            styleModeButton(scheduledFilter, !showAllHabitsForDay);
            styleModeButton(allFilter, showAllHabitsForDay);
            scheduledFilter.setOnClickListener(view -> {
                showAllHabitsForDay = false;
                render();
            });
            allFilter.setOnClickListener(view -> {
                showAllHabitsForDay = true;
                render();
            });
            habitFilter.addView(scheduledFilter,
                    new LinearLayout.LayoutParams(0, dp(40), 1));
            LinearLayout.LayoutParams allParams =
                    new LinearLayout.LayoutParams(0, dp(40), 1);
            allParams.setMarginStart(dp(6));
            habitFilter.addView(allFilter, allParams);
            content.addView(habitFilter, cardParams());
        }
        EditText habitSearchField = input("Search habits", InputType.TYPE_CLASS_TEXT);
        habitSearchField.setText(habitSearch);
        habitSearchField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        android.graphics.drawable.Drawable searchIcon =
                getDrawable(R.drawable.ic_action_search).mutate();
        searchIcon.setTint(Color.parseColor(MUTED));
        habitSearchField.setCompoundDrawablesRelativeWithIntrinsicBounds(
                null, null, searchIcon, null);
        habitSearchField.setCompoundDrawablePadding(dp(8));
        habitSearchField.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER) {
                habitSearch = habitSearchField.getText().toString().trim();
                habitSearchField.clearFocus();
                render();
                return true;
            }
            return false;
        });
        habitSearchField.setOnTouchListener((view, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_UP) {
                android.graphics.drawable.Drawable endIcon =
                        habitSearchField.getCompoundDrawablesRelative()[2];
                if (endIcon != null && event.getX() >= habitSearchField.getWidth()
                        - habitSearchField.getPaddingEnd() - endIcon.getBounds().width()) {
                    habitSearch = habitSearchField.getText().toString().trim();
                    habitSearchField.clearFocus();
                    render();
                    return true;
                }
            }
            return false;
        });
        LinearLayout habitSearchRow = row();
        habitSearchRow.addView(habitSearchField, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));
        content.addView(habitSearchRow, cardParams());
        List<TrackerStore.Habit> displayedHabits =
                showAllHabitsForDay ? habits : scheduledHabits;
        habitSearchRow.setVisibility(displayedHabits.isEmpty() ? View.GONE : View.VISIBLE);
        if (!displayedHabits.isEmpty()) {
            if (habitDate.isAfter(LocalDate.now())) {
            }
            String normalizedHabitSearch = habitSearch.trim().toLowerCase(Locale.ROOT);
            int visibleHabits = 0;
            for (TrackerStore.Habit habit : displayedHabits) {
                if (!normalizedHabitSearch.isEmpty()
                        && !habit.name.toLowerCase(Locale.ROOT).contains(normalizedHabitSearch)) continue;
                visibleHabits++;
                LinearLayout body = addCardBody(content, Color.parseColor(
                        habit.core ? AMBER : GREEN));
                LinearLayout habitRow = row();
                CheckBox check = new CheckBox(this);
                check.setText(habit.name);
                styleCheckBox(check);
                check.setChecked(values != null && Boolean.TRUE.equals(values.get(habit.id)));
                boolean scheduledToday = store.isHabitScheduledOn(habit, habitDate);
                check.setEnabled(!habitDate.isAfter(LocalDate.now()) && scheduledToday);
                if (!scheduledToday) check.setText(habit.name + " · Rest day");
                check.setOnCheckedChangeListener((button, checked) -> runStoreAction(() -> {
                    if (!habitDate.isAfter(LocalDate.now())) {
                        button.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        store.setCheck(habit.id, habitDate.toString(), checked);
                        render();
                    }
                }));
                habitRow.addView(check, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                if (habit.core) {
                    TextView core = text("Core", 10, true);
                    core.setTextColor(Color.parseColor(AMBER));
                    habitRow.addView(core);
                }
                setPressableView(habitRow, "Edit " + habit.name);
                habitRow.setOnClickListener(view -> editHabit(habit));
                body.addView(habitRow);
            }
            if (visibleHabits == 0) addHint("No matches.");
        }
        if (!habits.isEmpty()) addPrimaryButton(content, "Add habit", () -> editHabit(null));

        renderDailyLog();

        List<TrackerStore.Habit> archivedHabits = store.getArchivedHabits();
        if (!archivedHabits.isEmpty()) {
            sectionTitle("Archived habits");
            for (TrackerStore.Habit archived : archivedHabits) {
                MaterialButton restore = outlinedButton();
                stylePageOutlinedButton(restore);
                restore.setText("Restore " + archived.name);
                restore.setOnClickListener(view -> runStoreAction(() -> {
                    store.updateHabit(archived.id, archived.name, archived.core,
                            false, archived.scheduleMask);
                    render();
                }));
                content.addView(restore, cardParams());
            }
        }

    }

    private void renderDailyLog() {
        addDailySectionTitle("Daily log");
        if (habitDate.isAfter(LocalDate.now())) {
            LinearLayout notice = dailyLogCard();
            TextView hint = text(
                    "Daily reflections and study comparisons can be logged once the day arrives.",
                    13, false);
            hint.setTextColor(Color.parseColor(PAGE_MUTED));
            notice.addView(hint);
            return;
        }
        String date = habitDate.toString();
        LinearLayout card = dailyLogCard();
        TextView cardTitle = text("A note about your day", 16, true);
        cardTitle.setPadding(0, 0, 0, dp(2));
        card.addView(cardTitle);
        TextView dateLabel = text(habitDate.format(DateTimeFormatter.ofPattern(
                "EEE, MMM d", Locale.getDefault())), 12, false);
        dateLabel.setTextColor(Color.parseColor(PAGE_MUTED));
        dateLabel.setPadding(0, 0, 0, dp(12));
        card.addView(dateLabel);

        String[] comparisonLabels = {
                "Not compared", "Less study than yesterday", "About the same",
                "More study than yesterday", "No study"
        };
        String[] comparisonValues = {
                "", TrackerStore.STUDY_LESS, TrackerStore.STUDY_SAME,
                TrackerStore.STUDY_MORE, TrackerStore.STUDY_NONE
        };
        String currentComparison = store.getStudyComparisons().get(date);
        int selectedComparison = 0;
        for (int i = 1; i < comparisonValues.length; i++) {
            if (comparisonValues[i].equals(currentComparison)) selectedComparison = i;
        }
        MaterialAutoCompleteTextView comparison = new MaterialAutoCompleteTextView(this);
        comparison.setHint("Compared with yesterday");
        comparison.setInputType(InputType.TYPE_NULL);
        comparison.setOnClickListener(view -> comparison.showDropDown());
        comparison.setCompoundDrawablePadding(dp(8));
        android.graphics.drawable.Drawable chevron =
                getDrawable(R.drawable.ic_action_expand_more).mutate();
        chevron.setTint(Color.parseColor(PAGE_TEXT));
        comparison.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, chevron, null);
        comparison.setContentDescription(
                "Study compared with yesterday. Tap to choose less, about the same, more, or no study.");
        comparison.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, comparisonLabels));
        comparison.setText(comparisonLabels[selectedComparison], false);
        styleDailyLogField(comparison, 52);
        card.addView(comparison, dailyLogFieldParams());

        EditText reason = input("Why was study less, the same, or more?",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        reason.setMinLines(2);
        reason.setMaxLines(4);
        reason.setText(store.getStudyComparisonReasons().getOrDefault(date, ""));
        styleDailyLogField(reason, 76);
        card.addView(reason, dailyLogFieldParams());

        EditText events = input("What happened today? Add a note about the day.",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        events.setMinLines(3);
        events.setMaxLines(6);
        events.setText(store.getDailyEvents().getOrDefault(date, ""));
        styleDailyLogField(events, 96);
        LinearLayout.LayoutParams eventsParams = dailyLogFieldParams();
        eventsParams.bottomMargin = dp(4);
        card.addView(events, eventsParams);

        MaterialButton saveLog = primaryButton();
        saveLog.setText("Save daily log");
        saveLog.setOnClickListener(view -> {
            String selectedLabel = comparison.getText().toString();
            int selectedIndex = 0;
            for (int i = 0; i < comparisonLabels.length; i++) {
                if (comparisonLabels[i].equals(selectedLabel)) selectedIndex = i;
            }
            String selectedValue = comparisonValues[selectedIndex];
            runStoreAction(() -> {
                store.saveDailyLog(date, selectedValue,
                        reason.getText().toString(), events.getText().toString());
                Toast.makeText(this, "Daily log saved", Toast.LENGTH_SHORT).show();
                render();
            });
        });
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        saveParams.setMargins(0, dp(2), 0, 0);
        card.addView(saveLog, saveParams);
    }

    private LinearLayout dailyLogCard() {
        LinearLayout card = vertical();
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(roundedBackground("#173F37", "#47665D", 14, 1));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(8));
        content.addView(card, params);
        return card;
    }

    private void styleDailyLogField(TextView field, int minimumHeight) {
        field.setTextSize(14);
        field.setTextColor(Color.parseColor(PAGE_TEXT));
        field.setHintTextColor(Color.parseColor(MUTED));
        field.setPadding(dp(12), dp(10), dp(12), dp(10));
        field.setMinHeight(dp(minimumHeight));
        field.setBackgroundTintList(null);
        field.setBackground(roundedBackground("#102F2A", "#527466", 10, 1));
    }

    private LinearLayout.LayoutParams dailyLogFieldParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(12));
        return params;
    }

    private android.graphics.drawable.GradientDrawable roundedBackground(
            String fill, String stroke, int radius, int strokeWidth) {
        android.graphics.drawable.GradientDrawable background =
                new android.graphics.drawable.GradientDrawable();
        background.setColor(Color.parseColor(fill));
        background.setCornerRadius(dp(radius));
        background.setStroke(dp(strokeWidth), Color.parseColor(stroke));
        return background;
    }

    private void setDailyCardMargins(LinearLayout body, int top, int bottom) {
        View section = (View) body.getParent();
        LinearLayout.LayoutParams params =
                (LinearLayout.LayoutParams) section.getLayoutParams();
        params.setMargins(0, dp(top), 0, dp(bottom));
        section.setLayoutParams(params);
    }

    private void addDailySectionTitle(String value) {
        TextView title = text(value, 18, true);
        title.setTextColor(Color.parseColor(PAGE_TEXT));
        title.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(8), 0, dp(4));
        content.addView(title, params);
    }

    private void renderEmptyHabitsState() {
        LinearLayout emptyState = vertical();
        emptyState.setPadding(dp(16), dp(16), dp(16), dp(16));
        emptyState.setBackground(roundedBackground("#173F37", "#D97757", 14, 2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(2), 0, dp(8));
        content.addView(emptyState, params);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_tab_daily);
        icon.setColorFilter(Color.parseColor(GREEN));
        icon.setContentDescription("Habit garden");
        emptyState.addView(icon, new LinearLayout.LayoutParams(dp(28), dp(28)));

        TextView title = text("Your habit garden is empty", 16, true);
        title.setPadding(0, dp(8), 0, dp(2));
        emptyState.addView(title);
        TextView description = text(
                "Add one small habit to start building your daily rhythm.", 13, false);
        description.setTextColor(Color.parseColor(PAGE_MUTED));
        emptyState.addView(description);
        addPrimaryButton(emptyState, "Add habit", () -> editHabit(null));
    }

    private void renderHabitWeek(List<TrackerStore.Habit> habits) {
        LocalDate monday = habitWeekStart;
        LinearLayout controls = row();
        MaterialButton previousWeek = outlinedButton();
        previousWeek.setIcon(getDrawable(R.drawable.ic_action_chevron_left));
        previousWeek.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        previousWeek.setContentDescription("Previous week");
        previousWeek.setEnabled(true);
        controls.addView(previousWeek, new LinearLayout.LayoutParams(dp(48), dp(48)));
        previousWeek.setOnClickListener(view -> {
            habitWeekStart = habitWeekStart.minusWeeks(1);
            render();
        });
        TextView weekLabel = text(monday.format(DateTimeFormatter.ofPattern(
                "MMM d", Locale.getDefault())) + " – "
                + monday.plusDays(6).format(DateTimeFormatter.ofPattern(
                "MMM d", Locale.getDefault())), 13, true);
        weekLabel.setGravity(Gravity.CENTER);
        controls.addView(weekLabel, new LinearLayout.LayoutParams(0,
                dp(48), 1));
        MaterialButton nextWeek = outlinedButton();
        nextWeek.setIcon(getDrawable(R.drawable.ic_action_chevron_right));
        nextWeek.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        nextWeek.setContentDescription("Next week");
        nextWeek.setEnabled(monday.isBefore(LocalDate.now().with(DayOfWeek.MONDAY)));
        controls.addView(nextWeek, new LinearLayout.LayoutParams(dp(48), dp(48)));
        nextWeek.setOnClickListener(view -> {
            if (habitWeekStart.isBefore(LocalDate.now().with(DayOfWeek.MONDAY))) {
                habitWeekStart = habitWeekStart.plusWeeks(1);
            }
            render();
        });
        LinearLayout controlsCard = addCardBody(content, Color.parseColor(GREEN));
        controlsCard.addView(controls);

        if (habits.isEmpty()) {
            addHint("No check-ins yet.");
            return;
        }
        String[] dayLabels = {"Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"};
        for (TrackerStore.Habit habit : habits) {
            LinearLayout body = addCardBody(content, Color.parseColor(
                    habit.core ? AMBER : GREEN));
            LinearLayout heading = row();
            TextView name = text(habit.name, 14, true);
            heading.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            int doneCount = 0;
            int daysCounted = 0;
            for (int i = 0; i < 7; i++) {
                LocalDate day = monday.plusDays(i);
                if (!day.isAfter(LocalDate.now())) daysCounted++;
                if (!day.isAfter(LocalDate.now())
                        && TrackerMetrics.isDone(store.getChecks(), habit.id, day)) {
                    doneCount++;
                }
            }
            heading.addView(text(daysCounted == 0 ? "Coming up"
                    : doneCount + "/" + daysCounted + " days", 12, true));
            body.addView(heading);
            LinearLayout days = row();
            for (int i = 0; i < 7; i++) {
                LocalDate day = monday.plusDays(i);
                boolean done = TrackerMetrics.isDone(store.getChecks(), habit.id, day);
                TextView chip = text(dayLabels[i] + "\n" + (done ? "✓" : "·"), 11, true);
                chip.setGravity(Gravity.CENTER);
                chip.setTextColor(Color.parseColor(done ? LIGHT_SAGE : "#415B51"));
                android.graphics.drawable.GradientDrawable background =
                        new android.graphics.drawable.GradientDrawable();
                background.setColor(done ? getColor(R.color.primary)
                        : getColor(R.color.surface_variant));
                background.setCornerRadius(dp(8));
                if (day.equals(habitDate)) {
                    background.setStroke(dp(2), Color.parseColor(AMBER));
                }
                chip.setBackground(background);
                boolean today = day.equals(LocalDate.now());
                chip.setContentDescription(habit.name + ", " + day + ", "
                        + (today ? (done ? "complete, tap to undo" : "tap to check off")
                        : day.isAfter(LocalDate.now()) ? "upcoming, not a check-in"
                        : (done ? "complete" : "not complete")));
                chip.setEnabled(today);
                if (today) {
                    chip.setOnClickListener(view -> runStoreAction(() -> {
                        store.setCheck(habit.id, day.toString(), !done);
                        render();
                    }));
                }
                LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                        0, dp(46), 1);
                chipParams.setMargins(dp(2), dp(4), dp(2), dp(2));
                days.addView(chip, chipParams);
            }
            body.addView(days);
        }
    }

    private void openSettings() {
        if (!"Settings".equals(activeTab)) settingsReturnTab = activeTab;
        activeTab = "Settings";
        tabs.selectTab(null);
        resetScrollOnRender = true;
        render();
    }

    private void closeSettings() {
        String tab = settingsReturnTab;
        if (java.util.Arrays.asList(TABS).contains(tab)) {
            activeTab = tab;
            resetScrollOnRender = true;
            int position = java.util.Arrays.asList(TABS).indexOf(tab);
            if (tabs.getSelectedTabPosition() != position) {
                tabs.selectTab(tabs.getTabAt(position));
                return;
            }
            render();
        } else {
            activeTab = "Today";
            resetScrollOnRender = true;
            render();
        }
    }

    private void renderSettings() {
        pageHeader("Settings", "");
        renderCloudProgressCard();

        sectionTitle("Weekly review");
        LinearLayout reminderCard = settingsPanel();

        android.content.SharedPreferences prefs = getSharedPreferences(
                WeeklyReviewScheduler.PREFS, MODE_PRIVATE);
        CheckBox enabled = new CheckBox(this);
        enabled.setText("Remind me each week");
        styleCheckBox(enabled);
        enabled.setChecked(prefs.getBoolean(WeeklyReviewScheduler.KEY_ENABLED, false));
        reminderCard.addView(enabled);
        enabled.setOnCheckedChangeListener((button, checked) -> {
            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(this,
                    Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQUEST_WEEKLY_NOTIFICATIONS);
                return;
            }
            prefs.edit().putBoolean(WeeklyReviewScheduler.KEY_ENABLED, checked).apply();
            if (checked) WeeklyReviewScheduler.scheduleIfEnabled(this);
            else WeeklyReviewScheduler.cancel(this);
            render();
        });

        String[] dayNames = {"Sunday", "Monday", "Tuesday", "Wednesday",
                "Thursday", "Friday", "Saturday"};
        int[] calendarDays = {Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY,
                Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY};
        int savedDay = prefs.getInt(WeeklyReviewScheduler.KEY_DAY, Calendar.SUNDAY);
        int selectedDay = 0;
        for (int i = 0; i < calendarDays.length; i++) {
            if (calendarDays[i] == savedDay) selectedDay = i;
        }
        MaterialAutoCompleteTextView day = new MaterialAutoCompleteTextView(this);
        day.setHint("Reminder day");
        day.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, dayNames));
        day.setText(dayNames[selectedDay], false);
        day.setTextColor(Color.parseColor(PAGE_TEXT));
        day.setHintTextColor(Color.parseColor(MUTED));
        day.setPadding(dp(12), dp(8), dp(12), dp(8));
        day.setBackground(roundedBackground("#102F2A", "#527466", 10, 1));
        reminderCard.addView(day, cardParams());
        day.setOnItemClickListener((parent, view, position, id) -> {
            prefs.edit().putInt(WeeklyReviewScheduler.KEY_DAY,
                    calendarDays[position]).apply();
            WeeklyReviewScheduler.scheduleIfEnabled(this);
        });
        LocalTime reminderTime = LocalTime.of(
                prefs.getInt(WeeklyReviewScheduler.KEY_HOUR, 18),
                prefs.getInt(WeeklyReviewScheduler.KEY_MINUTE, 0));
        MaterialButton time = outlinedButton();
        time.setText("Time: " + reminderTime.format(DateTimeFormatter.ofPattern(
                DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a", Locale.getDefault())));
        time.setContentDescription("Set weekly review reminder time");
        time.setOnClickListener(view -> new TimePickerDialog(this, (picker, hour, minute) -> {
            prefs.edit().putInt(WeeklyReviewScheduler.KEY_HOUR, hour)
                    .putInt(WeeklyReviewScheduler.KEY_MINUTE, minute).apply();
            WeeklyReviewScheduler.scheduleIfEnabled(this);
            render();
        }, reminderTime.getHour(), reminderTime.getMinute(),
                DateFormat.is24HourFormat(this)).show());
        reminderCard.addView(time);

        sectionTitle("Alarms & notifications");
        LinearLayout alarmsCard = settingsPanel();
        addSecondaryButton(alarmsCard, "Open alarms", () -> openClockSection("Alarm"));

        LinearLayout notificationCard = settingsPanel();
        AlarmManager alarmManager =
                (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        boolean exactAlarmsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || alarmManager != null && alarmManager.canScheduleExactAlarms();
        addHintTo(notificationCard, "Alarm notifications: "
                + (AlarmSoundService.notificationsAvailable(this) ? "allowed" : "blocked")
                + "\nExact alarms: " + (exactAlarmsAllowed ? "allowed" : "not allowed"));
        addSecondaryButton(notificationCard, "Alarm & notification settings",
                this::openAlarmNotificationSettings);
        addSecondaryButton(notificationCard, "Timer notification settings",
                this::openFocusTimerNotificationSettings);
        addSecondaryButton(notificationCard, "Exact alarm permission",
                this::requestExactAlarmAccessIfNeeded);

        LinearLayout helpHeader = row();
        helpHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView helpTitle = text("Policies & help", 18, true);
        helpHeader.addView(helpTitle, new LinearLayout.LayoutParams(
                0, dp(48), 1));
        MaterialButton helpToggle = miniButton(settingsHelpExpanded ? "Hide" : "Show");
        stylePageOutlinedButton(helpToggle);
        helpToggle.setContentDescription(settingsHelpExpanded
                ? "Hide policies and help" : "Show policies and help");
        helpToggle.setOnClickListener(view -> {
            settingsHelpExpanded = !settingsHelpExpanded;
            getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE).edit()
                    .putBoolean("settings_help_expanded", settingsHelpExpanded).apply();
            render();
        });
        helpHeader.setOnClickListener(view -> helpToggle.performClick());
        helpHeader.addView(helpToggle);
        content.addView(helpHeader, cardParams());
        if (settingsHelpExpanded) {
            LinearLayout helpCard = settingsPanel();
            addSecondaryButton(helpCard, "Privacy Policy",
                    () -> openExternalLink("https://al-nar.github.io/sylvara-docs/privacy-policy/"));
            addSecondaryButton(helpCard, "Terms & Disclaimers",
                    () -> openExternalLink("https://al-nar.github.io/sylvara-docs/terms/"));
            addSecondaryButton(helpCard, "Account & Data Requests",
                    () -> openExternalLink("https://al-nar.github.io/sylvara-docs/account-and-data/"));
            addSecondaryButton(helpCard, "Firebase Setup Guide",
                    () -> openExternalLink("https://al-nar.github.io/sylvara-docs/firebase-setup/"));
            addSecondaryButton(helpCard, "Contact Support",
                    () -> openExternalLink("mailto:all4.nar2@gmail.com"));
        }
    }

    private void renderUserAlarms(LinearLayout parent) {
        List<UserAlarmScheduler.Alarm> alarms;
        try {
            alarms = UserAlarmScheduler.getAlarms(this);
        } catch (IOException exception) {
            showError(exception);
            return;
        }
        if (alarms.isEmpty()) {
            addHintTo(parent, "No alarms yet. Add one to set a reminder.");
            return;
        }
        for (UserAlarmScheduler.Alarm alarm : alarms) {
            LinearLayout alarmCard = vertical();
            alarmCard.setPadding(dp(16), dp(12), dp(12), dp(12));
            alarmCard.setBackground(roundedBackground("#173F37", "#47665D", 14, 1));

            LinearLayout timeRow = row();
            timeRow.setGravity(Gravity.CENTER_VERTICAL);
            LocalTime time = LocalTime.parse(alarm.time);
            String formattedTime = time.format(DateTimeFormatter.ofPattern(
                    DateFormat.is24HourFormat(this) ? "HH:mm" : "hh:mm",
                    Locale.getDefault()));
            TextView timeText = text(formattedTime, 26, true);
            timeText.setTextColor(alarm.enabled
                    ? Color.parseColor(PAGE_TEXT) : Color.parseColor("#8C9B91"));
            timeText.setContentDescription("Alarm time " + formattedTime
                    + ". Long press for edit or delete options.");
            timeRow.addView(timeText, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

            SwitchMaterial enabled = new SwitchMaterial(this);
            enabled.setUseMaterialThemeColors(false);
            enabled.setThumbTintList(buttonStateColors("#B8E3C5", "#718178"));
            enabled.setTrackTintList(buttonStateColors("#648C79", "#40534A"));
            enabled.setChecked(alarm.enabled);
            enabled.setContentDescription((alarm.enabled ? "Turn off " : "Turn on ")
                    + alarm.title);
            timeRow.addView(enabled);
            enabled.setOnCheckedChangeListener((button, checked) -> {
                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    button.setOnCheckedChangeListener(null);
                    button.setChecked(false);
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                            REQUEST_USER_ALARM_NOTIFICATIONS);
                    return;
                }
                if (checked && !AlarmSoundService.notificationsAvailable(this)) {
                    button.setOnCheckedChangeListener(null);
                    button.setChecked(false);
                    new AlertDialog.Builder(this)
                            .setTitle("Turn on alarm notifications")
                            .setMessage("Allow Sylvara's alarm notifications so you can hear "
                                    + "the alarm and see missed-alarm notices.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Open settings", (dialog, which) ->
                                    openAlarmNotificationSettings())
                            .show();
                    return;
                }
                AlarmManager manager = getSystemService(AlarmManager.class);
                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        && manager != null && !manager.canScheduleExactAlarms()) {
                    button.setOnCheckedChangeListener(null);
                    button.setChecked(false);
                    requestExactAlarmAccessIfNeeded();
                    return;
                }
                try {
                    UserAlarmScheduler.save(this,
                            UserAlarmScheduler.withEnabled(alarm, checked));
                    render();
                } catch (IOException | RuntimeException exception) {
                    Log.e(TAG, "Could not update alarm " + alarm.id, exception);
                    showError(exception);
                }
            });
            alarmCard.addView(timeRow);

            LinearLayout detailsRow = row();
            detailsRow.setGravity(Gravity.CENTER_VERTICAL);
            String repeat = alarm.repeatDaysMask == 0
                    ? "Once · " + LocalDate.parse(alarm.date).format(
                            DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
                    : alarm.repeatDescription();
            TextView details = text(alarm.title + " · " + repeat, 12, false);
            details.setSingleLine(true);
            details.setEllipsize(android.text.TextUtils.TruncateAt.END);
            details.setTextColor(Color.parseColor("#B6CCBD"));
            details.setContentDescription(alarm.title + ", " + repeat
                    + ". Long press for edit or delete options.");
            detailsRow.addView(details, new LinearLayout.LayoutParams(
                    0, dp(36), 1));

            alarmCard.addView(detailsRow);
            View.OnLongClickListener showAlarmOptions = view -> {
                showUserAlarmMenu(alarm, view);
                return true;
            };
            alarmCard.setOnLongClickListener(showAlarmOptions);
            timeRow.setOnLongClickListener(showAlarmOptions);
            timeText.setOnLongClickListener(showAlarmOptions);
            detailsRow.setOnLongClickListener(showAlarmOptions);
            details.setOnLongClickListener(showAlarmOptions);

            LinearLayout.LayoutParams params = cardParams();
            params.setMargins(0, dp(8), 0, 0);
            parent.addView(alarmCard, params);
        }
    }

    private void showUserAlarmMenu(UserAlarmScheduler.Alarm alarm, View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Edit");
        menu.getMenu().add("Delete");
        menu.setOnMenuItemClickListener(item -> {
            if ("Edit".contentEquals(item.getTitle())) {
                showUserAlarmEditor(alarm);
            } else {
                confirmDeleteUserAlarm(alarm);
            }
            return true;
        });
        menu.show();
    }

    private void confirmDeleteUserAlarm(UserAlarmScheduler.Alarm alarm) {
        new AlertDialog.Builder(this)
                .setTitle("Delete alarm?")
                .setMessage("Remove “" + alarm.title + "” and cancel its schedule?")
                .setNegativeButton("Keep", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    try {
                        UserAlarmScheduler.delete(this, alarm.id);
                        render();
                    } catch (IOException | RuntimeException exception) {
                        Log.e(TAG, "Could not delete alarm " + alarm.id, exception);
                        showError(exception);
                    }
                }).show();
    }

    private void showUserAlarmEditor(UserAlarmScheduler.Alarm existing) {
        editingAlarm = existing;
        alarmEditorVisible = true;
        activeTab = "Clock";
        clockSection = "Alarm";
        alarmEditorTime = existing == null
                ? LocalTime.now().plusMinutes(1).withSecond(0).withNano(0)
                : LocalTime.parse(existing.time);
        alarmEditorDate = existing == null ? LocalDate.now() : LocalDate.parse(existing.date);
        if (existing == null && !alarmEditorTime.isAfter(LocalTime.now())) {
            alarmEditorDate = alarmEditorDate.plusDays(1);
        }
        alarmEditorHour = alarmEditorTime.getHour();
        alarmEditorMinute = alarmEditorTime.getMinute();
        alarmEditorSelectedDays = existing == null ? 0 : existing.repeatDaysMask;
        alarmEditorRepeatMode = alarmEditorSelectedDays == 0 ? 0
                : alarmEditorSelectedDays == 127 ? 1 : 2;
        alarmEditorSound = existing == null ? "" : existing.soundUri;
        alarmEditorSnoozeMinutes = existing == null ? 10 : existing.snoozeMinutes;
        alarmEditorDeleteAfterRinging = existing == null
                ? true : existing.deleteAfterRinging;
        alarmEditorTitle = existing == null ? "" : existing.title;
        resetScrollOnRender = true;
        selectTab("Clock");
        render();
    }

    private void renderAlarmEditor() {
        LinearLayout toolbar = row();
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton cancel = miniButton("Cancel");
        stylePageOutlinedButton(cancel);
        cancel.setOnClickListener(view -> onBackPressed());
        toolbar.addView(cancel);
        TextView title = text(editingAlarm == null ? "New alarm" : "Edit alarm", 20, true);
        title.setGravity(Gravity.CENTER);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, dp(52), 1));
        MaterialButton save = miniButton("Save");
        stylePageOutlinedButton(save);
        save.setOnClickListener(view -> saveAlarmEditor());
        toolbar.addView(save);
        content.addView(toolbar, cardParams());

        LinearLayout timeCard = settingsPanel();
        timeCard.addView(text("ALARM TIME", 12, true));
        LinearLayout wheels = row();
        boolean use24Hour = DateFormat.is24HourFormat(this);
        NumberPicker hours = makeTimePicker(use24Hour ? 0 : 1, use24Hour ? 23 : 12);
        NumberPicker minutes = makeTimePicker(0, 59);
        hours.setValue(use24Hour ? alarmEditorHour
                : alarmEditorHour % 12 == 0 ? 12 : alarmEditorHour % 12);
        minutes.setValue(alarmEditorMinute);
        if (!use24Hour) {
            NumberPicker amPm = new NumberPicker(this);
            amPm.setMinValue(0);
            amPm.setMaxValue(1);
            amPm.setDisplayedValues(new String[]{"AM", "PM"});
            amPm.setValue(alarmEditorHour < 12 ? 0 : 1);
            amPm.setWrapSelectorWheel(true);
            addTimePickerColumn(wheels, hours, "hour");
            addTimePickerColumn(wheels, minutes, "min");
            addTimePickerColumn(wheels, amPm, "AM/PM");
            NumberPicker.OnValueChangeListener updateTime = (picker, oldValue, newValue) -> {
                int hour = hours.getValue() % 12 + amPm.getValue() * 12;
                alarmEditorHour = hour;
                alarmEditorMinute = minutes.getValue();
                alarmEditorTime = LocalTime.of(hour, alarmEditorMinute);
            };
            hours.setOnValueChangedListener(updateTime);
            minutes.setOnValueChangedListener(updateTime);
            amPm.setOnValueChangedListener(updateTime);
        } else {
            addTimePickerColumn(wheels, hours, "hour");
            addTimePickerColumn(wheels, minutes, "min");
            NumberPicker.OnValueChangeListener updateTime = (picker, oldValue, newValue) -> {
                alarmEditorHour = hours.getValue();
                alarmEditorMinute = minutes.getValue();
                alarmEditorTime = LocalTime.of(alarmEditorHour, alarmEditorMinute);
            };
            hours.setOnValueChangedListener(updateTime);
            minutes.setOnValueChangedListener(updateTime);
        }
        timeCard.addView(wheels);

        LinearLayout repeatCard = settingsPanel();
        repeatCard.addView(fieldLabel("REPEAT"));
        alarmEditorRepeatModes = new RadioGroup(this);
        alarmEditorRepeatModes.setOrientation(RadioGroup.HORIZONTAL);
        alarmEditorOnceMode = alarmEditorRadio("Once");
        alarmEditorDailyMode = alarmEditorRadio("Daily");
        alarmEditorSelectedDaysMode = alarmEditorRadio("Choose days");
        RadioButton[] modes = {alarmEditorOnceMode, alarmEditorDailyMode,
                alarmEditorSelectedDaysMode};
        for (RadioButton mode : modes) {
            alarmEditorRepeatModes.addView(mode, new RadioGroup.LayoutParams(0, dp(48), 1));
        }
        alarmEditorRepeatModes.check(modes[alarmEditorRepeatMode].getId());
        repeatCard.addView(alarmEditorRepeatModes);
        LinearLayout weekdayRow = row();
        weekdayRow.setGravity(Gravity.CENTER);
        String[] dayNames = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        alarmEditorWeekdays = new CheckBox[dayNames.length];
        for (int i = 0; i < dayNames.length; i++) {
            CheckBox day = new CheckBox(this);
            day.setText(dayNames[i].substring(0, 1));
            day.setContentDescription(dayNames[i]);
            day.setChecked((alarmEditorSelectedDays & (1 << i)) != 0);
            styleCheckBox(day);
            day.setTextSize(12);
            int dayIndex = i;
            day.setOnCheckedChangeListener((button, checked) -> {
                if (checked) alarmEditorSelectedDays |= 1 << dayIndex;
                else alarmEditorSelectedDays &= ~(1 << dayIndex);
            });
            weekdayRow.addView(day, new LinearLayout.LayoutParams(0, dp(48), 1));
            alarmEditorWeekdays[i] = day;
        }
        repeatCard.addView(weekdayRow);
        MaterialButton dateButton = outlinedButton();
        stylePageOutlinedButton(dateButton);
        Runnable updateDateLabel = () -> dateButton.setText("Date · "
                + alarmEditorDate.format(DateTimeFormatter.ofPattern(
                "EEE, MMM d, yyyy", Locale.getDefault())));
        updateDateLabel.run();
        dateButton.setOnClickListener(view -> new DatePickerDialog(this,
                (picker, year, month, day) -> {
                    alarmEditorDate = LocalDate.of(year, month + 1, day);
                    updateDateLabel.run();
                }, alarmEditorDate.getYear(), alarmEditorDate.getMonthValue() - 1,
                alarmEditorDate.getDayOfMonth()).show());
        repeatCard.addView(dateButton);
        alarmEditorDeleteSwitch = new SwitchMaterial(this);
        alarmEditorDeleteSwitch.setTextColor(Color.parseColor(PAGE_TEXT));
        alarmEditorDeleteSwitch.setContentDescription("Delete repeating alarm after ringing");
        alarmEditorDeleteSwitch.setButtonTintList(buttonStateColors(BUTTON_MINT, "#718178"));
        alarmEditorDeleteSwitch.setChecked(alarmEditorDeleteAfterRinging);
        LinearLayout deleteRow = row();
        deleteRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView deleteLabel = text("Delete after ringing", 14, true);
        deleteRow.addView(deleteLabel, new LinearLayout.LayoutParams(0, dp(52), 1));
        deleteRow.addView(alarmEditorDeleteSwitch);
        repeatCard.addView(deleteRow);
        Runnable updateRepeatControls = () -> {
            int checked = alarmEditorRepeatModes.getCheckedRadioButtonId();
            alarmEditorRepeatMode = checked == alarmEditorDailyMode.getId() ? 1
                    : checked == alarmEditorSelectedDaysMode.getId() ? 2 : 0;
            weekdayRow.setVisibility(alarmEditorRepeatMode == 2 ? View.VISIBLE : View.GONE);
            dateButton.setVisibility(alarmEditorRepeatMode == 0 ? View.VISIBLE : View.GONE);
            alarmEditorDeleteSwitch.setEnabled(alarmEditorRepeatMode != 0);
            if (alarmEditorRepeatMode == 0) {
                alarmEditorDeleteAfterRinging = true;
                alarmEditorDeleteSwitch.setChecked(true);
            }
        };
        alarmEditorRepeatModes.setOnCheckedChangeListener((group, checkedId) -> {
            int previousMode = alarmEditorRepeatMode;
            updateRepeatControls.run();
            if (previousMode == 0 && alarmEditorRepeatMode != 0) {
                alarmEditorDeleteAfterRinging = false;
                alarmEditorDeleteSwitch.setChecked(false);
            }
        });
        alarmEditorDeleteSwitch.setOnCheckedChangeListener((button, checked) ->
                alarmEditorDeleteAfterRinging = checked);
        updateRepeatControls.run();

        LinearLayout options = settingsPanel();
        alarmLabelInput = input("Alarm name (optional)", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        alarmLabelInput.setText(alarmEditorTitle);
        alarmLabelInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count,
                    int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before,
                    int count) {
                alarmEditorTitle = value.toString();
            }
            @Override public void afterTextChanged(android.text.Editable value) {}
        });
        options.addView(fieldLabel("ALARM SOUND"));
        LinearLayout soundRow = row();
        soundRow.setGravity(Gravity.CENTER_VERTICAL);
        soundRow.setPadding(dp(12), 0, dp(10), 0);
        soundRow.setBackground(roundedBackground(BUTTON_SURFACE, BUTTON_OUTLINE, 12, 1));
        soundRow.setClickable(true);
        soundRow.setFocusable(true);
        Uri selectedSound = alarmEditorSound.isEmpty()
                ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                : Uri.parse(alarmEditorSound);
        alarmEditorSoundValue = text(getRingtoneTitle(selectedSound), 14, false);
        alarmEditorSoundValue.setSingleLine(true);
        alarmEditorSoundValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        soundRow.addView(alarmEditorSoundValue, new LinearLayout.LayoutParams(
                0, dp(52), 1));
        TextView soundArrow = text("›", 24, true);
        soundRow.addView(soundArrow);
        soundRow.setOnClickListener(view -> chooseAlarmSound(selectedSound));
        options.addView(soundRow);
        options.addView(fieldLabel("LABEL"));
        options.addView(alarmLabelInput);
        options.addView(fieldLabel("SNOOZE"));
        MaterialButton snoozeButton = outlinedButton();
        stylePageOutlinedButton(snoozeButton);
        Runnable updateSnoozeLabel = () ->
                snoozeButton.setText("Snooze · " + alarmEditorSnoozeMinutes + " minutes");
        updateSnoozeLabel.run();
        snoozeButton.setOnClickListener(view -> {
            int[] values = {5, 10, 15, 20, 30};
            String[] labels = {"5 minutes", "10 minutes", "15 minutes",
                    "20 minutes", "30 minutes"};
            int checked = 1;
            for (int i = 0; i < values.length; i++) {
                if (values[i] == alarmEditorSnoozeMinutes) checked = i;
            }
            new AlertDialog.Builder(this).setTitle("Snooze")
                    .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                        alarmEditorSnoozeMinutes = values[which];
                        updateSnoozeLabel.run();
                        dialog.dismiss();
                    }).setNegativeButton("Cancel", null).show();
        });
        options.addView(snoozeButton);
        addHintTo(options, "One-time alarms are always removed after ringing. "
                + "Vibration is off.");
    }

    private RadioButton alarmEditorRadio(String label) {
        RadioButton button = new RadioButton(this);
        button.setId(View.generateViewId());
        button.setText(label);
        button.setTextSize(12);
        button.setTextColor(Color.parseColor(PAGE_TEXT));
        button.setButtonTintList(buttonStateColors(BUTTON_MINT, "#718178"));
        return button;
    }

    private void chooseAlarmSound(Uri currentSound) {
        Intent picker = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentSound);
        try {
            startActivityForResult(picker, REQUEST_ALARM_RINGTONE);
        } catch (android.content.ActivityNotFoundException exception) {
            Log.e(TAG, "No system ringtone picker is available", exception);
            Toast.makeText(this, "This device doesn't provide a ringtone picker.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void saveAlarmEditor() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_USER_ALARM_NOTIFICATIONS);
            return;
        }
        if (!AlarmSoundService.notificationsAvailable(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Turn on alarm notifications")
                    .setMessage("Allow Sylvara's alarm notifications to receive alarms and "
                            + "missed-alarm notices.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Open settings", (dialog, which) ->
                            openAlarmNotificationSettings())
                    .show();
            return;
        }
        AlarmManager manager = getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && manager != null && !manager.canScheduleExactAlarms()) {
            requestExactAlarmAccessIfNeeded();
            return;
        }
        int selectedDays = alarmEditorRepeatMode == 1 ? 127
                : alarmEditorRepeatMode == 2 ? alarmEditorSelectedDays : 0;
        if (alarmEditorRepeatMode == 2 && selectedDays == 0) {
            Toast.makeText(this, "Choose at least one weekday.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            UserAlarmScheduler.Alarm base = editingAlarm == null
                    ? UserAlarmScheduler.create(alarmEditorTitle, alarmEditorTime,
                            alarmEditorDate, selectedDays)
                    : editingAlarm;
            UserAlarmScheduler.Alarm alarm = UserAlarmScheduler.update(base,
                    alarmEditorTitle, alarmEditorTime, alarmEditorDate, selectedDays, true,
                    alarmEditorSound, alarmEditorSnoozeMinutes,
                    alarmEditorRepeatMode == 0 || alarmEditorDeleteAfterRinging);
            UserAlarmScheduler.save(this, alarm);
            alarmEditorVisible = false;
            editingAlarm = null;
            alarmLabelInput = null;
            alarmEditorSoundValue = null;
            render();
        } catch (IOException | RuntimeException exception) {
            Log.e(TAG, "Could not save the custom alarm", exception);
            showError(exception);
        }
    }

    private void openExternalLink(String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException exception) {
            Log.e(TAG, "Could not open link: " + url, exception);
            Toast.makeText(this, "No app is available to open this link.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private LinearLayout settingsPanel() {
        LinearLayout panel = vertical();
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        panel.setBackground(roundedBackground("#173F37", "#47665D", 14, 1));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(4), 0, dp(10));
        content.addView(panel, params);
        return panel;
    }

    private void renderCloudProgressCard() {
        sectionTitle("Cloud sync");
        LinearLayout card = settingsPanel();
        if (cloudAuth == null || cloudFirestore == null) {
            card.addView(text("Sync unavailable", 16, true));
            addHintTo(card, "Firebase setup required.");
            return;
        }
        FirebaseUser user = cloudAuth.getCurrentUser();
        if (user == null) {
            card.addView(text("Sync across devices", 16, true));
            MaterialButton google = primaryButton();
            google.setText("Sign in with Google");
            google.setOnClickListener(view -> startGoogleSignIn());
            addActionButton(card, google);
            addSecondaryButton(card, "Sign in with email", () -> showCloudAuthDialog(false));
            addSecondaryButton(card, "Create account",
                    () -> showCloudAuthDialog(true));
            return;
        }

        LinearLayout profile = row();
        TextView avatar = accountAvatar(user, 48);
        profile.addView(avatar, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout identity = vertical();
        identity.setPadding(dp(12), 0, 0, 0);
        String displayName = user.getDisplayName();
        identity.addView(text(displayName == null || displayName.trim().isEmpty()
                ? "Signed in" : displayName, 16, true));
        if (user.getEmail() != null) {
            addHintTo(identity, user.getEmail());
        }
        profile.addView(identity, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(profile);
        long lastSuccessfulSync = cloudSyncPreferences().getLong(
                lastSuccessfulSyncKey(user.getUid()), 0L);
        String lastSyncText = lastSuccessfulSync == 0L ? "Not synced yet"
                : "Last sync · " + java.text.DateFormat.getDateTimeInstance(
                        java.text.DateFormat.SHORT, java.text.DateFormat.SHORT,
                        Locale.getDefault())
                        .format(new java.util.Date(lastSuccessfulSync));
        addHintTo(card, lastSyncText + "\nAuto-sync · 2h");
        MaterialButton sync = primaryButton();
        sync.setText(syncInProgress ? "Syncing…" : "Sync now");
        sync.setEnabled(!syncInProgress);
        sync.setOnClickListener(view -> syncCloudProgress(true));
        addActionButton(card, sync);
        addSecondaryButton(card, "Account", this::showAccountMenu);
    }

    private TextView accountAvatar(FirebaseUser user, int sizeDp) {
        String initials = accountInitials(user);
        TextView avatar = text(initials, 14, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setPadding(0, 0, 0, 0);
        avatar.setTextColor(Color.parseColor(BUTTON_DARK));
        avatar.setBackground(roundedBackground("#B8E3C5", "#E7F1EB",
                sizeDp / 2, 1));
        avatar.setContentDescription("Account " + initials);
        return avatar;
    }

    private String accountInitials(FirebaseUser user) {
        String displayName = user.getDisplayName();
        if (displayName != null && !displayName.trim().isEmpty()) {
            String[] parts = displayName.trim().split("\\s+");
            return (parts[0].substring(0, 1)
                    + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : ""))
                    .toUpperCase(Locale.ROOT);
        }
        String email = user.getEmail();
        return email == null || email.isEmpty()
                ? "✓" : email.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    private void initializeCloudSync() {
        FirebaseApp app = FirebaseApp.initializeApp(this);
        if (app == null) return;
        cloudAuth = FirebaseAuth.getInstance(app);
        cloudFirestore = FirebaseFirestore.getInstance(app);
    }

    private void showAccountMenu() {
        FirebaseUser user = cloudAuth == null ? null : cloudAuth.getCurrentUser();
        if (user == null) {
            openSettings();
            return;
        }
        int appWidth = getWindow().getDecorView().getWidth();
        if (appWidth <= 0) {
            appWidth = getResources().getDisplayMetrics().widthPixels;
        }
        int appMargin = dp(16);
        int popupWidth = Math.max(dp(1), appWidth / 2 - appMargin);
        LinearLayout sheet = vertical();
        sheet.setPadding(dp(12), dp(10), dp(12), dp(12));
        sheet.setBackground(roundedBackground("#102F2A", "#527466", 16, 1));

        LinearLayout heading = row();
        heading.addView(text("Account", 17, true), new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        MaterialButton close = miniButton("×");
        close.setContentDescription("Close account menu");
        heading.addView(close);
        sheet.addView(heading);

        LinearLayout profile = row();
        profile.setPadding(0, dp(8), 0, dp(8));
        profile.addView(accountAvatar(user, 38), new LinearLayout.LayoutParams(
                dp(38), dp(38)));
        LinearLayout identity = vertical();
        identity.setPadding(dp(8), 0, 0, 0);
        String displayName = user.getDisplayName();
        identity.addView(text(displayName == null || displayName.trim().isEmpty()
                ? "Signed in" : displayName, 13, true));
        TextView emailLine = text(
                user.getEmail() == null ? "Connected" : user.getEmail(), 11, false);
        emailLine.setSingleLine(true);
        emailLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
        identity.addView(emailLine);
        profile.addView(identity, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        sheet.addView(profile);

        PopupWindow popup = new PopupWindow(sheet, popupWidth,
                LinearLayout.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(12));
        popup.setFocusable(true);
        close.setOnClickListener(view -> popup.dismiss());

        addAccountMenuButton(sheet, "Sync now", () -> {
            popup.dismiss();
            syncCloudProgress(true);
        });
        addAccountMenuButton(sheet, "Add account", () -> {
            popup.dismiss();
            startGoogleSignIn(true);
        });
        addAccountMenuButton(sheet, "Switch account", () -> {
            popup.dismiss();
            showCloudAuthDialog(false);
        });
        addAccountMenuButton(sheet, "Settings", () -> {
            popup.dismiss();
            openSettings();
        });
        MaterialButton signOut = new MaterialButton(this);
        signOut.setText("Sign out");
        stylePageOutlinedButton(signOut);
        signOut.setTextColor(getColor(R.color.danger));
        signOut.setOnClickListener(view -> {
            popup.dismiss();
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Sign out of cloud sync?")
                    .setMessage("Your tracker data stays on this phone.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Sign out", (confirm, which) -> {
                        cloudAuth.signOut();
                        updateAccountBadge();
                        render();
                    })
                    .show();
        });
        LinearLayout.LayoutParams signOutParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        signOutParams.topMargin = dp(6);
        sheet.addView(signOut, signOutParams);

        int[] badgeLocation = new int[2];
        accountBadge.getLocationInWindow(badgeLocation);
        int maxHeight = getResources().getDisplayMetrics().heightPixels
                - badgeLocation[1] - accountBadge.getHeight() - dp(72);
        sheet.measure(
                View.MeasureSpec.makeMeasureSpec(popupWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
        popup.setWidth(popupWidth);
        popup.setHeight(Math.min(sheet.getMeasuredHeight(), maxHeight));
        popup.showAtLocation(accountBadge.getRootView(),
                Gravity.TOP | Gravity.RIGHT, appMargin,
                badgeLocation[1] + accountBadge.getHeight() + dp(4));
    }

    private void addAccountMenuButton(
            LinearLayout parent, String label, Runnable action) {
        MaterialButton button = outlinedButton();
        stylePageOutlinedButton(button);
        button.setText(label);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        params.topMargin = dp(6);
        parent.addView(button, params);
    }

    private void showCloudAuthDialog(boolean createAccount) {
        if (cloudAuth == null) return;
        LinearLayout form = vertical();
        form.setPadding(dp(24), dp(8), dp(24), dp(4));
        EditText email = input("Email", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.setSingleLine(true);
        EditText password = input("Password", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setSingleLine(true);
        form.addView(email);
        form.addView(password, cardParams());
        MaterialButton googleSignIn = null;
        if (!createAccount) {
            googleSignIn = outlinedButton();
            googleSignIn.setText("Continue with Google");
            stylePageOutlinedButton(googleSignIn);
            googleSignIn.setOnClickListener(view ->
                    startGoogleSignIn(cloudAuth.getCurrentUser() != null));
            form.addView(googleSignIn, cardParams());
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(createAccount ? "Create sync account" : "Sign in to sync")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(createAccount ? "Create" : "Sign in", null);
        if (!createAccount) builder.setNeutralButton("Reset password", null);
        AlertDialog dialog = builder.create();
        cloudAuthDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (cloudAuthDialog == dialog) cloudAuthDialog = null;
        });
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                String address = email.getText().toString().trim();
                String secret = password.getText().toString();
                if (address.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS
                        .matcher(address).matches()) {
                    email.setError("Enter a valid email");
                    return;
                }
                if (secret.length() < 6) {
                    password.setError("Use at least 6 characters");
                    return;
                }
                com.google.android.gms.tasks.Task<com.google.firebase.auth.AuthResult> task =
                        createAccount
                                ? cloudAuth.createUserWithEmailAndPassword(address, secret)
                                : cloudAuth.signInWithEmailAndPassword(address, secret);
                task.addOnCompleteListener(this, result -> {
                    if (!result.isSuccessful()) {
                        showError(result.getException() == null
                                ? new IOException("Could not sign in to cloud sync.")
                                : result.getException());
                        return;
                    }
                    dialog.dismiss();
                    render();
                    autoSyncCloudProgress();
                });
            });
            if (!createAccount) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                    String address = email.getText().toString().trim();
                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
                        email.setError("Enter your account email");
                        return;
                    }
                    cloudAuth.sendPasswordResetEmail(address).addOnCompleteListener(
                            this, result -> {
                                if (result.isSuccessful()) {
                                    Toast.makeText(this, "Reset email sent",
                                            Toast.LENGTH_SHORT).show();
                                } else {
                                    showError(result.getException() == null
                                            ? new IOException("Could not send reset email.")
                                            : result.getException());
                                }
                            });
                });
            }
        });
        dialog.show();
    }

    private void startGoogleSignIn() {
        startGoogleSignIn(false);
    }

    private void startGoogleSignIn(boolean forceAccountPicker) {
        int clientIdResource = getResources().getIdentifier(
                "default_web_client_id", "string", getPackageName());
        if (clientIdResource == 0) {
            showError(new IOException("Google sign-in isn't configured yet. Enable Google "
                    + "as a sign-in provider in Firebase, add this app's signing certificate, "
                    + "then download the updated google-services.json."));
            return;
        }
        String webClientId = getString(clientIdResource);
        if (webClientId.isEmpty()) {
            showError(new IOException("The Google sign-in web client ID is missing from "
                    + "google-services.json."));
            return;
        }
        GoogleSignInOptions options = new GoogleSignInOptions.Builder(
                GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build();
        com.google.android.gms.auth.api.signin.GoogleSignInClient client =
                GoogleSignIn.getClient(this, options);
        Runnable launchPicker = () -> startActivityForResult(
                client.getSignInIntent(), REQUEST_GOOGLE_SIGN_IN);
        if (forceAccountPicker) {
            client.signOut().addOnCompleteListener(this, signOut -> {
                if (!signOut.isSuccessful()) {
                    showError(signOut.getException() == null
                            ? new IOException("Could not open the Google account chooser.")
                            : signOut.getException());
                    return;
                }
                launchPicker.run();
            });
        } else {
            launchPicker.run();
        }
    }

    private void signInWithGoogleResult(Intent data) {
        try {
            com.google.android.gms.auth.api.signin.GoogleSignInAccount account =
                    GoogleSignIn.getSignedInAccountFromIntent(data)
                            .getResult(ApiException.class);
            if (account.getIdToken() == null || account.getIdToken().isEmpty()) {
                showError(new IOException("Google didn't return an ID token. Check the "
                        + "Firebase web OAuth client configuration."));
                return;
            }
            cloudAuth.signInWithCredential(
                    GoogleAuthProvider.getCredential(account.getIdToken(), null))
                    .addOnCompleteListener(this, result -> {
                        if (!result.isSuccessful()) {
                            showError(result.getException() == null
                                    ? new IOException("Could not sign in with Google.")
                                    : result.getException());
                            return;
                        }
                        if (cloudAuthDialog != null && cloudAuthDialog.isShowing()) {
                            cloudAuthDialog.dismiss();
                        }
                        render();
                        autoSyncCloudProgress();
                    });
        } catch (ApiException exception) {
            if (exception.getStatusCode()
                    != com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
                            .SIGN_IN_CANCELLED) {
                showError(exception);
            }
        }
    }

    private void updateAccountBadge() {
        if (accountBadge == null) return;
        FirebaseUser user = cloudAuth == null ? null : cloudAuth.getCurrentUser();
        if (user == null) {
            accountBadge.setVisibility(View.GONE);
            accountBadge.setText("");
            accountBadge.setContentDescription("Not signed in");
            return;
        }
        accountBadge.setText(accountInitials(user));
        String signedInName = user.getDisplayName() == null
                || user.getDisplayName().trim().isEmpty()
                ? user.getEmail() : user.getDisplayName();
        accountBadge.setContentDescription("Signed in"
                + (signedInName == null ? "" : " as " + signedInName)
                + ". Open settings.");
        accountBadge.setVisibility(View.VISIBLE);
    }

    private void autoSyncCloudProgress() {
        if (cloudAuth == null || cloudAuth.getCurrentUser() == null
                || !hasInternetConnection()) {
            return;
        }
        FirebaseUser user = cloudAuth.getCurrentUser();
        long now = System.currentTimeMillis();
        long lastSuccessfulSync = cloudSyncPreferences().getLong(
                lastSuccessfulSyncKey(user.getUid()), 0L);
        if (lastSuccessfulSync > 0L
                && now - lastSuccessfulSync < AUTO_SYNC_COOLDOWN_MILLIS) return;
        syncCloudProgress(false);
    }

    private boolean hasInternetConnection() {
        ConnectivityManager connectivityManager =
                (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager == null) return false;
        Network network = connectivityManager.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(network);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private void syncCloudProgress(boolean showSuccessStatus) {
        if (syncInProgress) return;
        if (cloudAuth == null || cloudFirestore == null) {
            showSyncError(new IOException("Cloud sync is not configured."));
            return;
        }
        FirebaseUser user = cloudAuth.getCurrentUser();
        if (user == null) {
            showCloudAuthDialog(false);
            return;
        }
        syncInProgress = true;
        updateSyncProgressBanner();
        final CloudProgressSync.Snapshot local;
        final CloudProgressSync.Snapshot base;
        final String legacySyncedHash;
        try {
            local = CloudProgressSync.fromLocal(this, store);
            CloudProgressSync.Snapshot storedBase =
                    CloudProgressSync.loadBaseline(this, user.getUid());
            legacySyncedHash = cloudSyncPreferences().getString(
                    lastSyncedHashKey(user.getUid()), "");
            base = storedBase != null ? storedBase
                    : local.sha256.equals(legacySyncedHash) ? local : null;
        } catch (IOException | IllegalStateException exception) {
            finishCloudSync();
            showSyncError(exception);
            return;
        }
        DocumentReference document = CloudProgressSync.document(
                cloudFirestore, user.getUid());
        cloudFirestore.runTransaction(transaction -> {
            DocumentSnapshot remote = transaction.get(document);
            CloudProgressSync.Snapshot cloud = null;
            try {
                if (remote.exists()) {
                    Map<String, Object> remoteData = remote.getData();
                    if (remoteData == null) {
                        throw new IOException("Cloud progress is empty or invalid.");
                    }
                    cloud = CloudProgressSync.fromDocument(remoteData);
                }
                CloudProgressSync.Snapshot mergeBase = base;
                if (mergeBase == null && cloud != null
                        && cloud.sha256.equals(legacySyncedHash)) {
                    mergeBase = cloud;
                }
                CloudProgressSync.Snapshot merged = cloud == null
                        ? local : CloudProgressSync.merge(mergeBase, local, cloud);
                boolean cloudUpdated = cloud == null || !merged.sha256.equals(cloud.sha256);
                if (cloudUpdated) {
                    transaction.set(document, merged.toDocument());
                }
                return new CloudSyncResult(merged, cloudUpdated);
            } catch (IOException exception) {
                throw new FirebaseFirestoreException(exception.getMessage(),
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }
        }).addOnSuccessListener(this, merged -> {
            try {
                CloudProgressSync.Snapshot current = CloudProgressSync.fromLocal(this, store);
                if (!current.sha256.equals(local.sha256)) {
                    finishCloudSync();
                    handler.post(this::autoSyncCloudProgress);
                    return;
                }
                applyMergedCloudProgress(user.getUid(), merged.snapshot, local,
                        merged.cloudUpdated, showSuccessStatus);
            } catch (IOException | IllegalStateException exception) {
                finishCloudSync();
                showSyncError(exception);
            }
        }).addOnFailureListener(this, exception -> {
            finishCloudSync();
            Log.e(TAG, "Cloud progress sync failed", exception);
            showSyncError(exception);
            if ("Settings".equals(activeTab)) render();
        });
    }

    private void applyMergedCloudProgress(
            String userId, CloudProgressSync.Snapshot snapshot,
            CloudProgressSync.Snapshot expectedLocal, boolean cloudUpdated,
            boolean showSuccessStatus) {
        CloudProgressSync.Snapshot current;
        try {
            current = CloudProgressSync.fromLocal(this, store);
        } catch (IOException | IllegalStateException exception) {
            finishCloudSync();
            showSyncError(exception);
            return;
        }
        if (!current.sha256.equals(expectedLocal.sha256)) {
            finishCloudSync();
            handler.post(this::autoSyncCloudProgress);
            return;
        }
        if (snapshot.sha256.equals(current.sha256)) {
            try {
                CloudProgressSync.saveBaseline(this, userId, snapshot);
                rememberCloudHash(userId, snapshot.sha256);
                rememberSuccessfulCloudSync(userId);
                finishCloudSync();
                render();
                if (showSuccessStatus) {
                    Toast.makeText(this, cloudUpdated ? "Progress synced" : "Synced",
                            Toast.LENGTH_SHORT).show();
                }
            } catch (IOException exception) {
                finishCloudSync();
                showSyncError(exception);
            }
            return;
        }
        File safetyCopy = new File(getFilesDir(),
                "tracker-before-cloud-" + System.currentTimeMillis() + ".xml");
        File creditsCopy = new File(safetyCopy.getPath() + ".topic-credits.json");
        try (FileOutputStream output = new FileOutputStream(safetyCopy);
             FileOutputStream creditsOutput = new FileOutputStream(creditsCopy)) {
            store.exportData(output);
            output.getFD().sync();
            org.json.JSONObject creditsJson = new org.json.JSONObject();
            try {
                for (Map.Entry<String, Long> entry : current.topicCredits.entrySet()) {
                    creditsJson.put(entry.getKey(), entry.getValue());
                }
            } catch (org.json.JSONException exception) {
                throw new IOException("Could not back up local topic time.", exception);
            }
            creditsOutput.write(creditsJson.toString().getBytes(StandardCharsets.UTF_8));
            creditsOutput.getFD().sync();
        } catch (IOException exception) {
            showSyncError(exception);
            finishCloudSync();
            return;
        }
        try {
            if (!snapshot.trackerXml.equals(current.trackerXml)) {
                store.importData(new ByteArrayInputStream(
                        snapshot.trackerXml.getBytes(StandardCharsets.UTF_8)));
                store = new TrackerStore(getFilesDir());
            }
            MultiTimerStore.restoreTopicCredits(this, snapshot.topicCredits);
            CloudProgressSync.saveBaseline(this, userId, snapshot);
            rememberCloudHash(userId, snapshot.sha256);
            rememberSuccessfulCloudSync(userId);
            finishCloudSync();
            render();
            if (showSuccessStatus && !snapshot.sha256.equals(current.sha256)) {
                Toast.makeText(this, "Progress synced", Toast.LENGTH_SHORT).show();
            }
            if (store.isCurriculumMigrationPending()) {
                content.post(this::showCurriculumMigrationPrompt);
            }
        } catch (IOException | IllegalArgumentException exception) {
            try (java.io.FileInputStream input = new java.io.FileInputStream(safetyCopy)) {
                store.importData(input);
                store = new TrackerStore(getFilesDir());
                MultiTimerStore.restoreTopicCredits(this, current.topicCredits);
            } catch (IOException rollbackException) {
                exception.addSuppressed(rollbackException);
            }
            finishCloudSync();
            showSyncError(exception);
            render();
        }
    }

    private void updateSyncProgressBanner() {
        if (syncProgressBanner != null) {
            if (syncProgressIndicator != null) {
                syncProgressIndicator.setIndeterminate(syncInProgress);
            }
            syncProgressBanner.setVisibility(syncInProgress ? View.VISIBLE : View.GONE);
        }
    }

    private void finishCloudSync() {
        syncInProgress = false;
        updateSyncProgressBanner();
    }

    private static final class CloudSyncResult {
        final CloudProgressSync.Snapshot snapshot;
        final boolean cloudUpdated;

        CloudSyncResult(CloudProgressSync.Snapshot snapshot, boolean cloudUpdated) {
            this.snapshot = snapshot;
            this.cloudUpdated = cloudUpdated;
        }
    }

    private SharedPreferences cloudSyncPreferences() {
        return getSharedPreferences("cloud_sync", MODE_PRIVATE);
    }

    private String lastSyncedHashKey(String userId) {
        return "last_synced_hash_" + userId;
    }

    private String lastSuccessfulSyncKey(String userId) {
        return "last_successful_sync_at_" + userId;
    }

    private void rememberSuccessfulCloudSync(String userId) {
        cloudSyncPreferences().edit()
                .putLong(lastSuccessfulSyncKey(userId), System.currentTimeMillis())
                .apply();
    }

    private void rememberCloudHash(String userId, String hash) {
        cloudSyncPreferences().edit().putString(lastSyncedHashKey(userId), hash).apply();
    }

    private void showHabitScheduleOverrideDialog(LocalDate day) {
        List<TrackerStore.Habit> habits = store.getHabits();
        LinearLayout form = vertical();
        form.addView(text("These choices replace the weekday schedule for "
                + day.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
                + ".", 13, false));
        Set<String> selected = new HashSet<>(store.hasHabitScheduleOverride(day)
                ? store.getHabitScheduleOverride(day) : new HashSet<>());
        if (!store.hasHabitScheduleOverride(day)) {
            for (TrackerStore.Habit habit : habits) {
                if (store.isHabitScheduledOn(habit, day)) selected.add(habit.id);
            }
        }
        List<CheckBox> choices = new ArrayList<>();
        for (TrackerStore.Habit habit : habits) {
            CheckBox choice = new CheckBox(this);
            choice.setText(habit.name);
            choice.setChecked(selected.contains(habit.id));
            styleCheckBox(choice);
            form.addView(choice);
            choices.add(choice);
        }
        if (habits.isEmpty()) addHintTo(form, "Add habits before setting a day schedule.");
        styleDialogContent(form);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Habits for this date")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save day", null);
        if (store.hasHabitScheduleOverride(day)) {
            builder.setNeutralButton("Use weekday schedule", (dialog, which) ->
                    runStoreAction(() -> {
                        store.clearHabitScheduleOverride(day);
                        render();
                    }));
        }
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    Set<String> habitIds = new HashSet<>();
                    for (int i = 0; i < habits.size(); i++) {
                        if (choices.get(i).isChecked()) habitIds.add(habits.get(i).id);
                    }
                    runStoreAction(() -> {
                        store.setHabitScheduleOverride(day, habitIds);
                        render();
                        dialog.dismiss();
                    });
                }));
        dialog.show();
    }

    private void editHabit(TrackerStore.Habit habit) {
        LinearLayout form = vertical();
        EditText name = input("Habit name", InputType.TYPE_CLASS_TEXT);
        if (habit != null) name.setText(habit.name);
        CheckBox core = new CheckBox(this);
        core.setText("Core habit (track streak)");
        styleCheckBox(core);
        if (habit != null) core.setChecked(habit.core);
        form.addView(name);
        form.addView(core);
        form.addView(text("Scheduled days", 13, true));
        CheckBox[] scheduleDays = new CheckBox[7];
        String[] dayNames = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        int habitScheduleMask = habit == null ? 127 : habit.scheduleMask;
        for (int i = 0; i < scheduleDays.length; i++) {
            scheduleDays[i] = new CheckBox(this);
            scheduleDays[i].setText(dayNames[i]);
            styleCheckBox(scheduleDays[i]);
            scheduleDays[i].setChecked((habitScheduleMask & (1 << i)) != 0);
            form.addView(scheduleDays[i]);
        }
        styleDialogContent(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(habit == null ? "Add habit" : "Edit habit")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(habit == null ? "Add" : "Save", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String value = name.getText().toString().trim();
                    if (value.isEmpty()) {
                        name.setError("Enter a habit name");
                        return;
                    }
                    int computedScheduleMask = 0;
                    for (int i = 0; i < scheduleDays.length; i++) {
                        if (scheduleDays[i].isChecked()) computedScheduleMask |= 1 << i;
                    }
                    final int scheduleMask = computedScheduleMask;
                    if (scheduleMask == 0) {
                        name.setError("Choose at least one scheduled day");
                        return;
                    }
                    runStoreAction(() -> {
                        if (habit == null) store.addHabit(value, core.isChecked(), scheduleMask);
                        else store.updateHabit(habit.id, value, core.isChecked(),
                                false, scheduleMask);
                        render();
                        dialog.dismiss();
                    });
                }));
        if (habit != null) {
            dialog.setButton(AlertDialog.BUTTON_NEUTRAL, "More", (d, which) -> {});
        }
        dialog.show();
        if (habit != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view ->
                    new AlertDialog.Builder(this)
                            .setTitle("Habit options")
                            .setItems(new String[]{"Archive habit", "Delete permanently"},
                                    (choice, index) -> {
                                        if (index == 0) {
                                            runStoreAction(() -> {
                                                store.updateHabit(habit.id, habit.name,
                                                        habit.core, true, habit.scheduleMask);
                                                dialog.dismiss();
                                                render();
                                                Snackbar.make(content, "Habit archived", Snackbar.LENGTH_LONG)
                                                        .setAction("Undo", undoView -> runStoreAction(() -> {
                                                            store.updateHabit(habit.id, habit.name,
                                                                    habit.core, false, habit.scheduleMask);
                                                            render();
                                                        })).show();
                                            });
                                        } else {
                                            new AlertDialog.Builder(this)
                                                    .setTitle("Delete habit permanently?")
                                                    .setMessage("This also removes its saved daily check-ins.")
                                                    .setNegativeButton("Cancel", null)
                                                    .setPositiveButton("Delete",
                                                            (d, which) -> runStoreAction(() -> {
                                                                TrackerStore.Habit removed = habit;
                                                                store.deleteHabit(habit.id);
                                                                dialog.dismiss();
                                                                render();
                                                                Snackbar.make(content, "Habit deleted", Snackbar.LENGTH_LONG)
                                                                        .setAction("Undo", undoView -> runStoreAction(() -> {
                                                                            store.restoreHabit(removed);
                                                                            render();
                                                                        })).show();
                                                            })).show();
                                        }
                                    }).show());
        }
    }

    private void renderTargets() {
        sectionTitle("Goals & targets");
        sectionTitle("Log a measurement");
        LinearLayout entryForm = addCardBody(content, Color.parseColor(GREEN));
        EditText entryDate = input("Date (YYYY-MM-DD)", InputType.TYPE_CLASS_DATETIME);
        entryDate.setText(LocalDate.now().toString());
        makeDatePicker(entryDate, "Target date", true);
        addFieldLabel(entryForm, "DATE");
        EditText habit = input("Habit name", InputType.TYPE_CLASS_TEXT);
        EditText target = input("Target", InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText actual = input("Actual", InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText notes = input("Notes (optional)", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        entryForm.addView(entryDate);
        addFieldLabel(entryForm, "MEASUREMENT");
        entryForm.addView(habit);
        addFieldLabel(entryForm, "TARGET");
        entryForm.addView(target);
        addFieldLabel(entryForm, "ACTUAL");
        entryForm.addView(actual);
        addFieldLabel(entryForm, "NOTES");
        entryForm.addView(notes);
        addPrimaryButton(entryForm, "Save target entry", () -> {
            LocalDate day = parseDate(entryDate, "Date");
            Double goal = parseNumber(target, "Target", true);
            Double value = parseNumber(actual, "Actual", false);
            if (day == null || goal == null || value == null) return;
            if (day.isAfter(LocalDate.now())) {
                entryDate.setError("Choose today or an earlier date for an actual result");
                return;
            }
            if (habit.getText().toString().trim().isEmpty()) {
                habit.setError("Enter a habit name");
                return;
            }
            runStoreAction(() -> {
                store.addTarget(day.toString(), habit.getText().toString(), goal, value,
                        notes.getText().toString());
                Toast.makeText(this, "Target entry saved", Toast.LENGTH_SHORT).show();
                render();
            });
        });

        sectionTitle("History & filters");
        LinearLayout filterForm = addCardBody(content, getColor(R.color.outline));
        EditText filterHabit = input("Habit contains", InputType.TYPE_CLASS_TEXT);
        EditText from = input("From date (optional)", InputType.TYPE_CLASS_DATETIME);
        EditText to = input("To date (optional)", InputType.TYPE_CLASS_DATETIME);
        makeDatePicker(from, "From date", true);
        makeDatePicker(to, "To date", true);
        filterForm.addView(filterHabit);
        filterForm.addView(from);
        filterForm.addView(to);
        addSecondaryButton(filterForm, "Apply filters", () -> {
            LocalDate start = optionalDate(from, "From date");
            LocalDate end = optionalDate(to, "To date");
            if (from.getText().length() > 0 && start == null
                    || to.getText().length() > 0 && end == null) return;
            if (start != null && end != null && start.isAfter(end)) {
                to.setError("Must not be before From date");
                return;
            }
            displayTargetEntries(filterHabit.getText().toString(), start, end);
        });
        displayTargetEntries("", null, null);
    }

    private void showTargetEntryDialog() {
        LinearLayout form = vertical();
        EditText date = input("Date (YYYY-MM-DD)", InputType.TYPE_CLASS_DATETIME);
        date.setText(LocalDate.now().toString());
        makeDatePicker(date, "Target date", true);
        EditText habit = input("Goal or habit name", InputType.TYPE_CLASS_TEXT);
        EditText target = input("Target", InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText actual = input("Actual", InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText notes = input("Notes (optional)", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        form.addView(text("Record a goal and how much you achieved.", 13, false));
        form.addView(date);
        form.addView(habit);
        form.addView(target);
        form.addView(actual);
        form.addView(notes);
        styleDialogContent(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Log a goal result")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    LocalDate day = parseDate(date, "Date");
                    Double goal = parseNumber(target, "Target", true);
                    Double result = parseNumber(actual, "Actual", false);
                    if (day == null || goal == null || result == null) return;
                    if (day.isAfter(LocalDate.now())) {
                        date.setError("Choose today or an earlier date");
                        return;
                    }
                    String name = habit.getText().toString().trim();
                    if (name.isEmpty()) {
                        habit.setError("Enter a goal or habit name");
                        return;
                    }
                    runStoreAction(() -> {
                        store.addTarget(day.toString(), name, goal, result,
                                notes.getText().toString().trim());
                        dialog.dismiss();
                        render();
                    });
                }));
        dialog.show();
    }

    private void displayTargetEntries(String filter, LocalDate from, LocalDate to) {
        removeDynamicTargetList();
        LinearLayout list = new LinearLayout(this);
        list.setTag("target-list");
        list.setOrientation(LinearLayout.VERTICAL);
        content.addView(list);
        List<TrackerStore.TargetEntry> entries = new ArrayList<>(store.getTargets());
        Collections.sort(entries, (a, b) -> b.date.compareTo(a.date));
        int count = 0;
        for (TrackerStore.TargetEntry entry : entries) {
            LocalDate day;
            try { day = LocalDate.parse(entry.date); }
            catch (RuntimeException ignored) { continue; }
            if (!entry.habit.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT))
                    || from != null && day.isBefore(from)
                    || to != null && day.isAfter(to)) continue;
            String line = entry.date + " · " + entry.habit + "\n"
                    + entry.actual + "/" + entry.target + " · "
                    + ("true".equals(entry.hit) ? "Hit target" : "Missed target")
                    + (entry.notes.isEmpty() ? "" : "\n" + entry.notes);
            addCardTo(list, line, "true".equals(entry.hit) ? GREEN : AMBER);
            count++;
        }
        if (count == 0) addHintTo(list, "No matching entries.");
    }

    private void removeDynamicTargetList() {
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View child = content.getChildAt(i);
            if ("target-list".equals(child.getTag())) content.removeViewAt(i);
        }
    }

    private void addFocusHero() {
        LinearLayout hero = vertical();

        LinearLayout heroContent = row();
        heroContent.setPadding(dp(4), dp(8), dp(4), dp(12));
        LinearLayout copy = vertical();
        TextView headline = text("Focus, one step at a time.", 18, true);
        headline.setTextColor(Color.parseColor(PAGE_TEXT));
        copy.addView(headline);

        TextView subtitle = text("A little focus can grow into real progress.", 12, false);
        subtitle.setTextColor(Color.parseColor(PAGE_MUTED));
        subtitle.setPadding(0, dp(2), 0, 0);
        copy.addView(subtitle);
        heroContent.addView(copy, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        focusSprout = new FocusSproutView();
        focusSprout.setDarkBackground(true);
        LinearLayout.LayoutParams plantParams = new LinearLayout.LayoutParams(dp(44), dp(44));
        plantParams.setMarginStart(dp(8));
        heroContent.addView(focusSprout, plantParams);

        hero.addView(heroContent);
        LinearLayout.LayoutParams heroParams = cardParams();
        heroParams.setMargins(0, dp(2), 0, dp(10));
        this.content.addView(hero, heroParams);
    }

    private void renderClock() {
        pageHeader("Clock", "");
        LinearLayout sections = row();
        String[] labels = {"Alarm", "Timer", "Stopwatch"};
        for (String section : labels) {
            MaterialButton button = miniButton(section);
            styleModeButton(button, section.equals(clockSection));
            button.setMinWidth(0);
            button.setTextSize(10);
            button.setPadding(dp(2), 0, dp(2), 0);
            button.setContentDescription("Show " + section.toLowerCase(Locale.ROOT));
            button.setOnClickListener(view -> selectClockSection(section));
            LinearLayout.LayoutParams sectionParams =
                    new LinearLayout.LayoutParams(0, dp(48), 1);
            sectionParams.setMargins(dp(3), 0, dp(3), 0);
            sections.addView(button, sectionParams);
        }
        content.addView(sections, cardParams());
        renderTimerAlarmControls();

        switch (clockSection) {
            case "Timer":
                stopwatchMode = false;
                renderSessions();
                break;
            case "Stopwatch":
                stopwatchMode = true;
                renderSessions();
                break;
            default:
                renderClockAlarms();
                break;
        }
    }

    private void renderNotes() {
        if (!editingNoteId.isEmpty()) {
            NoteStore.Note note = NoteStore.find(this, editingNoteId);
            if (note == null && pendingNewNote != null
                    && pendingNewNote.id.equals(editingNoteId)) {
                note = pendingNewNote;
            }
            if (note == null) {
                editingNoteId = "";
            } else {
                renderNoteEditor(note);
                return;
            }
        }

        if ("To-do".equals(notesMode)) {
            renderTodoPage();
            return;
        }

        LinearLayout titleRow = row();
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = text(noteFolderFilter, 22, true);
        heading.setContentDescription("Choose notes folder");
        heading.setOnClickListener(this::showNotesFolderMenu);
        titleRow.addView(heading, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        MaterialButton folderMenu = miniButton("▾");
        folderMenu.setContentDescription("Choose notes folder");
        folderMenu.setOnClickListener(this::showNotesFolderMenu);
        titleRow.addView(folderMenu);
        content.addView(titleRow, cardParams());

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("Search");
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(Color.WHITE);
        search.setTextSize(14);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackground(roundedBackground(BUTTON_SURFACE, BUTTON_OUTLINE, 12, 1));
        content.addView(search, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));

        LinearLayout noteList = vertical();
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        listParams.topMargin = dp(8);
        content.addView(noteList, listParams);
        renderNoteCards(noteList, "");
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start,
                    int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start,
                    int before, int count) {
                renderNoteCards(noteList, value.toString());
            }
            @Override public void afterTextChanged(Editable value) {}
        });

        LinearLayout addRow = row();
        addRow.setGravity(Gravity.END);
        MaterialButton add = primaryButton();
        add.setIcon(null);
        add.setText("＋");
        add.setTextSize(20);
        add.setContentDescription("Create a note");
        add.setOnClickListener(view -> {
            pendingNewNote = NoteStore.create();
            noteEditorFolder = noteFolderFilter.equals("All Notes")
                    ? NoteStore.DEFAULT_FOLDER : noteFolderFilter;
            noteImageUri = "";
            noteReminderAt = 0L;
            noteUndo.clear();
            noteRedo.clear();
            editingNoteId = pendingNewNote.id;
            render();
        });
        addRow.addView(add);
        LinearLayout.LayoutParams addParams = cardParams();
        addParams.topMargin = dp(8);
        content.addView(addRow, addParams);
    }

    private void showNotesFolderMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("All Notes").setOnMenuItemClickListener(item -> {
            noteFolderFilter = "All Notes";
            render();
            return true;
        });
        for (String folder : NoteStore.getFolders(this)) {
            menu.getMenu().add(folder).setOnMenuItemClickListener(item -> {
                noteFolderFilter = folder;
                render();
                return true;
            });
        }
        menu.getMenu().add("＋ New folder").setOnMenuItemClickListener(item -> {
            showCreateNoteFolderDialog();
            return true;
        });
        menu.show();
    }

    private void showCreateNoteFolderDialog() {
        EditText name = input("Folder name", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        new AlertDialog.Builder(this).setTitle("New folder").setView(name)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create", (dialog, which) -> {
                    String folder = name.getText().toString().trim();
                    if (folder.isEmpty()) {
                        Toast.makeText(this, "Enter a folder name.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        NoteStore.createFolder(this, folder);
                        if (!editingNoteId.isEmpty()) {
                            saveNoteEdits();
                            noteEditorFolder = folder;
                            saveNoteEdits();
                        } else {
                            noteFolderFilter = folder;
                        }
                        render();
                    } catch (IllegalArgumentException | IllegalStateException exception) {
                        Log.e(TAG, "Could not create note folder", exception);
                        showError(exception);
                    }
                }).show();
    }

    private void renderNoteCards(LinearLayout noteList, String query) {
        noteList.removeAllViews();
        String normalizedQuery = query.trim().toLowerCase(Locale.ROOT);
        List<NoteStore.Note> notes = NoteStore.getNotes(this, noteFolderFilter);
        int visibleCount = 0;
        for (NoteStore.Note note : notes) {
            String plainBody = Html.fromHtml(note.body, Html.FROM_HTML_MODE_LEGACY).toString();
            if (!note.title.toLowerCase(Locale.ROOT).contains(normalizedQuery)
                    && !plainBody.toLowerCase(Locale.ROOT).contains(normalizedQuery)) {
                continue;
            }
            visibleCount++;
            LinearLayout card = row();
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setBackground(roundedBackground(BUTTON_SURFACE, BUTTON_OUTLINE, 14, 1));
            LinearLayout details = vertical();
            details.addView(text(note.title.trim().isEmpty() ? "Untitled" : note.title,
                    15, true));
            String date = Instant.ofEpochMilli(note.updatedAt).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("MM/dd  ◷ h:mm a", Locale.getDefault()));
            addCardHintTo(details, date);
            String preview = plainBody.trim().replace('\n', ' ');
            if (!preview.isEmpty()) {
                if (preview.length() > 100) preview = preview.substring(0, 100).trim() + "…";
                details.addView(text(preview, 12, false));
            }
            addCardHintTo(details, "▱ " + note.folder);
            card.addView(details, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            if (!note.imageUri.isEmpty()) {
                ImageView thumbnail = new ImageView(this);
                thumbnail.setContentDescription("Attached note image");
                thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
                try {
                    thumbnail.setImageURI(Uri.parse(note.imageUri));
                    card.addView(thumbnail, new LinearLayout.LayoutParams(dp(54), dp(54)));
                } catch (RuntimeException exception) {
                    Log.w(TAG, "Could not load note image preview", exception);
                }
            }
            card.setFocusable(true);
            card.setClickable(true);
            card.setOnClickListener(view -> {
                editingNoteId = note.id;
                pendingNewNote = null;
                noteEditorFolder = note.folder;
                noteImageUri = note.imageUri;
                noteReminderAt = note.reminderAt;
                noteUndo.clear();
                noteRedo.clear();
                render();
            });
            LinearLayout.LayoutParams noteParams = cardParams();
            noteParams.bottomMargin = dp(8);
            noteList.addView(card, noteParams);
        }
        if (visibleCount == 0) {
            TextView empty = text(normalizedQuery.isEmpty()
                    ? "No notes yet. Tap New note to write one."
                    : "No notes match your search.", 14, false);
            empty.setPadding(dp(12), dp(20), dp(12), dp(20));
            empty.setGravity(Gravity.CENTER);
            noteList.addView(empty);
        }
    }

    private void renderTodoPage() {
        pageHeader("To-do", "");
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("Search");
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(Color.WHITE);
        search.setTextSize(14);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackground(roundedBackground(BUTTON_SURFACE, BUTTON_OUTLINE, 12, 1));
        content.addView(search, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));

        LinearLayout taskList = vertical();
        LinearLayout.LayoutParams listParams = cardParams();
        listParams.topMargin = dp(8);
        content.addView(taskList, listParams);
        renderTodoItems(taskList, "");
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start,
                    int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start,
                    int before, int count) {
                renderTodoItems(taskList, value.toString());
            }
            @Override public void afterTextChanged(Editable value) {}
        });

        LinearLayout addRow = row();
        addRow.setGravity(Gravity.END);
        MaterialButton add = primaryButton();
        add.setIcon(null);
        add.setText("＋");
        add.setTextSize(20);
        add.setContentDescription("Add a to-do item");
        add.setOnClickListener(view -> showTodoEditor(null));
        addRow.addView(add);
        LinearLayout.LayoutParams addParams = cardParams();
        addParams.topMargin = dp(8);
        content.addView(addRow, addParams);
    }

    private void renderTodoItems(LinearLayout parent, String query) {
        parent.removeAllViews();
        String normalized = query.trim().toLowerCase(Locale.ROOT);
        List<TodoStore.Task> pending = new ArrayList<>();
        List<TodoStore.Task> completed = new ArrayList<>();
        for (TodoStore.Task task : TodoStore.getTasks(this)) {
            if (!task.title.toLowerCase(Locale.ROOT).contains(normalized)) continue;
            (task.isComplete() ? completed : pending).add(task);
        }
        for (TodoStore.Task task : pending) addTodoCard(parent, task);

        if (!completed.isEmpty()) {
            LinearLayout completedHeader = row();
            completedHeader.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = text("Completed", 13, false);
            completedHeader.addView(label, new LinearLayout.LayoutParams(0,
                    dp(42), 1));
            MaterialButton toggle = miniButton(completedTodosExpanded ? "⌃" : "⌄");
            toggle.setContentDescription(completedTodosExpanded
                    ? "Hide completed to-do items" : "Show completed to-do items");
            toggle.setOnClickListener(view -> {
                completedTodosExpanded = !completedTodosExpanded;
                renderTodoItems(parent, query);
            });
            completedHeader.addView(toggle);
            parent.addView(completedHeader);
            if (completedTodosExpanded || !normalized.isEmpty()) {
                for (TodoStore.Task task : completed) addTodoCard(parent, task);
            }
        }
        if (pending.isEmpty() && completed.isEmpty()) {
            TextView empty = text(normalized.isEmpty()
                    ? "No tasks yet. Tap + to add one." : "No tasks match your search.",
                    14, false);
            empty.setPadding(dp(12), dp(20), dp(12), dp(20));
            empty.setGravity(Gravity.CENTER);
            parent.addView(empty);
        }
    }

    private void addTodoCard(LinearLayout parent, TodoStore.Task task) {
        LinearLayout card = row();
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(8), dp(12), dp(8));
        card.setBackground(roundedBackground(BUTTON_SURFACE, BUTTON_OUTLINE, 12, 1));
        RadioButton check = new RadioButton(this);
        check.setButtonTintList(buttonStateColors(GREEN, "#7A9588"));
        check.setChecked(task.isComplete());
        check.setContentDescription(task.isComplete()
                ? "Mark task incomplete: " + task.title : "Mark task complete: " + task.title);
        check.setOnClickListener(view -> {
            TodoStore.setCompleted(this, task.id, check.isChecked());
            render();
        });
        card.addView(check);
        LinearLayout details = vertical();
        TextView title = text(task.title, 14, false);
        if (task.isComplete()) {
            title.setPaintFlags(title.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        }
        details.addView(title);
        if (task.isComplete()) {
            String date = Instant.ofEpochMilli(task.completedAt).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("MM/dd h:mm a", Locale.getDefault()));
            addCardHintTo(details, date);
        }
        card.addView(details, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.setOnClickListener(view -> showTodoEditor(task));
        card.setOnLongClickListener(view -> {
            new AlertDialog.Builder(this).setTitle("Delete task?")
                    .setMessage(task.title)
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (dialog, which) -> {
                        TodoStore.delete(this, task.id);
                        render();
                    }).show();
            return true;
        });
        LinearLayout.LayoutParams params = cardParams();
        params.bottomMargin = dp(8);
        parent.addView(card, params);
    }

    private void showTodoEditor(TodoStore.Task task) {
        EditText title = input("Add a task", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        if (task != null) title.setText(task.title);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(task == null ? "New task" : "Edit task")
                .setView(title)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(task == null ? "Add" : "Save", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String value = title.getText().toString().trim();
                    if (value.isEmpty()) {
                        title.setError("Enter a task.");
                        return;
                    }
                    try {
                        if (task == null) TodoStore.create(this, value);
                        else TodoStore.rename(this, task.id, value);
                        dialog.dismiss();
                        render();
                    } catch (IllegalArgumentException | IllegalStateException exception) {
                        Log.e(TAG, "Could not save to-do item", exception);
                        showError(exception);
                    }
                }));
        dialog.show();
    }

    private void renderNoteEditor(NoteStore.Note note) {
        boolean isDraft = pendingNewNote != null && pendingNewNote.id.equals(note.id);
        if (!isDraft) {
            noteEditorFolder = note.folder;
            noteImageUri = note.imageUri;
            noteReminderAt = note.reminderAt;
        }
        LinearLayout toolbar = row();
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton back = outlinedButton();
        back.setText("‹");
        back.setContentDescription("Back to all notes");
        back.setOnClickListener(view -> closeNoteEditor());
        toolbar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(44)));
        TextView toolbarTitle = text("Notes", 17, true);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        titleParams.setMarginStart(dp(10));
        toolbar.addView(toolbarTitle, titleParams);
        MaterialButton undo = miniButton("↶");
        undo.setContentDescription("Undo note edit");
        undo.setOnClickListener(view -> undoNoteEdit());
        toolbar.addView(undo);
        MaterialButton redo = miniButton("↷");
        redo.setContentDescription("Redo note edit");
        redo.setOnClickListener(view -> redoNoteEdit());
        toolbar.addView(redo);
        MaterialButton done = primaryButton();
        done.setText("Done");
        done.setOnClickListener(view -> closeNoteEditor());
        toolbar.addView(done);
        content.addView(toolbar, cardParams());

        EditText title = new EditText(this);
        noteTitleInput = title;
        title.setSingleLine(true);
        title.setTextSize(22);
        title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        title.setTextColor(Color.WHITE);
        title.setHintTextColor(Color.WHITE);
        title.setHint("Title");
        title.setPadding(dp(4), dp(12), dp(4), dp(6));
        title.setBackgroundColor(Color.TRANSPARENT);
        title.setText(note.title);
        content.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView date = text(Instant.ofEpochMilli(note.updatedAt).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a",
                        Locale.getDefault())), 12, false);
        content.addView(date);

        LinearLayout metadata = row();
        metadata.setGravity(Gravity.CENTER_VERTICAL);
        MaterialButton folder = miniButton("▱  " + noteEditorFolder + "  ▾");
        folder.setAllCaps(false);
        folder.setContentDescription("Choose note folder");
        folder.setOnClickListener(view -> showNoteEditorFolderMenu(folder));
        metadata.addView(folder);
        if (noteReminderAt > 0L) {
            String remindAt = Instant.ofEpochMilli(noteReminderAt).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("MMM d · h:mm a", Locale.getDefault()));
            addCardHintTo(metadata, "◷ " + remindAt);
        }
        content.addView(metadata, cardParams());

        if (!noteImageUri.isEmpty()) {
            ImageView image = new ImageView(this);
            image.setContentDescription("Attached note image");
            image.setAdjustViewBounds(true);
            image.setMaxHeight(dp(200));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            try {
                image.setImageURI(Uri.parse(noteImageUri));
                content.addView(image, cardParams());
            } catch (RuntimeException exception) {
                Log.w(TAG, "Could not load attached note image", exception);
            }
        }

        EditText body = new EditText(this);
        noteBodyInput = body;
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setTextSize(16);
        body.setTextColor(Color.WHITE);
        body.setHintTextColor(Color.WHITE);
        body.setHint("Note something down");
        body.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        body.setMinHeight(dp(240));
        body.setPadding(dp(4), dp(18), dp(4), dp(12));
        body.setBackgroundColor(Color.TRANSPARENT);
        body.setContentDescription("Note body. Tap a radio marker to select one checklist item.");
        body.setText(Html.fromHtml(note.body.replace("☐", String.valueOf(
                        NOTE_CHECKLIST_UNCHECKED)).replace("☑", String.valueOf(
                        NOTE_CHECKLIST_CHECKED)), Html.FROM_HTML_MODE_LEGACY));
        normalizeNoteChecklistSelection(body.getText());
        body.setOnTouchListener(this::handleNoteChecklistTouch);
        content.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextWatcher autoSave = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start,
                    int count, int after) {
                if (noteHistoryMutation) return;
                if (noteUndo.isEmpty() || !noteUndo.get(noteUndo.size() - 1).equals(
                        value.toString())) {
                    if (noteUndo.size() >= 60) noteUndo.remove(0);
                    noteUndo.add(value.toString());
                }
                noteRedo.clear();
            }
            @Override public void onTextChanged(CharSequence value, int start,
                    int before, int count) {
                scheduleNoteSave();
            }
            @Override public void afterTextChanged(Editable value) {}
        };
        title.addTextChangedListener(autoSave);
        body.addTextChangedListener(autoSave);

        renderNoteEditorActions();

        MaterialButton delete = outlinedButton();
        stylePageOutlinedButton(delete);
        delete.setText("Delete note");
        delete.setOnClickListener(view -> new AlertDialog.Builder(this)
                .setTitle("Delete this note?")
                .setMessage("This note will be removed from this device.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    cancelPendingNoteSave();
                    NoteReminderScheduler.cancel(this, note.id);
                    NoteStore.delete(this, note.id);
                    pendingNewNote = null;
                    noteTitleInput = null;
                    noteBodyInput = null;
                    editingNoteId = "";
                    noteUndo.clear();
                    noteRedo.clear();
                    render();
                }).show());
        LinearLayout.LayoutParams deleteParams = cardParams();
        deleteParams.topMargin = dp(8);
        content.addView(delete, deleteParams);
    }

    private void renderNoteEditorActions() {
        notesEditorToolbar.removeAllViews();
        addNoteAction("Image", "Attach an image", this::pickNoteImage);
        addNoteAction("Voice", "Add text by voice", this::dictateNoteText);
        addNoteAction("Aa", "Format selected text", this::showNoteFormattingMenu);
        addNoteAction("☑", "Insert checklist item", this::insertNoteChecklistItem);
        addNoteAction("◷", noteReminderAt > 0L ? "Change note reminder" : "Set note reminder",
                this::showNoteReminderMenu);
    }

    private void addNoteAction(String label, String description, Runnable action) {
        MaterialButton button = miniButton(label);
        button.setMinWidth(0);
        button.setAllCaps(false);
        button.setTextSize(11);
        button.setContentDescription(description);
        button.setOnClickListener(view -> action.run());
        notesEditorToolbar.addView(button, new LinearLayout.LayoutParams(0,
                dp(48), 1));
    }

    private void pickNoteImage() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(pick, REQUEST_NOTE_IMAGE);
        } catch (ActivityNotFoundException exception) {
            Log.e(TAG, "No image picker is available", exception);
            Toast.makeText(this, "No image picker is available on this device.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void dictateNoteText() {
        Intent speech = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your note");
        try {
            startActivityForResult(speech, REQUEST_NOTE_VOICE);
        } catch (ActivityNotFoundException exception) {
            Log.e(TAG, "No speech recognition service is available", exception);
            Toast.makeText(this, "Voice input is not available on this device.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showNoteFormattingMenu() {
        PopupMenu menu = new PopupMenu(this, notesEditorToolbar.getChildAt(2));
        menu.getMenu().add("Bold").setOnMenuItemClickListener(item -> {
            applyNoteFormatting(Typeface.BOLD, 0);
            return true;
        });
        menu.getMenu().add("Italic").setOnMenuItemClickListener(item -> {
            applyNoteFormatting(Typeface.ITALIC, 0);
            return true;
        });
        menu.getMenu().add("Underline").setOnMenuItemClickListener(item -> {
            applyNoteFormatting(0, 1);
            return true;
        });
        menu.getMenu().add("Strikethrough").setOnMenuItemClickListener(item -> {
            applyNoteFormatting(0, 2);
            return true;
        });
        menu.show();
    }

    private void applyNoteFormatting(int style, int decoration) {
        if (noteBodyInput == null) return;
        Editable editable = noteBodyInput.getText();
        int start = noteBodyInput.getSelectionStart();
        int end = noteBodyInput.getSelectionEnd();
        if (start < 0 || end < 0) return;
        if (start == end) {
            start = editable.toString().lastIndexOf('\n', Math.max(0, start - 1)) + 1;
            int newline = editable.toString().indexOf('\n', start);
            end = newline < 0 ? editable.length() : newline;
        }
        if (start == end) {
            Toast.makeText(this, "Select text or type a line to format it.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        Class<?> spanType = decoration == 1 ? UnderlineSpan.class
                : decoration == 2 ? StrikethroughSpan.class : StyleSpan.class;
        boolean alreadyApplied = false;
        Object[] existing = editable.getSpans(start, end, spanType);
        for (Object span : existing) {
            if (span instanceof StyleSpan && ((StyleSpan) span).getStyle() != style) continue;
            editable.removeSpan(span);
            alreadyApplied = true;
        }
        if (!alreadyApplied) {
            Object span = decoration == 1 ? new UnderlineSpan()
                    : decoration == 2 ? new StrikethroughSpan() : new StyleSpan(style);
            editable.setSpan(span, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        noteBodyInput.setSelection(Math.min(end, editable.length()));
        scheduleNoteSave();
    }

    private void insertNoteChecklistItem() {
        if (noteBodyInput == null) return;
        Editable editable = noteBodyInput.getText();
        int start = Math.max(0, noteBodyInput.getSelectionStart());
        int end = Math.max(start, noteBodyInput.getSelectionEnd());
        String selected = editable.subSequence(start, end).toString();
        StringBuilder checklist = new StringBuilder();
        if (selected.isEmpty()) {
            int lineStart = editable.toString().lastIndexOf('\n', Math.max(0, start - 1)) + 1;
            if (start == lineStart && start < editable.length()
                    && isNoteChecklistMarker(editable.charAt(start))) {
                noteBodyInput.setSelection(Math.min(start + 2, editable.length()));
                return;
            }
            checklist.append(NOTE_CHECKLIST_UNCHECKED).append(' ');
            start = lineStart;
            end = lineStart;
        } else {
            String[] lines = selected.split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) checklist.append('\n');
                checklist.append(NOTE_CHECKLIST_UNCHECKED).append(' ').append(lines[i]);
            }
        }
        editable.replace(start, end, checklist);
        noteBodyInput.setSelection(start + checklist.length());
    }

    private boolean handleNoteChecklistTouch(View view, MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP || noteBodyInput == null) return false;
        int offset = noteBodyInput.getOffsetForPosition(event.getX(), event.getY());
        Editable editable = noteBodyInput.getText();
        if (offset < 0 || offset > editable.length()) return false;
        int lineStart = editable.toString().lastIndexOf('\n', Math.max(0, offset - 1)) + 1;
        if (lineStart >= editable.length() || offset > lineStart + 2
                || !isNoteChecklistMarker(editable.charAt(lineStart))) return false;

        char selectedMarker = editable.charAt(lineStart) == NOTE_CHECKLIST_CHECKED
                ? NOTE_CHECKLIST_UNCHECKED : NOTE_CHECKLIST_CHECKED;
        int position = noteBodyInput.getSelectionStart();
        String text = editable.toString();
        for (int cursor = 0; cursor < editable.length();) {
            int currentLineStart = cursor;
            if (isNoteChecklistMarker(text.charAt(currentLineStart))) {
                editable.replace(currentLineStart, currentLineStart + 1,
                        String.valueOf(currentLineStart == lineStart
                                ? selectedMarker : NOTE_CHECKLIST_UNCHECKED));
            }
            int newline = text.indexOf('\n', cursor);
            cursor = newline < 0 ? editable.length() : newline + 1;
        }
        noteBodyInput.setSelection(Math.max(0, Math.min(position, editable.length())));
        return true;
    }

    private void normalizeNoteChecklistSelection(Editable editable) {
        boolean foundSelected = false;
        String text = editable.toString();
        for (int cursor = 0; cursor < editable.length();) {
            int lineStart = cursor;
            if (text.charAt(lineStart) == NOTE_CHECKLIST_CHECKED) {
                if (foundSelected) editable.replace(lineStart, lineStart + 1,
                        String.valueOf(NOTE_CHECKLIST_UNCHECKED));
                else foundSelected = true;
            }
            int newline = text.indexOf('\n', cursor);
            cursor = newline < 0 ? editable.length() : newline + 1;
        }
    }

    private boolean isNoteChecklistMarker(char value) {
        return value == NOTE_CHECKLIST_UNCHECKED || value == NOTE_CHECKLIST_CHECKED;
    }

    private void showNoteEditorFolderMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        for (String folderName : NoteStore.getFolders(this)) {
            menu.getMenu().add(folderName).setOnMenuItemClickListener(item -> {
                saveNoteEdits();
                noteEditorFolder = folderName;
                saveNoteEdits();
                render();
                return true;
            });
        }
        menu.getMenu().add("＋ New folder").setOnMenuItemClickListener(item -> {
            showCreateNoteFolderDialog();
            return true;
        });
        menu.show();
    }

    private void showNoteReminderMenu() {
        if (noteReminderAt > 0L) {
            new AlertDialog.Builder(this).setTitle("Note reminder")
                    .setItems(new String[]{"Change reminder", "Remove reminder"},
                            (dialog, which) -> {
                                if (which == 0) showNoteReminderPicker();
                                else {
                                    NoteReminderScheduler.cancel(this, editingNoteId);
                                    noteReminderAt = 0L;
                                    saveNoteEdits();
                                    render();
                                }
                            }).show();
            return;
        }
        showNoteReminderPicker();
    }

    private void showNoteReminderPicker() {
        Calendar now = Calendar.getInstance();
        new DatePickerDialog(this, (datePicker, year, month, day) ->
                new TimePickerDialog(this, (timePicker, hour, minute) -> {
                    Calendar reminder = Calendar.getInstance();
                    reminder.set(year, month, day, hour, minute, 0);
                    reminder.set(Calendar.MILLISECOND, 0);
                    long when = reminder.getTimeInMillis();
                    if (when <= System.currentTimeMillis()) {
                        Toast.makeText(this, "Choose a future reminder time.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    noteReminderAt = when;
                    saveNoteEdits();
                    if (!canPostNoteReminders()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                && ContextCompat.checkSelfPermission(this,
                                Manifest.permission.POST_NOTIFICATIONS)
                                != PackageManager.PERMISSION_GRANTED) {
                            pendingNoteReminderId = editingNoteId;
                            pendingNoteReminderAt = when;
                            requestPermissions(new String[]{
                                    Manifest.permission.POST_NOTIFICATIONS},
                                    REQUEST_NOTE_NOTIFICATIONS);
                        } else {
                            Toast.makeText(this,
                                    "Enable Sylvara notifications to receive note reminders.",
                                    Toast.LENGTH_LONG).show();
                        }
                        return;
                    }
                    NoteReminderScheduler.schedule(this, editingNoteId, when);
                    render();
                }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE),
                        DateFormat.is24HourFormat(this)).show(),
                now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
                .show();
    }

    private void undoNoteEdit() {
        if (noteBodyInput == null || noteUndo.isEmpty()) return;
        noteRedo.add(noteBodyInput.getText().toString());
        String previous = noteUndo.remove(noteUndo.size() - 1);
        noteHistoryMutation = true;
        noteBodyInput.setText(previous);
        noteHistoryMutation = false;
        noteBodyInput.setSelection(noteBodyInput.length());
    }

    private void redoNoteEdit() {
        if (noteBodyInput == null || noteRedo.isEmpty()) return;
        noteUndo.add(noteBodyInput.getText().toString());
        String next = noteRedo.remove(noteRedo.size() - 1);
        noteHistoryMutation = true;
        noteBodyInput.setText(next);
        noteHistoryMutation = false;
        noteBodyInput.setSelection(noteBodyInput.length());
    }

    private void scheduleNoteSave() {
        cancelPendingNoteSave();
        pendingNoteSave = this::saveNoteEdits;
        handler.postDelayed(pendingNoteSave, 350L);
    }

    private boolean canPostNoteReminders() {
        android.app.NotificationManager notifications =
                getSystemService(android.app.NotificationManager.class);
        if (notifications == null || !notifications.areNotificationsEnabled()) return false;
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void cancelPendingNoteSave() {
        if (pendingNoteSave != null) {
            handler.removeCallbacks(pendingNoteSave);
            pendingNoteSave = null;
        }
    }

    private void saveNoteEdits() {
        pendingNoteSave = null;
        if (editingNoteId.isEmpty() || noteTitleInput == null || noteBodyInput == null) return;
        String title = noteTitleInput.getText().toString();
        String body = Html.toHtml(noteBodyInput.getText(),
                Html.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE);
        String plainBody = Html.fromHtml(body, Html.FROM_HTML_MODE_LEGACY).toString().trim();
        plainBody = plainBody.replace("☐", "").replace("☑", "")
                .replace(String.valueOf(NOTE_CHECKLIST_UNCHECKED), "")
                .replace(String.valueOf(NOTE_CHECKLIST_CHECKED), "").trim();
        if (pendingNewNote != null && pendingNewNote.id.equals(editingNoteId)) {
            if (title.trim().isEmpty() && plainBody.isEmpty()
                    && noteImageUri.isEmpty() && noteReminderAt == 0L) return;
            NoteStore.saveNew(this, pendingNewNote, title, body, noteEditorFolder,
                    noteImageUri, noteReminderAt);
            pendingNewNote = null;
            if (noteReminderAt > 0L && canPostNoteReminders()) {
                NoteReminderScheduler.schedule(this, editingNoteId, noteReminderAt);
            }
            return;
        }
        NoteStore.save(this, editingNoteId, title, body, noteEditorFolder,
                noteImageUri, noteReminderAt);
        if (noteReminderAt > 0L && canPostNoteReminders()) {
            NoteReminderScheduler.schedule(this, editingNoteId, noteReminderAt);
        } else if (noteReminderAt == 0L) {
            NoteReminderScheduler.cancel(this, editingNoteId);
        }
    }

    private void closeNoteEditor() {
        cancelPendingNoteSave();
        saveNoteEdits();
        pendingNewNote = null;
        noteTitleInput = null;
        noteBodyInput = null;
        editingNoteId = "";
        noteUndo.clear();
        noteRedo.clear();
        render();
    }

    private void selectClockSection(String section) {
        if ("Timer".equals(section) || "Stopwatch".equals(section)) {
            boolean wantsStopwatch = "Stopwatch".equals(section);
            if (timerRunning && timerStopwatch != wantsStopwatch) {
                Snackbar.make(content, "Stop the active clock before switching modes.",
                        Snackbar.LENGTH_LONG).show();
                return;
            }
            stopwatchMode = wantsStopwatch;
            getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                    .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH_MODE, wantsStopwatch)
                    .apply();
        }
        clockSection = section;
        render();
    }

    private void openClockSection(String section) {
        if ("Clock".equals(activeTab)) {
            selectClockSection(section);
            return;
        }
        clockSection = section;
        if ("Timer".equals(section) || "Stopwatch".equals(section)) {
            stopwatchMode = "Stopwatch".equals(section);
            getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                    .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH_MODE, stopwatchMode)
                    .apply();
        }
        selectTab("Clock");
        scroll.post(() -> scroll.scrollTo(0, 0));
    }

    private boolean isFocusClockVisible() {
        return "Clock".equals(activeTab)
                && ("Timer".equals(clockSection) || "Stopwatch".equals(clockSection));
    }

    private void renderStudy() {
        pageHeader("Study", "");
        LinearLayout sections = row();
        MaterialButton sessionsTab = miniButton("Sessions");
        MaterialButton progressTab = miniButton("Progress");
        styleModeButton(sessionsTab, "Sessions".equals(studySection));
        styleModeButton(progressTab, "Progress".equals(studySection));
        sessionsTab.setContentDescription("Show study sessions and reading logs");
        progressTab.setContentDescription("Show study progress and weekly review");
        sessionsTab.setOnClickListener(view -> selectStudySection("Sessions"));
        progressTab.setOnClickListener(view -> selectStudySection("Progress"));
        sections.addView(sessionsTab, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(0, dp(48), 1);
        progressParams.setMarginStart(dp(8));
        sections.addView(progressTab, progressParams);
        content.addView(sections, cardParams());
        if ("Progress".equals(studySection)) {
            renderReviews();
            return;
        }

        MaterialButton timerButton = primaryButton();
        timerButton.setText(timerRunning ? "Return to active clock" : "Open timer");
        timerButton.setIcon(getDrawable(R.drawable.ic_tab_clock));
        timerButton.setIconTint(android.content.res.ColorStateList.valueOf(
                Color.parseColor(BUTTON_DARK)));
        timerButton.setIconSize(dp(20));
        timerButton.setOnClickListener(view ->
                openClockSection(timerRunning && timerStopwatch ? "Stopwatch" : "Timer"));
        content.addView(timerButton, cardParams());

        LinearLayout historyHeader = row();
        historyHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView historyTitle = text("Focus session history", 18, true);
        historyHeader.addView(historyTitle, new LinearLayout.LayoutParams(
                0, dp(48), 1));
        MaterialButton historyToggle = miniButton(
                sessionHistoryExpanded ? "Hide" : "Show");
        stylePageOutlinedButton(historyToggle);
        historyToggle.setContentDescription(sessionHistoryExpanded
                ? "Hide focus session history" : "Show focus session history");
        historyToggle.setOnClickListener(view -> {
            sessionHistoryExpanded = !sessionHistoryExpanded;
            getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE).edit()
                    .putBoolean("session_history_expanded", sessionHistoryExpanded).apply();
            render();
        });
        historyHeader.addView(historyToggle);
        content.addView(historyHeader, cardParams());
        if (sessionHistoryExpanded) renderSessionHistory();

        LinearLayout readingHeader = row();
        readingHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView readingTitle = text("Log reading", 18, true);
        readingHeader.addView(readingTitle, new LinearLayout.LayoutParams(
                0, dp(48), 1));
        MaterialButton readingToggle = miniButton(readingFormExpanded ? "Hide" : "Show");
        stylePageOutlinedButton(readingToggle);
        readingToggle.setContentDescription(readingFormExpanded
                ? "Hide reading log form" : "Show reading log form");
        readingToggle.setOnClickListener(view -> {
            readingFormExpanded = !readingFormExpanded;
            getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE).edit()
                    .putBoolean("reading_form_expanded", readingFormExpanded).apply();
            render();
        });
        readingHeader.addView(readingToggle);
        content.addView(readingHeader, cardParams());
        if (readingFormExpanded) renderReadingLogForm();
        renderReadingHistory();
        clearPendingSessionRecap();
    }

    private void selectStudySection(String section) {
        if (section.equals(studySection)) return;
        studySection = section;
        resetScrollOnRender = true;
        render();
    }

    private void renderClockAlarms() {
        LinearLayout alarmHeader = row();
        alarmHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = text("Alarms", 20, true);
        alarmHeader.addView(heading, new LinearLayout.LayoutParams(
                0, dp(48), 1));
        MaterialButton add = miniButton("Add alarm");
        stylePageOutlinedButton(add);
        add.setIcon(getDrawable(R.drawable.ic_action_add));
        add.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        add.setContentDescription("Add an alarm");
        add.setOnClickListener(view -> showUserAlarmEditor(null));
        alarmHeader.addView(add);
        content.addView(alarmHeader, cardParams());
        renderUserAlarms(content);
    }

    private void renderTimerPresets(LinearLayout timerCard) {
        timerCard.addView(fieldLabel("PRESETS"));
        HorizontalScrollView scrollPresets = new HorizontalScrollView(this);
        scrollPresets.setHorizontalScrollBarEnabled(false);
        LinearLayout presetRow = row();
        presetRow.setGravity(Gravity.CENTER_VERTICAL);
        List<String[]> presets = getTimerPresets();
        for (int i = 0; i < presets.size(); i++) {
            int presetIndex = i;
            String[] preset = presets.get(i);
            int seconds = Integer.parseInt(preset[1]);
            LinearLayout presetTile = row();
            presetTile.setGravity(Gravity.CENTER_VERTICAL);
            MaterialButton tile = miniButton(preset[0] + "\n" + formatClock(seconds));
            stylePageOutlinedButton(tile);
            tile.setAllCaps(false);
            tile.setTextSize(12);
            tile.setMinWidth(0);
            tile.setContentDescription("Set timer preset " + preset[0] + ", "
                    + formatClock(seconds) + ". Long press for edit or delete options.");
            tile.setOnClickListener(view -> {
                timerHoursPicker.setValue(seconds / 3600);
                timerMinutePicker.setValue((seconds / 60) % 60);
                timerSecondPicker.setValue(seconds % 60);
                updateTimerPreview();
            });
            tile.setOnLongClickListener(view -> {
                showTimerPresetMenu(presetIndex, tile);
                return true;
            });
            presetTile.addView(tile, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(76)));
            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(dp(174),
                    dp(76));
            tileParams.setMargins(0, 0, dp(8), 0);
            presetRow.addView(presetTile, tileParams);
        }
        MaterialButton addPreset = miniButton("+");
        stylePageOutlinedButton(addPreset);
        addPreset.setTextSize(22);
        addPreset.setContentDescription("Add a timer preset");
        addPreset.setOnClickListener(view -> showTimerPresetEditor(-1));
        presetRow.addView(addPreset, new LinearLayout.LayoutParams(dp(64), dp(76)));
        scrollPresets.addView(presetRow);
        timerCard.addView(scrollPresets);
    }

    private List<String[]> getTimerPresets() {
        android.content.SharedPreferences prefs = getSharedPreferences(
                TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        String saved = prefs.getString("clock_timer_presets", null);
        if (saved != null) return parseTimerPresets(saved);

        List<String[]> presets = new ArrayList<>();
        presets.add(new String[]{"Work block", "7200"});
        presets.add(new String[]{"Sleep", "28800"});
        presets.add(new String[]{"Rest block", "1800"});
        String legacy = prefs.getString("clock_custom_timer_presets", "[]");
        presets.addAll(parseTimerPresets(legacy));
        return presets;
    }

    private List<String[]> parseTimerPresets(String encoded) {
        List<String[]> presets = new ArrayList<>();
        try {
            org.json.JSONArray array = new org.json.JSONArray(encoded);
            for (int i = 0; i < array.length(); i++) {
                org.json.JSONObject item = array.getJSONObject(i);
                String name = item.optString("name", "").trim();
                int seconds = item.optInt("seconds", 0);
                if (!name.isEmpty() && seconds > 0 && seconds <= 12 * 3600 + 59 * 60 + 59) {
                    presets.add(new String[]{name, Integer.toString(seconds)});
                }
            }
        } catch (org.json.JSONException exception) {
            Log.e(TAG, "Saved timer presets are invalid", exception);
        }
        return presets;
    }

    private void saveTimerPresets(List<String[]> presets) {
        org.json.JSONArray array = new org.json.JSONArray();
        try {
            for (String[] preset : presets) {
                array.put(new org.json.JSONObject().put("name", preset[0])
                        .put("seconds", Integer.parseInt(preset[1])));
            }
            getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                    .putString("clock_timer_presets", array.toString()).apply();
        } catch (org.json.JSONException | NumberFormatException exception) {
            Log.e(TAG, "Could not save timer presets", exception);
            Toast.makeText(this, "Could not save timer presets.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showTimerPresetMenu(int presetIndex, View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Edit").setOnMenuItemClickListener(item -> {
            showTimerPresetEditor(presetIndex);
            return true;
        });
        menu.getMenu().add("Delete").setOnMenuItemClickListener(item -> {
            List<String[]> presets = getTimerPresets();
            if (presetIndex >= 0 && presetIndex < presets.size()) {
                presets.remove(presetIndex);
                saveTimerPresets(presets);
                render();
            }
            return true;
        });
        menu.show();
    }

    private void showTimerPresetEditor(int presetIndex) {
        List<String[]> presets = getTimerPresets();
        String[] preset = presetIndex >= 0 && presetIndex < presets.size()
                ? presets.get(presetIndex) : null;
        LinearLayout form = vertical();
        EditText name = input("Preset name", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        if (preset != null) name.setText(preset[0]);
        form.addView(name);
        LinearLayout wheels = row();
        NumberPicker hours = makeTimePicker(0, 12);
        NumberPicker minutes = makeTimePicker(0, 59);
        NumberPicker seconds = makeTimePicker(0, 59);
        if (preset != null) {
            int duration = Integer.parseInt(preset[1]);
            hours.setValue(duration / 3600);
            minutes.setValue((duration / 60) % 60);
            seconds.setValue(duration % 60);
        }
        addTimePickerColumn(wheels, hours, "h");
        addTimePickerColumn(wheels, minutes, "m");
        addTimePickerColumn(wheels, seconds, "s");
        form.addView(wheels);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(preset == null ? "Add preset" : "Edit preset")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(preset == null ? "Add" : "Save", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String label = name.getText().toString().trim();
                    int duration = hours.getValue() * 3600
                            + minutes.getValue() * 60 + seconds.getValue();
                    if (label.isEmpty() || duration == 0) {
                        Toast.makeText(this, label.isEmpty()
                                ? "Enter a preset name." : "Choose a duration.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    List<String[]> updated = getTimerPresets();
                    if (presetIndex >= 0 && presetIndex < updated.size()) {
                        updated.set(presetIndex,
                                new String[]{label, Integer.toString(duration)});
                    } else {
                        updated.add(new String[]{label, Integer.toString(duration)});
                    }
                    saveTimerPresets(updated);
                    dialog.dismiss();
                    render();
                }));
        dialog.show();
    }

    private void renderSessions() {
        SharedPreferences timerPrefs = getSharedPreferences(
                TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        LinearLayout timerCard = addCardBody(content, getColor(R.color.timer_accent));
        durationIntro = text(stopwatchMode ? "Stopwatch" : "Timer", 18, true);
        durationIntro.setPadding(0, 0, 0, dp(4));
        timerCard.addView(durationIntro);
        LinearLayout modeBar = row();
        MaterialButton countdownMode = miniButton("Countdown");
        MaterialButton stopwatchModeButton = miniButton("Stopwatch");
        styleModeButton(countdownMode, !stopwatchMode);
        styleModeButton(stopwatchModeButton, stopwatchMode);
        countdownMode.setContentDescription(timerRunning
                ? "Switch to countdown mode; this will stop and save the current session"
                : "Switch to countdown mode");
        stopwatchModeButton.setContentDescription(timerRunning
                ? "Switch to stopwatch mode; this will stop and save the current session"
                : "Switch to stopwatch mode");
        countdownMode.setOnClickListener(view -> setStopwatchMode(false));
        stopwatchModeButton.setOnClickListener(view -> setStopwatchMode(true));
        modeBar.addView(countdownMode, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams stopwatchParams = new LinearLayout.LayoutParams(0, dp(48), 1);
        stopwatchParams.setMarginStart(dp(6));
        modeBar.addView(stopwatchModeButton, stopwatchParams);
        if (!"Clock".equals(activeTab)) timerCard.addView(modeBar);

        LinearLayout durationWheels = row();
        timerHoursPicker = makeTimePicker(0, 12);
        timerMinutePicker = makeTimePicker(0, 59);
        timerSecondPicker = makeTimePicker(0, 59);
        int initialDuration = timerDurationSeconds > 0 ? timerDurationSeconds : 5 * 60;
        timerHoursPicker.setValue(Math.min(12, initialDuration / 3600));
        timerMinutePicker.setValue((initialDuration / 60) % 60);
        timerSecondPicker.setValue(initialDuration % 60);
        addTimePickerColumn(durationWheels, timerHoursPicker, "h");
        addTimePickerColumn(durationWheels, timerMinutePicker, "m");
        addTimePickerColumn(durationWheels, timerSecondPicker, "s");
        timerCard.addView(durationWheels);
        durationWheels.setVisibility(stopwatchMode || timerRunning ? View.GONE : View.VISIBLE);
        NumberPicker.OnValueChangeListener durationListener = (picker, oldValue, newValue) ->
                updateTimerPreview();
        timerHoursPicker.setOnValueChangedListener(durationListener);
        timerMinutePicker.setOnValueChangedListener(durationListener);
        timerSecondPicker.setOnValueChangedListener(durationListener);
        if (!stopwatchMode && !timerRunning) renderTimerPresets(timerCard);

        if (!timerRunning && !timerTopicOverridden) {
            TrackerStore.Topic activeTopic = TrackerMetrics.currentActiveTopic(store);
            timerTopicIdValue = activeTopic == null ? "free-study" : activeTopic.id;
            timerTopicValue = activeTopic == null ? "Free study / Review" : activeTopic.name;
            timerCurriculumStep = "";
        }
        timerTopic = topicDropdown("Choose a study target", timerTopicIdValue,
                timerTopicValue, true);
        timerTopic.setEnabled(!timerRunning);
        TextView topicLabel = fieldLabel(timerRunning ? "SESSION TARGET" : "STUDY TARGET");
        if (!stopwatchMode) {
            timerCard.addView(topicLabel);
            timerCard.addView(timerTopic);
        }
        String timerSoundValue = timerPrefs.getString(TimerAlarmScheduler.KEY_SOUND, "");
        Uri timerSound = timerSoundValue.isEmpty() ? null : Uri.parse(timerSoundValue);
        Uri displayedTimerSound = timerSound == null
                ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) : timerSound;
        LinearLayout soundRow = row();
        soundRow.setGravity(Gravity.CENTER_VERTICAL);
        soundRow.setPadding(dp(14), 0, dp(12), 0);
        soundRow.setBackground(roundedBackground(BUTTON_SURFACE, BUTTON_OUTLINE, 12, 1));
        TextView soundLabel = text("Alarm sound", 14, true);
        soundRow.addView(soundLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView soundValue = text(getRingtoneTitle(displayedTimerSound), 13, false);
        soundValue.setSingleLine(true);
        soundValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        soundRow.addView(soundValue);
        ImageView soundChevron = new ImageView(this);
        soundChevron.setImageResource(R.drawable.ic_action_chevron_right);
        soundChevron.setColorFilter(Color.parseColor(PAGE_MUTED));
        LinearLayout.LayoutParams soundChevronParams = new LinearLayout.LayoutParams(
                dp(18), dp(18));
        soundChevronParams.setMarginStart(dp(6));
        soundRow.addView(soundChevron, soundChevronParams);
        soundRow.setContentDescription("Choose timer alarm sound. "
                + getRingtoneTitle(displayedTimerSound));
        soundRow.setFocusable(true);
        soundRow.setClickable(true);
        android.graphics.drawable.Drawable soundRowShape =
                roundedBackground(BUTTON_SURFACE, BUTTON_OUTLINE, 12, 1);
        soundRow.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(
                        Color.argb(42, 184, 227, 197)), soundRowShape, null));
        soundRow.setOnClickListener(view -> chooseTimerSound(timerSound));
        LinearLayout.LayoutParams soundRowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        soundRowParams.bottomMargin = dp(12);
        if (!stopwatchMode) timerCard.addView(soundRow, soundRowParams);
        if (!stopwatchMode && !timerCurriculumStep.isEmpty()) {
            addCardHintTo(timerCard, "Curriculum step · " + timerCurriculumStep);
        }

        LinearLayout timerFace = vertical();
        timerFace.setGravity(Gravity.CENTER);
        timerFace.setPadding(0, dp(24), 0, dp(20));
        boolean independentStopwatchView = stopwatchMode && !timerStopwatch;
        MultiTimerStore.Clock shownStopwatch = independentStopwatchView
                ? selectedStudyStopwatch() : null;
        boolean shownStopwatchRunning = shownStopwatch != null && shownStopwatch.isRunning();
        boolean shownStopwatchPaused = shownStopwatch != null && shownStopwatch.paused;
        timerCountdown = text(independentStopwatchView
                ? formatStopwatchPrecise(shownStopwatch == null ? 0L
                        : shownStopwatch.elapsedMillis(System.currentTimeMillis()))
                : timerRunning
                    ? (timerStopwatch
                        ? formatStopwatchPrecise(activeStopwatchMillis(System.currentTimeMillis()))
                        : formatClock((int) remainingTimerSeconds(System.currentTimeMillis())))
                    : stopwatchMode ? formatStopwatchPrecise(0L)
                        : formatClock(selectedTimerDurationSeconds()),
                38, true);
        timerCountdown.setTextColor(getColor(R.color.timer_accent));
        timerCountdown.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        timerCountdown.setPadding(0, 0, 0, 0);
        timerCountdown.setGravity(Gravity.CENTER);
        timerCountdown.setMaxLines(1);
        timerCountdown.setIncludeFontPadding(false);
        timerCountdown.setAutoSizeTextTypeUniformWithConfiguration(
                24, 36, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        timerCountdown.setContentDescription(timerStopwatch || stopwatchMode
                ? "Elapsed time " + timerCountdown.getText()
                : "Time remaining " + timerCountdown.getText());
        timerStatus = text(independentStopwatchView
                ? shownStopwatch == null ? "Ready"
                    : shownStopwatch.complete ? "Saved"
                    : shownStopwatchPaused ? "Paused" : "Stopwatch"
                : timerRunning
                    ? timerPaused ? "Paused"
                        : timerCycleBreak ? "Break" : timerStopwatch ? "Stopwatch" : "Focusing"
                    : "Ready", 10, false);
        timerStatus.setPadding(0, dp(3), 0, 0);
        timerStatus.setGravity(Gravity.CENTER);
        timerStatus.setSingleLine(true);
        timerStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        timerStatus.setTextColor(Color.parseColor(PAGE_MUTED));
        timerFace.addView(timerCountdown);
        timerFace.addView(timerStatus);
        LinearLayout.LayoutParams faceParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        faceParams.setMargins(0, dp(8), 0, 0);
        updateTimerPreview();
        if (!timerRunning && isTimerAlarmRinging()) {
            timerStatus.setText("Time's up · dismiss or snooze below");
            timerCountdown.setText("00:00:00");
            timerCountdown.setContentDescription("Timer complete");
        }

        boolean alarmRinging = isTimerAlarmRinging();
        timerActionButton = timerCircleButton(R.drawable.ic_action_play,
                stopwatchMode ? "Start stopwatch" : "Start timer", true);
        timerActionButton.setOnClickListener(view -> {
            if (alarmRinging) dismissAlarm();
            else if (independentStopwatchView) startSelectedStudyStopwatch();
            else startTimer();
        });
        if (alarmRinging) timerActionButton.setVisibility(View.GONE);
        timerCard.addView(timerFace, faceParams);
        if (independentStopwatchView && shownStopwatch != null
                && !shownStopwatch.laps.isEmpty()) {
            renderIndependentStopwatchLaps(timerCard, shownStopwatch);
        } else if (timerStopwatch) {
            renderMainStopwatchLaps(timerCard);
        }
        if (independentStopwatchView) {
            if (shownStopwatchRunning || shownStopwatchPaused) {
                LinearLayout timerActions = row();
                timerActions.setGravity(Gravity.CENTER);
                FrameLayout stopButton = timerCircleButton(R.drawable.ic_action_stop,
                        "Save stopwatch as a study session", false);
                stopButton.setOnClickListener(view -> saveMultiStopwatch(shownStopwatch));
                timerActions.addView(stopButton,
                        new LinearLayout.LayoutParams(dp(64), dp(64)));
                FrameLayout runButton = timerCircleButton(
                        shownStopwatchPaused ? R.drawable.ic_action_play
                                : R.drawable.ic_action_pause,
                        shownStopwatchPaused ? "Resume stopwatch" : "Pause stopwatch",
                        shownStopwatchPaused);
                runButton.setOnClickListener(view -> {
                    if (shownStopwatchPaused) {
                        MultiTimerStore.resume(
                                this, shownStopwatch.id, System.currentTimeMillis());
                    } else if (!alarmRinging) {
                        MultiTimerStore.pause(
                                this, shownStopwatch.id, System.currentTimeMillis());
                    }
                    render();
                });
                LinearLayout.LayoutParams runParams = new LinearLayout.LayoutParams(
                        dp(64), dp(64));
                runParams.setMarginStart(dp(10));
                timerActions.addView(runButton, runParams);
                if (shownStopwatchRunning) {
                    MaterialButton lapButton = miniButton("Lap");
                    stylePageOutlinedButton(lapButton);
                    lapButton.setContentDescription("Record stopwatch lap");
                    lapButton.setOnClickListener(view -> {
                        MultiTimerStore.addLap(
                                this, shownStopwatch.id, System.currentTimeMillis());
                        render();
                    });
                    LinearLayout.LayoutParams lapParams = new LinearLayout.LayoutParams(
                            dp(68), dp(48));
                    lapParams.setMarginStart(dp(10));
                    timerActions.addView(lapButton, lapParams);
                }
                timerCard.addView(timerActions);
            } else {
                LinearLayout startActions = row();
                startActions.setGravity(Gravity.CENTER);
                startActions.addView(timerActionButton,
                        new LinearLayout.LayoutParams(dp(68), dp(68)));
                timerCard.addView(startActions);
                if (shownStopwatch != null && shownStopwatch.complete) {
                    addCardHintTo(timerCard, "Saved");
                }
            }
        } else if (timerRunning) {
            LinearLayout timerActions = row();
            timerActions.setGravity(Gravity.CENTER);
            if (timerPaused) {
                FrameLayout resumeButton = timerCircleButton(
                        R.drawable.ic_action_play, "Resume focus session", true);
                resumeButton.setOnClickListener(view -> resumeTimer());
                timerActions.addView(resumeButton, new LinearLayout.LayoutParams(
                        dp(64), dp(64)));
                FrameLayout stopButton = timerCircleButton(
                        R.drawable.ic_action_stop,
                        timerCycleBreak ? "Stop timer"
                                : timerStopwatch ? "Stop stopwatch and save session"
                                : "Stop focus session and save",
                        false);
                stopButton.setOnClickListener(view -> stopTimer());
                LinearLayout.LayoutParams stopParams = new LinearLayout.LayoutParams(
                        dp(64), dp(64));
                stopParams.setMarginStart(dp(10));
                timerActions.addView(stopButton, stopParams);
                if (timerStopwatch) addMainStopwatchLapButton(timerActions);
            } else {
                FrameLayout stopButton = timerCircleButton(
                        R.drawable.ic_action_stop,
                        timerCycleBreak ? "Stop timer"
                                : timerStopwatch ? "Stop stopwatch and save session"
                                : "Stop focus session and save",
                        false);
                stopButton.setOnClickListener(view -> stopTimer());
                timerActions.addView(stopButton, new LinearLayout.LayoutParams(
                        dp(64), dp(64)));
                FrameLayout pauseButton = timerCircleButton(
                        R.drawable.ic_action_pause, "Pause focus timer", true);
                pauseButton.setOnClickListener(view -> pauseTimer());
                LinearLayout.LayoutParams pauseParams = new LinearLayout.LayoutParams(
                        dp(64), dp(64));
                pauseParams.setMarginStart(dp(10));
                timerActions.addView(pauseButton, pauseParams);
                if (timerStopwatch) addMainStopwatchLapButton(timerActions);
            }
            timerCard.addView(timerActions);
        } else {
            LinearLayout timerActions = row();
            timerActions.setGravity(Gravity.CENTER);
            if (!stopwatchMode) {
                FrameLayout resetButton = timerCircleButton(
                        android.R.drawable.ic_popup_sync, "Reset timer duration", false);
                resetButton.setOnClickListener(view -> resetTimerInput());
                timerActions.addView(resetButton, new LinearLayout.LayoutParams(
                        dp(64), dp(64)));
                LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
                        dp(68), dp(68));
                startParams.setMarginStart(dp(20));
                timerActions.addView(timerActionButton, startParams);
            } else {
                timerActions.addView(timerActionButton, new LinearLayout.LayoutParams(
                        dp(68), dp(68)));
                if (shownStopwatch != null && shownStopwatch.complete) {
                    addCardHintTo(timerCard, "Saved");
                }
            }
            timerCard.addView(timerActions);
        }
        if (timerRunning && timerStopwatch) {
            MaterialButton discard = outlinedButton();
            stylePageOutlinedButton(discard);
            discard.setText("Discard stopwatch");
            discard.setOnClickListener(view -> confirmDiscardStopwatch());
            timerCard.addView(discard);
        }
        if (timerRunning && !timerPaused) {
            handler.removeCallbacks(timerTick);
            handler.post(timerTick);
        }

    }

    private boolean hasRunningMultiClock() {
        for (MultiTimerStore.Clock clock : MultiTimerStore.getClocks(this)) {
            if (clock.isRunning()) return true;
        }
        return false;
    }

    private void renderMultiClocks() {
        multiClockTimeViews.clear();
        sectionTitle("Timer and stopwatch");
        LinearLayout card = addCardBody(content, getColor(R.color.timer_accent));
        List<MultiTimerStore.Clock> clocks = MultiTimerStore.getClocks(this);
        boolean hasTimer = false;
        boolean hasStopwatch = false;
        for (MultiTimerStore.Clock clock : clocks) {
            if (clock.stopwatch) hasStopwatch = true;
            else hasTimer = true;
        }
        if (!hasTimer || !hasStopwatch) {
            LinearLayout launchActions = row();
            if (!hasTimer) {
                MaterialButton newTimer = miniButton("Timer");
                stylePageOutlinedButton(newTimer);
                newTimer.setIcon(getDrawable(R.drawable.ic_action_add));
                newTimer.setIconTint(android.content.res.ColorStateList.valueOf(
                        Color.parseColor(PAGE_TEXT)));
                newTimer.setIconSize(dp(18));
                newTimer.setIconPadding(dp(6));
                newTimer.setContentDescription("New countdown timer");
                newTimer.setOnClickListener(view -> showMultiClockDialog(false));
                launchActions.addView(newTimer,
                        new LinearLayout.LayoutParams(0, dp(48), 1));
            }
            if (!hasStopwatch) {
                MaterialButton newStopwatch = miniButton("Stopwatch");
                stylePageOutlinedButton(newStopwatch);
                newStopwatch.setIcon(getDrawable(R.drawable.ic_action_add));
                newStopwatch.setIconTint(android.content.res.ColorStateList.valueOf(
                        Color.parseColor(PAGE_TEXT)));
                newStopwatch.setIconSize(dp(18));
                newStopwatch.setIconPadding(dp(6));
                newStopwatch.setContentDescription("New stopwatch session");
                newStopwatch.setOnClickListener(view -> showMultiClockDialog(true));
                LinearLayout.LayoutParams newStopwatchParams =
                        new LinearLayout.LayoutParams(0, dp(48), 1);
                if (!hasTimer) {
                    newStopwatchParams.setMarginStart(dp(8));
                }
                launchActions.addView(newStopwatch, newStopwatchParams);
            }
            card.addView(launchActions);
        }
        if (clocks.isEmpty()) {
            addCardHintTo(card, "No clocks.");
            return;
        }
        long now = System.currentTimeMillis();
        for (MultiTimerStore.Clock clock : clocks) {
            LinearLayout clockCard = vertical();
            clockCard.setPadding(dp(10), dp(10), dp(10), dp(8));
            android.graphics.drawable.GradientDrawable background =
                    new android.graphics.drawable.GradientDrawable();
            background.setColor(getColor(R.color.surface));
            background.setCornerRadius(dp(10));
            background.setStroke(dp(1), getColor(R.color.outline));
            clockCard.setBackground(background);

            TextView title = text(clock.title, 14, true);
            clockCard.addView(title);
            String state = clock.complete ? "Complete"
                    : clock.paused ? "Paused"
                    : clock.stopwatch ? "Stopwatch running" : "Timer running";
            clockCard.addView(text(state, 11, false));
            long displayedMillis = clock.stopwatch
                    ? clock.elapsedMillis(now)
                    : ((clock.remainingMillis(now) + 999L) / 1000L) * 1000L;
            TextView time = text(clock.stopwatch
                    ? formatStopwatchPrecise(displayedMillis)
                    : formatClock((int) (displayedMillis / 1000L)), 28, true);
            time.setTextColor(getColor(R.color.timer_accent));
            clockCard.addView(time);
            multiClockTimeViews.put(clock.id, time);

            if (clock.stopwatch && !clock.laps.isEmpty()) {
                long previous = 0L;
                for (int i = 0; i < clock.laps.size(); i++) {
                    long total = clock.laps.get(i);
                    long split = Math.max(0L, total - previous);
                    clockCard.addView(text("Lap " + (i + 1) + " · "
                            + formatStopwatchPrecise(split) + "  ("
                            + formatStopwatchPrecise(total) + " total)", 11, false));
                    previous = total;
                }
            }

            LinearLayout actions = row();
            if (clock.complete) {
                addClockAction(actions, "Remove", () -> {
                    MultiTimerStore.remove(this, clock.id);
                    render();
                });
            } else {
                if (clock.paused) {
                    addClockAction(actions, "Resume", () -> {
                        MultiTimerStore.resume(this, clock.id, System.currentTimeMillis());
                        render();
                    });
                } else {
                    addClockAction(actions, "Pause", () -> {
                        MultiTimerStore.pause(this, clock.id, System.currentTimeMillis());
                        render();
                    });
                }
                if (clock.stopwatch) {
                    addClockAction(actions, "Lap", () -> {
                        MultiTimerStore.addLap(this, clock.id, System.currentTimeMillis());
                        render();
                    }, !clock.isRunning());
                    addClockAction(actions, "Save & stop", () -> saveMultiStopwatch(clock));
                } else {
                    addClockAction(actions, "Cancel", () -> {
                        MultiTimerStore.remove(this, clock.id);
                        render();
                    });
                }
            }
            LinearLayout.LayoutParams clockParams = cardParams();
            clockParams.topMargin = dp(8);
            card.addView(clockCard, clockParams);
            clockCard.addView(actions);
        }
        if (hasRunningMultiClock()) handler.post(multiClockTick);
    }

    private void addClockAction(LinearLayout actions, String label, Runnable action) {
        addClockAction(actions, label, action, false);
    }

    private void addClockAction(
            LinearLayout actions, String label, Runnable action, boolean disabled) {
        MaterialButton button = miniButton(label);
        stylePageOutlinedButton(button);
        button.setEnabled(!disabled);
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, dp(ACTION_BUTTON_HEIGHT_DP), 1);
        params.setMarginEnd(dp(4));
        actions.addView(button, params);
    }

    private void showMultiClockDialog(boolean stopwatch) {
        if (hasMultiClock(stopwatch)) {
            Toast.makeText(this, stopwatch
                    ? "A stopwatch is already running or saved."
                    : "A timer is already running or saved.", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout form = vertical();
        EditText title = input("Name (optional)", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        form.addView(title);
        NumberPicker hours = null;
        NumberPicker minute = null;
        NumberPicker second = null;
        if (!stopwatch) {
            LinearLayout wheels = row();
            hours = makeTimePicker(0, 12);
            minute = makeTimePicker(0, 59);
            second = makeTimePicker(0, 59);
            minute.setValue(5);
            addTimePickerColumn(wheels, hours, "h");
            addTimePickerColumn(wheels, minute, "m");
            addTimePickerColumn(wheels, second, "s");
            form.addView(wheels);
        }
        TrackerStore.Topic activeTopic = TrackerMetrics.currentActiveTopic(store);
        String initialTopicId = activeTopic == null ? "free-study" : activeTopic.id;
        String initialTopicName = activeTopic == null
                ? "Free study / Review" : activeTopic.name;
        MaterialAutoCompleteTextView topic = topicDropdown("Choose a study topic",
                initialTopicId, initialTopicName, true);
        form.addView(topic);
        NumberPicker hourPicker = hours;
        NumberPicker minutePicker = minute;
        NumberPicker secondPicker = second;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(stopwatch ? "New stopwatch session" : "New countdown timer")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(stopwatch ? "Start stopwatch" : "Start timer", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    int durationSeconds = 0;
                    if (!stopwatch) {
                        durationSeconds = hourPicker.getValue() * 3600
                                + minutePicker.getValue() * 60 + secondPicker.getValue();
                        if (durationSeconds < 1 || durationSeconds > 12 * 60 * 60) {
                            Toast.makeText(this, "Set a timer from 1 second to 12 hours.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                    }
                    String topicId = selectedTopicId(topic);
                    String topicName = topic.getText().toString().trim();
                    if (topicName.isEmpty() || "Choose a topic".equals(topicName)) {
                        topic.setError("Choose a study topic");
                        topic.showDropDown();
                        return;
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                    != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                                REQUEST_MULTI_CLOCK_NOTIFICATIONS);
                        Toast.makeText(this, "Allow notifications, then create the timer again.",
                                Toast.LENGTH_LONG).show();
                        dialog.dismiss();
                        return;
                    }
                    if (!FocusTimerNotificationService.notificationsAvailable(this)) {
                        new AlertDialog.Builder(this)
                                .setTitle("Turn on timer notifications")
                                .setMessage("Allow Sylvara to show active timer progress.")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Open settings", (d, which) ->
                                        openFocusTimerNotificationSettings())
                                .show();
                        return;
                    }
                    if (!stopwatch && !alarmNotificationsAvailable()) {
                        new AlertDialog.Builder(this)
                                .setTitle("Turn on timer alarm notifications")
                                .setMessage("Allow Sylvara's alarm notifications so the timer "
                                        + "can play its selected sound when it ends.")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Open settings", (d, which) ->
                                        openAlarmNotificationSettings())
                                .show();
                        return;
                    }
                    if (!stopwatch && !TimerAlarmScheduler.canScheduleExact(this)) {
                        requestExactAlarmAccessIfNeeded();
                        Toast.makeText(this, "Allow exact alarms, then create the timer again.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    String enteredTitle = title.getText().toString().trim();
                    final String clockTitle = enteredTitle.isEmpty()
                            ? stopwatch ? "Stopwatch session" : "Timer" : enteredTitle;
                    final int clockSeconds = durationSeconds;
                    if (!stopwatch && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                            && !skipMultiClockBatteryPrompt
                            && !getSharedPreferences(PREFS_APP_ONBOARDING, MODE_PRIVATE)
                                    .getBoolean(KEY_TIMER_BATTERY_PROMPT_HANDLED, false)) {
                        android.os.PowerManager powerManager =
                                getSystemService(android.os.PowerManager.class);
                        if (powerManager != null
                                && !powerManager.isIgnoringBatteryOptimizations(getPackageName())) {
                            pendingMultiClockTitle = clockTitle;
                            pendingMultiClockStopwatch = false;
                            pendingMultiClockSeconds = clockSeconds;
                            pendingMultiClockTopicId = topicId;
                            pendingMultiClockTopicName = topicName;
                            new AlertDialog.Builder(this)
                                    .setTitle("Keep timer completion on time")
                                    .setMessage("Allow unrestricted battery use so these timers "
                                            + "can finish while Sylvara is sleeping.")
                                    .setNegativeButton("Start anyway", (d, which) -> {
                                        skipMultiClockBatteryPrompt = true;
                                        getSharedPreferences(
                                                PREFS_APP_ONBOARDING, MODE_PRIVATE).edit()
                                                .putBoolean(KEY_TIMER_BATTERY_PROMPT_HANDLED, true)
                                                .apply();
                                        dialog.dismiss();
                                        createMultiClockNow(clockTitle, false, clockSeconds,
                                                topicId, topicName);
                                    })
                                    .setPositiveButton("Allow", (d, which) -> {
                                        getSharedPreferences(
                                                PREFS_APP_ONBOARDING, MODE_PRIVATE).edit()
                                                .putBoolean(KEY_TIMER_BATTERY_PROMPT_HANDLED, true)
                                                .apply();
                                        startMultiClockAfterBatterySettings = true;
                                        dialog.dismiss();
                                        try {
                                            startActivity(new Intent(
                                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                    Uri.parse("package:" + getPackageName())));
                                        } catch (RuntimeException exception) {
                                            startMultiClockAfterBatterySettings = false;
                                            Log.e(TAG, "Could not open battery optimization settings",
                                                    exception);
                                            Toast.makeText(this,
                                                    "Allow unrestricted battery use for Sylvara "
                                                            + "in system settings.",
                                                    Toast.LENGTH_LONG).show();
                                        }
                                    })
                                    .show();
                            return;
                        }
                    }
                    createMultiClockNow(clockTitle, stopwatch, clockSeconds,
                            topicId, topicName);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private void createMultiClockNow(String title, boolean stopwatch, int durationSeconds,
            String topicId, String topicName) {
        if (hasMultiClock(stopwatch)) {
            Toast.makeText(this, stopwatch
                    ? "A stopwatch is already running or saved."
                    : "A timer is already running or saved.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!stopwatch && showTranssionTimerNotice(() ->
                createMultiClockNow(title, false, durationSeconds, topicId, topicName))) {
            return;
        }
        MultiTimerStore.createWithDurationSeconds(this, title, stopwatch, durationSeconds,
                topicId, topicName,
                System.currentTimeMillis());
        render();
    }

    private boolean showTranssionTimerNotice(Runnable startTimer) {
        String deviceName = (Build.MANUFACTURER + " " + Build.BRAND)
                .toLowerCase(Locale.ROOT);
        if (!deviceName.contains("tecno") && !deviceName.contains("infinix")
                && !deviceName.contains("transsion")) {
            return false;
        }
        SharedPreferences onboarding = getSharedPreferences(PREFS_APP_ONBOARDING, MODE_PRIVATE);
        if (onboarding.getBoolean(KEY_TRANSSION_TIMER_NOTICE_HANDLED, false)) return false;

        new AlertDialog.Builder(this)
                .setTitle("Prevent Phone Master from delaying timers")
                .setMessage("This TECNO/Transsion phone can freeze Sylvara and delay timer "
                        + "until the app is opened. In Phone Master, allow Sylvara to run in the "
                        + "background and auto-start, and exclude it from App Freeze or "
                        + "hibernation. Android battery settings alone may not change Phone "
                        + "Master's restrictions.")
                .setNegativeButton("Start anyway", (dialog, which) -> {
                    onboarding.edit()
                            .putBoolean(KEY_TRANSSION_TIMER_NOTICE_HANDLED, true).apply();
                    startTimer.run();
                })
                .setPositiveButton("Open Phone Master", (dialog, which) -> {
                    Intent launch = getPackageManager()
                            .getLaunchIntentForPackage("com.transsion.phonemaster");
                    if (launch == null) {
                        launch = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName()));
                    }
                    try {
                        startActivity(launch);
                    } catch (RuntimeException exception) {
                        Log.e(TAG, "Could not open Phone Master settings", exception);
                        Toast.makeText(this,
                                "In Phone Master, allow Sylvara in the background and exclude "
                                        + "it from App Freeze or hibernation.",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .setNeutralButton("Cancel", null)
                .show();
        return true;
    }

    private boolean hasMultiClock(boolean stopwatch) {
        for (MultiTimerStore.Clock clock : MultiTimerStore.getClocks(this)) {
            if (clock.stopwatch == stopwatch) return true;
        }
        return false;
    }

    private void saveMultiStopwatch(MultiTimerStore.Clock clock) {
        long now = System.currentTimeMillis();
        long elapsedMillis = clock.elapsedMillis(now);
        if (elapsedMillis < 1000L) {
            Toast.makeText(this, "Run the stopwatch for at least one second before saving.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        int seconds = (int) Math.max(1L,
                Math.min(Integer.MAX_VALUE, elapsedMillis / 1000L));
        LocalDateTime start = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(now - elapsedMillis), ZoneId.systemDefault());
        LocalDateTime end = LocalDateTime.ofInstant(Instant.ofEpochMilli(now),
                ZoneId.systemDefault());
        try {
            store.addSession(start.toLocalDate().toString(),
                    start.format(DateTimeFormatter.ofPattern("HH:mm")),
                    end.format(DateTimeFormatter.ofPattern("HH:mm")),
                    seconds, clock.topicId, clock.topicName, false,
                    clock.title, "", "");
            MultiTimerStore.complete(this, clock.id, true);
            Toast.makeText(this, "Stopwatch session saved: "
                    + formatStopwatchTime(seconds), Toast.LENGTH_SHORT).show();
            render();
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private void ensureCyclePlan(SharedPreferences prefs) {
        TrackerStore.Topic activeTopic = TrackerMetrics.currentActiveTopic(store);
        String topicId = activeTopic == null ? "free-study" : activeTopic.id;
        int configVersion = prefs.getInt(TimerAlarmScheduler.KEY_CYCLE_CONFIG_VERSION, 0);
        if (timerRunning && timerCycleEnabled && configVersion < 2) {
            int focus = configVersion == 1
                    ? prefs.getInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_MINUTES, 30) : 30;
            int rest = configVersion == 1
                    ? prefs.getInt(TimerAlarmScheduler.KEY_CYCLE_BREAK_MINUTES, 5) : 5;
            cyclePlan.clear();
            cyclePlan.add(new CycleBlock(
                    TimerAlarmScheduler.isValidCycleFocusMinutes(focus) ? focus : 30,
                    TimerAlarmScheduler.isValidCycleBreakMinutes(rest) ? rest : 5));
            cyclePreset = "Custom";
            return;
        }
        if (configVersion >= 2) {
            loadCyclePlan(prefs);
            cyclePreset = prefs.getString("cycle_preset", "Custom");
            String suggestedPreset = suggestedCyclePreset(activeTopic);
            if (!timerRunning && !prefs.getBoolean("cycle_preset_manual", false)
                    && (!topicId.equals(
                    prefs.getString("cycle_suggested_topic", ""))
                    || !suggestedPreset.equals(cyclePreset))) {
                applySuggestedCyclePreset(prefs, activeTopic, topicId);
            }
            return;
        }
        if (configVersion == 1) {
            int focus = prefs.getInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_MINUTES, 25);
            int rest = prefs.getInt(TimerAlarmScheduler.KEY_CYCLE_BREAK_MINUTES, 5);
            cyclePlan.clear();
            cyclePlan.add(new CycleBlock(
                    TimerAlarmScheduler.isValidCycleFocusMinutes(focus) ? focus : 25,
                    TimerAlarmScheduler.isValidCycleBreakMinutes(rest) ? rest : 5));
            cyclePreset = "Custom";
            saveCyclePlan(prefs, true);
            return;
        }
        boolean hasCyclePreference = prefs.contains(TimerAlarmScheduler.KEY_CYCLE_ENABLED);
        applySuggestedCyclePreset(prefs, activeTopic, topicId);
        cycleModeSelected = !hasCyclePreference
                || prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false);
        timerCycleEnabled = cycleModeSelected;
        prefs.edit().putBoolean(
                TimerAlarmScheduler.KEY_CYCLE_ENABLED, cycleModeSelected).apply();
    }

    private void applySuggestedCyclePreset(
            SharedPreferences prefs, TrackerStore.Topic activeTopic, String topicId) {
        setCyclePreset(suggestedCyclePreset(activeTopic), false, false);
        prefs.edit().putString("cycle_suggested_topic", topicId).apply();
        saveCyclePlan(prefs, false);
    }

    private String suggestedCyclePreset(TrackerStore.Topic activeTopic) {
        int completed = 0;
        if (activeTopic != null) {
            for (TrackerStore.TopicItem item : activeTopic.items) {
                if (item.done) completed++;
            }
        }
        double percentage = activeTopic == null || activeTopic.items.isEmpty() ? 0
                : completed * 100.0 / activeTopic.items.size();
        return percentage < 25 ? "Pomodoro"
                : percentage <= 75 ? "Deep Work" : "Ultradian";
    }

    private void setCyclePreset(String preset, boolean manual, boolean enableCycles) {
        cyclePreset = preset;
        cyclePlan.clear();
        selectedCycleIndex = 0;
        selectedCycleFocus = true;
        int focusMinutes;
        int breakMinutes;
        switch (preset) {
            case "Deep Work":
                focusMinutes = 50;
                breakMinutes = 10;
                break;
            case "Ultradian":
                focusMinutes = 90;
                breakMinutes = 20;
                break;
            case "Custom":
                cyclePlan.add(new CycleBlock(0, 5));
                focusMinutes = 0;
                breakMinutes = 5;
                break;
            default:
                cyclePreset = "Pomodoro";
                focusMinutes = 25;
                breakMinutes = 5;
                break;
        }
        if (!"Custom".equals(cyclePreset)) {
            for (int i = 0; i < 4; i++) {
                cyclePlan.add(new CycleBlock(focusMinutes, breakMinutes));
            }
        }
        if (enableCycles) {
            cycleModeSelected = true;
            timerCycleEnabled = true;
        }
        SharedPreferences prefs = getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        saveCyclePlan(prefs, manual);
        prefs.edit().putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, cycleModeSelected).apply();
    }

    private void loadCyclePlan(SharedPreferences prefs) {
        cyclePlan.clear();
        String focusPlan = prefs.getString(TimerAlarmScheduler.KEY_CYCLE_FOCUS_PLAN, "");
        String breakPlan = prefs.getString(TimerAlarmScheduler.KEY_CYCLE_BREAK_PLAN, "");
        int focusCount = TimerAlarmScheduler.cyclePlanSize(focusPlan, true);
        int breakCount = TimerAlarmScheduler.cyclePlanSize(breakPlan, false);
        if (focusCount == 0 || focusCount != breakCount) {
            Log.e(TAG, "Saved visual cycle plan is malformed; restoring a valid Pomodoro plan");
            setCyclePreset("Pomodoro", false, false);
            return;
        }
        for (int i = 0; i < focusCount; i++) {
            int focusMinutes = TimerAlarmScheduler.cyclePlanMinutes(focusPlan, i, true);
            if (focusMinutes == 0 && focusCount != 1) {
                Log.e(TAG, "Saved visual cycle plan has an empty focus block in a multi-block plan");
                setCyclePreset("Pomodoro", false, false);
                return;
            }
            cyclePlan.add(new CycleBlock(
                    focusMinutes,
                    TimerAlarmScheduler.cyclePlanMinutes(breakPlan, i, false)));
        }
    }

    private void saveCyclePlan(SharedPreferences prefs, boolean manual) {
        StringBuilder focus = new StringBuilder();
        StringBuilder rest = new StringBuilder();
        for (CycleBlock block : cyclePlan) {
            if (focus.length() > 0) {
                focus.append(',');
                rest.append(',');
            }
            focus.append(block.focusMinutes);
            rest.append(block.breakMinutes);
        }
        CycleBlock first = cyclePlan.isEmpty() ? new CycleBlock(25, 5) : cyclePlan.get(0);
        prefs.edit()
                .putInt(TimerAlarmScheduler.KEY_CYCLE_CONFIG_VERSION, 2)
                .putString(TimerAlarmScheduler.KEY_CYCLE_FOCUS_PLAN, focus.toString())
                .putString(TimerAlarmScheduler.KEY_CYCLE_BREAK_PLAN, rest.toString())
                .putInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_MINUTES, first.focusMinutes)
                .putInt(TimerAlarmScheduler.KEY_CYCLE_BREAK_MINUTES, first.breakMinutes)
                .putString("cycle_preset", cyclePreset)
                .putBoolean("cycle_preset_manual", manual)
                .apply();
    }

    private int cycleFocusTotalMinutes() {
        int total = 0;
        for (CycleBlock block : cyclePlan) total += block.focusMinutes;
        return total;
    }

    private int cycleSessionTotalMinutes() {
        int total = cycleFocusTotalMinutes();
        for (int i = 0; i + 1 < cyclePlan.size(); i++) {
            total += cyclePlan.get(i).breakMinutes;
        }
        return total;
    }

    private String encodeCyclePlan(boolean focusPlan) {
        StringBuilder encoded = new StringBuilder();
        for (CycleBlock block : cyclePlan) {
            if (encoded.length() > 0) encoded.append(',');
            encoded.append(focusPlan ? block.focusMinutes : block.breakMinutes);
        }
        return encoded.toString();
    }

    private List<CycleSegment> cycleSegments() {
        ArrayList<CycleSegment> segments = new ArrayList<>();
        for (int i = 0; i < cyclePlan.size(); i++) {
            CycleBlock block = cyclePlan.get(i);
            segments.add(new CycleSegment(i, true, block.focusMinutes));
            if (i + 1 < cyclePlan.size()) {
                segments.add(new CycleSegment(i, false, block.breakMinutes));
            }
        }
        return segments;
    }

    private void renderCyclePlanner(LinearLayout parent, SharedPreferences prefs) {
        TextView label = fieldLabel("VISUAL CYCLE PLANNER");
        parent.addView(label);

        HorizontalScrollView presetScroll = new HorizontalScrollView(this);
        presetScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout presetRow = row();
        for (String preset : new String[]{"Pomodoro", "Deep Work", "Ultradian", "Custom"}) {
            MaterialButton chip = miniButton(preset);
            styleModeButton(chip, preset.equals(cyclePreset));
            chip.setEnabled(!timerRunning);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(36));
            chipParams.setMarginEnd(dp(6));
            presetRow.addView(chip, chipParams);
            chip.setOnClickListener(view -> {
                setCyclePreset(preset, true, true);
                render();
            });
        }
        presetScroll.addView(presetRow);
        parent.addView(presetScroll);

        List<CycleSegment> segments = cycleSegments();
        int plottedMinutes = 0;
        for (CycleSegment segment : segments) {
            plottedMinutes += segment.durationMinutes;
        }
        cyclePlanSummary = text(cycleSummaryText(segments), 13, true);
        cyclePlanSummary.setPadding(dp(2), dp(6), dp(2), dp(6));
        parent.addView(cyclePlanSummary);

        if (segments.isEmpty()) return;
        selectedCycleIndex = Math.min(selectedCycleIndex, cyclePlan.size() - 1);
        cycleFocusViews.clear();
        cycleBreakViews.clear();
        HorizontalScrollView timelineScroll = new HorizontalScrollView(this);
        timelineScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout timeline = row();
        float availableWidthDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density - 32f - 52f - 24f;
        float widthPerMinute = plottedMinutes > 0
                ? Math.min(2.4f, Math.max(0.1f, availableWidthDp / plottedMinutes))
                : 2.4f;
        for (CycleSegment segment : segments) {
            int index = segment.blockIndex;
            boolean focusBlock = segment.focus;
            int duration = segment.durationMinutes;
            TextView blockView = text("", 10, true);
            blockView.setGravity(Gravity.CENTER);
            blockView.setTextColor(Color.WHITE);
            boolean selected = selectedCycleIndex == index
                    && selectedCycleFocus == focusBlock;
            blockView.setBackground(roundedBackground(
                    focusBlock ? "#285647" : "#654832",
                    selected ? BUTTON_MINT : focusBlock ? GREEN : AMBER, 6, 1));
            if (duration > 0 && duration * widthPerMinute >= 28) {
                blockView.setText(duration + "m");
            }
            blockView.setContentDescription((focusBlock ? "Focus" : "Break")
                    + " block " + (index + 1) + ", " + duration + " minutes");
            int segmentWidth = duration == 0 ? dp(44)
                    : Math.max(1, Math.round(duration * widthPerMinute
                            * getResources().getDisplayMetrics().density));
            LinearLayout.LayoutParams segmentParams = new LinearLayout.LayoutParams(
                    segmentWidth, dp(58));
            segmentParams.setMarginEnd(dp(3));
            timeline.addView(blockView, segmentParams);
            ArrayList<TextView> views = focusBlock ? cycleFocusViews : cycleBreakViews;
            while (views.size() <= index) views.add(null);
            views.set(index, blockView);
            blockView.setEnabled(!timerRunning && cycleModeSelected);
            blockView.setOnClickListener(view -> selectCycleBlock(index, focusBlock));
            if (focusBlock) {
                blockView.setOnLongClickListener(view -> {
                    removeCycle(index);
                    return true;
                });
            }
        }
        MaterialButton addCycle = miniButton("+");
        addCycle.setContentDescription("Add a focus and break cycle");
        addCycle.setEnabled(!timerRunning && cycleModeSelected && cyclePlan.size() < 12);
        timeline.addView(addCycle, new LinearLayout.LayoutParams(dp(52), dp(58)));
        addCycle.setOnClickListener(view -> addCycle());
        timelineScroll.addView(timeline);
        parent.addView(timelineScroll);
        if (!selectedCycleFocus && (selectedCycleIndex >= cycleBreakViews.size()
                || cycleBreakViews.get(selectedCycleIndex) == null)) {
            selectedCycleFocus = true;
        }
        TextView selectedSegment = selectedCycleFocus
                ? cycleFocusViews.get(selectedCycleIndex)
                : cycleBreakViews.get(selectedCycleIndex);
        timelineScroll.post(() -> timelineScroll.scrollTo(
                Math.max(0, selectedSegment.getRight() - timelineScroll.getWidth()), 0));
        TextView selectedLabel = text("", 12, true);
        Slider durationSlider = new Slider(this);
        CycleBlock selected = cyclePlan.get(selectedCycleIndex);
        int selectedMinutes = selectedCycleFocus
                ? selected.focusMinutes : selected.breakMinutes;
        float minimum = selectedCycleFocus ? 5f : 1f;
        int otherFocusMinutes = cycleFocusTotalMinutes()
                - (selectedCycleFocus ? selected.focusMinutes : 0);
        float maximum = selectedCycleFocus
                ? Math.max(minimum, 720 - otherFocusMinutes) : 720f;
        float sliderMaximum = Math.max(minimum + 1f, maximum);
        durationSlider.setValueFrom(minimum);
        durationSlider.setValueTo(sliderMaximum);
        durationSlider.setValue(selectedMinutes >= minimum ? selectedMinutes
                : selectedCycleFocus ? 25f : 5f);
        updateCycleSliderLabel(selectedLabel, selectedMinutes);
        durationSlider.setEnabled(!timerRunning && cycleModeSelected
                && (!selectedCycleFocus || maximum > minimum));
        durationSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int minutes = Math.round(value);
            if (selectedCycleFocus && minutes + otherFocusMinutes > 720) {
                durationSlider.setValue(Math.max(minimum, 720 - otherFocusMinutes));
                return;
            }
            CycleBlock block = cyclePlan.get(selectedCycleIndex);
            if (selectedCycleFocus) block.focusMinutes = minutes;
            else block.breakMinutes = minutes;
            cyclePreset = "Custom";
            updateCycleSliderLabel(selectedLabel, minutes);
            cyclePlanSummary.setText(cycleSummaryText(cycleSegments()));
            updateCycleSegmentLabel(selectedCycleIndex, selectedCycleFocus, minutes);
            saveCyclePlan(prefs, true);
        });
        durationSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(Slider slider) {}
            @Override public void onStopTrackingTouch(Slider slider) {
                render();
            }
        });
        parent.addView(selectedLabel);
        parent.addView(durationSlider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));
    }

    private String cycleSummaryText(List<CycleSegment> segments) {
        int focusCount = 0;
        int breakCount = 0;
        for (CycleSegment segment : segments) {
            if (segment.focus) focusCount++;
            else breakCount++;
        }
        int totalMinutes = cycleSessionTotalMinutes();
        return totalMinutes / 60 + "h " + totalMinutes % 60 + "m total · "
                + focusCount + " focus blocks · " + breakCount + " breaks";
    }

    private void updateCycleSliderLabel(TextView label, int minutes) {
        String blockName = selectedCycleFocus ? "Focus" : "Break";
        label.setText(blockName + " block " + (selectedCycleIndex + 1)
                + (minutes > 0 ? " · " + minutes + " min" : " · set duration"));
    }

    private void updateCycleSegmentLabel(int index, boolean focusBlock, int minutes) {
        ArrayList<TextView> views = focusBlock ? cycleFocusViews : cycleBreakViews;
        if (index >= 0 && index < views.size()) {
            views.get(index).setText((focusBlock ? "FOCUS\n" : "BREAK\n")
                    + minutes + " min");
        }
    }

    private void selectCycleBlock(int index, boolean focusBlock) {
        if (index < 0 || index >= cyclePlan.size()) return;
        selectedCycleIndex = index;
        selectedCycleFocus = focusBlock;
        render();
    }

    private void addCycle() {
        if (cyclePlan.size() >= 12) return;
        int focusMinutes = 25;
        int breakMinutes = 5;
        if ("Deep Work".equals(cyclePreset)) {
            focusMinutes = 50;
            breakMinutes = 10;
        } else if ("Ultradian".equals(cyclePreset)) {
            focusMinutes = 90;
            breakMinutes = 20;
        } else if (!cyclePlan.isEmpty()) {
            CycleBlock last = cyclePlan.get(cyclePlan.size() - 1);
            if (last.focusMinutes > 0) focusMinutes = last.focusMinutes;
            breakMinutes = last.breakMinutes;
        }
        if (cycleFocusTotalMinutes() + focusMinutes > 720) {
            cyclePlanSummary.setError("A session can contain up to 720 focus minutes");
            return;
        }
        cyclePlan.add(new CycleBlock(focusMinutes, breakMinutes));
        selectedCycleIndex = cyclePlan.size() - 1;
        selectedCycleFocus = true;
        cyclePreset = "Custom";
        saveCyclePlan(getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE), true);
        render();
    }

    private void removeCycle(int index) {
        if (cyclePlan.size() <= 1 || index < 0 || index >= cyclePlan.size()) return;
        cyclePlan.remove(index);
        selectedCycleIndex = Math.min(selectedCycleIndex, cyclePlan.size() - 1);
        selectedCycleFocus = true;
        cyclePreset = "Custom";
        saveCyclePlan(getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE), true);
        render();
    }

    private void logSessionManually() {
        LocalDateTime now = LocalDateTime.now();
        EditText date = input("Date", InputType.TYPE_CLASS_DATETIME);
        date.setText(now.toLocalDate().toString());
        makeDatePicker(date, "Session date", true);
        EditText start = input("Start time", InputType.TYPE_CLASS_DATETIME);
        start.setText(now.minusMinutes(25).format(DateTimeFormatter.ofPattern("HH:mm")));
        makeTimePicker(start, "Start time");
        EditText end = input("End time", InputType.TYPE_CLASS_DATETIME);
        end.setText(now.format(DateTimeFormatter.ofPattern("HH:mm")));
        makeTimePicker(end, "End time");
        MaterialAutoCompleteTextView topic = topicDropdown("Choose a study topic", "", "");
        EditText notes = input("What did you work on? (optional)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        notes.setMinLines(2);
        notes.setMaxLines(4);
        notes.setGravity(Gravity.TOP | Gravity.START);

        LinearLayout form = vertical();
        form.setPadding(dp(8), dp(4), dp(8), dp(4));
        addFieldLabel(form, "DATE");
        form.addView(date);
        addFieldLabel(form, "START TIME");
        form.addView(start);
        addFieldLabel(form, "END TIME");
        form.addView(end);
        addFieldLabel(form, "TOPIC");
        form.addView(topic);
        addFieldLabel(form, "NOTES · OPTIONAL");
        form.addView(notes);
        styleDialogContent(form);

        android.widget.ScrollView scrollableForm = new android.widget.ScrollView(this);
        scrollableForm.setFillViewport(true);
        scrollableForm.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Log a study session")
                .setView(scrollableForm)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save session", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    LocalDate day = parseDate(date, "Date");
                    LocalTime begin = parseTime(start, "Start time");
                    LocalTime finish = parseTime(end, "End time");
                    if (day == null || begin == null || finish == null) return;
                    if (day.isAfter(LocalDate.now())) {
                        date.setError("Sessions can be logged for today or earlier");
                        return;
                    }
                    if (begin.equals(finish)) {
                        end.setError("End time must differ from start time");
                        return;
                    }
                    String topicId = selectedTopicId(topic);
                    if (topicId.isEmpty()) {
                        topic.setError("Choose a study topic");
                        topic.requestFocus();
                        topic.showDropDown();
                        return;
                    }
                    int rawDurationSeconds = finish.toSecondOfDay() - begin.toSecondOfDay();
                    int durationSeconds = rawDurationSeconds < 0
                            ? rawDurationSeconds + 24 * 60 * 60
                            : rawDurationSeconds;
                    runStoreAction(() -> {
                        store.addSession(day.toString(), begin.toString(), finish.toString(),
                                durationSeconds, topicId, topic.getText().toString(),
                                false,
                                "", notes.getText().toString(), "");
                        Toast.makeText(this, "Study session saved", Toast.LENGTH_SHORT).show();
                        render();
                        dialog.dismiss();
                    });
                }));
        dialog.show();
    }

    private void clearPendingSessionRecap() {
        android.content.SharedPreferences prefs = getSharedPreferences(
                TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        if (prefs.contains(TimerAlarmScheduler.KEY_PENDING_RECAP_ID)) {
            prefs.edit().remove(TimerAlarmScheduler.KEY_PENDING_RECAP_ID).apply();
        }
    }

    private void renderStudyGarden() {
        int totalSeconds = 0;
        for (TrackerStore.Session session : store.getSessions()) {
            totalSeconds += Math.max(0, session.durationSeconds);
        }
        LinearLayout gardenCard = addCardBody(content, Color.parseColor(GREEN));
        LinearLayout gardenRow = row();
        LinearLayout gardenCopy = vertical();
        gardenCopy.addView(text("Your focus garden", 14, true));
        addCardHintTo(gardenCopy, totalSeconds == 0
                ? "No focus yet." : formatDuration(totalSeconds) + " focused");
        gardenRow.addView(gardenCopy, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        FocusGardenView garden = new FocusGardenView(this, totalSeconds / 60);
        gardenRow.addView(garden, new LinearLayout.LayoutParams(dp(80), dp(44)));
        gardenCard.addView(gardenRow);
    }

    private void renderSessionHistory() {
        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(DayOfWeek.MONDAY);
        int todaySeconds = 0, weekSeconds = 0;
        for (TrackerStore.Session session : store.getSessions()) {
            LocalDate sessionDay = safeDate(session.date);
            if (sessionDay == null) continue;
            if (sessionDay.equals(today)) todaySeconds += session.durationSeconds;
            if (!sessionDay.isBefore(monday) && !sessionDay.isAfter(monday.plusDays(6))) {
                weekSeconds += session.durationSeconds;
            }
        }
        for (TrackerStore.ReadingLog reading : store.getReadingTimeEntries()) {
            LocalDate readingDay = safeDate(reading.date);
            int seconds = reading.durationMinutes * 60;
            if (today.equals(readingDay)) todaySeconds += seconds;
            if (readingDay != null && !readingDay.isBefore(monday)
                    && !readingDay.isAfter(monday.plusDays(6))) weekSeconds += seconds;
        }
        LinearLayout totals = row();
        addMetricTile(totals, "Today", todaySeconds == 0 ? "—"
                : formatDuration(todaySeconds), GREEN);
        addMetricTile(totals, "This week", weekSeconds == 0 ? "—"
                : formatDuration(weekSeconds), GREEN);
        addCardBody(content, getColor(R.color.timer_accent)).addView(totals);

        LinearLayout filters = addCardBody(content, getColor(R.color.outline));
        EditText query = input("Search study topics", InputType.TYPE_CLASS_TEXT);
        EditText from = input("Start date", InputType.TYPE_CLASS_DATETIME);
        EditText to = input("End date", InputType.TYPE_CLASS_DATETIME);
        makeDatePicker(from, "Session start date", true);
        makeDatePicker(to, "Session end date", true);
        addFieldLabel(filters, "TOPIC");
        filters.addView(query);
        LinearLayout dateRange = row();
        LinearLayout fromColumn = vertical();
        LinearLayout toColumn = vertical();
        addFieldLabel(fromColumn, "FROM");
        fromColumn.addView(from);
        addFieldLabel(toColumn, "TO");
        toColumn.addView(to);
        dateRange.addView(fromColumn, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams toParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        toParams.setMargins(dp(8), 0, 0, 0);
        dateRange.addView(toColumn, toParams);
        filters.addView(dateRange);

        LinearLayout filterActions = row();
        MaterialButton apply = miniButton("Apply filters");
        apply.setOnClickListener(view -> {
            LocalDate start = optionalDate(from, "Start date");
            LocalDate end = optionalDate(to, "End date");
            if (from.getText().length() > 0 && start == null
                    || to.getText().length() > 0 && end == null) return;
            if (start != null && end != null && start.isAfter(end)) {
                to.setError("End date must be on or after start date");
                return;
            }
            sessionHistoryLimit = 20;
            displaySessionHistory(query.getText().toString(), start, end,
                    false);
        });
        filterActions.addView(apply, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));
        filters.addView(filterActions);

        LinearLayout list = vertical();
        list.setTag("session-history-list");
        content.addView(list);
        displaySessionHistory("", null, null, false);
    }

    private void displaySessionHistory(
            String query, LocalDate from, LocalDate to, boolean interruptedOnly) {
        LinearLayout list = null;
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View child = content.getChildAt(i);
            if ("session-history-list".equals(child.getTag())) {
                list = (LinearLayout) child;
                break;
            }
        }
        if (list == null) {
            list = vertical();
            list.setTag("session-history-list");
            content.addView(list);
        } else {
            list.removeAllViews();
        }

        List<TrackerStore.Session> entries = new ArrayList<>(store.getSessions());
        Collections.sort(entries, (a, b) ->
                (b.date + b.start).compareTo(a.date + a.start));
        String normalizedQuery = query.trim().toLowerCase(Locale.ROOT);
        List<TrackerStore.Session> matches = new ArrayList<>();
        int totalSeconds = 0;
        for (TrackerStore.Session session : entries) {
            LocalDate sessionDay = safeDate(session.date);
            if (sessionDay == null || from != null && sessionDay.isBefore(from)
                    || to != null && sessionDay.isAfter(to)
                    || interruptedOnly && !"true".equals(session.interrupted)) continue;
            String topicName = topicNameForSession(session);
            if (!normalizedQuery.isEmpty()
                    && !topicName.toLowerCase(Locale.ROOT).contains(normalizedQuery)) continue;
            matches.add(session);
            totalSeconds += session.durationSeconds;
        }
        if (matches.isEmpty()) {
            addHintTo(list, entries.isEmpty()
                    ? "Completed focus sessions will appear here."
                    : "No sessions match those filters. Try a wider date range.");
            return;
        }
        addCardTo(list, matches.size() + (matches.size() == 1 ? " session" : " sessions")
                + " · " + formatDuration(totalSeconds), GREEN);
        int shown = Math.min(matches.size(), sessionHistoryLimit);
        for (int i = 0; i < shown; i++) {
            TrackerStore.Session session = matches.get(i);
            String topicName = topicNameForSession(session);
            LinearLayout card = addCardBody(list, Color.parseColor(GREEN));
            card.addView(text(topicName.isEmpty() ? "Study session" : topicName, 15, true));
            TextView details = text(session.date + " · " + session.start + "–" + session.end
                    + "\n" + formatDuration(session.durationSeconds) + " · "
                    + "Focus session",
                    12, false);
            details.setTextColor(Color.parseColor(MUTED));
            card.addView(details);
            LinearLayout actions = row();
            MaterialButton edit = miniButton("Edit");
            edit.setOnClickListener(view -> editSession(session));
            MaterialButton delete = miniButton("Delete");
            delete.setTextColor(getColor(R.color.danger));
            delete.setOnClickListener(view -> confirmDeleteSession(session));
            LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(0, dp(48), 1);
            editParams.setMargins(0, dp(6), dp(6), 0);
            actions.addView(edit, editParams);
            LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                    0, dp(48), 1);
            deleteParams.setMargins(dp(6), dp(6), 0, 0);
            actions.addView(delete, deleteParams);
            card.addView(actions);
        }
        if (shown < matches.size()) {
            MaterialButton showAll = outlinedButton();
            stylePageOutlinedButton(showAll);
            showAll.setText("Show all " + matches.size() + " sessions");
            showAll.setOnClickListener(view -> {
                sessionHistoryLimit = matches.size();
                displaySessionHistory(query, from, to, interruptedOnly);
            });
            list.addView(showAll, cardParams());
        }
    }

    private NumberPicker makeTimePicker(int minimum, int maximum) {
        NumberPicker picker = new NumberPicker(this);
        picker.setMinValue(minimum);
        picker.setMaxValue(maximum);
        picker.setWrapSelectorWheel(true);
        picker.setFormatter(value -> String.format(Locale.getDefault(), "%02d", value));
        picker.setDescendantFocusability(NumberPicker.FOCUS_AFTER_DESCENDANTS);
        return picker;
    }

    private void addTimePickerColumn(
            LinearLayout parent, NumberPicker picker, String unit) {
        LinearLayout column = vertical();
        column.setGravity(Gravity.CENTER);
        column.setPadding(dp(3), dp(4), dp(3), dp(4));
        column.setBackground(roundedBackground("#E7F1EB", "#648C79", 12, 1));
        column.addView(picker, new LinearLayout.LayoutParams(dp(82), dp(138)));
        TextView label = text(unit, 12, true);
        label.setTextColor(Color.parseColor(BUTTON_DARK));
        label.setGravity(Gravity.CENTER);
        column.addView(label);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        params.setMargins(dp(4), 0, dp(4), 0);
        parent.addView(column, params);
    }

    private int selectedTimerDurationSeconds() {
        if (timerHoursPicker == null || timerMinutePicker == null
                || timerSecondPicker == null) {
            return timerDurationSeconds > 0 ? timerDurationSeconds : 5 * 60;
        }
        return timerHoursPicker.getValue() * 3600
                + timerMinutePicker.getValue() * 60 + timerSecondPicker.getValue();
    }

    private void updateTimerPreview() {
        if (timerRunning || timerCountdown == null || timerStatus == null) return;
        if (stopwatchMode) {
            timerCountdown.setText(formatStopwatchPrecise(0L));
            timerCountdown.setContentDescription("Stopwatch ready");
            timerStatus.setText("Ready");
            return;
        }
        int seconds = selectedTimerDurationSeconds();
        timerCountdown.setText(formatClock(seconds));
        timerCountdown.setContentDescription("Timer set for " + formatClock(seconds));
        timerStatus.setText("Ready");
    }

    private void resetTimerInput() {
        timerLaps.clear();
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putString(TimerAlarmScheduler.KEY_STOPWATCH_LAPS, "")
                .apply();
        if (timerHoursPicker != null) timerHoursPicker.setValue(0);
        if (timerMinutePicker != null) timerMinutePicker.setValue(5);
        if (timerSecondPicker != null) timerSecondPicker.setValue(0);
        timerDurationSeconds = 5 * 60;
        render();
    }

    private void addMainStopwatchLapButton(LinearLayout actions) {
        MaterialButton lap = miniButton("Lap");
        stylePageOutlinedButton(lap);
        lap.setContentDescription("Record stopwatch lap");
        lap.setOnClickListener(view -> recordMainStopwatchLap());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                dp(72), dp(ACTION_BUTTON_HEIGHT_DP));
        params.setMarginStart(dp(8));
        actions.addView(lap, params);
    }

    private void recordMainStopwatchLap() {
        long elapsed = activeStopwatchMillis(System.currentTimeMillis());
        timerLaps.add(elapsed);
        StringBuilder encoded = new StringBuilder();
        for (long lap : timerLaps) {
            if (encoded.length() > 0) encoded.append(',');
            encoded.append(lap);
        }
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putString(TimerAlarmScheduler.KEY_STOPWATCH_LAPS, encoded.toString())
                .apply();
        render();
    }

    private void renderMainStopwatchLaps(LinearLayout parent) {
        ArrayList<String> rows = new ArrayList<>();
        for (int i = 0; i < timerLaps.size(); i++) {
            long total = timerLaps.get(i);
            long previous = i == 0 ? 0L : timerLaps.get(i - 1);
            long split = Math.max(0L, total - previous);
            rows.add(String.format(Locale.getDefault(), "Lap %02d   +%s   %s",
                    i + 1, formatStopwatchPrecise(split),
                    formatStopwatchPrecise(total)));
        }
        for (int i = rows.size() - 1; i >= 0; i--) {
            addCardHintTo(parent, rows.get(i));
        }
    }

    private void setStopwatchMode(boolean enabled) {
        if (stopwatchMode == enabled) return;
        stopwatchMode = enabled;
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH_MODE, enabled)
                .apply();
        render();
    }

    private MultiTimerStore.Clock selectedStudyStopwatch() {
        String id = getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE)
                .getString(KEY_SELECTED_STUDY_STOPWATCH, "");
        return id.isEmpty() ? null : MultiTimerStore.find(this, id);
    }

    private void startSelectedStudyStopwatch() {
        MultiTimerStore.Clock existing = selectedStudyStopwatch();
        if (existing == null) {
            for (MultiTimerStore.Clock clock : MultiTimerStore.getClocks(this)) {
                if (!clock.stopwatch) continue;
                existing = clock;
                getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                        .putString(KEY_SELECTED_STUDY_STOPWATCH, clock.id)
                        .apply();
                break;
            }
        }
        if (existing != null && !existing.complete) {
            if (existing.paused) {
                MultiTimerStore.resume(this, existing.id, System.currentTimeMillis());
                render();
            }
            return;
        }
        if (existing != null) MultiTimerStore.remove(this, existing.id);
        TrackerStore.Topic activeTopic = TrackerMetrics.currentActiveTopic(store);
        String topicId = timerTopicIdValue;
        String topicName = timerTopicValue;
        if ((topicId == null || topicId.isEmpty()) && activeTopic != null) {
            topicId = activeTopic.id;
            topicName = activeTopic.name;
        }
        MultiTimerStore.Clock clock = MultiTimerStore.create(
                this, "Stopwatch", true, 0,
                topicId == null ? "" : topicId,
                topicName == null ? "" : topicName,
                System.currentTimeMillis());
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putString(KEY_SELECTED_STUDY_STOPWATCH, clock.id)
                .apply();
        render();
    }

    private void renderIndependentStopwatchLaps(
            LinearLayout parent, MultiTimerStore.Clock clock) {
        long previous = 0L;
        for (int i = 0; i < clock.laps.size(); i++) {
            long total = clock.laps.get(i);
            long split = Math.max(0L, total - previous);
            addCardHintTo(parent, String.format(Locale.getDefault(),
                    "Lap %02d   +%s   %s", i + 1,
                    formatStopwatchPrecise(split), formatStopwatchPrecise(total)));
            previous = total;
        }
    }

    private void styleModeButton(MaterialButton button, boolean selected) {
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor(selected ? BUTTON_MINT : BUTTON_DARK)));
        button.setTextColor(Color.parseColor(selected ? BUTTON_DARK : PAGE_TEXT));
        button.setStrokeColor(android.content.res.ColorStateList.valueOf(
                Color.parseColor(selected ? BUTTON_MINT : GREEN)));
        button.setStrokeWidth(selected ? 0 : dp(1));
    }

    private void confirmDiscardStopwatch() {
        new AlertDialog.Builder(this)
                .setTitle("Discard stopwatch session?")
                .setMessage("The elapsed time will not be added to your study history.")
                .setNegativeButton("Keep timing", null)
                .setPositiveButton("Discard", (dialog, which) -> discardStopwatch())
                .show();
    }

    private void discardStopwatch() {
        TimerAlarmScheduler.cancelTimer(this);
        TimerAlarmScheduler.cancelSnooze(this);
        FocusTimerNotificationService.sync(this);
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                .putLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS, 0L)
                .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, 0L)
                .putString(TimerAlarmScheduler.KEY_STOPWATCH_LAPS, "")
                .remove(TimerAlarmScheduler.KEY_TOKEN)
                .apply();
        timerRunning = false;
        timerPaused = false;
        timerStopwatch = false;
        timerElapsedSeconds = 0;
        timerElapsedMillis = 0L;
        timerLaps.clear();
        timerPausedRemainingMillis = 0L;
        timerStartMillis = 0L;
        timerStartElapsedMillis = 0L;
        timerEndMillis = 0L;
        timerDurationSeconds = 0;
        handler.removeCallbacks(timerTick);
        Toast.makeText(this, "Stopwatch discarded.", Toast.LENGTH_SHORT).show();
        render();
    }

    private void renderReadingLogForm() {
        LinearLayout form = addCardBody(content, getColor(R.color.outline));

        EditText date = input("Date (YYYY-MM-DD)", InputType.TYPE_CLASS_DATETIME);
        date.setText(LocalDate.now().toString());
        makeDatePicker(date, "Reading date", true);
        addFieldLabel(form, "DATE");
        form.addView(date);

        MaterialAutoCompleteTextView target = topicDropdown("Choose a topic", "", "");
        addFieldLabel(form, "TOPIC");
        form.addView(target);

        LinearLayout duration = row();
        EditText hours = input("0", InputType.TYPE_CLASS_NUMBER);
        EditText minutes = input("0", InputType.TYPE_CLASS_NUMBER);
        LinearLayout hoursColumn = vertical();
        addFieldLabel(hoursColumn, "HOURS");
        hoursColumn.addView(hours);
        duration.addView(hoursColumn, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout minutesColumn = vertical();
        addFieldLabel(minutesColumn, "MINUTES");
        minutesColumn.addView(minutes);
        LinearLayout.LayoutParams minutesParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        minutesParams.setMarginStart(dp(10));
        duration.addView(minutesColumn, minutesParams);
        form.addView(duration);

        EditText notes = input("Notes (optional)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        addFieldLabel(form, "NOTES");
        form.addView(notes);

        addPrimaryButton(form, "Save reading", () -> {
            LocalDate readingDay = parseDate(date, "Date");
            if (readingDay == null) return;
            if (readingDay.isAfter(LocalDate.now())) {
                date.setError("Reading can be logged for today or an earlier date");
                return;
            }
            String topicId = target.getTag() instanceof String
                    ? (String) target.getTag() : "";
            String targetName = target.getText().toString().trim();
            if (topicId.isEmpty() || targetName.isEmpty()) {
                target.setError("Choose a topic");
                target.requestFocus();
                return;
            }
            int durationMinutes;
            try {
                int hourCount = Integer.parseInt(hours.getText().toString().trim());
                int minuteCount = Integer.parseInt(minutes.getText().toString().trim());
                if (hourCount < 0 || hourCount > 12 || minuteCount < 0
                        || minuteCount > 59 || hourCount * 60 + minuteCount <= 0
                        || hourCount * 60 + minuteCount > 720) {
                    throw new NumberFormatException();
                }
                durationMinutes = hourCount * 60 + minuteCount;
            } catch (NumberFormatException exception) {
                hours.setError("Enter a duration from 1 minute to 12 hours");
                return;
            }
            runStoreAction(() -> {
                store.addReadingLog(readingDay.toString(), topicId,
                        durationMinutes, 0, notes.getText().toString().trim());
                Toast.makeText(this, "Reading saved", Toast.LENGTH_SHORT).show();
                render();
            });
        });
    }

    private void renderReadingHistory() {
        LinearLayout historyHeader = row();
        historyHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView historyTitle = text("Reading history", 16, true);
        historyHeader.addView(historyTitle, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        MaterialButton historyToggle = miniButton(readingHistoryExpanded ? "Hide" : "Show");
        historyToggle.setContentDescription(readingHistoryExpanded
                ? "Hide reading history" : "Show reading history");
        historyToggle.setOnClickListener(view -> {
            readingHistoryExpanded = !readingHistoryExpanded;
            getSharedPreferences(DailyReminderScheduler.PREFS, MODE_PRIVATE).edit()
                    .putBoolean("reading_history_expanded", readingHistoryExpanded).apply();
            render();
        });
        historyHeader.addView(historyToggle);
        content.addView(historyHeader, cardParams());
        if (!readingHistoryExpanded) return;

        LinearLayout filters = addCardBody(content, getColor(R.color.outline));
        filters.addView(text("Find a reading log", 15, true));
        EditText topicFilter = input("Search topics and notes", InputType.TYPE_CLASS_TEXT);
        topicFilter.setText(readingHistoryQuery);
        EditText from = input("Start date", InputType.TYPE_CLASS_DATETIME);
        EditText to = input("End date", InputType.TYPE_CLASS_DATETIME);
        if (readingHistoryFrom != null) from.setText(readingHistoryFrom.toString());
        if (readingHistoryTo != null) to.setText(readingHistoryTo.toString());
        makeDatePicker(from, "From date", true);
        makeDatePicker(to, "To date", true);
        addFieldLabel(filters, "SEARCH");
        filters.addView(topicFilter);
        topicFilter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count,
                    int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before,
                    int count) {
                readingHistoryQuery = s.toString();
                displayReadingHistory(readingHistoryQuery, readingHistoryFrom, readingHistoryTo);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout range = row();
        LinearLayout rangeFrom = vertical();
        LinearLayout rangeTo = vertical();
        addFieldLabel(rangeFrom, "FROM");
        rangeFrom.addView(from);
        addFieldLabel(rangeTo, "TO");
        rangeTo.addView(to);
        range.addView(rangeFrom, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams toParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        toParams.setMargins(dp(8), 0, 0, 0);
        range.addView(rangeTo, toParams);
        filters.addView(range);
        LinearLayout filterActions = row();
        MaterialButton apply = miniButton("Apply dates");
        apply.setOnClickListener(view -> {
            LocalDate start = optionalDate(from, "From date");
            LocalDate end = optionalDate(to, "To date");
            if (from.getText().length() > 0 && start == null
                    || to.getText().length() > 0 && end == null) return;
            if (start != null && end != null && start.isAfter(end)) {
                to.setError("Must not be before From date");
                return;
            }
            readingHistoryFrom = start;
            readingHistoryTo = end;
            displayReadingHistory(readingHistoryQuery, start, end);
        });
        filterActions.addView(apply, new LinearLayout.LayoutParams(0, dp(44), 1));
        MaterialButton clear = miniButton("Clear");
        clear.setOnClickListener(view -> {
            readingHistoryQuery = "";
            readingHistoryFrom = null;
            readingHistoryTo = null;
            render();
        });
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(0, dp(44), 1);
        clearParams.setMarginStart(dp(8));
        filterActions.addView(clear, clearParams);
        filters.addView(filterActions);

        LinearLayout list = vertical();
        list.setTag("reading-history-list");
        content.addView(list);
        displayReadingHistory(readingHistoryQuery, readingHistoryFrom, readingHistoryTo);
    }

    private void displayReadingHistory(String query, LocalDate from, LocalDate to) {
        LinearLayout list = null;
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            View child = content.getChildAt(i);
            if ("reading-history-list".equals(child.getTag())) {
                list = (LinearLayout) child;
                break;
            }
        }
        if (list == null) {
            list = vertical();
            list.setTag("reading-history-list");
            content.addView(list);
        } else {
            list.removeAllViews();
        }
        List<TrackerStore.ReadingLog> entries = new ArrayList<>(store.getReadingLogs());
        Collections.sort(entries, (a, b) -> {
            int dateOrder = b.date.compareTo(a.date);
            return dateOrder != 0 ? dateOrder
                    : Long.compare(b.loggedAtMillis, a.loggedAtMillis);
        });
        String normalizedQuery = query.trim().toLowerCase(Locale.ROOT);
        List<TrackerStore.ReadingLog> matches = new ArrayList<>();
        int totalMinutes = 0;
        int totalPages = 0;
        for (TrackerStore.ReadingLog entry : entries) {
            LocalDate entryDay = safeDate(entry.date);
            if (entryDay == null || from != null && entryDay.isBefore(from)
                    || to != null && entryDay.isAfter(to)) continue;
            String topic = topicNameForReading(entry);
            String searchable = (topic + " " + entry.notes).toLowerCase(Locale.ROOT);
            if (!normalizedQuery.isEmpty() && !searchable.contains(normalizedQuery)) continue;
            matches.add(entry);
            totalMinutes += entry.durationMinutes;
            totalPages += entry.pagesRead;
        }
        if (store.getReadingLogs().isEmpty()) {
            addHintTo(list, "No reading sessions yet.");
            return;
        }
        String summary = matches.size() + (matches.size() == 1 ? " reading log" : " reading logs")
                + " · " + formatDuration(totalMinutes * 60) + " recorded";
        if (totalPages > 0) summary += " · " + totalPages + " pages";
        addCardTo(list, summary, GREEN);
        if (matches.isEmpty()) {
            addHintTo(list, "No matches.");
            return;
        }
        for (TrackerStore.ReadingLog entry : matches) {
            LinearLayout card = addCardBody(list, Color.parseColor(GREEN));
            card.addView(text(topicNameForReading(entry), 15, true));
            TextView details = text(entry.date + " · "
                    + formatDuration(entry.durationMinutes * 60)
                    + (entry.pagesRead > 0 ? " · " + entry.pagesRead + " pages" : ""),
                    12, false);
            details.setTextColor(Color.parseColor(MUTED));
            card.addView(details);
            if (!entry.notes.isEmpty()) {
                TextView notes = text(entry.notes, 13, false);
                notes.setPadding(0, dp(6), 0, 0);
                card.addView(notes);
            }
            LinearLayout actions = row();
            MaterialButton edit = miniButton("Edit");
            edit.setOnClickListener(view -> editReadingLog(entry));
            MaterialButton delete = miniButton("Delete");
            delete.setTextColor(getColor(R.color.danger));
            delete.setOnClickListener(view -> confirmDeleteReadingLog(entry));
            LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(
                    0, dp(48), 1);
            editParams.setMargins(0, dp(6), dp(6), 0);
            actions.addView(edit, editParams);
            LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                    0, dp(48), 1);
            deleteParams.setMargins(dp(6), dp(6), 0, 0);
            actions.addView(delete, deleteParams);
            card.addView(actions);
        }
    }

    private String topicNameForReading(TrackerStore.ReadingLog reading) {
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (topic.id.equals(reading.topicId)) return topic.name;
        }
        return reading.topic == null || reading.topic.isEmpty()
                ? "Reading session" : reading.topic;
    }

    private void editSession(TrackerStore.Session session) {
        LinearLayout form = vertical();
        form.setPadding(dp(8), dp(4), dp(8), dp(4));
        EditText date = input("Date", InputType.TYPE_CLASS_DATETIME);
        date.setText(session.date);
        makeDatePicker(date, "Session date", true);
        addFieldLabel(form, "DATE");
        form.addView(date);
        EditText start = input("Start time", InputType.TYPE_CLASS_DATETIME);
        start.setText(editableTime(session.start));
        makeTimePicker(start, "Start time");
        addFieldLabel(form, "START TIME");
        form.addView(start);
        EditText end = input("End time", InputType.TYPE_CLASS_DATETIME);
        end.setText(editableTime(session.end));
        makeTimePicker(end, "End time");
        addFieldLabel(form, "END TIME · NEXT-DAY END TIMES ARE SUPPORTED");
        form.addView(end);
        MaterialAutoCompleteTextView topic = topicDropdown(
                "Choose a study topic", session.topicId, topicNameForSession(session));
        addFieldLabel(form, "TOPIC");
        form.addView(topic);
        styleDialogContent(form);

        android.widget.ScrollView scrollableForm = new android.widget.ScrollView(this);
        scrollableForm.setFillViewport(true);
        scrollableForm.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Edit study session")
                .setView(scrollableForm)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save changes", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    LocalDate day = parseDate(date, "Date");
                    LocalTime begin = parseTime(start, "Start time");
                    LocalTime finish = parseTime(end, "End time");
                    if (day == null || begin == null || finish == null) return;
                    if (day.isAfter(LocalDate.now())) {
                        date.setError("Sessions can be logged for today or an earlier date");
                        return;
                    }
                    if (begin.equals(finish)) {
                        end.setError("End time must differ from start time");
                        return;
                    }
                    String topicId = selectedTopicId(topic);
                    if (topicId.isEmpty()) {
                        topic.setError("Choose a study topic");
                        topic.requestFocus();
                        topic.showDropDown();
                        return;
                    }
                    runStoreAction(() -> {
                        store.updateSession(session.id, day.toString(), begin.toString(),
                                finish.toString(), topicId, false);
                        render();
                        dialog.dismiss();
                    });
                }));
        dialog.show();
    }

    private String editableTime(String value) {
        try {
            return LocalTime.parse(value).format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (RuntimeException exception) {
            return value == null ? "" : value;
        }
    }

    private void confirmDeleteSession(TrackerStore.Session session) {
        new AlertDialog.Builder(this)
                .setTitle("Delete this study session?")
                .setMessage(session.date + " · " + topicNameForSession(session) + "\n"
                        + formatDuration(session.durationSeconds)
                        + "\nThis will also update your study-time totals.")
                .setNegativeButton("Keep session", null)
                .setPositiveButton("Delete session", (dialog, which) -> runStoreAction(() -> {
                    store.deleteSession(session.id);
                    render();
                }))
                .show();
    }

    private void editReadingLog(TrackerStore.ReadingLog entry) {
        LinearLayout form = vertical();
        form.setPadding(dp(8), dp(4), dp(8), dp(4));
        EditText date = input("Date", InputType.TYPE_CLASS_DATETIME);
        date.setText(entry.date);
        makeDatePicker(date, "Reading date", true);
        addFieldLabel(form, "DATE");
        form.addView(date);
        MaterialAutoCompleteTextView target = readingTargetField(topicNameForReading(entry));
        addFieldLabel(form, "TARGET");
        form.addView(target);
        EditText hours = input("Hours read (e.g. 1.5)",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        hours.setText(String.format(Locale.ROOT, "%.2f", entry.durationMinutes / 60.0)
                .replaceAll("0+$", "").replaceAll("\\.$", ""));
        addFieldLabel(form, "TIME SPENT · HOURS");
        form.addView(hours);
        styleDialogContent(form);
        android.widget.ScrollView scrollableForm = new android.widget.ScrollView(this);
        scrollableForm.setFillViewport(true);
        scrollableForm.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Edit reading log")
                .setView(scrollableForm)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save changes", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    LocalDate day = parseDate(date, "Date");
                    if (day == null) return;
                    if (day.isAfter(LocalDate.now())) {
                        date.setError("Reading can be logged for today or an earlier date");
                        return;
                    }
                    String targetName = target.getText().toString().trim();
                    if (targetName.isEmpty()) {
                        target.setError("Choose or enter what you were reading");
                        target.requestFocus();
                        return;
                    }
                    int duration;
                    try {
                        double hoursRead = Double.parseDouble(hours.getText().toString().trim());
                        if (!Double.isFinite(hoursRead) || hoursRead <= 0 || hoursRead > 12) {
                            throw new NumberFormatException();
                        }
                        duration = (int) Math.round(hoursRead * 60);
                        if (duration < 1 || duration > 720) throw new NumberFormatException();
                    } catch (NumberFormatException exception) {
                        hours.setError("Enter more than 0 and up to 12 hours");
                        return;
                    }
                    runStoreAction(() -> {
                        store.updateReadingLogForTarget(entry.id, day.toString(),
                                targetName, duration, entry.pagesRead, entry.notes);
                        render();
                        dialog.dismiss();
                    });
                }));
        dialog.show();
    }

    private void confirmDeleteReadingLog(TrackerStore.ReadingLog entry) {
        new AlertDialog.Builder(this)
                .setTitle("Delete this reading log?")
                .setMessage(entry.date + " · " + topicNameForReading(entry) + "\n"
                        + formatDuration(entry.durationMinutes * 60)
                        + "\nIts time stays in topic totals and study-time charts.")
                .setNegativeButton("Keep log", null)
                .setPositiveButton("Delete log", (dialog, which) -> runStoreAction(() -> {
                    store.deleteReadingLog(entry.id);
                    render();
                }))
                .show();
    }

    private MaterialAutoCompleteTextView readingTargetField(String currentTarget) {
        MaterialAutoCompleteTextView field = new MaterialAutoCompleteTextView(this);
        field.setHint("Choose a target");
        field.setTextColor(Color.parseColor(PAGE_TEXT));
        field.setHintTextColor(Color.parseColor(MUTED));
        field.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor(LINE)));
        field.setSingleLine(true);
        field.setThreshold(0);
        ArrayList<String> targets = new ArrayList<>(readingTargetNames());
        String addTargetOption = "＋ Add custom target…";
        targets.add(addTargetOption);
        field.setInputType(InputType.TYPE_NULL);
        field.setAdapter(new ArrayAdapter<String>(this, 0, targets) {
            @Override public View getView(int position, View convertView,
                    android.view.ViewGroup parent) {
                return topicDropdownRow(getItem(position));
            }

            @Override public View getDropDownView(int position, View convertView,
                    android.view.ViewGroup parent) {
                return topicDropdownRow(getItem(position));
            }
        });
        android.graphics.drawable.GradientDrawable dropdownBackground =
                new android.graphics.drawable.GradientDrawable();
        dropdownBackground.setColor(Color.parseColor(BUTTON_SURFACE));
        dropdownBackground.setCornerRadius(dp(14));
        dropdownBackground.setStroke(dp(1), Color.parseColor(BUTTON_OUTLINE));
        field.setDropDownBackgroundDrawable(dropdownBackground);
        field.setDropDownHeight(dp(420));
        field.setMinHeight(dp(48));
        android.graphics.drawable.Drawable chevron =
                getDrawable(R.drawable.ic_action_expand_more).mutate();
        chevron.setTint(Color.parseColor(PAGE_TEXT));
        field.setCompoundDrawablePadding(dp(8));
        field.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, chevron, null);
        field.setText(currentTarget, false);
        field.setOnClickListener(view -> field.showDropDown());
        field.setOnItemClickListener((parent, view, position, itemId) -> {
            String selected = targets.get(position);
            if (addTargetOption.equals(selected)) {
                promptForReadingTarget(field);
            } else {
                field.setText(selected, false);
                field.setError(null);
            }
        });
        field.setOnTouchListener((view, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_UP) {
                android.graphics.drawable.Drawable endIcon =
                        field.getCompoundDrawablesRelative()[2];
                if (endIcon != null && event.getX() >= field.getWidth()
                        - field.getPaddingEnd() - endIcon.getBounds().width()) {
                    field.showDropDown();
                    return true;
                }
            }
            return false;
        });
        return field;
    }

    private void promptForReadingTarget(MaterialAutoCompleteTextView field) {
        EditText customTarget = input("Target name", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        new AlertDialog.Builder(this)
                .setTitle("Add custom target")
                .setView(customTarget)
                .setNegativeButton("Cancel", (dialog, which) -> {
                    if (field.getText().length() == 0) field.setText("", false);
                })
                .setPositiveButton("Use target", (dialog, which) -> {
                    String value = customTarget.getText().toString().trim();
                    if (value.isEmpty()) {
                        field.setError("Choose a target or enter a name");
                        return;
                    }
                    field.setText(value, false);
                    field.setError(null);
                })
                .show();
        customTarget.requestFocus();
    }

    private MaterialAutoCompleteTextView topicDropdown(
            String hint, String selectedTopicId, String selectedTopicName) {
        return topicDropdown(hint, selectedTopicId, selectedTopicName, false);
    }

    private MaterialAutoCompleteTextView topicDropdown(
            String hint, String selectedTopicId, String selectedTopicName,
            boolean includeFreeStudy) {
        MaterialAutoCompleteTextView field = new MaterialAutoCompleteTextView(this);
        field.setHint(hint);
        field.setTextColor(Color.parseColor(PAGE_TEXT));
        field.setHintTextColor(Color.parseColor(MUTED));
        field.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor(LINE)));
        field.setSingleLine(true);
        field.setThreshold(0);
        field.setInputType(InputType.TYPE_NULL);
        field.setTag("");
        List<String> names = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        names.add("Choose a topic");
        ids.add("");
        int selectedPosition = 0;
        for (TrackerStore.Topic topic : store.getTopics()) {
            names.add(topic.name);
            ids.add(topic.id);
            if (!selectedTopicId.isEmpty() && selectedTopicId.equals(topic.id)
                    || selectedTopicId.isEmpty() && topic.name.equals(selectedTopicName)) {
                selectedPosition = names.size() - 1;
            }
        }
        if (includeFreeStudy) {
            for (String targetName : readingTargetNames()) {
                if (names.contains(targetName)) continue;
                names.add(targetName);
                ids.add("");
                if (selectedTopicId.isEmpty() && targetName.equals(selectedTopicName)) {
                    selectedPosition = names.size() - 1;
                }
            }
            names.add("Free study / Review");
            ids.add("free-study");
            if ("free-study".equals(selectedTopicId)
                    || (selectedTopicId.isEmpty()
                    && "Free study / Review".equals(selectedTopicName))) {
                selectedPosition = names.size() - 1;
            }
            names.add("Other activity...");
            ids.add("other-activity");
        }
        field.setAdapter(new ArrayAdapter<String>(this, 0, names) {
            @Override public View getView(int position, View convertView,
                    android.view.ViewGroup parent) {
                return topicDropdownRow(getItem(position));
            }

            @Override public View getDropDownView(int position, View convertView,
                    android.view.ViewGroup parent) {
                return topicDropdownRow(getItem(position));
            }
        });
        android.graphics.drawable.GradientDrawable dropdownBackground =
                new android.graphics.drawable.GradientDrawable();
        dropdownBackground.setColor(Color.parseColor(BUTTON_SURFACE));
        dropdownBackground.setCornerRadius(dp(14));
        dropdownBackground.setStroke(dp(1), Color.parseColor(BUTTON_OUTLINE));
        field.setDropDownBackgroundDrawable(dropdownBackground);
        field.setDropDownHeight(dp(420));
        field.setMinHeight(dp(48));
        field.setOnItemClickListener((parent, view, position, itemId) -> {
            if (includeFreeStudy && field == timerTopic
                    && "other-activity".equals(ids.get(position))) {
                promptForTimerActivity(field);
                return;
            }
            field.setTag(ids.get(position));
            if (includeFreeStudy && field == timerTopic) {
                timerTopicIdValue = ids.get(position);
                timerTopicValue = names.get(position);
                timerTopicOverridden = true;
                timerCurriculumStep = "";
            }
        });
        field.setText(selectedPosition == 0 ? "" : names.get(selectedPosition), false);
        if (selectedPosition > 0) field.setTag(ids.get(selectedPosition));
        field.setOnClickListener(view -> field.showDropDown());
        field.setContentDescription(hint + ". Tap to choose a topic.");
        return field;
    }

    private void promptForTimerActivity(MaterialAutoCompleteTextView field) {
        LinearLayout form = vertical();
        form.setPadding(dp(24), dp(4), dp(24), dp(8));
        TextView description = text("Name this timer.", 14, false);
        description.setTextColor(getColor(R.color.text_secondary));
        description.setPadding(dp(4), 0, dp(4), dp(12));
        form.addView(description);

        TextInputLayout activityNameLayout = new TextInputLayout(this);
        activityNameLayout.setHint("Activity name");
        activityNameLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        activityNameLayout.setBoxStrokeColor(getColor(R.color.primary));
        activityNameLayout.setBoxStrokeWidth(dp(1));
        activityNameLayout.setBoxStrokeWidthFocused(dp(2));
        activityNameLayout.setBoxCornerRadii(dp(12), dp(12), dp(12), dp(12));
        activityNameLayout.setHintTextColor(android.content.res.ColorStateList.valueOf(
                getColor(R.color.text_muted)));
        TextInputEditText activityName = new TextInputEditText(this);
        activityName.setSingleLine(true);
        activityName.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        activityName.setTextColor(getColor(R.color.text_primary));
        activityName.setHintTextColor(getColor(R.color.text_muted));
        activityNameLayout.addView(activityName, new TextInputLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        form.addView(activityNameLayout);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Time another activity")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Use activity", null)
                .create();
        dialog.setOnCancelListener(ignored -> field.setText(timerTopicValue, false));
        dialog.setOnShowListener(ignored ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                    String value = activityName.getText() == null
                            ? "" : activityName.getText().toString().trim();
                    if (value.isEmpty()) {
                        activityNameLayout.setError("Enter an activity name");
                        return;
                    }
                    activityNameLayout.setError(null);
                    timerTopicIdValue = "";
                    timerTopicValue = value;
                    timerTopicOverridden = true;
                    timerCurriculumStep = "";
                    field.setTag("");
                    field.setText(value, false);
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private List<String> readingTargetNames() {
        ArrayList<String> targets = new ArrayList<>();
        TrackerStore.Topic activeTopic = TrackerMetrics.currentActiveTopic(store);
        if (activeTopic != null && !isRemovedReadingTarget(activeTopic.name)) {
            targets.add(activeTopic.name);
        }
        String[] suggestions = {
                "Philosophy", "Programming", "Exam Prep",
                "Psychology"
        };
        for (String suggestion : suggestions) {
            if (!targets.contains(suggestion)) targets.add(suggestion);
        }
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (!isRemovedReadingTarget(topic.name) && !targets.contains(topic.name)) {
                targets.add(topic.name);
            }
        }
        for (TrackerStore.ReadingLog reading : store.getReadingLogs()) {
            String savedTarget = topicNameForReading(reading);
            if (!savedTarget.isEmpty() && !isRemovedReadingTarget(savedTarget)
                    && !targets.contains(savedTarget)) {
                targets.add(savedTarget);
            }
        }
        for (TrackerStore.Session session : store.getSessions()) {
            if (session.topicId == null || session.topicId.isEmpty()) {
                String savedActivity = topicNameForSession(session);
                if (!savedActivity.isEmpty() && !isRemovedReadingTarget(savedActivity)
                        && !targets.contains(savedActivity)) {
                    targets.add(savedActivity);
                }
            }
        }
        return targets;
    }

    private boolean isRemovedReadingTarget(String target) {
        return "Computer Science".equalsIgnoreCase(target)
                || "History".equalsIgnoreCase(target)
                || "Literature".equalsIgnoreCase(target)
                || "Economics".equalsIgnoreCase(target)
                || "Mathematics".equalsIgnoreCase(target)
                || "Science".equalsIgnoreCase(target);
    }

    private TextView topicDropdownRow(String topicName) {
        TextView option = new TextView(this);
        option.setText(topicName);
        option.setTextColor(Color.parseColor(PAGE_TEXT));
        option.setTextSize(14);
        option.setGravity(Gravity.CENTER_VERTICAL);
        option.setMinHeight(dp(44));
        option.setPadding(dp(18), 0, dp(18), 0);
        option.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(
                        Color.argb(42, 184, 227, 197)), null, null));
        return option;
    }

    private String selectedTopicId(EditText field) {
        Object tag = field.getTag();
        return tag instanceof String ? (String) tag : "";
    }

    private String topicIdForName(String name) {
        if (name == null || name.isEmpty()) return "";
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (topic.name.equals(name)) return topic.id;
        }
        String pathTopic = Curriculum.targetNameForPreviousTopic(name);
        if (pathTopic != null) {
            for (TrackerStore.Topic topic : store.getTopics()) {
                if (topic.name.equals(pathTopic)) return topic.id;
            }
        }
        return "";
    }

    private TrackerStore.Topic nextIncompleteTopic() {
        for (TrackerStore.Topic topic : store.getTopics()) {
            for (TrackerStore.TopicItem item : topic.items) {
                if (!item.done) return topic;
            }
        }
        return null;
    }

    private TrackerStore.TopicItem nextIncompleteItem(TrackerStore.Topic topic) {
        if (topic == null) return null;
        for (TrackerStore.TopicItem item : topic.items) {
            if (!item.done) return item;
        }
        return null;
    }

    private String topicNameForSession(TrackerStore.Session session) {
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (topic.id.equals(session.topicId)) return topic.name;
        }
        return session.topic == null ? "" : session.topic;
    }

    private void jotDistraction() {
        EditText note = input("Write it down and return to focus", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        note.setMinLines(2);
        note.setMaxLines(5);
        new AlertDialog.Builder(this)
                .setTitle("Distraction note")
                .setView(note)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String value = note.getText().toString().trim();
                    if (value.isEmpty()) return;
                    timerDistractionsValue = timerDistractionsValue.isEmpty() ? value
                            : timerDistractionsValue + "\n" + value;
                    getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                            .putString(TimerAlarmScheduler.KEY_DISTRACTIONS,
                                    timerDistractionsValue)
                            .apply();
                    Toast.makeText(this, "Saved. Back to focus.", Toast.LENGTH_SHORT).show();
                    render();
                })
                .show();
    }

    private void startTimer() {
        if (stopwatchMode) {
            startSelectedStudyStopwatch();
            return;
        }
        timerTopicIdValue = selectedTopicId(timerTopic);
        if (timerTopic.getText().toString().trim().isEmpty()) {
            timerTopic.setError("Choose a study topic");
            timerTopic.requestFocus();
            timerTopic.showDropDown();
            return;
        }
        timerTopicValue = timerTopic.getText().toString().trim();
        timerIntentionValue = "";
        timerRecapValue = "";
        timerDistractionsValue = "";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATIONS);
            return;
        }
        if (!FocusTimerNotificationService.notificationsAvailable(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Turn on timer notifications")
                    .setMessage("Allow the active timer notification to show your time and provide pause and resume controls.")
                    .setNegativeButton("Not now", null)
                    .setPositiveButton("Open settings", (dialog, which) ->
                            openFocusTimerNotificationSettings())
                    .show();
            return;
        }
        if (!alarmNotificationsAvailable()) {
            new AlertDialog.Builder(this)
                    .setTitle("Turn on timer alarm notifications")
                    .setMessage("Allow Sylvara's alarm notifications so the timer can play its "
                            + "selected sound when it ends.")
                    .setNegativeButton("Not now", null)
                    .setPositiveButton("Open settings", (dialog, which) ->
                            openAlarmNotificationSettings())
                    .show();
            return;
        }
        if (!TimerAlarmScheduler.canScheduleExact(this)) {
            try {
                Intent settings = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName()));
                startActivity(settings);
                Toast.makeText(this, "Allow exact alarms, then tap Start focus timer again.",
                        Toast.LENGTH_LONG).show();
            } catch (RuntimeException exception) {
                Toast.makeText(this, "Exact alarm access is required for an on-time timer.",
                        Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && !skipBatteryOptimizationPrompt
                && !getSharedPreferences(PREFS_APP_ONBOARDING, MODE_PRIVATE)
                        .getBoolean(KEY_TIMER_BATTERY_PROMPT_HANDLED, false)) {
            android.os.PowerManager powerManager =
                    getSystemService(android.os.PowerManager.class);
            if (powerManager != null
                    && !powerManager.isIgnoringBatteryOptimizations(getPackageName())) {
                new AlertDialog.Builder(this)
                        .setTitle("Keep timer completion on time")
                        .setMessage("This phone can delay timers while Sylvara is sleeping. "
                                + "Allow unrestricted battery use so timer completion can run "
                                + "without opening the app first.")
                        .setNegativeButton("Start anyway", (dialog, which) -> {
                            skipBatteryOptimizationPrompt = true;
                            getSharedPreferences(PREFS_APP_ONBOARDING, MODE_PRIVATE).edit()
                                    .putBoolean(KEY_TIMER_BATTERY_PROMPT_HANDLED, true)
                                    .apply();
                            startTimer();
                        })
                        .setPositiveButton("Allow", (dialog, which) -> {
                            getSharedPreferences(PREFS_APP_ONBOARDING, MODE_PRIVATE).edit()
                                    .putBoolean(KEY_TIMER_BATTERY_PROMPT_HANDLED, true)
                                    .apply();
                            startTimerAfterBatterySettings = true;
                            try {
                                startActivity(new Intent(
                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                        Uri.parse("package:" + getPackageName())));
                            } catch (RuntimeException exception) {
                                startTimerAfterBatterySettings = false;
                                Log.e(TAG, "Could not open battery optimization settings",
                                        exception);
                                Toast.makeText(this,
                                        "Allow unrestricted battery use for Sylvara in system settings.",
                                        Toast.LENGTH_LONG).show();
                            }
                        })
                        .show();
                return;
            }
        }
        skipBatteryOptimizationPrompt = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                && !skipFullScreenAlarmPrompt
                && !getSharedPreferences(PREFS_APP_ONBOARDING, MODE_PRIVATE)
                        .getBoolean(KEY_TIMER_FULLSCREEN_PROMPT_HANDLED, false)) {
            android.app.NotificationManager notificationManager =
                    getSystemService(android.app.NotificationManager.class);
            if (notificationManager != null
                    && !notificationManager.canUseFullScreenIntent()) {
                new AlertDialog.Builder(this)
                        .setTitle("Allow timer alarms over the lock screen")
                        .setMessage("The timer sound can still play, but Android may not wake "
                                + "the screen or show its controls while locked. Allow full-screen "
                                + "notifications for Sylvara, or start the timer without them.")
                        .setNegativeButton("Start anyway", (dialog, which) -> {
                            skipFullScreenAlarmPrompt = true;
                            getSharedPreferences(PREFS_APP_ONBOARDING, MODE_PRIVATE).edit()
                                    .putBoolean(KEY_TIMER_FULLSCREEN_PROMPT_HANDLED, true)
                                    .apply();
                            startTimer();
                        })
                        .setPositiveButton("Allow", (dialog, which) -> {
                            getSharedPreferences(PREFS_APP_ONBOARDING, MODE_PRIVATE).edit()
                                    .putBoolean(KEY_TIMER_FULLSCREEN_PROMPT_HANDLED, true)
                                    .apply();
                            openFullScreenAlarmSettings();
                        })
                        .show();
                return;
            }
        }
        skipFullScreenAlarmPrompt = false;
        int selectedSeconds = selectedTimerDurationSeconds();
        if (selectedSeconds < 1 || selectedSeconds > 12 * 60 * 60) {
            Toast.makeText(this, "Set a timer from 1 second to 12 hours.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (showTranssionTimerNotice(this::startTimer)) return;
        timerDurationSeconds = selectedSeconds;
        timerStopwatch = false;
        timerCycleEnabled = false;
        cycleModeSelected = false;
        timerCycleBreak = false;
        timerPaused = false;
        timerPausedRemainingMillis = 0L;
        timerElapsedSeconds = 0;
        timerElapsedMillis = 0L;
        timerLaps.clear();
        TimerAlarmScheduler.cancelSnooze(this);
        timerStartMillis = System.currentTimeMillis();
        timerStartElapsedMillis = SystemClock.elapsedRealtime();
        timerSessionStartMillis = timerStartMillis;
        timerEndMillis = timerStartMillis + timerDurationSeconds * 1000L;
        timerTopicValue = timerTopic.getText().toString().trim();
        timerToken = UUID.randomUUID().toString();
        timerRunning = true;
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putBoolean(TimerAlarmScheduler.KEY_RUNNING, true)
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                .putString(TimerAlarmScheduler.KEY_TOKEN, timerToken)
                .putLong(TimerAlarmScheduler.KEY_START_MILLIS, timerStartMillis)
                .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS,
                        timerStartElapsedMillis)
                .putLong(TimerAlarmScheduler.KEY_SESSION_START_MILLIS, timerSessionStartMillis)
                .putLong(TimerAlarmScheduler.KEY_END_MILLIS, timerEndMillis)
                .putInt(TimerAlarmScheduler.KEY_DURATION_SECONDS, timerDurationSeconds)
                .putInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0)
                .putLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS, 0L)
                .putLong(TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L)
                .putString(TimerAlarmScheduler.KEY_TOPIC, timerTopicValue)
                .putString(TimerAlarmScheduler.KEY_TOPIC_ID, timerTopicIdValue)
                .putBoolean(TimerAlarmScheduler.KEY_INTERRUPTED, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, timerCycleEnabled)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                .putInt(TimerAlarmScheduler.KEY_CYCLE_FOCUS_COUNT, 0)
                .putInt(TimerAlarmScheduler.KEY_CYCLE_REMAINING_SECONDS, 0)
                .putString(TimerAlarmScheduler.KEY_STOPWATCH_LAPS, "")
                .putString(TimerAlarmScheduler.KEY_INTENTION, timerIntentionValue)
                .putString(TimerAlarmScheduler.KEY_RECAP, "")
                .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, timerCurriculumStep)
                .apply();
        TimerAlarmScheduler.scheduleTimer(this, timerEndMillis, timerToken);
        FocusTimerNotificationService.sync(this);
        render();
        handler.removeCallbacks(timerTick);
        handler.post(timerTick);
    }

    private void startStopwatch() {
        timerCycleEnabled = false;
        timerCycleBreak = false;
        cycleModeSelected = false;
        timerStopwatch = true;
        timerPaused = false;
        timerPausedRemainingMillis = 0L;
        timerElapsedSeconds = 0;
        timerElapsedMillis = 0L;
        timerLaps.clear();
        timerDurationSeconds = 0;
        TimerAlarmScheduler.cancelTimer(this);
        TimerAlarmScheduler.cancelSnooze(this);
        timerStartMillis = System.currentTimeMillis();
        timerStartElapsedMillis = SystemClock.elapsedRealtime();
        timerSessionStartMillis = timerStartMillis;
        timerEndMillis = 0L;
        timerTopicValue = timerTopic.getText().toString().trim();
        timerIntentionValue = "";
        timerDistractionsValue = "";
        timerToken = UUID.randomUUID().toString();
        timerRunning = true;
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putBoolean(TimerAlarmScheduler.KEY_RUNNING, true)
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH, true)
                .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                .putString(TimerAlarmScheduler.KEY_TOKEN, timerToken)
                .putLong(TimerAlarmScheduler.KEY_START_MILLIS, timerStartMillis)
                .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS,
                        timerStartElapsedMillis)
                .putLong(TimerAlarmScheduler.KEY_SESSION_START_MILLIS, timerSessionStartMillis)
                .putLong(TimerAlarmScheduler.KEY_END_MILLIS, 0L)
                .putInt(TimerAlarmScheduler.KEY_DURATION_SECONDS, 0)
                .putInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0)
                .putLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS, 0L)
                .putLong(TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L)
                .putString(TimerAlarmScheduler.KEY_TOPIC, timerTopicValue)
                .putString(TimerAlarmScheduler.KEY_TOPIC_ID, timerTopicIdValue)
                .putBoolean(TimerAlarmScheduler.KEY_INTERRUPTED, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)
                .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                .putString(TimerAlarmScheduler.KEY_INTENTION, timerIntentionValue)
                .putString(TimerAlarmScheduler.KEY_RECAP, "")
                .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, timerCurriculumStep)
                .putString(TimerAlarmScheduler.KEY_STOPWATCH_LAPS, "")
                .apply();
        FocusTimerNotificationService.sync(this);
        render();
        handler.removeCallbacks(timerTick);
        handler.post(timerTick);
    }

    private void pauseTimer() {
        if (!timerRunning || timerPaused) return;
        long now = System.currentTimeMillis();
        if (timerStopwatch) {
            timerElapsedMillis = activeStopwatchMillis(now);
            timerElapsedSeconds = (int) Math.min(Integer.MAX_VALUE, timerElapsedMillis / 1000L);
        } else {
            timerPausedRemainingMillis = Math.max(0L, timerEndMillis - now);
        }
        timerPaused = true;
        handler.removeCallbacks(timerTick);
        TimerAlarmScheduler.cancelTimer(this);
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, true)
                .putInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, timerElapsedSeconds)
                .putLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS, timerElapsedMillis)
                .putLong(TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS,
                        timerPausedRemainingMillis)
                .apply();
        FocusTimerNotificationService.sync(this);
        render();
    }

    private void resumeTimer() {
        if (!timerRunning || !timerPaused) return;
        timerStartMillis = System.currentTimeMillis();
        timerStartElapsedMillis = SystemClock.elapsedRealtime();
        timerPaused = false;
        if (!timerStopwatch) {
            timerEndMillis = timerStartMillis + timerPausedRemainingMillis;
        }
        getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                .putLong(TimerAlarmScheduler.KEY_START_MILLIS, timerStartMillis)
                .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS,
                        timerStartElapsedMillis)
                .putLong(TimerAlarmScheduler.KEY_SESSION_START_MILLIS, timerSessionStartMillis)
                .putLong(TimerAlarmScheduler.KEY_END_MILLIS, timerEndMillis)
                .apply();
        if (!timerStopwatch) TimerAlarmScheduler.scheduleTimer(this, timerEndMillis, timerToken);
        FocusTimerNotificationService.sync(this);
        render();
        handler.removeCallbacks(timerTick);
        handler.post(timerTick);
    }

    private long activeStopwatchSeconds(long now) {
        return Math.min(Integer.MAX_VALUE, activeStopwatchMillis(now) / 1000L);
    }

    private long activeStopwatchMillis(long now) {
        return Math.min((long) Integer.MAX_VALUE * 1000L,
                StopwatchTime.elapsedMillis(timerElapsedMillis, timerStartMillis,
                        timerStartElapsedMillis, now, SystemClock.elapsedRealtime(),
                        !timerPaused));
    }

    private long remainingTimerSeconds(long now) {
        long remainingMillis = timerPaused
                ? timerPausedRemainingMillis : Math.max(0L, timerEndMillis - now);
        return Math.max(0L, (remainingMillis + 999L) / 1000L);
    }

    private void stopTimer() {
        android.content.SharedPreferences prefs = getSharedPreferences(
                TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false)) {
            restoreTimerState();
            render();
            return;
        }
        if (prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)) {
            TimerAlarmScheduler.cancelTimer(this);
            TimerAlarmScheduler.cancelSnooze(this);
            prefs.edit()
                    .putBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                    .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                    .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)
                    .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                    .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                    .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                    .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, 0L)
                    .remove(TimerAlarmScheduler.KEY_PENDING_RECAP_ID)
                    .apply();
            FocusTimerNotificationService.sync(this);
            timerRunning = false;
            timerPaused = false;
            timerCycleEnabled = false;
            timerCycleBreak = false;
            cycleModeSelected = false;
            handler.removeCallbacks(timerTick);
            Toast.makeText(this, "Focus cycle stopped.", Toast.LENGTH_SHORT).show();
            render();
            return;
        }
        long now = System.currentTimeMillis();
        long elapsedMillis = timerStopwatch
                ? activeStopwatchMillis(now)
                : timerDurationSeconds * 1000L - (timerPaused
                    ? timerPausedRemainingMillis : Math.max(0L, timerEndMillis - now));
        int seconds = (int) Math.max(1L,
                Math.min(Integer.MAX_VALUE, elapsedMillis / 1000L));
        LocalDateTime start = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(timerSessionStartMillis), ZoneId.systemDefault());
        LocalDateTime end = LocalDateTime.now();
        try {
            TimerAlarmScheduler.cancelTimer(this);
            TimerAlarmScheduler.cancelSnooze(this);
            store.addSession(start.toLocalDate().toString(),
                    start.format(DateTimeFormatter.ofPattern("HH:mm")),
                    end.format(DateTimeFormatter.ofPattern("HH:mm")),
                    seconds, timerTopicIdValue, timerTopicValue, false,
                    prefs.getString(TimerAlarmScheduler.KEY_INTENTION, ""),
                    prefs.getString(TimerAlarmScheduler.KEY_RECAP, ""),
                    prefs.getString(TimerAlarmScheduler.KEY_DISTRACTIONS, ""));
            prefs.edit()
                    .putBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                    .putBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                    .putBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)
                    .putBoolean(TimerAlarmScheduler.KEY_ALARM_RINGING, false)
                    .putLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, 0L)
                    .putBoolean(TimerAlarmScheduler.KEY_CYCLE_ENABLED, false)
                    .putBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                    .remove(TimerAlarmScheduler.KEY_PENDING_RECAP_ID)
                    .putString(TimerAlarmScheduler.KEY_INTENTION, "")
                    .putString(TimerAlarmScheduler.KEY_DISTRACTIONS, "")
                    .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, "")
                    .apply();
            FocusTimerNotificationService.sync(this);
            timerRunning = false;
            timerPaused = false;
            timerStopwatch = false;
            timerCycleEnabled = false;
            timerCycleBreak = false;
            cycleModeSelected = false;
            timerElapsedSeconds = 0;
            timerElapsedMillis = 0L;
            handler.removeCallbacks(timerTick);
            Toast.makeText(this, "Session saved: " + formatDuration(seconds),
                    Toast.LENGTH_SHORT).show();
            render();
        } catch (IOException exception) {
            if (timerRunning && !timerPaused) {
                TimerAlarmScheduler.scheduleTimer(this,
                        Math.max(System.currentTimeMillis() + 1000, timerEndMillis), timerToken);
            }
            showError(exception);
        }
    }

    private void renderStreaks() {
        pageHeader("Your streaks", "");
        int count = 0;
        for (TrackerStore.Habit habit : store.getHabits()) {
            if (!habit.core) continue;
            count++;
            TrackerMetrics.Streak streak = TrackerMetrics.streak(
                    store, habit.id, LocalDate.now());
            LinearLayout body = addCardBody(content, Color.parseColor(AMBER));
            body.addView(text(habit.name, 16, true));
            LinearLayout highlight = row();
            ImageView flame = new ImageView(this);
            flame.setImageResource(R.drawable.ic_tab_streaks);
            flame.setColorFilter(Color.parseColor(AMBER));
            LinearLayout.LayoutParams flameParams = new LinearLayout.LayoutParams(dp(42), dp(42));
            flameParams.setMarginEnd(dp(10));
            highlight.addView(flame, flameParams);
            TextView current = text(Integer.toString(streak.current), 38, true);
            current.setTextColor(Color.parseColor(AMBER));
            highlight.addView(current);
            TextView days = text("day" + (streak.current == 1 ? "" : "s"), 16, true);
            days.setTextColor(Color.parseColor(MUTED));
            days.setPadding(dp(8), dp(12), dp(4), dp(8));
            highlight.addView(days);
            body.addView(highlight);
            addCardHintTo(body, "Longest: " + streak.longest + " days"
                    + " · Last missed: "
                    + (streak.lastMissed == null ? "None recorded" : streak.lastMissed));
        }
        if (count == 0) {
            addHint("No streaks yet.");
            addSecondaryButton(content, "Choose core habits", () -> selectTab("Habits"));
        }
    }

    private void renderTopics() {
        topicStudyTimeViews.clear();
        if (!editingTopicTimeId.isEmpty()) {
            renderTopicTimeEditor();
            return;
        }
        pageHeader("Learning path", "");
        addSecondaryButton(content, topicManagementMode ? "Done editing topics"
                : "Edit topics and steps", () -> {
            topicManagementMode = !topicManagementMode;
            expandedTopics.clear();
            render();
        });
        if (!store.getTopics().isEmpty()) {
            addSecondaryButton(content, "Edit topic time", () -> {
                editingTopicTimeId = store.getTopics().get(0).id;
                resetScrollOnRender = true;
                render();
            });
        }
        if (topicManagementMode) {
            addPrimaryButton(content, "Add topic", () -> editTopic(null));
        }
        TrackerMetrics.CurriculumProgress progress = TrackerMetrics.curriculum(store);
        LinearLayout summary = addCardBody(content, Color.parseColor(AMBER));
        summary.setTag("curriculum-progress-summary");
        summary.addView(text("Progress", 15, true));
        summary.addView(text(progress.completedItems + " of " + progress.totalItems
                + " steps done · " + String.format(Locale.getDefault(),
                "%.0f%%", progress.percentage()), 13, false));
        summary.addView(text("Complete each topic's steps to unlock the next topic.",
                12, false));
        LinearProgressIndicator overallProgress = new LinearProgressIndicator(this);
        overallProgress.setMax(100);
        overallProgress.setProgress((int) progress.percentage());
        overallProgress.setIndicatorColor(progressTint((int) progress.percentage()));
        overallProgress.setTrackColor(getColor(R.color.outline));
        overallProgress.setTrackCornerRadius(dp(4));
        summary.addView(overallProgress, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(8)));
        TrackerStore.Topic nextTopic = TrackerMetrics.currentActiveTopic(store);
        if (nextTopic != null) {
            TrackerStore.TopicItem nextStep = null;
            for (TrackerStore.TopicItem item : nextTopic.items) {
                if (!item.done) {
                    nextStep = item;
                    break;
                }
            }
            if (nextStep != null) {
                TrackerStore.TopicItem step = nextStep;
                MaterialButton continueLearning = primaryButton();
                continueLearning.setText("Continue: " + nextTopic.name);
                continueLearning.setContentDescription(
                        "Continue " + nextTopic.name + ". Next step: " + step.text);
                continueLearning.setOnClickListener(view -> {
                    topicSearch = "";
                    expandedTopics.add(nextTopic.id);
                    render();
                    content.post(() -> {
                        for (int i = 0; i < content.getChildCount(); i++) {
                            View child = content.getChildAt(i);
                            if (("topic:" + nextTopic.id).equals(child.getTag())) {
                                scroll.smoothScrollTo(0, child.getTop());
                                break;
                            }
                        }
                    });
                });
                content.addView(continueLearning, cardParams());
            }
        }
        EditText search = input("Search topics", InputType.TYPE_CLASS_TEXT);
        search.setText(topicSearch);
        search.setSelection(search.getText().length());
        content.addView(search, cardParams());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                topicSearch = s.toString();
            }
            @Override public void afterTextChanged(Editable s) {
                render();
            }
        });
        String normalizedSearch = topicSearch.trim().toLowerCase(Locale.ROOT);
        renderJobApplications();
        for (TrackerStore.Topic topic : store.getTopics()) {
            if (!normalizedSearch.isEmpty()
                    && !(topic.name + " " + topic.guidance).toLowerCase(Locale.ROOT)
                    .contains(normalizedSearch)) continue;
            addTopicCard(topic);
        }
        handler.removeCallbacks(topicStudyTimeTick);
        if (hasRunningMultiClock() || timerRunning) handler.post(topicStudyTimeTick);
        renderAchievements();
    }

    private void addTopicCard(TrackerStore.Topic topic) {
        int topicIndex = store.getTopics().indexOf(topic);
        int accent = getColor(TOPIC_ACCENTS[Math.max(0, topicIndex) % TOPIC_ACCENTS.length]);
        boolean unlocked = TrackerMetrics.isTopicUnlocked(store, topic);
        LinearLayout card = addCardBody(content, accent);
        card.setTag("topic:" + topic.id);

        LinearLayout heading = row();
        TextView name = text(topic.name, 16, true);
        name.setTextColor(Color.parseColor(unlocked ? GREEN : MUTED));
        heading.addView(name, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (topicManagementMode) {
            MaterialButton edit = miniButton("Edit");
            edit.setTextColor(Color.parseColor(AMBER));
            edit.setContentDescription("Edit " + topic.name);
            edit.setOnClickListener(view -> editTopic(topic));
            heading.addView(edit, new LinearLayout.LayoutParams(dp(58), dp(44)));
        } else if (!unlocked) {
            ImageView lock = new ImageView(this);
            lock.setImageResource(R.drawable.ic_action_lock);
            lock.setColorFilter(Color.parseColor(MUTED));
            lock.setContentDescription("Locked");
            heading.addView(lock, new LinearLayout.LayoutParams(dp(22), dp(22)));
        }
        card.addView(heading);
        if (unlocked || topicManagementMode) {
            name.setOnClickListener(view -> toggleTopic(topic));
            setPressableText(name, "Show or hide " + topic.name + " checklist");
        } else {
            String prerequisite = TrackerMetrics.prerequisiteTopicName(topic);
            View.OnClickListener lockedClick = view -> Snackbar.make(card,
                    "Complete " + prerequisite + " first to unlock this",
                    Snackbar.LENGTH_LONG).show();
            card.setOnClickListener(lockedClick);
            card.setFocusable(true);
            card.setContentDescription(topic.name + " locked. Complete "
                    + prerequisite + " first to unlock this.");
        }

        if (!topic.guidance.isEmpty()) {
            TextView guidance = text(topic.guidance, 13, false);
            guidance.setTextColor(Color.parseColor(MUTED));
            card.addView(guidance);
        }
        TextView topicTime = text("Time: " + formatTopicStudyTime(
                topicStudySeconds(topic.id)), 12, false);
        topicStudyTimeViews.put(topic.id, topicTime);
        card.addView(topicTime);

        int completed = 0;
        for (TrackerStore.TopicItem item : topic.items) if (item.done) completed++;
        int percentage = topic.items.isEmpty() ? 0 : completed * 100 / topic.items.size();
        TextView progressText = text(topic.items.isEmpty() ? "Add your first step"
                : completed + " of " + topic.items.size() + " steps · " + percentage + "%",
                12, true);
        LinearProgressIndicator progressBar = new LinearProgressIndicator(this);
        progressBar.setMax(100);
        progressBar.setProgress(percentage);
        progressBar.setIndicatorColor(progressTint(percentage));
        progressBar.setTrackColor(getColor(R.color.outline));
        progressBar.setTrackCornerRadius(dp(4));
        if (unlocked || topicManagementMode) {
            card.addView(progressText);
            card.addView(progressBar, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(10)));
        }

        if ((unlocked || topicManagementMode) && expandedTopics.contains(topic.id)) {
            TrackerStore.TopicItem nextStep = null;
            for (TrackerStore.TopicItem item : topic.items) {
                if (nextStep == null && !item.done) nextStep = item;
                LinearLayout itemRow = row();
                CheckBox check = new CheckBox(this);
                styleCheckBox(check);
                check.setChecked(item.done);
                check.setContentDescription(item.text);
                check.setOnCheckedChangeListener((button, checked) ->
                        runStoreAction(() -> {
                            button.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                            store.setTopicItemDone(topic.id, item.id, checked);
                            item.done = checked;
                            int completedItems = 0;
                            for (TrackerStore.TopicItem topicItem : topic.items) {
                                if (topicItem.done) completedItems++;
                            }
                            int topicProgress = topic.items.isEmpty() ? 0
                                    : completedItems * 100 / topic.items.size();
                            progressText.setText(topic.items.isEmpty() ? "Add your first step"
                                    : completedItems + " of " + topic.items.size()
                                        + " steps · " + topicProgress + "%");
                            progressBar.setProgress(topicProgress);
                            updateCurriculumProgressSummary();
                            render();
                        }));
                itemRow.addView(check);
                TextView itemText = text(item.text, 13, false);
                itemRow.addView(itemText, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                if (item.milestone) {
                    itemText.append("  ★");
                    itemText.setContentDescription(item.text + ", milestone");
                }
                if (topicManagementMode) {
                    itemText.setOnClickListener(view -> editTopicItem(topic, item));
                    setPressableText(itemText, "Edit step: " + item.text);
                    itemText.setOnLongClickListener(view -> {
                        editTopicItem(topic, item);
                        return true;
                    });
                }
                card.addView(itemRow);
            }
            if (topicManagementMode) {
                addSecondaryButton(card, "Add step", () -> editTopicItem(topic, null));
            }
            if (false && nextStep != null) {
                TrackerStore.TopicItem focusStep = nextStep;
                MaterialButton focusNext = outlinedButton();
                stylePageOutlinedButton(focusNext);
                focusNext.setText("Focus next step");
                focusNext.setEnabled(!timerRunning);
                focusNext.setContentDescription("Start a focus session for "
                        + focusStep.text);
                focusNext.setOnClickListener(view -> {
                    if (timerRunning) return;
                    timerTopicIdValue = topic.id;
                    timerTopicValue = topic.name;
                    timerCurriculumStep = focusStep.text;
                    timerIntentionValue = focusStep.text;
                    getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE).edit()
                            .putString(TimerAlarmScheduler.KEY_TOPIC_ID, topic.id)
                            .putString(TimerAlarmScheduler.KEY_TOPIC, topic.name)
                            .putString(TimerAlarmScheduler.KEY_CURRICULUM_STEP, focusStep.text)
                            .putString(TimerAlarmScheduler.KEY_INTENTION, focusStep.text)
                            .apply();
                    openClockSection("Timer");
                });
                card.addView(focusNext, cardParams());
            }
        }
    }

    private long topicStudySeconds(String topicId) {
        long seconds = TrackerMetrics.topicStudySeconds(store, topicId)
                + MultiTimerStore.topicStudySeconds(this, topicId);
        SharedPreferences prefs = getSharedPreferences(TimerAlarmScheduler.PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(TimerAlarmScheduler.KEY_RUNNING, false)
                || prefs.getBoolean(TimerAlarmScheduler.KEY_CYCLE_BREAK, false)
                || !topicId.equals(prefs.getString(TimerAlarmScheduler.KEY_TOPIC_ID, ""))) {
            return seconds;
        }
        long now = System.currentTimeMillis();
        long elapsedMillis;
        if (prefs.getBoolean(TimerAlarmScheduler.KEY_STOPWATCH, false)) {
            elapsedMillis = StopwatchTime.elapsedMillis(
                    prefs.getLong(TimerAlarmScheduler.KEY_ELAPSED_MILLIS,
                            prefs.getInt(TimerAlarmScheduler.KEY_ELAPSED_SECONDS, 0) * 1000L),
                    prefs.getLong(TimerAlarmScheduler.KEY_START_MILLIS, now),
                    prefs.getLong(TimerAlarmScheduler.KEY_START_ELAPSED_MILLIS, 0L),
                    now, SystemClock.elapsedRealtime(),
                    !prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false));
        } else {
            int duration = prefs.getInt(TimerAlarmScheduler.KEY_DURATION_SECONDS, 0);
            long remaining = prefs.getBoolean(TimerAlarmScheduler.KEY_PAUSED, false)
                    ? prefs.getLong(TimerAlarmScheduler.KEY_PAUSED_REMAINING_MILLIS, 0L)
                    : Math.max(0L, prefs.getLong(
                            TimerAlarmScheduler.KEY_END_MILLIS, now) - now);
            elapsedMillis = Math.max(0L, duration * 1000L - remaining);
        }
        return seconds + elapsedMillis / 1000L;
    }

    private void renderTopicTimeEditor() {
        TrackerStore.Topic topic = null;
        for (TrackerStore.Topic candidate : store.getTopics()) {
            if (editingTopicTimeId.equals(candidate.id)) {
                topic = candidate;
                break;
            }
        }
        if (topic == null) {
            editingTopicTimeId = "";
            renderTopics();
            return;
        }
        TrackerStore.Topic selectedTopic = topic;
        pageHeader("Edit topic time", "");
        addSecondaryButton(content, "Back", () -> {
            editingTopicTimeId = "";
            resetScrollOnRender = true;
            render();
        });
        addFieldLabel(content, "TOPIC");
        MaterialAutoCompleteTextView topicPicker = topicDropdown(
                "Choose a topic", selectedTopic.id, selectedTopic.name);
        topicPicker.setOnItemClickListener((parent, view, position, itemId) -> {
            String topicName = (String) parent.getItemAtPosition(position);
            for (TrackerStore.Topic candidate : store.getTopics()) {
                if (!candidate.name.equals(topicName)) continue;
                editingTopicTimeId = candidate.id;
                render();
                return;
            }
        });
        content.addView(topicPicker, cardParams());
        LinearLayout timeCard = addCardBody(content, Color.parseColor(GREEN));
        timeCard.addView(text("Total", 14, true));
        long currentSeconds = topicStudySeconds(selectedTopic.id);
        TextView currentTime = text(formatTopicStudyTime(currentSeconds), 16, true);
        currentTime.setTextColor(Color.parseColor(PAGE_TEXT));
        timeCard.addView(currentTime);
        LinearLayout form = addCardBody(content, Color.parseColor(GREEN));
        LinearLayout duration = row();
        EditText hours = input("0", InputType.TYPE_CLASS_NUMBER);
        EditText minutes = input("0", InputType.TYPE_CLASS_NUMBER);
        hours.setText("0");
        minutes.setText("0");
        hours.setSelectAllOnFocus(true);
        minutes.setSelectAllOnFocus(true);
        hours.setContentDescription("Additional hours");
        minutes.setContentDescription("Additional minutes");
        LinearLayout hourColumn = vertical();
        addFieldLabel(hourColumn, "HOURS");
        hourColumn.addView(hours);
        duration.addView(hourColumn, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout minuteColumn = vertical();
        addFieldLabel(minuteColumn, "MINUTES");
        minuteColumn.addView(minutes);
        LinearLayout.LayoutParams minuteParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        minuteParams.setMarginStart(dp(10));
        duration.addView(minuteColumn, minuteParams);
        form.addView(duration);
        addPrimaryButton(form, "Add to logged time", () -> {
            long hourCount;
            long minuteCount;
            try {
                hourCount = Long.parseLong(hours.getText().toString().trim());
                minuteCount = Long.parseLong(minutes.getText().toString().trim());
            } catch (NumberFormatException exception) {
                hours.setError("Enter whole numbers");
                return;
            }
            if (hourCount < 0 || hourCount > 100_000) {
                hours.setError("Enter 0 to 100000 hours");
                return;
            }
            if (minuteCount < 0 || minuteCount > 59) {
                minutes.setError("Enter 0 to 59 minutes");
                return;
            }
            long seconds = hourCount * 3600L + minuteCount * 60L;
            if (seconds == 0L) {
                hours.setError("Enter some time");
                return;
            }
            MultiTimerStore.creditTopicTime(this, selectedTopic.id, seconds);
            Toast.makeText(this, "Time added to " + selectedTopic.name,
                    Toast.LENGTH_SHORT).show();
            editingTopicTimeId = "";
            render();
        });
    }

    private String formatTopicStudyTime(long seconds) {
        long safeSeconds = Math.max(0L, seconds);
        long hours = safeSeconds / 3600L;
        long minutes = (safeSeconds % 3600L) / 60L;
        long remainder = safeSeconds % 60L;
        double days = safeSeconds / 86400.0;
        return String.format(Locale.getDefault(), "%d h %02d min %02d sec · %.2f days",
                hours, minutes, remainder, days);
    }

    private void toggleTopic(TrackerStore.Topic topic) {
        if (!expandedTopics.add(topic.id)) expandedTopics.remove(topic.id);
        render();
    }

    private void renderJobApplications() {
        sectionTitle("Job application tracker");
        List<TrackerStore.JobApplication> applications =
                new ArrayList<>(store.getJobApplications());
        applications.sort((left, right) -> right.date.compareTo(left.date));
        int thisMonth = 0;
        int awaiting = 0;
        String monthPrefix = YearMonth.now().toString();
        for (TrackerStore.JobApplication application : applications) {
            if (application.date.startsWith(monthPrefix)) thisMonth++;
            if ("Applied".equals(application.status) || "Interview".equals(application.status)
                    || "No response".equals(application.status)) awaiting++;
        }
        LinearLayout summary = addCardBody(content, Color.parseColor(GREEN));
        summary.addView(text(thisMonth + " applications this month · "
                + awaiting + " awaiting response", 13, true));
        if (applications.isEmpty()) {
            addHint("No applications.");
            addSecondaryButton(content, "Add your first application",
                    () -> editJobApplication(null));
            return;
        }
        addSecondaryButton(content, "Add application", () -> editJobApplication(null));
        for (TrackerStore.JobApplication application : applications) {
            LinearLayout card = addCardBody(content, Color.parseColor(GREEN));
            LinearLayout heading = row();
            TextView title = text(application.company + " · " + application.role, 14, true);
            heading.addView(title, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            MaterialButton edit = miniButton("Edit");
            edit.setContentDescription("Edit application to " + application.company);
            edit.setOnClickListener(view -> editJobApplication(application));
            heading.addView(edit);
            card.addView(heading);
            card.addView(text(application.date + " · " + application.status, 12, false));
            if (!application.notes.isEmpty()) card.addView(text(application.notes, 12, false));
        }
    }

    private void editJobApplication(TrackerStore.JobApplication application) {
        LinearLayout form = vertical();
        EditText company = input("Company name", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText role = input("Role title", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText date = input("Date applied (YYYY-MM-DD)", InputType.TYPE_CLASS_DATETIME
                | InputType.TYPE_DATETIME_VARIATION_DATE);
        MaterialButton chooseDate = outlinedButton();
        chooseDate.setText("Choose date");
        chooseDate.setOnClickListener(view -> {
            LocalDate initial;
            try {
                initial = LocalDate.parse(date.getText().toString());
            } catch (RuntimeException exception) {
                initial = LocalDate.now();
            }
            new DatePickerDialog(this, (picker, year, month, dayOfMonth) ->
                    date.setText(LocalDate.of(year, month + 1, dayOfMonth).toString()),
                    initial.getYear(), initial.getMonthValue() - 1,
                    initial.getDayOfMonth()).show();
        });
        String[] statuses = {"Applied", "Interview", "Rejected", "Offer", "No response"};
        MaterialAutoCompleteTextView status = new MaterialAutoCompleteTextView(this);
        status.setHint("Status");
        status.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, statuses));
        EditText notes = input("Notes (optional)", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        notes.setMinLines(2);
        notes.setMaxLines(5);
        form.addView(company);
        form.addView(role);
        form.addView(date);
        form.addView(chooseDate);
        form.addView(status);
        form.addView(notes);
        if (application != null) {
            company.setText(application.company);
            role.setText(application.role);
            date.setText(application.date);
            status.setText(application.status, false);
            notes.setText(application.notes);
        } else {
            date.setText(LocalDate.now().toString());
            status.setText("Applied", false);
        }
        styleDialogContent(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(application == null ? "Add application" : "Edit application")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(application == null ? "Add" : "Save", null)
                .create();
        if (application != null) {
            dialog.setButton(AlertDialog.BUTTON_NEUTRAL, "Delete", (ignored, which) -> {});
        }
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view ->
                    runStoreAction(() -> {
                    if (application == null) {
                        store.addJobApplication(company.getText().toString(),
                                role.getText().toString(), date.getText().toString(),
                                status.getText().toString(), notes.getText().toString());
                    } else {
                        store.updateJobApplication(application.id, company.getText().toString(),
                                role.getText().toString(), date.getText().toString(),
                                status.getText().toString(), notes.getText().toString());
                    }
                    render();
                    dialog.dismiss();
                }));
            if (application != null) dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                    .setOnClickListener(view -> new AlertDialog.Builder(this)
                            .setTitle("Delete application?")
                            .setMessage(application.company + " · " + application.role)
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (confirm, choice) ->
                                    runStoreAction(() -> {
                                        store.deleteJobApplication(application.id);
                                        dialog.dismiss();
                                        render();
                                    })).show());
        });
        dialog.show();
    }

    private void renderAchievements() {
        sectionTitle("Achievements");
        List<TrackerStore.Achievement> achievements =
                new ArrayList<>(store.getAchievements());
        achievements.sort((left, right) -> Long.compare(
                achievementTimestamp(right), achievementTimestamp(left)));
        if (achievements.isEmpty()) {
            addHint("No achievements yet.");
            addSecondaryButton(content, "Open learning path", () -> selectTab("Learn"));
            return;
        }
        for (TrackerStore.Achievement achievement : achievements) {
            LinearLayout card = addCardBody(content, Color.parseColor(GREEN));
            LinearLayout heading = row();
            ImageView icon = new ImageView(this);
            icon.setImageResource(R.drawable.ic_tab_streaks);
            icon.setColorFilter(Color.parseColor(GREEN));
            icon.setContentDescription("Achievement");
            heading.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView detail = text(achievement.text, 14, true);
            heading.addView(detail, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            card.addView(heading);
            card.addView(text(formatAchievementTime(achievement), 12, false));
            CheckBox posted = new CheckBox(this);
            posted.setText("Posted to LinkedIn");
            styleCheckBox(posted);
            posted.setChecked(achievement.postedToLinkedIn);
            posted.setOnCheckedChangeListener((button, checked) ->
                    runStoreAction(() -> store.setAchievementPosted(achievement.id, checked)));
            card.addView(posted);
        }
    }

    private long achievementTimestamp(TrackerStore.Achievement achievement) {
        return achievement.completedAtMillis > 0L
                ? achievement.completedAtMillis
                : LocalDate.parse(achievement.date).atStartOfDay(ZoneId.systemDefault())
                        .toInstant().toEpochMilli();
    }

    private String formatAchievementTime(TrackerStore.Achievement achievement) {
        if (achievement.completedAtMillis <= 0L) return achievement.date;
        return DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.getDefault())
                .format(Instant.ofEpochMilli(achievement.completedAtMillis)
                        .atZone(ZoneId.systemDefault()));
    }

    private void updateCurriculumProgressSummary() {
        int completedItems = 0;
        int totalItems = 0;
        for (TrackerStore.Topic topic : store.getTopics()) {
            for (TrackerStore.TopicItem item : topic.items) {
                totalItems++;
                if (item.done) completedItems++;
            }
        }
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (!"curriculum-progress-summary".equals(child.getTag())
                    || !(child instanceof LinearLayout)) continue;
            LinearLayout body = (LinearLayout) child;
            if (body.getChildCount() < 3
                    || !(body.getChildAt(0) instanceof TextView)
                    || !"Your progress".contentEquals(
                        ((TextView) body.getChildAt(0)).getText())) continue;
            TextView progressText = (TextView) body.getChildAt(1);
            progressText.setText(completedItems + " of " + totalItems
                    + " steps done · " + String.format(Locale.getDefault(), "%.0f%%",
                    totalItems == 0 ? 0f : completedItems * 100f / totalItems));
            if (body.getChildAt(2) instanceof LinearProgressIndicator) {
                LinearProgressIndicator progressBar =
                        (LinearProgressIndicator) body.getChildAt(2);
                progressBar.setProgress(totalItems == 0 ? 0 : completedItems * 100 / totalItems);
            }
            return;
        }
    }

    private void editTopic(TrackerStore.Topic topic) {
        LinearLayout form = vertical();
        form.setPadding(dp(8), 0, dp(8), dp(4));
        form.addView(text(topic == null
                ? "Add a subject and a short note to guide your study."
                : "Update the subject name or the reminder you see while studying.",
                13, false));

        addFieldLabel(form, "TOPIC NAME");
        EditText name = input("e.g. Networking", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setSingleLine(true);
        form.addView(name);

        addFieldLabel(form, "HOW TO HANDLE IT");
        TextView guidanceHint = text(
                "A short, practical reminder works best.", 11, false);
        guidanceHint.setTextColor(Color.parseColor(MUTED));
        form.addView(guidanceHint);
        EditText guidance = input("What should you focus on?", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        guidance.setMinLines(4);
        guidance.setMaxLines(6);
        guidance.setGravity(Gravity.TOP | Gravity.START);
        if (topic != null) {
            name.setText(topic.name);
            guidance.setText(topic.guidance);
        }
        form.addView(guidance);

        MaterialButton manageSteps = null;
        if (topic != null) {
            int itemCount = topic.items.size();
            TextView checklistTitle = text("CHECKLIST", 12, true);
            checklistTitle.setTextColor(Color.parseColor(GREEN));
            checklistTitle.setPadding(dp(6), dp(12), dp(6), 0);
            form.addView(checklistTitle);
            TextView checklistDescription = text(itemCount == 1
                    ? "1 step · checked-off progress is kept when you edit this topic."
                    : itemCount + " steps · checked-off progress is kept when you edit this topic.",
                    11, false);
            checklistDescription.setTextColor(Color.parseColor(MUTED));
            checklistDescription.setPadding(dp(6), dp(2), dp(6), dp(4));
            form.addView(checklistDescription);
            manageSteps = outlinedButton();
            manageSteps.setText("Manage steps");
            stylePageOutlinedButton(manageSteps);
            LinearLayout.LayoutParams manageParams = cardParams();
            manageParams.setMargins(0, dp(4), 0, dp(8));
            form.addView(manageSteps, manageParams);
        }

        styleDialogContent(form);
        name.setTextColor(getColor(R.color.text_primary));
        guidance.setTextColor(getColor(R.color.text_primary));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(topic == null ? "Add topic" : "Edit topic")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(topic == null ? "Add topic" : "Save changes", null)
                .create();
        if (topic != null) dialog.setButton(AlertDialog.BUTTON_NEUTRAL, "Remove", (d, which) -> {});
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                String topicName = name.getText().toString().trim();
                if (topicName.isEmpty()) {
                    name.setError("Enter a topic name");
                    return;
                }
                runStoreAction(() -> {
                    if (topic == null) {
                        store.addTopic(topicName, guidance.getText().toString());
                    } else {
                        store.updateTopic(topic.id, topicName, guidance.getText().toString());
                    }
                    render();
                    dialog.dismiss();
                });
            });
            if (topic != null) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(getColor(R.color.danger));
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                        .setOnClickListener(view -> confirmDeleteTopic(topic, dialog));
            }
        });
        if (manageSteps != null) {
            manageSteps.setOnClickListener(view -> {
                expandedTopics.add(topic.id);
                dialog.dismiss();
                render();
                scroll.post(() -> {
                    for (int i = 0; i < content.getChildCount(); i++) {
                        View child = content.getChildAt(i);
                        if (("topic:" + topic.id).equals(child.getTag())) {
                            scroll.smoothScrollTo(0, child.getTop());
                            break;
                        }
                    }
                });
            });
        }
        dialog.show();
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            android.graphics.drawable.GradientDrawable background =
                    new android.graphics.drawable.GradientDrawable();
            background.setColor(getColor(R.color.surface));
            background.setCornerRadius(dp(14));
            background.setStroke(dp(1), getColor(R.color.outline));
            window.setBackgroundDrawable(background);
        }
        for (int which : new int[]{AlertDialog.BUTTON_NEUTRAL,
                AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_POSITIVE}) {
            android.widget.Button button = dialog.getButton(which);
            if (button != null) {
                button.setAllCaps(false);
                button.setLetterSpacing(0);
                button.setTextSize(13);
                button.setMinHeight(dp(44));
                button.setPadding(dp(12), 0, dp(12), 0);
            }
        }
        if (topic != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(getColor(R.color.danger));
        }
    }

    private void confirmDeleteTopic(TrackerStore.Topic topic) {
        confirmDeleteTopic(topic, null);
    }

    private void confirmDeleteTopic(TrackerStore.Topic topic, AlertDialog editDialog) {
        new AlertDialog.Builder(this)
                .setTitle("Remove topic?")
                .setMessage("This also removes its curriculum checklist.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> runStoreAction(() -> {
                    store.deleteTopic(topic.id);
                    expandedTopics.remove(topic.id);
                    if (editDialog != null) editDialog.dismiss();
                    render();
                })).show();
    }

    private void editTopicItem(TrackerStore.Topic topic, TrackerStore.TopicItem item) {
        LinearLayout form = vertical();
        EditText text = input("Sub-item text", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        if (item != null) text.setText(item.text);
        form.addView(text);
        CheckBox milestone = new CheckBox(this);
        milestone.setText("Achievement milestone (certificate or CTF)");
        styleCheckBox(milestone);
        milestone.setChecked(item != null && item.milestone);
        form.addView(milestone);
        styleDialogContent(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(item == null ? "Add sub-item" : "Edit sub-item")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(item == null ? "Add" : "Save", null)
                .create();
        if (item != null) dialog.setButton(AlertDialog.BUTTON_NEUTRAL, "Remove", (d, which) -> {});
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                String value = text.getText().toString().trim();
                if (value.isEmpty()) {
                    text.setError("Enter sub-item text");
                    return;
                }
                runStoreAction(() -> {
                    if (item == null) {
                        store.addTopicItem(topic.id, value, milestone.isChecked());
                    } else {
                        store.updateTopicItem(topic.id, item.id, value);
                        store.setTopicItemMilestone(topic.id, item.id, milestone.isChecked());
                    }
                    expandedTopics.add(topic.id);
                    render();
                    dialog.dismiss();
                });
            });
            if (item != null) dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                    .setOnClickListener(view -> confirmDeleteTopicItem(topic, item, dialog));
        });
        dialog.show();
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            android.graphics.drawable.GradientDrawable background =
                    new android.graphics.drawable.GradientDrawable();
            background.setColor(getColor(R.color.surface));
            background.setCornerRadius(dp(14));
            background.setStroke(dp(1), getColor(R.color.outline));
            window.setBackgroundDrawable(background);
        }
        for (int which : new int[]{AlertDialog.BUTTON_NEUTRAL,
                AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_POSITIVE}) {
            android.widget.Button button = dialog.getButton(which);
            if (button != null) {
                button.setAllCaps(false);
                button.setLetterSpacing(0);
                button.setTextSize(13);
                button.setMinHeight(dp(44));
                button.setPadding(dp(12), 0, dp(12), 0);
            }
        }
        if (item != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                    .setTextColor(getColor(R.color.danger));
        }
    }

    private void confirmDeleteTopicItem(TrackerStore.Topic topic, TrackerStore.TopicItem item) {
        confirmDeleteTopicItem(topic, item, null);
    }

    private void confirmDeleteTopicItem(
            TrackerStore.Topic topic, TrackerStore.TopicItem item, AlertDialog editDialog) {
        new AlertDialog.Builder(this)
                .setTitle("Remove sub-item?")
                .setMessage(item.text)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> runStoreAction(() -> {
                    store.deleteTopicItem(topic.id, item.id);
                    if (editDialog != null) editDialog.dismiss();
                    render();
                })).show();
    }

    private void renderReviews() {
        LinearLayout period = row();
        MaterialButton previous = outlinedButton();
        previous.setIcon(getDrawable(R.drawable.ic_action_chevron_left));
        previous.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        previous.setContentDescription("Previous week");
        period.addView(previous, new LinearLayout.LayoutParams(dp(48), dp(48)));
        previous.setOnClickListener(view -> {
            reviewWeekStart = reviewWeekStart.minusWeeks(1);
            render();
        });
        TextView periodLabel = text(reviewWeekLabel(), 14, true);
        periodLabel.setGravity(Gravity.CENTER);
        period.addView(periodLabel, new LinearLayout.LayoutParams(0, dp(48), 1));
        MaterialButton next = outlinedButton();
        next.setIcon(getDrawable(R.drawable.ic_action_chevron_right));
        next.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        next.setContentDescription("Next week");
        next.setEnabled(reviewWeekStart.isBefore(LocalDate.now().with(DayOfWeek.MONDAY)));
        period.addView(next, new LinearLayout.LayoutParams(dp(48), dp(48)));
        next.setOnClickListener(view -> {
            if (reviewWeekStart.isBefore(LocalDate.now().with(DayOfWeek.MONDAY))) {
                reviewWeekStart = reviewWeekStart.plusWeeks(1);
                render();
            }
        });
        LinearLayout periodCard = addCardBody(content, Color.parseColor(GREEN));
        periodCard.addView(period);

        TrackerMetrics.Week metrics = TrackerMetrics.week(store, reviewWeekStart);
        LinearLayout metricCard = addCardBody(content, Color.parseColor(GREEN));
        metricCard.addView(text("Your week", 16, true));
        LinearLayout metricRowOne = row();
        addMetricTile(metricRowOne, "Complete days", store.getHabits().isEmpty()
                ? "—" : metrics.allHabitsDays + "/" + metrics.daysConsidered, GREEN);
        addMetricTile(metricRowOne, "Target success",
                reviewTargetRate(reviewWeekStart), GREEN);
        metricCard.addView(metricRowOne);
        LinearLayout metricRowTwo = row();
        addMetricTile(metricRowTwo, "Study time", metrics.sessionSeconds == 0
                ? "—" : formatDuration(metrics.sessionSeconds), AMBER);
        addMetricTile(metricRowTwo, "Longest streak", metrics.longestStreak == 0
                ? "—" : metrics.longestStreak + " days", AMBER);
        metricCard.addView(metricRowTwo);
        addHintTo(metricCard, "Complete days means every habit scheduled that day was checked off. "
                + "Target success is the share of recorded daily targets hit.");

        sectionTitle("Weekly activity");
        int[] studySecondsByDay = new int[7];
        int[] completedHabitsByDay = new int[7];
        int[] scheduledHabitsByDay = new int[7];
        List<TrackerStore.Habit> reviewHabits = store.getHabits();
        int daysConsidered = metrics.daysConsidered;
        for (int i = 0; i < 7; i++) {
            LocalDate day = reviewWeekStart.plusDays(i);
            if (day.isAfter(LocalDate.now())) continue;
            studySecondsByDay[i] = (int) TrackerMetrics.studySecondsOnDay(store, day);
            for (TrackerStore.Habit habit : reviewHabits) {
                if (store.isHabitScheduledOn(habit, day)) {
                    scheduledHabitsByDay[i]++;
                    if (TrackerMetrics.isDone(store.getChecks(), habit.id, day)) {
                        completedHabitsByDay[i]++;
                    }
                }
            }
        }
        LinearLayout chartCard = addCardBody(content, Color.parseColor(GREEN));
        LinearLayout legend = row();
        addChartLegend(legend, GREEN, "Study time");
        if (!reviewHabits.isEmpty()) addChartLegend(legend, AMBER, "Habits (%)");
        chartCard.addView(legend);
        WeeklyActivityChart chart = new WeeklyActivityChart(
                studySecondsByDay, completedHabitsByDay,
                scheduledHabitsByDay, daysConsidered);
        chart.setContentDescription(
                "Weekly activity chart. Tap a day to open its habit check-in.");
        chart.setFocusable(true);
        chart.setOnClickListener(view -> {
            int selectedDay = chart.selectedDayIndex;
            chart.selectedDayIndex = -1;
            if (selectedDay >= 0) openReviewDay(selectedDay);
        });
        chart.setOnTouchListener((view, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_UP) {
                float density = getResources().getDisplayMetrics().density;
                boolean hasScheduledHabits = false;
                for (int count : scheduledHabitsByDay) {
                    hasScheduledHabits |= count > 0;
                }
                float left = 34 * density;
                float right = chart.getWidth() - (hasScheduledHabits ? 34 : 12) * density;
                float width = right - left;
                if (width <= 0 || event.getX() < left || event.getX() >= right) return true;
                int dayIndex = (int) ((event.getX() - left) / (width / 7f));
                if (dayIndex >= 0 && dayIndex < daysConsidered) {
                    chart.selectedDayIndex = dayIndex;
                    chart.performClick();
                }
                return true;
            }
            return event.getAction() == android.view.MotionEvent.ACTION_DOWN
                    || event.getAction() == android.view.MotionEvent.ACTION_MOVE;
        });
        chartCard.addView(chart, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(190)));
        LinearLayout dailyHabitCounts = row();
        for (int i = 0; i < 7; i++) {
            boolean hasScheduledHabits = i < daysConsidered && scheduledHabitsByDay[i] > 0;
            TextView count = text(hasScheduledHabits
                    ? completedHabitsByDay[i] + "/" + scheduledHabitsByDay[i] : "—", 10, true);
            count.setTextColor(Color.parseColor(PAGE_MUTED));
            count.setGravity(Gravity.CENTER);
            String dayName = reviewWeekStart.plusDays(i).getDayOfWeek().getDisplayName(
                    java.time.format.TextStyle.FULL, Locale.getDefault());
            count.setContentDescription(hasScheduledHabits
                    ? dayName + ": " + completedHabitsByDay[i] + " of "
                            + scheduledHabitsByDay[i] + " scheduled habits completed"
                    : dayName + ": no scheduled habits");
            if (i < daysConsidered) {
                final int dayIndex = i;
                count.setFocusable(true);
                count.setOnClickListener(view -> openReviewDay(dayIndex));
            }
            dailyHabitCounts.addView(count, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        countParams.setMargins(dp(34), 0, dp(34), 0);
        dailyHabitCounts.setLayoutParams(countParams);
        chartCard.addView(dailyHabitCounts);

        sectionTitle("This week compared with last week");
        TrackerStore.Review weekReview = store.getReview(reviewWeekStart.toString());
        LinearLayout weeklyComparison = addCardBody(content, Color.parseColor(GREEN));
        String weeklyValue = weekReview.studyComparison;
        weeklyComparison.addView(text(weeklyValue.isEmpty()
                ? "How did this week compare with last week?"
                : "This week was " + studyComparisonLabel(weeklyValue)
                        .toLowerCase(Locale.ROOT) + " than last week.",
                14, true));
        MaterialButton weeklyComparisonButton = outlinedButton();
        stylePageOutlinedButton(weeklyComparisonButton);
        weeklyComparisonButton.setText(weeklyValue.isEmpty()
                ? "Choose comparison" : "Change comparison");
        weeklyComparisonButton.setEnabled(!reviewWeekStart.isAfter(LocalDate.now()));
        weeklyComparisonButton.setOnClickListener(view -> {
            String[] labels = {"More", "About the same", "Less", "No study"};
            String[] values = {
                    TrackerStore.STUDY_MORE, TrackerStore.STUDY_SAME,
                    TrackerStore.STUDY_LESS, TrackerStore.STUDY_NONE
            };
            new AlertDialog.Builder(this)
                    .setTitle("How did this week compare with last week?")
                    .setItems(labels, (dialog, index) -> runStoreAction(() -> {
                        store.setWeeklyStudyComparison(
                                reviewWeekStart.toString(), values[index]);
                        render();
                    }))
                    .show();
        });
        weeklyComparison.addView(weeklyComparisonButton);

        sectionTitle("Daily comparison history");
        LinearLayout comparisonToggle = row();
        TextView comparisonSummary = text(reviewComparisonSummary(reviewWeekStart, daysConsidered),
                13, true);
        comparisonToggle.addView(comparisonSummary,
                new LinearLayout.LayoutParams(0, dp(48), 1));
        MaterialButton comparisonButton = miniButton(reviewComparisonExpanded ? "Hide" : "Show");
        comparisonButton.setOnClickListener(view -> {
            reviewComparisonExpanded = !reviewComparisonExpanded;
            render();
        });
        comparisonToggle.addView(comparisonButton);
        content.addView(comparisonToggle, cardParams());
        if (reviewComparisonExpanded) {
            LinearLayout comparisonList = vertical();
            int previousComparisonCount = 0;
            for (int i = 0; i < daysConsidered; i++) {
                LocalDate day = reviewWeekStart.plusDays(i);
                if (store.getStudyComparisons().containsKey(day.toString())) {
                    previousComparisonCount++;
                }
                addStudyComparisonRow(comparisonList, day);
            }
            if (previousComparisonCount == 0) {
            }
            content.addView(comparisonList);
        }

        TrackerMetrics.CurriculumProgress curriculum = TrackerMetrics.curriculum(store);
        LinearLayout curriculumCard = addCardBody(content, Color.parseColor(AMBER));
        curriculumCard.addView(text("Learning so far", 15, true));
        curriculumCard.addView(text(curriculum.completedItems + "/"
                + curriculum.totalItems + " steps · "
                + String.format(Locale.getDefault(), "%.0f%%", curriculum.percentage()),
                14, true));
        LinearProgressIndicator curriculumBar = new LinearProgressIndicator(this);
        curriculumBar.setMax(100);
        curriculumBar.setProgress((int) curriculum.percentage());
        curriculumBar.setIndicatorColor(progressTint((int) curriculum.percentage()));
        curriculumBar.setTrackColor(getColor(R.color.outline));
        curriculumBar.setTrackCornerRadius(dp(4));
        curriculumCard.addView(curriculumBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(8)));

        TrackerStore.Review review = store.getReview(reviewWeekStart.toString());
        sectionTitle("A note to yourself");
        MaterialButton reflectionButton = outlinedButton();
        stylePageOutlinedButton(reflectionButton);
        reflectionButton.setText(reviewReflectionExpanded ? "Hide weekly note" : "Write or edit weekly note");
        reflectionButton.setOnClickListener(view -> {
            reviewReflectionExpanded = !reviewReflectionExpanded;
            render();
        });
        content.addView(reflectionButton, cardParams());
        if (!reviewReflectionExpanded) {
            if (!review.blocker.isEmpty() || !review.change.isEmpty() || !review.notes.isEmpty()) {
            }
        } else {
        LinearLayout reflectionForm = addCardBody(content, getColor(R.color.outline));
        EditText blocker = input("Biggest blocker this week",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        blocker.setText(review.blocker);
        addFieldLabel(reflectionForm, "Biggest blocker this week");
        EditText change = input("One change for next week",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        change.setText(review.change);
        addFieldLabel(reflectionForm, "One change for next week");
        EditText notes = input("Other notes",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        notes.setText(review.notes);
        addFieldLabel(reflectionForm, "Other notes");
        reflectionForm.addView(blocker);
        reflectionForm.addView(change);
        reflectionForm.addView(notes);
        addPrimaryButton(reflectionForm, "Save note", () -> runStoreAction(() -> {
            store.saveReview(reviewWeekStart.toString(), blocker.getText().toString(),
                    change.getText().toString(), notes.getText().toString());
            Toast.makeText(this, "Your note is saved", Toast.LENGTH_SHORT).show();
        }));
        }

        sectionTitle("Month at a glance");
        MaterialButton monthButton = outlinedButton();
        stylePageOutlinedButton(monthButton);
        monthButton.setText(reviewMonthExpanded ? "Hide month details" : "Show month details");
        monthButton.setOnClickListener(view -> {
            reviewMonthExpanded = !reviewMonthExpanded;
            render();
        });
        content.addView(monthButton, cardParams());
        if (reviewMonthExpanded) renderMonthly(reviewMonth);
    }

    private void openReviewDay(int dayIndex) {
        LocalDate day = reviewWeekStart.plusDays(dayIndex);
        if (day.isAfter(LocalDate.now())) return;
        habitDate = day;
        selectTab("Habits");
    }

    private String reviewComparisonSummary(LocalDate weekStart, int daysConsidered) {
        int[] counts = new int[4];
        int recorded = 0;
        for (int i = 0; i < daysConsidered; i++) {
            String value = store.getStudyComparisons().get(weekStart.plusDays(i).toString());
            if (value == null) continue;
            recorded++;
            if (TrackerStore.STUDY_MORE.equals(value)) counts[0]++;
            else if (TrackerStore.STUDY_SAME.equals(value)) counts[1]++;
            else if (TrackerStore.STUDY_LESS.equals(value)) counts[2]++;
            else if (TrackerStore.STUDY_NONE.equals(value)) counts[3]++;
        }
        if (recorded == 0) return "No earlier daily comparisons recorded";
        return counts[0] + " more · " + counts[1] + " same · "
                + counts[2] + " less · " + counts[3] + " no study";
    }

    private void addStudyComparisonRow(LinearLayout parent, LocalDate day) {
        String saved = store.getStudyComparisons().get(day.toString());
        if (saved == null) return;
        LinearLayout body = addCardBody(parent, Color.parseColor(GREEN));
        TextView dayLabel = text(day.format(DateTimeFormatter.ofPattern(
                "EEE, MMM d", Locale.getDefault())), 13, true);
        body.addView(dayLabel);
        body.addView(text(studyComparisonLabel(saved), 13, false));
        String reason = store.getStudyComparisonReasons().get(day.toString());
        if (reason != null && !reason.isEmpty()) {
            body.addView(text("Why: " + reason, 12, false));
        }
    }

    private String studyComparisonLabel(String value) {
        if (TrackerStore.STUDY_MORE.equals(value)) return "More study";
        if (TrackerStore.STUDY_SAME.equals(value)) return "About the same";
        if (TrackerStore.STUDY_LESS.equals(value)) return "Less study";
        if (TrackerStore.STUDY_NONE.equals(value)) return "No study";
        return "Not recorded";
    }

    private String reviewWeekLabel() {
        LocalDate currentMonday = LocalDate.now().with(DayOfWeek.MONDAY);
        if (reviewWeekStart.equals(currentMonday)) return "This week";
        return reviewWeekStart.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
                + " – " + reviewWeekStart.plusDays(6).format(
                DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()));
    }

    private void renderMonthly(YearMonth month) {
        removeMonthlyRows();
        LinearLayout monthControls = row();
        MaterialButton previous = outlinedButton();
        previous.setIcon(getDrawable(R.drawable.ic_action_chevron_left));
        previous.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        previous.setContentDescription("Previous month");
        monthControls.addView(previous, new LinearLayout.LayoutParams(dp(48), dp(48)));
        previous.setOnClickListener(view -> {
            reviewMonth = reviewMonth.minusMonths(1);
            render();
        });
        TextView monthLabel = text(month.equals(YearMonth.now()) ? "This month"
                : month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                14, true);
        monthLabel.setGravity(Gravity.CENTER);
        monthControls.addView(monthLabel, new LinearLayout.LayoutParams(0, dp(48), 1));
        MaterialButton next = outlinedButton();
        next.setIcon(getDrawable(R.drawable.ic_action_chevron_right));
        next.setIconTint(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        next.setContentDescription("Next month");
        next.setEnabled(month.isBefore(YearMonth.now()));
        monthControls.addView(next, new LinearLayout.LayoutParams(dp(48), dp(48)));
        next.setOnClickListener(view -> {
            if (reviewMonth.isBefore(YearMonth.now())) {
                reviewMonth = reviewMonth.plusMonths(1);
                render();
            }
        });
        LinearLayout monthControlsCard = addCardBody(content, Color.parseColor(GREEN));
        monthControlsCard.addView(monthControls);

        LocalDate monthStart = month.atDay(1);
        LocalDate end = month.atEndOfMonth().isBefore(LocalDate.now())
                ? month.atEndOfMonth() : LocalDate.now();
        int totalSeconds = 0;
        int sessionCount = 0;
        int readingCount = 0;
        int targetCount = 0;
        int targetHits = 0;
        int recordedHabitDays = 0;
        int completedHabitDays = 0;
        for (TrackerStore.Session session : store.getSessions()) {
            LocalDate day = safeDate(session.date);
            if (day != null && !day.isBefore(monthStart) && !day.isAfter(end)) {
                totalSeconds += session.durationSeconds;
                sessionCount++;
            }
        }
        for (TrackerStore.ReadingLog reading : store.getReadingTimeEntries()) {
            LocalDate day = safeDate(reading.date);
            if (day != null && !day.isBefore(monthStart) && !day.isAfter(end)) {
                totalSeconds += reading.durationMinutes * 60;
                readingCount++;
            }
        }
        for (TrackerStore.TargetEntry entry : store.getTargets()) {
            LocalDate day = safeDate(entry.date);
            if (day != null && !day.isBefore(monthStart) && !day.isAfter(end)) {
                targetCount++;
                if ("true".equals(entry.hit)) targetHits++;
            }
        }
        List<TrackerStore.Habit> habits = store.getHabits();
        if (!habits.isEmpty()) {
            for (LocalDate day = monthStart; !day.isAfter(end); day = day.plusDays(1)) {
                Map<String, Boolean> checks = store.getChecks().get(day.toString());
                if (checks == null || checks.isEmpty()) continue;
                recordedHabitDays++;
                boolean allDone = true;
                for (TrackerStore.Habit habit : habits) {
                    if (!Boolean.TRUE.equals(checks.get(habit.id))) {
                        allDone = false;
                        break;
                    }
                }
                if (allDone) completedHabitDays++;
            }
        }

        LinearLayout summary = addCardBody(content, Color.parseColor(GREEN));
        summary.addView(text("A month of showing up", 16, true));
        LinearLayout firstMetrics = row();
        addMetricTile(firstMetrics, "Study time", totalSeconds == 0
                ? "No study time" : formatDuration(totalSeconds), GREEN);
        addMetricTile(firstMetrics, "Focus sessions", Integer.toString(sessionCount), GREEN);
        summary.addView(firstMetrics);
        if (readingCount > 0) {
            addCardHintTo(summary, readingCount + (readingCount == 1
                    ? " reading log contributed to study time."
                    : " reading logs contributed to study time."));
        }
        LinearLayout secondMetrics = row();
        addMetricTile(secondMetrics, "Goals met", targetCount == 0 ? "—"
                : targetHits + "/" + targetCount, AMBER);
        addMetricTile(secondMetrics, "Full habit days", recordedHabitDays == 0 ? "—"
                : completedHabitDays + "/" + recordedHabitDays, AMBER);
        summary.addView(secondMetrics);

        sectionTitle("Consistency calendar");
        int[] activityLevels = new int[month.lengthOfMonth()];
        for (LocalDate day = monthStart; !day.isAfter(end); day = day.plusDays(1)) {
            int checkedHabits = 0;
            Map<String, Boolean> dayChecks = store.getChecks().get(day.toString());
            if (dayChecks != null) {
                for (TrackerStore.Habit habit : habits) {
                    if (Boolean.TRUE.equals(dayChecks.get(habit.id))) checkedHabits++;
                }
            }
            int dayStudySeconds = (int) TrackerMetrics.studySecondsOnDay(store, day);
            boolean allHabitsDone = !habits.isEmpty() && checkedHabits == habits.size();
            int level = dayStudySeconds >= 3600 || allHabitsDone ? 3
                    : dayStudySeconds > 0 || checkedHabits > 0 ? 2
                    : dayChecks != null && !dayChecks.isEmpty() ? 1 : 0;
            activityLevels[day.getDayOfMonth() - 1] = level;
        }
        LinearLayout calendarCard = addCardBody(content, Color.parseColor(GREEN));
        calendarCard.addView(text("Study and habit activity", 14, true));
        calendarCard.addView(new ConsistencyCalendarView(this, month, activityLevels),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(180)));

        sectionTitle("Weeks so far");
        LinearLayout weeks = new LinearLayout(this);
        weeks.setOrientation(LinearLayout.VERTICAL);
        weeks.setTag("monthly-rows");
        content.addView(weeks);

        List<MonthlyWeek> monthlyWeeks = new ArrayList<>();
        LocalDate monday = monthStart.with(DayOfWeek.MONDAY);
        while (!monday.isAfter(end)) {
            LocalDate firstDay = monday.isBefore(monthStart) ? monthStart : monday;
            LocalDate lastDay = monday.plusDays(6).isAfter(end) ? end : monday.plusDays(6);
            int seconds = 0;
            int sessions = 0;
            int readings = 0;
            int targets = 0;
            int hits = 0;
            int fullHabitDays = 0;
            int trackedHabitDays = 0;
            int longestCoreStreak = 0;
            int coreRun = 0;
            List<TrackerStore.Habit> monthHabits = store.getHabits();
            List<TrackerStore.Habit> coreHabits = new ArrayList<>();
            for (TrackerStore.Habit habit : monthHabits) {
                if (habit.core) coreHabits.add(habit);
            }
            for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
                Map<String, Boolean> checks = store.getChecks().get(day.toString());
                if (checks != null && !checks.isEmpty() && !monthHabits.isEmpty()) {
                    trackedHabitDays++;
                    boolean allDone = true;
                    for (TrackerStore.Habit habit : monthHabits) {
                        if (!Boolean.TRUE.equals(checks.get(habit.id))) {
                            allDone = false;
                            break;
                        }
                    }
                    if (allDone) fullHabitDays++;
                }
                if (!coreHabits.isEmpty()) {
                    boolean allCoreDone = true;
                    for (TrackerStore.Habit habit : coreHabits) {
                        if (!TrackerMetrics.isDone(store.getChecks(), habit.id, day)) {
                            allCoreDone = false;
                            break;
                        }
                    }
                    coreRun = allCoreDone ? coreRun + 1 : 0;
                    longestCoreStreak = Math.max(longestCoreStreak, coreRun);
                }
            }
            for (TrackerStore.Session session : store.getSessions()) {
                LocalDate day = safeDate(session.date);
                if (day != null && !day.isBefore(firstDay) && !day.isAfter(lastDay)) {
                    seconds += session.durationSeconds;
                    sessions++;
                }
            }
            for (TrackerStore.ReadingLog reading : store.getReadingTimeEntries()) {
                LocalDate day = safeDate(reading.date);
                if (day != null && !day.isBefore(firstDay) && !day.isAfter(lastDay)) {
                    seconds += reading.durationMinutes * 60;
                    readings++;
                }
            }
            for (TrackerStore.TargetEntry entry : store.getTargets()) {
                LocalDate day = safeDate(entry.date);
                if (day != null && !day.isBefore(firstDay) && !day.isAfter(lastDay)) {
                    targets++;
                    if ("true".equals(entry.hit)) hits++;
                }
            }
            monthlyWeeks.add(new MonthlyWeek(firstDay, lastDay, seconds,
                    sessions, readings, targets, hits, fullHabitDays, trackedHabitDays,
                    longestCoreStreak));
            monday = monday.plusWeeks(1);
        }
        int maxWeekSeconds = 0;
        for (MonthlyWeek week : monthlyWeeks) {
            maxWeekSeconds = Math.max(maxWeekSeconds, week.seconds);
        }
        boolean hasMonthActivity = totalSeconds > 0 || targetCount > 0 || recordedHabitDays > 0;
        if (!hasMonthActivity) {
            addHintTo(weeks, "No activity recorded for this month yet.");
        } else {
            for (int i = 0; i < monthlyWeeks.size(); i++) {
                MonthlyWeek week = monthlyWeeks.get(i);
                LinearLayout body = addCardBody(weeks, Color.parseColor(GREEN));
                LinearLayout heading = row();
                String dateRange = week.start.format(DateTimeFormatter.ofPattern(
                        "MMM d", Locale.getDefault())) + " – "
                        + week.end.format(DateTimeFormatter.ofPattern(
                        "MMM d", Locale.getDefault()));
                heading.addView(text(dateRange, 14, true),
                        new LinearLayout.LayoutParams(0,
                                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                heading.addView(text(formatDuration(week.seconds), 13, true));
                body.addView(heading);
                LinearProgressIndicator progress = new LinearProgressIndicator(this);
                progress.setMax(100);
                progress.setProgress(maxWeekSeconds == 0 ? 0
                        : week.seconds * 100 / maxWeekSeconds);
                progress.setIndicatorColor(Color.parseColor(GREEN));
                progress.setTrackColor(getColor(R.color.outline));
                progress.setTrackCornerRadius(dp(4));
                body.addView(progress, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(7)));
                String details = week.sessions + (week.sessions == 1
                        ? " focus session" : " focus sessions");
                if (week.readingLogs > 0) details += " · " + week.readingLogs
                        + (week.readingLogs == 1 ? " reading log" : " reading logs");
                if (week.targets > 0) details += " · " + week.hits + "/" + week.targets
                        + " goals met";
                if (week.trackedHabitDays > 0) details += " · " + week.fullHabitDays
                        + "/" + week.trackedHabitDays + " full habit days";
                if (week.longestCoreStreak > 0) details += " · "
                        + week.longestCoreStreak + "-day core streak";
                addCardHintTo(body, details);
            }
        }
    }

    private static final class MonthlyWeek {
        final LocalDate start;
        final LocalDate end;
        final int seconds;
        final int sessions;
        final int readingLogs;
        final int targets;
        final int hits;
        final int fullHabitDays;
        final int trackedHabitDays;
        final int longestCoreStreak;

        MonthlyWeek(LocalDate start, LocalDate end, int seconds,
                    int sessions, int readingLogs, int targets, int hits, int fullHabitDays,
                    int trackedHabitDays, int longestCoreStreak) {
            this.start = start;
            this.end = end;
            this.seconds = seconds;
            this.sessions = sessions;
            this.readingLogs = readingLogs;
            this.targets = targets;
            this.hits = hits;
            this.fullHabitDays = fullHabitDays;
            this.trackedHabitDays = trackedHabitDays;
            this.longestCoreStreak = longestCoreStreak;
        }
    }

    private String reviewTargetRate(LocalDate monday) {
        int entries = 0;
        int hits = 0;
        LocalDate lastDay = monday.plusDays(6).isBefore(LocalDate.now())
                ? monday.plusDays(6) : LocalDate.now();
        for (TrackerStore.TargetEntry entry : store.getTargets()) {
            LocalDate day = safeDate(entry.date);
            if (day != null && !day.isBefore(monday) && !day.isAfter(lastDay)) {
                entries++;
                if ("true".equals(entry.hit)) hits++;
            }
        }
        return entries == 0 ? "—" : String.format(Locale.getDefault(),
                "%.0f%%", hits * 100.0 / entries);
    }

    private void addChartLegend(LinearLayout parent, String color, String label) {
        View swatch = new View(this);
        swatch.setBackgroundColor(Color.parseColor(color));
        LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(dp(10), dp(10));
        swatchParams.setMarginStart(dp(6));
        swatchParams.setMarginEnd(dp(5));
        parent.addView(swatch, swatchParams);
        TextView text = text(label, 11, false);
        text.setTextColor(Color.parseColor(MUTED));
        parent.addView(text);
    }

    private final class FocusSproutView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float progress;
        private boolean darkBackground;

        FocusSproutView() {
            super(MainActivity.this);
            setContentDescription("A small plant grows as your focus timer progresses");
        }

        void setProgress(float value) {
            progress = Math.max(0f, Math.min(1f, value));
            invalidate();
        }

        void setDarkBackground(boolean value) {
            darkBackground = value;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float centerX = getWidth() / 2f;
            float baseY = getHeight() * 0.82f;
            float stemTop = getHeight() * 0.2f;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(darkBackground
                    ? Color.parseColor("#D7EBD9") : getColor(R.color.timer_track));
            canvas.drawCircle(centerX, getHeight() / 2f, getWidth() * 0.46f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.2f * density);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(darkBackground
                    ? Color.parseColor("#347A61") : getColor(R.color.timer_accent));
            canvas.drawLine(centerX, baseY, centerX, stemTop, paint);
            float firstBranchY = getHeight() * 0.62f;
            canvas.drawLine(centerX, firstBranchY,
                    getWidth() * 0.28f, getHeight() * 0.56f, paint);
            canvas.drawLine(centerX, firstBranchY,
                    getWidth() * 0.72f, getHeight() * 0.56f, paint);
            drawLeaf(canvas, getWidth() * 0.28f, getHeight() * 0.56f,
                    -48, density, false);
            drawLeaf(canvas, getWidth() * 0.72f, getHeight() * 0.56f,
                    48, density, false);
            if (progress >= 0.34f) {
                float secondBranchY = getHeight() * 0.44f;
                canvas.drawLine(centerX, secondBranchY,
                        getWidth() * 0.3f, getHeight() * 0.39f, paint);
                canvas.drawLine(centerX, secondBranchY,
                        getWidth() * 0.7f, getHeight() * 0.39f, paint);
                drawLeaf(canvas, getWidth() * 0.3f, getHeight() * 0.39f,
                        -48, density, false);
                drawLeaf(canvas, getWidth() * 0.7f, getHeight() * 0.39f,
                        48, density, false);
            }
            if (progress >= 0.68f) {
                drawLeaf(canvas, centerX, stemTop + 3 * density, 0, density, true);
            }
        }

        private void drawLeaf(Canvas canvas, float x, float y, float rotation,
                              float density, boolean accent) {
            canvas.save();
            canvas.rotate(rotation, x, y);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(accent ? getColor(R.color.secondary)
                    : darkBackground ? Color.parseColor("#347A61")
                    : getColor(R.color.timer_accent));
            canvas.drawOval(x - 4.5f * density, y - 7f * density,
                    x + 4.5f * density, y + 7f * density, paint);
            canvas.restore();
        }
    }

    private final class WeeklyActivityChart extends View {
        private final int[] studySeconds;
        private final int[] completedHabits;
        private final int[] scheduledHabits;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String[] days = new String[7];
        private int selectedDayIndex = -1;

        private final int daysConsidered;

        WeeklyActivityChart(int[] studySeconds, int[] completedHabits,
                            int[] scheduledHabits, int daysConsidered) {
            super(MainActivity.this);
            this.studySeconds = studySeconds.clone();
            this.completedHabits = completedHabits.clone();
            this.scheduledHabits = scheduledHabits.clone();
            this.daysConsidered = daysConsidered;
            for (int i = 0; i < days.length; i++) {
                days[i] = reviewWeekStart.plusDays(i).getDayOfWeek().getDisplayName(
                        java.time.format.TextStyle.SHORT, Locale.getDefault());
            }
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float density = getResources().getDisplayMetrics().density;
            float left = 34 * density;
            boolean hasScheduledHabits = false;
            for (int count : scheduledHabits) hasScheduledHabits |= count > 0;
            float right = getWidth() - (hasScheduledHabits ? 34 : 12) * density;
            float top = 18 * density;
            float bottom = getHeight() - 30 * density;
            if (right <= left || bottom <= top) return;

            int maxSeconds = 0;
            for (int seconds : studySeconds) maxSeconds = Math.max(maxSeconds, seconds);
            float maxHours = Math.max(1f, (float) Math.ceil(maxSeconds / 3600f));
            float chartHeight = bottom - top;
            float chartWidth = right - left;
            paint.setTextSize(10 * density);
            paint.setStrokeWidth(1 * density);
            paint.setColor(Color.parseColor(LINE));
            for (int tick = 0; tick <= 2; tick++) {
                float y = bottom - chartHeight * tick / 2f;
                canvas.drawLine(left, y, right, y, paint);
                String label = formatChartHours(maxHours * tick / 2f);
                paint.setColor(Color.parseColor(MUTED));
                paint.setStyle(Paint.Style.FILL);
                canvas.drawText(label, 0, label.length(), 0, y + 3 * density, paint);
                paint.setColor(Color.parseColor(LINE));
            }
            if (hasScheduledHabits) {
                paint.setColor(Color.parseColor(AMBER));
                paint.setTextSize(10 * density);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawText("100%", right + 3 * density, top + 3 * density, paint);
                canvas.drawText("50%", right + 3 * density,
                        top + chartHeight / 2f + 3 * density, paint);
                canvas.drawText("0%", right + 3 * density, bottom + 3 * density, paint);
            }

            float cellWidth = chartWidth / 7f;
            float barWidth = cellWidth * 0.24f;
            paint.setColor(Color.parseColor(GREEN));
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 7; i++) {
                float centerX = left + cellWidth * (i + 0.5f);
                if (i < daysConsidered) {
                    float hours = studySeconds[i] / 3600f;
                    float barHeight = chartHeight * Math.min(hours / maxHours, 1f);
                    canvas.drawRoundRect(centerX - barWidth / 2f, bottom - barHeight,
                            centerX + barWidth / 2f, bottom, 4 * density, 4 * density, paint);
                }
                paint.setColor(Color.parseColor(MUTED));
                paint.setTextSize(10 * density);
                float dayWidth = paint.measureText(days[i]);
                canvas.drawText(days[i], centerX - dayWidth / 2f,
                        getHeight() - 7 * density, paint);
                paint.setColor(Color.parseColor(GREEN));
            }

            if (hasScheduledHabits) {
                Path completionLine = new Path();
                boolean started = false;
                for (int i = 0; i < daysConsidered; i++) {
                    if (scheduledHabits[i] == 0) {
                        started = false;
                        continue;
                    }
                    float rate = (float) completedHabits[i] / scheduledHabits[i];
                    float x = left + cellWidth * (i + 0.5f);
                    float y = bottom - chartHeight * rate;
                    if (!started) {
                        completionLine.moveTo(x, y);
                        started = true;
                    }
                    else completionLine.lineTo(x, y);
                }
                paint.setColor(Color.parseColor(AMBER));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.5f * density);
                canvas.drawPath(completionLine, paint);
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < daysConsidered; i++) {
                    if (scheduledHabits[i] == 0) continue;
                    float rate = (float) completedHabits[i] / scheduledHabits[i];
                    float x = left + cellWidth * (i + 0.5f);
                    float y = bottom - chartHeight * rate;
                    canvas.drawCircle(x, y, 4 * density, paint);
                }
            }
        }

        private String formatChartHours(float hours) {
            if (hours == 0) return "0";
            int minutes = Math.round(hours * 60f);
            if (minutes < 60) return minutes + "m";
            int wholeHours = minutes / 60;
            int remainder = minutes % 60;
            return remainder == 0
                    ? wholeHours + "h"
                    : wholeHours + "h " + remainder + "m";
        }
    }

    private void removeMonthlyRows() {
        for (int i = content.getChildCount() - 1; i >= 0; i--) {
            Object tag = content.getChildAt(i).getTag();
            if ("monthly-rows".equals(tag)) {
                content.removeViewAt(i);
            }
        }
    }

    private EditText input(String hint, int inputType) {
        EditText field = new EditText(this);
        field.setSingleLine((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0);
        field.setHint(hint);
        field.setInputType(inputType);
        field.setTextSize(14);
        field.setTextColor(Color.parseColor(PAGE_TEXT));
        field.setHintTextColor(Color.parseColor(MUTED));
        field.setPadding(dp(10), dp(5), dp(10), dp(5));
        field.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor(LINE)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(1), 0, dp(1));
        field.setLayoutParams(params);
        return field;
    }

    private TextView text(String value, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(Color.parseColor(PAGE_TEXT));
        view.setTypeface(android.graphics.Typeface.create(
                bold ? "sans-serif-medium" : "sans-serif",
                android.graphics.Typeface.NORMAL));
        view.setPadding(dp(4), dp(4), dp(4), dp(4));
        return view;
    }

    private void sectionTitle(String value) {
        TextView title = text(value, 16, true);
        title.setTextColor(Color.parseColor(PAGE_TEXT));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(6), 0, dp(1));
        title.setLayoutParams(params);
        content.addView(title);
    }

    private void pageHeader(String title, String subtitle) {
        TextView heading = text(title, 22, true);
        heading.setTextColor(Color.parseColor(PAGE_TEXT));
        heading.setPadding(dp(4), dp(4), dp(4), dp(1));
        content.addView(heading);
        if (subtitle.isEmpty()) return;
        TextView description = text(subtitle, 13, false);
        description.setTextColor(Color.parseColor(PAGE_MUTED));
        description.setPadding(dp(4), 0, dp(4), dp(3));
        content.addView(description);
    }

    private void addMetricTile(LinearLayout parent, String label, String value, String accent) {
        LinearLayout tile = vertical();
        tile.setPadding(dp(8), dp(3), dp(8), dp(3));
        TextView metricValue = text(value, 16, true);
        metricValue.setTextColor(Color.parseColor(accent));
        TextView metricLabel = text(label, 11, false);
        metricLabel.setTextColor(Color.parseColor(MUTED));
        tile.addView(metricValue);
        tile.addView(metricLabel);
        parent.addView(tile, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    }

    private void addHint(String value) {
        addHintTo(content, value);
    }

    private void addHintTo(LinearLayout parent, String value) {
        TextView hint = text(value, 12, false);
        hint.setTextColor(Color.parseColor(PAGE_MUTED));
        parent.addView(hint);
    }

    private void addCardHintTo(LinearLayout parent, String value) {
        TextView hint = text(value, 12, false);
        hint.setTextColor(Color.parseColor(MUTED));
        parent.addView(hint);
    }

    private void addCard(String value) { addCardTo(content, value, GREEN); }

    private void addCardTo(LinearLayout parent, String value, String accent) {
        TextView entry = text(value, 14, false);
        addCardContent(parent, entry, Color.parseColor(accent),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private LinearLayout addCardBody(LinearLayout parent, int accentColor) {
        return addCardBody(parent, accentColor, true);
    }

    private LinearLayout addCardBody(
            LinearLayout parent, int accentColor, boolean showAccentMarker) {
        LinearLayout body = vertical();
        body.setPadding(0, dp(4), 0, dp(4));
        LinearLayout section = vertical();
        if (showAccentMarker) {
            View marker = new View(this);
            marker.setBackgroundColor(accentColor);
            section.addView(marker, new LinearLayout.LayoutParams(dp(28), dp(2)));
        }
        section.addView(body);
        View divider = new View(this);
        divider.setBackgroundColor(getColor(R.color.outline));
        section.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        LinearLayout.LayoutParams params = cardParams();
        params.setMargins(0, dp(1), 0, dp(4));
        parent.addView(section, params);
        return body;
    }

    private View addCardContent(
            LinearLayout parent, View child, int accentColor,
            LinearLayout.LayoutParams childParams) {
        LinearLayout section = vertical();
        child.setPadding(dp(4), dp(8), dp(4), dp(8));
        section.addView(child, childParams);
        View divider = new View(this);
        divider.setBackgroundColor(Color.argb(55, Color.red(accentColor),
                Color.green(accentColor), Color.blue(accentColor)));
        section.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        LinearLayout.LayoutParams params = cardParams();
        params.setMargins(0, 0, 0, dp(6));
        parent.addView(section, params);
        return section;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private void addPrimaryButton(LinearLayout parent, String label, Runnable action) {
        MaterialButton button = primaryButton();
        button.setText(label);
        button.setIcon(getDrawable(R.drawable.ic_action_add));
        button.setIconTint(android.content.res.ColorStateList.valueOf(
                Color.parseColor(BUTTON_DARK)));
        button.setIconSize(dp(20));
        button.setIconPadding(dp(8));
        button.setOnClickListener(view -> action.run());
        addActionButton(parent, button);
    }

    private void addSecondaryButton(LinearLayout parent, String label, Runnable action) {
        MaterialButton button = outlinedButton();
        stylePageOutlinedButton(button);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
        params.gravity = Gravity.START;
        params.setMargins(dp(2), dp(2), dp(2), dp(2));
        parent.addView(button, params);
    }

    private void addActionButton(LinearLayout parent, MaterialButton button) {
        LinearLayout.LayoutParams params;
        if (parent.getOrientation() == LinearLayout.HORIZONTAL) {
            params = new LinearLayout.LayoutParams(0, dp(ACTION_BUTTON_HEIGHT_DP), 1);
            params.setMargins(dp(4), 0, dp(4), 0);
        } else {
            params = cardParams();
        }
        parent.addView(button, params);
    }

    private void stylePageOutlinedButton(MaterialButton button) {
        button.setBackgroundTintList(buttonStateColors(
                BUTTON_SURFACE, "#31574D"));
        button.setTextColor(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        button.setStrokeColor(buttonStateColors(BUTTON_OUTLINE, "#47665D"));
        button.setStrokeWidth(dp(1));
    }

    private int progressTint(int percentage) {
        if (percentage < 40) return Color.parseColor(AMBER);
        if (percentage < 75) return Color.parseColor("#8FB79A");
        return Color.parseColor(GREEN);
    }

    private MaterialButton outlinedButton() {
        MaterialButton button = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setAllCaps(false);
        button.setLetterSpacing(0);
        button.setCornerRadius(dp(10));
        button.setTextSize(13);
        button.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        button.setMinHeight(dp(40));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setBackgroundTintList(buttonStateColors(
                BUTTON_SURFACE, "#31574D"));
        button.setTextColor(buttonStateColors(PAGE_TEXT, "#9AAF9F"));
        button.setStrokeColor(buttonStateColors(BUTTON_OUTLINE, "#47665D"));
        button.setStrokeWidth(dp(1));
        button.setRippleColor(android.content.res.ColorStateList.valueOf(
                Color.argb(52, 184, 227, 197)));
        return button;
    }

    private void styleDialogContent(View view) {
        if (view instanceof EditText) {
            EditText field = (EditText) view;
            field.setTextColor(getColor(R.color.text_primary));
            field.setHintTextColor(getColor(R.color.text_muted));
            field.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.outline)));
            field.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.primary)));
        } else if (view instanceof MaterialButton) {
            MaterialButton button = (MaterialButton) view;
            button.setTextColor(getColor(R.color.text_primary));
            button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.surface)));
            button.setStrokeColor(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.primary)));
        } else if (view instanceof TextView) {
            ((TextView) view).setTextColor(getColor(R.color.text_primary));
        }
        if (view instanceof CheckBox) {
            ((CheckBox) view).setButtonTintList(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.primary)));
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                styleDialogContent(group.getChildAt(i));
            }
        }
    }

    private MaterialButton primaryButton() {
        MaterialButton button = new MaterialButton(this);
        button.setCornerRadius(dp(10));
        button.setAllCaps(false);
        button.setLetterSpacing(0);
        button.setTextSize(13);
        button.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        button.setMinHeight(dp(48));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setPadding(dp(18), 0, dp(18), 0);
        button.setBackgroundTintList(buttonStateColors(
                BUTTON_MINT, "#668173"));
        button.setTextColor(buttonStateColors(BUTTON_DARK, "#E4ECE6"));
        button.setRippleColor(android.content.res.ColorStateList.valueOf(
                Color.argb(44, 23, 63, 55)));
        button.setElevation(dp(2));
        return button;
    }

    private FrameLayout timerCircleButton(
            int iconResource, String description, boolean primary) {
        FrameLayout button = new FrameLayout(this);
        button.setContentDescription(description);
        button.setMinimumWidth(dp(64));
        button.setMinimumHeight(dp(64));
        button.setFocusable(true);
        button.setClickable(true);
        android.graphics.drawable.GradientDrawable shape =
                new android.graphics.drawable.GradientDrawable();
        shape.setColor(Color.parseColor(primary ? BUTTON_MINT : BUTTON_SURFACE));
        shape.setCornerRadius(dp(36));
        if (!primary) {
            shape.setStroke(dp(1), Color.parseColor(BUTTON_OUTLINE));
        }
        android.graphics.drawable.GradientDrawable mask =
                new android.graphics.drawable.GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(36));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(
                        Color.argb(52, 184, 227, 197)), shape, mask));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setColorFilter(Color.parseColor(primary ? BUTTON_DARK : PAGE_TEXT));
        button.addView(icon, new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.CENTER));
        button.setElevation(dp(2));
        return button;
    }

    private MaterialButton miniButton(String label) {
        MaterialButton button = outlinedButton();
        button.setText(label);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setCornerRadius(dp(8));
        button.setMinHeight(dp(40));
        button.setTextSize(11);
        button.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        button.setPadding(dp(12), 0, dp(12), 0);
        button.setBackgroundTintList(buttonStateColors(
                "#285448", "#315D51"));
        button.setTextColor(buttonStateColors(PAGE_TEXT, "#AFC2B5"));
        button.setStrokeColor(buttonStateColors("#729A81", "#587766"));
        button.setStrokeWidth(dp(1));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        return button;
    }

    private FrameLayout iconActionButton(
            int iconResource, String description, int width, int height) {
        return iconControlButton(iconResource, null, description, width, height);
    }

    private FrameLayout iconLabelActionButton(
            int iconResource, String label, String description, int width, int height) {
        return iconControlButton(iconResource, label, description, width, height);
    }

    private FrameLayout iconControlButton(
            int iconResource, String label, String description, int width, int height) {
        FrameLayout button = new FrameLayout(this);
        button.setMinimumWidth(width);
        button.setMinimumHeight(height);
        button.setFocusable(true);
        button.setClickable(true);
        button.setContentDescription(description);
        android.graphics.drawable.GradientDrawable shape =
                new android.graphics.drawable.GradientDrawable();
        shape.setColor(Color.parseColor(BUTTON_SURFACE));
        shape.setCornerRadius(dp(14));
        shape.setStroke(dp(1), Color.parseColor(BUTTON_OUTLINE));
        android.graphics.drawable.GradientDrawable mask =
                new android.graphics.drawable.GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(14));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(
                        Color.argb(52, 184, 227, 197)), shape, mask));
        if (label == null) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(iconResource);
            icon.setColorFilter(Color.parseColor(PAGE_TEXT));
            button.addView(icon, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        } else {
            LinearLayout contents = row();
            contents.setGravity(Gravity.CENTER);
            ImageView icon = new ImageView(this);
            icon.setImageResource(iconResource);
            icon.setColorFilter(Color.parseColor(PAGE_TEXT));
            contents.addView(icon, new LinearLayout.LayoutParams(dp(18), dp(18)));
            TextView text = new TextView(this);
            text.setText(label);
            text.setTextSize(12);
            text.setSingleLine(true);
            text.setTextColor(Color.parseColor(PAGE_TEXT));
            text.setTypeface(android.graphics.Typeface.create(
                    "sans-serif-medium", android.graphics.Typeface.NORMAL));
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            textParams.setMarginStart(dp(6));
            contents.addView(text, textParams);
            button.addView(contents, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        }
        button.setElevation(dp(1));
        return button;
    }

    private LinearLayout.LayoutParams miniActionParams(boolean withGap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                dp(58), dp(44));
        if (withGap) params.setMarginStart(dp(8));
        return params;
    }

    private void setPressableText(TextView view, String description) {
        view.setMinHeight(dp(ACTION_BUTTON_HEIGHT_DP));
        view.setFocusable(true);
        view.setClickable(true);
        view.setContentDescription(description);
        view.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(
                        Color.argb(52, 184, 227, 197)), null, null));
    }

    private void setPressableView(View view, String description) {
        view.setMinimumHeight(dp(ACTION_BUTTON_HEIGHT_DP));
        view.setFocusable(true);
        view.setClickable(true);
        view.setContentDescription(description);
        view.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(
                        Color.argb(52, 184, 227, 197)), null, null));
    }

    private android.content.res.ColorStateList buttonStateColors(
            String enabledColor, String disabledColor) {
        return new android.content.res.ColorStateList(
                new int[][] {
                        new int[] {-android.R.attr.state_enabled},
                        new int[] {}
                },
                new int[] {
                        Color.parseColor(disabledColor),
                        Color.parseColor(enabledColor)
                });
    }

    private void styleCheckBox(CheckBox checkBox) {
        checkBox.setTextColor(Color.parseColor(PAGE_TEXT));
        checkBox.setButtonTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor(GREEN)));
    }

    private void addFieldLabel(LinearLayout parent, String label) {
        parent.addView(fieldLabel(label));
    }

    private TextView fieldLabel(String label) {
        TextView view = text(label, 12, true);
        view.setTextColor(Color.parseColor(MUTED));
        view.setPadding(dp(6), dp(6), dp(6), 0);
        return view;
    }

    private void makeDatePicker(EditText field, String label, boolean notAfterToday) {
        field.setFocusable(false);
        field.setClickable(true);
        field.setMinHeight(dp(48));
        field.setContentDescription(label + ". Tap to choose a date.");
        field.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_tab_today, 0);
        field.setCompoundDrawablePadding(dp(8));
        field.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor(GREEN)));
        field.setOnClickListener(view -> {
            LocalDate saved = safeDate(field.getText().toString().trim());
            final LocalDate selected = saved == null ? LocalDate.now() : saved;
            DatePickerDialog picker = new DatePickerDialog(this,
                    (datePicker, year, month, day) -> field.setText(
                            LocalDate.of(year, month + 1, day).toString()),
                    selected.getYear(), selected.getMonthValue() - 1, selected.getDayOfMonth());
            if (notAfterToday) {
                long endOfToday = LocalDate.now().plusDays(1)
                        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1;
                picker.getDatePicker().setMaxDate(endOfToday);
            }
            picker.show();
        });
    }

    private void makeTimePicker(EditText field, String label) {
        field.setFocusable(false);
        field.setClickable(true);
        field.setMinHeight(dp(48));
        field.setContentDescription(label + ". Tap to choose a time.");
        field.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_tab_sessions, 0);
        field.setCompoundDrawablePadding(dp(8));
        field.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(
                Color.parseColor(GREEN)));
        field.setOnClickListener(view -> {
            LocalTime saved;
            try {
                saved = LocalTime.parse(field.getText().toString().trim());
            } catch (RuntimeException exception) {
                saved = LocalTime.now().withSecond(0).withNano(0);
            }
            new TimePickerDialog(this, (timePicker, hour, minute) ->
                    field.setText(String.format(Locale.ROOT, "%02d:%02d", hour, minute)),
                    saved.getHour(), saved.getMinute(), DateFormat.is24HourFormat(this)).show();
        });
    }

    private LinearLayout.LayoutParams fixedWidth(int widthDp) {
        return new LinearLayout.LayoutParams(widthDp == 0 ? 0 : dp(widthDp), dp(48));
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(2), 0, dp(3));
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LocalDate parseDate(EditText field, String label) {
        try {
            return LocalDate.parse(field.getText().toString().trim());
        } catch (RuntimeException exception) {
            field.setError(label + " must use YYYY-MM-DD");
            return null;
        }
    }

    private LocalDate optionalDate(EditText field, String label) {
        if (field.getText().toString().trim().isEmpty()) return null;
        return parseDate(field, label);
    }

    private LocalTime parseTime(EditText field, String label) {
        try {
            return LocalTime.parse(field.getText().toString().trim());
        } catch (RuntimeException exception) {
            field.setError(label + " must use HH:MM");
            return null;
        }
    }

    private Double parseNumber(EditText field, String label, boolean positive) {
        try {
            double value = Double.parseDouble(field.getText().toString().trim());
            if (!Double.isFinite(value) || (positive ? value <= 0 : value < 0)) {
                field.setError(positive ? "Must be greater than 0" : "Must be 0 or greater");
                return null;
            }
            return value;
        } catch (RuntimeException exception) {
            field.setError("Enter a valid number");
            return null;
        }
    }

    private Integer parseOptionalCount(EditText field, String label, int maximum) {
        String value = field.getText().toString().trim();
        if (value.isEmpty()) return 0;
        try {
            int count = Integer.parseInt(value);
            if (count < 0 || count > maximum) throw new NumberFormatException();
            return count;
        } catch (NumberFormatException exception) {
            field.setError(label + " must be between 0 and " + maximum);
            return null;
        }
    }

    private LocalDate safeDate(String value) {
        try { return LocalDate.parse(value); }
        catch (RuntimeException exception) { return null; }
    }

    private String formatDuration(long seconds) {
        long minutes = Math.max(0L, seconds) / 60L;
        if (minutes < 60) return minutes + (minutes == 1 ? " min" : " min");
        long hours = minutes / 60;
        long remainder = minutes % 60;
        String result = hours + (hours == 1 ? " hour" : " hours");
        if (remainder > 0) result += " " + remainder + " min";
        return result;
    }

    private String formatClock(int seconds) {
        int safeSeconds = Math.max(seconds, 0);
        return String.format(Locale.getDefault(), "%02d:%02d:%02d",
                safeSeconds / 3600, (safeSeconds / 60) % 60, safeSeconds % 60);
    }

    private String formatStopwatchTime(long seconds) {
        long safeSeconds = Math.max(0L, seconds);
        return String.format(Locale.getDefault(), "%02d:%02d:%02d",
                safeSeconds / 3600, (safeSeconds / 60) % 60, safeSeconds % 60);
    }

    private String formatStopwatchPrecise(long milliseconds) {
        long safeMillis = Math.max(0L, milliseconds);
        long totalSeconds = safeMillis / 1000L;
        long hundredths = (safeMillis % 1000L) / 10L;
        String elapsed = totalSeconds >= 3600L
                ? String.format(Locale.getDefault(), "%02d:%02d:%02d",
                        totalSeconds / 3600L, (totalSeconds / 60L) % 60L,
                        totalSeconds % 60L)
                : String.format(Locale.getDefault(), "%02d:%02d",
                        totalSeconds / 60L, totalSeconds % 60L);
        return elapsed + String.format(Locale.getDefault(), ".%02d", hundredths);
    }

    private void runStoreAction(IoAction action) {
        try {
            action.run();
        } catch (IOException exception) {
            showError(exception);
        }
    }

    private void showError(Exception exception) {
        Toast.makeText(this, exception.getMessage() == null
                ? "Could not save tracker data." : exception.getMessage(),
                Toast.LENGTH_LONG).show();
    }

    private void showSyncError(Exception exception) {
        String details = exception.getMessage() == null
                ? "Unknown error." : exception.getMessage();
        Toast.makeText(this, "Sync failed: " + details, Toast.LENGTH_LONG).show();
    }

    private interface IoAction { void run() throws IOException; }
}
