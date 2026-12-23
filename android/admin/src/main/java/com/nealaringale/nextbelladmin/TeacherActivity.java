package com.nealaringale.nextbelladmin;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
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
 * NextBell Faculty — production teacher workspace.
 * Minimal, data-first UI backed by verified Firebase institutional membership.
 */
public class TeacherActivity extends ComponentActivity {
    private static final String PREFS = "nextbell_faculty";
    private static final String KEY_INSTITUTION = "institution_id";
    private static final String KEY_THEME_MODE = "faculty_theme_mode";
    private static final String KEY_TASKS = "teacher_tasks";

    // Debug-only test account credentials for UI preview before Firebase provisioning.
    private static final String DEBUG_TEST_EMAIL = "faculty@nextbell.test";
    private static final String DEBUG_TEST_PASS = "NextBell@2026";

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

    private LinearLayout content;
    private TextView pageTitle;
    private TextView pageSubtitle;

    private String institutionId = "NMIET";
    private String themeMode = "system";
    private String activeTab = "Today";
    private String subPage = "";
    private String classFilter = "ALL";
    private String rosterFilter = "ALL";
    private boolean testPreviewMode = false;

    private FacultyRecord selectedSession;
    private FacultyRecord selectedAssignment;
    private FacultyRecord selectedStudent;

    private final List<FacultyRecord> sessions = new ArrayList<>();
    private final List<FacultyRecord> feedbackSummaries = new ArrayList<>();
    private final List<FacultyRecord> assignments = new ArrayList<>();
    private final List<FacultyRecord> debugResources = new ArrayList<>();
    private final Map<String, List<FacultyRecord>> debugSubmissions = new HashMap<>();
    private final Map<String, Map<String, String>> debugLessonPlans = new HashMap<>();
    private final Map<String, Map<String, Map<String, Object>>> debugGrades = new HashMap<>();

    // Cached session roster state for optimistic one-tap attendance updates.
    private final List<FacultyRecord> currentRoster = new ArrayList<>();
    private final Map<String, FacultyRecord> currentSelfReports = new HashMap<>();
    private final Map<String, String> currentOfficialStatus = new HashMap<>();
    private final Map<String, Map<String, String>> debugAttendanceBySession = new HashMap<>();
    private boolean rosterLoaded = false;

    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private final DateTimeFormatter shortDateFormat = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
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
        if (repository.hasSignedInUser()) {
            verifyAndOpen();
        } else {
            renderLogin("");
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if ("system".equals(themeMode)) {
            applyTheme();
            if (testPreviewMode || (repository != null && repository.hasSignedInUser() && !repository.teacherUid().isEmpty())) {
                renderWorkspace();
            } else {
                renderLogin("");
            }
        }
    }

    private boolean handleInternalBack() {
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
    }

    // -------------------------------------------------------------------------
    // Authentication
    // -------------------------------------------------------------------------

