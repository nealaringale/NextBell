package com.nealaringale.nextbelladmin;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * NextBell Faculty — separate teacher-facing application.
 * Institutional data is only shown after Firebase authentication and a
 * server-provisioned role=teacher membership check.
 */
public class TeacherActivity extends Activity {
    private static final String PREFS = "nextbell_faculty";
    private static final String KEY_INSTITUTION = "institution_id";
    private static final int BG = Color.rgb(241, 244, 238);
    private static final int SURFACE = Color.rgb(251, 252, 249);
    private static final int SURFACE_2 = Color.rgb(229, 235, 226);
    private static final int BORDER = Color.rgb(207, 216, 204);
    private static final int INK = Color.rgb(32, 43, 36);
    private static final int MUTED = Color.rgb(97, 112, 101);
    private static final int GREEN = Color.rgb(47, 104, 83);
    private static final int GREEN_BG = Color.rgb(222, 235, 225);
    private static final int COPPER = Color.rgb(181, 116, 73);

    private TeacherCloudRepository repository;
    private SharedPreferences preferences;
    private LinearLayout shell;
    private LinearLayout content;
    private LinearLayout bottomNav;
    private TextView pageTitle;
    private String institutionId = "NMIET";
    private String activeTab = "Today";
    private String subPage = "";
    private DocumentSnapshot selectedSession;
    private DocumentSnapshot selectedAssignment;
    private DocumentSnapshot selectedStudent;
    private final List<DocumentSnapshot> sessions = new ArrayList<>();
    private final List<DocumentSnapshot> feedbackSummaries = new ArrayList<>();
    private final List<DocumentSnapshot> assignments = new ArrayList<>();
    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private final DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        institutionId = preferences.getString(KEY_INSTITUTION, "NMIET");
        repository = new TeacherCloudRepository(this);
        if (repository.hasSignedInUser()) {
            verifyAndOpen();
        } else {
            renderLogin("");
        }
    }

    private void renderLogin(String message) {
        shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = column();
        page.setPadding(dp(24), dp(44), dp(24), dp(36));
        scroll.addView(page);

        TextView brand = text("NEXTBELL  /  FACULTY", 11, GREEN, true);
        brand.setLetterSpacing(0.16f);
        page.addView(brand);

        TextView title = text("Your teaching,\\none calm workspace.", 32, INK, true);
        title.setLineSpacing(0f, 1.08f);
        addTop(page, title, 12);
        TextView intro = text("Classes, students, attendance, assessment and anonymous learning insights — together.",
                14, MUTED, false);
        intro.setLineSpacing(dp(3), 1.15f);
        addTop(page, intro, 10);

        LinearLayout login = card();
        addTop(page, login, 28);
        login.addView(text("FACULTY SIGN IN", 10, GREEN, true));
        TextView note = text("Use the institutional email and password provided by your college. Faculty accounts are provisioned by an administrator.", 12, MUTED, false);
        note.setLineSpacing(dp(2), 1.15f);
        addTop(login, note, 8);

        Spinner college = spinner(new String[]{
                "Nutan Maharashtra Institute of Engineering and Technology (NMIET)",
                "Dr. D. Y. Patil Institute of Technology (DYPIT)"
        });
        college.setSelection("DYPIT".equals(institutionId) ? 1 : 0);
        addTop(login, label("INSTITUTION"), 16);
        login.addView(college, params(-1, dp(50)));

        EditText email = edit("Faculty email", false);
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        addTop(login, label("EMAIL ADDRESS"), 14);
        login.addView(email, params(-1, dp(52)));

        EditText password = edit("Password", false);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addTop(login, label("PASSWORD"), 14);
        login.addView(password, params(-1, dp(52)));

        TextView signIn = action("Sign in to Faculty", true);
        addTop(login, signIn, 18);
        signIn.setOnClickListener(v -> {
            String emailValue = email.getText().toString().trim();
            String passwordValue = password.getText().toString();
            if (emailValue.isEmpty() || passwordValue.isEmpty()) {
                toast("Enter your faculty email and password.");
                return;
            }
            institutionId = college.getSelectedItemPosition() == 1 ? "DYPIT" : "NMIET";
            preferences.edit().putString(KEY_INSTITUTION, institutionId).apply();
            if (!repository.isConfigured()) {
                toast("Firebase is not configured for the Faculty app. Register its Android package in Firebase first.");
                return;
            }
            signIn.setEnabled(false);
            signIn.setText("Signing in…");
            repository.signIn(institutionId, emailValue, passwordValue)
                    .addOnSuccessListener(result -> verifyAndOpen())
                    .addOnFailureListener(error -> {
                        signIn.setEnabled(true);
                        signIn.setText("Sign in to Faculty");
                        toast("Sign in failed: " + safeMessage(error));
                    });
        });

        if (message != null && !message.isEmpty()) {
            TextView status = text(message, 12, COPPER, true);
            addTop(page, status, 16);
        }
        TextView privacy = text("SECURE ACCESS  ·  ROLE VERIFIED  ·  RAW STUDENT FEEDBACK NEVER EXPOSED",
                9, MUTED, true);
        privacy.setLetterSpacing(0.07f);
        privacy.setGravity(Gravity.CENTER);
        addTop(page, privacy, 26);
        TextView config = text(repository.isConfigured()
                ? "Institutional access is checked after sign-in."
                : "Setup required: add a Firebase Android client for com.nealaringale.nextbelladmin. This is intentionally separate from the student app.",
                10, MUTED, false);
        config.setGravity(Gravity.CENTER);
        addTop(page, config, 10);

        shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(shell);
    }

    private void verifyAndOpen() {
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

    private void renderWorkspace() {
        shell = column();
        shell.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(14), dp(20), dp(12));
        LinearLayout heading = column();
        TextView brand = text("NEXTBELL  /  FACULTY", 9, GREEN, true);
        brand.setLetterSpacing(0.13f);
        heading.addView(brand);
        pageTitle = text(subPage.isEmpty() ? activeTab : subPage, 23, INK, true);
        addTop(heading, pageTitle, 3);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView refresh = text("↻", 24, GREEN, true);
        refresh.setGravity(Gravity.CENTER);
        refresh.setBackground(shape(GREEN_BG, Color.TRANSPARENT, 99));
        header.addView(refresh, params(dp(42), dp(42)));
        refresh.setOnClickListener(v -> refreshData());
        shell.addView(header);

        FrameLayout host = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        content = column();
        content.setPadding(dp(18), dp(6), dp(18), dp(28));
        scroll.addView(content);
        host.addView(scroll);
        shell.addView(host, new LinearLayout.LayoutParams(-1, 0, 1f));

        bottomNav = new LinearLayout(this);
        bottomNav.setPadding(dp(8), dp(6), dp(8), dp(8));
        bottomNav.setBackgroundColor(SURFACE);
        String[] tabs = {"Today", "Classes", "Students", "Insights", "More"};
        for (String tab : tabs) {
            TextView item = text(tab, 10, tab.equals(activeTab) && subPage.isEmpty() ? GREEN : MUTED, true);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(4), dp(10), dp(4), dp(10));
            item.setBackground(tab.equals(activeTab) && subPage.isEmpty()
                    ? shape(GREEN_BG, Color.TRANSPARENT, 13)
                    : shape(Color.TRANSPARENT, Color.TRANSPARENT, 13));
            bottomNav.addView(item, new LinearLayout.LayoutParams(0, dp(46), 1f));
            item.setOnClickListener(v -> {
                activeTab = tab;
                subPage = "";
                selectedSession = null;
                selectedAssignment = null;
                renderWorkspace();
            });
        }
        shell.addView(bottomNav);
        setContentView(shell);
        renderCurrentPage();
    }

    private void refreshData() {
        if (!repository.hasSignedInUser()) {
            renderLogin("Your session ended. Sign in again.");
            return;
        }
        repository.loadTeachingSessions()
                .addOnSuccessListener(snapshot -> {
                    sessions.clear();
                    sessions.addAll(snapshot.getDocuments());
                    sessions.sort(Comparator
                            .comparing((DocumentSnapshot d) -> safe(d.getString("sessionDate")))
                            .thenComparing(d -> safe(d.getString("startsAt"))));
                    repository.loadFeedbackSummaries()
                            .addOnSuccessListener(summaries -> {
                                feedbackSummaries.clear();
                                feedbackSummaries.addAll(summaries.getDocuments());
                                repository.loadAssignments()
                                        .addOnSuccessListener(items -> {
                                            assignments.clear();
                                            assignments.addAll(items.getDocuments());
                                            renderCurrentPage();
                                        })
                                        .addOnFailureListener(error -> {
                                            assignments.clear();
                                            renderCurrentPage();
                                            toast("Assignments unavailable: " + safeMessage(error));
                                        });
                            })
                            .addOnFailureListener(error -> {
                                feedbackSummaries.clear();
                                renderCurrentPage();
                                toast("Feedback insights unavailable: " + safeMessage(error));
                            });
                })
                .addOnFailureListener(error ->
                        toast("Could not load your teaching data: " + safeMessage(error)));
    }

    private void renderCurrentPage() {
        if (content == null) return;
        content.removeAllViews();
        if ("session".equals(subPage) && selectedSession != null) {
            renderSessionDetail();
            return;
        }
        if ("student-detail".equals(subPage) && selectedStudent != null) {
            renderStudentProfile();
            return;
        }
        if ("assignments".equals(subPage)) { renderAssignments(); return; }
        if ("assignment-detail".equals(subPage) && selectedAssignment != null) {
            renderAssignmentDetail(); return;
        }
        if ("announcements".equals(subPage)) { renderAnnouncements(); return; }
        if ("lesson-plan".equals(subPage) && selectedSession != null) {
            renderLessonPlan(); return;
        }
        if ("resources".equals(subPage)) { renderResources(); return; }
        if ("reports".equals(subPage)) { renderReports(); return; }
        if ("tasks".equals(subPage)) { renderTasks(); return; }

        switch (activeTab) {
            case "Classes": renderClasses(); break;
            case "Students": renderStudents(); break;
            case "Insights": renderInsights(); break;
            case "More": renderMore(); break;
            default: renderToday(); break;
        }
    }

    private void renderToday() {
        String firstName = repository.teacherName().split("\\s+")[0];
        TextView hello = text("Good day, " + firstName + ".", 27, INK, true);
        hello.setLineSpacing(0f, 1.04f);
        content.addView(hello);
        addTop(content, text(institutionId + "  ·  " + LocalDate.now().format(dateFormat)
                + "  ·  " + repository.departmentId(), 10, MUTED, false), 5);

        List<DocumentSnapshot> today = sessionsForDate(LocalDate.now().toString());
        int studentRecords = 0;
        for (DocumentSnapshot summary : feedbackSummaries) {
            studentRecords += Math.max(0, summary.getLong("responseCount") == null
                    ? 0 : summary.getLong("responseCount").intValue());
        }
        double feedbackAverage = averageFeedback();
        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        metrics.addView(metricCard(String.valueOf(today.size()), "TODAY'S CLASSES", GREEN),
                new LinearLayout.LayoutParams(0, dp(94), 1f));
        LinearLayout.LayoutParams metricGap = new LinearLayout.LayoutParams(0, dp(94), 1f);
        metricGap.leftMargin = dp(8);
        metrics.addView(metricCard(String.valueOf(studentRecords), "FEEDBACK RECEIVED", COPPER), metricGap);
        LinearLayout.LayoutParams metricGap2 = new LinearLayout.LayoutParams(0, dp(94), 1f);
        metricGap2.leftMargin = dp(8);
        metrics.addView(metricCard(Double.isNaN(feedbackAverage) ? "—"
                : String.format(Locale.ENGLISH, "%.1f", feedbackAverage), "AVG. TEACHING RATING", GREEN), metricGap2);
        addTop(content, metrics, 18);

        section(content, "YOUR TEACHING DAY",
                today.size() + " scheduled");
        if (today.isEmpty()) {
            empty(content, "No classes assigned today",
                    "Your institution has not published a teaching session for your account today. Ask the timetable administrator to assign your faculty UID to the official sessions.");
        } else {
            for (DocumentSnapshot session : today) addSessionCard(content, session);
        }

        section(content, "RECENT LEARNING SIGNALS", "Anonymous");
        if (feedbackSummaries.isEmpty()) {
            empty(content, "Insights appear after enough feedback",
                    "Feedback is hidden until a lecture has at least five responses. This protects students from being identified in small groups.");
        } else {
            int shown = 0;
            for (DocumentSnapshot summary : latestSummaries(3)) {
                addInsightCard(content, summary);
                if (++shown >= 3) break;
            }
        }
        addTop(content, action("Open teaching insights", false), 14);
        content.getChildAt(content.getChildCount() - 1).setOnClickListener(v -> {
            activeTab = "Insights"; subPage = ""; renderWorkspace();
        });
    }

    private void renderClasses() {
        section(content, "ASSIGNED TEACHING SESSIONS", sessions.size() + " total");
        if (sessions.isEmpty()) {
            empty(content, "No assigned sessions yet",
                    "Your faculty account is verified, but no session documents are assigned to your UID. The college timetable administrator must publish sessions with your teacherUid.");
            return;
        }
        for (DocumentSnapshot session : sessions) addSessionCard(content, session);
    }

    private void renderStudents() {
        section(content, "CHOOSE A CLASS", "Class-specific roster");
        if (sessions.isEmpty()) {
            empty(content, "Your class lists will appear here",
                    "No teaching sessions are assigned to this faculty account yet.");
            return;
        }
        TextView description = text("Open a class to view its provisioned student roster, student-reported attendance and teacher-verified attendance.", 12, MUTED, false);
        content.addView(description);
        for (DocumentSnapshot session : sessions) addSessionCard(content, session);
    }

    private void renderInsights() {
        TextView intro = text("Student feedback is anonymous and aggregated by lecture. No raw response, student name or individual comment is shown here.", 12, MUTED, false);
        intro.setLineSpacing(dp(2), 1.12f);
        content.addView(intro);
        List<DocumentSnapshot> trendSessions = latestSummaries(10);
        if (!trendSessions.isEmpty()) {
            section(content, "TEACHING EFFECTIVENESS TREND", "Recent lectures · Q1");
            content.addView(new FeedbackTrendChart(this, trendSessions));
            addTop(content, text("Each point is the anonymous average for one lecture. Sessions with fewer than five responses are not included.", 9, MUTED, false), 5);
        }
        section(content, "TEACHING FEEDBACK", feedbackSummaries.size() + " privacy-safe summaries");
        if (feedbackSummaries.isEmpty()) {
            empty(content, "Not enough responses yet",
                    "A lecture summary appears after five students submit feedback. Q4 is treated as pace fit: 3 means just right, while 1 and 5 mean too slow and too fast.");
            return;
        }
        for (DocumentSnapshot summary : latestSummaries(feedbackSummaries.size())) {
            addInsightCard(content, summary);
            addRatingDistribution(content, summary);
        }
        LinearLayout note = card();
        note.addView(text("HOW TO READ THE PACE SCORE", 10, GREEN, true));
        addTop(note, text("Question 4 is not a quality score. Its ideal value is 3 (just right). The pace-fit index measures closeness to 3, and the full distribution stays visible so a polarized class is not hidden by an average.", 11, MUTED, false), 7);
        addTop(content, note, 14);
    }

    private void renderMore() {
        section(content, "TEACHING TOOLS", "Your workflow");
        moduleCard("Assignments & grading", "Create work, review submissions and record marks.", () -> {
            subPage = "assignments"; renderWorkspace();
        });
        moduleCard("Announcements", "Publish class-specific notices to a division or batch.", () -> {
            subPage = "announcements"; renderWorkspace();
        });
        moduleCard("Lesson planning", "Record objectives, topics covered, homework and teaching notes.", () -> {
            if (sessions.isEmpty()) { toast("No assigned session to plan yet."); return; }
            selectedSession = sessions.get(0);
            subPage = "lesson-plan"; renderWorkspace();
        });
        moduleCard("Learning resources", "Share notes, slides and reference links with a class.", () -> {
            subPage = "resources"; renderWorkspace();
        });
        moduleCard("Reports & exports", "Build attendance and feedback summaries for your classes.", () -> {
            subPage = "reports"; renderWorkspace();
        });
        moduleCard("Teacher task list", "Keep reminders for checking work, preparing lessons and follow-ups.", () -> {
            subPage = "tasks"; renderWorkspace();
        });
        section(content, "ACCOUNT", "Verified faculty access");
        LinearLayout account = card();
        account.addView(text(repository.teacherName(), 15, INK, true));
        addTop(account, text(repository.currentEmail(), 11, MUTED, false), 4);
        addTop(account, text(institutionId + "  ·  " + repository.departmentId(), 10, MUTED, false), 4);
        TextView signOut = action("Sign out", false);
        addTop(account, signOut, 14);
        signOut.setOnClickListener(v -> {
            repository.signOut();
            sessions.clear(); feedbackSummaries.clear(); assignments.clear();
            activeTab = "Today"; subPage = "";
            renderLogin("");
        });
        addTop(content, account, 12);
    }

    private void renderSessionDetail() {
        DocumentSnapshot session = selectedSession;
        String subject = firstNonBlank(session.getString("subject"), "Class session");
        TextView title = text(subject, 25, INK, true);
        content.addView(title);
        addTop(content, text(sessionMeta(session), 11, MUTED, false), 5);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView lesson = action("Lesson plan", false);
        TextView assignment = action("New assignment", true);
        actions.addView(lesson, new LinearLayout.LayoutParams(0, dp(44), 1f));
        LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(0, dp(44), 1f);
        second.leftMargin = dp(8);
        actions.addView(assignment, second);
        addTop(content, actions, 16);
        lesson.setOnClickListener(v -> { subPage = "lesson-plan"; renderWorkspace(); });
        assignment.setOnClickListener(v -> { subPage = "assignments"; renderWorkspace(); showCreateAssignmentDialog(); });

        section(content, "CLASS ROSTER", "Teacher-verified attendance");
        TextView privacy = text("A blank status means no attendance has been recorded. Student self-reports and teacher-verified marks are displayed separately.", 10, MUTED, false);
        content.addView(privacy);
        TextView loading = text("Loading roster…", 12, MUTED, false);
        addTop(content, loading, 12);

        repository.loadRoster(session.getId()).addOnSuccessListener(roster -> {
            content.removeView(loading);
            repository.loadStudentAttendance(session.getId()).addOnSuccessListener(studentRows ->
                    repository.loadOfficialAttendance(session.getId()).addOnSuccessListener(officialRows -> {
                        Map<String, DocumentSnapshot> selfReports = new HashMap<>();
                        for (DocumentSnapshot row : studentRows.getDocuments()) {
                            selfReports.put(safe(row.getString("studentUid")), row);
                        }
                        Map<String, DocumentSnapshot> official = new HashMap<>();
                        for (DocumentSnapshot row : officialRows.getDocuments()) {
                            official.put(safe(row.getString("studentUid")), row);
                        }
                        addRosterRows(roster, selfReports, official);
                    }).addOnFailureListener(error -> {
                        toast("Teacher attendance unavailable: " + safeMessage(error));
                        addRosterRows(roster, new HashMap<>(), new HashMap<>());
                    })).addOnFailureListener(error -> {
                        toast("Student attendance unavailable: " + safeMessage(error));
                        addRosterRows(roster, new HashMap<>(), new HashMap<>());
                    });
        }).addOnFailureListener(error -> {
            content.removeView(loading);
            empty(content, "Roster unavailable", safeMessage(error));
        });
    }

    private void addRosterRows(QuerySnapshot roster,
                               Map<String, DocumentSnapshot> selfReports,
                               Map<String, DocumentSnapshot> official) {
        if (roster.isEmpty()) {
            empty(content, "No roster has been provisioned",
                    "The institutional backend must copy eligible student memberships into this session's roster before the teacher app can display students.");
            return;
        }
        int present = 0;
        int verified = 0;
        for (DocumentSnapshot student : roster.getDocuments()) {
            DocumentSnapshot officialRow = official.get(student.getId());
            String officialStatus = officialRow == null ? "" : safe(officialRow.getString("status"));
            if ("PRESENT".equals(officialStatus) || "LATE".equals(officialStatus)) present++;
            if (!officialStatus.isEmpty()) verified++;
        }
        LinearLayout totals = new LinearLayout(this);
        totals.addView(metricCard(String.valueOf(roster.size()), "ENROLLED", GREEN),
                new LinearLayout.LayoutParams(0, dp(82), 1f));
        LinearLayout.LayoutParams totalGap = new LinearLayout.LayoutParams(0, dp(82), 1f);
        totalGap.leftMargin = dp(8);
        totals.addView(metricCard(verified + "/" + roster.size(), "MARKED", COPPER), totalGap);
        LinearLayout.LayoutParams totalGap2 = new LinearLayout.LayoutParams(0, dp(82), 1f);
        totalGap2.leftMargin = dp(8);
        totals.addView(metricCard(TeacherAnalytics.attendancePercentage(present, roster.size()) + "%",
                "PRESENT / LATE", GREEN), totalGap2);
        addTop(content, totals, 12);

        List<DocumentSnapshot> students = new ArrayList<>(roster.getDocuments());
        students.sort(Comparator.comparingInt(d -> {
            Long number = d.getLong("rollNumber");
            return number == null ? Integer.MAX_VALUE : number.intValue();
        }));
        for (DocumentSnapshot student : students) {
            String uid = student.getId();
            String name = firstNonBlank(student.getString("studentName"), student.getString("name"), "Student");
            Long rollLong = student.getLong("rollNumber");
            int roll = rollLong == null ? 0 : rollLong.intValue();
            DocumentSnapshot self = selfReports.get(uid);
            DocumentSnapshot own = official.get(uid);
            String selfStatus = self == null ? "NOT REPORTED" : safe(self.getString("status"));
            String officialStatus = own == null ? "NOT MARKED" : safe(own.getString("status"));
            LinearLayout row = card();
            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView identity = text((roll > 0 ? "ROLL " + roll + "  ·  " : "") + name + "  ↗", 13, INK, true);
            top.addView(identity, new LinearLayout.LayoutParams(0, -2, 1f));
            identity.setOnClickListener(v -> {
                selectedStudent = student;
                subPage = "student-detail";
                renderWorkspace();
            });
            TextView mark = text(officialStatus, 8,
                    "PRESENT".equals(officialStatus) || "LATE".equals(officialStatus) ? GREEN : MUTED, true);
            mark.setPadding(dp(8), dp(5), dp(8), dp(5));
            mark.setBackground(shape(GREEN_BG, Color.TRANSPARENT, 99));
            top.addView(mark);
            row.addView(top);
            addTop(row, text("Student report: " + selfStatus + "   ·   Faculty record: " + officialStatus,
                    9, MUTED, false), 5);

            LinearLayout controls = new LinearLayout(this);
            controls.setOrientation(LinearLayout.HORIZONTAL);
            String[] statuses = {"PRESENT", "ABSENT", "LATE", "EXCUSED"};
            for (int i = 0; i < statuses.length; i++) {
                final String value = statuses[i];
                TextView control = action(value, value.equals("PRESENT"));
                control.setTextSize(9);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(36), 1f);
                if (i > 0) cp.leftMargin = dp(5);
                controls.addView(control, cp);
                control.setOnClickListener(v -> confirmAttendance(student, value));
            }
            addTop(row, controls, 10);
            TextView note = text("Add private faculty note", 9, GREEN, true);
            note.setPadding(0, dp(8), 0, 0);
            row.addView(note);
            note.setOnClickListener(v -> showPrivateNote(student, name));
            addTop(content, row, 9);
        }
    }

    private void renderStudentProfile() {
        DocumentSnapshot student = selectedStudent;
        String uid = student.getId();
        String name = firstNonBlank(student.getString("studentName"),
                student.getString("name"), "Student");
        Long rollValue = student.getLong("rollNumber");
        int roll = rollValue == null ? 0 : rollValue.intValue();

        TextView back = action("←  Back to class roster", false);
        content.addView(back);
        back.setOnClickListener(v -> {
            subPage = "session";
            renderWorkspace();
        });

        TextView title = text(name, 25, INK, true);
        addTop(content, title, 18);
        String identity = (roll > 0 ? "Roll " + roll + "  ·  " : "")
                + safe(student.getString("divisionId"))
                + (safe(student.getString("batchId")).isEmpty()
                    ? "" : " / " + safe(student.getString("batchId")));
        addTop(content, text(identity, 10, MUTED, false), 5);
        addTop(content, text("Only classes assigned to your faculty account are included in this profile.",
                10, MUTED, false), 8);

        section(content, "ATTENDANCE HISTORY", "Faculty and student records kept separate");
        TextView loading = text("Loading this student's attendance…", 11, MUTED, false);
        addTop(content, loading, 10);

        repository.loadOfficialAttendanceForStudent(uid)
                .addOnSuccessListener(official -> repository.loadStudentSelfReports(uid)
                        .addOnSuccessListener(selfReports -> {
                            content.removeView(loading);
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

                            LinearLayout metrics = new LinearLayout(this);
                            metrics.setOrientation(LinearLayout.HORIZONTAL);
                            metrics.addView(metricCard(marked == 0 ? "—" : pct + "%",
                                    "VERIFIED PRESENT / LATE", GREEN),
                                    new LinearLayout.LayoutParams(0, dp(88), 1f));
                            LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, dp(88), 1f);
                            m2.leftMargin = dp(8);
                            metrics.addView(metricCard(String.valueOf(official.size()),
                                    "FACULTY MARKS", COPPER), m2);
                            LinearLayout.LayoutParams m3 = new LinearLayout.LayoutParams(0, dp(88), 1f);
                            m3.leftMargin = dp(8);
                            metrics.addView(metricCard(String.valueOf(selfReports.size()),
                                    "STUDENT REPORTS", GREEN), m3);
                            addTop(content, metrics, 10);
                            if (marked > 0) {
                                String risk = TeacherAnalytics.attendanceRisk(pct);
                                String riskLabel = "HIGH".equals(risk) ? "HIGH ATTENDANCE RISK"
                                        : "WATCH".equals(risk) ? "ATTENDANCE WATCH" : "ON TRACK";
                                int riskColor = "HIGH".equals(risk) ? COPPER : GREEN;
                                LinearLayout riskCard = card();
                                riskCard.addView(text(riskLabel, 10, riskColor, true));
                                addTop(riskCard, text(pct + "% of teacher-marked eligible classes present or late. Excused classes are excluded.", 9, MUTED, false), 5);
                                addTop(content, riskCard, 8);
                            }

                            LinearLayout detail = card();
                            detail.addView(text("FACULTY-VERIFIED RECORDS", 10, GREEN, true));
                            addTop(detail, text("Present: " + present + "  ·  Late: " + late
                                    + "  ·  Absent: " + absent + "  ·  Excused: " + excused,
                                    10, INK, false), 8);
                            addTop(detail, text("Student self-reports: " + selfReports.size()
                                    + ". These are shown separately and are not treated as faculty verification.",
                                    9, MUTED, false), 6);
                            addTop(content, detail, 10);

                            section(content, "ASSESSMENT PERFORMANCE", assignments.size() + " assigned assessments");
                            LinearLayout gradesHost = column();
                            addTop(content, gradesHost, 8);
                            loadStudentGrades(uid, 0, new ArrayList<>(), gradesHost);
                        })
                        .addOnFailureListener(error -> {
                            content.removeView(loading);
                            empty(content, "Student self-reports unavailable", safeMessage(error));
                        }))
                .addOnFailureListener(error -> {
                    content.removeView(loading);
                    empty(content, "Faculty attendance unavailable", safeMessage(error));
                });
    }

    private void loadStudentGrades(String studentUid, int index,
                                   List<Double> percentages, LinearLayout host) {
        if (index >= assignments.size()) {
            if (percentages.isEmpty()) {
                empty(host, "No grades recorded yet",
                        "Grades you enter for this student's submitted work will appear here.");
                return;
            }
            double average = TeacherAnalytics.mean(percentages);
            LinearLayout summary = card();
            summary.addView(text("Average across graded assessments", 10, MUTED, true));
            addTop(summary, text(String.format(Locale.ENGLISH, "%.1f%%", average),
                    22, GREEN, true), 5);
            addTop(summary, text(TeacherAnalytics.gradeBand(average), 9, MUTED, false), 4);
            addTop(host, summary, 8);
            return;
        }

        DocumentSnapshot assignment = assignments.get(index);
        repository.gradeReference(assignment.getId(), studentUid).get()
                .addOnSuccessListener(grade -> {
                    if (grade.exists()) {
                        Object marks = grade.get("marks");
                        Object maximum = grade.get("maximumMarks");
                        if (marks instanceof Number && maximum instanceof Number
                                && ((Number) maximum).doubleValue() > 0d) {
                            double pct = ((Number) marks).doubleValue()
                                    * 100d / ((Number) maximum).doubleValue();
                            percentages.add(pct);
                            LinearLayout row = card();
                            row.addView(text(firstNonBlank(assignment.getString("title"),
                                    "Assessment"), 12, INK, true));
                            addTop(row, text(String.format(Locale.ENGLISH, "%.1f / %.1f  ·  %.1f%%",
                                    ((Number) marks).doubleValue(),
                                    ((Number) maximum).doubleValue(), pct), 10, GREEN, true), 6);
                            addTop(row, text(TeacherAnalytics.gradeBand(pct)
                                    + (safe(grade.getString("remarks")).isEmpty()
                                        ? "" : "  ·  " + grade.getString("remarks")),
                                    9, MUTED, false), 4);
                            addTop(host, row, 8);
                        }
                    }
                    loadStudentGrades(studentUid, index + 1, percentages, host);
                })
                .addOnFailureListener(error ->
                        loadStudentGrades(studentUid, index + 1, percentages, host));
    }

    private void confirmAttendance(DocumentSnapshot student, String status) {
        String name = firstNonBlank(student.getString("studentName"), student.getString("name"), "Student");
        new AlertDialog.Builder(this)
                .setTitle("Record " + status.toLowerCase(Locale.ENGLISH) + "?")
                .setMessage("This creates the teacher-verified attendance record for " + name
                        + ". The original student self-report is preserved separately.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Confirm", (dialog, which) -> {
                    Long rollValue = student.getLong("rollNumber");
                    repository.markOfficialAttendance(selectedSession.getId(), student.getId(), name,
                            rollValue == null ? 0 : rollValue.intValue(),
                            safe(student.getString("divisionId")), safe(student.getString("batchId")),
                            status, "")
                            .addOnSuccessListener(unused -> {
                                toast("Teacher attendance saved.");
                                renderCurrentPage();
                            })
                            .addOnFailureListener(error -> toast("Could not save attendance: " + safeMessage(error)));
                }).show();
    }

    private void showPrivateNote(DocumentSnapshot student, String studentName) {
        EditText note = edit("Private note for your own follow-up");
        LinearLayout wrapper = column();
        wrapper.setPadding(dp(8), dp(8), dp(8), 0);
        wrapper.addView(note, params(-1, dp(110)));
        new AlertDialog.Builder(this).setTitle("Private student note")
                .setView(wrapper)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save note", (dialog, which) -> {
                    String value = note.getText().toString().trim();
                    if (value.isEmpty()) return;
                    repository.savePrivateStudentNote(student.getId(), studentName,
                            selectedSession.getId(), value)
                            .addOnSuccessListener(unused -> toast("Private note saved for your account."))
                            .addOnFailureListener(error -> toast("Could not save note: " + safeMessage(error)));
                }).show();
    }

    private void renderAssignments() {
        section(content, "ASSIGNMENTS & ASSESSMENTS", assignments.size() + " created");
        TextView create = action("＋  Create assignment / test", true);
        content.addView(create);
        create.setOnClickListener(v -> showCreateAssignmentDialog());
        if (assignments.isEmpty()) {
            empty(content, "No assessments yet",
                    "Create an assignment, quiz, practical or test for one of your assigned teaching sessions.");
            return;
        }
        for (DocumentSnapshot item : assignments) {
            LinearLayout card = card();
            card.addView(text(firstNonBlank(item.getString("title"), "Untitled assessment"), 15, INK, true));
            addTop(card, text(firstNonBlank(item.getString("type"), "Assignment")
                    + "  ·  " + firstNonBlank(item.getString("subject"), "Class")
                    + "  ·  Due " + dateLabel(item.getLong("dueAtMs")), 10, MUTED, false), 6);
            addTop(card, text("Maximum marks: " + number(item.getDouble("maximumMarks")), 10, GREEN, true), 5);
            TextView open = action("Open submissions & grade", false);
            addTop(card, open, 11);
            open.setOnClickListener(v -> {
                selectedAssignment = item;
                subPage = "assignment-detail";
                renderWorkspace();
            });
            addTop(content, card, 10);
        }
    }

    private void showCreateAssignmentDialog() {
        if (sessions.isEmpty()) {
            toast("You need an assigned class before creating an assessment.");
            return;
        }
        LinearLayout form = dialogForm();
        EditText title = edit("Assignment or test title");
        EditText description = edit("Instructions, syllabus coverage and submission expectations");
        description.setMinLines(3);
        description.setGravity(Gravity.TOP | Gravity.START);
        EditText marks = edit("Maximum marks (e.g. 25)");
        marks.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText due = edit("Choose due date");
        due.setFocusable(false);
        final long[] dueAt = {System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L};
        due.setText(dateLabel(dueAt[0]));
        due.setOnClickListener(v -> {
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTimeInMillis(dueAt[0]);
            new DatePickerDialog(this, (picker, year, month, day) -> {
                java.util.Calendar chosen = java.util.Calendar.getInstance();
                chosen.set(year, month, day, 23, 59, 0);
                dueAt[0] = chosen.getTimeInMillis();
                due.setText(dateLabel(dueAt[0]));
            }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH),
                    c.get(java.util.Calendar.DAY_OF_MONTH)).show();
        });
        Spinner session = sessionSpinner();
        Spinner type = spinner(new String[]{"Assignment", "Quiz", "Unit test", "Practical", "Project", "Other"});
        form.addView(label("TITLE")); form.addView(title, fieldParams());
        addTop(form, label("INSTRUCTIONS"), 12); form.addView(description, params(-1, dp(100)));
        addTop(form, label("CLASS"), 12); form.addView(session, params(-1, dp(48)));
        addTop(form, label("ASSESSMENT TYPE"), 12); form.addView(type, params(-1, dp(48)));
        addTop(form, label("MAXIMUM MARKS"), 12); form.addView(marks, fieldParams());
        addTop(form, label("DUE DATE"), 12); form.addView(due, fieldParams());

        new AlertDialog.Builder(this).setTitle("Create assessment")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Publish", (dialog, which) -> {
                    String titleValue = title.getText().toString().trim();
                    double max;
                    try { max = Double.parseDouble(marks.getText().toString().trim()); }
                    catch (Exception error) { toast("Enter valid maximum marks."); return; }
                    if (titleValue.isEmpty() || max <= 0 || max > 10000) {
                        toast("Enter a title and a valid maximum mark."); return;
                    }
                    DocumentSnapshot selected = sessions.get(session.getSelectedItemPosition());
                    repository.createAssignment(selected, titleValue,
                            description.getText().toString(), dueAt[0], max,
                            type.getSelectedItem().toString())
                            .addOnSuccessListener(ref -> {
                                toast("Assessment published to its class.");
                                refreshData();
                            }).addOnFailureListener(error ->
                                    toast("Could not publish assessment: " + safeMessage(error)));
                }).show();
    }

    private void renderAssignmentDetail() {
        DocumentSnapshot item = selectedAssignment;
        content.addView(text(firstNonBlank(item.getString("title"), "Assessment"), 23, INK, true));
        addTop(content, text(firstNonBlank(item.getString("subject"), "Class")
                + "  ·  Maximum " + number(item.getDouble("maximumMarks")) + " marks", 11, MUTED, false), 5);
        TextView note = text("Submissions are student work. Grades and remarks are visible only to the student and authorised faculty.", 10, MUTED, false);
        addTop(content, note, 10);
        TextView loading = text("Loading submissions…", 12, MUTED, false);
        addTop(content, loading, 12);
        repository.loadSubmissions(item.getId()).addOnSuccessListener(rows -> {
            content.removeView(loading);
            section(content, "SUBMISSIONS", rows.size() + " received");
            if (rows.isEmpty()) {
                empty(content, "No submissions yet", "Student submission sync will appear here when the student app's assignment flow is connected.");
                return;
            }
            for (DocumentSnapshot submission : rows.getDocuments()) {
                LinearLayout card = card();
                String name = firstNonBlank(submission.getString("studentName"), "Student");
                card.addView(text(name, 13, INK, true));
                addTop(card, text("Roll " + String.valueOf(submission.get("rollNumber"))
                        + "  ·  " + dateLabel(submission.getLong("submittedAtMs")), 9, MUTED, false), 5);
                String response = safe(submission.getString("content"));
                TextView work = text(response.isEmpty() ? "Attachment or response not included in text." : response,
                        11, MUTED, false);
                work.setMaxLines(6);
                addTop(card, work, 8);
                TextView grade = action("Grade submission", true);
                addTop(card, grade, 9);
                grade.setOnClickListener(v -> showGradeDialog(item, submission));
                addTop(content, card, 9);
            }
        }).addOnFailureListener(error -> {
            content.removeView(loading);
            empty(content, "Submissions unavailable", safeMessage(error));
        });
    }

    private void showGradeDialog(DocumentSnapshot assignment, DocumentSnapshot submission) {
        LinearLayout form = dialogForm();
        EditText marks = edit("Marks awarded");
        marks.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText remarks = edit("Feedback for the student");
        remarks.setMinLines(3);
        remarks.setGravity(Gravity.TOP | Gravity.START);
        form.addView(label("MARKS")); form.addView(marks, fieldParams());
        addTop(form, label("REMARKS"), 12); form.addView(remarks, params(-1, dp(88)));
        double max = assignment.getDouble("maximumMarks") == null ? 0d
                : assignment.getDouble("maximumMarks");
        new AlertDialog.Builder(this).setTitle("Grade " + firstNonBlank(submission.getString("studentName"), "student"))
                .setMessage("Maximum marks: " + number(max))
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save grade", (dialog, which) -> {
                    double score;
                    try { score = Double.parseDouble(marks.getText().toString().trim()); }
                    catch (Exception error) { toast("Enter a valid mark."); return; }
                    if (score < 0 || score > max) { toast("Marks must be between 0 and " + number(max)); return; }
                    repository.saveGrade(assignment.getId(), submission.getString("studentUid"),
                            firstNonBlank(submission.getString("studentName"), "Student"),
                            submission.getLong("rollNumber") == null ? 0
                                    : submission.getLong("rollNumber").intValue(),
                            score, max, remarks.getText().toString())
                            .addOnSuccessListener(unused -> toast("Grade saved."))
                            .addOnFailureListener(error -> toast("Could not save grade: " + safeMessage(error)));
                }).show();
    }

    private void renderAnnouncements() {
        section(content, "CLASS ANNOUNCEMENTS", "Targeted to an assigned session");
        TextView create = action("＋  Publish announcement", true);
        content.addView(create);
        create.setOnClickListener(v -> showAnnouncementDialog());
        if (sessions.isEmpty()) empty(content, "No classes to target", "Announcements are published to an assigned class so the right students receive the notice.");
        else for (DocumentSnapshot session : sessions) addSessionCard(content, session);
    }

    private void showAnnouncementDialog() {
        if (sessions.isEmpty()) { toast("No assigned class."); return; }
        LinearLayout form = dialogForm();
        EditText title = edit("Announcement title");
        EditText body = edit("Write the notice, room change or deadline details");
        body.setMinLines(4);
        body.setGravity(Gravity.TOP | Gravity.START);
        Spinner session = sessionSpinner();
        Spinner priority = spinner(new String[]{"Normal", "Important", "Urgent"});
        form.addView(label("TITLE")); form.addView(title, fieldParams());
        addTop(form, label("MESSAGE"), 12); form.addView(body, params(-1, dp(120)));
        addTop(form, label("CLASS / AUDIENCE"), 12); form.addView(session, params(-1, dp(48)));
        addTop(form, label("PRIORITY"), 12); form.addView(priority, params(-1, dp(48)));
        new AlertDialog.Builder(this).setTitle("Publish class announcement")
                .setView(form).setNegativeButton("Cancel", null)
                .setPositiveButton("Publish", (dialog, which) -> {
                    if (title.getText().toString().trim().isEmpty()
                            || body.getText().toString().trim().isEmpty()) {
                        toast("Add a title and message."); return;
                    }
                    DocumentSnapshot target = sessions.get(session.getSelectedItemPosition());
                    repository.publishAnnouncement(target, title.getText().toString(),
                            body.getText().toString(), priority.getSelectedItem().toString(),
                            System.currentTimeMillis())
                            .addOnSuccessListener(unused -> toast("Announcement published."))
                            .addOnFailureListener(error -> toast("Could not publish: " + safeMessage(error)));
                }).show();
    }

    private void renderLessonPlan() {
        DocumentSnapshot session = selectedSession;
        content.addView(text("Lesson planning", 24, INK, true));
        addTop(content, text(sessionMeta(session), 10, MUTED, false), 5);
        EditText objectives = edit("Learning objectives for this class");
        EditText topics = edit("Topics covered today");
        EditText homework = edit("Homework / preparation for next class");
        EditText notes = edit("Private teaching notes and follow-up");
        objectives.setMinLines(2); topics.setMinLines(3); homework.setMinLines(2); notes.setMinLines(3);
        objectives.setGravity(Gravity.TOP | Gravity.START);
        topics.setGravity(Gravity.TOP | Gravity.START);
        homework.setGravity(Gravity.TOP | Gravity.START);
        notes.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout form = card();
        addTop(form, label("OBJECTIVES"), 0); form.addView(objectives, params(-1, dp(78)));
        addTop(form, label("TOPICS COVERED"), 12); form.addView(topics, params(-1, dp(100)));
        addTop(form, label("HOMEWORK"), 12); form.addView(homework, params(-1, dp(78)));
        addTop(form, label("PRIVATE NOTES"), 12); form.addView(notes, params(-1, dp(90)));
        addTop(content, form, 12);
        TextView save = action("Save lesson plan", true);
        addTop(content, save, 12);
        save.setOnClickListener(v -> repository.saveLessonPlan(session,
                objectives.getText().toString(), topics.getText().toString(),
                homework.getText().toString(), notes.getText().toString())
                .addOnSuccessListener(unused -> toast("Lesson plan saved."))
                .addOnFailureListener(error -> toast("Could not save plan: " + safeMessage(error))));
        repository.lessonPlanReference(session.getId()).get().addOnSuccessListener(doc -> {
            objectives.setText(safe(doc.getString("objectives")));
            topics.setText(safe(doc.getString("topicsCovered")));
            homework.setText(safe(doc.getString("homework")));
            notes.setText(safe(doc.getString("privateNotes")));
        });
    }

    private void renderResources() {
        section(content, "CLASS RESOURCES", "Shared links");
        TextView add = action("＋  Add resource link", true);
        content.addView(add);
        add.setOnClickListener(v -> showResourceDialog());
        repository.loadResources().addOnSuccessListener(items -> {
            if (items.isEmpty()) {
                empty(content, "No resources shared yet", "Share a link to lecture notes, reference material, slides or a useful reading.");
                return;
            }
            for (DocumentSnapshot item : items.getDocuments()) {
                LinearLayout row = card();
                row.addView(text(firstNonBlank(item.getString("title"), "Resource"), 14, INK, true));
                addTop(row, text(safe(item.getString("description")), 10, MUTED, false), 4);
                TextView open = action("Open resource", false);
                addTop(row, open, 8);
                open.setOnClickListener(v -> {
                    try {
                        String url = item.getString("url");
                        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
                            toast("Only http and https links can be opened."); return;
                        }
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception error) { toast("No app can open this link."); }
                });
                addTop(content, row, 9);
            }
        }).addOnFailureListener(error -> toast("Resources unavailable: " + safeMessage(error)));
    }

    private void showResourceDialog() {
        if (sessions.isEmpty()) { toast("No assigned class."); return; }
        LinearLayout form = dialogForm();
        EditText title = edit("Resource title");
        EditText description = edit("Short description");
        EditText url = edit("https://...");
        form.addView(label("TITLE")); form.addView(title, fieldParams());
        addTop(form, label("DESCRIPTION"), 10); form.addView(description, fieldParams());
        addTop(form, label("WEB LINK"), 10); form.addView(url, fieldParams());
        Spinner session = sessionSpinner();
        addTop(form, label("CLASS"), 10); form.addView(session, params(-1, dp(48)));
        new AlertDialog.Builder(this).setTitle("Share a resource").setView(form)
                .setNegativeButton("Cancel", null).setPositiveButton("Save", (d, w) -> {
                    String link = url.getText().toString().trim();
                    if (!link.startsWith("https://") && !link.startsWith("http://")) {
                        toast("Enter a valid http or https link."); return;
                    }
                    repository.addResource(sessions.get(session.getSelectedItemPosition()),
                            title.getText().toString(), description.getText().toString(), link)
                            .addOnSuccessListener(ref -> toast("Resource saved."))
                            .addOnFailureListener(error -> toast("Could not save resource: " + safeMessage(error)));
                }).show();
    }

    private void renderReports() {
        section(content, "TEACHING REPORTS", "Aggregated and exportable");
        TextView intro = text("Exports include only the data available to your faculty account. Feedback remains anonymous and is hidden below the five-response threshold.", 11, MUTED, false);
        content.addView(intro);
        LinearLayout attendanceReport = card();
        attendanceReport.addView(text("Teaching sessions", 14, INK, true));
        addTop(attendanceReport, text(sessions.size() + " sessions currently assigned to you.", 11, MUTED, false), 5);
        addTop(content, attendanceReport, 10);
        LinearLayout feedbackReport = card();
        feedbackReport.addView(text("Anonymous feedback", 14, INK, true));
        addTop(feedbackReport, text(feedbackSummaries.size() + " privacy-safe lecture summaries available.", 11, MUTED, false), 5);
        addTop(content, feedbackReport, 10);
        TextView export = action("Export summary CSV", true);
        addTop(content, export, 16);
        export.setOnClickListener(v -> shareCsv());
    }

    private void shareCsv() {
        StringBuilder csv = new StringBuilder();
        csv.append("Type,Date,Subject,Division,Batch,Metric,Value,Responses\n");
        for (DocumentSnapshot session : sessions) {
            csv.append("Session,").append(csv(safe(session.getString("sessionDate")))).append(',')
                    .append(csv(safe(session.getString("subject")))).append(',')
                    .append(csv(safe(session.getString("divisionId")))).append(',')
                    .append(csv(safe(session.getString("batchId"))))
                    .append(",Assigned session,1,\n");
        }
        for (DocumentSnapshot summary : feedbackSummaries) {
            csv.append("Feedback,").append(csv(safe(summary.getString("sessionDate")))).append(',')
                    .append(csv(safe(summary.getString("subject")))).append(',')
                    .append(csv(safe(summary.getString("divisionId")))).append(',')
                    .append(csv(safe(summary.getString("batchId"))))
                    .append(",Teaching effectiveness average,").append(summary.get("q1Average") == null ? "" : summary.get("q1Average"))
                    .append(',').append(summary.get("responseCount") == null ? 0 : summary.get("responseCount")).append('\n');
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_SUBJECT, "NextBell Faculty teaching summary");
        send.putExtra(Intent.EXTRA_TEXT, csv.toString());
        startActivity(Intent.createChooser(send, "Share teaching report"));
    }

    private void renderTasks() {
        section(content, "PERSONAL TEACHER TASKS", "Stored on this device");
        TextView add = action("＋  Add reminder", true);
        content.addView(add);
        add.setOnClickListener(v -> addTaskDialog());
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String[] tasks = prefs.getString("teacher_tasks", "").split("\\n");
        for (String task : tasks) {
            if (task.trim().isEmpty()) continue;
            LinearLayout row = card();
            row.addView(text(task, 13, INK, false));
            addTop(content, row, 8);
        }
        addTop(content, text("Examples: prepare tomorrow's practical, review submissions, upload notes or follow up with a student.", 10, MUTED, false), 12);
    }

    private void addTaskDialog() {
        EditText input = edit("Task or reminder");
        new AlertDialog.Builder(this).setTitle("Add teacher reminder").setView(input)
                .setNegativeButton("Cancel", null).setPositiveButton("Add", (d, w) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) return;
                    SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
                    String old = prefs.getString("teacher_tasks", "");
                    prefs.edit().putString("teacher_tasks", old.isEmpty() ? value : old + "\n" + value).apply();
                    renderCurrentPage();
                }).show();
    }

    private void addSessionCard(LinearLayout parent, DocumentSnapshot session) {
        LinearLayout row = card();
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        String start = formatTime(safe(session.getString("startsAt")));
        String end = formatTime(safe(session.getString("endsAt")));
        TextView time = text(start + (end.isEmpty() ? "" : " – " + end), 11, GREEN, true);
        top.addView(time, new LinearLayout.LayoutParams(0, -2, 1f));
        String date = safe(session.getString("sessionDate"));
        TextView dateLabel = text(date.isEmpty() ? "DATE NOT SET" : date, 9, MUTED, true);
        top.addView(dateLabel);
        row.addView(top);
        addTop(row, text(firstNonBlank(session.getString("subject"), "Class session"), 16, INK, true), 8);
        String meta = safe(session.getString("subjectCode"));
        if (!safe(session.getString("divisionId")).isEmpty()) meta += "  ·  Div " + session.getString("divisionId");
        if (!safe(session.getString("batchId")).isEmpty()) meta += "  ·  " + session.getString("batchId");
        if (!safe(session.getString("room")).isEmpty()) meta += "  ·  " + session.getString("room");
        addTop(row, text(meta, 10, MUTED, false), 5);
        String kind = safe(session.getString("kind"));
        if (!kind.isEmpty()) {
            TextView type = text(kind.toUpperCase(Locale.ENGLISH), 8, COPPER, true);
            type.setLetterSpacing(0.06f);
            addTop(row, type, 8);
        }
        TextView open = action("Open class workspace  →", false);
        addTop(row, open, 11);
        open.setOnClickListener(v -> {
            selectedSession = session;
            subPage = "session";
            renderWorkspace();
        });
        addTop(parent, row, 10);
    }

    private void addInsightCard(LinearLayout parent, DocumentSnapshot summary) {
        LinearLayout card = card();
        String subject = firstNonBlank(summary.getString("subject"), "Lecture");
        card.addView(text(subject, 14, INK, true));
        addTop(card, text(safe(summary.getString("sessionDate")) + "  ·  "
                + safe(summary.getString("divisionId"))
                + (safe(summary.getString("batchId")).isEmpty() ? "" : " / " + summary.getString("batchId")),
                9, MUTED, false), 4);
        int count = summary.getLong("responseCount") == null ? 0
                : summary.getLong("responseCount").intValue();
        double overall = decimal(summary.get("q1Average"));
        double clarity = decimal(summary.get("q2Average"));
        double understanding = decimal(summary.get("q3Average"));
        double pace = decimal(summary.get("q4Average"));
        double participation = decimal(summary.get("q5Average"));
        addTop(card, text("OVERALL TEACHING  " + score(overall) + " / 5", 11, GREEN, true), 10);
        addTop(card, text("Clarity " + score(clarity) + "   ·   Understanding " + score(understanding)
                + "   ·   Participation " + score(participation), 10, MUTED, false), 6);
        int fit = TeacherAnalytics.paceFitIndex(pace);
        addTop(card, text("Pace fit  " + (fit < 0 ? "—" : fit + "%")
                + "   ·   Responses " + count, 10, COPPER, true), 6);
        addTop(parent, card, 10);
    }

    private void addRatingDistribution(LinearLayout parent, DocumentSnapshot summary) {
        LinearLayout card = card();
        card.addView(text("RATING DISTRIBUTION", 10, GREEN, true));
        String[] questions = {"Teaching effectiveness", "Concept clarity", "Understanding",
                "Lecture pace (3 = just right)", "Interaction & participation"};
        String[] keys = {"q1Distribution", "q2Distribution", "q3Distribution",
                "q4Distribution", "q5Distribution"};
        for (int i = 0; i < keys.length; i++) {
            Object raw = summary.get(keys[i]);
            List<Integer> values = intList(raw);
            addTop(card, text(questions[i], 9, MUTED, true), 9);
            card.addView(new DistributionChart(this, values));
            addTop(card, text(distributionCaption(values), 8, MUTED, false), 2);
        }
        addTop(parent, card, 10);
    }

    private LinearLayout metricCard(String value, String label, int accent) {
        LinearLayout card = card();
        card.setPadding(dp(11), dp(12), dp(11), dp(11));
        card.addView(text(value, 22, accent, true));
        addTop(card, text(label, 8, MUTED, true), 5);
        return card;
    }

    private void moduleCard(String title, String description, Runnable action) {
        LinearLayout card = card();
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text(title, 14, INK, true), new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(text("↗", 16, GREEN, true));
        card.addView(row);
        addTop(card, text(description, 10, MUTED, false), 5);
        card.setOnClickListener(v -> action.run());
        addTop(content, card, 9);
    }

    private void section(LinearLayout parent, String title, String trailing) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView left = text(title, 10, GREEN, true);
        left.setLetterSpacing(0.08f);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
        if (trailing != null && !trailing.isEmpty()) row.addView(text(trailing, 9, MUTED, false));
        addTop(parent, row, 22);
        addTop(parent, new View(this) {{
            setBackgroundColor(BORDER);
        }}, 7);
    }

    private void empty(LinearLayout parent, String title, String message) {
        LinearLayout card = card();
        card.setBackground(shape(SURFACE_2, Color.TRANSPARENT, 18));
        card.addView(text(title, 14, INK, true));
        addTop(card, text(message, 11, MUTED, false), 6);
        addTop(parent, card, 10);
    }

    private LinearLayout card() {
        LinearLayout card = column();
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        card.setBackground(shape(SURFACE, BORDER, 18));
        return card;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout dialogForm() {
        LinearLayout form = column();
        form.setPadding(dp(8), dp(6), dp(8), 0);
        return form;
    }

    private TextView label(String value) {
        TextView label = text(value, 9, MUTED, true);
        label.setLetterSpacing(0.08f);
        return label;
    }

    private EditText edit(String hint) {
        return edit(hint, false);
    }

    private EditText edit(String hint, boolean numeric) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(14);
        edit.setTextColor(INK);
        edit.setHintTextColor(MUTED);
        edit.setHint(hint);
        edit.setPadding(dp(13), dp(10), dp(13), dp(10));
        edit.setBackground(shape(SURFACE, BORDER, 12));
        return edit;
    }

    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item, values));
        spinner.setPadding(dp(10), 0, dp(10), 0);
        spinner.setBackground(shape(SURFACE, BORDER, 12));
        return spinner;
    }

    private Spinner sessionSpinner() {
        String[] values = new String[sessions.size()];
        for (int i = 0; i < sessions.size(); i++) values[i] = sessionMeta(sessions.get(i));
        return spinner(values);
    }

    private TextView action(String value, boolean primary) {
        TextView button = text(value, 11, primary ? Color.WHITE : GREEN, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), dp(10), dp(12), dp(10));
        button.setBackground(shape(primary ? GREEN : GREEN_BG, Color.TRANSPARENT, 12));
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    private GradientDrawable shape(int fill, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value == null ? "" : value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        text.setIncludeFontPadding(false);
        return text;
    }

    private LinearLayout.LayoutParams fieldParams() {
        return params(-1, dp(50));
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private void addTop(ViewGroup parent, View child, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(marginDp);
        parent.addView(child, lp);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private List<DocumentSnapshot> sessionsForDate(String date) {
        List<DocumentSnapshot> result = new ArrayList<>();
        for (DocumentSnapshot session : sessions) {
            if (date.equals(safe(session.getString("sessionDate")))) result.add(session);
        }
        return result;
    }

    private List<DocumentSnapshot> latestSummaries(int count) {
        List<DocumentSnapshot> result = new ArrayList<>(feedbackSummaries);
        result.sort((a, b) -> safe(b.getString("sessionDate")).compareTo(safe(a.getString("sessionDate"))));
        if (result.size() > count) return result.subList(0, count);
        return result;
    }

    private double averageFeedback() {
        double total = 0d;
        int n = 0;
        for (DocumentSnapshot summary : feedbackSummaries) {
            double value = decimal(summary.get("q1Average"));
            if (!Double.isNaN(value)) { total += value; n++; }
        }
        return n == 0 ? Double.NaN : total / n;
    }

    private String sessionMeta(DocumentSnapshot session) {
        StringBuilder b = new StringBuilder();
        String date = safe(session.getString("sessionDate"));
        if (!date.isEmpty()) b.append(date).append("  ·  ");
        b.append(formatTime(safe(session.getString("startsAt"))));
        if (!safe(session.getString("endsAt")).isEmpty()) b.append(" – ").append(formatTime(session.getString("endsAt")));
        if (!safe(session.getString("divisionId")).isEmpty()) b.append("  ·  ").append(session.getString("divisionId"));
        if (!safe(session.getString("batchId")).isEmpty()) b.append(" / ").append(session.getString("batchId"));
        if (!safe(session.getString("room")).isEmpty()) b.append("  ·  ").append(session.getString("room"));
        return b.toString();
    }

    private String formatTime(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "TIME TBD";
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
        if (value instanceof Number) return ((Number) value).doubleValue();
        return Double.NaN;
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

    private String distributionCaption(List<Integer> values) {
        return "1: " + values.get(0) + "    2: " + values.get(1)
                + "    3: " + values.get(2) + "    4: " + values.get(3)
                + "    5: " + values.get(4);
    }

    private String csv(String value) {
        return "\"" + (value == null ? "" : value.replace("\"", "\"\"")) + "\"";
    }

    private String safeMessage(Exception error) {
        if (error == null || error.getLocalizedMessage() == null) return "Please try again.";
        String message = error.getLocalizedMessage();
        return message.length() > 130 ? message.substring(0, 130) : message;
    }

    private void toast(String value) {
        Toast.makeText(this, value, Toast.LENGTH_LONG).show();
    }

    private void onTaskFailure(Task<?> task, String fallback) {
        if (task != null && task.getException() != null) toast(safeMessage(task.getException()));
        else toast(fallback);
    }

    private final class FeedbackTrendChart extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<Double> values = new ArrayList<>();

        FeedbackTrendChart(Activity context, List<DocumentSnapshot> summariesNewestFirst) {
            super(context);
            List<DocumentSnapshot> chronological = new ArrayList<>(summariesNewestFirst);
            Collections.reverse(chronological);
            for (DocumentSnapshot summary : chronological) {
                values.add(decimal(summary.get("q1Average")));
            }
            setLayoutParams(new LinearLayout.LayoutParams(-1, dp(164)));
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (values.isEmpty()) return;
            float left = dp(28);
            float right = getWidth() - dp(14);
            float top = dp(12);
            float bottom = dp(126);
            float width = Math.max(1f, right - left);
            float height = bottom - top;

            paint.setStrokeWidth(dp(1));
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(BORDER);
            for (int value : new int[]{1, 3, 5}) {
                float y = bottom - ((value - 1) / 4f) * height;
                canvas.drawLine(left, y, right, y, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(MUTED);
                paint.setTextSize(dp(8));
                canvas.drawText(String.valueOf(value), dp(8), y + dp(3), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(BORDER);
            }

            int valid = 0;
            for (Double value : values) if (value != null && !Double.isNaN(value)) valid++;
            if (valid == 0) return;
            float step = valid <= 1 ? 0 : width / (valid - 1f);
            float previousX = 0f, previousY = 0f;
            int point = 0;
            for (Double value : values) {
                if (value == null || Double.isNaN(value) || Double.isInfinite(value)) continue;
                float x = left + point * step;
                float y = bottom - ((float) Math.max(1d, Math.min(5d, value)) - 1f) / 4f * height;
                if (point > 0) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(2));
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    paint.setColor(GREEN);
                    canvas.drawLine(previousX, previousY, x, y, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(COPPER);
                canvas.drawCircle(x, y, dp(4), paint);
                paint.setColor(SURFACE);
                canvas.drawCircle(x, y, dp(1.7f), paint);
                previousX = x;
                previousY = y;
                point++;
            }

            paint.setColor(MUTED);
            paint.setTextSize(dp(8));
            paint.setStyle(Paint.Style.FILL);
            String startLabel = values.size() == 1 ? "ONE LECTURE" : "OLDER";
            String endLabel = values.size() == 1 ? "" : "LATEST";
            canvas.drawText(startLabel, left, dp(151), paint);
            if (!endLabel.isEmpty()) {
                canvas.drawText(endLabel, right - paint.measureText(endLabel), dp(151), paint);
            }
        }
    }

    private final class DistributionChart extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<Integer> values;

        DistributionChart(Activity context, List<Integer> values) {
            super(context);
            this.values = values;
            setLayoutParams(new LinearLayout.LayoutParams(-1, dp(58)));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth();
            float gap = dp(8);
            float barWidth = (width - 4 * gap) / 5f;
            int max = 1;
            for (Integer v : values) max = Math.max(max, v == null ? 0 : v);
            for (int i = 0; i < 5; i++) {
                float left = i * (barWidth + gap);
                float barHeight = dp(34) * (values.get(i) / (float) max);
                paint.setColor(SURFACE_2);
                canvas.drawRoundRect(left, dp(2), left + barWidth, dp(36),
                        dp(5), dp(5), paint);
                paint.setColor(GREEN);
                if (barHeight > 0) canvas.drawRoundRect(left,
                        dp(36) - barHeight, left + barWidth, dp(36),
                        dp(5), dp(5), paint);
                paint.setColor(MUTED);
                paint.setTextSize(dp(9));
                paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                String label = String.valueOf(i + 1);
                canvas.drawText(label, left + barWidth / 2f - paint.measureText(label) / 2f, dp(52), paint);
            }
        }
    }
}
