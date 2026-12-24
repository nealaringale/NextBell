package com.nealaringale.nextbelladmin;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;

import com.google.firebase.firestore.DocumentSnapshot;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * NextBell Faculty — Editorial Intelligence workspace.
 * Native Android Java UI backed by verified Firebase institutional membership.
 */
public class TeacherActivity extends ComponentActivity {
    private static final String PREFS = "nextbell_faculty";
    private static final String KEY_INSTITUTION = "institution_id";
    private static final String KEY_THEME_MODE = "faculty_theme_mode";
    private static final String KEY_TASKS = "teacher_tasks";
    private static final String KEY_DEMO_USERNAME = "faculty_demo_username";

    private boolean demoModeActive = false;
    private FacultyDemoAccounts.Account demoAccount;
    private String demoPage = "Today";
    private String demoSessionId = "";
    private String demoSessionTitle = "";
    private String demoSessionDate = "";

    /** Unified record wrapper for live Firestore DocumentSnapshots and debug test records. */
    static final class FacultyRecord {
        final String id;
        final DocumentSnapshot snapshot;
        final Map<String, Object> map;

        FacultyRecord(DocumentSnapshot snapshot) {
            this.id = snapshot.getId();
            this.snapshot = snapshot;
            this.map = null;
        }

        FacultyRecord(String id, Map<String, Object> map) {
            this.id = id;
            this.snapshot = null;
            this.map = map;
        }

        String getId() { return id; }

        Object get(String key) {
            return snapshot != null ? snapshot.get(key) : (map == null ? null : map.get(key));
        }

        String getString(String key) {
            Object v = get(key);
            return v == null ? null : String.valueOf(v);
        }

        Long getLong(String key) {
            if (snapshot != null) return snapshot.getLong(key);
            Object v = get(key);
            return v instanceof Number ? ((Number) v).longValue() : null;
        }

        Double getDouble(String key) {
            if (snapshot != null) return snapshot.getDouble(key);
            Object v = get(key);
            return v instanceof Number ? ((Number) v).doubleValue() : null;
        }
    }

    private TeacherCloudRepository repository;
    private SharedPreferences preferences;
    private FacultyTheme theme;
    private FacultyUI ui;

    private LinearLayout content;
    private ScrollView mainScroll;

    private String institutionId = "NMIET";
    private String themeMode = "system";
    private String activeTab = "Today";
    private String subPage = "";
    private String classFilter = "ALL";
    private String classQuery = "";
    private String rosterFilter = "ALL";
    private String rosterQuery = "";
    private boolean loadingWorkspace = false;

    private FacultyRecord selectedSession;
    private FacultyRecord selectedAssignment;
    private FacultyRecord selectedStudent;

    private final List<FacultyRecord> sessions = new ArrayList<>();
    private final List<FacultyRecord> feedbackSummaries = new ArrayList<>();
    private final List<FacultyRecord> assignments = new ArrayList<>();