    private void renderLogin(String errorBanner) {
        LinearLayout root = column();
        root.setBackgroundColor(theme.bg);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout page = column();
        page.setPadding(dp(24), dp(48), dp(24), dp(36));
        scroll.addView(page);

        LinearLayout badgeRow = row(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(theme.rounded(this, theme.accent, Color.TRANSPARENT, 99));
        badgeRow.addView(dot, params(dp(8), dp(8)));
        TextView brand = text("  NEXTBELL FACULTY", 11, theme.accent, true);
        brand.setLetterSpacing(0.14f);
        badgeRow.addView(brand);
        page.addView(badgeRow);

        TextView hero = text("Faculty workspace.", 32, theme.ink, true);
        hero.setLetterSpacing(-0.02f);
        addTop(page, hero, 14);
        TextView sub = text("Attendance, feedback & class tools.", 15, theme.muted, false);
        addTop(page, sub, 6);

        LinearLayout card = card();
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        addTop(page, card, 28);

        Spinner college = spinner(new String[]{"NMIET", "DYPIT"});
        college.setSelection("DYPIT".equals(institutionId) ? 1 : 0);
        card.addView(microLabel("INSTITUTION"));
        addTop(card, college, 6);

        EditText email = input("faculty@college.edu", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        addTop(card, microLabel("EMAIL"), 14);
        addTop(card, email, 6);

        EditText password = input("Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addTop(card, microLabel("PASSWORD"), 14);
        addTop(card, password, 6);

        if (BuildConfig.DEBUG) {
            email.setText(DEBUG_TEST_EMAIL);
            password.setText(DEBUG_TEST_PASS);
        }

        TextView signIn = button("Sign in", true);
        addTop(card, signIn, 20);

        if (BuildConfig.DEBUG) {
            TextView hint = text("Debug test login: " + DEBUG_TEST_EMAIL + " / " + DEBUG_TEST_PASS,
                    11, theme.muted, false);
            hint.setGravity(Gravity.CENTER);
            addTop(card, hint, 10);
        }

        if (errorBanner != null && !errorBanner.trim().isEmpty()) {
            LinearLayout alert = column();
            alert.setPadding(dp(14), dp(12), dp(14), dp(12));
            alert.setBackground(theme.rounded(this, theme.dangerBg, Color.TRANSPARENT, 12));
            alert.addView(text(errorBanner, 12, theme.danger, true));
            addTop(page, alert, 14);
        } else if (!BuildConfig.DEBUG && !repository.isConfigured()) {
            LinearLayout alert = column();
            alert.setPadding(dp(14), dp(12), dp(14), dp(12));
            alert.setBackground(theme.rounded(this, theme.amberBg, Color.TRANSPARENT, 12));
            alert.addView(text("Firebase client missing for com.nealaringale.nextbelladmin.", 12, theme.amber, true));
            addTop(page, alert, 14);
        }

        signIn.setOnClickListener(v -> {
            haptic(v);
            String emailValue = email.getText().toString().trim();
            String passwordValue = password.getText().toString();
            if (emailValue.isEmpty() || passwordValue.isEmpty()) {
                toast("Enter email and password.");
                return;
            }
            institutionId = college.getSelectedItemPosition() == 1 ? "DYPIT" : "NMIET";
            preferences.edit().putString(KEY_INSTITUTION, institutionId).apply();

            if (BuildConfig.DEBUG
                    && DEBUG_TEST_EMAIL.equalsIgnoreCase(emailValue)
                    && DEBUG_TEST_PASS.equals(passwordValue)) {
                enterDebugTestMode();
                return;
            }

            if (!repository.isConfigured()) {
                toast("Firebase is not configured for this app.");
                return;
            }
            signIn.setEnabled(false);
            signIn.setAlpha(0.6f);
            signIn.setText("Signing in…");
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
        setContentView(root);
    }

    private void verifyAndOpen() {
        testPreviewMode = false;
        repository.verifyTeacherMembership(institutionId, (allowed, message) -> runOnUiThread(() -> {
            if (!allowed) {
                renderLogin(message);
                return;
            }
            activeTab = "Today";
            subPage = "";
            renderWorkspace();
            refreshData();
        }));
    }

    private void enterDebugTestMode() {
        if (!BuildConfig.DEBUG) return;
        testPreviewMode = true;
        seedDebugSampleData();
        activeTab = "Today";
        subPage = "";
        renderWorkspace();
    }

    private void seedDebugSampleData() {
        sessions.clear();
        feedbackSummaries.clear();
        assignments.clear();
        debugResources.clear();
        debugSubmissions.clear();
        debugLessonPlans.clear();
        debugGrades.clear();
        debugAttendanceBySession.clear();

        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();
        String twoDaysAgo = LocalDate.now().minusDays(2).toString();

        sessions.add(makeSession("demo-1", today, "09:00", "10:00", "Data Structures & Algorithms", "CS201", "B", "", "Room 204", "CLASS"));
        sessions.add(makeSession("demo-2", today, "11:15", "13:15", "DSA Practical Lab", "CS201L", "B", "B2", "Lab 109", "PRACTICAL"));
        sessions.add(makeSession("demo-3", yesterday, "10:00", "11:00", "Discrete Mathematics", "MA201", "A", "", "Room 301", "CLASS"));
        sessions.add(makeSession("demo-4", twoDaysAgo, "09:00", "10:00", "Data Structures & Algorithms", "CS201", "B", "", "Room 204", "CLASS"));

        feedbackSummaries.add(makeFeedback("demo-3", yesterday, "Discrete Mathematics", "A", "", 18, 4.4, 4.5, 4.2, 3.0, 4.1,
                Arrays.asList(0, 0, 2, 7, 9), Arrays.asList(0, 0, 1, 7, 10), Arrays.asList(0, 1, 2, 8, 7),
                Arrays.asList(0, 1, 15, 2, 0), Arrays.asList(0, 1, 3, 7, 7)));
        feedbackSummaries.add(makeFeedback("demo-4", twoDaysAgo, "Data Structures & Algorithms", "B", "", 22, 4.1, 4.0, 3.9, 3.3, 4.0,
                Arrays.asList(0, 1, 3, 10, 8), Arrays.asList(0, 1, 4, 11, 6), Arrays.asList(1, 1, 4, 10, 6),
                Arrays.asList(0, 1, 12, 8, 1), Arrays.asList(0, 2, 3, 10, 7)));

        Map<String, Object> a1 = new HashMap<>();
        a1.put("title", "Linked List Implementation");
        a1.put("type", "Assignment");
        a1.put("subject", "Data Structures & Algorithms");
        a1.put("maximumMarks", 25d);
        a1.put("dueAtMs", System.currentTimeMillis() + 4L * 86400_000L);
        assignments.add(new FacultyRecord("assign-1", a1));

        Map<String, Object> a2 = new HashMap<>();
        a2.put("title", "Unit Test 1 · Trees & Graphs");
        a2.put("type", "Unit test");
        a2.put("subject", "Data Structures & Algorithms");
        a2.put("maximumMarks", 50d);
        a2.put("dueAtMs", System.currentTimeMillis() + 10L * 86400_000L);
        assignments.add(new FacultyRecord("assign-2", a2));

        Map<String, Object> s1 = new HashMap<>();
        s1.put("studentUid", "stu-34");
        s1.put("studentName", "Neal Aringale");
        s1.put("rollNumber", 34L);
        s1.put("content", "Implemented singly and doubly linked lists with O(1) tail insertion.");
        debugSubmissions.put("assign-1", new ArrayList<>(Collections.singletonList(new FacultyRecord("stu-34", s1))));

        Map<String, Object> r1 = new HashMap<>();
        r1.put("title", "Trees & Traversal Notes");
        r1.put("description", "Lecture slides + solved examples");
        r1.put("url", "https://developer.android.com");
        debugResources.add(new FacultyRecord("res-1", r1));
    }

    private FacultyRecord makeSession(String id, String date, String start, String end,
                                      String subject, String code, String div, String batch,
                                      String room, String kind) {
        Map<String, Object> m = new HashMap<>();
        m.put("sessionDate", date);
        m.put("startsAt", start);
        m.put("endsAt", end);
        m.put("subject", subject);
        m.put("subjectCode", code);
        m.put("divisionId", div);
        m.put("batchId", batch);
        m.put("room", room);
        m.put("kind", kind);
        return new FacultyRecord(id, m);
    }

    private FacultyRecord makeFeedback(String id, String date, String subject, String div, String batch,
                                       int count, double q1, double q2, double q3, double q4, double q5,
                                       List<Integer> d1, List<Integer> d2, List<Integer> d3,
                                       List<Integer> d4, List<Integer> d5) {
        Map<String, Object> m = new HashMap<>();
        m.put("sessionDate", date);
        m.put("subject", subject);
        m.put("divisionId", div);
        m.put("batchId", batch);
        m.put("responseCount", (long) count);
        m.put("q1Average", q1);
        m.put("q2Average", q2);
        m.put("q3Average", q3);
        m.put("q4Average", q4);
        m.put("q5Average", q5);
        m.put("q1Distribution", d1);
        m.put("q2Distribution", d2);
        m.put("q3Distribution", d3);
        m.put("q4Distribution", d4);
        m.put("q5Distribution", d5);
        return new FacultyRecord(id, m);
    }

    // -------------------------------------------------------------------------
    // Shell, Header & Bottom Navigation
    // -------------------------------------------------------------------------

    private void renderWorkspace() {
        LinearLayout shell = column();
        shell.setBackgroundColor(theme.bg);

        LinearLayout header = row(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(12), dp(16), dp(12));
        header.setBackgroundColor(theme.bg);

        if (!subPage.isEmpty()) {
            ImageView back = iconButton(R.drawable.ic_back, theme.ink, "Back");
            back.setOnClickListener(v -> {
                haptic(v);
                handleInternalBack();
            });
            header.addView(back, params(dp(48), dp(48)));
        }

        LinearLayout heading = column();
        if (!subPage.isEmpty()) heading.setPadding(dp(6), 0, dp(8), 0);
        else heading.setPadding(dp(4), 0, dp(8), 0);

        pageSubtitle = text(headerSubtitle(), 10, theme.accent, true);
        pageSubtitle.setLetterSpacing(0.10f);
        heading.addView(pageSubtitle);

        pageTitle = text(headerTitle(), 22, theme.ink, true);
        pageTitle.setLetterSpacing(-0.02f);
        pageTitle.setMaxLines(1);
        pageTitle.setEllipsize(TextUtils.TruncateAt.END);
        addTop(heading, pageTitle, 2);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));

        View trailingAction = buildHeaderTrailingAction();
        if (trailingAction != null) {
            header.addView(trailingAction, params(dp(48), dp(48)));
        }
        shell.addView(header);

        View topDivider = new View(this);
        topDivider.setBackgroundColor(theme.border);
        shell.addView(topDivider, params(-1, 1));

        FrameLayout host = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);

        content = column();
        content.setPadding(dp(16), dp(14), dp(16), dp(28));
        scroll.addView(content);
        host.addView(scroll);
        shell.addView(host, new LinearLayout.LayoutParams(-1, 0, 1f));

        if (subPage.isEmpty()) {
            View navDivider = new View(this);
            navDivider.setBackgroundColor(theme.border);
            shell.addView(navDivider, params(-1, 1));

            LinearLayout bottomNav = row(Gravity.CENTER_VERTICAL);
            bottomNav.setBackgroundColor(theme.surface);
            bottomNav.setPadding(dp(8), dp(6), dp(8), dp(8));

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

                LinearLayout item = column();
                item.setGravity(Gravity.CENTER);
                item.setPadding(dp(4), dp(6), dp(4), dp(6));
                item.setMinimumHeight(dp(52));
                item.setBackground(selected
                        ? theme.interactiveRounded(this, theme.accentBg, Color.TRANSPARENT, 14)
                        : theme.interactiveRounded(this, Color.TRANSPARENT, Color.TRANSPARENT, 14));

                ImageView icon = new ImageView(this);
                icon.setImageDrawable(tintedDrawable(icons[i], selected ? theme.accent : theme.muted));
                item.addView(icon, params(dp(20), dp(20)));

                TextView label = text(tab, 10, selected ? theme.accent : theme.muted, selected);
                label.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.topMargin = dp(3);
                item.addView(label, lp);

                item.setClickable(true);
                item.setFocusable(true);
                item.setContentDescription(tab);
                item.setOnClickListener(v -> {
                    haptic(v);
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

        setContentView(shell);
        renderCurrentPage();
    }

    private String headerSubtitle() {
        String dept = testPreviewMode ? "CE · TEST" : repository.departmentId();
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
            ImageView add = iconButton(R.drawable.ic_plus, theme.accent, "New assignment");
            add.setOnClickListener(v -> { haptic(v); showCreateAssignmentDialog(); });
            return add;
        }
        if ("announcements".equals(subPage)) {
            ImageView add = iconButton(R.drawable.ic_plus, theme.accent, "Publish announcement");
            add.setOnClickListener(v -> { haptic(v); showAnnouncementDialog(); });
            return add;
        }
        if ("resources".equals(subPage)) {
            ImageView add = iconButton(R.drawable.ic_plus, theme.accent, "Add resource");
            add.setOnClickListener(v -> { haptic(v); showResourceDialog(); });
            return add;
        }
        if ("tasks".equals(subPage)) {
            ImageView add = iconButton(R.drawable.ic_plus, theme.accent, "Add task");
            add.setOnClickListener(v -> { haptic(v); addTaskDialog(); });
            return add;
        }
        if (subPage.isEmpty()) {
            ImageView refresh = iconButton(R.drawable.ic_refresh, theme.accent, "Refresh");
            refresh.setOnClickListener(v -> { haptic(v); refreshData(); });
            return refresh;
        }
        return null;
    }

    private void refreshData() {
        if (testPreviewMode) {
            renderCurrentPage();
            toast("Test workspace refreshed.");
            return;
        }
        if (!repository.hasSignedInUser()) {
            renderLogin("Session expired. Sign in again.");
            return;
        }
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
                                            assignments.clear();
                                            for (DocumentSnapshot d : items.getDocuments()) assignments.add(new FacultyRecord(d));
                                            renderCurrentPage();
                                        })
                                        .addOnFailureListener(error -> {
                                            assignments.clear();
                                            renderCurrentPage();
                                            toast(safeMessage(error));
                                        });
                            })
                            .addOnFailureListener(error -> {
                                feedbackSummaries.clear();
                                renderCurrentPage();
                                toast(safeMessage(error));
                            });
                })
                .addOnFailureListener(error -> toast(safeMessage(error)));
    }

    private void renderCurrentPage() {
        if (content == null) return;
        content.removeAllViews();
        if ("session".equals(subPage) && selectedSession != null) { renderSessionDetail(); return; }
        if ("student-detail".equals(subPage) && selectedStudent != null) { renderStudentProfile(); return; }
        if ("assignments".equals(subPage)) { renderAssignments(); return; }
        if ("assignment-detail".equals(subPage) && selectedAssignment != null) { renderAssignmentDetail(); return; }
        if ("announcements".equals(subPage)) { renderAnnouncements(); return; }
        if ("lesson-plan".equals(subPage) && selectedSession != null) { renderLessonPlan(); return; }
        if ("resources".equals(subPage)) { renderResources(); return; }
        if ("reports".equals(subPage)) { renderReports(); return; }
        if ("tasks".equals(subPage)) { renderTasks(); return; }

        switch (activeTab) {
            case "Classes": renderClasses(); break;
            case "Insights": renderInsights(); break;
            case "Tools": renderTools(); break;
            default: renderToday(); break;
        }
    }

    // -------------------------------------------------------------------------
    // Today Tab
    // -------------------------------------------------------------------------

    private void renderToday() {
        String full = testPreviewMode ? "Prof. Sharma" : repository.teacherName();
        String firstName = full.split("\\s+")[0];
        TextView greeting = text(greetingPrefix() + ", " + firstName, 26, theme.ink, true);
        greeting.setLetterSpacing(-0.02f);
        content.addView(greeting);

        TextView dateSub = text(LocalDate.now().format(shortDateFormat), 12, theme.muted, false);
        addTop(content, dateSub, 3);

        List<FacultyRecord> today = sessionsForDate(LocalDate.now().toString());
        double avgRating = averageFeedback();
        double avgPaceFit = averagePaceFit();

        LinearLayout kpis = row(Gravity.CENTER_VERTICAL);
        kpis.addView(kpiCard(String.valueOf(today.size()), "TODAY", theme.accent), kpiParams(false));
        kpis.addView(kpiCard(Double.isNaN(avgRating) ? "—" : String.format(Locale.ENGLISH, "%.1f", avgRating),
                "AVG RATING", theme.ink), kpiParams(true));
        kpis.addView(kpiCard(Double.isNaN(avgPaceFit) ? "—" : Math.round(avgPaceFit) + "%",
                "PACE FIT", theme.amber), kpiParams(true));
        addTop(content, kpis, 16);

        sectionHeader(content, "SCHEDULE", today.size() + (today.size() == 1 ? " class" : " classes"));
        if (today.isEmpty()) {
            emptyState(content, "No classes today", "Assigned sessions appear here.");
        } else {
            for (FacultyRecord session : today) addSessionCard(content, session);
        }

        if (!feedbackSummaries.isEmpty()) {
            sectionHeader(content, "RECENT FEEDBACK", "Anonymous");
            int shown = 0;
            for (FacultyRecord summary : latestSummaries(2)) {
                addCompactInsightCard(content, summary, true);
                if (++shown >= 2) break;
            }
        }
    }

    // -------------------------------------------------------------------------
    // Classes Tab
    // -------------------------------------------------------------------------

    private void renderClasses() {
        if (sessions.isEmpty()) {
            emptyState(content, "No assigned classes", "Sessions published to your account appear here.");
            return;
        }

        List<String> divisions = new ArrayList<>();
        divisions.add("ALL");
        Set<String> seen = new HashSet<>();
        for (FacultyRecord s : sessions) {
            String div = safe(s.getString("divisionId"));
            if (!div.isEmpty() && seen.add(div)) divisions.add(div);
        }
        if (divisions.size() > 2) {
            addFilterChips(content, divisions, classFilter, chosen -> {
                classFilter = chosen;
                renderCurrentPage();
            });
        }

        List<FacultyRecord> filtered = new ArrayList<>();
        for (FacultyRecord s : sessions) {
            if ("ALL".equals(classFilter) || classFilter.equals(safe(s.getString("divisionId")))) {
                filtered.add(s);
            }
        }

        sectionHeader(content, "SESSIONS", filtered.size() + " assigned");
        for (FacultyRecord session : filtered) addSessionCard(content, session);
    }

    // -------------------------------------------------------------------------
    // Session Workspace (Roster + One-Tap Attendance)
    // -------------------------------------------------------------------------

    private void renderSessionDetail() {
        final FacultyRecord session = selectedSession;
        rosterLoaded = false;
        currentRoster.clear();
        currentSelfReports.clear();
        currentOfficialStatus.clear();

        LinearLayout actions = row(Gravity.CENTER_VERTICAL);
        TextView planBtn = button("Lesson Plan", false);
        TextView assignBtn = button("New Assignment", true);
        actions.addView(planBtn, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(48), 1f);
        p2.leftMargin = dp(8);
        actions.addView(assignBtn, p2);
        content.addView(actions);

        planBtn.setOnClickListener(v -> {
            haptic(v);
            subPage = "lesson-plan";
            renderWorkspace();
        });
        assignBtn.setOnClickListener(v -> {
            haptic(v);
            subPage = "assignments";
            renderWorkspace();
            showCreateAssignmentDialog();
        });

        LinearLayout rosterHost = column();
        addTop(content, rosterHost, 12);

        if (testPreviewMode) {
            String div = firstNonBlank(session.getString("divisionId"), "B");
            String batch = safe(session.getString("batchId"));
            String[] names = {"Aarav Kulkarni", "Diya Deshmukh", "Neal Aringale", "Riya Joshi", "Kabir Patil", "Ananya Nair"};
            int[] rolls = {12, 24, 34, 41, 52, 61};
            String[] selfs = {"PRESENT", "PRESENT", "PRESENT", "", "ABSENT", "PRESENT"};
            for (int i = 0; i < names.length; i++) {
                Map<String, Object> m = new HashMap<>();
                m.put("studentName", names[i]);
                m.put("rollNumber", (long) rolls[i]);
                m.put("divisionId", div);
                m.put("batchId", batch);
                String stuId = "stu-" + rolls[i];
                currentRoster.add(new FacultyRecord(stuId, m));
                if (!selfs[i].isEmpty()) {
                    Map<String, Object> sr = new HashMap<>();
                    sr.put("studentUid", stuId);
                    sr.put("status", selfs[i]);
                    currentSelfReports.put(stuId, new FacultyRecord(stuId, sr));
                }
            }
            Map<String, String> saved = debugAttendanceBySession.get(session.getId());
            if (saved != null) currentOfficialStatus.putAll(saved);
            rosterLoaded = true;
            renderRosterContent(rosterHost);
            return;
        }

        rosterHost.addView(text("Loading roster…", 12, theme.muted, false));

        repository.loadRoster(session.getId()).addOnSuccessListener(roster -> {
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
                        emptyState(rosterHost, "Attendance unavailable", safeMessage(error));
                    })).addOnFailureListener(error -> {
                        rosterHost.removeAllViews();
                        emptyState(rosterHost, "Student reports unavailable", safeMessage(error));
                    });
        }).addOnFailureListener(error -> {
            rosterHost.removeAllViews();
            emptyState(rosterHost, "Roster unavailable", safeMessage(error));
        });
    }

    private void renderRosterContent(LinearLayout rosterHost) {
        rosterHost.removeAllViews();
        if (!rosterLoaded || currentRoster.isEmpty()) {
            emptyState(rosterHost, "No roster provisioned", "Students appear once synced to this session.");
            return;
        }

        int present = 0;
        int marked = 0;
        for (FacultyRecord student : currentRoster) {
            String status = currentOfficialStatus.get(student.getId());
            if ("PRESENT".equals(status) || "LATE".equals(status)) present++;
            if (status != null && !status.isEmpty()) marked++;
        }

        LinearLayout kpis = row(Gravity.CENTER_VERTICAL);
        kpis.addView(kpiCard(String.valueOf(currentRoster.size()), "ENROLLED", theme.ink), kpiParams(false));
        kpis.addView(kpiCard(marked + "/" + currentRoster.size(), "MARKED", theme.amber), kpiParams(true));
        kpis.addView(kpiCard(TeacherAnalytics.attendancePercentage(present, currentRoster.size()) + "%",
                "PRESENT", theme.accent), kpiParams(true));
        rosterHost.addView(kpis);

        LinearLayout bar = row(Gravity.CENTER_VERTICAL);
        TextView markAll = pillButton("Mark all present", true);
        bar.addView(markAll, params(-2, dp(40)));
        markAll.setOnClickListener(v -> {
            haptic(v);
            markAllPresent(rosterHost);
        });
        addTop(rosterHost, bar, 12);

        List<String> filters = Arrays.asList("ALL", "UNMARKED", "PRESENT", "ABSENT");
        addFilterChips(rosterHost, filters, rosterFilter, chosen -> {
            rosterFilter = chosen;
            renderRosterContent(rosterHost);
        });

        for (FacultyRecord student : currentRoster) {
            String uid = student.getId();
            String official = currentOfficialStatus.getOrDefault(uid, "");
            if ("UNMARKED".equals(rosterFilter) && !official.isEmpty()) continue;
            if ("PRESENT".equals(rosterFilter) && !"PRESENT".equals(official) && !"LATE".equals(official)) continue;
            if ("ABSENT".equals(rosterFilter) && !"ABSENT".equals(official)) continue;

            String name = firstNonBlank(student.getString("studentName"), student.getString("name"), "Student");
            Long rollLong = student.getLong("rollNumber");
            int roll = rollLong == null ? 0 : rollLong.intValue();
            FacultyRecord selfDoc = currentSelfReports.get(uid);
            String selfStatus = selfDoc == null ? "" : safe(selfDoc.getString("status"));

            LinearLayout rowCard = card();
            rowCard.setPadding(dp(14), dp(12), dp(10), dp(12));

            LinearLayout top = row(Gravity.CENTER_VERTICAL);
            LinearLayout nameCol = column();
            TextView titleView = text((roll > 0 ? roll + " · " : "") + name, 14, theme.ink, true);
            nameCol.addView(titleView);
            if (!selfStatus.isEmpty()) {
                addTop(nameCol, text("Self: " + selfStatus, 10, theme.muted, false), 2);
            }
            nameCol.setClickable(true);
            nameCol.setFocusable(true);
            nameCol.setOnClickListener(v -> {
                haptic(v);
                selectedStudent = student;
                subPage = "student-detail";
                renderWorkspace();
            });
            top.addView(nameCol, new LinearLayout.LayoutParams(0, -2, 1f));

            ImageView noteBtn = iconButton(R.drawable.ic_note, theme.muted, "Private note for " + name);
            noteBtn.setOnClickListener(v -> {
                haptic(v);
                showPrivateNote(student, name);
            });
            top.addView(noteBtn, params(dp(48), dp(48)));
            rowCard.addView(top);

            LinearLayout seg = row(Gravity.CENTER_VERTICAL);
            seg.setPadding(dp(3), dp(3), dp(3), dp(3));
            seg.setBackground(theme.rounded(this, theme.surfaceAlt, Color.TRANSPARENT, 10));

            String[] codes = {"PRESENT", "LATE", "ABSENT", "EXCUSED"};
            String[] shortLabels = {"Present", "Late", "Absent", "Excused"};
            for (int i = 0; i < codes.length; i++) {
                final String targetStatus = codes[i];
                final boolean active = targetStatus.equals(official);
                int activeFill = "ABSENT".equals(targetStatus) ? theme.danger
                        : ("LATE".equals(targetStatus) ? theme.amber : theme.accent);
                int activeText = "LATE".equals(targetStatus) ? 0xFF141715 : Color.WHITE;

                TextView segItem = text(shortLabels[i], 11, active ? activeText : theme.muted, active);
                segItem.setGravity(Gravity.CENTER);
                segItem.setMinimumHeight(dp(40));
                segItem.setBackground(active
                        ? theme.rounded(this, activeFill, Color.TRANSPARENT, 8)
                        : theme.interactiveRounded(this, Color.TRANSPARENT, Color.TRANSPARENT, 8));
                segItem.setClickable(true);
                segItem.setFocusable(true);
                segItem.setOnClickListener(v -> {
                    haptic(v);
                    saveAttendanceOptimistic(student, name, roll, targetStatus, rosterHost);
                });
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(40), 1f);
                if (i > 0) sp.leftMargin = dp(3);
                seg.addView(segItem, sp);
            }
            addTop(rowCard, seg, 8);
            addTop(rosterHost, rowCard, 8);
        }
    }

    private void saveAttendanceOptimistic(FacultyRecord student, String name, int roll,
                                          String newStatus, LinearLayout rosterHost) {
        final String uid = student.getId();
        final String previous = currentOfficialStatus.get(uid);
        currentOfficialStatus.put(uid, newStatus);
        if (testPreviewMode) {
            debugAttendanceBySession
                    .computeIfAbsent(selectedSession.getId(), k -> new HashMap<>())
                    .put(uid, newStatus);
            renderRosterContent(rosterHost);
            return;
        }
        renderRosterContent(rosterHost);

        repository.markOfficialAttendance(
                selectedSession.getId(), uid, name, roll,
                safe(student.getString("divisionId")), safe(student.getString("batchId")),
                newStatus, "")
                .addOnFailureListener(error -> {
                    if (previous == null) currentOfficialStatus.remove(uid);
                    else currentOfficialStatus.put(uid, previous);
                    renderRosterContent(rosterHost);
                    toast(safeMessage(error));
                });
    }

    private void markAllPresent(LinearLayout rosterHost) {
        if (currentRoster.isEmpty()) return;
        int updated = 0;
        for (FacultyRecord student : currentRoster) {
            String uid = student.getId();
            String cur = currentOfficialStatus.get(uid);
            if (cur == null || cur.isEmpty()) {
                String name = firstNonBlank(student.getString("studentName"), student.getString("name"), "Student");
                Long rollLong = student.getLong("rollNumber");
                int roll = rollLong == null ? 0 : rollLong.intValue();
                currentOfficialStatus.put(uid, "PRESENT");
                if (testPreviewMode) {
                    debugAttendanceBySession
                            .computeIfAbsent(selectedSession.getId(), k -> new HashMap<>())
                            .put(uid, "PRESENT");
                } else {
                    repository.markOfficialAttendance(
                            selectedSession.getId(), uid, name, roll,
                            safe(student.getString("divisionId")), safe(student.getString("batchId")),
                            "PRESENT", "");
                }
                updated++;
            }
        }
        if (updated == 0) {
            toast("All students already marked.");
        } else {
            renderRosterContent(rosterHost);
            toast("Marked " + updated + " students present.");
        }
    }

    // -------------------------------------------------------------------------
    // Student Profile
    // -------------------------------------------------------------------------

    private void renderStudentProfile() {
        FacultyRecord student = selectedStudent;
        String uid = student.getId();
        Long rollValue = student.getLong("rollNumber");
        int roll = rollValue == null ? 0 : rollValue.intValue();
        String meta = (roll > 0 ? "Roll " + roll + " · " : "")
                + safe(student.getString("divisionId"))
                + (safe(student.getString("batchId")).isEmpty() ? "" : " / " + safe(student.getString("batchId")));
        content.addView(text(meta, 12, theme.muted, false));

        LinearLayout host = column();
        addTop(content, host, 14);

        if (testPreviewMode) {
            int present = 4, late = 1, absent = 0, excused = 0;
            int pct = TeacherAnalytics.attendancePercentage(present + late, present + late + absent);
            LinearLayout kpis = row(Gravity.CENTER_VERTICAL);
            kpis.addView(kpiCard(pct + "%", "VERIFIED", theme.accent), kpiParams(false));
            kpis.addView(kpiCard("5", "FACULTY", theme.ink), kpiParams(true));
            kpis.addView(kpiCard("5", "SELF", theme.amber), kpiParams(true));
            host.addView(kpis);
            LinearLayout summaryCard = card();
            LinearLayout r = row(Gravity.CENTER_VERTICAL);
            r.addView(text("P 4 · L 1 · A 0 · E 0", 12, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(badge("ON TRACK", theme.accent, theme.accentBg));
            summaryCard.addView(r);
            addTop(host, summaryCard, 10);
            sectionHeader(host, "GRADES", assignments.size() + " assessments");
            emptyState(host, "No grades yet", "Graded work appears here.");
            return;
        }

        host.addView(text("Loading profile…", 12, theme.muted, false));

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

                            LinearLayout kpis = row(Gravity.CENTER_VERTICAL);
                            kpis.addView(kpiCard(marked == 0 ? "—" : pct + "%", "VERIFIED", theme.accent), kpiParams(false));
                            kpis.addView(kpiCard(String.valueOf(official.size()), "FACULTY", theme.ink), kpiParams(true));
                            kpis.addView(kpiCard(String.valueOf(selfReports.size()), "SELF", theme.amber), kpiParams(true));
                            host.addView(kpis);

                            if (marked > 0) {
                                String risk = TeacherAnalytics.attendanceRisk(pct);
                                int badgeColor = "HIGH".equals(risk) ? theme.danger
                                        : ("WATCH".equals(risk) ? theme.amber : theme.accent);
                                int badgeBg = "HIGH".equals(risk) ? theme.dangerBg
                                        : ("WATCH".equals(risk) ? theme.amberBg : theme.accentBg);
                                String riskText = "HIGH".equals(risk) ? "HIGH RISK"
                                        : ("WATCH".equals(risk) ? "WATCH" : "ON TRACK");

                                LinearLayout summaryCard = card();
                                LinearLayout r = row(Gravity.CENTER_VERTICAL);
                                r.addView(text("P " + present + " · L " + late + " · A " + absent + " · E " + excused,
                                        12, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
                                r.addView(badge(riskText, badgeColor, badgeBg));
                                summaryCard.addView(r);
                                addTop(host, summaryCard, 10);
                            }

                            sectionHeader(host, "GRADES", assignments.size() + " assessments");
                            LinearLayout gradesHost = column();
                            addTop(host, gradesHost, 6);
                            loadStudentGrades(uid, 0, new ArrayList<>(), gradesHost);
                        })
                        .addOnFailureListener(error -> {
                            host.removeAllViews();
                            emptyState(host, "Self-reports unavailable", safeMessage(error));
                        }))
                .addOnFailureListener(error -> {
                    host.removeAllViews();
                    emptyState(host, "Attendance unavailable", safeMessage(error));
                });
    }

    private void loadStudentGrades(String studentUid, int index,
                                   List<Double> percentages, LinearLayout host) {
        if (index >= assignments.size()) {
            if (percentages.isEmpty()) {
                emptyState(host, "No grades yet", "Graded work appears here.");
                return;
            }
            double avg = TeacherAnalytics.mean(percentages);
            LinearLayout avgCard = card();
            LinearLayout r = row(Gravity.CENTER_VERTICAL);
            r.addView(text("Average", 13, theme.muted, true), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(text(String.format(Locale.ENGLISH, "%.1f%% · %s", avg, TeacherAnalytics.gradeBand(avg)),
                    14, theme.accent, true));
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
                            LinearLayout row = card();
                            LinearLayout top = row(Gravity.CENTER_VERTICAL);
                            top.addView(text(firstNonBlank(assignment.getString("title"), "Assessment"),
                                    13, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
                            top.addView(text(String.format(Locale.ENGLISH, "%.1f / %.1f",
                                    ((Number) marks).doubleValue(), ((Number) max).doubleValue()),
                                    13, theme.accent, true));
                            row.addView(top);
                            String remarks = safe(grade.getString("remarks"));
                            if (!remarks.isEmpty()) addTop(row, text(remarks, 11, theme.muted, false), 4);
                            addTop(host, row, 8);
                        }
                    }
                    loadStudentGrades(studentUid, index + 1, percentages, host);
                })
                .addOnFailureListener(e -> loadStudentGrades(studentUid, index + 1, percentages, host));
    }

    // -------------------------------------------------------------------------
    // Insights Tab
    // -------------------------------------------------------------------------

    private void renderInsights() {
        if (feedbackSummaries.isEmpty()) {
            emptyState(content, "No insights yet", "Summaries appear once 5+ anonymous responses are submitted.");
            return;
        }

        double avg = averageFeedback();
        double avgPace = averagePaceFit();
        int totalResponses = 0;
        for (FacultyRecord s : feedbackSummaries) {
            Long c = s.getLong("responseCount");
            if (c != null) totalResponses += c.intValue();
        }

        LinearLayout kpis = row(Gravity.CENTER_VERTICAL);
        kpis.addView(kpiCard(Double.isNaN(avg) ? "—" : String.format(Locale.ENGLISH, "%.1f", avg), "OVERALL", theme.accent), kpiParams(false));
        kpis.addView(kpiCard(Double.isNaN(avgPace) ? "—" : Math.round(avgPace) + "%", "PACE FIT", theme.amber), kpiParams(true));
        kpis.addView(kpiCard(String.valueOf(totalResponses), "RESPONSES", theme.ink), kpiParams(true));
        content.addView(kpis);

        List<FacultyRecord> trend = latestSummaries(10);
        sectionHeader(content, "TREND", "Q1 avg");
        LinearLayout chartCard = card();
        chartCard.addView(new FacultyCharts.TrendChart(this, theme, trend));
        addTop(content, chartCard, 8);

        sectionHeader(content, "LECTURE BREAKDOWN", feedbackSummaries.size() + " sessions");
        for (FacultyRecord summary : latestSummaries(feedbackSummaries.size())) {
            addCompactInsightCard(content, summary, false);
            addDistributionCard(content, summary);
        }
    }

    private void addCompactInsightCard(LinearLayout parent, FacultyRecord summary, boolean linkToInsights) {
        LinearLayout card = card();
        LinearLayout top = row(Gravity.CENTER_VERTICAL);
        top.addView(text(firstNonBlank(summary.getString("subject"), "Lecture"), 15, theme.ink, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        double q1 = decimal(summary.get("q1Average"));
        top.addView(badge(score(q1) + " / 5", theme.accent, theme.accentBg));
        card.addView(top);

        String sub = safe(summary.getString("sessionDate"))
                + (safe(summary.getString("divisionId")).isEmpty() ? "" : " · Div " + summary.getString("divisionId"))
                + (safe(summary.getString("batchId")).isEmpty() ? "" : " / " + summary.getString("batchId"));
        addTop(card, text(sub, 11, theme.muted, false), 4);

        int count = summary.getLong("responseCount") == null ? 0 : summary.getLong("responseCount").intValue();
        int fit = TeacherAnalytics.paceFitIndex(decimal(summary.get("q4Average")));

        LinearLayout pills = row(Gravity.CENTER_VERTICAL);
        pills.addView(badge("Clarity " + score(decimal(summary.get("q2Average"))), theme.ink, theme.surfaceAlt));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(-2, -2);
        p2.leftMargin = dp(6);
        pills.addView(badge("Pace " + (fit < 0 ? "—" : fit + "%"), theme.amber, theme.amberBg), p2);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(-2, -2);
        p3.leftMargin = dp(6);
        pills.addView(badge(count + " resp", theme.muted, theme.surfaceAlt), p3);
        addTop(card, pills, 10);

        if (linkToInsights) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setBackground(theme.interactiveRounded(this, theme.surface, theme.border, 16));
            card.setOnClickListener(v -> {
                haptic(v);
                activeTab = "Insights";
                renderWorkspace();
            });
        }
        addTop(parent, card, 8);
    }

    private void addDistributionCard(LinearLayout parent, FacultyRecord summary) {
        LinearLayout card = card();
        String[] questions = {"Effectiveness", "Clarity", "Understanding", "Pace (3 = Ideal)", "Interaction"};
        String[] keys = {"q1Distribution", "q2Distribution", "q3Distribution", "q4Distribution", "q5Distribution"};
        for (int i = 0; i < keys.length; i++) {
            List<Integer> values = intList(summary.get(keys[i]));
            LinearLayout qRow = row(Gravity.CENTER_VERTICAL);
            qRow.addView(text(questions[i], 11, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
            addTop(card, qRow, i == 0 ? 0 : 10);
            addTop(card, new FacultyCharts.DistributionChart(this, theme, values, i == 3), 4);
        }
        addTop(parent, card, 8);
    }

    // -------------------------------------------------------------------------
    // Tools Tab
    // -------------------------------------------------------------------------

    private void renderTools() {
        sectionHeader(content, "WORKSPACE", "");

        String[][] items = {
                {"Assignments", assignments.size() + " active", "assignments"},
                {"Announcements", "Class notices", "announcements"},
                {"Lesson Plan", "Notes & topics", "lesson-plan"},
                {"Resources", "Shared links", "resources"},
                {"Reports", "Export CSV", "reports"},
                {"Tasks", "Reminders", "tasks"}
        };

        for (int i = 0; i < items.length; i += 2) {
            LinearLayout gridRow = row(Gravity.CENTER_VERTICAL);
            gridRow.addView(bentoToolCard(items[i][0], items[i][1], items[i][2]),
                    new LinearLayout.LayoutParams(0, dp(96), 1f));
            LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(0, dp(96), 1f);
            rightParams.leftMargin = dp(10);
            gridRow.addView(bentoToolCard(items[i + 1][0], items[i + 1][1], items[i + 1][2]), rightParams);
            addTop(content, gridRow, i == 0 ? 6 : 10);
        }

        sectionHeader(content, "APPEARANCE", "");
        LinearLayout themeCard = card();
        LinearLayout seg = row(Gravity.CENTER_VERTICAL);
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        seg.setBackground(theme.rounded(this, theme.surfaceAlt, Color.TRANSPARENT, 10));
        String[] modes = {"system", "light", "dark"};
        String[] labels = {"System", "Light", "Dark"};
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i];
            boolean selected = mode.equals(themeMode);
            TextView item = text(labels[i], 12, selected ? theme.onAccent : theme.muted, selected);
            item.setGravity(Gravity.CENTER);
            item.setMinimumHeight(dp(42));
            item.setBackground(selected
                    ? theme.rounded(this, theme.accent, Color.TRANSPARENT, 8)
                    : theme.interactiveRounded(this, Color.TRANSPARENT, Color.TRANSPARENT, 8));
            item.setClickable(true);
            item.setFocusable(true);
            item.setOnClickListener(v -> {
                haptic(v);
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
        addTop(content, themeCard, 6);

        sectionHeader(content, "ACCOUNT", "");
        LinearLayout account = card();
        account.addView(text(testPreviewMode ? "Prof. Sharma (Test Preview)" : repository.teacherName(),
                15, theme.ink, true));
        addTop(account, text(testPreviewMode ? DEBUG_TEST_EMAIL : repository.currentEmail(),
                12, theme.muted, false), 3);
        TextView signOut = button("Sign out", false);
        addTop(account, signOut, 14);
        signOut.setOnClickListener(v -> {
            haptic(v);
            testPreviewMode = false;
            repository.signOut();
            sessions.clear();
            feedbackSummaries.clear();
            assignments.clear();
            activeTab = "Today";
            subPage = "";
            renderLogin("");
        });
        addTop(content, account, 6);
    }

    private LinearLayout bentoToolCard(String title, String subtitle, String target) {
        LinearLayout card = column();
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(theme.interactiveRounded(this, theme.surface, theme.border, 16));
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout top = row(Gravity.CENTER_VERTICAL);
        top.addView(text(title, 15, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(tintedDrawable(R.drawable.ic_chevron_right, theme.muted));
        top.addView(chevron, params(dp(16), dp(16)));
        card.addView(top);
        addTop(card, text(subtitle, 11, theme.muted, false), 4);

        card.setOnClickListener(v -> {
            haptic(v);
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
            emptyState(content, "No assignments yet", "Tap + above to create one.");
            return;
        }
        for (FacultyRecord item : assignments) {
            LinearLayout card = card();
            card.setBackground(theme.interactiveRounded(this, theme.surface, theme.border, 16));
            card.setClickable(true);
            card.setFocusable(true);

            LinearLayout top = row(Gravity.CENTER_VERTICAL);
            top.addView(text(firstNonBlank(item.getString("title"), "Assignment"), 15, theme.ink, true),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            top.addView(badge(number(item.getDouble("maximumMarks")) + " pts", theme.accent, theme.accentBg));
            card.addView(top);

            addTop(card, text(firstNonBlank(item.getString("type"), "Assignment")
                    + " · " + firstNonBlank(item.getString("subject"), "Class")
                    + " · Due " + dateLabel(item.getLong("dueAtMs")), 11, theme.muted, false), 5);
            card.setOnClickListener(v -> {
                haptic(v);
                selectedAssignment = item;
                subPage = "assignment-detail";
                renderWorkspace();
            });
            addTop(content, card, 8);
        }
    }

    private void showCreateAssignmentDialog() {
        if (sessions.isEmpty()) {
            toast("No assigned class.");
            return;
        }
        LinearLayout form = dialogForm();
        EditText title = input("Title", InputType.TYPE_CLASS_TEXT);
        EditText description = input("Instructions", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        description.setSingleLine(false);
        description.setMinLines(3);
        description.setGravity(Gravity.TOP | Gravity.START);
        EditText marks = input("Max marks (e.g. 25)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText due = input("Due date", InputType.TYPE_NULL);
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
        Spinner type = spinner(new String[]{"Assignment", "Quiz", "Unit test", "Practical", "Project", "Other"});

        form.addView(microLabel("TITLE"));
        addTop(form, title, 4);
        addTop(form, microLabel("INSTRUCTIONS"), 10);
        addTop(form, description, 4);
        addTop(form, microLabel("CLASS"), 10);
        addTop(form, session, 4);
        addTop(form, microLabel("TYPE"), 10);
        addTop(form, type, 4);
        addTop(form, microLabel("MAX MARKS"), 10);
        addTop(form, marks, 4);
        addTop(form, microLabel("DUE DATE"), 10);
        addTop(form, due, 4);

        new AlertDialog.Builder(this).setTitle("New assignment")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Publish", (dialog, which) -> {
                    String titleValue = title.getText().toString().trim();
                    double max;
                    try { max = Double.parseDouble(marks.getText().toString().trim()); }
                    catch (Exception e) { toast("Enter valid marks."); return; }
                    if (titleValue.isEmpty() || max <= 0 || max > 10000) {
                        toast("Enter a title and valid marks.");
                        return;
                    }
                    FacultyRecord chosenSession = sessions.get(session.getSelectedItemPosition());
                    if (testPreviewMode || chosenSession.snapshot == null) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("title", titleValue);
                        m.put("type", type.getSelectedItem().toString());
                        m.put("subject", firstNonBlank(chosenSession.getString("subject"), "Class"));
                        m.put("maximumMarks", max);
                        m.put("dueAtMs", dueAt[0]);
                        assignments.add(0, new FacultyRecord("assign-" + System.currentTimeMillis(), m));
                        toast("Published (test mode).");
                        renderCurrentPage();
                        return;
                    }
                    repository.createAssignment(chosenSession.snapshot,
                            titleValue, description.getText().toString(), dueAt[0], max,
                            type.getSelectedItem().toString())
                            .addOnSuccessListener(ref -> { toast("Published."); refreshData(); })
                            .addOnFailureListener(e -> toast(safeMessage(e)));
                }).show();
    }

    private void renderAssignmentDetail() {
        FacultyRecord item = selectedAssignment;
        content.addView(text(firstNonBlank(item.getString("subject"), "Class")
                + " · Max " + number(item.getDouble("maximumMarks")), 12, theme.muted, false));

        LinearLayout host = column();
        addTop(content, host, 12);

        if (testPreviewMode) {
            List<FacultyRecord> subs = debugSubmissions.getOrDefault(item.getId(), Collections.emptyList());
            renderSubmissionsList(host, item, subs);
            return;
        }

        host.addView(text("Loading submissions…", 12, theme.muted, false));

        repository.loadSubmissions(item.getId()).addOnSuccessListener(rows -> {
            List<FacultyRecord> list = new ArrayList<>();
            for (DocumentSnapshot d : rows.getDocuments()) list.add(new FacultyRecord(d));
            renderSubmissionsList(host, item, list);
        }).addOnFailureListener(error -> {
            host.removeAllViews();
            emptyState(host, "Submissions unavailable", safeMessage(error));
        });
    }

    private void renderSubmissionsList(LinearLayout host, FacultyRecord item, List<FacultyRecord> list) {
        host.removeAllViews();
        if (list.isEmpty()) {
            emptyState(host, "No submissions yet", "Student work appears here once submitted.");
            return;
        }
        for (FacultyRecord submission : list) {
            LinearLayout card = card();
            String name = firstNonBlank(submission.getString("studentName"), "Student");
            LinearLayout top = row(Gravity.CENTER_VERTICAL);
            top.addView(text(name, 14, theme.ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
            top.addView(text("Roll " + submission.get("rollNumber"), 11, theme.muted, false));
            card.addView(top);

            String response = safe(submission.getString("content"));
            if (!response.isEmpty()) {
                TextView work = text(response, 12, theme.muted, false);
                work.setMaxLines(5);
                addTop(card, work, 6);
            }
            TextView gradeBtn = button("Grade", true);
            addTop(card, gradeBtn, 10);
            gradeBtn.setOnClickListener(v -> { haptic(v); showGradeDialog(item, submission); });
            addTop(host, card, 8);
        }
    }

    private void showGradeDialog(FacultyRecord assignment, FacultyRecord submission) {
        LinearLayout form = dialogForm();
        EditText marks = input("Marks", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText remarks = input("Remarks (optional)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        remarks.setSingleLine(false);
        remarks.setMinLines(2);
        remarks.setGravity(Gravity.TOP | Gravity.START);
        form.addView(microLabel("MARKS"));
        addTop(form, marks, 4);
        addTop(form, microLabel("REMARKS"), 10);
        addTop(form, remarks, 4);

        double max = assignment.getDouble("maximumMarks") == null ? 0d : assignment.getDouble("maximumMarks");
        new AlertDialog.Builder(this)
                .setTitle("Grade " + firstNonBlank(submission.getString("studentName"), "student"))
                .setMessage("Max: " + number(max))
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    double score;
                    try { score = Double.parseDouble(marks.getText().toString().trim()); }
                    catch (Exception e) { toast("Enter valid marks."); return; }
                    if (score < 0 || score > max) { toast("Marks must be 0–" + number(max)); return; }
                    if (testPreviewMode) {
                        toast("Grade saved (test mode).");
                        return;
                    }
                    repository.saveGrade(assignment.getId(), submission.getString("studentUid"),
                            firstNonBlank(submission.getString("studentName"), "Student"),
                            submission.getLong("rollNumber") == null ? 0 : submission.getLong("rollNumber").intValue(),
                            score, max, remarks.getText().toString())
                            .addOnSuccessListener(u -> toast("Grade saved."))
                            .addOnFailureListener(e -> toast(safeMessage(e)));
                }).show();
    }

    private void renderAnnouncements() {
        if (sessions.isEmpty()) {
            emptyState(content, "No assigned classes", "Assign a class before publishing notices.");
            return;
        }
        TextView publish = button("Publish announcement", true);
        content.addView(publish);
        publish.setOnClickListener(v -> { haptic(v); showAnnouncementDialog(); });
        sectionHeader(content, "TARGET CLASSES", sessions.size() + " available");
        for (FacultyRecord session : sessions) addSessionCard(content, session);
    }

    private void showAnnouncementDialog() {
        if (sessions.isEmpty()) { toast("No assigned class."); return; }
        LinearLayout form = dialogForm();
        EditText title = input("Title", InputType.TYPE_CLASS_TEXT);
        EditText body = input("Message", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        body.setSingleLine(false);
        body.setMinLines(3);
        body.setGravity(Gravity.TOP | Gravity.START);
        Spinner session = sessionSpinner();
        Spinner priority = spinner(new String[]{"Normal", "Important", "Urgent"});

        form.addView(microLabel("TITLE"));
        addTop(form, title, 4);
        addTop(form, microLabel("MESSAGE"), 10);
        addTop(form, body, 4);
        addTop(form, microLabel("CLASS"), 10);
        addTop(form, session, 4);
        addTop(form, microLabel("PRIORITY"), 10);
        addTop(form, priority, 4);

        new AlertDialog.Builder(this).setTitle("Publish announcement")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Publish", (d, w) -> {
                    if (title.getText().toString().trim().isEmpty() || body.getText().toString().trim().isEmpty()) {
                        toast("Enter title and message.");
                        return;
                    }
                    FacultyRecord target = sessions.get(session.getSelectedItemPosition());
                    if (testPreviewMode || target.snapshot == null) {
                        toast("Published (test mode).");
                        return;
                    }
                    repository.publishAnnouncement(target.snapshot,
                            title.getText().toString(), body.getText().toString(),
                            priority.getSelectedItem().toString(), System.currentTimeMillis())
                            .addOnSuccessListener(u -> toast("Published."))
                            .addOnFailureListener(e -> toast(safeMessage(e)));
                }).show();
    }

    private void renderLessonPlan() {
        FacultyRecord session = selectedSession;
        content.addView(text(firstNonBlank(session.getString("subject"), "Class")
                + " · " + sessionMeta(session), 12, theme.muted, false));

        LinearLayout form = card();
        EditText objectives = multiInput("Learning objectives", 2);
        EditText topics = multiInput("Topics covered", 3);
        EditText homework = multiInput("Homework", 2);
        EditText notes = multiInput("Private teaching notes", 3);

        form.addView(microLabel("OBJECTIVES"));
        addTop(form, objectives, 4);
        addTop(form, microLabel("TOPICS"), 12);
        addTop(form, topics, 4);
        addTop(form, microLabel("HOMEWORK"), 12);
        addTop(form, homework, 4);
        addTop(form, microLabel("PRIVATE NOTES"), 12);
        addTop(form, notes, 4);
        addTop(content, form, 12);

        TextView save = button("Save lesson plan", true);
        addTop(content, save, 12);
        save.setOnClickListener(v -> {
            haptic(v);
            if (testPreviewMode || session.snapshot == null) {
                Map<String, String> plan = new HashMap<>();
                plan.put("objectives", objectives.getText().toString());
                plan.put("topicsCovered", topics.getText().toString());
                plan.put("homework", homework.getText().toString());
                plan.put("privateNotes", notes.getText().toString());
                debugLessonPlans.put(session.getId(), plan);
                toast("Saved (test mode).");
                return;
            }
            repository.saveLessonPlan(session.snapshot, objectives.getText().toString(),
                    topics.getText().toString(), homework.getText().toString(), notes.getText().toString())
                    .addOnSuccessListener(u -> toast("Saved."))
                    .addOnFailureListener(e -> toast(safeMessage(e)));
        });

        if (testPreviewMode) {
            Map<String, String> saved = debugLessonPlans.get(session.getId());
            if (saved != null) {
                objectives.setText(safe(saved.get("objectives")));
                topics.setText(safe(saved.get("topicsCovered")));
                homework.setText(safe(saved.get("homework")));
                notes.setText(safe(saved.get("privateNotes")));
            }
            return;
        }

        repository.lessonPlanReference(session.getId()).get().addOnSuccessListener(doc -> {
            objectives.setText(safe(doc.getString("objectives")));
            topics.setText(safe(doc.getString("topicsCovered")));
            homework.setText(safe(doc.getString("homework")));
            notes.setText(safe(doc.getString("privateNotes")));
        });
    }

    private void renderResources() {
        LinearLayout host = column();
        content.addView(host);

        if (testPreviewMode) {
            renderResourcesList(host, debugResources);
            return;
        }

        host.addView(text("Loading resources…", 12, theme.muted, false));

        repository.loadResources().addOnSuccessListener(items -> {
            List<FacultyRecord> list = new ArrayList<>();
            for (DocumentSnapshot d : items.getDocuments()) list.add(new FacultyRecord(d));
            renderResourcesList(host, list);
        }).addOnFailureListener(e -> {
            host.removeAllViews();
            emptyState(host, "Resources unavailable", safeMessage(e));
        });
    }

    private void renderResourcesList(LinearLayout host, List<FacultyRecord> list) {
        host.removeAllViews();
        if (list.isEmpty()) {
            emptyState(host, "No resources yet", "Tap + above to share a link.");
            return;
        }
        for (FacultyRecord item : list) {
            LinearLayout row = card();
            row.setBackground(theme.interactiveRounded(this, theme.surface, theme.border, 16));
            row.setClickable(true);
            row.setFocusable(true);
            row.addView(text(firstNonBlank(item.getString("title"), "Resource"), 14, theme.ink, true));
            String desc = safe(item.getString("description"));
            if (!desc.isEmpty()) addTop(row, text(desc, 11, theme.muted, false), 4);
            row.setOnClickListener(v -> {
                haptic(v);
                try {
                    String url = item.getString("url");
                    if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
                        toast("Invalid link.");
                        return;
                    }
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) { toast("Cannot open link."); }
            });
            addTop(host, row, 8);
        }
    }

    private void showResourceDialog() {
        if (sessions.isEmpty()) { toast("No assigned class."); return; }
        LinearLayout form = dialogForm();
        EditText title = input("Title", InputType.TYPE_CLASS_TEXT);
        EditText description = input("Short note (optional)", InputType.TYPE_CLASS_TEXT);
        EditText url = input("https://...", InputType.TYPE_TEXT_VARIATION_URI);
        Spinner session = sessionSpinner();

        form.addView(microLabel("TITLE"));
        addTop(form, title, 4);
        addTop(form, microLabel("NOTE"), 10);
        addTop(form, description, 4);
        addTop(form, microLabel("URL"), 10);
        addTop(form, url, 4);
        addTop(form, microLabel("CLASS"), 10);
        addTop(form, session, 4);

        new AlertDialog.Builder(this).setTitle("Share resource")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String link = url.getText().toString().trim();
                    if (!link.startsWith("https://") && !link.startsWith("http://")) {
                        toast("Enter a valid http/https URL.");
                        return;
                    }
                    FacultyRecord target = sessions.get(session.getSelectedItemPosition());
                    if (testPreviewMode || target.snapshot == null) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("title", firstNonBlank(title.getText().toString(), "Resource"));
                        m.put("description", description.getText().toString().trim());
                        m.put("url", link);
                        debugResources.add(0, new FacultyRecord("res-" + System.currentTimeMillis(), m));
                        toast("Saved (test mode).");
                        renderCurrentPage();
                        return;
                    }
                    repository.addResource(target.snapshot,
                            title.getText().toString(), description.getText().toString(), link)
                            .addOnSuccessListener(ref -> { toast("Saved."); renderCurrentPage(); })
                            .addOnFailureListener(e -> toast(safeMessage(e)));
                }).show();
    }

    private void renderReports() {
        LinearLayout kpis = row(Gravity.CENTER_VERTICAL);
        kpis.addView(kpiCard(String.valueOf(sessions.size()), "SESSIONS", theme.ink), kpiParams(false));
        kpis.addView(kpiCard(String.valueOf(feedbackSummaries.size()), "SUMMARIES", theme.accent), kpiParams(true));
        content.addView(kpis);

        TextView export = button("Export CSV", true);
        addTop(content, export, 16);
        export.setOnClickListener(v -> { haptic(v); shareCsv(); });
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
            emptyState(content, "No tasks", "Tap + above to add a reminder.");
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            final int index = i;
            LinearLayout rowCard = card();
            rowCard.setBackground(theme.interactiveRounded(this, theme.surface, theme.border, 14));
            LinearLayout r = row(Gravity.CENTER_VERTICAL);
            r.addView(text(list.get(i), 14, theme.ink, false), new LinearLayout.LayoutParams(0, -2, 1f));
            ImageView done = iconButton(R.drawable.ic_check, theme.accent, "Complete task");
            done.setOnClickListener(v -> {
                haptic(v);
                list.remove(index);
                preferences.edit().putString(KEY_TASKS, TextUtils.join("\n", list)).apply();
                renderCurrentPage();
            });
            r.addView(done, params(dp(48), dp(48)));
            rowCard.addView(r);
            addTop(content, rowCard, 8);
        }
    }

    private void addTaskDialog() {
        EditText input = input("Reminder", InputType.TYPE_CLASS_TEXT);
        LinearLayout form = dialogForm();
        form.addView(input);
        new AlertDialog.Builder(this).setTitle("New reminder")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", (d, w) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) return;
                    String old = preferences.getString(KEY_TASKS, "");
                    preferences.edit().putString(KEY_TASKS, old.isEmpty() ? value : old + "\n" + value).apply();
                    renderCurrentPage();
                }).show();
    }

    private void showPrivateNote(FacultyRecord student, String studentName) {
        EditText note = multiInput("Private note", 3);
        LinearLayout form = dialogForm();
        form.addView(note);
        new AlertDialog.Builder(this).setTitle("Note · " + studentName)
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String value = note.getText().toString().trim();
                    if (value.isEmpty()) return;
                    if (testPreviewMode) {
                        toast("Note saved (test mode).");
                        return;
                    }
                    repository.savePrivateStudentNote(student.getId(), studentName, selectedSession.getId(), value)
                            .addOnSuccessListener(u -> toast("Note saved."))
                            .addOnFailureListener(e -> toast(safeMessage(e)));
                }).show();
    }

    // -------------------------------------------------------------------------
    // Reusable Components
    // -------------------------------------------------------------------------

    private void addSessionCard(LinearLayout parent, FacultyRecord session) {
        LinearLayout card = card();
        card.setBackground(theme.interactiveRounded(this, theme.surface, theme.border, 16));
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout top = row(Gravity.CENTER_VERTICAL);
        String start = formatTime(safe(session.getString("startsAt")));
        String end = formatTime(safe(session.getString("endsAt")));
        top.addView(text(start + (end.isEmpty() ? "" : " – " + end), 12, theme.accent, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        String kind = safe(session.getString("kind"));
        if (!kind.isEmpty()) {
            top.addView(badge(kind.toUpperCase(Locale.ENGLISH), theme.amber, theme.amberBg));
        }
        card.addView(top);

        addTop(card, text(firstNonBlank(session.getString("subject"), "Class"), 16, theme.ink, true), 6);

        LinearLayout bottom = row(Gravity.CENTER_VERTICAL);
        bottom.addView(text(sessionMeta(session), 11, theme.muted, false),
                new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(tintedDrawable(R.drawable.ic_chevron_right, theme.muted));
        bottom.addView(chevron, params(dp(16), dp(16)));
        addTop(card, bottom, 6);

        card.setOnClickListener(v -> {
            haptic(v);
            selectedSession = session;
            subPage = "session";
            renderWorkspace();
        });
        addTop(parent, card, 8);
    }

    private void addFilterChips(LinearLayout parent, List<String> options,
                                String selected, java.util.function.Consumer<String> onSelect) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = row(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < options.size(); i++) {
            final String opt = options.get(i);
            boolean active = opt.equals(selected);
            TextView chip = text(opt, 11, active ? theme.onAccent : theme.muted, true);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setMinimumHeight(dp(40));
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(active
                    ? theme.rounded(this, theme.accent, Color.TRANSPARENT, 99)
                    : theme.interactiveRounded(this, theme.surface, theme.border, 99));
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> { haptic(v); onSelect.accept(opt); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(40));
            if (i > 0) lp.leftMargin = dp(8);
            strip.addView(chip, lp);
        }
        scroll.addView(strip);
        addTop(parent, scroll, 10);
    }

    private LinearLayout kpiCard(String value, String label, int accentColor) {
        LinearLayout card = card();
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        TextView val = text(value, 22, accentColor, true);
        val.setLetterSpacing(-0.02f);
        card.addView(val);
        TextView lbl = text(label, 9, theme.muted, true);
        lbl.setLetterSpacing(0.08f);
        addTop(card, lbl, 4);
        return card;
    }

    private LinearLayout.LayoutParams kpiParams(boolean gapLeft) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        if (gapLeft) lp.leftMargin = dp(8);
        return lp;
    }

    private TextView badge(String label, int textColor, int bgColor) {
        TextView tv = text(label, 10, textColor, true);
        tv.setLetterSpacing(0.04f);
        tv.setPadding(dp(8), dp(4), dp(8), dp(4));
        tv.setBackground(theme.rounded(this, bgColor, Color.TRANSPARENT, 99));
        return tv;
    }

    private void sectionHeader(LinearLayout parent, String title, String trailing) {
        LinearLayout r = row(Gravity.CENTER_VERTICAL);
        TextView left = text(title, 10, theme.muted, true);
        left.setLetterSpacing(0.10f);
        r.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
        if (trailing != null && !trailing.isEmpty()) {
            r.addView(text(trailing, 10, theme.muted, false));
        }
        addTop(parent, r, 18);
    }

    private void emptyState(LinearLayout parent, String title, String subtitle) {
        LinearLayout card = column();
        card.setPadding(dp(18), dp(20), dp(18), dp(20));
        card.setBackground(theme.rounded(this, theme.surfaceAlt, Color.TRANSPARENT, 16));
        card.addView(text(title, 14, theme.ink, true));
        addTop(card, text(subtitle, 12, theme.muted, false), 4);
        addTop(parent, card, 8);
    }

    private LinearLayout card() {
        LinearLayout card = column();
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        card.setBackground(theme.rounded(this, theme.surface, theme.border, 16));
        return card;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row(int gravity) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(gravity);
        return layout;
    }

    private LinearLayout dialogForm() {
        LinearLayout form = column();
        form.setPadding(dp(16), dp(10), dp(16), dp(4));
        return form;
    }

    private TextView microLabel(String value) {
        TextView l = text(value, 10, theme.muted, true);
        l.setLetterSpacing(0.08f);
        return l;
    }

    private EditText input(String hint, int inputType) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setInputType(inputType);
        edit.setTextSize(14);
        edit.setTextColor(theme.ink);
        edit.setHintTextColor(theme.muted);
        edit.setHint(hint);
        edit.setMinimumHeight(dp(48));
        edit.setPadding(dp(14), dp(10), dp(14), dp(10));
        edit.setBackground(theme.rounded(this, theme.surfaceAlt, theme.border, 12));
        return edit;
    }

    private EditText multiInput(String hint, int minLines) {
        EditText edit = input(hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        edit.setSingleLine(false);
        edit.setMinLines(minLines);
        edit.setGravity(Gravity.TOP | Gravity.START);
        return edit;
    }

    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, values));
        spinner.setMinimumHeight(dp(48));
        spinner.setPadding(dp(10), 0, dp(10), 0);
        spinner.setBackground(theme.rounded(this, theme.surfaceAlt, theme.border, 12));
        return spinner;
    }

    private Spinner sessionSpinner() {
        String[] values = new String[sessions.size()];
        for (int i = 0; i < sessions.size(); i++) {
            FacultyRecord s = sessions.get(i);
            values[i] = firstNonBlank(s.getString("subject"), "Class") + " · " + sessionMeta(s);
        }
        return spinner(values);
    }

    private TextView button(String value, boolean primary) {
        TextView btn = text(value, 13, primary ? theme.onAccent : theme.accent, true);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(48));
        btn.setPadding(dp(16), dp(12), dp(16), dp(12));
        btn.setBackground(theme.interactiveRounded(this,
                primary ? theme.accent : theme.accentBg, Color.TRANSPARENT, 12));
        btn.setClickable(true);
        btn.setFocusable(true);
        return btn;
    }

    private TextView pillButton(String value, boolean primary) {
        TextView btn = text(value, 11, primary ? theme.onAccent : theme.accent, true);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(14), dp(8), dp(14), dp(8));
        btn.setBackground(theme.interactiveRounded(this,
                primary ? theme.accent : theme.accentBg, Color.TRANSPARENT, 99));
        btn.setClickable(true);
        btn.setFocusable(true);
        return btn;
    }

    private ImageView iconButton(int drawableRes, int tint, String contentDesc) {
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setImageDrawable(tintedDrawable(drawableRes, tint));
        view.setContentDescription(contentDesc);
        view.setBackground(theme.interactiveRounded(this, Color.TRANSPARENT, Color.TRANSPARENT, 99));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private Drawable tintedDrawable(int resId, int color) {
        Drawable d = getDrawable(resId);
        if (d != null) {
            d = d.mutate();
            d.setTint(color);
        }
        return d;
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(value == null ? "" : value);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setIncludeFontPadding(false);
        return tv;
    }

    private void haptic(View v) {
        if (v != null) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private LinearLayout.LayoutParams params(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    private void addTop(ViewGroup parent, View child, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(marginDp);
        parent.addView(child, lp);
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
        double total = 0d;
        int n = 0;
        for (FacultyRecord s : feedbackSummaries) {
            double v = decimal(s.get("q1Average"));
            if (!Double.isNaN(v)) { total += v; n++; }
        }
        return n == 0 ? Double.NaN : total / n;
    }

    private double averagePaceFit() {
        double total = 0d;
        int n = 0;
        for (FacultyRecord s : feedbackSummaries) {
            int fit = TeacherAnalytics.paceFitIndex(decimal(s.get("q4Average")));
            if (fit >= 0) { total += fit; n++; }
        }
        return n == 0 ? Double.NaN : total / n;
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
