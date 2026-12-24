package com.nealaringale.nextbelladmin;

import android.content.Context;

import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Faculty-only institutional data boundary.
 *
 * Role assignment is provisioned by the institution. This client never grants
 * a teacher role, assigns a faculty member to a session, or reads raw feedback.
 */
public final class TeacherCloudRepository {
    public interface MembershipCallback {
        void onResult(boolean allowed, String message);
    }

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private String institutionId = "";
    private String teacherUid = "";
    private String teacherName = "";
    private String departmentId = "";
    private final List<String> subjectCodes = new ArrayList<>();

    public TeacherCloudRepository(Context context) {
        FirebaseApp app = null;
        try {
            if (FirebaseApp.getApps(context.getApplicationContext()).isEmpty()) {
                app = FirebaseApp.initializeApp(context.getApplicationContext());
            } else {
                app = FirebaseApp.getInstance();
            }
        } catch (RuntimeException ignored) {
            app = null;
        }
        auth = app == null ? null : FirebaseAuth.getInstance(app);
        db = app == null ? null : FirebaseFirestore.getInstance(app);
    }

    public boolean isConfigured() {
        return auth != null && db != null;
    }

    public boolean hasSignedInUser() {
        return auth != null && auth.getCurrentUser() != null;
    }

    public String currentEmail() {
        return auth == null || auth.getCurrentUser() == null
                ? "" : safe(auth.getCurrentUser().getEmail());
    }

    public String teacherName() { return teacherName; }
    public String departmentId() { return departmentId; }
    public String institutionId() { return institutionId; }
    public String teacherUid() { return teacherUid; }
    public String subjectCodesLabel() {
        return subjectCodes.isEmpty() ? "No subjects assigned" : android.text.TextUtils.join(", ", subjectCodes);
    }

    public Task<AuthResult> signIn(String collegeId, String username, String password) {
        if (!isConfigured()) throw new IllegalStateException("Firebase is not configured for the Faculty app yet.");
        institutionId = collegeId;
        String normalized = username == null ? "" : username.trim().toLowerCase(java.util.Locale.ROOT);
        if (!normalized.matches("[a-z0-9][a-z0-9._-]{2,29}")) {
            throw new IllegalArgumentException("Enter your NextBell faculty username.");
        }
        return auth.signInWithEmailAndPassword(normalized + "@faculty.nextbell.invalid", password);
    }

    public void verifyTeacherMembership(String collegeId, MembershipCallback callback) {
        if (!isConfigured() || auth.getCurrentUser() == null) {
            callback.onResult(false, "Sign in with your institutional teacher account.");
            return;
        }
        institutionId = collegeId;
        if (!auth.getCurrentUser().isEmailVerified()) {
            auth.signOut();
            teacherUid = "";
            callback.onResult(false, "Verify your institutional email before using the Faculty app.");
            return;
        }
        teacherUid = auth.getCurrentUser().getUid();
        db.collection("institutions").document(institutionId)
                .collection("members").document(teacherUid)
                .get()
                .addOnSuccessListener(member -> {
                    String role = member.getString("role");
                    Object rawSubjects = member.get("subjectCodes");
                    List<String> assignedSubjects = new ArrayList<>();
                    if (rawSubjects instanceof List<?>) {
                        for (Object item : (List<?>) rawSubjects) {
                            String code = item == null ? "" : item.toString().trim();
                            if (!code.isEmpty() && !assignedSubjects.contains(code)) {
                                assignedSubjects.add(code);
                            }
                        }
                    }
                    if (!member.exists() || !"teacher".equals(role) || assignedSubjects.isEmpty()) {
                        auth.signOut();
                        teacherUid = "";
                        teacherName = "";
                        departmentId = "";
                        subjectCodes.clear();
                        callback.onResult(false,
                                "This account has no valid teacher subject assignment. Contact your college administrator.");
                        return;
                    }
                    departmentId = safe(member.getString("departmentId"));
                    subjectCodes.clear();
                    subjectCodes.addAll(assignedSubjects);
                    teacherName = firstNonBlank(
                            member.getString("teacherName"),
                            member.getString("displayName"),
                            member.getString("name"),
                            auth.getCurrentUser().getDisplayName(),
                            "Faculty member");
                    callback.onResult(true, "Faculty account verified.");
                })
                .addOnFailureListener(error ->
                        callback.onResult(false, "Could not verify faculty access. " + safeMessage(error)));
    }

    public void signOut() {
        if (auth != null) auth.signOut();
        institutionId = "";
        teacherUid = "";
        teacherName = "";
        departmentId = "";
        subjectCodes.clear();
    }

    public Task<QuerySnapshot> loadTeachingSessions() {
        return institution().collection("sessions")
                .whereEqualTo("teacherUid", teacherUid)
                .whereIn("subjectCode", subjectCodes)
                .limit(250)
                .get();
    }