    // Cached session roster state for optimistic one-tap attendance updates.
    private final List<FacultyRecord> currentRoster = new ArrayList<>();
    private final Map<String, FacultyRecord> currentSelfReports = new HashMap<>();
    private final Map<String, String> currentOfficialStatus = new HashMap<>();
    private boolean rosterLoaded = false;

    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private final DateTimeFormatter shortDateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH);
    private final DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        institutionId = preferences.getString(KEY_INSTITUTION, "NMIET");
        themeMode = preferences.getString(KEY_THEME_MODE, "system");
        applyTheme();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!handleInternalBack()) {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        repository = new TeacherCloudRepository(this);
        if (BuildConfig.DEBUG && FacultyDemoAccounts.isEnabled()) {
            FacultyDemoAccounts.Account restoredDemo = FacultyDemoAccounts.findByUsername(
                    preferences.getString(KEY_DEMO_USERNAME, ""));
            if (restoredDemo != null) {
                demoAccount = restoredDemo;
                demoModeActive = true;
                renderDemoWorkspace();
                return;
            }
        }
        if (repository.hasSignedInUser()) {
            verifyAndOpen();
        } else {
            renderLogin("");
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (demoModeActive) {
            applyTheme();
            renderDemoWorkspace();
            return;
        }
        if ("system".equals(themeMode)) {
            applyTheme();
            if (repository != null && repository.hasSignedInUser() && !repository.teacherUid().isEmpty()) {
                renderWorkspace();
            } else {
                renderLogin("");
            }
        }
    }

    private boolean handleInternalBack() {
        if (demoModeActive) {
            if (!demoSessionId.isEmpty()) {
                demoSessionId = "";
                demoSessionTitle = "";
                demoSessionDate = "";
                demoPage = "Classes";
                renderDemoWorkspace();
                return true;
            }
            if (!isDemoRootPage(demoPage)) {
                demoPage = "Tools";
                renderDemoWorkspace();
                return true;
            }
            if (!"Today".equals(demoPage)) {
                demoPage = "Today";
                renderDemoWorkspace();
                return true;
            }
            return false;
        }
        if ("student-detail".equals(subPage) && selectedSession != null) {
            subPage = "session";
            renderWorkspace();
            return true;
        }
        if ("assignment-detail".equals(subPage)) {
            subPage = "assignments";
            renderWorkspace();
            return true;
        }
        if (!subPage.isEmpty()) {
            subPage = "";
            renderWorkspace();
            return true;
        }
        if (!"Today".equals(activeTab)) {
            activeTab = "Today";
            renderWorkspace();
            return true;
        }
        return false;
    }

    private void applyTheme() {
        theme = FacultyTheme.resolve(this, themeMode);
        theme.applySystemBars(this);
        if (ui == null) {
            ui = new FacultyUI(this, theme);
        } else {
            ui.setTheme(theme);
        }
    }

    private void applySystemInsets(View root) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
    }

    private FrameLayout responsiveContainer(View child) {
        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(theme.bg);
        int maxW = dp(600);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                screenW > maxW ? maxW : -1, -1, Gravity.CENTER_HORIZONTAL);
        outer.addView(child, lp);
        return outer;
    }

    // -------------------------------------------------------------------------
    // Authentication
    // -------------------------------------------------------------------------

    private void renderLogin(String errorBanner) {
        LinearLayout root = ui.column();
        root.setBackgroundColor(theme.bg);
        applySystemInsets(root);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout page = ui.column();
        page.setGravity(Gravity.CENTER_VERTICAL);
        page.setPadding(dp(24), dp(36), dp(24), dp(36));
        scroll.addView(page);

        // Brand lockup with vector logo
        LinearLayout brandLockup = ui.row(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(theme.dark ? R.drawable.ic_faculty_logo_dark : R.drawable.ic_faculty_logo_light);
        logo.setContentDescription("NextBell Faculty Logo");
        brandLockup.addView(logo, ui.params(dp(44), dp(44)));

        LinearLayout brandText = ui.column();
        brandText.setPadding(dp(12), 0, 0, 0);
        TextView eyebrow = ui.text("NEXTBELL FACULTY", 11, theme.accent, true);
        eyebrow.setLetterSpacing(0.14f);
        brandText.addView(eyebrow);
        ui.addTop(brandText, ui.text("Editorial Intelligence", 12, theme.muted, false), 2);
        brandLockup.addView(brandText);
        page.addView(brandLockup);

        TextView hero = ui.display("Sign in to your\nfaculty workspace", theme.ink);
        hero.setLineSpacing(dp(4), 1f);
        ui.addTop(page, hero, 24);
        ui.addTop(page, ui.text("Attendance, anonymous lecture insights & class tools.",
                14, theme.muted, false), 8);

        LinearLayout card = ui.card();
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        ui.addTop(page, card, 24);

        Spinner college = ui.spinner(new String[]{"NMIET", "DYPIT"});
        college.setSelection("DYPIT".equals(institutionId) ? 1 : 0);
        card.addView(ui.microLabel("INSTITUTION"));
        ui.addTop(card, college, 6);

        EditText email = ui.input("e.g. vrushali.gujar", InputType.TYPE_CLASS_TEXT);
        ui.addTop(card, ui.microLabel("FACULTY USERNAME"), 14);
        ui.addTop(card, email, 6);

        ui.addTop(card, ui.microLabel("PASSWORD"), 14);
        LinearLayout passRow = ui.row(Gravity.CENTER_VERTICAL);
        passRow.setBackground(theme.rounded(this, theme.surfaceAlt, theme.border, FacultyTheme.RADIUS_INPUT));
        EditText password = new EditText(this);
        password.setBackground(null);
        password.setSingleLine(true);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setTextSize(14);
        password.setTextColor(theme.ink);
        password.setHintTextColor(theme.muted);
        password.setHint("Password");
        password.setMinimumHeight(dp(FacultyTheme.BTN_HEIGHT));
        password.setPadding(dp(14), dp(10), dp(8), dp(10));
        passRow.addView(password, new LinearLayout.LayoutParams(0, -2, 1f));

        final boolean[] passVisible = {false};
        ImageView eyeBtn = ui.iconButton(R.drawable.ic_eye, theme.muted, "Show password");
        eyeBtn.setOnClickListener(v -> {
            ui.haptic(v);
            passVisible[0] = !passVisible[0];
            int sel = password.getSelectionEnd();
            password.setInputType(InputType.TYPE_CLASS_TEXT | (passVisible[0]
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            password.setSelection(Math.max(0, sel));
            eyeBtn.setImageDrawable(ui.tintedDrawable(
                    passVisible[0] ? R.drawable.ic_eye_off : R.drawable.ic_eye, theme.muted));
            eyeBtn.setContentDescription(passVisible[0] ? "Hide password" : "Show password");
        });
        passRow.addView(eyeBtn, ui.params(dp(44), dp(44)));
        ui.addTop(card, passRow, 6);

        TextView signIn = ui.button("Sign in", true);
        ui.addTop(card, signIn, 20);

        ui.addTop(card, ui.text("Use the unique username and temporary password issued by your college administrator.",
                11, theme.muted, false), 12);
        if (BuildConfig.DEBUG && FacultyDemoAccounts.isEnabled()) {
            ui.addTop(card, ui.text("Evaluation build: demo sign-ins open an isolated sample workspace. No college records are changed.",
                    11, theme.accent, false), 10);
        }

        if (errorBanner != null && !errorBanner.trim().isEmpty()) {
            ui.errorBanner(page, errorBanner, 14);
        } else if (!repository.isConfigured() && !BuildConfig.DEBUG) {
            LinearLayout alert = ui.column();
            alert.setPadding(dp(14), dp(12), dp(14), dp(12));
            alert.setBackground(theme.rounded(this, theme.amberBg, Color.TRANSPARENT, FacultyTheme.RADIUS_INPUT));
            alert.addView(ui.text("Firebase client missing for com.nealaringale.nextbelladmin.",
                    12, theme.amberText, true));
            ui.addTop(page, alert, 14);
        }

        signIn.setOnClickListener(v -> {
            ui.haptic(v);
            String emailValue = email.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            String passwordValue = password.getText().toString();
            if (emailValue.isEmpty() || passwordValue.isEmpty()) {
                toast("Enter your faculty username and password.");
                return;
            }
            institutionId = college.getSelectedItemPosition() == 1 ? "DYPIT" : "NMIET";
            preferences.edit().putString(KEY_INSTITUTION, institutionId).apply();

            if (BuildConfig.DEBUG) {
                FacultyDemoAccounts.Account account =
                        FacultyDemoAccounts.authenticate(emailValue, passwordValue);
                if (account != null) {
                    startDemoSession(account);
                    return;
                }
            }

            if (!repository.isConfigured()) {
                toast("Firebase is not configured for this app.");
                return;
            }
            signIn.setEnabled(false);
            signIn.setAlpha(0.65f);
            signIn.setText("Verifying membership…");
            repository.signIn(institutionId, emailValue, passwordValue)
                    .addOnSuccessListener(result -> verifyAndOpen())
                    .addOnFailureListener(error -> {
                        signIn.setEnabled(true);
                        signIn.setAlpha(1f);
                        signIn.setText("Sign in");
                        toast(safeMessage(error));
                    });
        });

        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(responsiveContainer(root));
        FacultyMotion.animatePageEnter(page);
    }

    private void verifyAndOpen() {
        repository.verifyTeacherMembership(institutionId, (allowed, message) -> runOnUiThread(() -> {
            if (!allowed) {
                renderLogin(message);
                return;
            }
            activeTab = "Today";
            subPage = "";
            loadingWorkspace = true;
            renderWorkspace();
            refreshData();
        }));
    }


    // -------------------------------------------------------------------------
    // Isolated faculty evaluation workspace (debug APK only)
    // -------------------------------------------------------------------------

    private void startDemoSession(FacultyDemoAccounts.Account account) {
        repository.signOut();
        demoAccount = account;
        demoModeActive = true;
        demoPage = "Today";
        demoSessionId = "";
        demoSessionTitle = "";
        demoSessionDate = "";
        activeTab = "Today";
        subPage = "";
        preferences.edit()
                .putString(KEY_DEMO_USERNAME, account.username)
                .putString(KEY_INSTITUTION, "NMIET")
                .apply();
        renderDemoWorkspace();
    }

    private boolean isDemoRootPage(String page) {
        return "Today".equals(page) || "Classes".equals(page)
                || "Insights".equals(page) || "Tools".equals(page);
    }

    private String demoKey(String name) {
        String username = demoAccount == null ? "guest" : demoAccount.username;
        return "faculty_demo_" + username + "_" + name;
    }

    private List<String> demoLines(String key) {
        List<String> result = new ArrayList<>();
        String raw = preferences.getString(key, "");
        for (String line : raw.split("\\n")) {
            if (!line.trim().isEmpty()) result.add(line.trim());
        }
        return result;
    }

    private void appendDemoLine(String key, String value) {
        List<String> lines = demoLines(key);
        lines.add(value.trim());
        preferences.edit().putString(key, TextUtils.join("\n", lines)).apply();
    }

    private void renderDemoWorkspace() {
        if (demoAccount == null) {
            demoModeActive = false;
            renderLogin("");
            return;
        }

        LinearLayout shell = ui.column();
        shell.setBackgroundColor(theme.bg);
        applySystemInsets(shell);

        boolean detail = !demoSessionId.isEmpty() || !isDemoRootPage(demoPage);
        LinearLayout header = ui.row(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(FacultyTheme.GUTTER), dp(12), dp(14), dp(12));

        if (detail) {
            ImageView back = ui.iconButton(R.drawable.ic_back, theme.ink, "Back");
            back.setOnClickListener(v -> {
                ui.haptic(v);
                handleInternalBack();
            });
            header.addView(back, ui.params(dp(44), dp(44)));
        } else {
            ImageView mark = new ImageView(this);
            mark.setImageResource(theme.dark ? R.drawable.ic_faculty_logo_dark : R.drawable.ic_faculty_logo_light);
            mark.setContentDescription("NextBell Faculty");
            LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(dp(28), dp(28));
            markParams.rightMargin = dp(10);
            header.addView(mark, markParams);
        }

        LinearLayout heading = ui.column();
        heading.addView(ui.text("NEXTBELL FACULTY · EVALUATION", 9.5f, theme.accent, true));
        ui.addTop(heading, ui.pageTitle(!demoSessionId.isEmpty()
                ? "Class roster" : demoPage), 2);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView exit = ui.text("Sign out", 11.5f, theme.muted, true);
        exit.setGravity(Gravity.CENTER);
        exit.setPadding(dp(8), dp(10), dp(4), dp(10));
        exit.setClickable(true);
        exit.setFocusable(true);
        exit.setOnClickListener(v -> {
            ui.haptic(v);
            preferences.edit().remove(KEY_DEMO_USERNAME).apply();
            demoModeActive = false;
            demoAccount = null;
            demoSessionId = "";
            demoPage = "Today";
            renderLogin("");
        });
        header.addView(exit, ui.params(-2, dp(44)));

        shell.addView(header);
        shell.addView(ui.divider(), ui.params(-1, 1));

        mainScroll = new ScrollView(this);
        mainScroll.setFillViewport(true);
        mainScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        mainScroll.setVerticalScrollBarEnabled(false);

        content = ui.column();
        content.setPadding(dp(FacultyTheme.GUTTER), dp(12), dp(FacultyTheme.GUTTER), dp(28));
        mainScroll.addView(content);
        shell.addView(mainScroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout demoNotice = ui.row(Gravity.CENTER_VERTICAL);
        demoNotice.setPadding(dp(12), dp(10), dp(12), dp(10));
        demoNotice.setBackground(theme.rounded(this, theme.amberBg, Color.TRANSPARENT, FacultyTheme.RADIUS_INPUT));
        demoNotice.addView(ui.text("DEMO MODE  ·  Fictional sample data. Changes stay on this device.",
                10.5f, theme.amberText, true));
        content.addView(demoNotice);

        if (!demoSessionId.isEmpty()) {
            renderDemoRoster();
        } else {
            renderDemoPage();
        }

        if (!detail) {
            shell.addView(ui.divider(), ui.params(-1, 1));
            LinearLayout nav = ui.row(Gravity.CENTER_VERTICAL);
            nav.setBackgroundColor(theme.surface);
            nav.setPadding(dp(8), dp(6), dp(8), dp(8));
            String[] tabs = {"Today", "Classes", "Insights", "Tools"};
            int[] icons = {R.drawable.ic_nav_today, R.drawable.ic_nav_classes,
                    R.drawable.ic_nav_insights, R.drawable.ic_nav_tools};
            for (int i = 0; i < tabs.length; i++) {
                final String tab = tabs[i];
                boolean selected = tab.equals(demoPage);
                LinearLayout item = ui.column();
                item.setGravity(Gravity.CENTER);
                item.setPadding(dp(4), dp(6), dp(4), dp(6));
                item.setBackground(selected
                        ? theme.interactiveRounded(this, theme.accentBg, Color.TRANSPARENT, 14)
                        : theme.interactiveRounded(this, Color.TRANSPARENT, Color.TRANSPARENT, 14));
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(ui.tintedDrawable(icons[i], selected ? theme.accent : theme.muted));
                item.addView(icon, ui.params(dp(20), dp(20)));
                TextView label = ui.text(tab, 10.5f, selected ? theme.accent : theme.muted, selected);
                label.setGravity(Gravity.CENTER);
                ui.addTop(item, label, 3);
                item.setClickable(true);
                item.setFocusable(true);
                item.setOnClickListener(v -> {
                    ui.haptic(v);
                    demoPage = tab;
                    renderDemoWorkspace();
                });
                nav.addView(item, new LinearLayout.LayoutParams(0, dp(52), 1f));
            }
            shell.addView(nav);
        }

        setContentView(responsiveContainer(shell));
        FacultyMotion.animatePageEnter(content);
    }

    private void renderDemoPage() {
        switch (demoPage) {
            case "Classes": renderDemoClasses(); break;
            case "Insights": renderDemoInsights(); break;
            case "Tools": renderDemoTools(); break;
            case "Assignments": renderDemoAssignments(); break;
            case "Announcements": renderDemoAnnouncements(); break;
            case "Lesson Plan": renderDemoLessonPlan(); break;
            case "Resources": renderDemoResources(); break;
            case "Reports": renderDemoReports(); break;
            case "Tasks": renderDemoTasks(); break;
            default: renderDemoToday(); break;
        }
    }

    private void renderDemoToday() {
        String firstName = demoAccount.teacherName.replace("Prof. ", "").split("\\s+")[0];
        content.addView(ui.display(greetingPrefix() + ", " + firstName, theme.ink));
        ui.addTop(content, ui.text(LocalDate.now().format(shortDateFormat), 13, theme.muted, false), 4);
        ui.sectionHeader(content, "YOUR ASSIGNED SUBJECT", demoAccount.subjectCode);
        LinearLayout subject = ui.card();
        subject.addView(ui.text(demoAccount.subject, 17, theme.ink, true));
        ui.addTop(subject, ui.text(demoAccount.department + " · Division B", 11.5f, theme.muted, false), 5);
        ui.addTop(subject, ui.badge("One subject account", theme.accent, theme.accentBg), 10);
        ui.addTop(content, subject, 8);

        ui.sectionHeader(content, "TODAY'S SCHEDULE", "Sample timetable");
        addDemoSessionCard("lecture", "Lecture", LocalDate.now().toString(),
                "09:00", "10:00", "Room C-204");
        addDemoSessionCard("tutorial", "Tutorial / Practical", LocalDate.now().toString(),
                "11:00", "12:00", "Lab C-105");

        LinearLayout metrics = ui.row(Gravity.CENTER_VERTICAL);
        metrics.addView(ui.compactMetricCell("2", "TODAY", theme.accent), ui.metricCellParams(false));
        metrics.addView(ui.compactMetricCell("4.6 / 5", "AVG FEEDBACK", theme.ink), ui.metricCellParams(true));
        metrics.addView(ui.compactMetricCell("88%", "PACE FIT", theme.amberText), ui.metricCellParams(true));
        ui.addTop(content, metrics, 14);

        ui.sectionHeader(content, "RECENT LECTURE INSIGHT", "Aggregated sample");
        LinearLayout insight = ui.card();
        insight.addView(ui.text("Students find the explanations clear and well structured.", 13, theme.ink, true));
        ui.addTop(insight, ui.text("32 fictional responses · Teaching effectiveness 4.6 / 5",
                11.5f, theme.muted, false), 6);
        ui.addTop(content, insight, 8);

        TextView classes = ui.button("Open class roster", true);
        ui.addTop(content, classes, 14);
        classes.setOnClickListener(v -> {
            ui.haptic(v);
            openDemoRoster("lecture", "Lecture · " + demoAccount.subject, LocalDate.now().toString());
        });
    }

    private void renderDemoClasses() {
        ui.sectionHeader(content, "ASSIGNED CLASSES", demoAccount.subjectCode);
        addDemoSessionCard("lecture", "Lecture", LocalDate.now().toString(),
                "09:00", "10:00", "Room C-204");
        addDemoSessionCard("tutorial", "Tutorial / Practical", LocalDate.now().toString(),
                "11:00", "12:00", "Lab C-105");
        addDemoSessionCard("next-lecture", "Upcoming Lecture", LocalDate.now().plusDays(1).toString(),
                "10:00", "11:00", "Room C-204");
    }

    private void addDemoSessionCard(String id, String type, String date,
                                    String start, String end, String room) {
        LinearLayout card = ui.interactiveCard();
        LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
        top.addView(ui.metric(start + " – " + end, 12, theme.accent),
                new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(ui.badge(type.toUpperCase(Locale.ENGLISH),
                theme.accent, theme.accentBg));
        card.addView(top);
        ui.addTop(card, ui.text(demoAccount.subject, 15.5f, theme.ink, true), 7);
        ui.addTop(card, ui.text(date + " · Division B · " + room, 11.5f, theme.muted, false), 5);
        card.setOnClickListener(v -> {
            ui.haptic(v);
            openDemoRoster(id, type + " · " + demoAccount.subject, date);
        });
        ui.addTop(content, card, 10);
    }

    private void openDemoRoster(String id, String title, String date) {
        demoSessionId = id;
        demoSessionTitle = title;
        demoSessionDate = date;
        renderDemoWorkspace();
    }

    private String demoAttendanceKey(int rollNumber) {
        return demoKey("attendance_" + demoSessionId + "_" + rollNumber);
    }

    private void renderDemoRoster() {
        ui.sectionHeader(content, demoSessionTitle, demoSessionDate + " · Division B · " + demoAccount.subjectCode);
        String[] names = {
                "Aarav Kulkarni", "Ananya Patil", "Aditya Deshmukh", "Aditi Joshi",
                "Ishaan Shah", "Mira Kulkarni", "Rohan Jadhav", "Saanvi More",
                "Kabir Pawar", "Sara Shaikh", "Vihaan Naik", "Myra Bhosale"
        };
        int present = 0, late = 0, absent = 0, marked = 0;
        for (int i = 0; i < names.length; i++) {
            int roll = i + 1;
            String saved = preferences.getString(demoAttendanceKey(roll), null);
            String status = saved != null ? saved : (i < 7 ? "PRESENT" : (i == 7 ? "LATE" : (i == 8 ? "ABSENT" : "")));
            if ("PRESENT".equals(status)) present++;
            else if ("LATE".equals(status)) late++;
            else if ("ABSENT".equals(status)) absent++;
            if (!status.isEmpty()) marked++;
        }

        LinearLayout kpis = ui.row(Gravity.CENTER_VERTICAL);
        kpis.addView(ui.compactMetricCell(String.valueOf(names.length), "ENROLLED", theme.ink),
                ui.metricCellParams(false));
        kpis.addView(ui.compactMetricCell(marked + "/" + names.length, "MARKED", theme.amberText),
                ui.metricCellParams(true));
        kpis.addView(ui.compactMetricCell(TeacherAnalytics.attendancePercentage(present + late, names.length) + "%",
                "PRESENT", theme.accent), ui.metricCellParams(true));
        content.addView(kpis);
        LinearLayout summary = ui.card();
        summary.addView(ui.text("Present " + present + "  ·  Late " + late + "  ·  Absent " + absent
                + "  ·  Unmarked " + (names.length - marked), 12, theme.ink, true));
        ui.addTop(content, ui.text("Tap a status below to change it. This is saved locally for this demo account.",
                10.5f, theme.muted, false), 6);
        ui.addTop(summary, ui.text("Sample roster · no real student data", 10.5f, theme.muted, false), 6);
        ui.addTop(content, summary, 10);

        TextView markAll = ui.button("Mark everyone present", false);
        ui.addTop(content, markAll, 10);
        markAll.setOnClickListener(v -> {
            android.content.SharedPreferences.Editor editor = preferences.edit();
            for (int i = 1; i <= names.length; i++) {
                editor.putString(demoAttendanceKey(i), "PRESENT");
            }
            editor.apply();
            renderDemoWorkspace();
        });

        String[] codes = {"PRESENT", "LATE", "ABSENT", "EXCUSED"};
        String[] labels = {"Present", "Late", "Absent", "Excused"};
        for (int i = 0; i < names.length; i++) {
            final int roll = i + 1;
            String saved = preferences.getString(demoAttendanceKey(roll), null);
            String current = saved != null ? saved : (i < 7 ? "PRESENT" : (i == 7 ? "LATE" : (i == 8 ? "ABSENT" : "")));
            LinearLayout row = ui.card();
            LinearLayout person = ui.row(Gravity.CENTER_VERTICAL);
            person.addView(ui.avatar(initials(names[i]), theme.accent, theme.accentBg, 36));
            LinearLayout info = ui.column();
            info.setPadding(dp(10), 0, 0, 0);
            info.addView(ui.text(names[i], 13.5f, theme.ink, true));
            ui.addTop(info, ui.text("Roll " + roll + " · Sample student", 10.5f, theme.muted, false), 2);
            person.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));
            person.addView(ui.badge(current.isEmpty() ? "UNMARKED" : current,
                    "ABSENT".equals(current) ? theme.dangerText : theme.accent,
                    "ABSENT".equals(current) ? theme.dangerBg : theme.accentBg));
            row.addView(person);

            LinearLayout statuses = ui.row(Gravity.CENTER_VERTICAL);
            for (int s = 0; s < codes.length; s++) {
                final String selectedStatus = codes[s];
                boolean selected = selectedStatus.equals(current);
                TextView chip = ui.text(labels[s], 9.5f,
                        selected ? theme.onAccent : theme.muted, selected);
                chip.setGravity(Gravity.CENTER);
                chip.setMinimumHeight(dp(36));
                chip.setBackground(selected
                        ? theme.rounded(this, theme.accent, Color.TRANSPARENT, 8)
                        : theme.interactiveRounded(this, theme.surfaceAlt, Color.TRANSPARENT, 8));
                chip.setClickable(true);
                chip.setFocusable(true);
                chip.setOnClickListener(v -> {
                    ui.haptic(v);
                    preferences.edit().putString(demoAttendanceKey(roll), selectedStatus).apply();
                    renderDemoWorkspace();
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(38), 1f);
                if (s > 0) p.leftMargin = dp(4);
                statuses.addView(chip, p);
            }
            ui.addTop(row, statuses, 9);
            ui.addTop(content, row, 8);
        }
    }

    private void renderDemoInsights() {
        ui.sectionHeader(content, "TEACHING INSIGHTS", "Sample analytics · " + demoAccount.subjectCode);
        LinearLayout metrics = ui.row(Gravity.CENTER_VERTICAL);
        metrics.addView(ui.compactMetricCell("4.6 / 5", "EFFECTIVENESS", theme.accent),
                ui.metricCellParams(false));
        metrics.addView(ui.compactMetricCell("88%", "PACE FIT", theme.amberText),
                ui.metricCellParams(true));
        metrics.addView(ui.compactMetricCell("32", "RESPONSES", theme.ink),
                ui.metricCellParams(true));
        content.addView(metrics);
        ui.sectionHeader(content, "LECTURE FEEDBACK", "Anonymous aggregate sample");
        LinearLayout chart = ui.card();
        chart.addView(new FacultyCharts.DistributionChart(this, theme,
                Arrays.asList(1, 2, 5, 12, 12), false));
        ui.addTop(chart, ui.text("Teaching effectiveness · 1 to 5 scale", 10.5f, theme.muted, false), 6);
        ui.addTop(content, chart, 8);
        LinearLayout privacy = ui.card();
        privacy.addView(ui.text("Privacy principle", 14, theme.ink, true));
        ui.addTop(privacy, ui.text("Only aggregate response patterns are shown. Individual student answers are not included in this demo.",
                11.5f, theme.muted, false), 5);
        ui.addTop(content, privacy, 10);
    }

    private void addDemoToolCard(String title, String subtitle, String target) {
        LinearLayout card = ui.interactiveCard();
        card.addView(ui.text(title, 14.5f, theme.ink, true));
        ui.addTop(card, ui.text(subtitle, 11, theme.muted, false), 4);
        card.setOnClickListener(v -> {
            ui.haptic(v);
            demoPage = target;
            renderDemoWorkspace();
        });
        ui.addTop(content, card, 8);
    }

    private void renderDemoTools() {
        ui.sectionHeader(content, "TEACHING WORKSPACE", "Try the available faculty tools");
        addDemoToolCard("Assignments", "View examples and create a local sample", "Assignments");
        addDemoToolCard("Announcements", "Draft a class notice locally", "Announcements");
        addDemoToolCard("Lesson Plan", "Edit an example lesson outline", "Lesson Plan");
        addDemoToolCard("Resources", "Browse sample learning resources", "Resources");
        addDemoToolCard("Reports", "Review demo reporting data", "Reports");
        addDemoToolCard("Tasks", "Create private reminders on this device", "Tasks");

        ui.sectionHeader(content, "APPEARANCE", "");
        LinearLayout themes = ui.row(Gravity.CENTER_VERTICAL);
        String[] modes = {"system", "light", "dark"};
        String[] labels = {"System", "Light", "Dark"};
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i];
            boolean active = mode.equals(themeMode);
            TextView chip = ui.text(labels[i], 11.5f, active ? theme.onAccent : theme.muted, active);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(dp(40));
            chip.setBackground(active
                    ? theme.rounded(this, theme.accent, Color.TRANSPARENT, 8)
                    : theme.interactiveRounded(this, theme.surfaceAlt, Color.TRANSPARENT, 8));
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                themeMode = mode;
                preferences.edit().putString(KEY_THEME_MODE, mode).apply();
                applyTheme();
                renderDemoWorkspace();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(42), 1f);
            if (i > 0) p.leftMargin = dp(6);
            themes.addView(chip, p);
        }
        ui.addTop(content, themes, 8);

        LinearLayout account = ui.card();
        account.addView(ui.text(demoAccount.teacherName, 15, theme.ink, true));
        ui.addTop(account, ui.text(demoAccount.username + " · " + demoAccount.subjectCode,
                11.5f, theme.accent, true), 4);
        ui.addTop(account, ui.text("Subject access: " + demoAccount.subject,
                11.5f, theme.muted, false), 4);
        ui.addTop(account, ui.text("This is a temporary evaluation identity, not a college account.",
                10.5f, theme.muted, false), 5);
        ui.addTop(content, account, 14);
    }

    private void showDemoEntry(String title, String fieldLabel, String preferenceKey) {
        EditText value = ui.input("Enter " + fieldLabel.toLowerCase(Locale.ENGLISH), InputType.TYPE_CLASS_TEXT);
        ui.showBottomSheet(title, "Demo only · saved locally on this device", form -> {
            form.addView(ui.microLabel(fieldLabel.toUpperCase(Locale.ENGLISH)));
            ui.addTop(form, value, 6);
        }, "Save", sheet -> {
            String text = value.getText().toString().trim();
            if (text.isEmpty()) {
                toast("Enter a value.");
                return;
            }
            sheet.dismiss();
            appendDemoLine(preferenceKey, text);
            renderDemoWorkspace();
            toast("Saved in this demo account only.");
        });
    }

    private void renderDemoAssignments() {
        ui.sectionHeader(content, "ASSIGNMENTS", "Sample content · " + demoAccount.subjectCode);
        for (String item : Arrays.asList("Unit 1 Practice Set", "Numerical Methods Quiz", "Tutorial Sheet 02")) {
            LinearLayout card = ui.card();
            card.addView(ui.text(item, 14, theme.ink, true));
            ui.addTop(card, ui.text("Published sample · 25 marks · Due next week", 11, theme.muted, false), 4);
            ui.addTop(content, card, 8);
        }
        for (String item : demoLines(demoKey("assignments"))) {
            LinearLayout card = ui.card();
            card.addView(ui.text(item, 14, theme.ink, true));
            ui.addTop(card, ui.badge("LOCAL DEMO DRAFT", theme.accent, theme.accentBg), 6);
            ui.addTop(content, card, 8);
        }
        TextView add = ui.button("Create sample assignment", true);
        ui.addTop(content, add, 12);
        add.setOnClickListener(v -> showDemoEntry("New assignment", "Title", demoKey("assignments")));
    }

    private void renderDemoAnnouncements() {
        ui.sectionHeader(content, "ANNOUNCEMENTS", "Drafts are local to this device");
        LinearLayout sample = ui.card();
        sample.addView(ui.text("Unit test preparation", 14, theme.ink, true));
        ui.addTop(sample, ui.text("Please revise the first two units before the next class. Bring your questions for discussion.",
                11.5f, theme.muted, false), 5);
        ui.addTop(sample, ui.badge("SAMPLE NOTICE", theme.accent, theme.accentBg), 8);
        ui.addTop(content, sample, 8);
        for (String item : demoLines(demoKey("announcements"))) {
            LinearLayout card = ui.card();
            card.addView(ui.text(item, 13, theme.ink, true));
            ui.addTop(card, ui.badge("LOCAL DRAFT", theme.accent, theme.accentBg), 6);
            ui.addTop(content, card, 8);
        }
        TextView add = ui.button("Draft announcement", true);
        ui.addTop(content, add, 12);
        add.setOnClickListener(v -> showDemoEntry("New announcement", "Headline", demoKey("announcements")));
    }

    private void renderDemoLessonPlan() {
        ui.sectionHeader(content, "LESSON PLAN", demoAccount.subjectCode);
        EditText objectives = ui.multiInput("Learning objectives", 2);
        EditText topics = ui.multiInput("Topics covered", 3);
        EditText homework = ui.multiInput("Homework & follow-up", 2);
        objectives.setText(preferences.getString(demoKey("lesson_objectives"), "Understand the key concepts and solve guided examples."));
        topics.setText(preferences.getString(demoKey("lesson_topics"), "Introduction, core definitions, worked examples."));
        homework.setText(preferences.getString(demoKey("lesson_homework"), "Complete the practice set before the next lecture."));
        content.addView(ui.microLabel("OBJECTIVES"));
        ui.addTop(content, objectives, 5);
        ui.addTop(content, ui.microLabel("TOPICS COVERED"), 12);
        ui.addTop(content, topics, 5);
        ui.addTop(content, ui.microLabel("HOMEWORK"), 12);
        ui.addTop(content, homework, 5);
        TextView save = ui.button("Save lesson plan", true);
        ui.addTop(content, save, 14);
        save.setOnClickListener(v -> {
            preferences.edit()
                    .putString(demoKey("lesson_objectives"), objectives.getText().toString())
                    .putString(demoKey("lesson_topics"), topics.getText().toString())
                    .putString(demoKey("lesson_homework"), homework.getText().toString())
                    .apply();
            toast("Lesson plan saved locally for this demo account.");
        });
    }

    private void renderDemoResources() {
        ui.sectionHeader(content, "RESOURCES", "Sample learning materials");
        String[][] resources = {
                {"Lecture notes", "PDF notes for the current unit"},
                {"Practice questions", "A sample question bank for revision"},
                {"Reference links", "Suggested reading and learning resources"}
        };
        for (String[] resource : resources) {
            LinearLayout card = ui.card();
            card.addView(ui.text(resource[0], 14, theme.ink, true));
            ui.addTop(card, ui.text(resource[1], 11.5f, theme.muted, false), 4);
            ui.addTop(card, ui.badge("SAMPLE RESOURCE", theme.accent, theme.accentBg), 7);
            ui.addTop(content, card, 8);
        }
    }

    private void renderDemoReports() {
        ui.sectionHeader(content, "REPORTS", "Fictional evaluation data");
        LinearLayout metrics = ui.row(Gravity.CENTER_VERTICAL);
        metrics.addView(ui.compactMetricCell("3", "SESSIONS", theme.ink), ui.metricCellParams(false));
        metrics.addView(ui.compactMetricCell("4.6", "AVG SCORE", theme.accent), ui.metricCellParams(true));
        metrics.addView(ui.compactMetricCell("32", "RESPONSES", theme.amberText), ui.metricCellParams(true));
        content.addView(metrics);
        LinearLayout info = ui.card();
        info.addView(ui.text("Sample CSV report", 14, theme.ink, true));
        ui.addTop(info, ui.text("The live reporting flow will use verified faculty membership and Firestore data after institutional provisioning.",
                11.5f, theme.muted, false), 5);
        ui.addTop(content, info, 10);
    }

    private void renderDemoTasks() {
        ui.sectionHeader(content, "PRIVATE TASKS", "Stored per demo username on this device");
        List<String> tasks = demoLines(demoKey("tasks"));
        for (int i = 0; i < tasks.size(); i++) {
            final String item = tasks.get(i);
            LinearLayout row = ui.card();
            LinearLayout taskRow = ui.row(Gravity.CENTER_VERTICAL);
            taskRow.addView(ui.text(item, 13, theme.ink, false),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            ImageView done = ui.iconButton(R.drawable.ic_check, theme.accent, "Complete task");
            done.setOnClickListener(v -> {
                List<String> updated = demoLines(demoKey("tasks"));
                updated.remove(item);
                preferences.edit().putString(demoKey("tasks"), TextUtils.join("\n", updated)).apply();
                renderDemoWorkspace();
            });
            taskRow.addView(done, ui.params(dp(44), dp(44)));
            row.addView(taskRow);
            ui.addTop(content, row, 8);
        }
        TextView add = ui.button("Add reminder", true);
        ui.addTop(content, add, 12);
        add.setOnClickListener(v -> showDemoEntry("New reminder", "Task", demoKey("tasks")));
    }

    // -------------------------------------------------------------------------
    // Shell, Header & Bottom Navigation
    // -------------------------------------------------------------------------

    private void renderWorkspace() {
        if (demoModeActive) {
            renderDemoWorkspace();
            return;
        }
        LinearLayout shell = ui.column();
        shell.setBackgroundColor(theme.bg);
        applySystemInsets(shell);

        LinearLayout header = ui.row(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(FacultyTheme.GUTTER), dp(12), dp(14), dp(12));
        header.setBackgroundColor(theme.bg);

        if (!subPage.isEmpty()) {
            ImageView back = ui.iconButton(R.drawable.ic_back, theme.ink, "Back");
            back.setOnClickListener(v -> {
                ui.haptic(v);
                handleInternalBack();
            });
            header.addView(back, ui.params(dp(44), dp(44)));
        } else {
            ImageView mark = new ImageView(this);
            mark.setImageResource(theme.dark ? R.drawable.ic_faculty_logo_dark : R.drawable.ic_faculty_logo_light);
            mark.setContentDescription("NextBell Faculty");
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(28), dp(28));
            mlp.rightMargin = dp(10);
            header.addView(mark, mlp);
        }

        LinearLayout heading = ui.column();
        if (!subPage.isEmpty()) heading.setPadding(dp(8), 0, dp(8), 0);

        TextView subtitleView = ui.text(headerSubtitle(), 10, theme.accent, true);
        subtitleView.setLetterSpacing(0.10f);
        heading.addView(subtitleView);

        TextView titleView = ui.pageTitle(headerTitle());
        ui.addTop(heading, titleView, 2);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));

        View trailingAction = buildHeaderTrailingAction();
        if (trailingAction != null) {
            header.addView(trailingAction, ui.params(dp(44), dp(44)));
        }
        shell.addView(header);
        shell.addView(ui.divider(), ui.params(-1, 1));

        FrameLayout host = new FrameLayout(this);
        mainScroll = new ScrollView(this);
        mainScroll.setFillViewport(true);
        mainScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        mainScroll.setVerticalScrollBarEnabled(false);

        content = ui.column();
        content.setPadding(dp(FacultyTheme.GUTTER), dp(16), dp(FacultyTheme.GUTTER), dp(32));
        mainScroll.addView(content);
        host.addView(mainScroll);
        shell.addView(host, new LinearLayout.LayoutParams(-1, 0, 1f));

        if (subPage.isEmpty()) {
            shell.addView(ui.divider(), ui.params(-1, 1));

            LinearLayout bottomNav = ui.row(Gravity.CENTER_VERTICAL);
            bottomNav.setBackgroundColor(theme.surface);
            bottomNav.setPadding(dp(10), dp(6), dp(10), dp(8));

            String[] tabs = {"Today", "Classes", "Insights", "Tools"};
            int[] icons = {
                    R.drawable.ic_nav_today,
                    R.drawable.ic_nav_classes,
                    R.drawable.ic_nav_insights,
                    R.drawable.ic_nav_tools
            };
            for (int i = 0; i < tabs.length; i++) {
                final String tab = tabs[i];
                final boolean selected = tab.equals(activeTab);

                LinearLayout item = ui.column();
                item.setGravity(Gravity.CENTER);
                item.setPadding(dp(4), dp(6), dp(4), dp(6));
                item.setMinimumHeight(dp(50));
                item.setBackground(selected
                        ? theme.interactiveRounded(this, theme.accentBg, Color.TRANSPARENT, 14)
                        : theme.interactiveRounded(this, Color.TRANSPARENT, Color.TRANSPARENT, 14));

                ImageView icon = new ImageView(this);
                icon.setImageDrawable(ui.tintedDrawable(icons[i], selected ? theme.accent : theme.muted));
                item.addView(icon, ui.params(dp(20), dp(20)));

                TextView label = ui.text(tab, 10.5f, selected ? theme.accent : theme.muted, selected);
                label.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.topMargin = dp(3);
                item.addView(label, lp);

                item.setClickable(true);
                item.setFocusable(true);
                item.setContentDescription(tab);
                item.setOnClickListener(v -> {
                    ui.haptic(v);
                    if (!tab.equals(activeTab)) {
                        activeTab = tab;
                        subPage = "";
                        renderWorkspace();
                    }
                });
                bottomNav.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            shell.addView(bottomNav);
        }

        setContentView(responsiveContainer(shell));
        renderCurrentPage();
    }

    private String headerSubtitle() {
        String dept = repository.departmentId();
        if (!subPage.isEmpty() && "session".equals(subPage) && selectedSession != null) {
            return sessionMeta(selectedSession).toUpperCase(Locale.ENGLISH);
        }
        return institutionId + (dept.isEmpty() ? "" : " · " + dept);
    }

    private String headerTitle() {
        if (subPage.isEmpty()) return activeTab;
        switch (subPage) {
            case "session":
                return selectedSession == null ? "Class" : firstNonBlank(selectedSession.getString("subject"), "Class");
            case "student-detail":
                return selectedStudent == null ? "Student" : firstNonBlank(selectedStudent.getString("studentName"), selectedStudent.getString("name"), "Student");
            case "assignments": return "Assignments";
            case "assignment-detail":
                return selectedAssignment == null ? "Submissions" : firstNonBlank(selectedAssignment.getString("title"), "Submissions");
            case "announcements": return "Announcements";
            case "lesson-plan": return "Lesson Plan";
            case "resources": return "Resources";
            case "reports": return "Reports";
            case "tasks": return "Tasks";
            default: return activeTab;
        }
    }

    private View buildHeaderTrailingAction() {
        if ("assignments".equals(subPage)) {
            ImageView add = ui.iconButton(R.drawable.ic_plus, theme.accent, "New assignment");
            add.setOnClickListener(v -> { ui.haptic(v); showCreateAssignmentSheet(); });
            return add;
        }
        if ("announcements".equals(subPage)) {
            ImageView add = ui.iconButton(R.drawable.ic_plus, theme.accent, "Publish announcement");
            add.setOnClickListener(v -> { ui.haptic(v); showAnnouncementSheet(); });
            return add;
        }
        if ("resources".equals(subPage)) {
            ImageView add = ui.iconButton(R.drawable.ic_plus, theme.accent, "Add resource");
            add.setOnClickListener(v -> { ui.haptic(v); showResourceSheet(); });
            return add;
        }
        if ("tasks".equals(subPage)) {
            ImageView add = ui.iconButton(R.drawable.ic_plus, theme.accent, "Add task");
            add.setOnClickListener(v -> { ui.haptic(v); showAddTaskSheet(); });
            return add;
        }
        if (subPage.isEmpty()) {
            ImageView refresh = ui.iconButton(R.drawable.ic_refresh, theme.accent, "Refresh");
            refresh.setOnClickListener(v -> { ui.haptic(v); refreshData(); });
            return refresh;
        }
        return null;
    }

    private void refreshData() {
        if (!repository.hasSignedInUser()) {
            renderLogin("Session expired. Sign in again.");
            return;
        }
        loadingWorkspace = true;
        renderCurrentPage();
        repository.loadTeachingSessions()
                .addOnSuccessListener(snapshot -> {
                    sessions.clear();
                    for (DocumentSnapshot d : snapshot.getDocuments()) sessions.add(new FacultyRecord(d));
                    sessions.sort(Comparator
                            .comparing((FacultyRecord d) -> safe(d.getString("sessionDate")))
                            .thenComparing(d -> safe(d.getString("startsAt"))));
                    repository.loadFeedbackSummaries()
                            .addOnSuccessListener(summaries -> {
                                feedbackSummaries.clear();
                                for (DocumentSnapshot d : summaries.getDocuments()) feedbackSummaries.add(new FacultyRecord(d));
                                repository.loadAssignments()
                                        .addOnSuccessListener(items -> {
                                            loadingWorkspace = false;
                                            assignments.clear();
                                            for (DocumentSnapshot d : items.getDocuments()) assignments.add(new FacultyRecord(d));
                                            renderCurrentPage();
                                        })
                                        .addOnFailureListener(error -> {
                                            loadingWorkspace = false;
                                            assignments.clear();
                                            renderCurrentPage();
                                            toast(safeMessage(error));
                                        });
                            })
                            .addOnFailureListener(error -> {
                                loadingWorkspace = false;
                                feedbackSummaries.clear();
                                renderCurrentPage();
                                toast(safeMessage(error));
                            });
                })
                .addOnFailureListener(error -> {
                    loadingWorkspace = false;
                    renderCurrentPage();
                    toast(safeMessage(error));
                });
    }

    private void renderCurrentPage() {
        if (content == null) return;
        content.removeAllViews();
        if (loadingWorkspace && subPage.isEmpty()) {
            ui.skeletonList(content, 4);
            return;
        }
        if ("session".equals(subPage) && selectedSession != null) { renderSessionDetail(); }
        else if ("student-detail".equals(subPage) && selectedStudent != null) { renderStudentProfile(); }
        else if ("assignments".equals(subPage)) { renderAssignments(); }
        else if ("assignment-detail".equals(subPage) && selectedAssignment != null) { renderAssignmentDetail(); }
        else if ("announcements".equals(subPage)) { renderAnnouncements(); }
        else if ("lesson-plan".equals(subPage) && selectedSession != null) { renderLessonPlan(); }
        else if ("resources".equals(subPage)) { renderResources(); }
        else if ("reports".equals(subPage)) { renderReports(); }
        else if ("tasks".equals(subPage)) { renderTasks(); }
        else {
            switch (activeTab) {
                case "Classes": renderClasses(); break;
                case "Insights": renderInsights(); break;
                case "Tools": renderTools(); break;
                default: renderToday(); break;
            }
        }
        FacultyMotion.animatePageEnter(content);
    }

    // -------------------------------------------------------------------------
    // Today Tab — Editorial Dashboard
    // -------------------------------------------------------------------------

    private void renderToday() {
        String full = repository.teacherName();
        String firstName = full.split("\\s+")[0];

        TextView greeting = ui.display(greetingPrefix() + ", " + firstName, theme.ink);
        content.addView(greeting);
        ui.addTop(content, ui.text(LocalDate.now().format(shortDateFormat), 13, theme.muted, false), 4);

        List<FacultyRecord> today = sessionsForDate(LocalDate.now().toString());
        double avgRating = averageFeedback();
        double avgPaceFit = averagePaceFit();

        // Featured Next Class Hero Card
        if (!today.isEmpty()) {
            FacultyRecord next = today.get(0);
            LinearLayout hero = ui.heroCard();
            int heroInk = theme.dark ? theme.ink : 0xFFFFFFFF;
            int heroMuted = theme.dark ? theme.muted : 0xFFD4E4DC;
            int heroAccent = theme.dark ? theme.accent : 0xFFA7DFC6;

            LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
            TextView tag = ui.text("NEXT CLASS", 10, heroAccent, true);
            tag.setLetterSpacing(0.10f);
            top.addView(tag, new LinearLayout.LayoutParams(0, -2, 1f));
            String start = formatTime(safe(next.getString("startsAt")));
            String end = formatTime(safe(next.getString("endsAt")));
            top.addView(ui.metric(start + (end.isEmpty() ? "" : " – " + end), 12, heroInk));
            hero.addView(top);

            ui.addTop(hero, ui.text(firstNonBlank(next.getString("subject"), "Class"), 19, heroInk, true), 8);

            LinearLayout metaRow = ui.row(Gravity.CENTER_VERTICAL);
            metaRow.addView(ui.text(sessionMeta(next), 12, heroMuted, false),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            TextView actionCue = ui.text("Open roster →", 12, heroAccent, true);
            metaRow.addView(actionCue);
            ui.addTop(hero, metaRow, 10);

            hero.setOnClickListener(v -> {
                ui.haptic(v);
                selectedSession = next;
                subPage = "session";
                renderWorkspace();
            });
            ui.addTop(content, hero, 18);
        }

        // Compact 3-Metric Strip
        LinearLayout kpis = ui.row(Gravity.CENTER_VERTICAL);
        kpis.addView(ui.compactMetricCell(String.valueOf(today.size()), "TODAY", theme.accent),
                ui.metricCellParams(false));
        kpis.addView(ui.compactMetricCell(Double.isNaN(avgRating) ? "—" : String.format(Locale.ENGLISH, "%.1f", avgRating),
                "AVG RATING", theme.ink), ui.metricCellParams(true));
        kpis.addView(ui.compactMetricCell(Double.isNaN(avgPaceFit) ? "—" : Math.round(avgPaceFit) + "%",
                "PACE FIT", theme.amberText), ui.metricCellParams(true));
        ui.addTop(content, kpis, 14);

        // Today's Schedule
        ui.sectionHeader(content, "TODAY'S SCHEDULE", today.size() + (today.size() == 1 ? " class" : " classes"));
        if (today.isEmpty()) {
            ui.emptyState(content, "No classes scheduled today",
                    "Assigned lectures and practicals for today appear here.");
        } else {
            for (FacultyRecord session : today) addSessionCard(content, session);
        }

        // Recent Anonymous Feedback
        if (!feedbackSummaries.isEmpty()) {
            ui.sectionHeader(content, "RECENT FEEDBACK", "Anonymous · Aggregate");
            int shown = 0;
            for (FacultyRecord summary : latestSummaries(2)) {
                addCompactInsightCard(content, summary, true);
                if (++shown >= 2) break;
            }
        }

        // Quick Shortcuts
        ui.sectionHeader(content, "QUICK ACTIONS", "");
        LinearLayout quickRow = ui.row(Gravity.CENTER_VERTICAL);
        TextView qAssign = ui.button("New Assignment", false);
        TextView qNotice = ui.button("Announcement", false);
        quickRow.addView(qAssign, new LinearLayout.LayoutParams(0, dp(46), 1f));
        LinearLayout.LayoutParams q2 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        q2.leftMargin = dp(8);
        quickRow.addView(qNotice, q2);
        qAssign.setOnClickListener(v -> { ui.haptic(v); showCreateAssignmentSheet(); });
        qNotice.setOnClickListener(v -> { ui.haptic(v); showAnnouncementSheet(); });
        ui.addTop(content, quickRow, 10);

        FacultyMotion.animateStagger(content);
    }

    // -------------------------------------------------------------------------
    // Classes Tab
    // -------------------------------------------------------------------------

    private void renderClasses() {
        if (sessions.isEmpty()) {
            ui.emptyState(content, "No assigned classes",
                    "Sessions published to your institutional account appear here.");
            return;
        }

        content.addView(ui.searchBar("Search subject, code, room or date…", classQuery, q -> {
            classQuery = q;
            renderClassesList();
        }));

        List<String> divisions = new ArrayList<>();
        divisions.add("ALL");
        Set<String> seen = new HashSet<>();
        for (FacultyRecord s : sessions) {
            String div = safe(s.getString("divisionId"));
            if (!div.isEmpty() && seen.add(div)) divisions.add(div);
        }
        if (divisions.size() > 2) {
            ui.addFilterChips(content, divisions, classFilter, chosen -> {
                classFilter = chosen;
                renderClassesList();
            });
        }

        LinearLayout listHost = ui.column();
        listHost.setTag("classes_list_host");
        content.addView(listHost);
        renderClassesList();
    }

    private void renderClassesList() {
        LinearLayout listHost = content.findViewWithTag("classes_list_host");
        if (listHost == null) return;
        listHost.removeAllViews();

        String needle = classQuery.trim().toLowerCase(Locale.ENGLISH);
        List<FacultyRecord> filtered = new ArrayList<>();
        for (FacultyRecord s : sessions) {
            boolean divMatch = "ALL".equals(classFilter) || classFilter.equals(safe(s.getString("divisionId")));
            boolean queryMatch = needle.isEmpty()
                    || safe(s.getString("subject")).toLowerCase(Locale.ENGLISH).contains(needle)
                    || safe(s.getString("subjectCode")).toLowerCase(Locale.ENGLISH).contains(needle)
                    || safe(s.getString("room")).toLowerCase(Locale.ENGLISH).contains(needle)
                    || safe(s.getString("sessionDate")).toLowerCase(Locale.ENGLISH).contains(needle);
            if (divMatch && queryMatch) filtered.add(s);
        }

        ui.sectionHeader(listHost, "ASSIGNED SESSIONS", filtered.size() + " of " + sessions.size());
        if (filtered.isEmpty()) {
            ui.emptyState(listHost, "No matching classes", "Try clearing your search or division filter.");
            return;
        }
        for (FacultyRecord session : filtered) addSessionCard(listHost, session);
    }

    // -------------------------------------------------------------------------
    // Session Workspace (Roster + One-Tap 4-State Attendance)
    // -------------------------------------------------------------------------

    private void renderSessionDetail() {
        final FacultyRecord session = selectedSession;
        rosterLoaded = false;
        currentRoster.clear();
        currentSelfReports.clear();
        currentOfficialStatus.clear();

        LinearLayout actions = ui.row(Gravity.CENTER_VERTICAL);
        TextView planBtn = ui.button("Lesson Plan", false);
        TextView assignBtn = ui.button("New Assignment", true);
        actions.addView(planBtn, new LinearLayout.LayoutParams(0, dp(FacultyTheme.BTN_HEIGHT), 1f));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(FacultyTheme.BTN_HEIGHT), 1f);
        p2.leftMargin = dp(8);
        actions.addView(assignBtn, p2);
        content.addView(actions);

        planBtn.setOnClickListener(v -> {
            ui.haptic(v);
            subPage = "lesson-plan";
            renderWorkspace();
        });
        assignBtn.setOnClickListener(v -> {
            ui.haptic(v);
            subPage = "assignments";
            renderWorkspace();
            showCreateAssignmentSheet();
        });

        LinearLayout rosterHost = ui.column();
        ui.addTop(content, rosterHost, 14);

        ui.skeletonList(rosterHost, 4);

        repository.loadRoster(session.getId()).addOnSuccessListener(roster ->
                repository.loadStudentAttendance(session.getId()).addOnSuccessListener(studentRows ->
                        repository.loadOfficialAttendance(session.getId()).addOnSuccessListener(officialRows -> {
                            if (!session.getId().equals(selectedSession == null ? "" : selectedSession.getId())) return;
                            currentRoster.clear();
                            for (DocumentSnapshot d : roster.getDocuments()) currentRoster.add(new FacultyRecord(d));
                            currentRoster.sort(Comparator.comparingInt(d -> {
                                Long num = d.getLong("rollNumber");
                                return num == null ? Integer.MAX_VALUE : num.intValue();
                            }));
                            currentSelfReports.clear();
                            for (DocumentSnapshot row : studentRows.getDocuments()) {
                                currentSelfReports.put(safe(row.getString("studentUid")), new FacultyRecord(row));
                            }
                            currentOfficialStatus.clear();
                            for (DocumentSnapshot row : officialRows.getDocuments()) {
                                currentOfficialStatus.put(safe(row.getString("studentUid")), safe(row.getString("status")));
                            }
                            rosterLoaded = true;
                            renderRosterContent(rosterHost);
                        }).addOnFailureListener(error -> {
                            rosterHost.removeAllViews();
                            ui.emptyState(rosterHost, "Attendance unavailable", safeMessage(error));
                        })).addOnFailureListener(error -> {
                            rosterHost.removeAllViews();
                            ui.emptyState(rosterHost, "Student reports unavailable", safeMessage(error));
                        })).addOnFailureListener(error -> {
                            rosterHost.removeAllViews();
                            ui.emptyState(rosterHost, "Roster unavailable", safeMessage(error));
                        });
    }

    private void renderRosterContent(LinearLayout rosterHost) {
        rosterHost.removeAllViews();
        if (!rosterLoaded || currentRoster.isEmpty()) {
            ui.emptyState(rosterHost, "No roster provisioned", "Students appear once synced to this session.");
            return;
        }

        int present = 0, late = 0, absent = 0, excused = 0, marked = 0;
        for (FacultyRecord student : currentRoster) {
            String status = currentOfficialStatus.get(student.getId());
            if ("PRESENT".equals(status)) present++;
            else if ("LATE".equals(status)) late++;
            else if ("ABSENT".equals(status)) absent++;
            else if ("EXCUSED".equals(status)) excused++;
            if (status != null && !status.isEmpty()) marked++;
        }

        LinearLayout kpis = ui.row(Gravity.CENTER_VERTICAL);
        kpis.addView(ui.compactMetricCell(String.valueOf(currentRoster.size()), "ENROLLED", theme.ink),
                ui.metricCellParams(false));
        kpis.addView(ui.compactMetricCell(marked + "/" + currentRoster.size(), "MARKED", theme.amberText),
                ui.metricCellParams(true));
        kpis.addView(ui.compactMetricCell(TeacherAnalytics.attendancePercentage(present + late, currentRoster.size()) + "%",
                "PRESENT", theme.accent), ui.metricCellParams(true));
        rosterHost.addView(kpis);

        if (marked > 0) {
            ui.addTop(rosterHost, new FacultyCharts.SegmentedBarView(this, theme, present, late, absent, excused), 10);
        }

        LinearLayout bar = ui.row(Gravity.CENTER_VERTICAL);
        TextView markAll = ui.pillButton("Mark unmarked present", true);
        bar.addView(markAll, ui.params(-2, dp(40)));
        markAll.setOnClickListener(v -> {
            ui.haptic(v);
            markAllPresent(rosterHost);
        });
        ui.addTop(rosterHost, bar, 12);

        ui.addTop(rosterHost, ui.searchBar("Search student or roll number…", rosterQuery, q -> {
            rosterQuery = q;
            renderRosterRows(rosterHost);
        }), 10);

        List<String> filters = Arrays.asList("ALL", "UNMARKED", "PRESENT", "ABSENT");
        ui.addFilterChips(rosterHost, filters, rosterFilter, chosen -> {
            rosterFilter = chosen;
            renderRosterRows(rosterHost);
        });

        LinearLayout rowsHost = ui.column();
        rowsHost.setTag("roster_rows_host");
        rosterHost.addView(rowsHost);
        renderRosterRows(rosterHost);
    }

    private void renderRosterRows(LinearLayout rosterHost) {
        LinearLayout rowsHost = rosterHost.findViewWithTag("roster_rows_host");
        if (rowsHost == null) return;
        rowsHost.removeAllViews();

        String needle = rosterQuery.trim().toLowerCase(Locale.ENGLISH);
        int shown = 0;
        for (FacultyRecord student : currentRoster) {
            String uid = student.getId();
            String official = currentOfficialStatus.getOrDefault(uid, "");
            if ("UNMARKED".equals(rosterFilter) && !official.isEmpty()) continue;
            if ("PRESENT".equals(rosterFilter) && !"PRESENT".equals(official) && !"LATE".equals(official)) continue;
            if ("ABSENT".equals(rosterFilter) && !"ABSENT".equals(official)) continue;

            String name = firstNonBlank(student.getString("studentName"), student.getString("name"), "Student");
            Long rollLong = student.getLong("rollNumber");
            int roll = rollLong == null ? 0 : rollLong.intValue();
            if (!needle.isEmpty()
                    && !name.toLowerCase(Locale.ENGLISH).contains(needle)
                    && !String.valueOf(roll).contains(needle)) {
                continue;
            }
            shown++;

            FacultyRecord selfDoc = currentSelfReports.get(uid);
            String selfStatus = selfDoc == null ? "" : safe(selfDoc.getString("status"));

            LinearLayout rowCard = ui.card();
            rowCard.setPadding(dp(14), dp(12), dp(10), dp(12));

            LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
            TextView avatar = ui.avatar(initials(name), theme.accent, theme.accentBg, 38);
            top.addView(avatar);

            LinearLayout nameCol = ui.column();
            nameCol.setPadding(dp(12), 0, dp(8), 0);
            TextView titleView = ui.text((roll > 0 ? roll + " · " : "") + name, 14, theme.ink, true);
            nameCol.addView(titleView);
            if (!selfStatus.isEmpty()) {
                ui.addTop(nameCol, ui.text("Student self-report: " + selfStatus, 10.5f, theme.muted, false), 3);
            } else {
                ui.addTop(nameCol, ui.text("No student self-report", 10.5f, theme.muted, false), 3);
            }
            nameCol.setClickable(true);
            nameCol.setFocusable(true);
            nameCol.setOnClickListener(v -> {
                ui.haptic(v);
                selectedStudent = student;
                subPage = "student-detail";
                renderWorkspace();
            });
            top.addView(nameCol, new LinearLayout.LayoutParams(0, -2, 1f));

            ImageView noteBtn = ui.iconButton(R.drawable.ic_note, theme.muted, "Private note for " + name);
            noteBtn.setOnClickListener(v -> {
                ui.haptic(v);
                showPrivateNoteSheet(student, name);
            });
            top.addView(noteBtn, ui.params(dp(44), dp(44)));
            rowCard.addView(top);

            LinearLayout seg = ui.row(Gravity.CENTER_VERTICAL);
            seg.setPadding(dp(3), dp(3), dp(3), dp(3));
            seg.setBackground(theme.rounded(this, theme.surfaceAlt, Color.TRANSPARENT, 10));

            String[] codes = {"PRESENT", "LATE", "ABSENT", "EXCUSED"};
            String[] shortLabels = {"Present", "Late", "Absent", "Excused"};
            for (int i = 0; i < codes.length; i++) {
                final String targetStatus = codes[i];
                final boolean active = targetStatus.equals(official);
                int activeFill = "ABSENT".equals(targetStatus) ? theme.danger
                        : ("LATE".equals(targetStatus) ? theme.amber
                        : ("EXCUSED".equals(targetStatus) ? theme.muted : theme.accent));
                int activeText = "LATE".equals(targetStatus) ? 0xFF18211D : Color.WHITE;

                TextView segItem = ui.text(shortLabels[i], 11, active ? activeText : theme.muted, active);
                segItem.setGravity(Gravity.CENTER);
                segItem.setMinimumHeight(dp(40));
                segItem.setBackground(active
                        ? theme.rounded(this, activeFill, Color.TRANSPARENT, 8)
                        : theme.interactiveRounded(this, Color.TRANSPARENT, Color.TRANSPARENT, 8));
                segItem.setClickable(true);
                segItem.setFocusable(true);
                segItem.setOnClickListener(v -> {
                    ui.haptic(v);
                    FacultyMotion.pulseConfirm(v);
                    saveAttendanceOptimistic(student, name, roll, targetStatus, rosterHost);
                });
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(40), 1f);
                if (i > 0) sp.leftMargin = dp(3);
                seg.addView(segItem, sp);
            }
            ui.addTop(rowCard, seg, 10);
            ui.addTop(rowsHost, rowCard, 10);
        }

        if (shown == 0) {
            ui.emptyState(rowsHost, "No matching students", "Adjust your search or attendance filter.");
        }
    }

    private void saveAttendanceOptimistic(FacultyRecord student, String name, int roll,
                                          String newStatus, LinearLayout rosterHost) {
        final String uid = student.getId();
        final String previous = currentOfficialStatus.get(uid);
        currentOfficialStatus.put(uid, newStatus);
        renderRosterContent(rosterHost);

        repository.markOfficialAttendance(
                selectedSession.getId(), uid, name, roll,
                safe(student.getString("divisionId")), safe(student.getString("batchId")),
                safe(selectedSession.getString("subjectCode")), newStatus, "")
                .addOnFailureListener(error -> {
                    if (previous == null) currentOfficialStatus.remove(uid);
                    else currentOfficialStatus.put(uid, previous);
                    renderRosterContent(rosterHost);
                    toast(safeMessage(error));
                });
    }

    private void markAllPresent(LinearLayout rosterHost) {
        if (currentRoster.isEmpty()) return;
        List<FacultyRecord> pending = new ArrayList<>();
        for (FacultyRecord student : currentRoster) {
            String status = currentOfficialStatus.get(student.getId());
            if (status == null || status.isEmpty()) pending.add(student);
        }
        if (pending.isEmpty()) {
            toast("All students already marked.");
            return;
        }

        final String sessionId = selectedSession == null ? "" : selectedSession.getId();
        for (FacultyRecord student : pending) {
            String uid = student.getId();
            currentOfficialStatus.put(uid, "PRESENT");
        }
        renderRosterContent(rosterHost);

        final int total = pending.size();
        final int[] remaining = {total};
        final int[] saved = {0};
        final int[] failed = {0};
        toast("Saving attendance for " + total + " students…");
        for (FacultyRecord student : pending) {
            String uid = student.getId();
            String name = firstNonBlank(student.getString("studentName"),
                    student.getString("name"), "Student");
            Long rollLong = student.getLong("rollNumber");
            int roll = rollLong == null ? 0 : rollLong.intValue();

            repository.markOfficialAttendance(sessionId, uid, name, roll,
                    safe(student.getString("divisionId")), safe(student.getString("batchId")),
                    safe(selectedSession.getString("subjectCode")), "PRESENT", "").addOnCompleteListener(this, task -> {
                if (task.isSuccessful()) {
                    saved[0]++;
                } else {
                    failed[0]++;
                    if (selectedSession != null && sessionId.equals(selectedSession.getId())) {
                        currentOfficialStatus.remove(uid);
                    }
                }
                remaining[0]--;
                if (remaining[0] == 0) {
                    if (selectedSession != null && sessionId.equals(selectedSession.getId())) {
                        renderRosterContent(rosterHost);
                    }
                    if (failed[0] == 0) {
                        toast("Marked " + saved[0] + " students present.");
                    } else {
                        toast("Saved " + saved[0] + " of " + total + ". "
                                + failed[0] + " could not be saved; retry those students.");
                    }
                }
            });
        }
    }

    // -------------------------------------------------------------------------
    // Student Profile
    // -------------------------------------------------------------------------

    private void renderStudentProfile() {
        FacultyRecord student = selectedStudent;
        String uid = student.getId();
        String name = firstNonBlank(student.getString("studentName"), student.getString("name"), "Student");
        Long rollValue = student.getLong("rollNumber");
        int roll = rollValue == null ? 0 : rollValue.intValue();
        String meta = (roll > 0 ? "Roll " + roll + " · " : "")
                + safe(student.getString("divisionId"))
                + (safe(student.getString("batchId")).isEmpty() ? "" : " / " + safe(student.getString("batchId")));

        LinearLayout profileHeader = ui.card();
        LinearLayout hRow = ui.row(Gravity.CENTER_VERTICAL);
        hRow.addView(ui.avatar(initials(name), theme.accent, theme.accentBg, 48));
        LinearLayout hCol = ui.column();
        hCol.setPadding(dp(14), 0, 0, 0);
        hCol.addView(ui.text(name, 17, theme.ink, true));
        ui.addTop(hCol, ui.text(meta, 12, theme.muted, false), 3);
        hRow.addView(hCol, new LinearLayout.LayoutParams(0, -2, 1f));
        profileHeader.addView(hRow);
        content.addView(profileHeader);

        LinearLayout host = ui.column();
        ui.addTop(content, host, 14);

        ui.skeletonList(host, 2);

        repository.loadOfficialAttendanceForStudent(uid)
                .addOnSuccessListener(official -> repository.loadStudentSelfReports(uid)
                        .addOnSuccessListener(selfReports -> {
                            host.removeAllViews();
                            int present = 0, late = 0, absent = 0, excused = 0;
                            for (DocumentSnapshot row : official.getDocuments()) {
                                String status = safe(row.getString("status"));
                                if ("PRESENT".equals(status)) present++;
                                else if ("LATE".equals(status)) late++;
                                else if ("ABSENT".equals(status)) absent++;
                                else if ("EXCUSED".equals(status)) excused++;
                            }
                            int marked = present + late + absent + excused;
                            int eligible = present + late + absent;
                            int pct = TeacherAnalytics.attendancePercentage(present + late, eligible);

                            renderStudentAttendanceBlock(host, marked == 0 ? -1 : pct,
                                    official.size(), selfReports.size(), present, late, absent, excused);

                            ui.sectionHeader(host, "ASSESSMENTS & GRADES", assignments.size() + " assigned");
                            LinearLayout gradesHost = ui.column();
                            ui.addTop(host, gradesHost, 6);
                            loadStudentGrades(uid, 0, new ArrayList<>(), gradesHost);
                        })
                        .addOnFailureListener(error -> {
                            host.removeAllViews();
                            ui.emptyState(host, "Self-reports unavailable", safeMessage(error));
                        }))
                .addOnFailureListener(error -> {
                    host.removeAllViews();
                    ui.emptyState(host, "Attendance unavailable", safeMessage(error));
                });
    }

    private void renderStudentAttendanceBlock(LinearLayout host, int pct, int facultyCount, int selfCount,
                                              int present, int late, int absent, int excused) {
        LinearLayout kpis = ui.row(Gravity.CENTER_VERTICAL);
        kpis.addView(ui.compactMetricCell(pct < 0 ? "—" : pct + "%", "VERIFIED", theme.accent),
                ui.metricCellParams(false));
        kpis.addView(ui.compactMetricCell(String.valueOf(facultyCount), "FACULTY MARKS", theme.ink),
                ui.metricCellParams(true));
        kpis.addView(ui.compactMetricCell(String.valueOf(selfCount), "SELF REPORTS", theme.amberText),
                ui.metricCellParams(true));
        host.addView(kpis);

        if (pct >= 0) {
            String risk = TeacherAnalytics.attendanceRisk(pct);
            int badgeColor = "HIGH".equals(risk) ? theme.dangerText
                    : ("WATCH".equals(risk) ? theme.amberText : theme.accent);
            int badgeBg = "HIGH".equals(risk) ? theme.dangerBg
                    : ("WATCH".equals(risk) ? theme.amberBg : theme.accentBg);
            String riskText = "HIGH".equals(risk) ? "HIGH RISK"
                    : ("WATCH".equals(risk) ? "WATCH" : "ON TRACK");

            LinearLayout summaryCard = ui.card();
            LinearLayout r = ui.row(Gravity.CENTER_VERTICAL);
            r.addView(ui.metric("P " + present + "  ·  L " + late + "  ·  A " + absent + "  ·  E " + excused,
                    12, theme.ink), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(ui.badge(riskText, badgeColor, badgeBg));
            summaryCard.addView(r);
            ui.addTop(summaryCard, new FacultyCharts.SegmentedBarView(this, theme, present, late, absent, excused), 10);
            ui.addTop(host, summaryCard, 10);
        }
    }

    private void loadStudentGrades(String studentUid, int index,
                                   List<Double> percentages, LinearLayout host) {
        if (index >= assignments.size()) {
            if (percentages.isEmpty()) {
                ui.emptyState(host, "No grades yet", "Graded work appears here.");
                return;
            }
            double avg = TeacherAnalytics.mean(percentages);
            LinearLayout avgCard = ui.card();
            LinearLayout r = ui.row(Gravity.CENTER_VERTICAL);
            r.addView(ui.text("Assessment Average", 13, theme.muted, true), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(ui.metric(String.format(Locale.ENGLISH, "%.1f%% · %s", avg, TeacherAnalytics.gradeBand(avg)),
                    14, theme.accent));
            avgCard.addView(r);
            host.addView(avgCard, 0);
            return;
        }

        FacultyRecord assignment = assignments.get(index);
        repository.gradeReference(assignment.getId(), studentUid).get()
                .addOnSuccessListener(grade -> {
                    if (grade.exists()) {
                        Object marks = grade.get("marks");
                        Object max = grade.get("maximumMarks");
                        if (marks instanceof Number && max instanceof Number && ((Number) max).doubleValue() > 0d) {
                            double pct = ((Number) marks).doubleValue() * 100d / ((Number) max).doubleValue();
                            percentages.add(pct);
                            LinearLayout row = ui.card();
                            LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
                            top.addView(ui.text(firstNonBlank(assignment.getString("title"), "Assessment"),
                                    13, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
                            top.addView(ui.metric(String.format(Locale.ENGLISH, "%.1f / %.1f",
                                    ((Number) marks).doubleValue(), ((Number) max).doubleValue()),
                                    13, theme.accent));
                            row.addView(top);
                            String remarks = safe(grade.getString("remarks"));
                            if (!remarks.isEmpty()) ui.addTop(row, ui.text(remarks, 11.5f, theme.muted, false), 5);
                            ui.addTop(host, row, 8);
                        }
                    }
                    loadStudentGrades(studentUid, index + 1, percentages, host);
                })
                .addOnFailureListener(e -> loadStudentGrades(studentUid, index + 1, percentages, host));
    }

    // -------------------------------------------------------------------------
    // Insights Tab — Flagship Analytics
    // -------------------------------------------------------------------------

    private void renderInsights() {
        // Privacy & Aggregate-Only Notice
        LinearLayout privacy = ui.row(Gravity.CENTER_VERTICAL);
        privacy.setPadding(dp(12), dp(10), dp(12), dp(10));
        privacy.setBackground(theme.rounded(this, theme.accentBg, Color.TRANSPARENT, FacultyTheme.RADIUS_INPUT));
        ImageView lockIcon = new ImageView(this);
        lockIcon.setImageDrawable(ui.tintedDrawable(R.drawable.ic_lock, theme.accent));
        privacy.addView(lockIcon, ui.params(dp(16), dp(16)));
        TextView privText = ui.text("Aggregate-only feedback · Individual responses are never identifiable.",
                11.5f, theme.accent, true);
        privText.setPadding(dp(8), 0, 0, 0);
        privacy.addView(privText, new LinearLayout.LayoutParams(0, -2, 1f));
        content.addView(privacy);

        if (feedbackSummaries.isEmpty()) {
            ui.addTop(content, ui.column(), 6);
            ui.emptyState(content, "No insights yet",
                    "Aggregate summaries unlock automatically once 5+ anonymous student responses are submitted.");
            return;
        }

        double avg = averageFeedback();
        double avgPace = averagePaceFit();
        int totalResponses = 0;
        for (FacultyRecord s : feedbackSummaries) {
            Long c = s.getLong("responseCount");
            if (c != null) totalResponses += c.intValue();
        }

        LinearLayout kpis = ui.row(Gravity.CENTER_VERTICAL);
        kpis.addView(ui.compactMetricCell(Double.isNaN(avg) ? "—" : String.format(Locale.ENGLISH, "%.1f", avg),
                "EFFECTIVENESS", theme.accent), ui.metricCellParams(false));
        kpis.addView(ui.compactMetricCell(Double.isNaN(avgPace) ? "—" : Math.round(avgPace) + "%",
                "PACE FIT", theme.amberText), ui.metricCellParams(true));
        kpis.addView(ui.compactMetricCell(String.valueOf(totalResponses),
                "RESPONSES", theme.ink), ui.metricCellParams(true));
        ui.addTop(content, kpis, 14);

        List<FacultyRecord> trend = latestSummaries(10);
        ui.sectionHeader(content, "TEACHING TREND", "Drag points to inspect");
        LinearLayout chartCard = ui.card();
        chartCard.addView(new FacultyCharts.TrendChart(this, theme, trend));
        ui.addTop(content, chartCard, 8);

        ui.sectionHeader(content, "LECTURE BREAKDOWN", feedbackSummaries.size() + " sessions");
        for (FacultyRecord summary : latestSummaries(feedbackSummaries.size())) {
            addCompactInsightCard(content, summary, false);
            addDistributionCard(content, summary);
        }
    }

    private void addCompactInsightCard(LinearLayout parent, FacultyRecord summary, boolean linkToInsights) {
        LinearLayout card = linkToInsights ? ui.interactiveCard() : ui.card();
        LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
        top.addView(ui.text(firstNonBlank(summary.getString("subject"), "Lecture"), 15, theme.ink, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        double q1 = decimal(summary.get("q1Average"));
        top.addView(ui.badge(score(q1) + " / 5", theme.accent, theme.accentBg));
        card.addView(top);

        String sub = safe(summary.getString("sessionDate"))
                + (safe(summary.getString("divisionId")).isEmpty() ? "" : " · Div " + summary.getString("divisionId"))
                + (safe(summary.getString("batchId")).isEmpty() ? "" : " / " + summary.getString("batchId"));
        ui.addTop(card, ui.text(sub, 11.5f, theme.muted, false), 4);

        int count = summary.getLong("responseCount") == null ? 0 : summary.getLong("responseCount").intValue();
        int fit = TeacherAnalytics.paceFitIndex(intList(summary.get("q4Distribution")));

        LinearLayout pills = ui.row(Gravity.CENTER_VERTICAL);
        pills.addView(ui.badge("Clarity " + score(decimal(summary.get("q2Average"))), theme.ink, theme.surfaceAlt));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(-2, -2);
        p2.leftMargin = dp(6);
        pills.addView(ui.badge("Pace fit " + (fit < 0 ? "—" : fit + "%"), theme.amberText, theme.amberBg), p2);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(-2, -2);
        p3.leftMargin = dp(6);
        pills.addView(ui.badge(count + " resp", theme.muted, theme.surfaceAlt), p3);
        ui.addTop(card, pills, 10);

        if (linkToInsights) {
            card.setOnClickListener(v -> {
                ui.haptic(v);
                activeTab = "Insights";
                renderWorkspace();
            });
        }
        ui.addTop(parent, card, 10);
    }

    private void addDistributionCard(LinearLayout parent, FacultyRecord summary) {
        LinearLayout card = ui.card();
        String[] questions = {
                "Q1 · Teaching Effectiveness",
                "Q2 · Explanation Clarity",
                "Q3 · Student Understanding",
                "Q4 · Lecture Pace (3* = Ideal)",
                "Q5 · Interaction & Participation"
        };
        String[] keys = {"q1Distribution", "q2Distribution", "q3Distribution", "q4Distribution", "q5Distribution"};
        String[] avgs = {"q1Average", "q2Average", "q3Average", "q4Average", "q5Average"};

        for (int i = 0; i < keys.length; i++) {
            List<Integer> values = intList(summary.get(keys[i]));
            LinearLayout qRow = ui.row(Gravity.CENTER_VERTICAL);
            qRow.addView(ui.text(questions[i], 11.5f, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
            qRow.addView(ui.metric(score(decimal(summary.get(avgs[i]))), 11.5f,
                    i == 3 ? theme.amberText : theme.accent));
            ui.addTop(card, qRow, i == 0 ? 0 : 12);
            if (i == 3) {
                ui.addTop(card, ui.text("1 = Too slow · 3* = Just right · 5 = Too fast",
                        10, theme.muted, false), 2);
            }
            ui.addTop(card, new FacultyCharts.DistributionChart(this, theme, values, i == 3), 4);
        }
        ui.addTop(parent, card, 10);
    }

    // -------------------------------------------------------------------------
    // Tools Tab
    // -------------------------------------------------------------------------

    private void renderTools() {
        ui.sectionHeader(content, "TEACHING WORKSPACE", "");

        String[][] items = {
                {"Assignments", assignments.size() + " active", "assignments"},
                {"Announcements", "Class notices", "announcements"},
                {"Lesson Plan", "Notes & topics", "lesson-plan"},
                {"Resources", "Shared links", "resources"},
                {"Reports", "Export CSV", "reports"},
                {"Tasks", "Private reminders", "tasks"}
        };

        for (int i = 0; i < items.length; i += 2) {
            LinearLayout gridRow = ui.row(Gravity.CENTER_VERTICAL);
            gridRow.addView(bentoToolCard(items[i][0], items[i][1], items[i][2]),
                    new LinearLayout.LayoutParams(0, dp(94), 1f));
            LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(0, dp(94), 1f);
            rightParams.leftMargin = dp(10);
            gridRow.addView(bentoToolCard(items[i + 1][0], items[i + 1][1], items[i + 1][2]), rightParams);
            ui.addTop(content, gridRow, i == 0 ? 8 : 10);
        }

        ui.sectionHeader(content, "APPEARANCE", "");
        LinearLayout themeCard = ui.card();
        LinearLayout seg = ui.row(Gravity.CENTER_VERTICAL);
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        seg.setBackground(theme.rounded(this, theme.surfaceAlt, Color.TRANSPARENT, 10));
        String[] modes = {"system", "light", "dark"};
        String[] labels = {"System", "Light", "Dark"};
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i];
            boolean selected = mode.equals(themeMode);
            TextView item = ui.text(labels[i], 12, selected ? theme.onAccent : theme.muted, selected);
            item.setGravity(Gravity.CENTER);
            item.setMinimumHeight(dp(42));
            item.setBackground(selected
                    ? theme.rounded(this, theme.accent, Color.TRANSPARENT, 8)
                    : theme.interactiveRounded(this, Color.TRANSPARENT, Color.TRANSPARENT, 8));
            item.setClickable(true);
            item.setFocusable(true);
            item.setOnClickListener(v -> {
                ui.haptic(v);
                themeMode = mode;
                preferences.edit().putString(KEY_THEME_MODE, mode).apply();
                applyTheme();
                renderWorkspace();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(42), 1f);
            if (i > 0) p.leftMargin = dp(3);
            seg.addView(item, p);
        }
        themeCard.addView(seg);
        ui.addTop(content, themeCard, 8);

        ui.sectionHeader(content, "FACULTY ACCOUNT", "");
        LinearLayout account = ui.card();
        String teacherName = repository.teacherName();
        String dept = repository.departmentId();
        account.addView(ui.text(teacherName, 16, theme.ink, true));
        ui.addTop(account, ui.text(institutionId + (dept.isEmpty() ? "" : " · " + dept),
                12, theme.accent, true), 4);
        ui.addTop(account, ui.text("Assigned subjects · " + repository.subjectCodesLabel(),
                12, theme.muted, false), 3);
        ui.addTop(account, ui.text(repository.currentEmail(),
                12, theme.muted, false), 3);
        TextView signOut = ui.button("Sign out", false);
        ui.addTop(account, signOut, 16);
        signOut.setOnClickListener(v -> {
            ui.haptic(v);
            repository.signOut();
            sessions.clear();
            feedbackSummaries.clear();
            assignments.clear();
            activeTab = "Today";
            subPage = "";
            renderLogin("");
        });
        ui.addTop(content, account, 8);
    }

    private LinearLayout bentoToolCard(String title, String subtitle, String target) {
        LinearLayout card = ui.interactiveCard();
        card.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
        top.addView(ui.text(title, 15, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(ui.tintedDrawable(R.drawable.ic_chevron_right, theme.muted));
        top.addView(chevron, ui.params(dp(16), dp(16)));
        card.addView(top);
        ui.addTop(card, ui.text(subtitle, 11.5f, theme.muted, false), 5);

        card.setOnClickListener(v -> {
            ui.haptic(v);
            if ("lesson-plan".equals(target)) {
                if (sessions.isEmpty()) {
                    toast("No assigned session.");
                    return;
                }
                if (selectedSession == null) selectedSession = sessions.get(0);
            }
            subPage = target;
            renderWorkspace();
        });
        return card;
    }

    // -------------------------------------------------------------------------
    // Sub-Pages: Assignments, Announcements, Lesson Plan, Resources, Reports, Tasks
    // -------------------------------------------------------------------------

    private void renderAssignments() {
        if (assignments.isEmpty()) {
            ui.emptyState(content, "No assignments yet", "Tap + above to create and publish an assessment.");
            return;
        }
        for (FacultyRecord item : assignments) {
            LinearLayout card = ui.interactiveCard();

            LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
            top.addView(ui.text(firstNonBlank(item.getString("title"), "Assignment"), 15, theme.ink, true),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            top.addView(ui.badge(number(item.getDouble("maximumMarks")) + " pts", theme.accent, theme.accentBg));
            card.addView(top);

            ui.addTop(card, ui.text(firstNonBlank(item.getString("type"), "Assignment")
                    + " · " + firstNonBlank(item.getString("subject"), "Class")
                    + " · Due " + dateLabel(item.getLong("dueAtMs")), 12, theme.muted, false), 6);
            card.setOnClickListener(v -> {
                ui.haptic(v);
                selectedAssignment = item;
                subPage = "assignment-detail";
                renderWorkspace();
            });
            ui.addTop(content, card, 10);
        }
    }

    private void showCreateAssignmentSheet() {
        if (sessions.isEmpty()) {
            toast("No assigned class.");
            return;
        }
        EditText title = ui.input("Assignment title", InputType.TYPE_CLASS_TEXT);
        EditText description = ui.multiInput("Instructions for students", 3);
        EditText marks = ui.input("Max marks (e.g. 25)",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText due = ui.input("Due date", InputType.TYPE_NULL);
        due.setFocusable(false);
        final long[] dueAt = {System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L};
        due.setText(dateLabel(dueAt[0]));
        due.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(dueAt[0]);
            new DatePickerDialog(this, (picker, year, month, day) -> {
                Calendar chosen = Calendar.getInstance();
                chosen.set(year, month, day, 23, 59, 0);
                dueAt[0] = chosen.getTimeInMillis();
                due.setText(dateLabel(dueAt[0]));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });
        Spinner session = sessionSpinner();
        Spinner type = ui.spinner(new String[]{"Assignment", "Quiz", "Unit test", "Practical", "Project", "Other"});

        ui.showBottomSheet("New assignment", "Publish coursework to a class", form -> {
            form.addView(ui.microLabel("TITLE"));
            ui.addTop(form, title, 5);
            ui.addTop(form, ui.microLabel("INSTRUCTIONS"), 12);
            ui.addTop(form, description, 5);
            ui.addTop(form, ui.microLabel("CLASS"), 12);
            ui.addTop(form, session, 5);
            ui.addTop(form, ui.microLabel("CATEGORY"), 12);
            ui.addTop(form, type, 5);
            ui.addTop(form, ui.microLabel("MAXIMUM MARKS"), 12);
            ui.addTop(form, marks, 5);
            ui.addTop(form, ui.microLabel("DUE DATE"), 12);
            ui.addTop(form, due, 5);
        }, "Publish", sheet -> {
            String titleValue = title.getText().toString().trim();
            double max;
            try { max = Double.parseDouble(marks.getText().toString().trim()); }
            catch (Exception e) { toast("Enter valid marks."); return; }
            if (titleValue.isEmpty() || max <= 0 || max > 10000) {
                toast("Enter a title and valid marks.");
                return;
            }
            FacultyRecord chosenSession = sessions.get(session.getSelectedItemPosition());
            sheet.dismiss();
            if (chosenSession.snapshot == null) {
                toast("This class is not available from the live faculty account.");
                return;
            }
            repository.createAssignment(chosenSession.snapshot,
                    titleValue, description.getText().toString(), dueAt[0], max,
                    type.getSelectedItem().toString())
                    .addOnSuccessListener(ref -> { toast("Published."); refreshData(); })
                    .addOnFailureListener(e -> toast(safeMessage(e)));
        });
    }

    private void renderAssignmentDetail() {
        FacultyRecord item = selectedAssignment;
        content.addView(ui.text(firstNonBlank(item.getString("subject"), "Class")
                + " · Max " + number(item.getDouble("maximumMarks")) + " pts", 13, theme.muted, false));

        LinearLayout host = ui.column();
        ui.addTop(content, host, 14);

        ui.skeletonList(host, 3);

        repository.loadSubmissions(item.getId()).addOnSuccessListener(rows -> {
            List<FacultyRecord> list = new ArrayList<>();
            for (DocumentSnapshot d : rows.getDocuments()) list.add(new FacultyRecord(d));
            renderSubmissionsList(host, item, list);
        }).addOnFailureListener(error -> {
            host.removeAllViews();
            ui.emptyState(host, "Submissions unavailable", safeMessage(error));
        });
    }

    private void renderSubmissionsList(LinearLayout host, FacultyRecord item, List<FacultyRecord> list) {
        host.removeAllViews();
        if (list.isEmpty()) {
            ui.emptyState(host, "No submissions yet", "Student work appears here once submitted.");
            return;
        }
        for (FacultyRecord submission : list) {
            LinearLayout card = ui.card();
            String name = firstNonBlank(submission.getString("studentName"), "Student");
            LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
            top.addView(ui.avatar(initials(name), theme.accent, theme.accentBg, 36));
            LinearLayout info = ui.column();
            info.setPadding(dp(10), 0, 0, 0);
            info.addView(ui.text(name, 14.5f, theme.ink, true));
            ui.addTop(info, ui.text("Roll " + submission.get("rollNumber"), 11.5f, theme.muted, false), 2);
            top.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));

            card.addView(top);

            String response = safe(submission.getString("content"));
            if (!response.isEmpty()) {
                TextView work = ui.text(response, 12.5f, theme.muted, false);
                work.setMaxLines(5);
                ui.addTop(card, work, 10);
            }
            TextView gradeBtn = ui.button("Grade submission", true);
            ui.addTop(card, gradeBtn, 12);
            gradeBtn.setOnClickListener(v -> { ui.haptic(v); showGradeSheet(item, submission, host, list); });
            ui.addTop(host, card, 10);
        }
    }

    private void showGradeSheet(FacultyRecord assignment, FacultyRecord submission,
                                LinearLayout host, List<FacultyRecord> list) {
        double max = assignment.getDouble("maximumMarks") == null ? 0d : assignment.getDouble("maximumMarks");
        EditText marks = ui.input("Marks (0 – " + number(max) + ")",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText remarks = ui.multiInput("Constructive remarks (optional)", 2);
        String studentName = firstNonBlank(submission.getString("studentName"), "Student");

        ui.showBottomSheet("Grade · " + studentName, "Maximum " + number(max) + " points", form -> {
            form.addView(ui.microLabel("MARKS"));
            ui.addTop(form, marks, 5);
            ui.addTop(form, ui.microLabel("REMARKS"), 12);
            ui.addTop(form, remarks, 5);
        }, "Save grade", sheet -> {
            double score;
            try { score = Double.parseDouble(marks.getText().toString().trim()); }
            catch (Exception e) { toast("Enter valid marks."); return; }
            if (score < 0 || score > max) { toast("Marks must be 0–" + number(max)); return; }
            sheet.dismiss();
            repository.saveGrade(assignment.getId(), submission.getString("studentUid"),
                    studentName,
                    submission.getLong("rollNumber") == null ? 0 : submission.getLong("rollNumber").intValue(),
                    score, max, remarks.getText().toString())
                    .addOnSuccessListener(u -> toast("Grade saved."))
                    .addOnFailureListener(e -> toast(safeMessage(e)));
        });
    }

    private void renderAnnouncements() {
        if (sessions.isEmpty()) {
            ui.emptyState(content, "No assigned classes", "Assign a class before publishing notices.");
            return;
        }
        TextView publish = ui.button("Compose announcement", true);
        content.addView(publish);
        publish.setOnClickListener(v -> { ui.haptic(v); showAnnouncementSheet(); });
        ui.sectionHeader(content, "TARGET CLASSES", sessions.size() + " available");
        for (FacultyRecord session : sessions) addSessionCard(content, session);
    }

    private void showAnnouncementSheet() {
        if (sessions.isEmpty()) { toast("No assigned class."); return; }
        EditText title = ui.input("Headline", InputType.TYPE_CLASS_TEXT);
        EditText body = ui.multiInput("Notice message for students", 3);
        Spinner session = sessionSpinner();
        final String[] selectedPriority = {"Normal"};

        ui.showBottomSheet("Publish announcement", "Delivered to students in the selected class", form -> {
            form.addView(ui.microLabel("HEADLINE"));
            ui.addTop(form, title, 5);
            ui.addTop(form, ui.microLabel("MESSAGE"), 12);
            ui.addTop(form, body, 5);
            ui.addTop(form, ui.microLabel("TARGET CLASS"), 12);
            ui.addTop(form, session, 5);
            ui.addTop(form, ui.microLabel("PRIORITY"), 12);

            LinearLayout prioRow = ui.row(Gravity.CENTER_VERTICAL);
            String[] priorities = {"Normal", "Important", "Urgent"};
            TextView[] btns = new TextView[3];
            for (int i = 0; i < priorities.length; i++) {
                final String p = priorities[i];
                TextView chip = ui.text(p, 12, theme.muted, true);
                chip.setGravity(Gravity.CENTER);
                chip.setMinimumHeight(dp(40));
                chip.setClickable(true);
                chip.setFocusable(true);
                btns[i] = chip;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
                if (i > 0) lp.leftMargin = dp(8);
                prioRow.addView(chip, lp);
            }
            Runnable syncPriority = () -> {
                for (int i = 0; i < priorities.length; i++) {
                    boolean active = priorities[i].equals(selectedPriority[0]);
                    int fill = "Urgent".equals(priorities[i]) ? theme.dangerBg
                            : ("Important".equals(priorities[i]) ? theme.amberBg : theme.accentBg);
                    int fg = "Urgent".equals(priorities[i]) ? theme.dangerText
                            : ("Important".equals(priorities[i]) ? theme.amberText : theme.accent);
                    btns[i].setTextColor(active ? fg : theme.muted);
                    btns[i].setBackground(active
                            ? theme.rounded(this, fill, fg, 10)
                            : theme.rounded(this, theme.surfaceAlt, theme.border, 10));
                }
            };
            syncPriority.run();
            for (int i = 0; i < priorities.length; i++) {
                final String p = priorities[i];
                btns[i].setOnClickListener(v -> {
                    ui.haptic(v);
                    selectedPriority[0] = p;
                    syncPriority.run();
                });
            }
            ui.addTop(form, prioRow, 6);
        }, "Publish", sheet -> {
            if (title.getText().toString().trim().isEmpty() || body.getText().toString().trim().isEmpty()) {
                toast("Enter a headline and message.");
                return;
            }
            FacultyRecord target = sessions.get(session.getSelectedItemPosition());
            sheet.dismiss();
            if (target.snapshot == null) {
                toast("This class is not available from the live faculty account.");
                return;
            }
            repository.publishAnnouncement(target.snapshot,
                    title.getText().toString(), body.getText().toString(),
                    selectedPriority[0], System.currentTimeMillis())
                    .addOnSuccessListener(u -> toast("Announcement published."))
                    .addOnFailureListener(e -> toast(safeMessage(e)));
        });
    }

    private void renderLessonPlan() {
        FacultyRecord session = selectedSession;
        LinearLayout metaRow = ui.row(Gravity.CENTER_VERTICAL);
        metaRow.addView(ui.text(firstNonBlank(session.getString("subject"), "Class")
                + " · " + sessionMeta(session), 12.5f, theme.muted, false),
                new LinearLayout.LayoutParams(0, -2, 1f));
        TextView statusBadge = ui.badge("Ready", theme.muted, theme.surfaceAlt);
        metaRow.addView(statusBadge);
        content.addView(metaRow);

        ui.sectionHeader(content, "STUDENT-FACING OUTLINE", "");
        LinearLayout publicCard = ui.card();
        EditText objectives = ui.multiInput("Learning objectives", 2);
        EditText topics = ui.multiInput("Topics covered", 3);
        EditText homework = ui.multiInput("Homework & follow-up", 2);

        publicCard.addView(ui.microLabel("OBJECTIVES"));
        ui.addTop(publicCard, objectives, 5);
        ui.addTop(publicCard, ui.microLabel("TOPICS COVERED"), 12);
        ui.addTop(publicCard, topics, 5);
        ui.addTop(publicCard, ui.microLabel("HOMEWORK"), 12);
        ui.addTop(publicCard, homework, 5);
        ui.addTop(content, publicCard, 8);

        ui.sectionHeader(content, "PRIVATE FACULTY NOTES", "Only visible to you");
        LinearLayout privateCard = ui.card();
        privateCard.setBackground(theme.rounded(this, theme.surfaceAlt, theme.border, FacultyTheme.RADIUS_CARD));
        EditText notes = ui.multiInput("Pacing observations, follow-ups, reminders…", 3);
        privateCard.addView(notes);
        ui.addTop(content, privateCard, 8);

        TextView save = ui.button("Save lesson plan", true);
        ui.addTop(content, save, 16);
        save.setOnClickListener(v -> {
            ui.haptic(v);
            if (session.snapshot == null) { toast("This class is not available."); return; }
            save.setEnabled(false);
            save.setText("Saving…");
            repository.saveLessonPlan(session.snapshot, objectives.getText().toString(),
                    topics.getText().toString(), homework.getText().toString(), notes.getText().toString())
                    .addOnSuccessListener(u -> {
                        save.setEnabled(true);
                        save.setText("Save lesson plan");
                        statusBadge.setText("Saved");
                        statusBadge.setTextColor(theme.accent);
                        statusBadge.setBackground(theme.rounded(this, theme.accentBg, Color.TRANSPARENT, 99));
                        toast("Lesson plan saved.");
                    })
                    .addOnFailureListener(e -> {
                        save.setEnabled(true);
                        save.setText("Save lesson plan");
                        toast(safeMessage(e));
                    });
        });

        repository.lessonPlanReference(session.getId()).get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                objectives.setText(safe(doc.getString("objectives")));
                topics.setText(safe(doc.getString("topicsCovered")));
                homework.setText(safe(doc.getString("homework")));
                notes.setText(safe(doc.getString("privateNotes")));
                statusBadge.setText("Synced");
            }
        });
    }

    private void renderResources() {
        LinearLayout host = ui.column();
        content.addView(host);

        ui.skeletonList(host, 3);

        repository.loadResources().addOnSuccessListener(items -> {
            List<FacultyRecord> list = new ArrayList<>();
            for (DocumentSnapshot d : items.getDocuments()) list.add(new FacultyRecord(d));
            renderResourcesList(host, list);
        }).addOnFailureListener(e -> {
            host.removeAllViews();
            ui.emptyState(host, "Resources unavailable", safeMessage(e));
        });
    }

    private void renderResourcesList(LinearLayout host, List<FacultyRecord> list) {
        host.removeAllViews();
        if (list.isEmpty()) {
            ui.emptyState(host, "No resources shared yet", "Tap + above to attach lecture slides or references.");
            return;
        }
        for (FacultyRecord item : list) {
            LinearLayout row = ui.interactiveCard();
            LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
            top.addView(ui.text(firstNonBlank(item.getString("title"), "Resource"), 15, theme.ink, true),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            ImageView linkIcon = new ImageView(this);
            linkIcon.setImageDrawable(ui.tintedDrawable(R.drawable.ic_link, theme.accent));
            top.addView(linkIcon, ui.params(dp(16), dp(16)));
            row.addView(top);

            String desc = safe(item.getString("description"));
            if (!desc.isEmpty()) ui.addTop(row, ui.text(desc, 12, theme.muted, false), 4);
            String urlText = safe(item.getString("url"));
            if (!urlText.isEmpty()) ui.addTop(row, ui.text(urlText, 11, theme.accent, false), 4);

            row.setOnClickListener(v -> {
                ui.haptic(v);
                try {
                    String url = item.getString("url");
                    if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
                        toast("Invalid link.");
                        return;
                    }
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) { toast("Cannot open link."); }
            });
            ui.addTop(host, row, 10);
        }
    }

    private void showResourceSheet() {
        if (sessions.isEmpty()) { toast("No assigned class."); return; }
        EditText title = ui.input("Resource title", InputType.TYPE_CLASS_TEXT);
        EditText description = ui.input("Short description (optional)", InputType.TYPE_CLASS_TEXT);
        EditText url = ui.input("https://...", InputType.TYPE_TEXT_VARIATION_URI);
        Spinner session = sessionSpinner();

        ui.showBottomSheet("Share resource", "Attach a study link for students", form -> {
            form.addView(ui.microLabel("TITLE"));
            ui.addTop(form, title, 5);
            ui.addTop(form, ui.microLabel("DESCRIPTION"), 12);
            ui.addTop(form, description, 5);
            ui.addTop(form, ui.microLabel("URL"), 12);
            ui.addTop(form, url, 5);
            ui.addTop(form, ui.microLabel("CLASS"), 12);
            ui.addTop(form, session, 5);
        }, "Save resource", sheet -> {
            String link = url.getText().toString().trim();
            if (!link.startsWith("https://") && !link.startsWith("http://")) {
                toast("Enter a valid http/https URL.");
                return;
            }
            FacultyRecord target = sessions.get(session.getSelectedItemPosition());
            sheet.dismiss();
            if (target.snapshot == null) {
                toast("This class is not available from the live faculty account.");
                return;
            }
            repository.addResource(target.snapshot,
                    title.getText().toString(), description.getText().toString(), link)
                    .addOnSuccessListener(ref -> { toast("Saved."); renderCurrentPage(); })
                    .addOnFailureListener(e -> toast(safeMessage(e)));
        });
    }

    private void renderReports() {
        LinearLayout kpis = ui.row(Gravity.CENTER_VERTICAL);
        kpis.addView(ui.compactMetricCell(String.valueOf(sessions.size()), "SESSIONS", theme.ink),
                ui.metricCellParams(false));
        kpis.addView(ui.compactMetricCell(String.valueOf(feedbackSummaries.size()), "SUMMARIES", theme.accent),
                ui.metricCellParams(true));
        content.addView(kpis);

        LinearLayout info = ui.card();
        info.addView(ui.text("CSV Export Contents", 14, theme.ink, true));
        ui.addTop(info, ui.text(
                "Includes assigned sessions (date, subject, division, batch) and aggregate lecture effectiveness summaries (average score and response counts). Individual student identities are never included.",
                12.5f, theme.muted, false), 6);
        ui.addTop(content, info, 12);

        TextView export = ui.button("Export CSV Report", true);
        ui.addTop(content, export, 16);
        export.setOnClickListener(v -> { ui.haptic(v); shareCsv(); });
    }

    private void shareCsv() {
        StringBuilder csv = new StringBuilder();
        csv.append("Type,Date,Subject,Division,Batch,Metric,Value,Responses\n");
        for (FacultyRecord session : sessions) {
            csv.append("Session,").append(csv(safe(session.getString("sessionDate")))).append(',')
                    .append(csv(safe(session.getString("subject")))).append(',')
                    .append(csv(safe(session.getString("divisionId")))).append(',')
                    .append(csv(safe(session.getString("batchId"))))
                    .append(",Assigned session,1,\n");
        }
        for (FacultyRecord summary : feedbackSummaries) {
            csv.append("Feedback,").append(csv(safe(summary.getString("sessionDate")))).append(',')
                    .append(csv(safe(summary.getString("subject")))).append(',')
                    .append(csv(safe(summary.getString("divisionId")))).append(',')
                    .append(csv(safe(summary.getString("batchId"))))
                    .append(",Teaching effectiveness average,")
                    .append(summary.get("q1Average") == null ? "" : summary.get("q1Average"))
                    .append(',').append(summary.get("responseCount") == null ? 0 : summary.get("responseCount"))
                    .append('\n');
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_SUBJECT, "NextBell Faculty summary");
        send.putExtra(Intent.EXTRA_TEXT, csv.toString());
        startActivity(Intent.createChooser(send, "Share report"));
    }

    private void renderTasks() {
        String raw = preferences.getString(KEY_TASKS, "");
        List<String> list = new ArrayList<>();
        for (String t : raw.split("\\n")) {
            if (!t.trim().isEmpty()) list.add(t.trim());
        }
        if (list.isEmpty()) {
            ui.emptyState(content, "No personal reminders", "Tap + above to add a private faculty task.");
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            final int index = i;
            LinearLayout rowCard = ui.card();
            rowCard.setPadding(dp(14), dp(10), dp(10), dp(10));
            LinearLayout r = ui.row(Gravity.CENTER_VERTICAL);
            r.addView(ui.text(list.get(i), 14, theme.ink, false), new LinearLayout.LayoutParams(0, -2, 1f));
            ImageView done = ui.iconButton(R.drawable.ic_check, theme.accent, "Complete task");
            done.setOnClickListener(v -> {
                ui.haptic(v);
                list.remove(index);
                preferences.edit().putString(KEY_TASKS, TextUtils.join("\n", list)).apply();
                renderCurrentPage();
            });
            r.addView(done, ui.params(dp(44), dp(44)));
            rowCard.addView(r);
            ui.addTop(content, rowCard, 10);
        }
    }

    private void showAddTaskSheet() {
        EditText input = ui.input("e.g. Upload Unit 2 question bank", InputType.TYPE_CLASS_TEXT);
        ui.showBottomSheet("New reminder", "Stored privately on this device", form -> {
            form.addView(ui.microLabel("TASK"));
            ui.addTop(form, input, 5);
        }, "Add reminder", sheet -> {
            String value = input.getText().toString().trim();
            if (value.isEmpty()) { toast("Enter a reminder."); return; }
            sheet.dismiss();
            String old = preferences.getString(KEY_TASKS, "");
            preferences.edit().putString(KEY_TASKS, old.isEmpty() ? value : old + "\n" + value).apply();
            renderCurrentPage();
        });
    }

    private void showPrivateNoteSheet(FacultyRecord student, String studentName) {
        EditText note = ui.multiInput("Private faculty observation…", 3);
        ui.showBottomSheet("Private note · " + studentName, "Visible only to you", form -> {
            form.addView(ui.microLabel("OBSERVATION"));
            ui.addTop(form, note, 5);
        }, "Save note", sheet -> {
            String value = note.getText().toString().trim();
            if (value.isEmpty()) { toast("Enter a note."); return; }
            sheet.dismiss();
            repository.savePrivateStudentNote(student.getId(), studentName, selectedSession.getId(),
                    safe(selectedSession.getString("subjectCode")), value)
                    .addOnSuccessListener(u -> toast("Private note saved."))
                    .addOnFailureListener(e -> toast(safeMessage(e)));
        });
    }

    // -------------------------------------------------------------------------
    // Reusable Session Card
    // -------------------------------------------------------------------------

    private void addSessionCard(LinearLayout parent, FacultyRecord session) {
        LinearLayout card = ui.interactiveCard();

        LinearLayout top = ui.row(Gravity.CENTER_VERTICAL);
        String start = formatTime(safe(session.getString("startsAt")));
        String end = formatTime(safe(session.getString("endsAt")));
        top.addView(ui.metric(start + (end.isEmpty() ? "" : " – " + end), 12, theme.accent),
                new LinearLayout.LayoutParams(0, -2, 1f));
        String kind = safe(session.getString("kind"));
        if (!kind.isEmpty()) {
            boolean isLab = "PRACTICAL".equalsIgnoreCase(kind);
            top.addView(ui.badge(kind.toUpperCase(Locale.ENGLISH),
                    isLab ? theme.amberText : theme.accent,
                    isLab ? theme.amberBg : theme.accentBg));
        }
        card.addView(top);

        String code = safe(session.getString("subjectCode"));
        String title = firstNonBlank(session.getString("subject"), "Class");
        ui.addTop(card, ui.text(code.isEmpty() ? title : title + " · " + code, 15.5f, theme.ink, true), 6);

        LinearLayout bottom = ui.row(Gravity.CENTER_VERTICAL);
        bottom.addView(ui.text(sessionMeta(session), 11.5f, theme.muted, false),
                new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(ui.tintedDrawable(R.drawable.ic_chevron_right, theme.muted));
        bottom.addView(chevron, ui.params(dp(16), dp(16)));
        ui.addTop(card, bottom, 6);

        card.setOnClickListener(v -> {
            ui.haptic(v);
            selectedSession = session;
            subPage = "session";
            renderWorkspace();
        });
        ui.addTop(parent, card, 10);
    }

    private Spinner sessionSpinner() {
        String[] values = new String[sessions.size()];
        for (int i = 0; i < sessions.size(); i++) {
            FacultyRecord s = sessions.get(i);
            values[i] = firstNonBlank(s.getString("subject"), "Class") + " · " + sessionMeta(s);
        }
        return ui.spinner(values);
    }

    private int dp(int value) {
        return FacultyTheme.dp(this, value);
    }

    // -------------------------------------------------------------------------
    // Data Helpers
    // -------------------------------------------------------------------------

    private String greetingPrefix() {
        int hour = LocalTime.now().getHour();
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }

    private String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "S";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, 1).toUpperCase(Locale.ENGLISH);
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ENGLISH);
    }

    private List<FacultyRecord> sessionsForDate(String date) {
        List<FacultyRecord> result = new ArrayList<>();
        for (FacultyRecord session : sessions) {
            if (date.equals(safe(session.getString("sessionDate")))) result.add(session);
        }
        return result;
    }

    private List<FacultyRecord> latestSummaries(int count) {
        List<FacultyRecord> result = new ArrayList<>(feedbackSummaries);
        result.sort((a, b) -> safe(b.getString("sessionDate")).compareTo(safe(a.getString("sessionDate"))));
        return result.size() > count ? result.subList(0, count) : result;
    }

    private double averageFeedback() {
        double weightedTotal = 0d;
        long responseTotal = 0L;
        for (FacultyRecord summary : feedbackSummaries) {
            double average = decimal(summary.get("q1Average"));
            Long countValue = summary.getLong("responseCount");
            long count = countValue == null ? 0L : Math.max(0L, countValue);
            if (Double.isNaN(average) || Double.isInfinite(average) || count == 0L) continue;
            weightedTotal += average * count;
            responseTotal += count;
        }
        return responseTotal == 0L ? Double.NaN : weightedTotal / responseTotal;
    }

    private double averagePaceFit() {
        List<Integer> allPaceRatings = new ArrayList<>();
        for (FacultyRecord summary : feedbackSummaries) {
            allPaceRatings.addAll(intList(summary.get("q4Distribution")));
        }
        int fit = TeacherAnalytics.paceFitIndex(allPaceRatings);
        return fit < 0 ? Double.NaN : fit;
    }

    private String sessionMeta(FacultyRecord session) {
        StringBuilder b = new StringBuilder();
        String date = safe(session.getString("sessionDate"));
        if (!date.isEmpty()) b.append(date);
        String div = safe(session.getString("divisionId"));
        if (!div.isEmpty()) b.append(b.length() > 0 ? " · Div " : "Div ").append(div);
        String batch = safe(session.getString("batchId"));
        if (!batch.isEmpty()) b.append(" / ").append(batch);
        String room = safe(session.getString("room"));
        if (!room.isEmpty()) b.append(b.length() > 0 ? " · " : "").append(room);
        return b.toString();
    }

    private String formatTime(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "TBD";
        try {
            if (raw.length() == 5) return LocalTime.parse(raw).format(timeFormat);
            return raw;
        } catch (Exception ignored) { return raw; }
    }

    private String dateLabel(Long epochMs) {
        return epochMs == null ? "Not set" : java.time.Instant.ofEpochMilli(epochMs)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate().format(dateFormat);
    }

    private String safe(String value) { return value == null ? "" : value.trim(); }

    private String firstNonBlank(String a, String b, String fallback) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return fallback;
    }

    private String firstNonBlank(String a, String fallback) {
        return a == null || a.trim().isEmpty() ? fallback : a.trim();
    }

    private String number(Double value) {
        return value == null ? "—" : String.format(Locale.ENGLISH, "%.1f", value);
    }

    private double decimal(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : Double.NaN;
    }

    private String score(double value) {
        return Double.isNaN(value) ? "—" : String.format(Locale.ENGLISH, "%.2f", value);
    }

    private List<Integer> intList(Object value) {
        List<Integer> result = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                result.add(item instanceof Number ? ((Number) item).intValue() : 0);
            }
        }
        while (result.size() < 5) result.add(0);
        return result;
    }

    private String csv(String value) {
        return "\"" + (value == null ? "" : value.replace("\"", "\"\"")) + "\"";
    }

    private String safeMessage(Exception error) {
        if (error == null || error.getLocalizedMessage() == null) return "Please try again.";
        String msg = error.getLocalizedMessage();
        return msg.length() > 130 ? msg.substring(0, 130) : msg;
    }

    private void toast(String value) {
        Toast.makeText(this, value, Toast.LENGTH_SHORT).show();
    }
}
