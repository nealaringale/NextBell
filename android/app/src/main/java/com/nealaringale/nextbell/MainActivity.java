package com.nealaringale.nextbell;

import android.Manifest;
import android.annotation.SuppressLint;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.content.SharedPreferences;
import android.content.ActivityNotFoundException;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.WindowInsets;
import android.graphics.Insets;
import android.content.Context;
import android.content.res.Resources;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseUser;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.text.NumberFormat;
import java.util.Locale;

public class MainActivity extends ComponentActivity {
    private static final String PREFS_NAME = "nextbell_profile";
    private static final String KEY_NAME = "name";
    private static final String KEY_ROLL_NUMBER = "roll_number";
    private static final String KEY_DIVISION = "division";
    private static final String KEY_COLLEGE_ID = "college_id";
    private static final String KEY_PRACTICAL_GROUP = "practical_group";
    private static final String KEY_NOTIFICATION_PROMPTED = "notification_prompted";
    private static final String KEY_NOTIFICATION_PERMISSION_REQUESTED = "notification_permission_requested";
    private static final String KEY_THEME = "theme";
    private static final String KEY_REDUCED_MOTION = "reduced_motion";
    private static final String KEY_PENDING_PAYMENT_ALERT_SETUP = "pending_payment_alert_setup";
    private static final int REQUEST_EXPORT_BACKUP = 8101;
    private static final int REQUEST_IMPORT_BACKUP = 8102;
    private static final int REQUEST_SMS_TRACKING = 8103;
    private static final int REQUEST_SMS_HISTORY = 8104;
    public static final String EXTRA_OPEN_CAMPUS = "nextbell_open_campus";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final DateTimeFormatter timeFormatter =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private final DateTimeFormatter dateFormatter =
            DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
    private final DateTimeFormatter clockFormatter =
            DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.ENGLISH);
    private ZoneId zone = ZoneId.of("Asia/Kolkata");

    private SharedPreferences preferences;
    private FirebaseSyncManager firebaseSyncManager;
    private FrameLayout root;
    private FrameLayout contentHost;
    private LinearLayout bottomNav;
    private LinearLayout feedbackBar;
    private Runnable feedbackDismissRunnable;

    private TextView liveClock;
    private TextView liveDate;
    private TextView greetingText;
    private TextView profileBadge;

    private LinearLayout homeHero;
    private TextView heroLabel;
    private TextView heroSubject;
    private TextView heroMeta;
    private TextView heroCountdown;
    private TextView heroCountdownLabel;
    private TextView heroRoomText;
    private TextView heroWingText;
    private TextView heroTimeRange;
    private View heroPulseDot;
    private LinearLayout homeSchedule;
    private TextView homeDayLabel;
    private TextView homeSummary;

    private LinearLayout weekSchedule;
    private TextView weekDayTitle;
    private String weekSelectedDay;
    private LocalDate campusSelectedDate;
    private TextView campusCloudStatus;
    private TextView campusCloudAction;

    private LinearLayout expenseListHost;
    private TextView expenseMonthTitle;
    private TextView expenseMonthTotal;
    private TextView expenseBudgetLabel;
    private TextView expenseBudgetMeta;
    private TextView expenseTransactionCount;
    private TextView expenseDailyAverage;
    private SpendingChartView expenseChart;
    private TextView expenseWeeklySpend;
    private TextView expenseVsLastMonth;
    private TextView expenseStreak;
    private TextView expenseMonthlyIncome;
    private TextView expenseDailyLimitStatus;
    private TextView expenseWeeklyAllowanceStatus;
    private TextView expenseDailySafeSpend;
    private TextView expenseDailyAlertStatus;
    private TextView expenseRecurringStatus;
    private LocalDate expenseMonth = LocalDate.now(zone).withDayOfMonth(1);

    private String lastHomeScheduleSignature = "";
    private String lastWeekScheduleSignature = "";
    private int lastScreenIndex = 0;

    private int themeIndex;
    private boolean reducedMotion;
    private String selectedScreen = "home";
    private boolean inOnboarding;
    private int onboardingStep;
    private String onboardingName = "";
    private boolean onboardingCollegeExpanded;
    private ActivityResultLauncher<Intent> onboardingTimetableLauncher;
    private Runnable refreshRunnable;
    private boolean openedNotificationSettings;
    private boolean paymentAlertReceiverRegistered;
    private final BroadcastReceiver paymentAlertReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if ("expenses".equals(selectedScreen)) {
                buildExpensesScreen();
                updateBottomNav();
            } else if ("settings".equals(selectedScreen)) {
                buildSettingsScreen();
                updateBottomNav();
            }
        }
    };
    private android.animation.ObjectAnimator heroPulseAnimator;
    private String lastHeroState = "";

    static final int DEFAULT_THEME_INDEX = 3;

    private static final String[] THEME_NAMES = {
            "Slate", "Porcelain", "Dusk", "Portland"
    };

    private static final String[] THEME_TAGS = {
            "DARK", "LIGHT", "WARM", "DEFAULT"
    };

    private static final String[] THEME_DESCRIPTIONS = {
            "Quiet deep slate with serene sage-teal focus",
            "Warm alabaster paper with deep ink and calm slate-blue",
            "Soft espresso-taupe with gentle sand for low-glare evenings",
            "Rain-washed neutrals, evergreen accents and a subtle copper detail"
    };

    // Design tokens: background, surface, raised surface, border, text, muted,
    // primary accent, accent container, secondary accent.
    private static final int[][] THEMES = {
            // 0 · Slate (kept at its original index for saved preferences)
            {Color.rgb(14, 17, 22), Color.rgb(21, 26, 34), Color.rgb(29, 36, 48), Color.rgb(42, 51, 66), Color.rgb(238, 242, 246), Color.rgb(154, 166, 184), Color.rgb(124, 196, 184), Color.rgb(25, 48, 46), Color.rgb(167, 184, 216)},
            // 1 · Porcelain (kept at its original index for saved preferences)
            {Color.rgb(245, 244, 240), Color.rgb(252, 251, 249), Color.rgb(235, 233, 226), Color.rgb(218, 214, 204), Color.rgb(28, 32, 38), Color.rgb(91, 98, 110), Color.rgb(46, 94, 122), Color.rgb(227, 236, 241), Color.rgb(74, 120, 108)},
            // 2 · Dusk (kept at its original index for saved preferences)
            {Color.rgb(22, 19, 17), Color.rgb(32, 27, 24), Color.rgb(43, 37, 32), Color.rgb(62, 53, 46), Color.rgb(244, 238, 231), Color.rgb(180, 166, 152), Color.rgb(223, 184, 137), Color.rgb(54, 42, 30), Color.rgb(154, 184, 168)},
            // 3 · Portland (mist, evergreen, warm stone and restrained copper)
            {Color.rgb(241, 244, 238), Color.rgb(251, 252, 249), Color.rgb(229, 235, 226), Color.rgb(207, 216, 204), Color.rgb(32, 43, 36), Color.rgb(97, 112, 101), Color.rgb(47, 104, 83), Color.rgb(222, 235, 225), Color.rgb(181, 116, 73)}
    };

    private int BG;
    private int SURFACE;
    private int SURFACE_2;
    private int BORDER;
    private int TEXT;
    private int MUTED;
    private int SUBTLE;
    private int ACCENT;
    private int ACCENT_BG;
    private int ACCENT_2;
    private int CARD_RADIUS;
    private int BUTTON_RADIUS;
    private int SMALL_RADIUS;
    private int NAV_RADIUS;
    private int CARD_ELEVATION;
    private int CONTROL_HEIGHT;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (inOnboarding) {
                    if (onboardingStep == 1 && onboardingCollegeExpanded) {
                        onboardingCollegeExpanded = false;
                        showSetupTimetableStep(false);
                    } else if (onboardingStep == 1) {
                        onboardingStep = 0;
                        showSetupNameStep(false);
                    } else {
                        finish();
                    }
                    return;
                }
                if (!"home".equals(selectedScreen)) {
                    navigate("home");
                } else {
                    finish();
                }
            }
        });

        onboardingTimetableLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (!inOnboarding) return;
                    if (CollegeCatalog.CUSTOM.equals(getCollegeId())
                            && CustomTimetableStore.hasEntries(preferences)
                            && !getName().isEmpty()) {
                        completeOnboardingIntoApp();
                    } else if (onboardingStep == 1) {
                        showSetupTimetableStep(false);
                    }
                });

        preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        zone = CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(
                preferences.getString(KEY_COLLEGE_ID, CollegeCatalog.NMIET)))
                ? CustomTimetableStore.zone(preferences) : ZoneId.of("Asia/Kolkata");
        // Existing installations were Division B-only. Preserve their timetable.
        if (!preferences.contains(KEY_DIVISION)) {
            preferences.edit().putString(KEY_DIVISION, "B").apply();
        }
        if (!preferences.contains(KEY_COLLEGE_ID)) {
            preferences.edit().putString(KEY_COLLEGE_ID, CollegeCatalog.NMIET).apply();
        }
        firebaseSyncManager = new FirebaseSyncManager(this, preferences,
                new FirebaseSyncManager.StatusListener() {
                    @Override
                    public void onStatusChanged(String status) {
                        if ("settings".equals(selectedScreen)) {
                            buildSettingsScreen();
                            updateBottomNav();
                        }
                    }

                    @Override
                    public void onRemoteDataChanged() {
                        themeIndex = clampTheme(preferences.getInt(KEY_THEME, themeIndex));
                        applyTheme();
                        NotificationScheduler.scheduleUpcoming(MainActivity.this);
                        NextClassWidgetProvider.refreshAll(MainActivity.this);
                        if ("home".equals(selectedScreen)) buildHomeScreen();
                        else if ("week".equals(selectedScreen)) buildWeekScreen();
                        else if ("campus".equals(selectedScreen)) buildCampusScreen();
                        else refreshMoneyAndSettings();
                    }
                });
        firebaseSyncManager.attach();
        themeIndex = clampTheme(preferences.getInt(KEY_THEME, DEFAULT_THEME_INDEX));
        reducedMotion = preferences.getBoolean(KEY_REDUCED_MOTION, false);
        applyTheme();

        if (!hasSavedProfile()) {
            inOnboarding = true;
            onboardingStep = 0;
            onboardingName = getName();
            onboardingCollegeExpanded = false;
            showSetupScreen();
        } else {
            inOnboarding = false;
            selectedScreen = "home";
            weekSelectedDay = todayNameOrMonday();
            openApp();
            if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_OPEN_CAMPUS, false)) {
                navigate("campus");
            }
        }
    }

    @Override
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    protected void onStart() {
        super.onStart();
        if (!paymentAlertReceiverRegistered) {
            IntentFilter filter = new IntentFilter(SmsTransactionService.ACTION_NOTIFICATION_PROCESSED);
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(paymentAlertReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(paymentAlertReceiver, filter);
            }
            paymentAlertReceiverRegistered = true;
        }
    }

    @Override
    protected void onStop() {
        if (paymentAlertReceiverRegistered) {
            unregisterReceiver(paymentAlertReceiver);
            paymentAlertReceiverRegistered = false;
        }
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (preferences != null) {
            zone = CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(
                    preferences.getString(KEY_COLLEGE_ID, CollegeCatalog.NMIET)))
                    ? CustomTimetableStore.zone(preferences) : ZoneId.of("Asia/Kolkata");
        }
        if (preferences != null && openedNotificationSettings && isNotificationGranted()) {
            openedNotificationSettings = false;
            NotificationScheduler.scheduleUpcoming(this);
        }
        if (preferences != null
                && preferences.getBoolean(KEY_PENDING_PAYMENT_ALERT_SETUP, false)) {
            preferences.edit().remove(KEY_PENDING_PAYMENT_ALERT_SETUP).apply();
            if (TransactionNotificationAccess.hasAccess(this)) {
                SmsTransactionService.setEnabled(preferences, true);
                Toast.makeText(this, "Payment alert tracking is connected.", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Notification access was not enabled. Tracking remains off.",
                        Toast.LENGTH_LONG).show();
            }
        }
        if (preferences != null) {
            CampusCloudRepository.syncPending(this, preferences);
            if ("campus".equals(selectedScreen)) {
                campusSelectedDate = LocalDate.now(zone);
                buildCampusScreen();
                updateBottomNav();
                return;
            }
        }
        if (preferences != null && "settings".equals(selectedScreen)) {
            buildSettingsScreen();
            updateBottomNav();
        } else if (preferences != null && "expenses".equals(selectedScreen)) {
            buildExpensesScreen();
            updateBottomNav();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra(EXTRA_OPEN_CAMPUS, false) && !inOnboarding) {
            campusSelectedDate = LocalDate.now(zone);
            if ("campus".equals(selectedScreen)) {
                buildCampusScreen();
                updateBottomNav();
            } else {
                navigate("campus");
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (firebaseSyncManager != null) firebaseSyncManager.destroy();
        super.onDestroy();
        if (refreshRunnable != null) handler.removeCallbacks(refreshRunnable);
        stopHeroPulse();
    }

    private int clampTheme(int value) {
        return Math.max(0, Math.min(THEME_NAMES.length - 1, value));
    }

    private boolean hasSavedProfile() {
        if (getName().isEmpty()) return false;
        if (CollegeCatalog.CUSTOM.equals(getCollegeId())) {
            return CustomTimetableStore.hasEntries(preferences);
        }
        if (preferences.getInt(KEY_ROLL_NUMBER, -1) <= 0) return false;
        return !CollegeCatalog.DYPIT.equals(getCollegeId()) || !getBatch().isEmpty();
    }

    private String getName() {
        return preferences.getString(KEY_NAME, "").trim();
    }

    private int getRollNumber() {
        return preferences.getInt(KEY_ROLL_NUMBER, 34);
    }

    private String getCollegeId() {
        return CollegeCatalog.normalize(preferences.getString(KEY_COLLEGE_ID, CollegeCatalog.NMIET));
    }

    private String getDivision() {
        String saved = preferences.getString(KEY_DIVISION, "B");
        String division = saved == null ? "B" : saved.trim().toUpperCase(Locale.ENGLISH);
        return CollegeScheduleData.supportsDivision(getCollegeId(), division)
                ? division : CollegeScheduleData.divisions(getCollegeId())[0];
    }

    private String getBatch() {
        if (CollegeCatalog.DYPIT.equals(getCollegeId())) {
            String savedGroup = preferences.getString(KEY_PRACTICAL_GROUP, "")
                    .trim().toUpperCase(Locale.ENGLISH);
            for (String validGroup : CollegeScheduleData.practicalGroups(getCollegeId(), getDivision())) {
                if (validGroup.equals(savedGroup)) return savedGroup;
            }
            return "";
        }
        return CollegeScheduleData.batchForRoll(getCollegeId(), getDivision(), getRollNumber());
    }

    private String getStudentGroupLabel() {
        return CollegeScheduleData.studentGroupLabel(
                getCollegeId(), getDivision(), getRollNumber(), getBatch());
    }

    private void saveProfile(String name, int rollNumber, String division, String collegeId) {
        saveProfile(name, rollNumber, division, collegeId,
                CollegeScheduleData.batchForRoll(collegeId, division, rollNumber));
    }

    private void saveProfile(
            String name, int rollNumber, String division, String collegeId, String practicalGroup) {
        String normalizedCollege = CollegeCatalog.normalize(collegeId);
        String normalizedDivision = division == null ? "" : division.trim().toUpperCase(Locale.ENGLISH);
        SharedPreferences.Editor editor = preferences.edit()
                .putString(KEY_NAME, name.trim())
                .putInt(KEY_ROLL_NUMBER, rollNumber)
                .putString(KEY_DIVISION, normalizedDivision)
                .putString(KEY_COLLEGE_ID, normalizedCollege);
        if (CollegeCatalog.DYPIT.equals(normalizedCollege)) {
            editor.putString(KEY_PRACTICAL_GROUP,
                    practicalGroup == null ? "" : practicalGroup.trim().toUpperCase(Locale.ENGLISH));
        } else {
            editor.remove(KEY_PRACTICAL_GROUP);
        }
        editor.apply();
    }

    private boolean isLightTheme() {
        return themeIndex == 1 || themeIndex == DEFAULT_THEME_INDEX;
    }

    private void applyTheme() {
        int[] palette = THEMES[clampTheme(themeIndex)];
        BG = palette[0];
        SURFACE = palette[1];
        SURFACE_2 = palette[2];
        BORDER = palette[3];
        TEXT = palette[4];
        MUTED = palette[5];
        SUBTLE = blend(MUTED, BG, 0.55f);
        ACCENT = palette[6];
        ACCENT_BG = palette[7];
        ACCENT_2 = palette[8];

        switch (themeIndex) {
            case 2: // Dusk · compact, editorial geometry
                CARD_RADIUS = 16;
                BUTTON_RADIUS = 12;
                SMALL_RADIUS = 11;
                NAV_RADIUS = 18;
                CARD_ELEVATION = 3;
                CONTROL_HEIGHT = 46;
                break;
            case 3: // Portland · organic, roomier geometry
                CARD_RADIUS = 27;
                BUTTON_RADIUS = 20;
                SMALL_RADIUS = 17;
                NAV_RADIUS = 30;
                CARD_ELEVATION = 5;
                CONTROL_HEIGHT = 50;
                break;
            default: // Slate and Porcelain preserve the original neutral geometry
                CARD_RADIUS = 24;
                BUTTON_RADIUS = 15;
                SMALL_RADIUS = 13;
                NAV_RADIUS = 28;
                CARD_ELEVATION = 5;
                CONTROL_HEIGHT = 48;
                break;
        }

        Window window = getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
        }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            int systemUi = Build.VERSION.SDK_INT < Build.VERSION_CODES.R
                    ? View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    : 0;
            if (isLightTheme()) {
                systemUi |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            window.getDecorView().setSystemUiVisibility(systemUi);
        }
    }

    private void openApp() {
        buildShell();
        navigate(selectedScreen);
        requestNotificationPermissionIfNeeded();
        StudentPlannerScheduler.scheduleAll(this);
        NextClassWidgetProvider.refreshAll(this);

        if (refreshRunnable != null) {
            handler.removeCallbacks(refreshRunnable);
        }

        refreshRunnable = new Runnable() {
            @Override
            public void run() {
                if ("home".equals(selectedScreen)) {
                    updateClock();
                    refreshHome();
                }
                handler.postDelayed(this, 1_000);
            }
        };
        handler.postDelayed(refreshRunnable, 1_000);
    }

    private void hapticTick(View view) {
        if (view != null) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        } else if (root != null) {
            root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
    }

    private void hapticConfirm(View view) {
        View target = view != null ? view : root;
        if (target == null) return;
        int flag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? HapticFeedbackConstants.CONFIRM
                : HapticFeedbackConstants.VIRTUAL_KEY;
        target.performHapticFeedback(flag);
    }

    private void hapticReject(View view) {
        View target = view != null ? view : root;
        if (target == null) return;
        int flag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? HapticFeedbackConstants.REJECT
                : HapticFeedbackConstants.LONG_PRESS;
        target.performHapticFeedback(flag);
    }

    private void dismissFeedbackBar() {
        if (feedbackDismissRunnable != null) {
            handler.removeCallbacks(feedbackDismissRunnable);
            feedbackDismissRunnable = null;
        }
        if (feedbackBar != null && root != null) {
            final LinearLayout bar = feedbackBar;
            feedbackBar = null;
            if (reducedMotion) {
                root.removeView(bar);
            } else {
                bar.animate()
                        .alpha(0f)
                        .translationY(dp(14))
                        .setDuration(180)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> {
                            if (bar.getParent() == root) root.removeView(bar);
                        })
                        .start();
            }
        }
    }

    /** Calm floating feedback pill with optional 1-tap Undo action. */
    private void showFeedbackBar(String message, String actionLabel, Runnable onAction) {
        if (root == null || message == null || message.trim().isEmpty()) return;
        dismissFeedbackBar();

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(12), dp(12), dp(12));
        bar.setBackground(round(SURFACE_2, blend(BORDER, ACCENT, 0.25f), 18));
        bar.setElevation(dp(10));

        TextView msg = text(message, 12, TEXT);
        msg.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        msg.setMaxLines(2);
        bar.addView(msg, new LinearLayout.LayoutParams(0, -2, 1f));

        if (actionLabel != null && !actionLabel.trim().isEmpty() && onAction != null) {
            TextView action = text(actionLabel.toUpperCase(Locale.ENGLISH), 11, ACCENT);
            action.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            action.setLetterSpacing(0.06f);
            action.setPadding(dp(14), dp(8), dp(10), dp(8));
            action.setMinHeight(dp(40));
            action.setGravity(Gravity.CENTER);
            action.setBackground(ripple(
                    Color.TRANSPARENT,
                    blend(ACCENT_BG, BG, 0.2f),
                    Color.TRANSPARENT,
                    12
            ));
            installPressAnimation(action);
            action.setOnClickListener(v -> {
                hapticConfirm(v);
                dismissFeedbackBar();
                onAction.run();
            });
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-2, -2);
            actionParams.setMargins(dp(8), 0, 0, 0);
            bar.addView(action, actionParams);
        }

        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        barParams.setMargins(dp(16), 0, dp(16), dp(88));
        root.addView(bar, barParams);
        feedbackBar = bar;

        if (!reducedMotion) {
            bar.setAlpha(0f);
            bar.setTranslationY(dp(16));
            bar.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(240)
                    .setInterpolator(new OvershootInterpolator(1.1f))
                    .start();
        }

        feedbackDismissRunnable = this::dismissFeedbackBar;
        handler.postDelayed(feedbackDismissRunnable, 4400L);
    }

    /** Cohesive custom-illustrated empty state with calm hierarchy and clear next action. */
    private LinearLayout emptyStateView(
            int illustrationRes, String titleText, String messageText,
            String ctaLabel, Runnable onCta) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        container.setPadding(dp(18), dp(26), dp(18), dp(22));

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(round(ACCENT_BG, blend(ACCENT, BORDER, 0.65f), 22));
        ImageView art = new ImageView(this);
        art.setImageResource(illustrationRes);
        art.setColorFilter(ACCENT);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams artParams = new FrameLayout.LayoutParams(dp(50), dp(50));
        artParams.gravity = Gravity.CENTER;
        badge.addView(art, artParams);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(dp(74), dp(74));
        badgeParams.setMargins(0, 0, 0, dp(14));
        container.addView(badge, badgeParams);

        TextView heading = text(titleText, 16, TEXT);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        heading.setGravity(Gravity.CENTER);
        container.addView(heading);

        TextView body = text(messageText, 11, MUTED);
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(0f, 1.28f);
        body.setPadding(dp(8), dp(5), dp(8), 0);
        container.addView(body);

        if (ctaLabel != null && !ctaLabel.isEmpty() && onCta != null) {
            TextView cta = actionButton(ctaLabel, true);
            LinearLayout.LayoutParams ctaParams = new LinearLayout.LayoutParams(-2, dp(44));
            ctaParams.setMargins(0, dp(16), 0, 0);
            cta.setPadding(dp(22), 0, dp(22), 0);
            cta.setOnClickListener(v -> {
                tap(v);
                onCta.run();
            });
            container.addView(cta, ctaParams);
        }
        return container;
    }

    private void buildShell() {
        dismissFeedbackBar();
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        applySystemBarInsets(root);

        contentHost = new FrameLayout(this);
        FrameLayout.LayoutParams contentParams = new FrameLayout.LayoutParams(-1, -1);
        contentParams.bottomMargin = dp(94);
        root.addView(contentHost, contentParams);

        bottomNav = buildBottomNav();
        FrameLayout.LayoutParams navParams = new FrameLayout.LayoutParams(-1, dp(74), Gravity.BOTTOM);
        navParams.setMargins(dp(15), 0, dp(15), dp(12));
        root.addView(bottomNav, navParams);

        setContentView(root);
        root.requestApplyInsets();
    }

    private void applySystemBarInsets(View view) {
        int baseLeft = view.getPaddingLeft();
        int baseTop = view.getPaddingTop();
        int baseRight = view.getPaddingRight();
        int baseBottom = view.getPaddingBottom();
        view.setOnApplyWindowInsetsListener((target, insets) -> {
            int left;
            int top;
            int right;
            int bottom;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                );
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = Math.max(bars.bottom, ime.bottom);
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            target.setPadding(
                    baseLeft + left,
                    baseTop + top,
                    baseRight + right,
                    baseBottom + bottom
            );
            return insets;
        });
    }

    private LinearLayout buildBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(8), dp(7), dp(8), dp(7));
        nav.setBackground(glassGradient(
                SURFACE_2,
                blend(SURFACE_2, BG, 0.45f),
                BORDER,
                NAV_RADIUS,
                GradientDrawable.Orientation.LEFT_RIGHT
        ));
        nav.setElevation(dp(9));

        nav.addView(navItem("home", "Home", R.drawable.ic_home), navWeight());
        nav.addView(navItem("week", "Week", R.drawable.ic_calendar), navWeight());
        nav.addView(navItem("expenses", "Money", R.drawable.ic_wallet), navWeight());
        nav.addView(navItem("campus", "Campus", R.drawable.ic_attendance), navWeight());
        nav.addView(navItem("settings", "Settings", R.drawable.ic_settings), navWeight());
        return nav;
    }

    private LinearLayout.LayoutParams navWeight() {
        return new LinearLayout.LayoutParams(0, -1, 1f);
    }

    private LinearLayout navItem(String id, String label, int iconRes) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(6), dp(5), dp(6), dp(5));
        item.setClickable(true);
        item.setFocusable(true);
        item.setContentDescription(label);
        item.setTag(id);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        item.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));

        TextView caption = text(label, 9, MUTED);
        caption.setGravity(Gravity.CENTER);
        caption.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        caption.setPadding(0, dp(3), 0, 0);
        item.addView(caption);

        installPressAnimation(item);
        item.setOnClickListener(v -> navigate(id));
        return item;
    }

    private void updateBottomNav() {
        if (bottomNav == null) return;

        for (int i = 0; i < bottomNav.getChildCount(); i++) {
            View child = bottomNav.getChildAt(i);
            if (!(child instanceof LinearLayout)) continue;

            String id = String.valueOf(child.getTag());
            boolean selected = id.equals(selectedScreen);
            LinearLayout item = (LinearLayout) child;
            item.setSelected(selected);
            item.setContentDescription(labelForScreen(id) + (selected ? ", selected" : ""));
            ImageView icon = (ImageView) item.getChildAt(0);
            TextView caption = (TextView) item.getChildAt(1);

            icon.setColorFilter(selected ? ACCENT : MUTED);
            caption.setTextColor(selected ? TEXT : MUTED);
            item.setBackground(ripple(
                    selected ? ACCENT_BG : Color.TRANSPARENT,
                    blend(ACCENT_BG, BG, 0.32f),
                    selected ? ACCENT : Color.TRANSPARENT,
                    Math.max(10, SMALL_RADIUS)
            ));
            if (reducedMotion) {
                item.setScaleX(1f);
                item.setScaleY(1f);
            } else {
                item.animate()
                        .scaleX(selected ? 1.03f : 1f)
                        .scaleY(selected ? 1.03f : 1f)
                        .setDuration(170)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            }
        }
    }

    private String labelForScreen(String id) {
        switch (id) {
            case "week": return "Week";
            case "expenses": return "Money";
            case "campus": return "Campus";
            case "settings": return "Settings";
            default: return "Home";
        }
    }

    private void navigate(String screen) {
        if (root == null) return;
        String previousScreen = selectedScreen;
        boolean sameTab = screen.equals(previousScreen) && contentHost != null && contentHost.getChildCount() > 0;
        if (sameTab) {
            hapticTick(bottomNav);
            return;
        }
        selectedScreen = screen;
        if ("week".equals(screen)) {
            String today = todayName();
            if (weekSelectedDay == null || weekSelectedDay.isEmpty()) {
                weekSelectedDay = today.isEmpty() ? "Monday" : today;
            }
        }

        if ("home".equals(screen)) {
            lastHomeScheduleSignature = "";
            buildHomeScreen();
        } else if ("week".equals(screen)) {
            lastWeekScheduleSignature = "";
            buildWeekScreen();
        } else if ("expenses".equals(screen)) {
            buildExpensesScreen();
        } else if ("campus".equals(screen)) {
            campusSelectedDate = LocalDate.now(zone);
            buildCampusScreen();
        } else {
            buildSettingsScreen();
        }

        updateBottomNav();
        boolean forward = screenIndex(screen) >= lastScreenIndex;
        animateScreenTransition(contentHost, forward);
        lastScreenIndex = screenIndex(screen);
        refreshLiveUi();
    }

    private void completeOnboardingIntoApp() {
        inOnboarding = false;
        onboardingStep = 0;
        onboardingCollegeExpanded = false;
        zone = CollegeCatalog.CUSTOM.equals(getCollegeId())
                ? CustomTimetableStore.zone(preferences) : ZoneId.of("Asia/Kolkata");
        weekSelectedDay = todayNameOrMonday();
        selectedScreen = "home";
        NotificationScheduler.scheduleUpcoming(this);
        NextClassWidgetProvider.refreshAll(this);
        LiveStatusReceiver.updateNow(this);
        hideKeyboard();
        openApp();
    }

    private String firstNameOf(String fullName) {
        if (fullName == null) return "";
        String trimmed = fullName.trim();
        if (trimmed.isEmpty()) return "";
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    private void animateOnboardingStep(View view, int direction) {
        if (view == null) return;
        if (reducedMotion) {
            view.setAlpha(1f);
            view.setTranslationX(0f);
            view.setTranslationY(0f);
            return;
        }
        view.setAlpha(0f);
        view.setTranslationX(direction * dp(22));
        view.setTranslationY(direction == 0 ? dp(10) : 0f);
        view.animate()
                .alpha(1f)
                .translationX(0f)
                .translationY(0f)
                .setDuration(300)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private LinearLayout buildOnboardingHeader(int step, Runnable onBack) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(14), dp(20), dp(8));

        if (onBack != null) {
            FrameLayout backButton = new FrameLayout(this);
            backButton.setBackground(ripple(SURFACE, SURFACE_2, BORDER, 16));
            backButton.setClickable(true);
            backButton.setFocusable(true);
            backButton.setContentDescription("Back");
            ImageView arrow = new ImageView(this);
            arrow.setImageResource(R.drawable.ic_arrow_back);
            arrow.setColorFilter(TEXT);
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams arrowParams = new FrameLayout.LayoutParams(dp(18), dp(18));
            arrowParams.gravity = Gravity.CENTER;
            backButton.addView(arrow, arrowParams);
            backButton.setOnClickListener(v -> {
                tap(v);
                onBack.run();
            });
            installPressAnimation(backButton);
            LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(dp(44), dp(44));
            backParams.setMargins(0, 0, dp(12), 0);
            header.addView(backButton, backParams);
        } else {
            ImageView miniLogo = new ImageView(this);
            miniLogo.setImageResource(R.drawable.ic_nextbell_logo);
            miniLogo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            miniLogo.setContentDescription("NextBell logo");
            LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(dp(34), dp(34));
            logoParams.setMargins(0, 0, dp(12), 0);
            header.addView(miniLogo, logoParams);
        }

        LinearLayout bars = new LinearLayout(this);
        bars.setOrientation(LinearLayout.HORIZONTAL);
        bars.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 2; i++) {
            View seg = new View(this);
            seg.setBackground(round(i <= step ? ACCENT : BORDER, Color.TRANSPARENT, 99));
            LinearLayout.LayoutParams segParams = new LinearLayout.LayoutParams(0, dp(4), 1f);
            if (i > 0) segParams.setMargins(dp(6), 0, 0, 0);
            bars.addView(seg, segParams);
        }
        header.addView(bars, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView stepLabel = text((step + 1) + " / 2", 11, MUTED);
        stepLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        stepLabel.setLetterSpacing(0.06f);
        stepLabel.setPadding(dp(14), 0, 0, 0);
        header.addView(stepLabel);

        return header;
    }

    private void showSetupScreen() {
        inOnboarding = true;
        if (onboardingStep == 1) {
            showSetupTimetableStep(false);
        } else {
            onboardingStep = 0;
            showSetupNameStep(false);
        }
    }

    private void showSetupNameStep(boolean animateForward) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(BG);

        outer.addView(buildOnboardingHeader(0, null), new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(BG);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        body.setPadding(dp(24), dp(12), dp(24), dp(24));

        FrameLayout emblemFrame = new FrameLayout(this);
        emblemFrame.setBackground(round(ACCENT_BG, blend(ACCENT, BORDER, 0.45f), 20));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_nextbell_logo);
        logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams emblemLogoParams = new FrameLayout.LayoutParams(dp(42), dp(42));
        emblemLogoParams.gravity = Gravity.CENTER;
        emblemFrame.addView(logo, emblemLogoParams);
        LinearLayout.LayoutParams emblemParams = new LinearLayout.LayoutParams(dp(64), dp(64));
        emblemParams.setMargins(0, 0, 0, dp(24));
        body.addView(emblemFrame, emblemParams);

        TextView eyebrow = sectionLabel("WELCOME TO NEXTBELL");
        eyebrow.setTextColor(ACCENT);
        eyebrow.setTextSize(10);
        eyebrow.setLetterSpacing(0.14f);
        body.addView(eyebrow);

        TextView title = text("What should we\ncall you?", 34, TEXT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setLetterSpacing(-0.025f);
        title.setLineSpacing(0f, 1.08f);
        title.setPadding(0, dp(10), 0, 0);
        body.addView(title);

        TextView subtitle = text(
                "Your classes, campus attendance, and daily spending — built calmly around your day.",
                14, MUTED);
        subtitle.setLineSpacing(0f, 1.28f);
        subtitle.setPadding(0, dp(12), 0, dp(34));
        body.addView(subtitle);

        TextView fieldCaption = sectionLabel("FIRST NAME OR FULL NAME");
        fieldCaption.setLetterSpacing(0.11f);
        fieldCaption.setPadding(0, 0, 0, dp(8));
        body.addView(fieldCaption);

        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameInput.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        nameInput.setAutofillHints(View.AUTOFILL_HINT_NAME);
        nameInput.setTextSize(26);
        nameInput.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        nameInput.setTextColor(TEXT);
        nameInput.setHintTextColor(SUBTLE);
        nameInput.setHint("Your name");
        nameInput.setBackground(null);
        nameInput.setPadding(0, dp(10), 0, dp(12));
        nameInput.setMinimumHeight(dp(54));
        if (!onboardingName.isEmpty()) {
            nameInput.setText(onboardingName);
            nameInput.setSelection(onboardingName.length());
        }
        body.addView(nameInput, new LinearLayout.LayoutParams(-1, -2));

        View underline = new View(this);
        underline.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams underlineParams = new LinearLayout.LayoutParams(-1, dp(2));
        body.addView(underline, underlineParams);

        TextView feedback = text("", 13, ACCENT);
        feedback.setPadding(0, dp(12), 0, 0);
        feedback.setMinHeight(dp(34));
        body.addView(feedback);

        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        outer.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(dp(24), dp(8), dp(24), dp(22));
        footer.setBackgroundColor(BG);

        TextView continueButton = text("Continue", 14, MUTED);
        continueButton.setGravity(Gravity.CENTER);
        continueButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        continueButton.setLetterSpacing(0.02f);
        continueButton.setMinHeight(dp(54));
        continueButton.setClickable(true);
        continueButton.setFocusable(true);
        continueButton.setContentDescription("Continue to timetable setup");
        installPressAnimation(continueButton);
        footer.addView(continueButton, new LinearLayout.LayoutParams(-1, dp(54)));

        TextView privacy = text(
                "Stored privately on this phone · Optional cloud sync anytime",
                10, MUTED);
        privacy.setGravity(Gravity.CENTER);
        privacy.setPadding(0, dp(12), 0, 0);
        footer.addView(privacy);

        outer.addView(footer, new LinearLayout.LayoutParams(-1, -2));

        Runnable updateNameUi = () -> {
            String value = nameInput.getText().toString().trim();
            boolean ready = !value.isEmpty();
            if (ready) {
                String first = firstNameOf(value);
                feedback.setText("Nice to meet you, " + first + ".");
                feedback.setTextColor(ACCENT);
                continueButton.setTextColor(BG);
                continueButton.setBackground(ripple(
                        ACCENT, blend(ACCENT, BG, 0.16f), ACCENT, 18));
            } else {
                feedback.setText("");
                continueButton.setTextColor(MUTED);
                continueButton.setBackground(ripple(
                        SURFACE_2, blend(SURFACE_2, BG, 0.12f), BORDER, 18));
            }
        };

        nameInput.setOnFocusChangeListener((v, hasFocus) ->
                underline.setBackgroundColor(hasFocus ? ACCENT : BORDER));

        nameInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updateNameUi.run();
            }
        });

        Runnable proceed = () -> {
            String entered = nameInput.getText().toString().trim();
            if (entered.isEmpty()) {
                feedback.setText("Enter your name to continue.");
                feedback.setTextColor(Color.rgb(255, 165, 128));
                underline.setBackgroundColor(Color.rgb(255, 165, 128));
                hapticReject(nameInput);
                shake(nameInput);
                nameInput.requestFocus();
                return;
            }
            hapticConfirm(continueButton);
            onboardingName = entered;
            preferences.edit().putString(KEY_NAME, entered).apply();
            hideKeyboard();
            onboardingStep = 1;
            showSetupTimetableStep(true);
        };

        nameInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_NEXT || actionId == EditorInfo.IME_ACTION_DONE) {
                proceed.run();
                return true;
            }
            return false;
        });

        continueButton.setOnClickListener(v -> {
            tap(v);
            proceed.run();
        });

        updateNameUi.run();

        applySystemBarInsets(outer);
        setContentView(outer);
        outer.requestApplyInsets();
        animateOnboardingStep(body, animateForward ? 1 : 0);
        if (!reducedMotion) {
            emblemFrame.setScaleX(0.9f);
            emblemFrame.setScaleY(0.9f);
            emblemFrame.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(420)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
        if (onboardingName.isEmpty()) {
            nameInput.post(() -> {
                nameInput.requestFocus();
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(nameInput, InputMethodManager.SHOW_IMPLICIT);
            });
        }
    }

    private LinearLayout buildTimetableOptionCard(
            int iconRes, int iconTint, int iconBg,
            String badgeText, String titleText, String descText,
            boolean highlighted, Runnable onClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(ripple(
                SURFACE,
                blend(SURFACE_2, BG, 0.14f),
                highlighted ? blend(iconTint, BORDER, 0.45f) : BORDER,
                22));
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(titleText + ". " + descText);
        installPressAnimation(card);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout iconBadge = new FrameLayout(this);
        iconBadge.setBackground(round(iconBg, Color.TRANSPARENT, 14));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(iconTint);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(dp(22), dp(22));
        iconParams.gravity = Gravity.CENTER;
        iconBadge.addView(icon, iconParams);
        topRow.addView(iconBadge, new LinearLayout.LayoutParams(dp(46), dp(46)));

        topRow.addView(spacer(0, 1), new LinearLayout.LayoutParams(0, 1, 1f));

        if (badgeText != null && !badgeText.isEmpty()) {
            TextView badge = text(badgeText, 9, iconTint);
            badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            badge.setLetterSpacing(0.08f);
            badge.setPadding(dp(10), dp(5), dp(10), dp(5));
            badge.setBackground(round(iconBg, Color.TRANSPARENT, 99));
            topRow.addView(badge);
        }

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        chevron.setColorFilter(MUTED);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams chevParams = new LinearLayout.LayoutParams(dp(20), dp(20));
        chevParams.setMargins(dp(8), 0, 0, 0);
        topRow.addView(chevron, chevParams);

        card.addView(topRow, new LinearLayout.LayoutParams(-1, -2));

        TextView cardTitle = text(titleText, 17, TEXT);
        cardTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        cardTitle.setPadding(0, dp(14), 0, 0);
        card.addView(cardTitle);

        TextView cardDesc = text(descText, 12, MUTED);
        cardDesc.setLineSpacing(0f, 1.28f);
        cardDesc.setPadding(0, dp(5), 0, 0);
        card.addView(cardDesc);

        card.setOnClickListener(v -> {
            tap(v);
            onClick.run();
        });
        return card;
    }

    private void showSetupTimetableStep(boolean animateForward) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(BG);

        outer.addView(buildOnboardingHeader(1, () -> {
            onboardingCollegeExpanded = false;
            onboardingStep = 0;
            showSetupNameStep(false);
        }), new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(14), dp(22), dp(32));

        String displayFirst = firstNameOf(onboardingName.isEmpty() ? getName() : onboardingName);
        TextView eyebrow = sectionLabel("TIMETABLE SETUP");
        eyebrow.setTextColor(ACCENT);
        eyebrow.setTextSize(10);
        eyebrow.setLetterSpacing(0.14f);
        page.addView(eyebrow);

        TextView title = text(
                displayFirst.isEmpty()
                        ? "Set up your\ntimetable"
                        : "Great to meet you,\n" + displayFirst + ".",
                30, TEXT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setLetterSpacing(-0.02f);
        title.setLineSpacing(0f, 1.1f);
        title.setPadding(0, dp(8), 0, 0);
        page.addView(title);

        TextView subtitle = text(
                "Upload your own schedule with Gemini AI, or choose a built-in college timetable.",
                13, MUTED);
        subtitle.setLineSpacing(0f, 1.28f);
        subtitle.setPadding(0, dp(10), 0, dp(22));
        page.addView(subtitle);

        final boolean hasSavedCustom = CustomTimetableStore.hasEntries(preferences);
        if (hasSavedCustom) {
            LinearLayout savedCard = buildTimetableOptionCard(
                    R.drawable.ic_calendar,
                    ACCENT,
                    ACCENT_BG,
                    "SAVED",
                    "Use my imported timetable",
                    "You already have a custom timetable saved on this phone. Continue straight into NextBell.",
                    true,
                    () -> {
                        preferences.edit()
                                .putString(KEY_NAME, onboardingName.isEmpty() ? getName() : onboardingName)
                                .putString(KEY_COLLEGE_ID, CollegeCatalog.CUSTOM)
                                .apply();
                        completeOnboardingIntoApp();
                    });
            LinearLayout.LayoutParams savedParams = new LinearLayout.LayoutParams(-1, -2);
            savedParams.setMargins(0, 0, 0, dp(12));
            page.addView(savedCard, savedParams);
        }

        LinearLayout uploadCard = buildTimetableOptionCard(
                R.drawable.ic_upload,
                ACCENT,
                ACCENT_BG,
                "AI SCAN",
                "Upload or scan timetable",
                "Snap a photo, scan a PDF, or import CSV. Gemini organizes your classes, rooms, and batches.",
                !hasSavedCustom && !onboardingCollegeExpanded,
                () -> {
                    String safeName = onboardingName.isEmpty() ? getName() : onboardingName;
                    preferences.edit().putString(KEY_NAME, safeName).apply();
                    Intent intent = new Intent(this, CustomTimetableActivity.class);
                    intent.putExtra("from_onboarding", true);
                    onboardingTimetableLauncher.launch(intent);
                });
        LinearLayout.LayoutParams uploadParams = new LinearLayout.LayoutParams(-1, -2);
        uploadParams.setMargins(0, 0, 0, dp(12));
        page.addView(uploadCard, uploadParams);

        LinearLayout collegePanel = cardColumn();
        collegePanel.setPadding(dp(18), dp(18), dp(18), dp(18));
        collegePanel.setVisibility(onboardingCollegeExpanded ? View.VISIBLE : View.GONE);

        LinearLayout selectCollegeCard = buildTimetableOptionCard(
                R.drawable.ic_college,
                ACCENT_2,
                blend(ACCENT_2, BG, 0.80f),
                "OFFICIAL",
                "Select college timetable",
                "Instant pre-loaded schedules for NMIET and DY Patil Pimpri, filtered by division and roll number.",
                onboardingCollegeExpanded,
                () -> {
                    onboardingCollegeExpanded = !onboardingCollegeExpanded;
                    collegePanel.setVisibility(onboardingCollegeExpanded ? View.VISIBLE : View.GONE);
                    if (onboardingCollegeExpanded) {
                        animateOnboardingStep(collegePanel, 0);
                        scroll.post(() -> scroll.smoothScrollTo(0, collegePanel.getTop()));
                    }
                });
        LinearLayout.LayoutParams selectParams = new LinearLayout.LayoutParams(-1, -2);
        selectParams.setMargins(0, 0, 0, dp(12));
        page.addView(selectCollegeCard, selectParams);

        final String[] selectedCollege = {""};
        final String[] selectedDivision = {""};
        final String[] selectedGroup = {""};

        collegePanel.addView(sectionLabel("YOUR COLLEGE"), sectionParams(0, 8));
        LinearLayout collegeChoices = new LinearLayout(this);
        collegeChoices.setOrientation(LinearLayout.VERTICAL);
        collegePanel.addView(collegeChoices);

        TextView selectedCollegeLabel = text("Select the institution where you study.", 10, MUTED);
        selectedCollegeLabel.setPadding(dp(2), dp(8), dp(2), dp(14));
        collegePanel.addView(selectedCollegeLabel);

        collegePanel.addView(sectionLabel("YOUR DIVISION"), sectionParams(0, 7));
        LinearLayout divisionChoices = new LinearLayout(this);
        divisionChoices.setOrientation(LinearLayout.VERTICAL);
        collegePanel.addView(divisionChoices);

        TextView rollLabel = sectionLabel("ROLL NUMBER");
        collegePanel.addView(rollLabel, sectionParams(0, 14));
        EditText rollInput = field("Enter your roll number", true);
        rollInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        collegePanel.addView(rollInput, fieldParams());

        TextView groupLabel = sectionLabel("YOUR PRACTICAL GROUP");
        groupLabel.setPadding(0, dp(15), 0, dp(5));
        collegePanel.addView(groupLabel);
        LinearLayout groupChoices = new LinearLayout(this);
        groupChoices.setOrientation(LinearLayout.HORIZONTAL);
        collegePanel.addView(groupChoices);

        TextView groupHint = text(
                "Choose the practical group shown on your D. Y. Patil batch notice (for example A1 or A2).",
                10, MUTED);
        groupHint.setPadding(0, dp(6), 0, dp(10));
        collegePanel.addView(groupHint);

        Runnable refreshAcademicChoices = () -> {
            selectedCollegeLabel.setText(selectedCollege[0].isEmpty()
                    ? "Select the institution where you study."
                    : CollegeCatalog.name(selectedCollege[0]));
            selectedCollegeLabel.setTextColor(selectedCollege[0].isEmpty() ? MUTED : ACCENT);

            populateDivisionGrid(divisionChoices, selectedCollege[0], selectedDivision, () -> {
                selectedGroup[0] = "";
                populatePracticalGroupGrid(groupChoices, selectedCollege[0],
                        selectedDivision[0], selectedGroup);
            });

            boolean needsGroup = CollegeCatalog.DYPIT.equals(selectedCollege[0]);
            groupLabel.setVisibility(needsGroup ? View.VISIBLE : View.GONE);
            groupChoices.setVisibility(needsGroup ? View.VISIBLE : View.GONE);
            groupHint.setVisibility(needsGroup ? View.VISIBLE : View.GONE);
            if (needsGroup) {
                populatePracticalGroupGrid(groupChoices, selectedCollege[0],
                        selectedDivision[0], selectedGroup);
            } else {
                selectedGroup[0] = "";
            }
        };

        populateCollegeChoices(collegeChoices, selectedCollege, () -> {
            selectedDivision[0] = "";
            selectedGroup[0] = "";
            refreshAcademicChoices.run();
        });
        refreshAcademicChoices.run();

        TextView createButton = text("Open my timetable", 14, BG);
        createButton.setGravity(Gravity.CENTER);
        createButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        createButton.setLetterSpacing(0.02f);
        createButton.setMinHeight(dp(52));
        createButton.setBackground(ripple(ACCENT, blend(ACCENT, BG, 0.16f), ACCENT, 18));
        createButton.setClickable(true);
        createButton.setFocusable(true);
        installPressAnimation(createButton);
        LinearLayout.LayoutParams createParams = new LinearLayout.LayoutParams(-1, dp(52));
        createParams.setMargins(0, dp(18), 0, 0);
        collegePanel.addView(createButton, createParams);

        Runnable submitCollege = () -> {
            String safeName = onboardingName.isEmpty() ? getName() : onboardingName;
            String raw = rollInput.getText().toString().trim();

            if (safeName.isEmpty()) {
                onboardingStep = 0;
                showSetupNameStep(false);
                return;
            }
            if (selectedCollege[0].isEmpty()) {
                Toast.makeText(this, "Choose your college first.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (selectedDivision[0].isEmpty()) {
                Toast.makeText(this, "Select your division.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (CollegeCatalog.DYPIT.equals(selectedCollege[0]) && selectedGroup[0].isEmpty()) {
                Toast.makeText(this, "Choose the practical group printed on your timetable.",
                        Toast.LENGTH_LONG).show();
                groupHint.setTextColor(Color.rgb(255, 165, 128));
                return;
            }
            try {
                int roll = Integer.parseInt(raw);
                if (!CollegeScheduleData.isValidRoll(
                        selectedCollege[0], selectedDivision[0], roll)) {
                    rollInput.setError("Enter a valid roll number for this division.");
                    rollInput.requestFocus();
                    return;
                }
                String group = CollegeCatalog.DYPIT.equals(selectedCollege[0])
                        ? selectedGroup[0]
                        : CollegeScheduleData.batchForRoll(
                                selectedCollege[0], selectedDivision[0], roll);
                saveProfile(safeName, roll, selectedDivision[0], selectedCollege[0], group);
                completeOnboardingIntoApp();
            } catch (NumberFormatException e) {
                rollInput.setError("Enter your roll number.");
                rollInput.requestFocus();
            }
        };

        rollInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitCollege.run();
                return true;
            }
            return false;
        });

        createButton.setOnClickListener(v -> {
            tap(v);
            submitCollege.run();
        });

        page.addView(collegePanel, new LinearLayout.LayoutParams(-1, -2));

        TextView note = text(
                "You can switch colleges or upload a new timetable anytime in Settings.",
                10, MUTED);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(8), dp(18), dp(8), 0);
        page.addView(note);

        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));
        outer.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        applySystemBarInsets(outer);
        setContentView(outer);
        outer.requestApplyInsets();
        animateOnboardingStep(page, animateForward ? 1 : -1);
    }

    private void buildHomeScreen() {
        lastHeroState = "";
        LinearLayout page = scrollPage();

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleBlock = new LinearLayout(this);
        titleBlock.setOrientation(LinearLayout.VERTICAL);
        top.addView(titleBlock, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView eyebrow = sectionLabel("YOUR DAY");
        eyebrow.setTextColor(ACCENT);
        titleBlock.addView(eyebrow);

        TextView brand = text("NextBell", themeHeadingSize(), TEXT);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setPadding(0, dp(3), 0, 0);
        titleBlock.addView(brand);

        greetingText = text(
                greetingForHour(ZonedDateTime.now(zone).getHour()) + ", " + getName(),
                12,
                MUTED
        );
        greetingText.setPadding(0, dp(4), 0, 0);
        titleBlock.addView(greetingText);

        LinearLayout clockBlock = new LinearLayout(this);
        clockBlock.setOrientation(LinearLayout.VERTICAL);
        clockBlock.setGravity(Gravity.END);

        liveClock = text("--:--", 15, TEXT);
        liveClock.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        liveClock.setGravity(Gravity.END);
        clockBlock.addView(liveClock);

        liveDate = text("--", 9, MUTED);
        liveDate.setGravity(Gravity.END);
        liveDate.setPadding(0, dp(3), 0, 0);
        clockBlock.addView(liveDate);

        TextView avatar = avatarText();
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(dp(46), dp(46));
        avatarParams.setMargins(dp(11), 0, 0, 0);
        top.addView(clockBlock);
        top.addView(avatar, avatarParams);
        page.addView(top);

        LinearLayout profileRow = new LinearLayout(this);
        profileRow.setGravity(Gravity.CENTER_VERTICAL);

        profileBadge = text(getStudentGroupLabel(), 10, ACCENT);
        profileBadge.setGravity(Gravity.CENTER);
        profileBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        profileBadge.setPadding(dp(13), dp(7), dp(13), dp(7));
        profileBadge.setBackground(ripple(ACCENT_BG, blend(ACCENT_BG, BG, 0.35f), Color.TRANSPARENT, 999));
        profileBadge.setClickable(true);
        installPressAnimation(profileBadge);
        profileBadge.setOnClickListener(v -> navigate("settings"));
        profileRow.addView(profileBadge);

        TextView localTag = text("●  LOCAL TIME", 8, SUBTLE);
        localTag.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        localTag.setLetterSpacing(0.08f);
        localTag.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams localTagParams = new LinearLayout.LayoutParams(0, -2, 1f);
        profileRow.addView(localTag, localTagParams);

        LinearLayout.LayoutParams profileParams = new LinearLayout.LayoutParams(-1, -2);
        profileParams.setMargins(0, dp(13), 0, dp(17));
        page.addView(profileRow, profileParams);

        homeHero = new LinearLayout(this);
        homeHero.setOrientation(LinearLayout.VERTICAL);
        homeHero.setPadding(dp(19), dp(18), dp(19), dp(18));
        homeHero.setElevation(dp(CARD_ELEVATION + 1));
        homeHero.setBackground(glassGradient(SURFACE, SURFACE_2, BORDER, CARD_RADIUS,
                GradientDrawable.Orientation.TL_BR));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        heroPulseDot = new View(this);
        heroPulseDot.setBackground(round(ACCENT, Color.TRANSPARENT, 999));
        heroTop.addView(heroPulseDot, new LinearLayout.LayoutParams(dp(9), dp(9)));

        heroLabel = sectionLabel("NEXT CLASS");
        heroLabel.setTextColor(ACCENT);
        heroLabel.setPadding(dp(8), 0, 0, 0);
        heroTop.addView(heroLabel, new LinearLayout.LayoutParams(0, -2, 1f));

        heroTimeRange = text("—", 10, MUTED);
        heroTimeRange.setGravity(Gravity.END);
        heroTimeRange.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        heroTop.addView(heroTimeRange);
        homeHero.addView(heroTop);

        heroSubject = text("Loading…", 27, TEXT);
        heroSubject.setTypeface(Typeface.DEFAULT_BOLD);
        heroSubject.setPadding(0, dp(10), 0, 0);
        heroSubject.setMaxLines(2);
        homeHero.addView(heroSubject);

        heroMeta = text("", 11, MUTED);
        heroMeta.setPadding(0, dp(6), 0, 0);
        homeHero.addView(heroMeta);

        LinearLayout locationRow = new LinearLayout(this);
        locationRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams locationParams = new LinearLayout.LayoutParams(-1, dp(56));
        locationParams.setMargins(0, dp(14), 0, 0);

        heroRoomText = metricText("ROOM", "—", TEXT);
        heroRoomText.setBackground(round(SURFACE_2, Color.TRANSPARENT, SMALL_RADIUS));
        locationRow.addView(heroRoomText, new LinearLayout.LayoutParams(0, -1, 1f));

        heroWingText = metricText("WING", "—", ACCENT);
        heroWingText.setBackground(round(ACCENT_BG, Color.TRANSPARENT, SMALL_RADIUS));
        LinearLayout.LayoutParams wingParams = new LinearLayout.LayoutParams(0, -1, 1f);
        wingParams.setMargins(dp(8), 0, 0, 0);
        locationRow.addView(heroWingText, wingParams);
        homeHero.addView(locationRow, locationParams);

        LinearLayout countdownRow = new LinearLayout(this);
        countdownRow.setGravity(Gravity.BOTTOM | Gravity.CENTER_VERTICAL);
        countdownRow.setPadding(0, dp(17), 0, 0);

        heroCountdown = text("--:--", 38, TEXT);
        heroCountdown.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        countdownRow.addView(heroCountdown, new LinearLayout.LayoutParams(0, -2, 1f));

        heroCountdownLabel = text("until it starts", 10, MUTED);
        heroCountdownLabel.setGravity(Gravity.END | Gravity.BOTTOM);
        heroCountdownLabel.setPadding(0, 0, 0, dp(3));
        countdownRow.addView(heroCountdownLabel);
        homeHero.addView(countdownRow);

        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, -2);
        heroParams.setMargins(0, 0, 0, dp(15));
        page.addView(homeHero, heroParams);

        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView todayButton = actionButton("TODAY", true);
        quickRow.addView(todayButton, new LinearLayout.LayoutParams(dp(88), dp(40)));
        todayButton.setOnClickListener(v -> {
            tap(v);
            navigate("home");
        });

        TextView weekButton = actionButton("VIEW WEEK  →", false);
        LinearLayout.LayoutParams weekParams = new LinearLayout.LayoutParams(0, dp(40), 1f);
        weekParams.setMargins(dp(9), 0, 0, 0);
        quickRow.addView(weekButton, weekParams);
        weekButton.setOnClickListener(v -> {
            tap(v);
            navigate("week");
        });

        TextView aiAction = actionButton("ASK AI", false);
        LinearLayout.LayoutParams aiParams = new LinearLayout.LayoutParams(dp(76), dp(40));
        aiParams.setMargins(dp(9), 0, 0, 0);
        quickRow.addView(aiAction, aiParams);
        aiAction.setOnClickListener(v -> {
            tap(v);
            startActivity(new Intent(this, NextBellAiActivity.class));
        });

        LinearLayout.LayoutParams quickParams = new LinearLayout.LayoutParams(-1, -2);
        quickParams.setMargins(0, 0, 0, dp(19));
        page.addView(quickRow, quickParams);

        LinearLayout sectionHeader = new LinearLayout(this);
        sectionHeader.setGravity(Gravity.CENTER_VERTICAL);

        homeDayLabel = text("TODAY", 14, TEXT);
        homeDayLabel.setTypeface(Typeface.DEFAULT_BOLD);
        sectionHeader.addView(homeDayLabel, new LinearLayout.LayoutParams(0, -2, 1f));

        homeSummary = text("", 9, MUTED);
        sectionHeader.addView(homeSummary);
        page.addView(sectionHeader);

        TextView helper = text("Classes and breaks, in order.", 10, MUTED);
        helper.setPadding(0, dp(4), 0, dp(12));
        page.addView(helper);

        homeSchedule = new LinearLayout(this);
        homeSchedule.setOrientation(LinearLayout.VERTICAL);
        page.addView(homeSchedule);

        addBottomSpace(page);
    }

    private void buildWeekScreen() {
        LinearLayout page = scrollPage();

        TextView eyebrow = sectionLabel("TIMETABLE");
        eyebrow.setTextColor(ACCENT);
        page.addView(eyebrow);

        TextView title = text("Your week", themeHeadingSize(), TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(5), 0, 0);
        page.addView(title);

        TextView subtitle = text(getStudentGroupLabel(), 11, MUTED);
        subtitle.setPadding(0, dp(5), 0, dp(17));
        page.addView(subtitle);

        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout dayRow = new LinearLayout(this);
        dayRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] scheduleDays = CollegeScheduleData.days(getCollegeId());
        for (int i = 0; i < scheduleDays.length; i++) {
            String day = scheduleDays[i];
            dayRow.addView(dayChip(day), new LinearLayout.LayoutParams(dp(78), dp(56)));
            if (i < scheduleDays.length - 1) dayRow.addView(spacer(dp(8), 1));
        }

        scroller.addView(dayRow);
        LinearLayout.LayoutParams scrollerParams = new LinearLayout.LayoutParams(-1, dp(56));
        scrollerParams.setMargins(0, 0, 0, dp(18));
        page.addView(scroller, scrollerParams);

        LinearLayout selectedHeader = new LinearLayout(this);
        selectedHeader.setGravity(Gravity.CENTER_VERTICAL);

        weekDayTitle = text(weekSelectedDay.toUpperCase(Locale.ENGLISH), 13, TEXT);
        weekDayTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        weekDayTitle.setLetterSpacing(0.06f);
        selectedHeader.addView(weekDayTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        List<TimetableData.ClassItem> selectedEntries = CollegeScheduleData.forDay(
                getCollegeId(), getDivision(), getRollNumber(), getBatch(),
                weekSelectedDay, LocalDate.now(zone));
        String range = "NO CLASSES";
        if (!selectedEntries.isEmpty()) {
            String first = selectedEntries.get(0).start;
            String last = selectedEntries.get(selectedEntries.size() - 1).end;
            range = formatTime(first) + " – " + formatTime(last);
        }
        TextView hours = text(range, 9, MUTED);
        hours.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        selectedHeader.addView(hours);
        page.addView(selectedHeader);

        TextView helper = text("Select a day to see class times, rooms and faculty.", 10, MUTED);
        helper.setPadding(0, dp(4), 0, dp(12));
        page.addView(helper);

        weekSchedule = new LinearLayout(this);
        weekSchedule.setOrientation(LinearLayout.VERTICAL);
        page.addView(weekSchedule);

        addBottomSpace(page);
        updateWeekDayChips(dayRow);
        refreshWeekSchedule();
    }

    private void buildCampusScreen() {
        CampusCloudRepository.prepareLocalRecordsForCurrentUser(this, preferences);
        LocalDate selectedDate = campusSelectedDate == null ? LocalDate.now(zone) : campusSelectedDate;
        LinearLayout page = scrollPage();
        TextView eyebrow = sectionLabel("YOUR CAMPUS");
        eyebrow.setTextColor(ACCENT);
        page.addView(eyebrow);

        TextView title = text("Attendance & feedback", themeHeadingSize(), TEXT);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setPadding(0, dp(5), 0, 0);
        page.addView(title);
        TextView subtitle = text("A clear record of every lecture, with a voice in how learning improves.",
                11, MUTED);
        subtitle.setPadding(0, dp(5), 0, dp(16));
        page.addView(subtitle);

        LinearLayout cloudCard = cardColumn();
        cloudCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        TextView cloudEyebrow = sectionLabel("CAMPUS ACCOUNT");
        cloudEyebrow.setTextColor(ACCENT);
        cloudCard.addView(cloudEyebrow);
        campusCloudStatus = text("Checking your college connection…", 10, MUTED);
        campusCloudStatus.setPadding(0, dp(5), 0, dp(10));
        cloudCard.addView(campusCloudStatus);
        campusCloudAction = actionButton(
                CampusCloudRepository.hasSignedInUser(this) ? "REQUEST COLLEGE ACCESS" : "CONNECT ACCOUNT",
                false);
        cloudCard.addView(campusCloudAction, new LinearLayout.LayoutParams(-1, dp(42)));
        campusCloudAction.setOnClickListener(v -> {
            tap(v);
            if (CampusCloudRepository.hasSignedInUser(this)) {
                CampusCloudRepository.requestAccess(this, preferences, (success, message) -> {
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    CampusCloudRepository.checkAccess(this, preferences, (status, active) -> {
                        if (campusCloudStatus != null && "campus".equals(selectedScreen)) {
                            campusCloudStatus.setText(status);
                            if (campusCloudAction != null) {
                                campusCloudAction.setText(active ? "CAMPUS CONNECTED"
                                        : status.contains("submitted") ? "REQUEST SUBMITTED" : "REQUEST ACCESS");
                                campusCloudAction.setEnabled(!active && !status.contains("submitted"));
                            }
                        }
                    });
                });
            } else {
                showFirebaseSyncDialog();
            }
        });
        TextView privacyHint = text(
                "Your records stay on this device until your college activates your student account. "
                        + "Attendance is self-reported for this pilot; classroom verification is not enabled.",
                8, MUTED);
        privacyHint.setPadding(0, dp(8), 0, 0);
        cloudCard.addView(privacyHint);
        page.addView(cloudCard, sectionParams(0, 17));

        CampusCloudRepository.checkAccess(this, preferences, (status, active) -> {
            if (campusCloudStatus != null && "campus".equals(selectedScreen)) {
                campusCloudStatus.setText(status);
                if (campusCloudAction != null) {
                    campusCloudAction.setText(active ? "CAMPUS CONNECTED"
                            : !CampusCloudRepository.hasSignedInUser(this)
                                    ? "CONNECT ACCOUNT"
                                    : status.contains("submitted") ? "REQUEST SUBMITTED" : "REQUEST ACCESS");
                    campusCloudAction.setEnabled(!active && !status.contains("submitted"));
                }
            }
        });
        CampusCloudRepository.syncPending(this, preferences);

        List<CampusAttendanceStore.AttendanceRecord> allAttendance =
                CampusAttendanceStore.loadAttendance(preferences);
        int recorded = 0;
        int presentCount = 0;
        for (CampusAttendanceStore.AttendanceRecord record : allAttendance) {
            if (!getCollegeId().equals(record.session.institutionId)) continue;
            recorded++;
            if (CampusAttendanceStore.PRESENT.equals(record.status)) presentCount++;
        }
        int percentage = recorded == 0 ? 0 : Math.round(presentCount * 100f / recorded);

        LinearLayout summary = cardColumn();
        summary.setPadding(dp(17), dp(16), dp(17), dp(16));
        TextView summaryLabel = sectionLabel("YOUR ATTENDANCE");
        summaryLabel.setTextColor(ACCENT);
        summary.addView(summaryLabel);
        LinearLayout metricRow = new LinearLayout(this);
        metricRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout metricCopy = new LinearLayout(this);
        metricCopy.setOrientation(LinearLayout.VERTICAL);
        TextView rate = text(recorded == 0 ? "—" : percentage + "%", 34, TEXT);
        rate.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        metricCopy.addView(rate);
        TextView metricHint = text(recorded == 0
                ? "Your record begins with your first lecture."
                : presentCount + " present · " + (recorded - presentCount) + " marked absent",
                9, MUTED);
        metricHint.setPadding(0, dp(3), 0, 0);
        metricCopy.addView(metricHint);
        metricRow.addView(metricCopy, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout miniStats = new LinearLayout(this);
        miniStats.setOrientation(LinearLayout.VERTICAL);
        miniStats.setGravity(Gravity.END);
        TextView recordedValue = text(String.valueOf(recorded), 20, TEXT);
        recordedValue.setTypeface(Typeface.DEFAULT_BOLD);
        recordedValue.setGravity(Gravity.END);
        miniStats.addView(recordedValue);
        TextView recordedLabel = text("SESSIONS RECORDED", 8, MUTED);
        recordedLabel.setGravity(Gravity.END);
        miniStats.addView(recordedLabel);
        metricRow.addView(miniStats);
        summary.addView(metricRow, sectionParams(0, 8));
        FrameLayout progressFrame = new FrameLayout(this);
        progressFrame.setBackground(round(SURFACE_2, Color.TRANSPARENT, 99));
        View progressFill = new View(this);
        progressFill.setBackground(round(ACCENT, Color.TRANSPARENT, 99));
        FrameLayout.LayoutParams progressFillParams = new FrameLayout.LayoutParams(
                recorded == 0 ? 0 : Math.max(dp(7), (int) (getResources().getDisplayMetrics().widthPixels
                        * 0.72f * percentage / 100f)), dp(7), Gravity.START);
        progressFrame.addView(progressFill, progressFillParams);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, dp(7));
        progressParams.topMargin = dp(13);
        summary.addView(progressFrame, progressParams);
        TextView metricFootnote = text("Self-reported only. Unrecorded lectures remain pending and are not automatically counted as absent.",
                8, MUTED);
        metricFootnote.setPadding(0, dp(8), 0, 0);
        summary.addView(metricFootnote);
        page.addView(summary, cardMargin());



        LinearLayout dayHeader = new LinearLayout(this);
        dayHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView dayTitle = text(selectedDate.equals(LocalDate.now(zone))
                ? "TODAY'S LECTURES" : formatLongDate(selectedDate).toUpperCase(Locale.ENGLISH),
                13, TEXT);
        dayTitle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        dayHeader.addView(dayTitle, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView dateButton = actionButton("CHANGE DATE", false);
        dayHeader.addView(dateButton, new LinearLayout.LayoutParams(dp(112), dp(36)));
        dateButton.setOnClickListener(v -> {
            tap(v);
            new DatePickerDialog(this, (picker, year, month, day) -> {
                campusSelectedDate = LocalDate.of(year, month + 1, day);
                buildCampusScreen();
            }, selectedDate.getYear(), selectedDate.getMonthValue() - 1,
                    selectedDate.getDayOfMonth()).show();
        });
        page.addView(dayHeader, sectionParams(0, 7));

        List<TimetableData.ClassItem> classes = CollegeScheduleData.forDate(
                getCollegeId(), getDivision(), getRollNumber(), getBatch(), selectedDate);
        List<TimetableData.ClassItem> academicClasses = new java.util.ArrayList<>();
        for (TimetableData.ClassItem item : classes) {
            if (item.isAcademic()) academicClasses.add(item);
        }

        String scheduleRange = academicClasses.isEmpty() ? "No scheduled sessions"
                : formatTime(academicClasses.get(0).start) + " – "
                        + formatTime(academicClasses.get(academicClasses.size() - 1).end);
        TextView scheduleMeta = text(
                academicClasses.size() + (academicClasses.size() == 1 ? " SESSION" : " SESSIONS")
                        + "  ·  " + scheduleRange + "  ·  " + getStudentGroupLabel(),
                9, MUTED);
        scheduleMeta.setPadding(0, dp(2), 0, dp(11));
        scheduleMeta.setMaxLines(2);
        scheduleMeta.setLineSpacing(0f, 1.15f);
        page.addView(scheduleMeta);

        if (academicClasses.isEmpty()) {
            page.addView(emptyStateView(R.drawable.ic_empty_calendar, "A clear day",
                    "There are no scheduled lectures for this date.", null, null),
                    sectionParams(0, 8));
        } else {
            LinearLayout timeline = new LinearLayout(this);
            timeline.setOrientation(LinearLayout.VERTICAL);
            timeline.setPadding(dp(15), dp(2), dp(15), dp(2));
            timeline.setBackground(round(SURFACE, blend(BORDER, BG, 0.22f), CARD_RADIUS));
            timeline.setElevation(dp(1));

            int lectureNumber = 0;
            for (TimetableData.ClassItem item : academicClasses) {
                CampusAttendanceStore.Session session = CampusAttendanceStore.Session.from(
                        getCollegeId(), getDivision(), getRollNumber(), getBatch(), selectedDate, item);
                if (session == null) continue;
                if (lectureNumber > 0) {
                    timeline.addView(divider(), new LinearLayout.LayoutParams(-1, dp(1)));
                }
                lectureNumber++;
                addCampusLectureRow(timeline, item, session, lectureNumber, selectedDate);
            }
            page.addView(timeline, sectionParams(0, 12));
        }

        page.addView(sectionLabel("SUBJECT-WISE RECORD"), sectionParams(0, 17));
        java.util.Map<String, int[]> subjectStats = new java.util.LinkedHashMap<>();
        for (CampusAttendanceStore.AttendanceRecord record : allAttendance) {
            if (!getCollegeId().equals(record.session.institutionId)) continue;
            int[] count = subjectStats.get(record.session.subject);
            if (count == null) {
                count = new int[]{0, 0};
                subjectStats.put(record.session.subject, count);
            }
            count[1]++;
            if (CampusAttendanceStore.PRESENT.equals(record.status)) count[0]++;
        }
        if (subjectStats.isEmpty()) {
            page.addView(text("Subject-wise insights will appear after your first recorded lecture.",
                    9, MUTED), sectionParams(0, 6));
        } else {
            LinearLayout statsCard = cardColumn();
            int subjectIndex = 0;
            for (java.util.Map.Entry<String, int[]> entry : subjectStats.entrySet()) {
                int[] count = entry.getValue();
                int rateValue = count[1] == 0 ? 0 : Math.round(count[0] * 100f / count[1]);
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout copy = new LinearLayout(this);
                copy.setOrientation(LinearLayout.VERTICAL);
                TextView course = text(entry.getKey(), 10, TEXT);
                course.setTypeface(Typeface.DEFAULT_BOLD);
                course.setMaxLines(2);
                copy.addView(course);
                TextView meta = text(count[0] + " present out of " + count[1] + " recorded",
                        8, MUTED);
                meta.setPadding(0, dp(3), 0, 0);
                copy.addView(meta);
                row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView value = text(rateValue + "%", 14, ACCENT);
                value.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(value);
                statsCard.addView(row, sectionParams(0, 7));
                subjectIndex++;
                if (subjectIndex < subjectStats.size()) statsCard.addView(divider());
            }
            page.addView(statsCard, cardMargin());
        }

        List<CampusAttendanceStore.FeedbackRecord> feedback =
                CampusAttendanceStore.loadFeedback(preferences);
        page.addView(sectionLabel("YOUR RECENT FEEDBACK"), sectionParams(0, 17));
        int shown = 0;
        LinearLayout feedbackCard = cardColumn();
        for (CampusAttendanceStore.FeedbackRecord record : feedback) {
            if (!getCollegeId().equals(record.session.institutionId)) continue;
            TextView item = text(record.session.subject + "  ·  Feedback submitted",
                    10, TEXT);
            item.setTypeface(Typeface.DEFAULT_BOLD);
            feedbackCard.addView(item, sectionParams(0, 5));
            TextView feedbackDate = text(formatLongDate(record.session.date)
                    + (record.comment.isEmpty() ? "" : "  ·  Suggestion added"),
                    8, MUTED);
            feedbackDate.setPadding(0, dp(3), 0, dp(7));
            feedbackCard.addView(feedbackDate);
            shown++;
            if (shown >= 3) break;
        }
        if (shown == 0) {
            page.addView(text("Your submitted feedback will appear here for your own reference.",
                    9, MUTED), sectionParams(0, 6));
        } else {
            page.addView(feedbackCard, cardMargin());
        }

        page.addView(sectionLabel("PERSONAL REMINDERS"), sectionParams(0, 17));
        LinearLayout plannerCard = cardColumn();
        TextView plannerHint = text(
                "Your assignments, exams and personal tasks remain private to you.",
                8, MUTED);
        plannerHint.setPadding(0, 0, 0, dp(10));
        plannerCard.addView(plannerHint);
        LinearLayout plannerActions = new LinearLayout(this);
        plannerActions.setGravity(Gravity.CENTER_VERTICAL);
        String[] plannerKinds = {StudentPlannerStore.ASSIGNMENT,
                StudentPlannerStore.EXAM, StudentPlannerStore.TASK};
        String[] plannerLabels = {"+ ASSIGNMENT", "+ EXAM", "+ TASK"};
        for (int i = 0; i < plannerKinds.length; i++) {
            final String kind = plannerKinds[i];
            TextView add = actionButton(plannerLabels[i], i == 0);
            LinearLayout.LayoutParams addParams =
                    new LinearLayout.LayoutParams(0, dp(38), 1f);
            if (i > 0) addParams.setMargins(dp(6), 0, 0, 0);
            plannerActions.addView(add, addParams);
            add.setOnClickListener(v -> {
                tap(v);
                showStudentItemEditor(kind, null);
            });
        }
        plannerCard.addView(plannerActions);
        List<StudentPlannerStore.Item> plannerItems = StudentPlannerStore.load(preferences);
        if (plannerItems.isEmpty()) {
            TextView emptyTasks = text("No personal reminders yet.", 8, MUTED);
            emptyTasks.setPadding(0, dp(11), 0, 0);
            plannerCard.addView(emptyTasks);
        } else {
            int taskCount = 0;
            for (StudentPlannerStore.Item item : plannerItems) {
                plannerCard.addView(studentPlannerRow(item));
                taskCount++;
                if (taskCount >= 5) break;
            }
        }
        page.addView(plannerCard, cardMargin());

        TextView note = text("Feedback is collected to improve learning. Your identity is kept separate "
                + "from teacher-facing feedback summaries; college-level aggregate reporting is enabled "
                + "when the institutional backend is activated.", 8, MUTED);
        note.setPadding(dp(3), dp(14), dp(3), 0);
        page.addView(note);
        addBottomSpace(page);
    }

    /**
     * Timetable-first lecture row with clear class details and attendance actions.
     */
    private void addCampusLectureRow(LinearLayout parent, TimetableData.ClassItem item,
                                     CampusAttendanceStore.Session session, int index,
                                     LocalDate selectedDate) {
        LocalDateTime now = LocalDateTime.now(zone);
        LocalDateTime startsAt = LocalDateTime.of(selectedDate, LocalTime.parse(item.start));
        LocalDateTime endsAt = LocalDateTime.of(selectedDate, LocalTime.parse(item.end));
        boolean isToday = selectedDate.equals(LocalDate.now(zone));
        boolean inProgress = isToday && !now.isBefore(startsAt) && now.isBefore(endsAt);
        boolean lectureEnded = !now.isBefore(endsAt);
        int durationMinutes = Math.max(0,
                (LocalTime.parse(item.end).toSecondOfDay()
                        - LocalTime.parse(item.start).toSecondOfDay()) / 60);

        String attendanceStatus = CampusAttendanceStore.attendanceStatus(preferences, session.id);
        String phaseLabel = inProgress ? "IN PROGRESS"
                : isToday && now.isBefore(startsAt) ? "UPCOMING"
                : lectureEnded ? "COMPLETED" : "SCHEDULED";
        String attendanceLabel = CampusAttendanceStore.PRESENT.equals(attendanceStatus) ? "PRESENT"
                : CampusAttendanceStore.ABSENT.equals(attendanceStatus) ? "ABSENT" : "NOT RECORDED";

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        row.setBaselineAligned(false);
        row.setPadding(0, dp(14), 0, dp(14));

        LinearLayout timeRail = new LinearLayout(this);
        timeRail.setOrientation(LinearLayout.VERTICAL);
        TextView order = text(String.format(Locale.ENGLISH, "%02d", index), 8, ACCENT);
        order.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        order.setLetterSpacing(0.08f);
        timeRail.addView(order);
        TextView start = text(formatTime(item.start), 12, TEXT);
        start.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        start.setPadding(0, dp(5), 0, 0);
        timeRail.addView(start);
        TextView end = text(formatTime(item.end), 9, MUTED);
        end.setPadding(0, dp(2), 0, 0);
        timeRail.addView(end);
        TextView duration = text(durationMinutes + " MIN", 7, SUBTLE);
        duration.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        duration.setPadding(0, dp(5), 0, 0);
        timeRail.addView(duration);
        row.addView(timeRail, new LinearLayout.LayoutParams(dp(67), -2));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setBaselineAligned(false);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(0, -2, 1f);
        detailsParams.leftMargin = dp(8);
        row.addView(details, detailsParams);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView subject = text(item.subject, 12, TEXT);
        subject.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        subject.setLineSpacing(0f, 1.12f);
        titleRow.addView(subject, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView phase = text(phaseLabel, 7, inProgress ? ACCENT : MUTED);
        phase.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        phase.setLetterSpacing(0.04f);
        phase.setPadding(dp(7), dp(5), dp(7), dp(5));
        phase.setBackground(round(inProgress ? ACCENT_BG : SURFACE_2, Color.TRANSPARENT, 99));
        LinearLayout.LayoutParams phaseParams = new LinearLayout.LayoutParams(-2, -2);
        phaseParams.leftMargin = dp(7);
        titleRow.addView(phase, phaseParams);
        details.addView(titleRow);

        String kindLabel = item.kind == null ? "CLASS" : item.kind.name().replace('_', ' ');
        String identity = (item.code == null || item.code.trim().isEmpty()
                ? "" : item.code.trim() + "  ·  ") + kindLabel;
        if (item.audience != null && !item.audience.trim().isEmpty()
                && !"COMMON".equalsIgnoreCase(item.audience.trim())) {
            identity += "  ·  " + item.audience.trim();
        }
        TextView identityText = text(identity, 8, ACCENT_2);
        identityText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        identityText.setPadding(0, dp(4), 0, 0);
        details.addView(identityText);

        String room = item.room == null || item.room.trim().isEmpty()
                ? "Room not listed" : item.room.trim();
        String teacher = item.teacher == null || item.teacher.trim().isEmpty()
                ? "Faculty details not listed" : item.teacher.trim();
        TextView location = text(room + "  ·  " + teacher, 9, MUTED);
        location.setLineSpacing(0f, 1.12f);
        location.setPadding(0, dp(6), 0, dp(2));
        details.addView(location);

        TextView attendance = text("Attendance  ·  " + attendanceLabel, 8,
                CampusAttendanceStore.PRESENT.equals(attendanceStatus) ? ACCENT : MUTED);
        attendance.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        attendance.setPadding(0, dp(7), 0, dp(2));
        details.addView(attendance);

        LocalDateTime attendanceOpens = endsAt.minusMinutes(10);
        boolean attendanceWindowOpen = !now.isBefore(attendanceOpens);
        if (attendanceStatus.isEmpty()) {
            if (attendanceWindowOpen) {
                LinearLayout choices = new LinearLayout(this);
                choices.setGravity(Gravity.CENTER_VERTICAL);
                TextView present = actionButton("MARK PRESENT", true);
                choices.addView(present, new LinearLayout.LayoutParams(0, dp(39), 1f));
                present.setOnClickListener(v -> markCampusAttendance(session, CampusAttendanceStore.PRESENT));
                if (lectureEnded) {
                    TextView absent = actionButton("I WAS ABSENT", false);
                    LinearLayout.LayoutParams absentParams =
                            new LinearLayout.LayoutParams(0, dp(39), 1f);
                    absentParams.setMargins(dp(7), 0, 0, 0);
                    choices.addView(absent, absentParams);
                    absent.setOnClickListener(v -> markCampusAttendance(session, CampusAttendanceStore.ABSENT));
                }
                LinearLayout.LayoutParams choicesParams = new LinearLayout.LayoutParams(-1, -2);
                choicesParams.topMargin = dp(8);
                details.addView(choices, choicesParams);
                if (!lectureEnded) {
                    TextView prompt = text("Confirm your attendance before this lecture ends.", 8, MUTED);
                    prompt.setPadding(0, dp(5), 0, 0);
                    details.addView(prompt);
                }
            } else {
                TextView waiting = text("Attendance opens at "
                        + formatTime(attendanceOpens.toLocalTime().format(timeFormatter))
                        + " (10 minutes before the end).", 8, MUTED);
                waiting.setPadding(0, dp(5), 0, 0);
                details.addView(waiting);
            }
        } else {
            TextView saved = text("Saved on this device · syncs when campus access is active.", 8, MUTED);
            saved.setPadding(0, dp(4), 0, 0);
            details.addView(saved);
        }

        boolean feedbackReady = !now.isBefore(endsAt);
        if (feedbackReady && CampusAttendanceStore.PRESENT.equals(attendanceStatus)) {
            boolean submitted = CampusAttendanceStore.hasFeedback(preferences, session.id);
            TextView feedbackButton = actionButton(
                    submitted ? "FEEDBACK SUBMITTED" : "RATE THIS LECTURE", !submitted);
            feedbackButton.setEnabled(!submitted);
            LinearLayout.LayoutParams feedbackParams = new LinearLayout.LayoutParams(-1, dp(37));
            feedbackParams.topMargin = dp(8);
            details.addView(feedbackButton, feedbackParams);
            feedbackButton.setOnClickListener(v -> {
                tap(v);
                if (!submitted) showCampusFeedback(session);
            });
        } else {
            String feedbackMessage = !feedbackReady ? "Feedback opens after class."
                    : CampusAttendanceStore.ABSENT.equals(attendanceStatus)
                        ? "Feedback is available to students who attended."
                        : "Mark present to unlock lecture feedback.";
            TextView feedbackHint = text(feedbackMessage, 8, MUTED);
            feedbackHint.setPadding(0, dp(4), 0, 0);
            details.addView(feedbackHint);
        }
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void markCampusAttendance(CampusAttendanceStore.Session session, String status) {
        CampusCloudRepository.prepareLocalRecordsForCurrentUser(this, preferences);
        if (!CampusAttendanceStore.recordAttendance(preferences, session, status)) {
            Toast.makeText(this, "Could not save this attendance record.", Toast.LENGTH_LONG).show();
            return;
        }
        CampusCloudRepository.submitAttendance(this, preferences, session, status);
        hapticConfirm(root);
        Toast.makeText(this, CampusAttendanceStore.PRESENT.equals(status)
                ? "Marked present for " + session.subject
                : "Marked absent for " + session.subject, Toast.LENGTH_SHORT).show();
        buildCampusScreen();
    }

    private void showCampusFeedback(CampusAttendanceStore.Session session) {
        if (CampusAttendanceStore.hasFeedback(preferences, session.id)) {
            Toast.makeText(this, "You have already submitted feedback for this lecture.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        int[] ratings = new int[]{0, 0, 0, 0, 0};
        LinearLayout sheet = dialogSheet();
        TextView title = text("Lecture feedback", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);
        TextView subtitle = text(session.subject + "  ·  " + formatLongDate(session.date)
                + "\nYour thoughtful feedback helps improve future lectures.",
                9, MUTED);
        subtitle.setPadding(0, dp(5), 0, dp(13));
        sheet.addView(subtitle);

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        addCampusRatingQuestion(form, 0,
                "1. How would you rate the teacher's overall teaching effectiveness in today's lecture?",
                "1 Poor  ·  2 Below average  ·  3 Average  ·  4 Good  ·  5 Excellent", ratings);
        addCampusRatingQuestion(form, 1,
                "2. How clearly were the concepts explained?",
                "1 Very unclear  ·  2 Unclear  ·  3 Moderate  ·  4 Clear  ·  5 Very clear", ratings);
        addCampusRatingQuestion(form, 2,
                "3. How well did you understand the main topics?",
                "1 Not at all  ·  2 Slightly  ·  3 Partially  ·  4 Mostly  ·  5 Completely", ratings);
        addCampusRatingQuestion(form, 3,
                "4. How appropriate was the pace of the lecture?",
                "1 Much too slow  ·  2 Slightly slow  ·  3 Just right  ·  4 Slightly fast  ·  5 Much too fast", ratings);
        addCampusRatingQuestion(form, 4,
                "5. How effectively did the lecture support questions, interaction and student participation?",
                "1 Not effectively  ·  2 Slightly  ·  3 Moderately  ·  4 Effectively  ·  5 Very effectively", ratings);
        EditText comment = field("Optional suggestion for improving future lectures", false);
        comment.setSingleLine(false);
        comment.setMinLines(3);
        comment.setMaxLines(4);
        comment.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout.LayoutParams commentParams = new LinearLayout.LayoutParams(-1, dp(88));
        commentParams.topMargin = dp(8);
        form.addView(comment, commentParams);
        scroll.addView(form);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, dp(410)));

        TextView submit = dialogAction("SUBMIT FEEDBACK", true);
        LinearLayout.LayoutParams submitParams = new LinearLayout.LayoutParams(-1, dp(46));
        submitParams.topMargin = dp(12);
        sheet.addView(submit, submitParams);
        Dialog dialog = showBottomSheet(sheet);
        submit.setOnClickListener(v -> {
            for (int rating : ratings) {
                if (rating < 1 || rating > 5) {
                    Toast.makeText(this, "Please answer all five questions.", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            CampusCloudRepository.prepareLocalRecordsForCurrentUser(this, preferences);
            boolean saved = CampusAttendanceStore.saveFeedback(preferences, session,
                    ratings, comment.getText().toString());
            if (!saved) {
                Toast.makeText(this, "Feedback could not be saved. Please check whether it was already submitted.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            CampusCloudRepository.syncPending(this, preferences);
            Toast.makeText(this, "Thank you. Your feedback has been recorded.", Toast.LENGTH_LONG).show();
            dialog.dismiss();
            buildCampusScreen();
        });
    }

    private void addCampusRatingQuestion(LinearLayout parent, int index, String question,
                                         String scale, int[] ratings) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(0, dp(8), 0, dp(8));
        TextView heading = text(question, 10, TEXT);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setLineSpacing(0f, 1.12f);
        block.addView(heading);
        TextView helper = text(scale, 8, MUTED);
        helper.setPadding(0, dp(5), 0, dp(8));
        block.addView(helper);
        LinearLayout choices = new LinearLayout(this);
        choices.setGravity(Gravity.CENTER_VERTICAL);
        TextView[] options = new TextView[5];
        for (int value = 1; value <= 5; value++) {
            final int selectedValue = value;
            TextView option = actionButton(String.valueOf(value), false);
            options[value - 1] = option;
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(39), 1f);
            if (value > 1) params.setMargins(dp(6), 0, 0, 0);
            choices.addView(option, params);
            option.setOnClickListener(v -> {
                tap(v);
                ratings[index] = selectedValue;
                for (int j = 0; j < options.length; j++) {
                    boolean selected = j + 1 == selectedValue;
                    options[j].setBackground(round(selected ? ACCENT_BG : SURFACE_2,
                            selected ? ACCENT : BORDER, SMALL_RADIUS));
                    options[j].setTextColor(selected ? ACCENT : TEXT);
                    options[j].setAlpha(selected ? 1f : 0.82f);
                }
            });
        }
        block.addView(choices);
        parent.addView(block);
        if (index < 4) parent.addView(divider());
    }

    private View divider() {
        View view = new View(this);
        view.setBackgroundColor(BORDER);
        view.setAlpha(0.55f);
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(1)));
        return view;
    }

    private View studentPlannerRow(StudentPlannerStore.Item item) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(11), 0, dp(11));
        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(item.title, 11, item.completed ? MUTED : TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setMaxLines(2);
        copy.addView(title);
        String meta = item.type + (item.course.isEmpty() ? "" : " · " + item.course);
        if (item.dueDate != null) meta += " · " + formatLongDate(item.dueDate);
        TextView details = text(meta, 8, MUTED);
        details.setPadding(0, dp(3), 0, 0);
        copy.addView(details);
        if (!item.details.isEmpty()) {
            TextView note = text(item.details, 8, MUTED);
            note.setMaxLines(2);
            note.setPadding(0, dp(2), 0, 0);
            copy.addView(note);
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView done = actionButton(item.completed ? "UNDO" : "DONE", !item.completed);
        row.addView(done, new LinearLayout.LayoutParams(dp(66), dp(36)));
        row.setOnClickListener(v -> showStudentItemActions(item));
        done.setOnClickListener(v -> {
            hapticConfirm(v);
            StudentPlannerStore.Item previous = item;
            StudentPlannerStore.Item updated = new StudentPlannerStore.Item(
                    item.id, item.type, item.title, item.course, item.details,
                    item.dueDate, !item.completed, item.priority
            );
            StudentPlannerStore.upsert(preferences, updated);
            if (updated.completed) StudentPlannerScheduler.cancel(this, updated.id);
            else StudentPlannerScheduler.schedule(this, updated);
            buildCampusScreen();
            showFeedbackBar(
                    updated.completed ? "Marked complete" : "Reopened task",
                    "UNDO",
                    () -> {
                        StudentPlannerStore.upsert(preferences, previous);
                        if (previous.completed) StudentPlannerScheduler.cancel(this, previous.id);
                        else StudentPlannerScheduler.schedule(this, previous);
                        if ("campus".equals(selectedScreen)) buildCampusScreen();
                    }
            );
        });
        return row;
    }

    private void showStudentItemActions(StudentPlannerStore.Item item) {
        LinearLayout sheet = dialogSheet();
        TextView title = text(item.title, 21, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setMaxLines(3);
        sheet.addView(title);

        String meta = item.type + (item.course.isEmpty() ? "" : "  •  " + item.course);
        if (item.dueDate != null) meta += "  •  " + formatLongDate(item.dueDate);
        TextView details = text(meta, 9, MUTED);
        details.setPadding(0, dp(5), 0, dp(16));
        sheet.addView(details);

        TextView completion = dialogAction(item.completed ? "MARK AS OPEN" : "MARK COMPLETE", true);
        TextView edit = dialogAction("EDIT DETAILS", false);
        TextView delete = dialogAction("DELETE", false);
        TextView cancel = dialogTextAction("CANCEL");

        LinearLayout.LayoutParams completionParams = new LinearLayout.LayoutParams(-1, dp(46));
        completionParams.setMargins(0, 0, 0, dp(8));
        sheet.addView(completion, completionParams);
        LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(-1, dp(46));
        editParams.setMargins(0, 0, 0, dp(8));
        sheet.addView(edit, editParams);
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(-1, dp(46));
        deleteParams.setMargins(0, 0, 0, dp(4));
        sheet.addView(delete, deleteParams);
        sheet.addView(cancel, new LinearLayout.LayoutParams(-1, dp(40)));

        Dialog dialog = showBottomSheet(sheet);
        completion.setOnClickListener(v -> {
            StudentPlannerStore.Item updated = new StudentPlannerStore.Item(
                    item.id, item.type, item.title, item.course, item.details,
                    item.dueDate, !item.completed, item.priority
            );
            StudentPlannerStore.upsert(preferences, updated);
            if (updated.completed) StudentPlannerScheduler.cancel(this, updated.id);
            else StudentPlannerScheduler.schedule(this, updated);
            dialog.dismiss();
            buildCampusScreen();
        });
        edit.setOnClickListener(v -> {
            dialog.dismiss();
            showStudentItemEditor(item.type, item);
        });
        delete.setOnClickListener(v -> {
            dialog.dismiss();
            showDeleteStudentItemConfirmation(item);
        });
        cancel.setOnClickListener(v -> dialog.dismiss());
    }

    private void showDeleteStudentItemConfirmation(StudentPlannerStore.Item item) {
        LinearLayout sheet = dialogSheet();
        TextView title = text("Delete this item?", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView message = text(
                item.title + " will be removed from your study list on this device.",
                10, MUTED
        );
        message.setPadding(0, dp(6), 0, dp(18));
        sheet.addView(message);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView keep = dialogAction("KEEP ITEM", false);
        TextView remove = dialogAction("DELETE", true);
        actions.addView(keep, new LinearLayout.LayoutParams(0, dp(46), 1f));
        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(0, dp(46), 1f);
        removeParams.setMargins(dp(9), 0, 0, 0);
        actions.addView(remove, removeParams);
        sheet.addView(actions);

        Dialog dialog = showBottomSheet(sheet);
        keep.setOnClickListener(v -> dialog.dismiss());
        remove.setOnClickListener(v -> {
            hapticConfirm(v);
            final StudentPlannerStore.Item deleted = item;
            StudentPlannerStore.delete(preferences, item.id);
            StudentPlannerScheduler.cancel(this, item.id);
            dialog.dismiss();
            buildCampusScreen();
            showFeedbackBar(
                    "Deleted \"" + deleted.title + "\"",
                    "UNDO",
                    () -> {
                        StudentPlannerStore.upsert(preferences, deleted);
                        if (!deleted.completed) StudentPlannerScheduler.schedule(this, deleted);
                        if ("campus".equals(selectedScreen)) buildCampusScreen();
                    }
            );
        });
    }

    private void showStudentItemEditor(String type, StudentPlannerStore.Item existing) {
        EditText itemTitle = field("e.g. Complete lab report", false);
        itemTitle.setSingleLine(true);
        EditText course = field("Course or class (optional)", false);
        course.setSingleLine(true);
        EditText details = field("What needs to be done? (optional)", false);
        details.setSingleLine(false);
        details.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        details.setMinLines(3);
        details.setGravity(Gravity.TOP | Gravity.START);
        LocalDate initialDate = LocalDate.now(zone);
        final LocalDate[] dueDate = {existing == null ? null : existing.dueDate};

        if (existing != null) {
            itemTitle.setText(existing.title);
            course.setText(existing.course);
            details.setText(existing.details);
        }

        TextView dateButton = actionButton("NO DUE DATE  ·  TAP TO SET", false);
        updatePlannerDateButton(dateButton, dueDate[0]);
        dateButton.setOnClickListener(v -> {
            LocalDate seed = dueDate[0] == null ? initialDate : dueDate[0];
            DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
                dueDate[0] = LocalDate.of(year, month + 1, day);
                updatePlannerDateButton(dateButton, dueDate[0]);
            }, seed.getYear(), seed.getMonthValue() - 1, seed.getDayOfMonth());
            picker.show();
        });

        LinearLayout sheet = dialogSheet();
        TextView heading = text((existing == null ? "New " : "Edit ")
                + type.toLowerCase(Locale.ENGLISH), 22, TEXT);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(heading);

        TextView hint = text(
                "Keep the next step clear. You can change these details later.", 9, MUTED
        );
        hint.setPadding(0, dp(4), 0, dp(10));
        sheet.addView(hint);

        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, dp(50));
        inputParams.setMargins(0, 0, 0, dp(9));
        sheet.addView(itemTitle, inputParams);
        LinearLayout.LayoutParams courseParams = new LinearLayout.LayoutParams(-1, dp(50));
        courseParams.setMargins(0, 0, 0, dp(9));
        sheet.addView(course, courseParams);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(-1, dp(48));
        dateParams.setMargins(0, 0, 0, dp(9));
        sheet.addView(dateButton, dateParams);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(-1, dp(92));
        detailsParams.setMargins(0, 0, 0, dp(15));
        sheet.addView(details, detailsParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView cancel = dialogAction("CANCEL", false);
        TextView save = dialogAction(existing == null ? "ADD ITEM" : "SAVE CHANGES", true);
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(46), 1f));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(46), 1f);
        saveParams.setMargins(dp(9), 0, 0, 0);
        actions.addView(save, saveParams);
        sheet.addView(actions);

        Dialog dialog = showBottomSheet(sheet);
        cancel.setOnClickListener(v -> {
            hideKeyboard();
            dialog.dismiss();
        });
        save.setOnClickListener(v -> {
            String cleanTitle = itemTitle.getText().toString().trim();
            if (cleanTitle.isEmpty()) {
                itemTitle.setError("Add a short title first");
                itemTitle.requestFocus();
                return;
            }
            long id = existing == null
                    ? StudentPlannerStore.nextId(preferences) : existing.id;
            StudentPlannerStore.Item updated = new StudentPlannerStore.Item(
                    id, type, cleanTitle, course.getText().toString().trim(),
                    details.getText().toString().trim(), dueDate[0],
                    existing != null && existing.completed,
                    existing == null ? "MEDIUM" : existing.priority
            );
            StudentPlannerStore.upsert(preferences, updated);
            StudentPlannerScheduler.schedule(this, updated);
            hideKeyboard();
            dialog.dismiss();
            buildCampusScreen();
        });
    }

    private void updatePlannerDateButton(TextView button, LocalDate date) {
        button.setText(date == null ? "NO DUE DATE  ·  TAP TO SET" : "DUE  ·  " + formatLongDate(date));
    }

    private void buildExpensesScreen() {
        expenseMonth = expenseMonth.withDayOfMonth(1);

        LinearLayout page = scrollPage();

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout headerText = new LinearLayout(this);
        headerText.setOrientation(LinearLayout.VERTICAL);
        header.addView(headerText, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView eyebrow = sectionLabel("MONEY");
        eyebrow.setTextColor(ACCENT);
        headerText.addView(eyebrow);

        TextView title = text("Money", themeHeadingSize(), TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(5), 0, 0);
        headerText.addView(title);

        TextView subtitle = text(
                "A clear view of where your student money goes.",
                10,
                MUTED
        );
        subtitle.setPadding(0, dp(5), 0, 0);
        headerText.addView(subtitle);

        TextView add = actionButton("+  ADD", true);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(dp(86), dp(42));
        addParams.setMargins(dp(10), 0, 0, 0);
        header.addView(add, addParams);
        add.setOnClickListener(v -> {
            tap(v);
            showExpenseEditor(null);
        });

        page.addView(header);

        LinearLayout monthRow = new LinearLayout(this);
        monthRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams monthParams = new LinearLayout.LayoutParams(-1, dp(48));
        monthParams.setMargins(0, dp(18), 0, dp(12));

        TextView previous = actionButton("‹", false);
        TextView next = actionButton("›", false);
        monthRow.addView(previous, new LinearLayout.LayoutParams(dp(46), dp(42)));

        expenseMonthTitle = text("", 14, TEXT);
        expenseMonthTitle.setGravity(Gravity.CENTER);
        expenseMonthTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        monthRow.addView(expenseMonthTitle, new LinearLayout.LayoutParams(0, -1, 1f));

        monthRow.addView(next, new LinearLayout.LayoutParams(dp(46), dp(42)));

        previous.setOnClickListener(v -> {
            tap(v);
            expenseMonth = expenseMonth.minusMonths(1);
            refreshExpensesScreen();
        });
        next.setOnClickListener(v -> {
            tap(v);
            expenseMonth = expenseMonth.plusMonths(1);
            refreshExpensesScreen();
        });
        page.addView(monthRow, monthParams);

        LinearLayout autoStatus = new LinearLayout(this);
        autoStatus.setGravity(Gravity.CENTER_VERTICAL);
        autoStatus.setPadding(dp(13), dp(10), dp(13), dp(10));
        autoStatus.setBackground(round(
                SURFACE_2,
                Color.TRANSPARENT,
                SMALL_RADIUS
        ));

        TextView autoStatusTitle = text(
                "AUTOMATIC PAYMENT ALERTS",
                9,
                MUTED
        );
        autoStatusTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        autoStatusTitle.setLetterSpacing(0.06f);
        autoStatus.addView(autoStatusTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        boolean paymentAccess = TransactionNotificationAccess.hasAccess(this);
        boolean paymentTracking = SmsTransactionService.isEnabled(preferences);
        boolean smsAccess = SmsTransactionService.hasReceivePermission(this);
        boolean listenerConnected = preferences.getBoolean(
                SmsTransactionService.KEY_LISTENER_CONNECTED, false
        );
        boolean paymentConnected = paymentTracking && (smsAccess || (paymentAccess && listenerConnected));
        TextView syncStatus = text(
                paymentConnected ? "CONNECTED" : smsAccess ? "READY" : "SETUP NEEDED",
                8, paymentConnected ? ACCENT : SUBTLE
        );
        autoStatus.addView(syncStatus);

        TextView syncButton = actionButton(smsAccess ? "MANAGE" : "ENABLE SMS", false);
        LinearLayout.LayoutParams syncButtonParams =
                new LinearLayout.LayoutParams(dp(84), dp(34));
        syncButtonParams.setMargins(dp(9), 0, 0, 0);
        autoStatus.addView(syncButton, syncButtonParams);
        syncButton.setOnClickListener(v -> {
            tap(v);
            showPaymentAlertTrackingManager();
        });

        autoStatus.setClickable(true);
        autoStatus.setFocusable(true);
        autoStatus.setBackground(ripple(SURFACE_2, blend(SURFACE_2, BG, 0.20f),
                BORDER, SMALL_RADIUS));
        autoStatus.setOnClickListener(v -> {
            tap(v);
            showPaymentAlertTrackingManager();
        });

        page.addView(autoStatus, sectionParams(0, 8));
        TextView paymentStatusHint = text(
                TransactionNotificationAccess.shortStatus(this, preferences), 8, MUTED
        );
        paymentStatusHint.setPadding(dp(4), 0, dp(4), 0);
        page.addView(paymentStatusHint, sectionParams(0, 12));

        LinearLayout toolsCard = cardColumn();
        TextView toolsTitle = text("Daily controls", 15, TEXT);
        toolsTitle.setTypeface(Typeface.DEFAULT_BOLD);
        toolsCard.addView(toolsTitle);

        TextView toolsHint = text(
                "Set daily and weekly student budgets, alerts, or recurring bills.",
                9,
                MUTED
        );
        toolsHint.setPadding(0, dp(4), 0, dp(12));
        toolsCard.addView(toolsHint);

        LinearLayout limitRow = new LinearLayout(this);
        limitRow.setGravity(Gravity.CENTER_VERTICAL);
        expenseDailyLimitStatus = text("Daily limit  •  Not set", 10, TEXT);
        expenseDailyLimitStatus.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        expenseDailyLimitStatus.setMaxLines(2);
        expenseDailyLimitStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        expenseDailyLimitStatus.setGravity(Gravity.CENTER_VERTICAL);
        limitRow.addView(expenseDailyLimitStatus, new LinearLayout.LayoutParams(0, dp(46), 1f));
        TextView limitButton = actionButton("SET LIMIT", false);
        limitRow.addView(limitButton, new LinearLayout.LayoutParams(dp(100), dp(42)));
        limitButton.setOnClickListener(v -> {
            tap(v);
            showDailyLimitEditor();
        });
        toolsCard.addView(limitRow, moneyControlRowParams(false));

        LinearLayout allowanceRow = new LinearLayout(this);
        allowanceRow.setGravity(Gravity.CENTER_VERTICAL);
        expenseWeeklyAllowanceStatus = text("Weekly allowance  •  Not set", 10, TEXT);
        expenseWeeklyAllowanceStatus.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        expenseWeeklyAllowanceStatus.setMaxLines(2);
        expenseWeeklyAllowanceStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        expenseWeeklyAllowanceStatus.setGravity(Gravity.CENTER_VERTICAL);
        allowanceRow.addView(expenseWeeklyAllowanceStatus,
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        TextView allowanceButton = actionButton("SET WEEK", false);
        allowanceRow.addView(allowanceButton, new LinearLayout.LayoutParams(dp(100), dp(42)));
        allowanceButton.setOnClickListener(v -> {
            tap(v);
            showWeeklyAllowanceEditor();
        });
        toolsCard.addView(allowanceRow, moneyControlRowParams(false));

        LinearLayout alertRow = new LinearLayout(this);
        alertRow.setGravity(Gravity.CENTER_VERTICAL);
        expenseDailyAlertStatus = text("Daily alerts  •  ₹50", 10, TEXT);
        expenseDailyAlertStatus.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        expenseDailyAlertStatus.setMaxLines(2);
        expenseDailyAlertStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        expenseDailyAlertStatus.setGravity(Gravity.CENTER_VERTICAL);
        alertRow.addView(expenseDailyAlertStatus, new LinearLayout.LayoutParams(0, dp(46), 1f));
        TextView alertButton = actionButton("ALERT", false);
        alertRow.addView(alertButton, new LinearLayout.LayoutParams(dp(100), dp(42)));
        alertButton.setOnClickListener(v -> {
            tap(v);
            showDailyAlertEditor();
        });
        toolsCard.addView(alertRow, moneyControlRowParams(false));

        LinearLayout recurringRow = new LinearLayout(this);
        recurringRow.setGravity(Gravity.CENTER_VERTICAL);
        expenseRecurringStatus = text("Recurring  •  0 bills", 10, TEXT);
        expenseRecurringStatus.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        expenseRecurringStatus.setMaxLines(2);
        expenseRecurringStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        expenseRecurringStatus.setGravity(Gravity.CENTER_VERTICAL);
        recurringRow.addView(expenseRecurringStatus, new LinearLayout.LayoutParams(0, dp(46), 1f));
        TextView recurringButton = actionButton("MANAGE", false);
        recurringRow.addView(recurringButton, new LinearLayout.LayoutParams(dp(100), dp(42)));
        recurringButton.setOnClickListener(v -> {
            tap(v);
            showRecurringManager();
        });
        toolsCard.addView(recurringRow, moneyControlRowParams(true));


        LinearLayout summary = cardColumn();
        summary.setPadding(dp(18), dp(17), dp(18), dp(17));

        TextView summaryLabel = sectionLabel("SPENT THIS MONTH");
        summary.addView(summaryLabel);

        LinearLayout spendHero = new LinearLayout(this);
        spendHero.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout spendCopy = new LinearLayout(this);
        spendCopy.setOrientation(LinearLayout.VERTICAL);

        expenseMonthTotal = text("₹0", 27, TEXT);
        expenseMonthTotal.setTypeface(Typeface.DEFAULT_BOLD);
        expenseMonthTotal.setSingleLine(true);
        expenseMonthTotal.setMaxLines(1);
        expenseMonthTotal.setEllipsize(android.text.TextUtils.TruncateAt.END);
        expenseMonthTotal.setIncludeFontPadding(false);
        expenseMonthTotal.setPadding(0, dp(6), 0, 0);
        spendCopy.addView(expenseMonthTotal);

        TextView spendCaption = text("monthly spend", 9, MUTED);
        spendCaption.setPadding(0, dp(2), 0, 0);
        spendCopy.addView(spendCaption);

        spendHero.addView(spendCopy, new LinearLayout.LayoutParams(0, -2, 1f));

        expenseChart = new SpendingChartView(this);
        expenseChart.setContentDescription("Monthly spending by category");
        spendHero.addView(expenseChart, new LinearLayout.LayoutParams(dp(112), dp(112)));

        summary.addView(spendHero);

        LinearLayout summaryMeta = new LinearLayout(this);
        summaryMeta.setGravity(Gravity.CENTER_VERTICAL);
        expenseTransactionCount = text("0 transactions", 9, MUTED);
        summaryMeta.addView(expenseTransactionCount, new LinearLayout.LayoutParams(0, -2, 1f));

        expenseDailyAverage = text("₹0 / day", 9, MUTED);
        expenseDailyAverage.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        expenseDailyAverage.setPadding(0, 0, dp(8), 0);
        summaryMeta.addView(expenseDailyAverage);

        TextView budget = actionButton("SET BUDGET", false);
        summaryMeta.addView(budget, new LinearLayout.LayoutParams(dp(108), dp(36)));
        budget.setOnClickListener(v -> {
            tap(v);
            showBudgetEditor();
        });
        summary.addView(summaryMeta, new LinearLayout.LayoutParams(-1, dp(36)));

        expenseBudgetLabel = text("No monthly budget set", 10, TEXT);
        expenseBudgetLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        expenseBudgetLabel.setPadding(0, dp(13), 0, 0);
        summary.addView(expenseBudgetLabel);

        expenseBudgetMeta = text("Set one to track your remaining allowance.", 9, MUTED);
        expenseBudgetMeta.setPadding(0, dp(3), 0, 0);
        summary.addView(expenseBudgetMeta);

        expenseDailySafeSpend = text("Suggested max today  •  Set a budget to get an estimate.",
                9, ACCENT_2);
        expenseDailySafeSpend.setPadding(0, dp(8), 0, 0);
        summary.addView(expenseDailySafeSpend);

        page.addView(summary, cardMargin());

        page.addView(sectionLabel("INSIGHTS"), sectionParams(0, 8));

        LinearLayout insightsCard = cardColumn();
        TextView insightsTitle = text("Your spending pulse", 15, TEXT);
        insightsTitle.setTypeface(Typeface.DEFAULT_BOLD);
        insightsCard.addView(insightsTitle);

        TextView insightsHint = text(
                "Quick comparisons for the current week and month.",
                9,
                MUTED
        );
        insightsHint.setPadding(0, dp(4), 0, dp(12));
        insightsCard.addView(insightsHint);

        LinearLayout row1 = new LinearLayout(this);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        expenseWeeklySpend = metricText("THIS WEEK", "₹0", TEXT);
        expenseVsLastMonth = metricText("VS LAST MONTH", "—", ACCENT);
        row1.addView(expenseWeeklySpend, new LinearLayout.LayoutParams(0, dp(58), 1f));
        row1.addView(expenseVsLastMonth, new LinearLayout.LayoutParams(0, dp(58), 1f));
        insightsCard.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        expenseStreak = metricText("STREAK", "—", TEXT);
        expenseMonthlyIncome = metricText("RECEIVED THIS MONTH", "₹0", ACCENT_2);
        row2.addView(expenseStreak, new LinearLayout.LayoutParams(0, dp(58), 1f));
        row2.addView(expenseMonthlyIncome, new LinearLayout.LayoutParams(0, dp(58), 1f));
        insightsCard.addView(row2);

        page.addView(insightsCard, sectionParams(0, 20));

        // Keep the monthly spend and insights visible before the secondary budget controls.
        page.addView(toolsCard, sectionParams(0, 14));

        page.addView(sectionLabel("BREAKDOWN"), sectionParams(0, 8));

        LinearLayout breakdown = cardColumn();
        TextView breakdownTitle = text("Where it's going", 15, TEXT);
        breakdownTitle.setTypeface(Typeface.DEFAULT_BOLD);
        breakdown.addView(breakdownTitle);

        TextView breakdownHint = text(
                "Your biggest categories this month.",
                9,
                MUTED
        );
        breakdownHint.setPadding(0, dp(4), 0, dp(12));
        breakdown.addView(breakdownHint);

        LinearLayout categoryHost = new LinearLayout(this);
        categoryHost.setOrientation(LinearLayout.VERTICAL);
        breakdown.addView(categoryHost);
        // Stored in the same host as the list container through a tag to keep the class lightweight.
        breakdown.setTag(categoryHost);

        page.addView(breakdown, sectionParams(0, 20));

        LinearLayout txHeader = new LinearLayout(this);
        txHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView txTitle = text("Transactions", 15, TEXT);
        txTitle.setTypeface(Typeface.DEFAULT_BOLD);
        txHeader.addView(txTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        expenseListHost = new LinearLayout(this);
        expenseListHost.setOrientation(LinearLayout.VERTICAL);

        page.addView(txHeader, sectionParams(0, 8));

        LinearLayout listCard = cardColumn();
        listCard.setPadding(dp(13), dp(13), dp(13), dp(13));
        listCard.addView(expenseListHost);
        page.addView(listCard, sectionParams(0, 8));

        addBottomSpace(page);
        refreshExpensesScreen();
    }

    private LinearLayout.LayoutParams moneyControlRowParams(boolean lastRow) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(46));
        params.setMargins(0, 0, 0, lastRow ? 0 : dp(6));
        return params;
    }

    private void refreshExpensesScreen() {
        if (expenseMonthTitle == null || expenseListHost == null) return;

        expenseMonth = expenseMonth.withDayOfMonth(1);

        // Generate due recurring expenses once their billing day arrives.
        RecurringExpenseStore.generateDue(
                preferences,
                LocalDate.now(zone)
        );

        String monthText = expenseMonth.format(
                DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
        );
        expenseMonthTitle.setText(monthText.toUpperCase(Locale.ENGLISH));

        List<ExpenseStore.Expense> expenses =
                ExpenseStore.forMonth(preferences, expenseMonth);
        long total = ExpenseStore.totalPaise(expenses);
        long budget = ExpenseStore.budgetPaise(preferences, expenseMonth);

        String monthTotalLabel = formatRupees(total);
        expenseMonthTotal.setText(monthTotalLabel);
        expenseMonthTotal.setTextSize(monthTotalLabel.length() >= 12 ? 21f
                : monthTotalLabel.length() >= 10 ? 24f : 27f);
        expenseTransactionCount.setText(
                expenses.size() + (expenses.size() == 1 ? " transaction" : " transactions")
        );

        int daysElapsed = expenseMonth.equals(LocalDate.now(zone).withDayOfMonth(1))
                ? Math.max(1, LocalDate.now(zone).getDayOfMonth())
                : expenseMonth.lengthOfMonth();
        long dailyAverage = total / daysElapsed;
        expenseDailyAverage.setText(formatRupees(dailyAverage) + " / day");

        if (expenseChart != null) {
            expenseChart.setData(ExpenseStore.categoryTotals(expenses), total);
        }

        if (budget > 0) {
            long remaining = budget - total;
            if (remaining >= 0) {
                expenseBudgetLabel.setText("Budget  •  " + formatRupees(budget));
                expenseBudgetMeta.setText(
                        formatRupees(remaining) + " remaining"
                );
            } else {
                expenseBudgetLabel.setText("Budget  •  " + formatRupees(budget));
                expenseBudgetMeta.setText(
                        formatRupees(-remaining) + " over budget"
                );
            }
        } else {
            expenseBudgetLabel.setText("No monthly budget set");
            expenseBudgetMeta.setText("Set one to track your remaining allowance.");
        }

        if (expenseDailySafeSpend != null) {
            LocalDate today = LocalDate.now(zone);
            if (!expenseMonth.equals(today.withDayOfMonth(1))) {
                expenseDailySafeSpend.setText("Suggested max today  •  Available in the current month view.");
            } else {
                long dailyLimit = ExpenseStore.dailyLimitPaise(preferences);
                long suggested = Long.MAX_VALUE;
                boolean hasEstimate = false;
                if (budget > 0L) {
                    long remaining = Math.max(0L, budget - total);
                    int daysLeft = Math.max(1, today.lengthOfMonth() - today.getDayOfMonth() + 1);
                    suggested = remaining / daysLeft;
                    hasEstimate = true;
                }
                if (dailyLimit > 0L) {
                    suggested = hasEstimate ? Math.min(suggested, dailyLimit) : dailyLimit;
                    hasEstimate = true;
                }
                expenseDailySafeSpend.setText(hasEstimate
                        ? "Suggested max today  •  " + formatRupees(suggested)
                                + "  ·  Based on your limits"
                        : "Suggested max today  •  Set a daily or monthly limit to get an estimate.");
            }
        }

        refreshMoneyInsights();

        // The breakdown card is immediately before the transactions header.
        expenseListHost.removeAllViews();

        if (expenses.isEmpty()) {
            expenseListHost.addView(emptyStateView(
                    R.drawable.ic_empty_wallet,
                    "Nothing spent yet",
                    "Log a coffee, ride, or enable SMS alerts to keep your spending effortless.",
                    "Add expense",
                    () -> showExpenseEditor(null)
            ));
        } else {
            LocalDate previousDate = null;
            for (ExpenseStore.Expense expense : expenses) {
                if (previousDate == null || !previousDate.equals(expense.date)) {
                    TextView date = text(dateLabel(expense.date), 9, SUBTLE);
                    date.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                    date.setLetterSpacing(0.08f);
                    date.setPadding(dp(3), dp(7), dp(3), dp(7));
                    expenseListHost.addView(date);
                    previousDate = expense.date;
                }
                expenseListHost.addView(expenseRow(expense));
            }
        }

        refreshExpenseBreakdown(expenses);
    }

    private void refreshMoneyInsights() {
        if (expenseWeeklySpend == null || expenseVsLastMonth == null || expenseStreak == null) {
            return;
        }

        LocalDate today = LocalDate.now(zone);
        LocalDate weekStart = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        long weekTotal = ExpenseStore.totalBetween(
                preferences,
                weekStart,
                today.plusDays(1)
        );
        long currentMonthTotal = ExpenseStore.totalPaise(
                ExpenseStore.forMonth(preferences, expenseMonth)
        );
        long previousMonthTotal = ExpenseStore.totalPaise(
                ExpenseStore.forMonth(preferences, expenseMonth.minusMonths(1))
        );

        expenseWeeklySpend.setText("THIS WEEK\n" + formatRupees(weekTotal));
        long weeklyAllowance = ExpenseStore.weeklyAllowancePaise(preferences);
        if (expenseWeeklyAllowanceStatus != null) {
            expenseWeeklyAllowanceStatus.setText(weeklyAllowance > 0L
                    ? "Weekly allowance  •  " + formatRupees(Math.max(0L, weeklyAllowance - weekTotal))
                            + " left"
                    : "Weekly allowance  •  Not set");
        }
        if (expenseMonthlyIncome != null) {
            expenseMonthlyIncome.setText("RECEIVED THIS MONTH\n"
                    + formatRupees(ExpenseStore.totalReceivedPaise(
                            ExpenseStore.forMonth(preferences, expenseMonth))));
        }

        if (previousMonthTotal <= 0L) {
            expenseVsLastMonth.setText("VS LAST MONTH\nNew");
        } else {
            long diff = currentMonthTotal - previousMonthTotal;
            long percent = Math.round(
                    (diff * 100.0d) / (double) previousMonthTotal
            );
            String prefix = percent > 0 ? "+" : "";
            expenseVsLastMonth.setText(
                    "VS LAST MONTH\n" + prefix + percent + "%"
            );
            expenseVsLastMonth.setTextColor(percent > 0 ? ACCENT_2 : ACCENT);
        }

        long limit = ExpenseStore.dailyLimitPaise(preferences);
        if (limit > 0L) {
            int streak = ExpenseStore.spendingStreakDays(preferences, today);
            expenseStreak.setText(
                    "STREAK\n" + streak + (streak == 1 ? " day" : " days")
            );
        } else {
            expenseStreak.setText("STREAK\nSet daily limit");
        }

        expenseDailyLimitStatus.setText(
                limit > 0L
                        ? "Today  •  " + formatRupees(ExpenseStore.totalForDate(preferences, today))
                                + " / " + formatRupees(limit)
                        : "Spent today  •  " + formatRupees(
                                ExpenseStore.totalForDate(preferences, today))
        );

        boolean alerts = ExpenseStore.dailyAlertsEnabled(preferences);
        long threshold = ExpenseStore.dailyAlertThresholdPaise(preferences);
        expenseDailyAlertStatus.setText(
                alerts && threshold > 0L
                        ? "Daily alerts  •  " + formatRupees(threshold)
                        : "Daily alerts  •  OFF"
        );

        List<RecurringExpenseStore.Rule> rules = RecurringExpenseStore.load(preferences);
        int activeCount = 0;
        for (RecurringExpenseStore.Rule rule : rules) {
            if (rule.active) activeCount++;
        }
        int dueCount = RecurringExpenseStore.dueCount(preferences, today);
        int detectedCount = RecurringExpenseStore.detectMonthlyCandidates(
                ExpenseStore.load(preferences)).size();
        expenseRecurringStatus.setText(
                "Recurring  •  " + activeCount + " " + (activeCount == 1 ? "bill" : "bills")
                        + (detectedCount > 0 ? "  ·  " + detectedCount + " pattern" : "")
                        + (dueCount > 0 ? "  •  " + dueCount + " due" : "")
        );
    }

    private String categoryTrendLabel(long current, long previous) {
        if (previous <= 0L) return "NEW";
        long diff = current - previous;
        long percent = Math.round((diff * 100.0d) / (double) previous);
        if (percent == 0L) return "FLAT";
        return (percent > 0 ? "+" : "") + percent + "% vs last month";
    }

    private int trendColor(long current, long previous) {
        if (previous <= 0L) return ACCENT_2;
        return current > previous ? ACCENT_2 : ACCENT;
    }

    private void refreshExpenseBreakdown(List<ExpenseStore.Expense> expenses) {
        // Locate the breakdown host from the card structure.
        if (contentHost == null || contentHost.getChildCount() == 0) return;

        View rootView = contentHost.getChildAt(0);
        if (!(rootView instanceof ScrollView)) return;

        LinearLayout body = (LinearLayout) ((ScrollView) rootView).getChildAt(0);
        LinearLayout categoryHost = null;

        for (int i = 0; i < body.getChildCount(); i++) {
            View child = body.getChildAt(i);
            if (child instanceof LinearLayout) {
                Object tag = child.getTag();
                if (tag instanceof LinearLayout) {
                    categoryHost = (LinearLayout) tag;
                    break;
                }
            }
        }

        if (categoryHost == null) return;
        categoryHost.removeAllViews();

        java.util.Map<String, Long> totals = ExpenseStore.categoryTotals(expenses);
        long max = 0L;
        for (long value : totals.values()) max = Math.max(max, value);

        if (max == 0L) {
            TextView empty = text(
                    "Add expenses to see your spending pattern.",
                    10,
                    MUTED
            );
            empty.setPadding(0, dp(8), 0, dp(2));
            categoryHost.addView(empty);
            return;
        }

        for (int i = 0; i < ExpenseStore.CATEGORIES.length; i++) {
            String category = ExpenseStore.CATEGORIES[i];
            long amount = totals.get(category);
            if (amount <= 0) continue;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(4), 0, dp(7));

            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView name = text(category, 10, TEXT);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            top.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView value = text(formatRupees(amount), 10, MUTED);
            value.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            value.setGravity(Gravity.END);
            long previousAmount = ExpenseStore.categoryTotalsForMonth(
                    preferences,
                    expenseMonth.minusMonths(1)
            ).get(category);
            TextView trend = text(categoryTrendLabel(amount, previousAmount), 8, trendColor(amount, previousAmount));
            trend.setGravity(Gravity.END);
            trend.setPadding(0, dp(2), 0, 0);

            LinearLayout valueBox = new LinearLayout(this);
            valueBox.setOrientation(LinearLayout.VERTICAL);
            valueBox.setGravity(Gravity.END);
            valueBox.addView(value);
            valueBox.addView(trend);
            top.addView(valueBox);
            row.addView(top);

            LinearLayout track = new LinearLayout(this);
            track.setOrientation(LinearLayout.HORIZONTAL);
            track.setBackground(round(blend(SURFACE_2, BG, 0.10f), Color.TRANSPARENT, 999));

            float ratio = Math.max(0.03f, Math.min(1f, (float) amount / (float) max));
            View fill = new View(this);
            fill.setBackground(round(
                    i % 2 == 0 ? ACCENT : ACCENT_2,
                    Color.TRANSPARENT,
                    999
            ));
            track.addView(fill, new LinearLayout.LayoutParams(0, dp(6), ratio));
            track.addView(spacer(1, dp(6)), new LinearLayout.LayoutParams(0, dp(6), 1f - ratio));
            row.addView(track, new LinearLayout.LayoutParams(-1, dp(6)));

            categoryHost.addView(row);
        }
    }

    private LinearLayout expenseRow(ExpenseStore.Expense expense) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(5), dp(10), dp(5), dp(10));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(ripple(
                Color.TRANSPARENT,
                blend(SURFACE_2, BG, 0.20f),
                Color.TRANSPARENT,
                SMALL_RADIUS
        ));
        row.setOnClickListener(v -> {
            tap(v);
            showExpenseActions(expense);
        });

        TextView categoryMark = text(
                expense.category.substring(0, 1).toUpperCase(Locale.ENGLISH),
                11,
                BG
        );
        categoryMark.setGravity(Gravity.CENTER);
        categoryMark.setTypeface(Typeface.DEFAULT_BOLD);
        categoryMark.setBackground(round(
                expense.category.startsWith("Food") || expense.category.equals("Tea & Coffee")
                        ? ACCENT : ACCENT_2,
                Color.TRANSPARENT,
                999
        ));
        row.addView(categoryMark, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(11), 0, 0, 0);

        String primaryText = expense.merchant.trim().isEmpty()
                ? expense.category
                : expense.merchant.trim();
        TextView category = text(primaryText, 11, TEXT);
        category.setTypeface(Typeface.DEFAULT_BOLD);
        category.setMaxLines(1);
        category.setEllipsize(android.text.TextUtils.TruncateAt.END);
        copy.addView(category);

        String detail = expense.category;
        if (!expense.paymentMode.isEmpty()) detail += "  •  " + expense.paymentMode;
        if ("SMS".equals(expense.source) || "NOTIFICATION".equals(expense.source)) detail += "  •  AUTO";
        else if (!expense.note.trim().isEmpty()) detail += "  •  " + expense.note.trim();
        if (expense.availableBalancePaise >= 0L) {
            detail += "  •  Balance " + formatRupees(expense.availableBalancePaise);
        }

        TextView note = text(detail, 8, MUTED);
        note.setMaxLines(1);
        note.setEllipsize(android.text.TextUtils.TruncateAt.END);
        note.setPadding(0, dp(3), 0, 0);
        copy.addView(note);

        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

        boolean incoming = SmsTransactionParser.CREDIT.equals(expense.direction);
        TextView amount = text((incoming ? "+" : "") + formatRupees(expense.amountPaise),
                12, incoming ? ACCENT : TEXT);
        amount.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        amount.setGravity(Gravity.END);
        row.addView(amount);

        return row;
    }

    private void showExpenseActions(ExpenseStore.Expense expense) {
        LinearLayout sheet = dialogSheet();

        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        boolean incoming = SmsTransactionParser.CREDIT.equals(expense.direction);
        TextView title = text((incoming ? "+" : "") + formatRupees(expense.amountPaise),
                26, incoming ? ACCENT : TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView meta = text(
                expense.category + "  •  " + formatLongDate(expense.date)
                        + (expense.paymentMode.isEmpty() ? "" : "  •  " + expense.paymentMode),
                10,
                MUTED
        );
        meta.setPadding(0, dp(4), 0, 18);
        sheet.addView(meta);
        if (expense.availableBalancePaise >= 0L) {
            TextView balance = text(
                    "Available balance at alert · " + formatRupees(expense.availableBalancePaise),
                    9, MUTED
            );
            balance.setPadding(0, 0, 0, dp(12));
            sheet.addView(balance);
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        TextView edit = dialogAction("EDIT EXPENSE", false);
        TextView delete = dialogAction("DELETE", false);
        actions.addView(edit, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
        deleteParams.setMargins(dp(9), 0, 0, 0);
        actions.addView(delete, deleteParams);
        sheet.addView(actions);

        TextView cancel = dialogTextAction("CANCEL");
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(-1, dp(42));
        cancelParams.setMargins(0, dp(8), 0, 0);
        sheet.addView(cancel, cancelParams);

        Dialog dialog = showBottomSheet(sheet);
        edit.setOnClickListener(v -> {
            tap(v);
            dialog.dismiss();
            showExpenseEditor(expense);
        });
        delete.setOnClickListener(v -> {
            tap(v);
            dialog.dismiss();
            showDeleteExpenseConfirmation(expense);
        });
        cancel.setOnClickListener(v -> dialog.dismiss());
    }

    private void showDeleteExpenseConfirmation(ExpenseStore.Expense expense) {
        LinearLayout sheet = dialogSheet();

        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT_2);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        TextView title = text("Delete expense?", 23, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView message = text(
                (SmsTransactionParser.CREDIT.equals(expense.direction) ? "+" : "")
                        + formatRupees(expense.amountPaise) + "  •  " + expense.category
                        + "\n" + formatLongDate(expense.date),
                10,
                MUTED
        );
        message.setPadding(0, dp(6), 0, dp(19));
        sheet.addView(message);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        TextView cancel = dialogAction("KEEP IT", false);
        TextView confirm = dialogAction("DELETE", true);
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
        confirmParams.setMargins(dp(9), 0, 0, 0);
        actions.addView(confirm, confirmParams);
        sheet.addView(actions);

        Dialog dialog = showBottomSheet(sheet);
        cancel.setOnClickListener(v -> dialog.dismiss());
        confirm.setOnClickListener(v -> {
            hapticConfirm(v);
            final ExpenseStore.Expense deleted = expense;
            ExpenseStore.delete(preferences, expense.id);
            dialog.dismiss();
            refreshExpensesScreen();
            showFeedbackBar(
                    "Deleted " + formatRupees(deleted.amountPaise) + " · " + deleted.category,
                    "UNDO",
                    () -> {
                        ExpenseStore.upsert(preferences, deleted);
                        if ("expenses".equals(selectedScreen)) refreshExpensesScreen();
                    }
            );
        });
    }

    private void showExpenseEditor(ExpenseStore.Expense existing) {
        final String[] selectedCategory = {
                existing == null ? "Food & Drinks" : existing.category
        };
        final String[] selectedPayment = {
                existing == null ? "UPI" : existing.paymentMode
        };
        final LocalDate[] selectedDate = {
                existing == null ? LocalDate.now(zone) : existing.date
        };

        LinearLayout sheet = dialogSheet();

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT);
        heading.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout headingCopy = new LinearLayout(this);
        headingCopy.setOrientation(LinearLayout.VERTICAL);
        headingCopy.setPadding(dp(11), 0, 0, 0);

        TextView title = text(
                existing == null ? "Add expense" : "Edit expense",
                23,
                TEXT
        );
        title.setTypeface(Typeface.DEFAULT_BOLD);
        headingCopy.addView(title);

        TextView subtitle = text(
                "Log it in seconds. Everything stays on this phone.",
                9,
                MUTED
        );
        subtitle.setPadding(0, dp(3), 0, 0);
        headingCopy.addView(subtitle);

        heading.addView(headingCopy, new LinearLayout.LayoutParams(0, -2, 1f));
        sheet.addView(heading);

        EditText amount = field("0.00", true);
        amount.setInputType(
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
        );
        amount.setTextSize(30);
        amount.setGravity(Gravity.CENTER);
        amount.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        amount.setHintTextColor(blend(MUTED, BG, 0.08f));
        amount.setPadding(dp(15), 0, dp(15), 0);
        amount.setBackground(gradientRound(
                SURFACE_2,
                blend(SURFACE_2, ACCENT_BG, 0.35f),
                Color.TRANSPARENT,
                SMALL_RADIUS,
                themeGradientOrientation()
        ));
        if (existing != null) amount.setText(amountRupeesInput(existing.amountPaise));
        LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(-1, dp(72));
        amountParams.setMargins(0, dp(16), 0, dp(15));
        sheet.addView(amount, amountParams);

        final String[] splitSummary = {""};
        TextView splitStatus = dialogAction("SPLIT EXPENSE", false);
        LinearLayout.LayoutParams splitStatusParams = new LinearLayout.LayoutParams(-1, dp(42));
        splitStatusParams.setMargins(0, 0, 0, dp(14));
        if (existing == null || !SmsTransactionParser.CREDIT.equals(existing.direction)) {
            sheet.addView(splitStatus, splitStatusParams);
        }
        splitStatus.setOnClickListener(v -> {
            tap(v);
            showSplitExpenseDialog(amount, splitStatus, splitSummary);
        });

        TextView catLabel = dialogSectionLabel("CATEGORY");
        sheet.addView(catLabel);

        HorizontalScrollView categoryScroll = new HorizontalScrollView(this);
        categoryScroll.setHorizontalScrollBarEnabled(false);
        categoryScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout catGrid = new LinearLayout(this);
        catGrid.setOrientation(LinearLayout.HORIZONTAL);
        List<TextView> categoryChips = new java.util.ArrayList<>();

        for (int j = 0; j < ExpenseStore.CATEGORIES.length; j++) {
            int index = j;
            String label = ExpenseStore.CATEGORIES[j];
            TextView chip = dialogChoiceChip(label, label.equals(selectedCategory[0]));
            categoryChips.add(chip);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(dp(142), dp(40));
            if (j > 0) chipParams.setMargins(dp(7), 0, 0, 0);
            catGrid.addView(chip, chipParams);
            chip.setOnClickListener(v -> {
                selectedCategory[0] = ExpenseStore.CATEGORIES[index];
                for (TextView cchip : categoryChips) {
                    String value = cchip.getText().toString();
                    cchip.setBackground(choiceBackground(value.equals(selectedCategory[0])));
                    cchip.setTextColor(value.equals(selectedCategory[0]) ? ACCENT : TEXT);
                }
                tap(v);
            });
        }
        categoryScroll.addView(catGrid);
        sheet.addView(categoryScroll, new LinearLayout.LayoutParams(-1, dp(40)));

        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView date = dialogAction(
                "DATE  •  " + (selectedDate[0].equals(LocalDate.now(zone))
                        ? "TODAY" : formatLongDate(selectedDate[0])),
                false
        );
        dateRow.addView(date, new LinearLayout.LayoutParams(0, dp(44), 1f));

        TextView dateChange = dialogTextAction("CHANGE");
        LinearLayout.LayoutParams dateChangeParams = new LinearLayout.LayoutParams(dp(74), dp(44));
        dateChangeParams.setMargins(dp(8), 0, 0, 0);
        dateRow.addView(dateChange, dateChangeParams);
        LinearLayout.LayoutParams dateRowParams = new LinearLayout.LayoutParams(-1, dp(44));
        dateRowParams.setMargins(0, dp(15), 0, 0);
        sheet.addView(dateRow, dateRowParams);

        date.setOnClickListener(v -> showExpenseDatePicker(selectedDate, date));
        dateChange.setOnClickListener(v -> showExpenseDatePicker(selectedDate, date));

        TextView paymentLabel = dialogSectionLabel("PAID WITH");
        LinearLayout.LayoutParams paymentLabelParams = new LinearLayout.LayoutParams(-1, -2);
        paymentLabelParams.setMargins(0, dp(15), 0, dp(7));
        sheet.addView(paymentLabel, paymentLabelParams);

        HorizontalScrollView paymentScroll = new HorizontalScrollView(this);
        paymentScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout paymentRow = new LinearLayout(this);
        paymentScroll.addView(paymentRow);

        List<TextView> paymentChips = new java.util.ArrayList<>();
        for (int i = 0; i < ExpenseStore.PAYMENT_MODES.length; i++) {
            int index = i;
            String mode = ExpenseStore.PAYMENT_MODES[i];
            TextView chip = dialogChoiceChip(mode, mode.equals(selectedPayment[0]));
            paymentChips.add(chip);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(dp(92), dp(38));
            if (i > 0) chipParams.setMargins(dp(7), 0, 0, 0);
            paymentRow.addView(chip, chipParams);
            chip.setOnClickListener(v -> {
                selectedPayment[0] = ExpenseStore.PAYMENT_MODES[index];
                for (TextView pchip : paymentChips) {
                    boolean active = pchip.getText().toString().equals(selectedPayment[0]);
                    pchip.setBackground(choiceBackground(active));
                    pchip.setTextColor(active ? ACCENT : TEXT);
                }
                tap(v);
            });
        }
        LinearLayout.LayoutParams paymentScrollParams = new LinearLayout.LayoutParams(-1, dp(38));
        sheet.addView(paymentScroll, paymentScrollParams);

        EditText note = field("Optional note — e.g. lunch at college", false);
        note.setSingleLine(true);
        if (existing != null) note.setText(existing.note);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, dp(48));
        noteParams.setMargins(0, dp(14), 0, 0);
        sheet.addView(note, noteParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        TextView cancel = dialogTextAction("CANCEL");
        TextView save = dialogAction(
                existing == null ? "SAVE EXPENSE" : "SAVE CHANGES",
                true
        );
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(48), 1.45f);
        saveParams.setMargins(dp(8), 0, 0, 0);
        actions.addView(save, saveParams);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(48));
        actionsParams.setMargins(0, dp(17), 0, 0);
        sheet.addView(actions, actionsParams);

        Dialog dialog = showBottomSheet(sheet);
        amount.requestFocus();
        amount.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(amount, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 220);

        cancel.setOnClickListener(v -> {
            ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(amount.getWindowToken(), 0);
            dialog.dismiss();
        });

        save.setOnClickListener(v -> {
            try {
                long paise = ExpenseStore.parseAmountToPaise(
                        amount.getText().toString()
                );
                if (paise <= 0) {
                    amount.setError("Enter an amount greater than ₹0");
                    shake(v);
                    return;
                }

                long id = existing == null ? System.currentTimeMillis() : existing.id;
                String merchant = existing == null ? "" : existing.merchant;
                String source = existing == null ? "MANUAL" : existing.source;
                float confidence = existing == null ? 1.0f : existing.confidence;
                String fingerprint = existing == null ? "" : existing.fingerprint;

                if (!SmsTransactionParser.CREDIT.equals(existing == null
                        ? SmsTransactionParser.DEBIT : existing.direction)) {
                    ExpenseStore.learnMerchantCategory(preferences, merchant, selectedCategory[0]);
                }

                ExpenseStore.upsert(preferences, new ExpenseStore.Expense(
                        id,
                        paise,
                        selectedDate[0],
                        selectedCategory[0],
                        buildExpenseNote(note.getText().toString().trim(), splitSummary[0]),
                        selectedPayment[0],
                        merchant,
                        source,
                        confidence,
                        fingerprint,
                        existing == null ? SmsTransactionParser.DEBIT : existing.direction,
                        existing == null ? -1L : existing.availableBalancePaise
                ));

                ExpenseDailyAlertReceiver.maybeNotifyNow(this);

                expenseMonth = selectedDate[0].withDayOfMonth(1);
                hideKeyboard();
                dialog.dismiss();
                refreshExpensesScreen();
            } catch (Exception ignored) {
                amount.setError("Enter a valid amount, e.g. 120.50");
                shake(v);
            }
        });
    }

    private void showDailyLimitEditor() {
        LinearLayout sheet = dialogSheet();

        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        TextView title = text("Daily spending limit", 23, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView subtitle = text(
                "Your streak counts days that stay at or below this limit.",
                10,
                MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(15));
        sheet.addView(subtitle);

        EditText input = field("e.g. 350", true);
        input.setInputType(
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
        );
        input.setTextSize(28);
        input.setGravity(Gravity.CENTER);
        long current = ExpenseStore.dailyLimitPaise(preferences);
        if (current > 0L) input.setText(amountRupeesInput(current));
        sheet.addView(input, new LinearLayout.LayoutParams(-1, dp(68)));

        TextView hint = text(
                "Examples: ₹250 for a strict day • ₹350 for a flexible student budget",
                9,
                SUBTLE
        );
        hint.setPadding(0, dp(8), 0, 0);
        sheet.addView(hint);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView clear = dialogTextAction("CLEAR");
        TextView cancel = dialogTextAction("CANCEL");
        TextView save = dialogAction("SAVE LIMIT", true);
        actions.addView(clear, new LinearLayout.LayoutParams(0, dp(48), 0.82f));
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(48), 0.82f));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(48), 1.12f);
        saveParams.setMargins(dp(7), 0, 0, 0);
        actions.addView(save, saveParams);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(48));
        actionsParams.setMargins(0, dp(18), 0, 0);
        sheet.addView(actions, actionsParams);

        Dialog dialog = showBottomSheet(sheet);
        input.requestFocus();

        clear.setOnClickListener(v -> {
            ExpenseStore.setDailyLimitPaise(preferences, 0L);
            hideKeyboard();
            dialog.dismiss();
            refreshExpensesScreen();
        });
        cancel.setOnClickListener(v -> {
            hideKeyboard();
            dialog.dismiss();
        });
        save.setOnClickListener(v -> {
            try {
                long paise = ExpenseStore.parseAmountToPaise(input.getText().toString());
                ExpenseStore.setDailyLimitPaise(preferences, paise);
                hideKeyboard();
                dialog.dismiss();
                refreshExpensesScreen();
            } catch (Exception ignored) {
                input.setError("Enter a valid daily limit.");
                shake(v);
            }
        });
    }

    private void showDailyAlertEditor() {
        LinearLayout sheet = dialogSheet();

        ImageView icon = dialogIcon(R.drawable.ic_calendar, ACCENT);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        TextView title = text("Daily spending alerts", 23, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView subtitle = text(
                "At 8 PM, NextBell can tell you when today's spending reaches the alert threshold or exceeds your daily limit.",
                10,
                MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(15));
        sheet.addView(subtitle);

        long current = ExpenseStore.dailyAlertThresholdPaise(preferences);
        boolean enabled = ExpenseStore.dailyAlertsEnabled(preferences);
        final long[] selected = { enabled ? current : 0L };

        TextView state = text(
                selected[0] > 0L ? "ALERT AT  " + formatRupees(selected[0]) : "ALERTS OFF",
                16,
                TEXT
        );
        state.setTypeface(Typeface.DEFAULT_BOLD);
        state.setGravity(Gravity.CENTER);
        state.setBackground(round(SURFACE_2, Color.TRANSPARENT, SMALL_RADIUS));
        sheet.addView(state, new LinearLayout.LayoutParams(-1, dp(64)));

        LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"OFF", "₹50", "₹100"};
        long[] values = {0L, 5000L, 10000L};
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            TextView chip = dialogChoiceChip(labels[i], values[i] == selected[0]);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            if (i > 0) cp.setMargins(dp(7), 0, 0, 0);
            choices.addView(chip, cp);
            chip.setOnClickListener(v -> {
                selected[0] = values[index];
                state.setText(selected[0] > 0L
                        ? "ALERT AT  " + formatRupees(selected[0])
                        : "ALERTS OFF");
                for (int j = 0; j < choices.getChildCount(); j++) {
                    TextView other = (TextView) choices.getChildAt(j);
                    boolean activeChoice = j == index;
                    other.setBackground(choiceBackground(activeChoice));
                    other.setTextColor(activeChoice ? ACCENT : TEXT);
                }
                tap(v);
            });
        }
        LinearLayout.LayoutParams choicesParams = new LinearLayout.LayoutParams(-1, dp(44));
        choicesParams.setMargins(0, dp(14), 0, 0);
        sheet.addView(choices, choicesParams);

        TextView note = text(
                "The alert is local-only and uses your normal NextBell notification permission.",
                8,
                SUBTLE
        );
        note.setPadding(0, dp(9), 0, 0);
        sheet.addView(note);

        TextView save = dialogAction("SAVE ALERT SETTINGS", true);
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(-1, dp(48));
        saveParams.setMargins(0, dp(18), 0, 0);
        sheet.addView(save, saveParams);

        Dialog dialog = showBottomSheet(sheet);
        save.setOnClickListener(v -> {
            tap(v);
            ExpenseStore.setDailyAlertsEnabled(preferences, selected[0] > 0L);
            ExpenseStore.setDailyAlertThresholdPaise(preferences, selected[0]);
            ExpenseStore.setLastAlertNotifiedDate(
                    preferences,
                    selected[0] > 0L ? "" : ExpenseStore.lastAlertNotifiedDate(preferences)
            );
            NotificationScheduler.scheduleUpcoming(this);
            dialog.dismiss();
            refreshExpensesScreen();
        });
    }

    private void showWeeklyAllowanceEditor() {
        LinearLayout sheet = dialogSheet();
        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT_2);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));
        TextView title = text("Weekly allowance", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);
        TextView subtitle = text(
                "Track a pocket-money target from Monday through Sunday. This is a guide, not an account balance.",
                9, MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(14));
        sheet.addView(subtitle);

        EditText input = field("e.g. 2,500", true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setTextSize(27);
        input.setGravity(Gravity.CENTER);
        long current = ExpenseStore.weeklyAllowancePaise(preferences);
        if (current > 0L) input.setText(amountRupeesInput(current));
        sheet.addView(input, new LinearLayout.LayoutParams(-1, dp(64)));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView clear = dialogTextAction("CLEAR");
        TextView cancel = dialogTextAction("CANCEL");
        TextView save = dialogAction("SAVE ALLOWANCE", true);
        actions.addView(clear, new LinearLayout.LayoutParams(0, dp(46), 0.85f));
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(46), 0.85f));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(46), 1.3f);
        saveParams.setMargins(dp(7), 0, 0, 0);
        actions.addView(save, saveParams);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(46));
        actionsParams.setMargins(0, dp(14), 0, 0);
        sheet.addView(actions, actionsParams);

        Dialog dialog = showBottomSheet(sheet);
        clear.setOnClickListener(v -> {
            ExpenseStore.setWeeklyAllowancePaise(preferences, 0L);
            dialog.dismiss();
            refreshExpensesScreen();
        });
        cancel.setOnClickListener(v -> dialog.dismiss());
        save.setOnClickListener(v -> {
            try {
                ExpenseStore.setWeeklyAllowancePaise(preferences,
                        ExpenseStore.parseAmountToPaise(input.getText().toString()));
                hideKeyboard();
                dialog.dismiss();
                refreshExpensesScreen();
            } catch (Exception ignored) {
                input.setError("Enter a valid weekly amount.");
                shake(v);
            }
        });
    }

    private void showRecurringManager() {
        LinearLayout sheet = dialogSheet();

        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT_2);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        TextView title = text("Recurring expenses", 23, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView subtitle = text(
                "Rent, subscriptions and bills are generated once per month on their due day.",
                10,
                MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(12));
        sheet.addView(subtitle);

        final Dialog[] managerDialog = {null};

        LinearLayout quick = new LinearLayout(this);
        quick.setGravity(Gravity.CENTER_VERTICAL);

        TextView rent = dialogAction("+ RENT", false);
        TextView bill = dialogAction("+ BILL", false);
        quick.addView(rent, new LinearLayout.LayoutParams(0, dp(42), 1f));
        LinearLayout.LayoutParams billParams = new LinearLayout.LayoutParams(0, dp(42), 1f);
        billParams.setMargins(dp(7), 0, 0, 0);
        quick.addView(bill, billParams);
        sheet.addView(quick, new LinearLayout.LayoutParams(-1, dp(42)));

        rent.setOnClickListener(v -> {
            tap(v);
            if (managerDialog[0] != null) managerDialog[0].dismiss();
            showRecurringEditor(null, "Rent", "Home & Bills", 5);
        });
        bill.setOnClickListener(v -> {
            tap(v);
            if (managerDialog[0] != null) managerDialog[0].dismiss();
            showRecurringEditor(null, "Internet / Wi-Fi", "Home & Bills", 10);
        });

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        List<RecurringExpenseStore.Rule> rules = RecurringExpenseStore.load(preferences);
        List<RecurringExpenseStore.Candidate> candidates =
                RecurringExpenseStore.detectMonthlyCandidates(ExpenseStore.load(preferences));

        if (rules.isEmpty() && candidates.isEmpty()) {
            TextView empty = text(
                    "No recurring expenses yet. Start with rent or a regular bill above.",
                    9,
                    MUTED
            );
            empty.setPadding(0, dp(15), 0, dp(15));
            list.addView(empty);
        } else {
            for (RecurringExpenseStore.Rule rule : rules) {
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(9), 0, dp(9));

                LinearLayout copy = new LinearLayout(this);
                copy.setOrientation(LinearLayout.VERTICAL);

                TextView rowTitle = text(rule.title, 11, TEXT);
                rowTitle.setTypeface(Typeface.DEFAULT_BOLD);
                copy.addView(rowTitle);

                TextView rowMeta = text(
                        formatRupees(rule.amountPaise) + "  •  Day " + rule.dayOfMonth
                                + "  •  " + rule.category
                                + (rule.active ? "" : "  •  PAUSED"),
                        8,
                        rule.active ? MUTED : SUBTLE
                );
                rowMeta.setPadding(0, dp(3), 0, 0);
                copy.addView(rowMeta);

                row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

                TextView edit = dialogTextAction("EDIT");
                row.addView(edit, new LinearLayout.LayoutParams(dp(62), dp(42)));
                edit.setOnClickListener(v -> {
                    tap(v);
                    if (managerDialog[0] != null) managerDialog[0].dismiss();
                    showRecurringEditor(rule, null, null, rule.dayOfMonth);
                });

                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
                rp.setMargins(0, dp(2), 0, 0);
                list.addView(row, rp);
            }
        }

        if (!candidates.isEmpty()) {
            TextView detectedTitle = text("Possible monthly repeats", 12, TEXT);
            detectedTitle.setTypeface(Typeface.DEFAULT_BOLD);
            detectedTitle.setPadding(0, dp(13), 0, dp(2));
            list.addView(detectedTitle);
            TextView detectedHint = text(
                    "Patterns are suggestions. Review an item before turning it into a recurring bill.",
                    8, MUTED
            );
            detectedHint.setPadding(0, 0, 0, dp(6));
            list.addView(detectedHint);
            for (RecurringExpenseStore.Candidate candidate : candidates) {
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(7), 0, dp(7));
                LinearLayout copy = new LinearLayout(this);
                copy.setOrientation(LinearLayout.VERTICAL);
                TextView name = text(candidate.merchant, 10, TEXT);
                name.setTypeface(Typeface.DEFAULT_BOLD);
                copy.addView(name);
                TextView meta = text(
                        formatRupees(candidate.suggestedAmountPaise) + "  ·  "
                                + candidate.occurrences + " monthly payments",
                        8, MUTED
                );
                copy.addView(meta);
                row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView addCandidate = dialogTextAction("REVIEW");
                row.addView(addCandidate, new LinearLayout.LayoutParams(dp(70), dp(38)));
                addCandidate.setOnClickListener(v -> {
                    tap(v);
                    if (managerDialog[0] != null) managerDialog[0].dismiss();
                    showRecurringEditor(null, candidate.merchant, candidate.category,
                            Math.min(28, candidate.latestDate.getDayOfMonth()),
                            candidate.suggestedAmountPaise);
                });
                list.addView(row);
            }
        }

        sheet.addView(list);

        TextView add = dialogAction("+ ADD RECURRING", true);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-1, dp(48));
        addParams.setMargins(0, dp(12), 0, 0);
        sheet.addView(add, addParams);

        TextView done = dialogTextAction("DONE");
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(-1, dp(42));
        doneParams.setMargins(0, dp(6), 0, 0);
        sheet.addView(done, doneParams);

        Dialog dialog = showBottomSheet(sheet);
        managerDialog[0] = dialog;
        add.setOnClickListener(v -> {
            tap(v);
            dialog.dismiss();
            showRecurringEditor(null, null, null, 1);
        });
        done.setOnClickListener(v -> dialog.dismiss());
    }

    private void showRecurringEditor(
            RecurringExpenseStore.Rule existing,
            String presetTitle,
            String presetCategory,
            int presetDay
    ) {
        showRecurringEditor(existing, presetTitle, presetCategory, presetDay, 0L);
    }

    private void showRecurringEditor(
            RecurringExpenseStore.Rule existing,
            String presetTitle,
            String presetCategory,
            int presetDay,
            long presetAmountPaise
    ) {
        LinearLayout sheet = dialogSheet();

        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        TextView title = text(
                existing == null ? "Add recurring expense" : "Edit recurring expense",
                23,
                TEXT
        );
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView subtitle = text(
                "Generated once per month on the selected day. Day 28 is the latest supported due date.",
                9,
                MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(15));
        sheet.addView(subtitle);

        EditText name = field("Name — e.g. Rent", false);
        if (existing != null) name.setText(existing.title);
        else if (presetTitle != null) name.setText(presetTitle);
        sheet.addView(name, new LinearLayout.LayoutParams(-1, dp(50)));

        EditText amount = field("Amount", true);
        amount.setInputType(
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
        );
        if (existing != null) amount.setText(amountRupeesInput(existing.amountPaise));
        else if (presetAmountPaise > 0L) amount.setText(amountRupeesInput(presetAmountPaise));
        LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(-1, dp(50));
        amountParams.setMargins(0, dp(9), 0, 0);
        sheet.addView(amount, amountParams);

        EditText day = field("Day of month (1–28)", true);
        day.setText(String.valueOf(existing == null ? presetDay : existing.dayOfMonth));
        LinearLayout.LayoutParams dayParams = new LinearLayout.LayoutParams(-1, dp(50));
        dayParams.setMargins(0, dp(9), 0, 0);
        sheet.addView(day, dayParams);

        TextView category = choiceField(
                "Category",
                existing != null ? existing.category
                        : (presetCategory == null ? "Home & Bills" : presetCategory)
        );
        LinearLayout.LayoutParams categoryParams = fieldLikeParams();
        categoryParams.setMargins(0, dp(9), 0, 0);
        sheet.addView(category, categoryParams);

        TextView payment = choiceField(
                "Payment method",
                existing == null ? "UPI" : existing.paymentMode
        );
        LinearLayout.LayoutParams paymentParams = fieldLikeParams();
        paymentParams.setMargins(0, dp(9), 0, 0);
        sheet.addView(payment, paymentParams);

        EditText note = field("Optional note", false);
        if (existing != null) note.setText(existing.note);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, dp(48));
        noteParams.setMargins(0, dp(9), 0, 0);
        sheet.addView(note, noteParams);

        final boolean[] active = { existing == null || existing.active };
        TextView state = dialogAction(active[0] ? "ACTIVE" : "PAUSED", false);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(-1, dp(42));
        stateParams.setMargins(0, dp(10), 0, 0);
        sheet.addView(state, stateParams);
        state.setOnClickListener(v -> {
            active[0] = !active[0];
            state.setText(active[0] ? "ACTIVE" : "PAUSED");
            tap(v);
        });

        category.setOnClickListener(v ->
                showExpenseChoice(
                        "Choose category",
                        ExpenseStore.CATEGORIES,
                        category
                )
        );
        payment.setOnClickListener(v ->
                showExpenseChoice(
                        "Paid with",
                        ExpenseStore.PAYMENT_MODES,
                        payment
                )
        );

        final Dialog[] editorDialog = {null};

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView cancel = dialogTextAction("CANCEL");
        TextView save = dialogAction("SAVE RECURRING", true);
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(48), 0.9f));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(48), 1.25f);
        saveParams.setMargins(dp(8), 0, 0, 0);
        actions.addView(save, saveParams);
        if (existing != null) {
            TextView remove = dialogTextAction("DELETE");
            LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(0, dp(48), 0.72f);
            removeParams.setMargins(dp(8), 0, 0, 0);
            actions.addView(remove, removeParams);
            remove.setOnClickListener(v -> {
                tap(v);
                RecurringExpenseStore.delete(preferences, existing.id);
                if (editorDialog[0] != null) editorDialog[0].dismiss();
                showRecurringManager();
            });
        }
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(48));
        actionsParams.setMargins(0, dp(16), 0, 0);
        sheet.addView(actions, actionsParams);

        Dialog dialog = showBottomSheet(sheet);
        editorDialog[0] = dialog;
        cancel.setOnClickListener(v -> dialog.dismiss());

        save.setOnClickListener(v -> {
            try {
                String titleValue = name.getText().toString().trim();
                if (titleValue.isEmpty()) throw new IllegalArgumentException("name");

                long paise = ExpenseStore.parseAmountToPaise(amount.getText().toString());
                int dayValue = Integer.parseInt(day.getText().toString().trim());
                if (paise <= 0L || dayValue < 1 || dayValue > 28) {
                    throw new IllegalArgumentException("value");
                }

                long id = existing == null
                        ? System.currentTimeMillis()
                        : existing.id;

                RecurringExpenseStore.upsert(
                        preferences,
                        new RecurringExpenseStore.Rule(
                                id,
                                titleValue,
                                paise,
                                dayValue,
                                category.getText().toString(),
                                payment.getText().toString(),
                                note.getText().toString().trim(),
                                active[0],
                                existing == null ? "" : existing.lastGeneratedMonth
                        )
                );

                hideKeyboard();
                dialog.dismiss();
                refreshExpensesScreen();
            } catch (Exception ignored) {
                name.setError("Check the recurring expense details.");
                shake(v);
            }
        });
    }

    private void showSplitExpenseDialog(
            EditText amountTarget,
            TextView statusTarget,
            String[] splitSummary
    ) {
        LinearLayout sheet = dialogSheet();

        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT_2);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        TextView title = text("Split expense", 23, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView subtitle = text(
                "Record only your share while keeping the original total in the note.",
                10,
                MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(14));
        sheet.addView(subtitle);

        EditText total = field("Total amount", true);
        total.setInputType(
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
        );
        total.setText(amountTarget.getText().toString());
        total.setTextSize(22);
        total.setGravity(Gravity.CENTER);
        sheet.addView(total, new LinearLayout.LayoutParams(-1, dp(58)));

        EditText people = field("Number of people", true);
        people.setText("2");
        LinearLayout.LayoutParams peopleParams = new LinearLayout.LayoutParams(-1, dp(50));
        peopleParams.setMargins(0, dp(9), 0, 0);
        sheet.addView(people, peopleParams);

        TextView result = text("YOUR SHARE  •  —", 13, ACCENT);
        result.setTypeface(Typeface.DEFAULT_BOLD);
        result.setGravity(Gravity.CENTER);
        result.setPadding(0, dp(15), 0, dp(12));
        sheet.addView(result);

        TextView apply = dialogAction("USE MY SHARE", true);
        sheet.addView(apply, new LinearLayout.LayoutParams(-1, dp(48)));

        Dialog dialog = showBottomSheet(sheet);
        apply.setOnClickListener(v -> {
            try {
                long totalPaise = ExpenseStore.parseAmountToPaise(total.getText().toString());
                int count = Integer.parseInt(people.getText().toString().trim());
                if (totalPaise <= 0L || count < 2 || count > 100) {
                    throw new IllegalArgumentException("split");
                }

                long sharePaise = Math.round(totalPaise / (double) count);
                result.setText("YOUR SHARE  •  " + formatRupees(sharePaise));
                amountTarget.setText(amountRupeesInput(sharePaise));
                splitSummary[0] = "Split " + count + " ways • total " + formatRupees(totalPaise);
                statusTarget.setText("SPLIT  •  " + count + " ways");
                tap(v);
                dialog.dismiss();
            } catch (Exception ignored) {
                total.setError("Enter a valid total.");
                shake(v);
            }
        });
    }

    private String buildExpenseNote(String note, String splitSummary) {
        String base = note == null ? "" : note.trim();
        if (splitSummary == null || splitSummary.trim().isEmpty()) return base;
        if (base.isEmpty()) return splitSummary.trim();
        return base + "  •  " + splitSummary.trim();
    }

    private void showExpenseChoice(
            String title,
            String[] options,
            TextView target
    ) {
        final String[] selected = { target.getText().toString() };
        LinearLayout sheet = dialogSheet();

        TextView heading = text(title, 23, TEXT);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(heading);

        LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.VERTICAL);
        for (String option : options) {
            TextView row = dialogChoiceChip(option, option.equals(selected[0]));
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(46));
            rowParams.setMargins(0, dp(7), 0, 0);
            choices.addView(row, rowParams);
            row.setOnClickListener(v -> {
                target.setText(option);
                tap(v);
                ((Dialog) v.getTag()).dismiss();
            });
            row.setTag(null);
        }
        sheet.addView(choices);

        TextView cancel = dialogTextAction("CANCEL");
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(-1, dp(42));
        cancelParams.setMargins(0, dp(9), 0, 0);
        sheet.addView(cancel, cancelParams);

        Dialog dialog = showBottomSheet(sheet);
        for (int i = 0; i < choices.getChildCount(); i++) {
            choices.getChildAt(i).setTag(dialog);
        }
        cancel.setOnClickListener(v -> dialog.dismiss());
    }

    private TextView choiceField(String label, String value) {
        TextView field = text(value, 13, TEXT);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        field.setPadding(dp(13), 0, dp(13), 0);
        field.setBackground(ripple(
                SURFACE_2,
                blend(SURFACE_2, BG, 0.18f),
                Color.TRANSPARENT,
                SMALL_RADIUS
        ));
        field.setContentDescription(label + ": " + value);
        field.setClickable(true);
        field.setFocusable(true);
        return field;
    }

    private LinearLayout.LayoutParams fieldLikeParams() {
        return new LinearLayout.LayoutParams(-1, dp(50));
    }

    private void showBudgetEditor() {
        LinearLayout sheet = dialogSheet();

        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        TextView title = text("Monthly budget", 23, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView subtitle = text(
                "How much do you want to allow yourself for " +
                        expenseMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)) + "?",
                10,
                MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(15));
        sheet.addView(subtitle);

        EditText input = field("0", true);
        input.setInputType(
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
        );
        input.setTextSize(29);
        input.setGravity(Gravity.CENTER);
        input.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        long current = ExpenseStore.budgetPaise(preferences, expenseMonth);
        if (current > 0) input.setText(amountRupeesInput(current));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, dp(68));
        sheet.addView(input, inputParams);

        TextView presetLabel = dialogSectionLabel("QUICK LIMIT");
        LinearLayout.LayoutParams presetLabelParams = new LinearLayout.LayoutParams(-1, -2);
        presetLabelParams.setMargins(0, dp(16), 0, dp(7));
        sheet.addView(presetLabel, presetLabelParams);

        HorizontalScrollView presetsScroll = new HorizontalScrollView(this);
        presetsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout presets = new LinearLayout(this);
        presetsScroll.addView(presets);
        int[] values = {3000, 5000, 8000, 10000, 15000, 20000};
        for (int value : values) {
            TextView chip = dialogChoiceChip("₹" + value, false);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(dp(82), dp(38));
            if (presets.getChildCount() > 0) chipParams.setMargins(dp(7), 0, 0, 0);
            presets.addView(chip, chipParams);
            chip.setOnClickListener(v -> {
                input.setText(String.valueOf(value));
                input.setSelection(input.length());
                tap(v);
            });
        }
        sheet.addView(presetsScroll, new LinearLayout.LayoutParams(-1, dp(38)));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView clear = dialogTextAction("CLEAR");
        TextView cancel = dialogTextAction("CANCEL");
        TextView save = dialogAction("SAVE BUDGET", true);
        actions.addView(clear, new LinearLayout.LayoutParams(0, dp(48), 0.85f));
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(48), 0.85f));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(48), 1.25f);
        saveParams.setMargins(dp(7), 0, 0, 0);
        actions.addView(save, saveParams);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(48));
        actionsParams.setMargins(0, dp(18), 0, 0);
        sheet.addView(actions, actionsParams);

        Dialog dialog = showBottomSheet(sheet);
        input.requestFocus();

        clear.setOnClickListener(v -> {
            ExpenseStore.setBudgetPaise(preferences, expenseMonth, 0L);
            hideKeyboard();
            dialog.dismiss();
            refreshExpensesScreen();
        });
        cancel.setOnClickListener(v -> {
            hideKeyboard();
            dialog.dismiss();
        });
        save.setOnClickListener(v -> {
            try {
                long paise = ExpenseStore.parseAmountToPaise(input.getText().toString());
                ExpenseStore.setBudgetPaise(preferences, expenseMonth, paise);
                hideKeyboard();
                dialog.dismiss();
                refreshExpensesScreen();
            } catch (Exception ignored) {
                input.setError("Enter a valid budget.");
                shake(v);
            }
        });
    }

    private LinearLayout dialogSheet() {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(20), dp(18), dp(20), dp(16));
        sheet.setBackground(gradientRound(
                SURFACE,
                SURFACE_2,
                BORDER,
                CARD_RADIUS,
                GradientDrawable.Orientation.TL_BR
        ));
        sheet.setElevation(dp(CARD_ELEVATION + 8));
        return sheet;
    }

    private Dialog showBottomSheet(View sheet) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        // All bottom sheets live inside a height-capped scroll container. Long
        // menus and forms remain reachable on short phones and when the keyboard opens.
        ScrollView sheetScroll = new ScrollView(this);
        sheetScroll.setFillViewport(true);
        sheetScroll.setClipToPadding(false);
        sheetScroll.setVerticalScrollBarEnabled(true);
        sheetScroll.setSmoothScrollingEnabled(true);
        sheetScroll.addView(sheet, new ScrollView.LayoutParams(-1, -2));
        dialog.setContentView(sheetScroll);
        dialog.setCanceledOnTouchOutside(true);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.width = WindowManager.LayoutParams.MATCH_PARENT;
            int screenHeight = getResources().getDisplayMetrics().heightPixels;
            attrs.height = Math.min(dp(740), Math.max(dp(320), screenHeight - dp(56)));
            attrs.gravity = Gravity.BOTTOM;
            attrs.dimAmount = 0.52f;
            window.setAttributes(attrs);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                            WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
            );
        }

        if (reducedMotion) {
            sheet.setAlpha(1f);
            sheet.setTranslationY(0f);
            sheet.setScaleX(1f);
            sheet.setScaleY(1f);
        } else {
            sheet.setAlpha(0f);
            sheet.setTranslationY(dp(90));
            sheet.setScaleX(0.985f);
            sheet.setScaleY(0.985f);
            dialog.setOnDismissListener(d -> sheet.animate()
                    .alpha(0f)
                    .translationY(dp(55))
                    .setDuration(170)
                    .start());
        }

        dialog.show();
        if (!reducedMotion) {
            sheet.animate()
                    .alpha(1f)
                    .translationY(0)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(340)
                    .setInterpolator(new OvershootInterpolator(0.75f))
                    .start();
        }
        return dialog;
    }

    private ImageView dialogIcon(int resId, int tint) {
        ImageView icon = new ImageView(this);
        icon.setImageResource(resId);
        icon.setColorFilter(tint);
        icon.setPadding(dp(10), dp(10), dp(10), dp(10));
        icon.setBackground(round(ACCENT_BG, Color.TRANSPARENT, 999));
        return icon;
    }

    private LinearLayout.LayoutParams dialogMarginParams(
            int size, int left, int top, int bottom
    ) {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(dp(size), dp(size));
        params.setMargins(dp(left), dp(top), dp(left), dp(bottom));
        return params;
    }

    private TextView dialogSectionLabel(String value) {
        TextView label = sectionLabel(value);
        label.setTextColor(MUTED);
        return label;
    }

    private TextView dialogAction(String value, boolean primary) {
        TextView button = actionButton(value, primary);
        button.setTextSize(10);
        return button;
    }

    private TextView dialogTextAction(String value) {
        TextView button = text(value, 10, ACCENT);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        button.setLetterSpacing(0.06f);
        button.setBackground(ripple(
                Color.TRANSPARENT,
                blend(ACCENT_BG, BG, 0.22f),
                Color.TRANSPARENT,
                SMALL_RADIUS
        ));
        installPressAnimation(button);
        return button;
    }

    private TextView dialogChoiceChip(String value, boolean selected) {
        TextView chip = text(value, 9, selected ? ACCENT : TEXT);
        chip.setGravity(Gravity.CENTER);
        chip.setTypeface(Typeface.create(
                "sans-serif-medium",
                Typeface.BOLD
        ));
        chip.setSingleLine(true);
        chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
        chip.setPadding(dp(7), dp(4), dp(7), dp(4));
        chip.setBackground(choiceBackground(selected));
        chip.setClickable(true);
        chip.setFocusable(true);
        installPressAnimation(chip);
        return chip;
    }

    private GradientDrawable choiceBackground(boolean selected) {
        return round(
                selected ? ACCENT_BG : SURFACE_2,
                selected ? blend(ACCENT, BG, 0.48f) : Color.TRANSPARENT,
                selected ? BUTTON_RADIUS : SMALL_RADIUS
        );
    }

    private void showExpenseDatePicker(final LocalDate[] selectedDate, final TextView target) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = dialogSheet();

        TextView title = text("Choose date", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        DatePicker picker = new DatePicker(this);
        picker.init(
                selectedDate[0].getYear(),
                selectedDate[0].getMonthValue() - 1,
                selectedDate[0].getDayOfMonth(),
                null
        );
        sheet.addView(picker, new LinearLayout.LayoutParams(-1, dp(300)));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView cancel = dialogTextAction("CANCEL");
        TextView done = dialogAction("USE DATE", true);
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(0, dp(48), 1.2f);
        doneParams.setMargins(dp(8), 0, 0, 0);
        actions.addView(done, doneParams);
        sheet.addView(actions, new LinearLayout.LayoutParams(-1, dp(48)));

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.width = WindowManager.LayoutParams.MATCH_PARENT;
            attrs.height = WindowManager.LayoutParams.WRAP_CONTENT;
            attrs.gravity = Gravity.BOTTOM;
            attrs.dimAmount = 0.52f;
            window.setAttributes(attrs);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        if (reducedMotion) {
            sheet.setAlpha(1f);
            sheet.setTranslationY(0f);
        } else {
            sheet.setAlpha(0f);
            sheet.setTranslationY(dp(60));
            dialog.setOnShowListener(d -> sheet.animate()
                    .alpha(1f).translationY(0)
                    .setDuration(280)
                    .setInterpolator(new DecelerateInterpolator())
                    .start());
        }

        cancel.setOnClickListener(v -> dialog.dismiss());
        done.setOnClickListener(v -> {
            selectedDate[0] = LocalDate.of(
                    picker.getYear(),
                    picker.getMonth() + 1,
                    picker.getDayOfMonth()
            );
            target.setText(
                    "DATE  •  " + (selectedDate[0].equals(LocalDate.now(zone))
                            ? "TODAY" : formatLongDate(selectedDate[0]))
            );
            dialog.dismiss();
        });

        dialog.show();
    }

    private void shake(View view) {
        if (view == null || reducedMotion) return;
        view.animate().cancel();
        view.animate()
                .translationX(dp(8))
                .setDuration(55)
                .withEndAction(() -> view.animate()
                        .translationX(-dp(8))
                        .setDuration(55)
                        .withEndAction(() -> view.animate()
                                .translationX(dp(4))
                                .setDuration(45)
                                .withEndAction(() -> view.animate()
                                        .translationX(0)
                                        .setDuration(55)
                                        .start())
                                .start())
                        .start())
                .start();
    }

    private void hideKeyboard() {
        View current = getCurrentFocus();
        if (current != null) {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(current.getWindowToken(), 0);
            current.clearFocus();
        }
    }

    private String dateLabel(LocalDate date) {
        LocalDate today = LocalDate.now(zone);
        if (date.equals(today)) return "TODAY";
        if (date.equals(today.minusDays(1))) return "YESTERDAY";
        return date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))
                .toUpperCase(Locale.ENGLISH);
    }

    private String formatLongDate(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
    }

    private String amountRupeesInput(long paise) {
        BigDecimal value = BigDecimal.valueOf(paise, 2);
        return value.stripTrailingZeros().toPlainString();
    }

    private String formatRupees(long paise) {
        long whole = Math.abs(paise) / 100L;
        int cents = (int) (Math.abs(paise) % 100L);
        String value = NumberFormat.getIntegerInstance(Locale.ENGLISH).format(whole);
        if (cents > 0) {
            value += "." + (cents < 10 ? "0" : "") + cents;
        }
        return (paise < 0 ? "-₹" : "₹") + value;
    }

    private void showFirebaseSyncDialog() {
        if (firebaseSyncManager == null || !firebaseSyncManager.isAvailable()) {
            new AlertDialog.Builder(this)
                    .setTitle("Firebase setup required")
                    .setMessage("To connect the website and Android app, add your Firebase Android configuration file at "
                            + "android/app/google-services.json, then rebuild NextBell. Use the same Firebase project "
                            + "and enable Email/Password under Firebase Authentication. The website also needs the "
                            + "Web app values in src/firebaseConfig.js.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        FirebaseUser currentUser = firebaseSyncManager.currentUser();
        if (currentUser != null) {
            new AlertDialog.Builder(this)
                    .setTitle("NextBell Cloud Sync")
                    .setMessage("Signed in as " + currentUser.getEmail()
                            + "\n\nExpenses (including parsed transaction details), planner tasks and profile settings sync with the website.")
                    .setNegativeButton("Close", null)
                    .setNeutralButton("Delete account & cloud data", (dialog, which) -> openAccountDeletionPage())
                    .setPositiveButton("Sign out", (dialog, which) -> {
                        firebaseSyncManager.signOut();
                        Toast.makeText(this, "Signed out. Local data remains on this phone.",
                                Toast.LENGTH_LONG).show();
                        buildSettingsScreen();
                    })
                    .show();
            return;
        }

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(12), dp(22), dp(4));

        EditText emailInput = new EditText(this);
        emailInput.setSingleLine(true);
        emailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        emailInput.setHint("Email address");
        form.addView(emailInput, new LinearLayout.LayoutParams(-1, dp(52)));

        EditText passwordInput = new EditText(this);
        passwordInput.setSingleLine(true);
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passwordInput.setHint("Password (6+ characters)");
        form.addView(passwordInput, new LinearLayout.LayoutParams(-1, dp(52)));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Connect NextBell")
                .setMessage("Use the same email and password on the website and Android app.")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Sign in", null)
                .setNeutralButton("Create account", null)
                .create();

        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String email = emailInput.getText().toString().trim();
                String password = passwordInput.getText().toString();
                if (email.isEmpty() || password.isEmpty()) {
                    Toast.makeText(this, "Enter your email and password.", Toast.LENGTH_SHORT).show();
                    return;
                }
                firebaseSyncManager.signIn(email, password).addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Connected to NextBell Cloud.", Toast.LENGTH_LONG).show();
                        dialog.dismiss();
                        if ("campus".equals(selectedScreen)) buildCampusScreen();
                        else buildSettingsScreen();
                    } else {
                        String message = task.getException() == null ? "Sign in failed."
                                : task.getException().getLocalizedMessage();
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    }
                });
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                String email = emailInput.getText().toString().trim();
                String password = passwordInput.getText().toString();
                if (email.isEmpty() || password.length() < 6) {
                    Toast.makeText(this, "Enter a valid email and a password with at least 6 characters.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                firebaseSyncManager.createAccount(email, password).addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "NextBell Cloud account created.", Toast.LENGTH_LONG).show();
                        dialog.dismiss();
                        if ("campus".equals(selectedScreen)) buildCampusScreen();
                        else buildSettingsScreen();
                    } else {
                        String message = task.getException() == null ? "Account creation failed."
                                : task.getException().getLocalizedMessage();
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    }
                });
            });
        });
        dialog.show();
    }

    private void buildCollegeScreen() {
        LinearLayout page = scrollPage();

        TextView eyebrow = sectionLabel("YOUR CAMPUS");
        eyebrow.setTextColor(ACCENT);
        page.addView(eyebrow);

        TextView title = text("College", themeHeadingSize(), TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(5), 0, 0);
        page.addView(title);

        TextView subtitle = text(
                "Your timetable, class reminders and student records follow this college profile.",
                11, MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(18));
        page.addView(subtitle);

        LinearLayout collegeCard = cardColumn();
        TextView collegeName = text(CollegeCatalog.name(getCollegeId()), 17, TEXT);
        collegeName.setTypeface(Typeface.DEFAULT_BOLD);
        collegeCard.addView(collegeName);
        TextView academic = text(CollegeCatalog.academicLabel(getCollegeId()), 10, ACCENT);
        academic.setPadding(0, dp(7), 0, 0);
        collegeCard.addView(academic);
        TextView studentGroup = text(getStudentGroupLabel(), 11, MUTED);
        studentGroup.setPadding(0, dp(8), 0, dp(13));
        collegeCard.addView(studentGroup);
        TextView change = actionButton("EDIT STUDENT PROFILE", true);
        collegeCard.addView(change, new LinearLayout.LayoutParams(-1, CONTROL_HEIGHT_DP()));
        change.setOnClickListener(v -> {
            tap(v);
            showEditProfile();
        });
        page.addView(collegeCard, sectionParams(0, 20));

        page.addView(sectionLabel("TIMETABLE COVERAGE"), sectionParams(0, 8));
        LinearLayout timetableCard = cardColumn();
        TextView timetableTitle = text("Academic schedule", 14, TEXT);
        timetableTitle.setTypeface(Typeface.DEFAULT_BOLD);
        timetableCard.addView(timetableTitle);

        String coverage = CollegeCatalog.timetableDescription(getCollegeId());
        TextView coverageText = text(coverage, 10, MUTED);
        coverageText.setPadding(0, dp(6), 0, dp(13));
        timetableCard.addView(coverageText);
        TextView openWeek = actionButton("OPEN TIMETABLE", false);
        timetableCard.addView(openWeek, new LinearLayout.LayoutParams(-1, CONTROL_HEIGHT_DP()));
        openWeek.setOnClickListener(v -> {
            tap(v);
            navigate("week");
        });
        page.addView(timetableCard, sectionParams(0, 20));

        page.addView(sectionLabel("PERSONALISED FEATURES"), sectionParams(0, 8));
        LinearLayout features = cardColumn();
        String featureCopy = "• Home and Week use the selected college timetable\n"
                + "• Next-class countdown follows your weekly schedule\n"
                + "• Class reminders and the home-screen widget use the same schedule\n"
                + (CollegeCatalog.DYPIT.equals(getCollegeId())
                    ? "• Choose the practical group printed on your timetable"
                    : "• Your roll number selects the NMIET practical batch");
        TextView featureText = text(featureCopy, 10, MUTED);
        featureText.setLineSpacing(dp(5), 1f);
        features.addView(featureText);
        page.addView(features, sectionParams(0, 20));

        LinearLayout campusInfo = cardColumn();
        TextView campusTitle = text("Campus information", 13, TEXT);
        campusTitle.setTypeface(Typeface.DEFAULT_BOLD);
        campusInfo.addView(campusTitle);
        String campusDescription = CollegeCatalog.DYPIT.equals(getCollegeId())
                ? "Room and wing details are displayed only where they are listed in the supplied D. Y. Patil master timetable."
                : "Campus room and map details can be added as verified NMIET information becomes available.";
        TextView campusText = text(campusDescription, 9, MUTED);
        campusText.setPadding(0, dp(5), 0, 0);
        campusInfo.addView(campusText);
        page.addView(campusInfo, sectionParams(0, 18));

        addBottomSpace(page);
    }

    private void buildSettingsScreen() {
        LinearLayout page = scrollPage();

        TextView eyebrow = sectionLabel(THEME_TAGS[themeIndex] + "  •  PERSONALISE");
        eyebrow.setTextColor(ACCENT);
        page.addView(eyebrow);

        TextView title = text("Settings", themeHeadingSize(), TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(5), 0, 0);
        page.addView(title);

        TextView subtitle = text(
                "Make your profile, colours and reminders your own.",
                12,
                MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(21));
        page.addView(subtitle);

        page.addView(sectionLabel("CLOUD SYNC"), sectionParams(0, 8));
        LinearLayout cloudCard = cardColumn();
        TextView cloudTitle = text(
                firebaseSyncManager != null && firebaseSyncManager.currentUser() != null
                        ? firebaseSyncManager.currentUser().getEmail() : "Website + Android",
                14, TEXT
        );
        cloudTitle.setTypeface(Typeface.DEFAULT_BOLD);
        cloudCard.addView(cloudTitle);

        TextView cloudDescription = text(
                firebaseSyncManager == null ? "Firebase is not initialized."
                        : firebaseSyncManager.status(),
                10, MUTED
        );
        cloudDescription.setPadding(0, dp(4), 0, dp(10));
        cloudCard.addView(cloudDescription);

        LinearLayout cloudActions = new LinearLayout(this);
        cloudActions.setGravity(Gravity.CENTER_VERTICAL);
        cloudActions.setOrientation(LinearLayout.HORIZONTAL);
        TextView cloudButton = actionButton(
                firebaseSyncManager != null && firebaseSyncManager.currentUser() != null
                        ? "MANAGE" : "CONNECT",
                false
        );
        cloudActions.addView(cloudButton, new LinearLayout.LayoutParams(dp(112), CONTROL_HEIGHT_DP()));
        cloudButton.setOnClickListener(v -> {
            tap(v);
            showFirebaseSyncDialog();
        });
        cloudCard.addView(cloudActions);
        page.addView(cloudCard, sectionParams(0, 20));

        page.addView(sectionLabel("COLLEGE & ACADEMICS"), sectionParams(0, 8));
        LinearLayout collegeCard = cardColumn();
        TextView collegeName = text(CollegeCatalog.name(getCollegeId()), 14, TEXT);
        collegeName.setTypeface(Typeface.DEFAULT_BOLD);
        collegeCard.addView(collegeName);
        TextView academicLabel = text(CollegeCatalog.academicLabel(getCollegeId()), 10, MUTED);
        academicLabel.setPadding(0, dp(5), 0, 0);
        collegeCard.addView(academicLabel);
        TextView timetableInfo = text(CollegeCatalog.timetableDescription(getCollegeId()), 9, MUTED);
        timetableInfo.setPadding(0, dp(7), 0, dp(12));
        collegeCard.addView(timetableInfo);
        page.addView(collegeCard, sectionParams(0, 20));

        page.addView(sectionLabel("AI TIMETABLE SCANNING"), sectionParams(0, 8));
        LinearLayout aiScanCard = cardColumn();
        TextView aiScanTitle = text("Scan a timetable with Gemini", 14, TEXT);
        aiScanTitle.setTypeface(Typeface.DEFAULT_BOLD);
        aiScanCard.addView(aiScanTitle);
        TextView aiScanDescription = text(
                "Scan with the camera for automatic page correction and multipage capture, or import a PDF, photo, CSV or TXT. Review every detected class before activation.",
                10, MUTED);
        aiScanDescription.setPadding(0, dp(5), 0, dp(11));
        aiScanCard.addView(aiScanDescription);
        TextView aiScanButton = actionButton("IMPORT TIMETABLE", true);
        aiScanCard.addView(aiScanButton, new LinearLayout.LayoutParams(-1, CONTROL_HEIGHT_DP()));
        aiScanButton.setOnClickListener(v -> {
            tap(v);
            startActivity(new Intent(this, CustomTimetableActivity.class));
        });
        page.addView(aiScanCard, sectionParams(0, 20));

        page.addView(sectionLabel("PROFILE"), sectionParams(0, 9));

        LinearLayout profileCard = cardColumn();
        profileCard.setOrientation(LinearLayout.HORIZONTAL);
        profileCard.setGravity(Gravity.CENTER_VERTICAL);
        profileCard.setBaselineAligned(false);
        profileCard.setMinimumHeight(dp(88));

        TextView initials = avatarText();
        initials.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams avatarParams =
                new LinearLayout.LayoutParams(dp(54), dp(54));
        avatarParams.gravity = Gravity.CENTER_VERTICAL;
        profileCard.addView(initials, avatarParams);

        LinearLayout profileText = new LinearLayout(this);
        profileText.setOrientation(LinearLayout.VERTICAL);
        profileText.setGravity(Gravity.CENTER_VERTICAL);
        profileText.setBaselineAligned(false);

        TextView name = text(getName(), 15, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        profileText.addView(name, new LinearLayout.LayoutParams(-1, -2));

        TextView batch = text(getStudentGroupLabel(), 9, MUTED);
        batch.setSingleLine(true);
        batch.setEllipsize(android.text.TextUtils.TruncateAt.END);
        batch.setPadding(0, dp(5), 0, 0);
        profileText.addView(batch, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout.LayoutParams profileTextParams =
                new LinearLayout.LayoutParams(0, -2, 1f);
        profileTextParams.gravity = Gravity.CENTER_VERTICAL;
        profileTextParams.setMargins(dp(13), 0, dp(9), 0);
        profileCard.addView(profileText, profileTextParams);

        TextView edit = actionButton("EDIT", false);
        edit.setTextSize(9);
        LinearLayout.LayoutParams editParams =
                new LinearLayout.LayoutParams(dp(68), dp(40));
        editParams.gravity = Gravity.CENTER_VERTICAL;
        profileCard.addView(edit, editParams);
        edit.setOnClickListener(v -> {
            tap(v);
            showEditProfile();
        });

        LinearLayout.LayoutParams profileParams = new LinearLayout.LayoutParams(-1, -2);
        profileParams.setMargins(0, 0, 0, dp(21));
        page.addView(profileCard, profileParams);

        page.addView(sectionLabel("COLOURS & THEMES"), sectionParams(0, 6));

        TextView appearanceHint = text(
                THEME_DESCRIPTIONS[themeIndex] + ".",
                10,
                MUTED
        );
        appearanceHint.setPadding(0, dp(4), 0, dp(10));
        page.addView(appearanceHint);

        HorizontalScrollView themeScroller = new HorizontalScrollView(this);
        themeScroller.setHorizontalScrollBarEnabled(false);
        themeScroller.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < THEME_NAMES.length; i++) {
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(122), dp(164));
            if (i > 0) tp.setMargins(dp(9), 0, 0, 0);
            themeRow.addView(themeCard(i), tp);
        }
        themeScroller.addView(themeRow);
        page.addView(themeScroller, sectionParams(0, 22));

        page.addView(sectionLabel("MOTION"), sectionParams(0, 7));

        LinearLayout motionCard = settingRow(R.drawable.ic_settings, ACCENT_2);
        LinearLayout motionText = new LinearLayout(this);
        motionText.setOrientation(LinearLayout.VERTICAL);

        TextView motionTitle = text("Reduce motion", 14, TEXT);
        motionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        motionText.addView(motionTitle);

        TextView motionDescription = text(
                "Use quieter transitions and shorter list animations.",
                10,
                MUTED
        );
        motionDescription.setPadding(0, dp(4), 0, 0);
        motionText.addView(motionDescription);
        motionCard.addView(motionText, new LinearLayout.LayoutParams(0, -2, 1f));

        Switch motionSwitch = new Switch(this);
        motionSwitch.setChecked(reducedMotion);
        motionSwitch.setContentDescription("Reduce motion");
        motionSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(
                reducedMotion ? ACCENT : MUTED
        ));
        motionSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(
                reducedMotion ? ACCENT_BG : BORDER
        ));
        motionSwitch.setOnCheckedChangeListener((button, checked) -> {
            reducedMotion = checked;
            preferences.edit().putBoolean(KEY_REDUCED_MOTION, checked).apply();
            if (checked) {
                stopHeroPulse();
                if (homeHero != null) {
                    homeHero.animate().cancel();
                    homeHero.setAlpha(1f);
                    homeHero.setTranslationY(0f);
                }
            }
            motionSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(
                    checked ? ACCENT : MUTED
            ));
            motionSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(
                    checked ? ACCENT_BG : BORDER
            ));
        });
        motionCard.addView(motionSwitch, new LinearLayout.LayoutParams(dp(54), dp(42)));
        page.addView(motionCard, sectionParams(0, 18));

        page.addView(sectionLabel("NOTIFICATIONS"), sectionParams(0, 7));

        LinearLayout notificationCard = settingRow(R.drawable.ic_calendar, ACCENT);

        LinearLayout notifText = new LinearLayout(this);
        notifText.setOrientation(LinearLayout.VERTICAL);

        TextView notifTitle = text("Class reminders", 14, TEXT);
        notifTitle.setTypeface(Typeface.DEFAULT_BOLD);
        notifText.addView(notifTitle);

        TextView notifDescription = text(
                isNotificationGranted()
                        ? "15 minutes before your personalized classes."
                        : "Enable reminders for your personalized timetable.",
                10,
                MUTED
        );
        notifDescription.setPadding(0, dp(4), 0, 0);
        notifText.addView(notifDescription);

        notificationCard.addView(notifText, new LinearLayout.LayoutParams(0, -2, 1f));

        if (!isNotificationGranted()) {
            TextView enable = actionButton("Enable", false);
            notificationCard.addView(enable, new LinearLayout.LayoutParams(dp(84), CONTROL_HEIGHT_DP()));
            enable.setOnClickListener(v -> {
                tap(v);
                requestNotificationAccess();
            });
        } else {
            TextView status = text("ON", 9, ACCENT);
            status.setGravity(Gravity.CENTER);
            status.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            status.setPadding(dp(10), 0, dp(10), 0);
            status.setBackground(round(ACCENT_BG, Color.TRANSPARENT, PILL_RADIUS()));
            notificationCard.addView(status, new LinearLayout.LayoutParams(dp(48), dp(32)));
        }

        page.addView(notificationCard, sectionParams(0, 16));

        page.addView(sectionLabel("MONEY"), sectionParams(0, 7));

        LinearLayout autoCard = cardColumn();

        LinearLayout paymentHeader = new LinearLayout(this);
        paymentHeader.setGravity(Gravity.CENTER_VERTICAL);
        paymentHeader.setBaselineAligned(false);
        ImageView paymentIcon = new ImageView(this);
        paymentIcon.setImageResource(R.drawable.ic_wallet);
        paymentIcon.setColorFilter(ACCENT_2);
        paymentIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        paymentIcon.setPadding(dp(10), dp(10), dp(10), dp(10));
        paymentIcon.setBackground(round(ACCENT_BG, Color.TRANSPARENT, SMALL_RADIUS));
        LinearLayout.LayoutParams paymentIconParams =
                new LinearLayout.LayoutParams(dp(46), dp(46));
        paymentIconParams.gravity = Gravity.CENTER_VERTICAL;
        paymentHeader.addView(paymentIcon, paymentIconParams);

        LinearLayout paymentTitleBlock = new LinearLayout(this);
        paymentTitleBlock.setOrientation(LinearLayout.VERTICAL);
        paymentTitleBlock.setGravity(Gravity.CENTER_VERTICAL);
        paymentTitleBlock.setBaselineAligned(false);
        TextView autoTitle = text("Payment tracking", 14, TEXT);
        autoTitle.setTypeface(Typeface.DEFAULT_BOLD);
        paymentTitleBlock.addView(autoTitle);

        boolean smsTrackingEnabled = SmsTransactionService.isEnabled(preferences);
        boolean smsTrackingReady = smsTrackingEnabled && SmsTransactionService.hasReceivePermission(this);
        boolean notificationTrackingReady = TransactionNotificationAccess.hasAccess(this);
        boolean paymentTrackingReady = smsTrackingReady || notificationTrackingReady;
        String paymentStatus = paymentTrackingReady ? "CONNECTED"
                : (smsTrackingEnabled ? "CHECK PERMISSION" : "NOT CONNECTED");

        TextView safeBadge = text(paymentStatus, 8, ACCENT);
        safeBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        safeBadge.setPadding(0, dp(3), 0, 0);
        paymentTitleBlock.addView(safeBadge);

        LinearLayout.LayoutParams titleBlockParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleBlockParams.setMargins(dp(11), 0, 0, 0);
        paymentHeader.addView(paymentTitleBlock, titleBlockParams);
        autoCard.addView(paymentHeader);

        String paymentDescription;
        if (smsTrackingReady && notificationTrackingReady) {
            paymentDescription = "Supported incoming bank SMS and compatible payment notifications are parsed on this device. Raw message and notification text is not saved. Parsed transaction details sync only when you separately enable Cloud Sync.";
        } else if (smsTrackingReady) {
            paymentDescription = "Supported incoming bank SMS alerts are parsed on this device. Raw message text is not saved. Notification access remains an optional fallback; parsed transaction details sync only when you separately enable Cloud Sync.";
        } else if (notificationTrackingReady) {
            paymentDescription = "Compatible UPI and payment notifications are parsed on this device. Direct bank SMS tracking is not currently enabled. Raw notification text is not saved.";
        } else if (smsTrackingEnabled) {
            paymentDescription = "SMS tracking is enabled in NextBell, but Android's RECEIVE_SMS permission is missing. Restore that permission in Android settings or connect notification access.";
        } else {
            paymentDescription = "Connect SMS access for supported bank alerts or notification access as a UPI/payment-alert fallback. Manual expense entry always remains available.";
        }
        TextView autoDescription = text(paymentDescription, 10, MUTED);
        autoDescription.setLineSpacing(dp(2), 1f);
        autoDescription.setPadding(0, dp(12), 0, dp(14));
        autoCard.addView(autoDescription);

        TextView managePayment = actionButton("MANAGE PAYMENT TRACKING", false);
        autoCard.addView(managePayment, new LinearLayout.LayoutParams(-1, CONTROL_HEIGHT_DP()));
        autoCard.setClickable(true);
        autoCard.setFocusable(true);
        autoCard.setOnClickListener(v -> {
            tap(v);
            showPaymentAlertTrackingManager();
        });
        managePayment.setOnClickListener(v -> {
            tap(v);
            showPaymentAlertTrackingManager();
        });

        page.addView(autoCard, sectionParams(0, 22));

        page.addView(sectionLabel("BACKUP & RESTORE"), sectionParams(0, 7));

        LinearLayout backupCard = cardColumn();
        TextView backupTitle = text("Your NextBell data", 15, TEXT);
        backupTitle.setTypeface(Typeface.DEFAULT_BOLD);
        backupCard.addView(backupTitle);

        TextView backupDescription = text(
                "Save your profile, study records, themes and money data to a file you choose. Anyone with that file can read it.",
                10,
                MUTED
        );
        backupDescription.setPadding(0, dp(5), 0, dp(13));
        backupCard.addView(backupDescription);

        LinearLayout backupActions = new LinearLayout(this);
        backupActions.setGravity(Gravity.CENTER_VERTICAL);
        TextView exportBackup = actionButton("Export backup", true);
        TextView importBackup = actionButton("Restore backup", false);
        backupActions.addView(exportBackup, new LinearLayout.LayoutParams(0, dp(46), 1f));
        LinearLayout.LayoutParams importParams = new LinearLayout.LayoutParams(0, dp(46), 1f);
        importParams.setMargins(dp(9), 0, 0, 0);
        backupActions.addView(importBackup, importParams);
        backupCard.addView(backupActions);

        exportBackup.setOnClickListener(v -> {
            tap(v);
            startBackupExport();
        });
        importBackup.setOnClickListener(v -> {
            tap(v);
            startBackupImport();
        });
        page.addView(backupCard, sectionParams(0, 22));

        page.addView(sectionLabel("ABOUT & FEEDBACK"), sectionParams(0, 7));

        LinearLayout aboutCard = cardColumn();

        TextView aboutTitle = text("NextBell", 16, TEXT);
        aboutTitle.setTypeface(Typeface.DEFAULT_BOLD);
        aboutCard.addView(aboutTitle);

        TextView aboutSubtitle = text(
                CollegeCatalog.name(getCollegeId()) + "  •  " + CollegeCatalog.academicLabel(getCollegeId()),
                10, MUTED
        );
        aboutSubtitle.setPadding(0, dp(4), 0, dp(2));
        aboutCard.addView(aboutSubtitle);

        TextView source = text(
                CollegeCatalog.timetableDescription(getCollegeId()),
                9, SUBTLE
        );
        source.setPadding(0, 0, 0, dp(16));
        aboutCard.addView(source);

        TextView creator = text("Made by Neal Aringale", 12, ACCENT);
        creator.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        aboutCard.addView(creator);

        TextView hint = text(
                "Suggestions, bugs and improvements — reach me directly.",
                9,
                MUTED
        );
        hint.setPadding(0, dp(4), 0, dp(12));
        aboutCard.addView(hint);

        LinearLayout whatsapp = contactButton(
                R.drawable.ic_whatsapp, "WhatsApp", "Chat with Neal", "7499517574");
        aboutCard.addView(whatsapp, contactParams());
        whatsapp.setOnClickListener(v -> {
            tap(v);
            openWhatsApp();
        });

        LinearLayout email = contactButton(
                R.drawable.ic_gmail, "Gmail", "Email feedback & bugs", "nealaringale@gmail.com");
        aboutCard.addView(email, contactParams());
        email.setOnClickListener(v -> {
            tap(v);
            openEmail();
        });

        LinearLayout call = contactButton(
                R.drawable.ic_call, "Call", "Talk to Neal directly", "7499517574");
        aboutCard.addView(call, contactParams());
        call.setOnClickListener(v -> {
            tap(v);
            openCall();
        });

        TextView privacyPolicyLink = text("Privacy policy", 10, ACCENT);
        privacyPolicyLink.setPadding(0, dp(10), 0, dp(4));
        privacyPolicyLink.setOnClickListener(v -> {
            tap(v);
            openPrivacyPolicy();
        });
        aboutCard.addView(privacyPolicyLink);

        TextView deleteAccountLink = text("Request account & cloud-data deletion", 10, ACCENT);
        deleteAccountLink.setPadding(0, dp(8), 0, dp(4));
        deleteAccountLink.setOnClickListener(v -> {
            tap(v);
            openAccountDeletionPage();
        });
        aboutCard.addView(deleteAccountLink);

        TextView footer = text("Local-first by default • Cloud Sync is optional.", 8, SUBTLE);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(10), 0, 0);
        aboutCard.addView(footer);

        LinearLayout.LayoutParams aboutParams = new LinearLayout.LayoutParams(-1, -2);
        aboutParams.setMargins(0, 0, 0, dp(8));
        page.addView(aboutCard, aboutParams);

        addBottomSpace(page);
    }

    private LinearLayout scrollPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setBackground(gradientRound(
                BG,
                blend(BG, ACCENT, themeIndex == 4 ? 0.035f : 0.055f),
                Color.TRANSPARENT,
                0,
                themeGradientOrientation()
        ));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int horizontalPadding = themeContentPadding();
        body.setPadding(
                dp(horizontalPadding),
                dp(themeTopPadding()),
                dp(horizontalPadding),
                dp(30)
        );
        scroll.addView(body);

        contentHost.removeAllViews();
        contentHost.addView(scroll);
        return body;
    }

    private void addBottomSpace(LinearLayout page) {
        page.addView(spacer(1, dp(48)));
    }

    private LinearLayout.LayoutParams sectionParams(int top, int bottom) {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(top), 0, dp(bottom));
        return params;
    }


    private LinearLayout cardColumn() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(17), dp(18), dp(17));
        card.setBackground(round(SURFACE, blend(BORDER, BG, 0.22f), CARD_RADIUS));
        card.setElevation(dp(1));
        return card;
    }

    private LinearLayout settingRow(int iconRes, int iconColor) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBaselineAligned(false);
        card.setMinimumHeight(dp(70));
        card.setPadding(dp(13), dp(11), dp(13), dp(11));
        card.setBackground(ripple(SURFACE, SURFACE_2, BORDER, CARD_RADIUS));
        card.setElevation(dp(1));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(iconColor);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(10), dp(10), dp(10), dp(10));
        icon.setContentDescription("Setting");
        icon.setBackground(round(ACCENT_BG, Color.TRANSPARENT, SMALL_RADIUS));
        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(dp(44), dp(44));
        iconParams.gravity = Gravity.CENTER_VERTICAL;
        card.addView(icon, iconParams);
        installPressAnimation(card);
        return card;
    }

    private LinearLayout.LayoutParams cardMargin() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(9), 0, dp(20));
        return params;
    }

    private LinearLayout themeCard(int index) {
        boolean selected = index == themeIndex;
        int[] palette = THEMES[clampTheme(index)];

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        card.setBackground(ripple(
                selected ? ACCENT_BG : SURFACE,
                blend(SURFACE_2, BG, 0.10f),
                selected ? ACCENT : BORDER,
                18
        ));
        card.setElevation(selected ? dp(3) : dp(1));
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(
                "Theme " + THEME_NAMES[index] + " — " + THEME_DESCRIPTIONS[index]
                        + (selected ? ", selected" : "")
        );

        LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.HORIZONTAL);
        preview.setGravity(Gravity.CENTER_VERTICAL);
        preview.setPadding(dp(7), dp(7), dp(7), dp(7));
        preview.setBackground(round(palette[0], palette[3], 12));

        int[] swatchColors = {palette[1], palette[6], palette[8]};
        for (int i = 0; i < swatchColors.length; i++) {
            View swatch = new View(this);
            swatch.setBackground(round(swatchColors[i], Color.TRANSPARENT, 6));
            LinearLayout.LayoutParams swatchParams =
                    new LinearLayout.LayoutParams(0, dp(22), 1f);
            if (i > 0) swatchParams.setMargins(dp(4), 0, 0, 0);
            preview.addView(swatch, swatchParams);
        }
        card.addView(preview, new LinearLayout.LayoutParams(-1, dp(38)));

        TextView tag = text(THEME_TAGS[index], 8, palette[6]);
        tag.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tag.setLetterSpacing(0.10f);
        tag.setPadding(0, dp(9), 0, 0);
        card.addView(tag);

        TextView title = text(THEME_NAMES[index], 13, TEXT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setSingleLine(true);
        title.setPadding(0, dp(2), 0, 0);
        card.addView(title);

        TextView description = text(THEME_DESCRIPTIONS[index], 8, MUTED);
        description.setMaxLines(2);
        description.setEllipsize(android.text.TextUtils.TruncateAt.END);
        description.setLineSpacing(0f, 1.18f);
        description.setPadding(0, dp(3), 0, 0);
        card.addView(description, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout activeRow = new LinearLayout(this);
        activeRow.setOrientation(LinearLayout.HORIZONTAL);
        activeRow.setGravity(Gravity.CENTER_VERTICAL);
        activeRow.setPadding(0, dp(6), 0, 0);
        if (selected) {
            ImageView checkIcon = new ImageView(this);
            checkIcon.setImageResource(R.drawable.ic_check);
            checkIcon.setColorFilter(ACCENT);
            checkIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams checkParams = new LinearLayout.LayoutParams(dp(12), dp(12));
            checkParams.setMargins(0, 0, dp(4), 0);
            activeRow.addView(checkIcon, checkParams);
        }
        TextView selectedText = text(selected ? "ACTIVE" : "APPLY", 8, selected ? ACCENT : MUTED);
        selectedText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        selectedText.setLetterSpacing(0.08f);
        activeRow.addView(selectedText);
        card.addView(activeRow);

        installPressAnimation(card);
        card.setOnClickListener(v -> {
            if (themeIndex == index) {
                hapticTick(v);
                return;
            }

            hapticConfirm(v);
            themeIndex = index;
            preferences.edit().putInt(KEY_THEME, themeIndex).apply();
            applyTheme();

            String keepScreen = selectedScreen;
            lastScreenIndex = screenIndex(keepScreen);
            buildShell();
            selectedScreen = "";
            animateThemeRefresh();
            navigate(keepScreen);
            showFeedbackBar("Switched to " + THEME_NAMES[index], null, null);
        });

        return card;
    }

    private int themeRadius(int index) {
        return 19;
    }

    private int themeControlRadius(int index) {
        return 12;
    }

    private void showEditProfile() {
        LinearLayout sheet = dialogSheet();
        ImageView icon = dialogIcon(R.drawable.ic_settings, ACCENT);
        sheet.addView(icon, dialogMarginParams(48, 0, 0, 14));

        TextView title = text("Student profile", 23, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);
        TextView subtitle = text(
                "Change your college, division or practical group. Your timetable and class reminders will follow the new profile.",
                10, MUTED
        );
        subtitle.setPadding(0, dp(5), 0, dp(14));
        sheet.addView(subtitle);

        final boolean customScheduleActive = CollegeCatalog.CUSTOM.equals(getCollegeId());
        final String profileCollege = customScheduleActive
                ? CollegeCatalog.normalize(preferences.getString(
                        "custom_timetable_previous_college_id", CollegeCatalog.NMIET))
                : getCollegeId();
        final String[] selectedCollege = {profileCollege};
        final String[] selectedDivision = {getDivision()};
        final String[] selectedGroup = {
                customScheduleActive && CollegeCatalog.DYPIT.equals(profileCollege)
                        ? preferences.getString(KEY_PRACTICAL_GROUP, "") : getBatch()
        };

        EditText nameInput = field("Your name", false);
        nameInput.setText(getName());
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-1, dp(50));
        nameParams.setMargins(0, 0, 0, dp(9));
        sheet.addView(nameInput, nameParams);

        EditText rollInput = field("Roll number", true);
        rollInput.setText(String.valueOf(getRollNumber()));
        LinearLayout.LayoutParams rollParams = new LinearLayout.LayoutParams(-1, dp(50));
        rollParams.setMargins(0, 0, 0, dp(13));
        sheet.addView(rollInput, rollParams);

        sheet.addView(sectionLabel("COLLEGE"), new LinearLayout.LayoutParams(-1, -2));
        LinearLayout collegeChoices = new LinearLayout(this);
        collegeChoices.setOrientation(LinearLayout.VERTICAL);
        sheet.addView(collegeChoices);

        sheet.addView(sectionLabel("DIVISION"), sectionParams(0, 5));
        LinearLayout divisionChoices = new LinearLayout(this);
        divisionChoices.setOrientation(LinearLayout.VERTICAL);
        sheet.addView(divisionChoices);

        TextView groupLabel = sectionLabel("PRACTICAL GROUP");
        groupLabel.setPadding(0, dp(13), 0, dp(5));
        sheet.addView(groupLabel);
        LinearLayout groupChoices = new LinearLayout(this);
        groupChoices.setOrientation(LinearLayout.HORIZONTAL);
        sheet.addView(groupChoices);
        TextView groupHint = text(
                "D. Y. Patil's supplied master timetable does not provide roll-number ranges for groups. Use the group shown on your batch notice.",
                9, MUTED
        );
        groupHint.setPadding(0, dp(5), 0, dp(4));
        sheet.addView(groupHint);

        TextView currentSummary = text("", 9, ACCENT);
        currentSummary.setPadding(0, dp(8), 0, 0);
        sheet.addView(currentSummary);
        Runnable updateGroupSummary = () -> currentSummary.setText(
                "Selected: " + CollegeCatalog.shortName(selectedCollege[0])
                        + " · Division " + selectedDivision[0]
                        + (selectedGroup[0].isEmpty() ? "" : " · " + selectedGroup[0])
        );

        Runnable render = () -> {
            populateDivisionGrid(divisionChoices, selectedCollege[0], selectedDivision, () -> {
                selectedGroup[0] = "";
                populatePracticalGroupGrid(groupChoices, selectedCollege[0],
                        selectedDivision[0], selectedGroup, updateGroupSummary);
                updateGroupSummary.run();
            });
            boolean needsGroup = CollegeCatalog.DYPIT.equals(selectedCollege[0]);
            groupLabel.setVisibility(needsGroup ? View.VISIBLE : View.GONE);
            groupChoices.setVisibility(needsGroup ? View.VISIBLE : View.GONE);
            groupHint.setVisibility(needsGroup ? View.VISIBLE : View.GONE);
            if (needsGroup) {
                populatePracticalGroupGrid(groupChoices, selectedCollege[0],
                        selectedDivision[0], selectedGroup, updateGroupSummary);
            } else {
                selectedGroup[0] = "";
            }
            updateGroupSummary.run();
        };

        populateCollegeChoices(collegeChoices, selectedCollege, () -> {
            selectedDivision[0] = "";
            selectedGroup[0] = "";
            render.run();
        });
        render.run();

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView cancel = dialogTextAction("CANCEL");
        TextView save = dialogAction("SAVE CHANGES", true);
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(48), 1.25f);
        saveParams.setMargins(dp(8), 0, 0, 0);
        actions.addView(save, saveParams);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(48));
        actionsParams.setMargins(0, dp(17), 0, 0);
        sheet.addView(actions, actionsParams);

        Dialog dialog = showBottomSheet(sheet);
        cancel.setOnClickListener(v -> {
            hideKeyboard();
            dialog.dismiss();
        });
        save.setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            if (name.isEmpty()) {
                nameInput.setError("Enter your name.");
                return;
            }
            if (selectedCollege[0].isEmpty() || selectedDivision[0].isEmpty()) {
                Toast.makeText(this, "Choose your college and division.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (CollegeCatalog.DYPIT.equals(selectedCollege[0]) && selectedGroup[0].isEmpty()) {
                Toast.makeText(this, "Choose your practical group.", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                int roll = Integer.parseInt(rollInput.getText().toString().trim());
                if (!CollegeScheduleData.isValidRoll(
                        selectedCollege[0], selectedDivision[0], roll)) {
                    rollInput.setError("Enter a valid roll number for this division.");
                    return;
                }
                String group = CollegeCatalog.DYPIT.equals(selectedCollege[0])
                        ? selectedGroup[0]
                        : CollegeScheduleData.batchForRoll(
                                selectedCollege[0], selectedDivision[0], roll);
                saveProfile(name, roll, selectedDivision[0], selectedCollege[0], group);
                if (customScheduleActive) {
                    // Editing identity while a custom timetable is active must not
                    // silently switch the student away from that imported schedule.
                    preferences.edit()
                            .putString("custom_timetable_previous_college_id", selectedCollege[0])
                            .putString(KEY_COLLEGE_ID, CollegeCatalog.CUSTOM)
                            .apply();
                }
                weekSelectedDay = todayNameOrMonday();
                lastHomeScheduleSignature = "";
                lastWeekScheduleSignature = "";
                NotificationScheduler.scheduleUpcoming(this);
                NextClassWidgetProvider.refreshAll(this);
                LiveStatusReceiver.updateNow(this);
                hideKeyboard();
                dialog.dismiss();
                navigate("home");
            } catch (NumberFormatException ignored) {
                rollInput.setError("Enter a valid roll number.");
            }
        });
    }

    private void populateCollegeChoices(
            LinearLayout container, String[] selected, Runnable onChanged) {
        container.removeAllViews();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        String[] ids = CollegeCatalog.ids();
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            String label = CollegeCatalog.NMIET.equals(id) ? "NMIET" : "DY PATIL\nPIMPRI";
            TextView choice = actionButton(
                    id.equals(selected[0]) ? "✓  " + label : label,
                    id.equals(selected[0]));
            choice.setTextSize(10);
            choice.setMinHeight(dp(54));
            choice.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(54), 1f);
            if (i > 0) params.setMargins(dp(8), 0, 0, 0);
            row.addView(choice, params);
            choice.setContentDescription("Select " + CollegeCatalog.name(id));
            choice.setOnClickListener(v -> {
                tap(v);
                selected[0] = id;
                populateCollegeChoices(container, selected, onChanged);
                if (onChanged != null) onChanged.run();
            });
        }
        container.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void populatePracticalGroupGrid(
            LinearLayout container, String collegeId, String division, String[] selected) {
        populatePracticalGroupGrid(container, collegeId, division, selected, null);
    }

    private void populatePracticalGroupGrid(
            LinearLayout container, String collegeId, String division,
            String[] selected, Runnable onChanged) {
        container.removeAllViews();
        if (!CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                || !CollegeScheduleData.supportsDivision(collegeId, division)) return;
        String[] groups = CollegeScheduleData.practicalGroups(collegeId, division);
        for (int i = 0; i < groups.length; i++) {
            String group = groups[i];
            TextView chip = actionButton(
                    group.equalsIgnoreCase(selected[0]) ? "✓  " + group : group,
                    group.equalsIgnoreCase(selected[0]));
            chip.setGravity(Gravity.CENTER);
            chip.setTextSize(12);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(44), 1f);
            if (i > 0) params.setMargins(dp(8), 0, 0, 0);
            container.addView(chip, params);
            chip.setOnClickListener(v -> {
                tap(v);
                selected[0] = group;
                populatePracticalGroupGrid(container, collegeId, division, selected, onChanged);
                if (onChanged != null) onChanged.run();
            });
        }
    }

    /** Keeps all supported divisions visible and evenly spaced on a phone. */
    private void populateDivisionGrid(
            LinearLayout container, String collegeId, String[] selected, Runnable onChanged) {
        container.removeAllViews();
        if (collegeId == null || collegeId.isEmpty()) return;
        String[] divisions = CollegeScheduleData.divisions(collegeId);
        final int columns = 4;
        for (int index = 0; index < divisions.length; index += columns) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (int column = 0; column < columns; column++) {
                int optionIndex = index + column;
                if (optionIndex >= divisions.length) {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, dp(46), 1f));
                    continue;
                }
                String division = divisions[optionIndex];
                boolean isSelected = division.equalsIgnoreCase(selected[0]);
                TextView chip = actionButton(isSelected ? "✓  " + division : division, isSelected);
                chip.setTextSize(13);
                chip.setMinHeight(dp(44));
                chip.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams chipParams =
                        new LinearLayout.LayoutParams(0, dp(46), 1f);
                chipParams.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(chip, chipParams);
                chip.setContentDescription("Select division " + division);
                chip.setOnClickListener(v -> {
                    tap(v);
                    selected[0] = division;
                    populateDivisionGrid(container, collegeId, selected, onChanged);
                    if (onChanged != null) onChanged.run();
                });
            }
            container.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void refreshLiveUi() {
        if ("home".equals(selectedScreen)) {
            updateClock();
        }

        if ("home".equals(selectedScreen)) {
            refreshHome();
        } else if ("week".equals(selectedScreen)) {
            refreshWeekSchedule();
        } else if ("expenses".equals(selectedScreen)) {
            refreshExpensesScreen();
        }
    }

    private void refreshHome() {
        if (homeSchedule == null || homeHero == null) return;

        LocalDate scheduleDate = LocalDate.now(zone);
        String today = todayName();
        boolean isWeekend = today.isEmpty();
        String day = isWeekend ? "Monday" : today;
        List<TimetableData.ClassItem> entries = CollegeScheduleData.forDay(
                getCollegeId(), getDivision(), getRollNumber(), getBatch(), day, scheduleDate);

        int now = isWeekend ? -1 : nowSeconds();
        TimetableData.ClassItem currentClass = null;
        TimetableData.ClassItem currentBreak = null;
        TimetableData.ClassItem next = null;

        for (TimetableData.ClassItem item : entries) {
            int start = toSeconds(item.start);
            int end = toSeconds(item.end);
            if (!isWeekend && start <= now && now < end) {
                if (item.isBreak()) currentBreak = item;
                else if (item.isAcademic()) currentClass = item;
            } else if (isWeekend && item.isAcademic() && next == null) {
                next = item;
            } else if (!isWeekend && item.isAcademic() && start > now && next == null) {
                next = item;
            }
        }

        if (currentBreak != null) {
            int minutes = Math.max(1,
                    (toSeconds(currentBreak.end) - toSeconds(currentBreak.start)) / 60);
            boolean lunch = currentBreak.kind == TimetableData.Kind.LUNCH;
            int breakAccent = lunch ? ACCENT_2 : ACCENT;
            heroLabel.setText(lunch ? "LUNCH BREAK" : "SHORT BREAK");
            heroLabel.setTextColor(breakAccent);
            heroSubject.setText(lunch ? "Take your lunch." : "Recharge for the next class.");
            heroMeta.setText(formatTime(currentBreak.start) + " → "
                    + formatTime(currentBreak.end) + "  •  " + minutes + " min");
            heroTimeRange.setText("BREAK NOW");
            heroRoomText.setText(lunch ? "TYPE\nLUNCH" : "TYPE\nBREAK");
            heroWingText.setText("DURATION\n" + minutes + " MIN");
            heroWingText.setTextColor(breakAccent);
            heroCountdown.setText(formatCountdown(
                    Math.max(0, toSeconds(currentBreak.end) - now)));
            heroCountdownLabel.setText("until break ends");
            animateHero("break:" + currentBreak.id,
                    blend(SURFACE_2, breakAccent, 0.22f), breakAccent);
        } else if (currentClass != null) {
            heroLabel.setText("HAPPENING NOW");
            heroLabel.setTextColor(ACCENT);
            heroSubject.setText(currentClass.subject);
            heroMeta.setText(formatTeacher(currentClass));
            heroTimeRange.setText(formatTime(currentClass.start) + " → "
                    + formatTime(currentClass.end));
            setHeroLocation(currentClass);
            heroCountdown.setText(formatCountdown(
                    Math.max(0, toSeconds(currentClass.end) - now)));
            heroCountdownLabel.setText("until it ends");
            animateHero("current:" + currentClass.id, ACCENT_BG, ACCENT);
        } else if (next != null) {
            heroLabel.setText("NEXT CLASS");
            heroLabel.setTextColor(ACCENT);
            heroSubject.setText(next.subject);
            heroMeta.setText(formatTeacher(next));
            heroTimeRange.setText(formatTime(next.start) + " → " + formatTime(next.end));
            setHeroLocation(next);

            if (isWeekend) {
                long secondsUntil = secondsUntilNextWeekendClass(next);
                heroCountdown.setText(formatHumanCountdown(secondsUntil));
                heroCountdownLabel.setText("until Monday · " + getStudentGroupLabel());
            } else {
                heroCountdown.setText(formatCountdown(
                        Math.max(0, toSeconds(next.start) - now)));
                heroCountdownLabel.setText("until it starts");
            }
            animateHero("next:" + next.id, SURFACE_2, BORDER);
        } else {
            heroLabel.setText("DAY COMPLETE");
            heroLabel.setTextColor(ACCENT);
            heroTimeRange.setText("—");
            heroSubject.setText("You're done for today.");
            heroMeta.setText("No more classes scheduled");
            clearHeroLocation();
            heroCountdown.setText("✓");
            heroCountdownLabel.setText("nothing else scheduled");
            animateHero("done", SURFACE_2, BORDER);
        }

        homeDayLabel.setText(isWeekend
                ? "MONDAY PREVIEW" : "TODAY  •  " + formatTodayDate());

        int academicBlocks = 0;
        int breakBlocks = 0;
        for (TimetableData.ClassItem item : entries) {
            if (item.isBreak()) breakBlocks++;
            else academicBlocks++;
        }
        homeSummary.setText(academicBlocks + " sessions  •  " + breakBlocks
                + " breaks  •  " + getStudentGroupLabel());
        profileBadge.setText(getStudentGroupLabel().toUpperCase(Locale.ENGLISH));

        StringBuilder signatureBuilder = new StringBuilder();
        signatureBuilder.append(getCollegeId()).append('|')
                .append(getRollNumber()).append('|').append(scheduleDate).append('|').append(day).append('|');
        if (currentClass != null) signatureBuilder.append("C:").append(currentClass.id);
        if (currentBreak != null) signatureBuilder.append("B:").append(currentBreak.id);
        for (TimetableData.ClassItem item : entries) {
            signatureBuilder.append(';').append(item.id).append(':').append(item.isBreak());
            if (!isWeekend && item.isAcademic()) {
                signatureBuilder.append(':').append(toSeconds(item.end) <= now);
            }
        }
        String scheduleSignature = signatureBuilder.toString();

        if (!scheduleSignature.equals(lastHomeScheduleSignature)) {
            lastHomeScheduleSignature = scheduleSignature;
            homeSchedule.removeAllViews();
            int index = 0;
            for (TimetableData.ClassItem item : entries) {
                boolean isCurrent = currentClass != null && currentClass.id.equals(item.id);
                boolean isDone = !isWeekend
                        && item.isAcademic() && toSeconds(item.end) <= now;
                View row = item.isBreak()
                        ? breakRow(item)
                        : classRow(item, isCurrent, false, isDone);
                homeSchedule.addView(row);
                animateListItem(row, index++);
            }
        }
    }

    private void refreshWeekSchedule() {
        if (weekSchedule == null) return;

        LocalDate todayDate = LocalDate.now(zone);
        List<TimetableData.ClassItem> entries = CollegeScheduleData.forDay(
                getCollegeId(), getDivision(), getRollNumber(), getBatch(), weekSelectedDay, todayDate);
        String today = todayName();
        boolean viewingToday = weekSelectedDay.equals(today) && !today.isEmpty();
        int now = viewingToday ? nowSeconds() : -1;

        TimetableData.ClassItem current = null;
        if (viewingToday) {
            for (TimetableData.ClassItem item : entries) {
                if (!item.isAcademic()) continue;
                int start = toSeconds(item.start);
                int end = toSeconds(item.end);
                if (start <= now && now < end) {
                    current = item;
                    break;
                }
            }
        }

        StringBuilder signatureBuilder = new StringBuilder();
        signatureBuilder.append(getDivision()).append('|').append(getRollNumber())
                .append('|').append(weekSelectedDay).append('|');
        if (current != null) signatureBuilder.append("C:").append(current.id);
        for (TimetableData.ClassItem item : entries) {
            signatureBuilder.append(';').append(item.id).append(':').append(item.isBreak());
            if (viewingToday && item.isAcademic()) {
                signatureBuilder.append(':').append(toSeconds(item.end) <= now);
            }
        }
        String scheduleSignature = signatureBuilder.toString();
        if (scheduleSignature.equals(lastWeekScheduleSignature)) return;
        lastWeekScheduleSignature = scheduleSignature;

        weekSchedule.removeAllViews();
        if (entries.isEmpty()) {
            LinearLayout empty = emptyStateView(
                    R.drawable.ic_empty_calendar,
                    "No classes scheduled",
                    "A calm open day to catch up on work or take a proper break.",
                    null,
                    null
            );
            weekSchedule.addView(empty);
            animateListItem(empty, 0);
            return;
        }

        int index = 0;
        for (TimetableData.ClassItem item : entries) {
            boolean isCurrent = current != null && current.id.equals(item.id);
            boolean isDone = viewingToday && item.isAcademic() && toSeconds(item.end) <= now;
            View row = item.isBreak()
                    ? breakRow(item)
                    : classRow(item, isCurrent, false, isDone);
            weekSchedule.addView(row);
            animateListItem(row, index++);
        }
    }

    private void updateWeekDayChips(LinearLayout row) {
        String[] scheduleDays = CollegeScheduleData.days(getCollegeId());
        for (int i = 0; i < scheduleDays.length; i++) {
            String day = scheduleDays[i];
            TextView chip = (TextView) row.getChildAt(i * 2);
            if (chip == null) continue;

            boolean selected = day.equals(weekSelectedDay);
            chip.setTextColor(selected ? ACCENT : TEXT);
            chip.setTypeface(
                    Typeface.create("sans-serif-medium",
                            selected ? Typeface.BOLD : Typeface.NORMAL)
            );
            chip.setBackground(ripple(
                    selected ? ACCENT_BG : SURFACE,
                    blend(ACCENT_BG, BG, 0.22f),
                    selected ? ACCENT : BORDER,
                    SMALL_RADIUS
            ));

            chip.setOnClickListener(v -> {
                weekSelectedDay = day;
                updateWeekDayChips(row);
                if (weekDayTitle != null) {
                    weekDayTitle.setText(weekSelectedDay.toUpperCase(Locale.ENGLISH));
                }
                refreshWeekSchedule();
            });
        }
    }

    private TextView dayChip(String day) {
        boolean selected = day.equals(weekSelectedDay);
        TextView chip = text(day.substring(0, 3).toUpperCase(), 12, selected ? ACCENT : TEXT);
        chip.setGravity(Gravity.CENTER);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        chip.setBackground(ripple(
                selected ? ACCENT_BG : SURFACE,
                blend(ACCENT_BG, BG, 0.35f),
                selected ? ACCENT : Color.TRANSPARENT,
                SMALL_RADIUS
        ));
        chip.setClickable(true);
        chip.setFocusable(true);
        installPressAnimation(chip);
        return chip;
    }

    private LinearLayout classRow(
            TimetableData.ClassItem item,
            boolean isCurrent,
            boolean isNext,
            boolean isDone
    ) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout timeline = new LinearLayout(this);
        timeline.setOrientation(LinearLayout.VERTICAL);
        timeline.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView start = text(formatTime(item.start), 10, isDone ? MUTED : TEXT);
        start.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        start.setGravity(Gravity.CENTER);
        timeline.addView(start);

        TextView end = text(formatTime(item.end), 8, SUBTLE);
        end.setGravity(Gravity.CENTER);
        end.setPadding(0, dp(3), 0, 0);
        timeline.addView(end);

        View dot = new View(this);
        dot.setBackground(round(
                isCurrent ? ACCENT : (isDone ? BORDER : ACCENT_2),
                Color.TRANSPARENT,
                999
        ));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(
                dp(isCurrent ? 10 : 7), dp(isCurrent ? 10 : 7));
        dotParams.setMargins(0, dp(7), 0, dp(6));
        timeline.addView(dot, dotParams);

        View line = new View(this);
        line.setBackground(round(BORDER, Color.TRANSPARENT, 999));
        timeline.addView(line, new LinearLayout.LayoutParams(dp(2), dp(42)));

        LinearLayout.LayoutParams timelineParams =
                new LinearLayout.LayoutParams(dp(62), -1);
        timelineParams.setMargins(0, 0, dp(7), 0);
        outer.addView(timeline, timelineParams);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(13), dp(12), dp(13));
        card.setBackground(round(
                isCurrent ? ACCENT_BG : SURFACE,
                isCurrent ? ACCENT : BORDER,
                17
        ));
        card.setElevation(isCurrent ? dp(2) : 0);

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);

        TextView subject = text(item.subject, 14, isDone ? MUTED : TEXT);
        subject.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        subject.setMaxLines(2);
        main.addView(subject);

        String detailValue = detailsFor(item);
        TextView details = text(
                detailValue.isEmpty() ? "Class session" : detailValue,
                9, MUTED
        );
        details.setMaxLines(2);
        details.setPadding(0, dp(4), 0, 0);
        main.addView(details);

        card.addView(main, new LinearLayout.LayoutParams(0, -2, 1f));

        if (!roomNumber(item).isEmpty() || !wing(item).isEmpty()) {
            LinearLayout location = new LinearLayout(this);
            location.setOrientation(LinearLayout.VERTICAL);
            location.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);

            TextView room = text(roomNumber(item).isEmpty() ? "—" : roomNumber(item), 12, TEXT);
            room.setGravity(Gravity.END);
            room.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            location.addView(room);

            TextView wing = text(wing(item).isEmpty() ? "Wing —" : wing(item), 8, ACCENT);
            wing.setGravity(Gravity.END);
            wing.setPadding(0, dp(3), 0, 0);
            location.addView(wing);

            LinearLayout.LayoutParams locParams = new LinearLayout.LayoutParams(dp(62), -2);
            locParams.setMargins(dp(6), 0, 0, 0);
            card.addView(location, locParams);
        }

        if (isCurrent) {
            TextView now = text("NOW", 8, BG);
            now.setGravity(Gravity.CENTER);
            now.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            now.setPadding(dp(7), dp(5), dp(7), dp(5));
            now.setBackground(round(ACCENT, Color.TRANSPARENT, 999));
            LinearLayout.LayoutParams nowParams =
                    new LinearLayout.LayoutParams(-2, dp(24));
            nowParams.setMargins(dp(7), 0, 0, 0);
            card.addView(now, nowParams);
        }

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(0, -2, 1f);
        cardParams.setMargins(0, 0, 0, dp(9));
        outer.addView(card, cardParams);

        outer.setAlpha(isDone ? 0.54f : 1f);
        return outer;
    }

    private LinearLayout breakRow(TimetableData.ClassItem item) {
        boolean lunch = item.kind == TimetableData.Kind.LUNCH;
        int accent = lunch ? ACCENT_2 : ACCENT;
        int minutes = Math.max(1, (toSeconds(item.end) - toSeconds(item.start)) / 60);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(10));
        row.setBackgroundColor(Color.TRANSPARENT);

        View rail = new View(this);
        rail.setBackground(round(
                blend(accent, BG, 0.58f),
                Color.TRANSPARENT,
                999
        ));
        LinearLayout.LayoutParams railParams = new LinearLayout.LayoutParams(dp(3), dp(36));
        railParams.setMargins(0, 0, dp(9), 0);
        row.addView(rail, railParams);

        ImageView icon = new ImageView(this);
        icon.setImageResource(lunch ? R.drawable.ic_lunch : R.drawable.ic_coffee);
        icon.setColorFilter(accent);
        icon.setPadding(dp(6), dp(6), dp(6), dp(6));
        icon.setBackground(round(
                blend(accent, BG, 0.86f),
                Color.TRANSPARENT,
                999
        ));
        row.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(10), 0, 0, 0);

        TextView title = text(
                lunch ? "LUNCH BREAK" : "SHORT BREAK",
                10,
                accent
        );
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setLetterSpacing(0.08f);
        copy.addView(title);

        TextView info = text(
                formatTime(item.start) + " → " + formatTime(item.end)
                        + "  •  " + minutes + " min",
                9,
                MUTED
        );
        info.setPadding(0, dp(3), 0, 0);
        copy.addView(info);

        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(0, -2, 1f);
        row.addView(copy, copyParams);

        TextView badge = text(lunch ? "MEAL" : "RECHARGE", 7, accent);
        badge.setGravity(Gravity.CENTER);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badge.setLetterSpacing(0.07f);
        badge.setPadding(dp(8), dp(6), dp(8), dp(6));
        badge.setBackground(round(
                blend(accent, BG, 0.84f),
                Color.TRANSPARENT,
                999
        ));
        row.addView(badge);

        return row;
    }

    private String detailsFor(TimetableData.ClassItem item) {
        StringBuilder builder = new StringBuilder();
        if (!item.code.isEmpty()) builder.append(item.code);
        if (!item.teacher.isEmpty()) {
            if (builder.length() > 0) builder.append("  •  ");
            builder.append(item.teacher);
        }
        if (!item.batch.isEmpty()) {
            if (builder.length() > 0) builder.append("  •  ");
            builder.append(item.batch);
        }
        return builder.toString();
    }

    private String formatLocation(TimetableData.ClassItem item) {
        StringBuilder builder = new StringBuilder();
        if (!roomNumber(item).isEmpty()) builder.append("  •  Room ").append(roomNumber(item));
        if (!wing(item).isEmpty()) builder.append("  •  ").append(wing(item));
        return builder.toString();
    }

    private String formatTeacher(TimetableData.ClassItem item) {
        StringBuilder builder = new StringBuilder();
        if (!item.teacher.isEmpty()) builder.append(item.teacher);
        if (!item.batch.isEmpty()) {
            if (builder.length() > 0) builder.append("  •  ");
            builder.append(item.batch);
        }
        return builder.toString();
    }

    private void setHeroLocation(TimetableData.ClassItem item) {
        if (heroRoomText == null || heroWingText == null) return;

        String roomValue = roomNumber(item);
        String wingValue = wing(item);

        heroRoomText.setText(
                roomValue.isEmpty() ? "ROOM\nNot listed" : "ROOM\n" + roomValue
        );
        String locationKind = "WING";
        heroWingText.setText(
                wingValue.isEmpty() ? locationKind + "\nNot listed"
                        : locationKind + "\n" + wingValue
        );
    }

    private void clearHeroLocation() {
        if (heroRoomText == null || heroWingText == null) return;

        heroRoomText.setText("ROOM\n—");
        heroWingText.setText("WING\n—");
    }


    private TextView metricText(String label, String value, int color) {
        TextView t = text(label + "\n" + value, 11, color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setPadding(dp(12), 0, dp(12), 0);
        return t;
    }

    private void animatePageIn(View view) {
        if (view == null) return;
        if (reducedMotion) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(dp(12));
        view.animate()
                .alpha(1f)
                .translationY(0)
                .setDuration(340)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void tap(View view) {
        if (view == null || reducedMotion) return;
        view.animate()
                .scaleX(0.97f)
                .scaleY(0.97f)
                .setDuration(70)
                .withEndAction(() -> view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(110)
                        .setInterpolator(new DecelerateInterpolator())
                        .start())
                .start();
    }

    private void animateHero(String state, int endColor, int borderColor) {
        if (state.equals(lastHeroState)) return;
        lastHeroState = state;

        if (homeHero != null) {
            homeHero.setBackground(glassGradient(
                    SURFACE,
                    endColor,
                    borderColor,
                    CARD_RADIUS,
                    themeGradientOrientation()
            ));
        }

        boolean current = state.startsWith("current:");
        if (current && !reducedMotion) {
            startHeroPulse();
        } else {
            stopHeroPulse();
        }

        if (homeHero != null) {
            if (reducedMotion) {
                homeHero.animate().cancel();
                homeHero.setAlpha(1f);
                homeHero.setTranslationY(0f);
                return;
            }
            homeHero.setAlpha(0.94f);
            homeHero.setTranslationY(dp(4));
            homeHero.animate()
                    .alpha(1f)
                    .translationY(0)
                    .setDuration(260)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void startHeroPulse() {
        if (reducedMotion || heroPulseDot == null || heroPulseAnimator != null) return;
        heroPulseAnimator = android.animation.ObjectAnimator.ofFloat(
                heroPulseDot,
                "alpha",
                0.35f,
                1f
        );
        heroPulseAnimator.setDuration(900);
        heroPulseAnimator.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        heroPulseAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        heroPulseAnimator.start();
    }

    private void stopHeroPulse() {
        if (heroPulseAnimator != null) {
            heroPulseAnimator.cancel();
            heroPulseAnimator = null;
        }
        if (heroPulseDot != null) heroPulseDot.setAlpha(1f);
    }

    private long secondsUntilNextWeekendClass(TimetableData.ClassItem next) {
        LocalDate today = LocalDate.now(zone);
        LocalDate monday;

        if (today.getDayOfWeek() == DayOfWeek.SATURDAY) {
            monday = today.plusDays(2);
        } else {
            monday = today.plusDays(1);
        }

        LocalTime start = LocalTime.parse(next.start, timeFormatter);
        ZonedDateTime target = monday.atTime(start).atZone(zone);
        ZonedDateTime now = ZonedDateTime.now(zone);

        return Math.max(0L, target.toEpochSecond() - now.toEpochSecond());
    }

    private String formatHumanCountdown(long totalSeconds) {
        long safe = Math.max(0L, totalSeconds);
        long days = safe / 86400L;
        long hours = (safe % 86400L) / 3600L;
        long minutes = (safe % 3600L) / 60L;

        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes + "m";
        return minutes + "m";
    }

    private String roomNumber(TimetableData.ClassItem item) {
        if (item.room == null || item.room.isEmpty()) return "";

        String value = item.room;
        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile("\\b(\\d{3})\\b").matcher(value);
        if (matcher.find()) return matcher.group(1);

        return value.startsWith("Library") ? value : "";
    }

    private String wing(TimetableData.ClassItem item) {
        if (item.room == null || item.room.isEmpty()) return "";

        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile("Wing\\s+[A-Z]", java.util.regex.Pattern.CASE_INSENSITIVE)
                        .matcher(item.room);
        if (matcher.find()) return matcher.group().replace("wing", "Wing");

        // Only NMIET room-only common classrooms default to Wing C.
        if (CollegeCatalog.NMIET.equals(getCollegeId()) && item.room.matches("\\d{3}")) {
            return "Wing C";
        }
        return "";
    }

    private void openWhatsApp() {
        String phone = "917499517574";
        String message = "Hi Neal, I have feedback about NextBell.";
        Uri uri = Uri.parse(
                "https://wa.me/" + phone + "?text=" + Uri.encode(message)
        );

        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, "No browser or WhatsApp app is available.", Toast.LENGTH_LONG).show();
        }
    }

    private void openCall() {
        Intent intent = new Intent(Intent.ACTION_DIAL);
        intent.setData(Uri.parse("tel:7499517574"));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, "No dialer app is available.", Toast.LENGTH_LONG).show();
        }
    }

    private void openEmail() {
        Uri uri = Uri.parse(
                "mailto:nealaringale@gmail.com?subject=" +
                        Uri.encode("NextBell feedback / bug report")
        );

        Intent intent = new Intent(Intent.ACTION_SENDTO, uri);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, "No email app is available.", Toast.LENGTH_LONG).show();
        }
    }

    private TextView avatarText() {
        String name = getName();
        String initials = name.isEmpty()
                ? "N"
                : name.substring(0, 1).toUpperCase();

        TextView avatar = text(initials, 15, BG);
        avatar.setGravity(Gravity.CENTER);
        avatar.setTypeface(Typeface.DEFAULT_BOLD);
        avatar.setBackground(round(ACCENT, Color.TRANSPARENT, 999));
        avatar.setContentDescription("Profile and settings");
        avatar.setClickable(true);
        avatar.setFocusable(true);
        avatar.setOnClickListener(v -> navigate("settings"));
        return avatar;
    }

    private TextView chipButton(String label, int fill, int color) {
        TextView chip = text(label, 10, color);
        chip.setGravity(Gravity.CENTER);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        chip.setLetterSpacing(0.04f);
        chip.setBackground(round(fill, Color.TRANSPARENT, 999));
        chip.setClickable(true);
        chip.setFocusable(true);
        return chip;
    }

    private LinearLayout contactButton(
            int iconRes,
            String title,
            String subtitle,
            String detail
    ) {
        LinearLayout button = new LinearLayout(this);
        button.setOrientation(LinearLayout.HORIZONTAL);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(dp(12), dp(10), dp(14), dp(10));
        button.setBackground(round(SURFACE_2, BORDER, 16));
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(title + ": " + detail);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setContentDescription(title + " logo");
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setPadding(dp(8), dp(8), dp(8), dp(8));
        icon.setBackground(round(ACCENT_BG, Color.TRANSPARENT, 12));
        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(dp(42), dp(42));
        iconParams.gravity = Gravity.CENTER_VERTICAL;
        button.addView(icon, iconParams);

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setGravity(Gravity.CENTER_VERTICAL);
        copy.setBaselineAligned(false);
        copy.setPadding(0, dp(1), 0, dp(1));

        TextView titleText = text(title, 12, TEXT);
        titleText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleText.setSingleLine(true);
        titleText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        copy.addView(titleText);

        TextView subtitleText = text(subtitle, 9, MUTED);
        subtitleText.setSingleLine(true);
        subtitleText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        subtitleText.setPadding(0, dp(3), 0, 0);
        copy.addView(subtitleText);

        TextView detailText = text(detail, 9, SUBTLE);
        detailText.setSingleLine(true);
        detailText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        detailText.setPadding(0, dp(3), 0, 0);
        copy.addView(detailText);

        LinearLayout.LayoutParams copyParams =
                new LinearLayout.LayoutParams(0, -2, 1f);
        copyParams.setMargins(dp(11), 0, 0, 0);
        button.addView(copy, copyParams);

        TextView arrow = text("›", 25, MUTED);
        arrow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams arrowParams =
                new LinearLayout.LayoutParams(dp(24), dp(42));
        arrowParams.gravity = Gravity.CENTER_VERTICAL;
        button.addView(arrow, arrowParams);

        installPressAnimation(button);
        return button;
    }

    private LinearLayout.LayoutParams contactParams() {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, dp(62));
        params.height = dp(Math.max(64, CONTROL_HEIGHT + 16));
        params.setMargins(0, 0, 0, dp(9));
        return params;
    }

    private TextView actionButton(String label, boolean primary) {
        int fill = primary ? ACCENT : SURFACE_2;
        int textColor = primary ? BG : TEXT;

        TextView button = text(label, 11, textColor);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        button.setLetterSpacing(0.025f);
        button.setMinHeight(dp(CONTROL_HEIGHT));
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setBackground(ripple(
                fill,
                blend(fill, BG, 0.16f),
                primary ? ACCENT : BORDER,
                BUTTON_RADIUS
        ));
        button.setClickable(true);
        button.setFocusable(true);
        installPressAnimation(button);
        return button;
    }

    private TextView sectionLabel(String value) {
        TextView t = text(value, 10, MUTED);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setLetterSpacing(0.09f);
        t.setPadding(0, 0, 0, 0);
        return t;
    }

    private EditText field(String value, boolean number) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(
                number
                        ? InputType.TYPE_CLASS_NUMBER
                        : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS
        );
        input.setTextSize(16);
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setHint(value);
        input.setPadding(dp(13), dp(6), dp(13), dp(6));
        input.setBackground(round(SURFACE_2, Color.TRANSPARENT, 14));
        return input;
    }

    private LinearLayout.LayoutParams fieldParams() {
        return new LinearLayout.LayoutParams(-1, dp(50));
    }

    private LinearLayout.LayoutParams fieldParamsWithTop() {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, dp(50));
        params.setMargins(0, dp(9), 0, 0);
        return params;
    }

    private String greetingForHour(int hour) {
        if (hour < 12) return "Good morning";
        if (hour < 18) return "Good afternoon";
        return "Good evening";
    }

    private void updateClock() {
        if (liveClock == null || liveDate == null) return;

        ZonedDateTime now = ZonedDateTime.now(zone);
        liveClock.setText(now.format(clockFormatter));
        liveDate.setText(now.format(dateFormatter));

        if (greetingText != null) {
            greetingText.setText(greetingForHour(now.getHour()) + ", " + getName());
        }
    }

    private boolean isNotificationGranted() {
        NotificationManager manager = (NotificationManager)
                getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        NotificationChannel channel = manager.getNotificationChannel(
                NotificationScheduler.CHANNEL_ID
        );
        if (channel != null && channel.getImportance() == NotificationManager.IMPORTANCE_NONE) {
            return false;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true;
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestNotificationAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            openNotificationSettings();
            return;
        }

        boolean requestedBefore = preferences.getBoolean(
                KEY_NOTIFICATION_PERMISSION_REQUESTED, false
        );
        if (requestedBefore && !shouldShowRequestPermissionRationale(
                Manifest.permission.POST_NOTIFICATIONS
        )) {
            openNotificationSettings();
            return;
        }

        preferences.edit()
                .putBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, true)
                .apply();

        requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS},
                7001
        );
    }

    private void openNotificationSettings() {
        openedNotificationSettings = true;
        Intent settingsIntent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        try {
            startActivity(settingsIntent);
        } catch (ActivityNotFoundException exception) {
            Intent appSettings = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            try {
                startActivity(appSettings);
            } catch (ActivityNotFoundException ignored) {
                Toast.makeText(this, "Open NextBell in system settings to enable reminders.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showPaymentAlertTrackingManager() {
        boolean notificationAccess = TransactionNotificationAccess.hasAccess(this);
        boolean smsPermission = SmsTransactionService.hasReceivePermission(this);
        boolean readPermission = SmsTransactionService.hasReadPermission(this);
        boolean trackingEnabled = SmsTransactionService.isEnabled(preferences);
        boolean listenerConnected = preferences.getBoolean(
                SmsTransactionService.KEY_LISTENER_CONNECTED, false
        );

        LinearLayout sheet = dialogSheet();
        ImageView icon = dialogIcon(R.drawable.ic_wallet, ACCENT);
        sheet.addView(icon, dialogMarginParams(46, 0, 0, 12));

        TextView title = text("Automatic expense detection", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        TextView intro = text(
                "Set it up in a few guided steps. You can use direct bank SMS access, payment notifications, or both. Manual expense entry always remains available.",
                11, MUTED
        );
        intro.setPadding(0, dp(6), 0, dp(13));
        sheet.addView(intro);

        TextView overall = text(
                trackingEnabled ? "●  AUTOMATIC TRACKING IS ON"
                        : (smsPermission || notificationAccess)
                                ? "●  ACCESS AVAILABLE — TRACKING IS OFF"
                                : "●  SETUP NOT FINISHED",
                10, trackingEnabled ? ACCENT : SUBTLE
        );
        overall.setTypeface(Typeface.DEFAULT_BOLD);
        overall.setPadding(dp(12), dp(10), dp(12), dp(10));
        overall.setBackground(round(SURFACE_2, BORDER, SMALL_RADIUS));
        sheet.addView(overall, sectionParams(0, 12));

        TextView smsAction = addPaymentSetupStep(
                sheet, "STEP 1  ·  RECOMMENDED",
                "Allow bank SMS access",
                "Lets NextBell detect incoming transaction messages from your bank. Android will show a permission prompt. Message text is processed on this device; only recognised transaction details are stored.",
                smsPermission ? "PERMISSION GRANTED" : "NOT GRANTED",
                smsPermission ? "SMS permission granted" : "Allow SMS permission",
                smsPermission
        );

        TextView notificationAction = addPaymentSetupStep(
                sheet, "STEP 2  ·  OPTIONAL FALLBACK",
                "Allow payment notifications",
                "Useful for UPI apps that show payment notifications instead of bank SMS. NextBell only processes supported transaction alerts while access is enabled.",
                notificationAccess ? "ACCESS ENABLED" : "NOT ENABLED",
                notificationAccess ? "Notification access enabled" : "Open notification access settings",
                notificationAccess
        );

        TextView historyAction = addPaymentSetupStep(
                sheet, "STEP 3  ·  OPTIONAL",
                "Import older bank messages",
                "Scans up to the last 30 days of inbox messages once. Android asks for separate SMS inbox permission. This is not required for future automatic detection.",
                readPermission ? "INBOX PERMISSION GRANTED" : "NOT REQUESTED",
                "Import recent bank SMS",
                false
        );

        TextView privacy = text(
                "Privacy: raw SMS and notification text are not saved or uploaded. Only parsed transaction fields and a duplicate fingerprint are kept. If you turn on Cloud Sync, parsed expense records sync to your own Firebase account.",
                9, MUTED
        );
        privacy.setPadding(dp(2), dp(12), dp(2), dp(10));
        sheet.addView(privacy);

        long smsCount = preferences.getLong(SmsTransactionService.KEY_SMS_IMPORTED_COUNT, 0L);
        long notificationCount = preferences.getLong(
                SmsTransactionService.KEY_NOTIFICATION_IMPORTED_COUNT, 0L);
        long receivedCount = preferences.getLong(
                SmsTransactionService.KEY_SMS_RECEIVED_COUNT, 0L);
        TextView activity = text(
                "Activity on this phone: " + smsCount + " SMS transactions · "
                        + notificationCount + " notification transactions · "
                        + receivedCount + " incoming SMS events"
                        + (listenerConnected ? " · notification listener connected" : ""),
                9, MUTED
        );
        sheet.addView(activity);

        TextView trackingAction = actionButton(
                trackingEnabled ? "TURN OFF AUTOMATIC TRACKING"
                        : "TURN ON AUTOMATIC TRACKING",
                true
        );
        LinearLayout.LayoutParams trackingParams =
                new LinearLayout.LayoutParams(-1, dp(48));
        trackingParams.setMargins(0, dp(16), 0, dp(4));
        sheet.addView(trackingAction, trackingParams);

        TextView close = dialogTextAction("CLOSE");
        LinearLayout.LayoutParams closeParams =
                new LinearLayout.LayoutParams(-1, dp(42));
        closeParams.setMargins(0, dp(4), 0, 0);
        sheet.addView(close, closeParams);

        Dialog dialog = showBottomSheet(sheet);
        smsAction.setOnClickListener(v -> {
            tap(v);
            dialog.dismiss();
            enableDirectSmsTracking();
        });
        notificationAction.setOnClickListener(v -> {
            tap(v);
            dialog.dismiss();
            openPaymentNotificationSettings();
        });
        historyAction.setOnClickListener(v -> {
            tap(v);
            dialog.dismiss();
            importRecentSmsHistory();
        });
        trackingAction.setOnClickListener(v -> {
            tap(v);
            if (trackingEnabled) {
                SmsTransactionService.setEnabled(preferences, false);
                Toast.makeText(this, "Automatic payment tracking is off.", Toast.LENGTH_LONG).show();
            } else if (smsPermission || notificationAccess) {
                SmsTransactionService.setEnabled(preferences, true);
                Toast.makeText(this, "Automatic payment tracking is on.", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Complete Step 1 or Step 2 before turning tracking on.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            dialog.dismiss();
            refreshMoneyAndSettings();
        });
        close.setOnClickListener(v -> dialog.dismiss());
    }

    /** Adds a full-width, vertically stacked permission step and returns its action button. */
    private TextView addPaymentSetupStep(
            LinearLayout parent, String eyebrow, String heading, String description,
            String status, String actionLabel, boolean alreadyGranted
    ) {
        LinearLayout card = cardColumn();
        card.setPadding(dp(14), dp(13), dp(14), dp(13));

        TextView step = text(eyebrow, 9, ACCENT);
        step.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(step);

        TextView title = text(heading, 14, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(5), 0, 0);
        card.addView(title);

        TextView detail = text(description, 10, MUTED);
        detail.setPadding(0, dp(5), 0, dp(8));
        card.addView(detail);

        TextView state = text(
                (alreadyGranted ? "✓  " : "○  ") + status,
                9, alreadyGranted ? ACCENT : SUBTLE
        );
        state.setTypeface(Typeface.DEFAULT_BOLD);
        state.setPadding(0, 0, 0, dp(9));
        card.addView(state);

        TextView action = actionButton(actionLabel, !alreadyGranted);
        card.addView(action, new LinearLayout.LayoutParams(-1, dp(44)));
        parent.addView(card, sectionParams(0, 9));
        action.setEnabled(!alreadyGranted);
        if (alreadyGranted) action.setAlpha(0.72f);
        return action;
    }

    private void enableDirectSmsTracking() {
        if (SmsTransactionService.hasReceivePermission(this)) {
            SmsTransactionService.setEnabled(preferences, true);
            refreshMoneyAndSettings();
            Toast.makeText(this, "Direct bank SMS tracking is enabled.", Toast.LENGTH_LONG).show();
        } else {
            requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS}, REQUEST_SMS_TRACKING);
        }
    }

    private void showPaymentTrackingMoreOptions() {
        String[] options = {
                "Import recent bank SMS (last 30 days)",
                "Manage notification access",
                "Reconnect notification listener"
        };
        new AlertDialog.Builder(this)
                .setTitle("Payment tracking options")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) importRecentSmsHistory();
                    else {
                        openPaymentNotificationSettings();
                        if (which == 2) Toast.makeText(this,
                                "Turn NextBell notification access off and on to reconnect it.",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void importRecentSmsHistory() {
        new AlertDialog.Builder(this)
                .setTitle("Import recent bank messages")
                .setMessage("If you continue, NextBell will scan SMS inbox messages from the last 30 days on this device to identify supported bank/payment transactions. Message text is processed locally and is not saved or uploaded. Only parsed transaction details and a duplicate fingerprint are retained. If you separately enable Cloud Sync, parsed expense records sync to your own Firebase account. This scan is optional and starts only when you confirm; manual expense entry remains available.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Continue", (dialog, which) -> {
                    if (!SmsTransactionService.hasReadPermission(this)) {
                        requestPermissions(
                                new String[]{Manifest.permission.READ_SMS}, REQUEST_SMS_HISTORY
                        );
                    } else {
                        performRecentSmsImport();
                    }
                })
                .show();
    }

    private void performRecentSmsImport() {
        Toast.makeText(this, "Scanning recent messages locally…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            int count = SmsTransactionService.importRecentInbox(this, preferences);
            handler.post(() -> {
                Toast.makeText(this, count > 0 ? "Imported " + count + " transactions."
                        : "No supported transaction SMS found.", Toast.LENGTH_LONG).show();
                if ("expenses".equals(selectedScreen)) buildExpensesScreen();
                if ("settings".equals(selectedScreen)) buildSettingsScreen();
                updateBottomNav();
            });
        }, "NextBell-SMS-history").start();
    }

    private void openPaymentNotificationSettings() {
        new AlertDialog.Builder(this)
                .setTitle("Notification access for payment tracking")
                .setMessage("The next screen is Android system settings.\n\n1. Find NextBell in the app list.\n2. Turn ON Allow notification access (the wording may vary by phone).\n3. Confirm Allow if Android asks again.\n4. Press Back to return to NextBell; the status will update here.\n\nThis is optional and is mainly a fallback for UPI apps. NextBell processes supported payment alerts on this device; raw notification text is not saved or uploaded.")
                .setNegativeButton("Not now", null)
                .setPositiveButton("Continue to settings", (dialog, which) -> launchPaymentNotificationSettings())
                .show();
    }

    private void launchPaymentNotificationSettings() {
        if (!TransactionNotificationAccess.hasAccess(this)) {
            preferences.edit().putBoolean(KEY_PENDING_PAYMENT_ALERT_SETUP, true).apply();
        } else {
            preferences.edit().remove(KEY_PENDING_PAYMENT_ALERT_SETUP).apply();
        }
        try {
            startActivity(TransactionNotificationAccess.settingsIntent());
        } catch (ActivityNotFoundException exception) {
            preferences.edit().remove(KEY_PENDING_PAYMENT_ALERT_SETUP).apply();
            new AlertDialog.Builder(this)
                    .setTitle("Notification access")
                    .setMessage("Open Android Settings, search for Notification access, and enable NextBell.")
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    private void openNextBellAppSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.fromParts("package", getPackageName(), null));
            startActivity(intent);
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, "Open Android Settings → Apps → NextBell → Permissions.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openPrivacyPolicy() {
        openNextBellPublicPage("https://nealaringale.github.io/NextBell/privacy-policy.html");
    }

    private void openAccountDeletionPage() {
        openNextBellPublicPage("https://nealaringale.github.io/NextBell/delete-account.html");
    }

    private void openNextBellPublicPage(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "No browser is available to open this page.", Toast.LENGTH_LONG).show();
        }
    }

    private void refreshMoneyAndSettings() {
        if ("expenses".equals(selectedScreen)) buildExpensesScreen();
        else if ("settings".equals(selectedScreen)) buildSettingsScreen();
        updateBottomNav();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            NotificationScheduler.scheduleUpcoming(this);
            return;
        }

        if (isNotificationGranted()) {
            NotificationScheduler.scheduleUpcoming(this);
            return;
        }

        if (preferences.getBoolean(KEY_NOTIFICATION_PROMPTED, false)) {
            return;
        }

        preferences.edit().putBoolean(KEY_NOTIFICATION_PROMPTED, true).apply();

        new AlertDialog.Builder(this)
                .setTitle("Class reminders")
                .setMessage(
                        "NextBell can remind you 15 minutes before your personalized classes."
                )
                .setNegativeButton("Not now", null)
                .setPositiveButton("Enable", (dialog, which) -> {
                    requestNotificationAccess();
                })
                .show();
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == 7001) {
            NotificationScheduler.scheduleUpcoming(this);
            if ("settings".equals(selectedScreen)) {
                buildSettingsScreen();
                updateBottomNav();
            }
            return;
        }
        if (requestCode == REQUEST_SMS_TRACKING) {
            if (SmsTransactionService.hasReceivePermission(this)) {
                SmsTransactionService.setEnabled(preferences, true);
                Toast.makeText(this, "SMS permission granted. Automatic tracking is on.",
                        Toast.LENGTH_LONG).show();
                refreshMoneyAndSettings();
                handler.postDelayed(this::showPaymentAlertTrackingManager, 350);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("SMS permission wasn't granted")
                        .setMessage("Android did not grant NextBell SMS access. You can still use payment notification access as an optional alternative.\n\nIf you want to retry, open App info → Permissions → SMS and check whether Android offers the permission for this installation.")
                        .setNegativeButton("Use notifications instead", (dialog, which) ->
                                openPaymentNotificationSettings())
                        .setPositiveButton("Open app settings", (dialog, which) ->
                                openNextBellAppSettings())
                        .setNeutralButton("Not now", null)
                        .show();
                refreshMoneyAndSettings();
            }
            return;
        }
        if (requestCode == REQUEST_SMS_HISTORY) {
            if (SmsTransactionService.hasReadPermission(this)) performRecentSmsImport();
            else Toast.makeText(this, "SMS inbox access was not granted.", Toast.LENGTH_LONG).show();
            return;
        }
    }

    private void startBackupExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(LocalDataBackup.MIME_TYPE);
        intent.putExtra(
                Intent.EXTRA_TITLE,
                "NextBell-backup-" + LocalDate.now(zone) + ".json"
        );
        try {
            startActivityForResult(intent, REQUEST_EXPORT_BACKUP);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "No file app is available to save a backup.", Toast.LENGTH_LONG).show();
        }
    }

    private void startBackupImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(LocalDataBackup.MIME_TYPE);
        try {
            startActivityForResult(intent, REQUEST_IMPORT_BACKUP);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "No file app is available to open a backup.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        if (requestCode == REQUEST_EXPORT_BACKUP) {
            try (java.io.OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) throw new java.io.IOException("Could not open the backup file.");
                LocalDataBackup.write(preferences, output);
                Toast.makeText(this, "Backup saved.", Toast.LENGTH_LONG).show();
            } catch (Exception exception) {
                Toast.makeText(this, "Could not save that backup file.", Toast.LENGTH_LONG).show();
            }
            return;
        }

        if (requestCode == REQUEST_IMPORT_BACKUP) {
            try (java.io.InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) throw new java.io.IOException("Could not open the backup file.");
                Map<String, Object> backup = LocalDataBackup.read(input);
                confirmBackupRestore(backup);
            } catch (Exception exception) {
                Toast.makeText(this, "That file is not a readable NextBell backup.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void confirmBackupRestore(Map<String, Object> backup) {
        new AlertDialog.Builder(this)
                .setTitle("Replace this phone’s NextBell data?")
                .setMessage(
                        "Restoring replaces the profile, theme, reminders and spending currently in NextBell. "
                                + "The backup has been checked and your current data is not changed unless you continue."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore backup", (dialog, which) -> {
                    try {
                        LocalDataBackup.restore(preferences, backup);
                        themeIndex = clampTheme(preferences.getInt(KEY_THEME, DEFAULT_THEME_INDEX));
                        reducedMotion = preferences.getBoolean(KEY_REDUCED_MOTION, false);
                        selectedScreen = "home";
                        lastScreenIndex = 0;
                        lastHeroState = "";
                        lastHomeScheduleSignature = "";
                        lastWeekScheduleSignature = "";
                        applyTheme();
                        if (hasSavedProfile()) {
                            weekSelectedDay = todayNameOrMonday();
                            openApp();
                        } else {
                            showSetupScreen();
                        }
                        Toast.makeText(this, "Backup restored.", Toast.LENGTH_LONG).show();
                    } catch (Exception exception) {
                        Toast.makeText(this, "Could not restore that backup.", Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }

    private String formatTodayDate() {
        return LocalDate.now(zone).format(dateFormatter).toUpperCase();
    }

    private int toSeconds(String value) {
        return LocalTime.parse(value, timeFormatter).toSecondOfDay();
    }

    private int nowSeconds() {
        return LocalTime.now(zone).toSecondOfDay();
    }

    private String formatCountdown(int totalSeconds) {
        int safe = Math.max(0, totalSeconds);
        int hours = safe / 3600;
        int minutes = (safe % 3600) / 60;
        int seconds = safe % 60;

        if (hours > 0) {
            return String.format("%02d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format("%02d:%02d", minutes, seconds);
    }

    private String formatTime(String value) {
        LocalTime t = LocalTime.parse(value, timeFormatter);
        int h = t.getHour();
        String suffix = h >= 12 ? "PM" : "AM";
        int hour = h % 12 == 0 ? 12 : h % 12;
        return hour + ":" + String.format("%02d", t.getMinute()) + " " + suffix;
    }

    private String todayName() {
        return CollegeScheduleData.dayName(LocalDate.now(zone));
    }

    private String todayNameOrMonday() {
        String today = todayName();
        return today.isEmpty() ? "Monday" : today;
    }

    private View spacer(int widthPx, int heightPx) {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(widthPx, heightPx));
        return view;
    }

    private TextView text(String value, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    private StateListDrawable ripple(int normal, int pressed, int stroke, int radiusDp) {
        StateListDrawable states = new StateListDrawable();
        states.addState(
                new int[]{android.R.attr.state_pressed},
                round(pressed, stroke, radiusDp)
        );
        states.addState(
                new int[]{android.R.attr.state_focused},
                round(pressed, stroke, radiusDp)
        );
        states.addState(new int[]{}, round(normal, stroke, radiusDp));
        return states;
    }

    private GradientDrawable gradientRound(
            int start,
            int end,
            int stroke,
            int radiusDp,
            GradientDrawable.Orientation orientation
    ) {
        GradientDrawable d = new GradientDrawable(orientation, new int[]{start, end});
        d.setCornerRadius(dp(radiusDp));
        if (stroke != Color.TRANSPARENT) d.setStroke(dp(1), stroke);
        return d;
    }

    private GradientDrawable glassGradient(
            int start,
            int end,
            int stroke,
            int radiusDp,
            GradientDrawable.Orientation orientation
    ) {
        GradientDrawable d = new GradientDrawable(
                orientation,
                new int[]{glassColor(blend(start, TEXT, 0.025f)),
                        glassColor(blend(end, TEXT, 0.045f))}
        );
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(dp(1), glassBorder(stroke));
        return d;
    }

    private int glassColor(int color) {
        return Color.argb(isLightTheme() ? 250 : 246,
                Color.red(color), Color.green(color), Color.blue(color));
    }

    private int glassBorder(int color) {
        return Color.argb(isLightTheme() ? 190 : 155,
                Color.red(color), Color.green(color), Color.blue(color));
    }

    private GradientDrawable round(int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        if (stroke != Color.TRANSPARENT) {
            d.setStroke(dp(1), stroke);
        }
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private int blend(int a, int b, float amountB) {
        float amount = Math.max(0f, Math.min(1f, amountB));
        int ar = Color.red(a), ag = Color.green(a), ab = Color.blue(a);
        int br = Color.red(b), bg = Color.green(b), bb = Color.blue(b);
        return Color.rgb(
                Math.round(ar + (br - ar) * amount),
                Math.round(ag + (bg - ag) * amount),
                Math.round(ab + (bb - ab) * amount)
        );
    }


    private int CARD_RADIUS() { return CARD_RADIUS; }
    private int BUTTON_RADIUS() { return BUTTON_RADIUS; }
    private int PILL_RADIUS() { return 999; }
    private int CONTROL_HEIGHT_DP() { return CONTROL_HEIGHT; }

    private int screenIndex(String screen) {
        if ("home".equals(screen)) return 0;
        if ("week".equals(screen)) return 1;
        if ("expenses".equals(screen)) return 3;
        if ("campus".equals(screen)) return 2;
        return 4;
    }

    private int themeHeadingSize() {
        switch (themeIndex) {
            case 1: return 30;
            case 2: return 28;
            case 3: return 30;
            default: return 29;
        }
    }

    private int themeContentPadding() {
        switch (themeIndex) {
            case 1: return 20;
            case 2: return 22;
            case 3: return 19;
            default: return 20;
        }
    }

    private int themeTopPadding() {
        switch (themeIndex) {
            case 1: return 18;
            case 2: return 24;
            case 3: return 17;
            default: return 18;
        }
    }

    private GradientDrawable.Orientation themeGradientOrientation() {
        switch (themeIndex) {
            case 1: return GradientDrawable.Orientation.LEFT_RIGHT;
            case 2: return GradientDrawable.Orientation.TOP_BOTTOM;
            case 3: return GradientDrawable.Orientation.TL_BR;
            case 4: return GradientDrawable.Orientation.BL_TR;
            default: return GradientDrawable.Orientation.TR_BL;
        }
    }

    private void animateScreenTransition(View view, boolean forward) {
        if (view == null) return;

        if (reducedMotion) {
            view.animate().cancel();
            view.setAlpha(1f);
            view.setScaleX(1f);
            view.setScaleY(1f);
            view.setTranslationX(0f);
            view.setTranslationY(0f);
            return;
        }
        view.setAlpha(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
        view.setTranslationX(forward ? dp(14) : -dp(14));
        view.setTranslationY(0);

        view.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0)
                .translationY(0)
                .setDuration(190)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .start();
    }

    private void animateThemeRefresh() {
        if (root == null) return;
        if (reducedMotion) return;
        root.setAlpha(0.94f);
        root.animate()
                .alpha(1f)
                .setDuration(150)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void animateListItem(View view, int index) {
        if (view == null) return;
        if (reducedMotion) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(dp(6));
        view.setScaleX(1f);
        view.setScaleY(1f);
        view.animate()
                .alpha(1f)
                .translationY(0)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(Math.min(120, index * 20L))
                .setDuration(170)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void installPressAnimation(View view) {
        if (view == null) return;
        view.setClickable(true);
        view.setFocusable(true);
        if (reducedMotion) return;
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    v.animate().cancel();
                    v.animate()
                            .scaleX(0.985f)
                            .scaleY(0.985f)
                            .alpha(0.96f)
                            .setDuration(65)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    v.animate().cancel();
                    v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(110)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                    break;
            }
            return false;
        });
    }

    private class SpendingChartView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private java.util.Map<String, Long> totals = new java.util.HashMap<>();
        private long total;

        SpendingChartView(android.content.Context context) {
            super(context);
            paint.setStrokeCap(Paint.Cap.ROUND);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        void setData(java.util.Map<String, Long> totals, long total) {
            this.totals = totals == null
                    ? new java.util.HashMap<>()
                    : new java.util.HashMap<>(totals);
            this.total = total;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float radius = Math.min(getWidth(), getHeight()) * 0.39f;
            bounds.set(cx - radius, cy - radius, cx + radius, cy + radius);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dpValue(10));
            paint.setColor(Color.argb(55, 255, 255, 255));
            canvas.drawArc(bounds, 0, 360, false, paint);

            if (total > 0) {
                float startAngle = -90f;
                for (int i = 0; i < ExpenseStore.CATEGORIES.length; i++) {
                    String category = ExpenseStore.CATEGORIES[i];
                    long amount = totals.containsKey(category) ? totals.get(category) : 0L;
                    if (amount <= 0) continue;

                    float sweep = 360f * ((float) amount / (float) total);
                    paint.setColor(chartColor(i));
                    canvas.drawArc(bounds, startAngle, Math.max(4f, sweep - 3f), false, paint);
                    startAngle += sweep;
                }
            }

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TEXT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            paint.setTextSize(dpValue(16));
            canvas.drawText(total > 0 ? compactRupees(total) : "₹0", cx, cy + dpValue(5), paint);

            paint.setColor(MUTED);
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            paint.setTextSize(dpValue(8));
            canvas.drawText("TOTAL", cx, cy + dpValue(19), paint);
        }

        private int chartColor(int index) {
            if (index % 2 == 0) return ACCENT;
            if (index % 3 == 0) return ACCENT_2;
            return blend(ACCENT, ACCENT_2, 0.48f);
        }

        private String compactRupees(long paise) {
            double rupees = paise / 100d;
            if (rupees >= 100000d) return "₹" + String.format(Locale.ENGLISH, "%.1fL", rupees / 100000d);
            if (rupees >= 1000d) return "₹" + String.format(Locale.ENGLISH, "%.1fK", rupees / 1000d);
            return formatRupees(paise);
        }

        private float dpValue(float dp) {
            return dp * getResources().getDisplayMetrics().density;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }


}