    public Task<QuerySnapshot> loadFeedbackSummaries() {
        return institution().collection("feedbackSummaries")
                .whereEqualTo("teacherUid", teacherUid)
                .whereIn("subjectCode", subjectCodes)
                .limit(250)
                .get();
    }

    public Task<QuerySnapshot> loadAssignments() {
        return institution().collection("assignments")
                .whereEqualTo("teacherUid", teacherUid)
                .whereIn("subjectCode", subjectCodes)
                .limit(200)
                .get();
    }

    public Task<QuerySnapshot> loadRoster(String sessionId) {
        return institution().collection("sessions").document(sessionId)
                .collection("roster").get();
    }

    public Task<QuerySnapshot> loadStudentAttendance(String sessionId) {
        return institution().collection("attendance")
                .whereEqualTo("teacherUid", teacherUid)
                .whereEqualTo("sessionId", sessionId)
                .whereIn("subjectCode", subjectCodes)
                .get();
    }

    public Task<QuerySnapshot> loadOfficialAttendance(String sessionId) {
        return institution().collection("officialAttendance")
                .whereEqualTo("teacherUid", teacherUid)
                .whereEqualTo("sessionId", sessionId)
                .whereIn("subjectCode", subjectCodes)
                .get();
    }

    public Task<QuerySnapshot> loadOfficialAttendanceForStudent(String studentUid) {
        return institution().collection("officialAttendance")
                .whereEqualTo("teacherUid", teacherUid)
                .whereEqualTo("studentUid", studentUid)
                .whereIn("subjectCode", subjectCodes)
                .get();
    }

    public Task<QuerySnapshot> loadStudentSelfReports(String studentUid) {
        return institution().collection("attendance")
                .whereEqualTo("teacherUid", teacherUid)
                .whereEqualTo("studentUid", studentUid)
                .whereIn("subjectCode", subjectCodes)
                .get();
    }

    public DocumentReference gradeReference(String assignmentId, String studentUid) {
        return institution().collection("assignments").document(assignmentId)
                .collection("grades").document(studentUid);
    }

    public Task<Void> markOfficialAttendance(
            String sessionId, String studentUid, String studentName, int rollNumber,
            String divisionId, String batchId, String subjectCode, String status, String note) {
        Map<String, Object> value = new HashMap<>();
        value.put("sessionId", sessionId);
        value.put("studentUid", studentUid);
        value.put("studentName", studentName);
        value.put("rollNumber", rollNumber);
        value.put("divisionId", divisionId);
        value.put("batchId", batchId);
        value.put("subjectCode", safe(subjectCode));
        value.put("departmentId", departmentId);
        value.put("teacherUid", teacherUid);
        value.put("teacherName", teacherName);
        value.put("status", status);
        value.put("note", note == null ? "" : note.trim());
        value.put("markedAtMs", System.currentTimeMillis());
        value.put("source", "teacher-manual");
        String documentId = sessionId + "_" + studentUid;
        return institution().collection("officialAttendance").document(documentId)
                .set(value, SetOptions.merge());
    }

    public Task<DocumentReference> createAssignment(
            DocumentSnapshot session, String title, String description,
            long dueAtMs, double maximumMarks, String type) {
        Map<String, Object> value = new HashMap<>();
        value.put("title", title.trim());
        value.put("description", description.trim());
        value.put("type", type);
        value.put("teacherUid", teacherUid);
        value.put("teacherName", teacherName);
        value.put("departmentId", departmentId);
        value.put("institutionId", institutionId);
        value.put("sessionId", session.getId());
        value.put("subject", safe(session.getString("subject")));
        value.put("subjectCode", safe(session.getString("subjectCode")));
        value.put("divisionId", safe(session.getString("divisionId")));
        value.put("batchId", safe(session.getString("batchId")));
        value.put("dueAtMs", dueAtMs);
        value.put("maximumMarks", maximumMarks);
        value.put("status", "PUBLISHED");
        value.put("createdAtMs", System.currentTimeMillis());
        value.put("updatedAtMs", System.currentTimeMillis());
        return institution().collection("assignments").add(value);
    }

    public Task<QuerySnapshot> loadSubmissions(String assignmentId) {
        return institution().collection("assignments").document(assignmentId)
                .collection("submissions").get();
    }

    public Task<Void> saveGrade(String assignmentId, String studentUid, String studentName,
                                int rollNumber, double marks, double maximumMarks,
                                String remarks) {
        Map<String, Object> value = new HashMap<>();
        value.put("assignmentId", assignmentId);
        value.put("studentUid", studentUid);
        value.put("studentName", studentName);
        value.put("rollNumber", rollNumber);
        value.put("marks", marks);
        value.put("maximumMarks", maximumMarks);
        value.put("percentage", maximumMarks <= 0 ? 0 : marks * 100d / maximumMarks);
        value.put("remarks", remarks == null ? "" : remarks.trim());
        value.put("teacherUid", teacherUid);
        value.put("gradedAtMs", System.currentTimeMillis());
        return institution().collection("assignments").document(assignmentId)
                .collection("grades").document(studentUid).set(value, SetOptions.merge());
    }

    public Task<Void> publishAnnouncement(DocumentSnapshot session, String title, String body,
                                          String priority, long publishAtMs) {
        Map<String, Object> value = new HashMap<>();
        value.put("title", title.trim());
        value.put("body", body.trim());
        value.put("priority", priority);
        value.put("teacherUid", teacherUid);
        value.put("teacherName", teacherName);
        value.put("institutionId", institutionId);
        value.put("departmentId", departmentId);
        value.put("sessionId", session.getId());
        value.put("subject", safe(session.getString("subject")));
        value.put("subjectCode", safe(session.getString("subjectCode")));
        value.put("divisionId", safe(session.getString("divisionId")));
        value.put("batchId", safe(session.getString("batchId")));
        value.put("publishedAtMs", publishAtMs);
        value.put("status", "PUBLISHED");
        value.put("createdAtMs", System.currentTimeMillis());
        return institution().collection("announcements").add(value).continueWith(task -> {
            if (!task.isSuccessful()) throw task.getException();
            return null;
        });
    }

    public Task<Void> saveLessonPlan(DocumentSnapshot session, String objectives,
                                     String topicsCovered, String homework, String privateNotes) {
        Map<String, Object> value = new HashMap<>();
        value.put("sessionId", session.getId());
        value.put("teacherUid", teacherUid);
        value.put("departmentId", departmentId);
        value.put("subject", safe(session.getString("subject")));
        value.put("sessionDate", safe(session.getString("sessionDate")));
        value.put("objectives", objectives.trim());
        value.put("topicsCovered", topicsCovered.trim());
        value.put("homework", homework.trim());
        value.put("privateNotes", privateNotes.trim());
        value.put("updatedAtMs", System.currentTimeMillis());
        return institution().collection("lessonPlans").document(session.getId())
                .set(value, SetOptions.merge());
    }

    public Task<QuerySnapshot> loadResources() {
        return institution().collection("resources")
                .whereEqualTo("teacherUid", teacherUid)
                .whereIn("subjectCode", subjectCodes)
                .limit(200).get();
    }

    public Task<DocumentReference> addResource(DocumentSnapshot session, String title,
                                               String description, String url) {
        Map<String, Object> value = new HashMap<>();
        value.put("title", title.trim());
        value.put("description", description.trim());
        value.put("url", url.trim());
        value.put("teacherUid", teacherUid);
        value.put("institutionId", institutionId);
        value.put("departmentId", departmentId);
        value.put("sessionId", session.getId());
        value.put("subjectCode", safe(session.getString("subjectCode")));
        value.put("divisionId", safe(session.getString("divisionId")));
        value.put("batchId", safe(session.getString("batchId")));
        value.put("createdAtMs", System.currentTimeMillis());
        return institution().collection("resources").add(value);
    }

    public Task<Void> savePrivateStudentNote(String studentUid, String studentName,
                                             String sessionId, String subjectCode, String note) {
        Map<String, Object> value = new HashMap<>();
        value.put("teacherUid", teacherUid);
        value.put("studentUid", studentUid);
        value.put("studentName", studentName);
        value.put("sessionId", sessionId);
        value.put("subjectCode", safe(subjectCode));
        value.put("departmentId", departmentId);
        value.put("note", note.trim());
        value.put("updatedAtMs", System.currentTimeMillis());
        String id = teacherUid + "_" + studentUid + "_" + sessionId;
        return institution().collection("teacherNotes").document(id).set(value, SetOptions.merge());
    }

    public DocumentReference lessonPlanReference(String sessionId) {
        return institution().collection("lessonPlans").document(sessionId);
    }

    public Query assignmentQuery() {
        return institution().collection("assignments").whereEqualTo("teacherUid", teacherUid)
                .whereIn("subjectCode", subjectCodes);
    }

    private DocumentReference institution() {
        if (db == null || institutionId.isEmpty() || teacherUid.isEmpty()) {
            throw new IllegalStateException("Faculty access has not been verified.");
        }
        return db.collection("institutions").document(institutionId);
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }

    private static String firstNonBlank(String a, String b, String c, String d, String fallback) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        if (c != null && !c.trim().isEmpty()) return c.trim();
        if (d != null && !d.trim().isEmpty()) return d.trim();
        return fallback;
    }

    private static String safeMessage(Exception error) {
        if (error == null || error.getLocalizedMessage() == null) return "Please try again.";
        String message = error.getLocalizedMessage();
        return message.length() > 150 ? message.substring(0, 150) : message;
    }
}
