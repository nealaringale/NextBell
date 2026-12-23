package com.nealaringale.nextbell;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Institutional cloud boundary for the student app.
 *
 * Personal NextBell Cloud Sync remains separate. Institutional writes require
 * an administrator-provisioned student membership under institutions/{id}/members.
 */
public final class CampusCloudRepository {
    public interface StatusCallback { void onResult(String message, boolean activeMember); }
    public interface ActionCallback { void onResult(boolean success, String message); }

    private static final String TAG = "CampusCloud";
    private static final String KEY_LOCAL_OWNER_UID = "campus_records_owner_uid";
    private static final String KEY_SYNCED_ATTENDANCE_IDS = "campus_synced_attendance_v1";
    private static final String KEY_SYNCED_FEEDBACK_IDS = "campus_synced_feedback_v1";
    private static final Set<String> IN_FLIGHT_WRITES =
            Collections.synchronizedSet(new HashSet<>());
    private CampusCloudRepository() {}

    /**
     * Prevents private campus records created for one signed-in student from
     * being uploaded under another student's account on the same device.
     */
    private static boolean bindLocalRecordsToUser(
            SharedPreferences preferences, FirebaseUser user) {
        if (preferences == null || user == null) return false;
        String currentUid = user.getUid();
        String previousUid = preferences.getString(KEY_LOCAL_OWNER_UID, "");
        if (previousUid.isEmpty()) {
            preferences.edit().putString(KEY_LOCAL_OWNER_UID, currentUid).apply();
            return true;
        }
        if (previousUid.equals(currentUid)) return true;

        // Account changed: old records stay out of the new account entirely.
        preferences.edit()
                .remove(CampusAttendanceStore.ATTENDANCE_KEY)
                .remove(CampusAttendanceStore.FEEDBACK_KEY)
                .remove(KEY_SYNCED_ATTENDANCE_IDS)
                .remove(KEY_SYNCED_FEEDBACK_IDS)
                .putString(KEY_LOCAL_OWNER_UID, currentUid)
                .apply();
        Log.w(TAG, "Local campus records cleared after a Firebase account switch.");
        return false;
    }

    private static FirebaseApp firebaseApp(Context context) {
        try {
            if (FirebaseApp.getApps(context.getApplicationContext()).isEmpty()) {
                return FirebaseApp.initializeApp(context.getApplicationContext());
            }
            return FirebaseApp.getInstance();
        } catch (Exception error) {
            Log.w(TAG, "Firebase is not available.", error);
            return null;
        }
    }

    private static FirebaseAuth auth(Context context) {
        FirebaseApp app = firebaseApp(context);
        return app == null ? null : FirebaseAuth.getInstance(app);
    }

    private static FirebaseFirestore firestore(Context context) {
        FirebaseApp app = firebaseApp(context);
        return app == null ? null : FirebaseFirestore.getInstance(app);
    }

    public static boolean hasSignedInUser(Context context) {
        FirebaseAuth auth = auth(context);
        return auth != null && auth.getCurrentUser() != null;
    }

    /** Bind or clear local campus records before a new attendance/feedback action is saved. */
    public static boolean prepareLocalRecordsForCurrentUser(
            Context context, SharedPreferences preferences) {
        FirebaseAuth auth = auth(context);
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        return user == null || bindLocalRecordsToUser(preferences, user);
    }

    public static void checkAccess(Context context, SharedPreferences preferences,
                                   StatusCallback callback) {
        String collegeId = CollegeCatalog.normalize(
                preferences.getString("college_id", CollegeCatalog.NMIET));
        if (CollegeCatalog.CUSTOM.equals(collegeId)) {
            callback.onResult("A personal imported timetable is not linked to a college attendance system.", false);
            return;
        }
        FirebaseAuth auth = auth(context);
        FirebaseFirestore db = firestore(context);
        if (auth == null || db == null) {
            callback.onResult("Campus cloud is not configured in this app build.", false);
            return;
        }
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onResult("Connect your NextBell account to request college access and sync records.", false);
            return;
        }
        DocumentReference member = db.collection("institutions").document(collegeId)
                .collection("members").document(user.getUid());
        member.get().addOnSuccessListener(snapshot -> {
            if (snapshot.exists()) {
                String role = snapshot.getString("role");
                if ("student".equals(role)) {
                    callback.onResult("College account active · attendance and feedback sync automatically.", true);
                } else {
                    callback.onResult("This account is not registered with the college as a student.", false);
                }
                return;
            }
            db.collection("institutions").document(collegeId)
                    .collection("enrollmentRequests").document(user.getUid())
                    .get().addOnSuccessListener(request -> {
                        if (request.exists() && "PENDING".equals(request.getString("status"))) {
                            callback.onResult("Access request submitted · waiting for college activation.", false);
                        } else {
                            callback.onResult("Your account is signed in. Request student access from your college.", false);
                        }
                    }).addOnFailureListener(error ->
                            callback.onResult("Could not check college access. " + safeMessage(error), false));
        }).addOnFailureListener(error ->
                callback.onResult("Could not check college access. " + safeMessage(error), false));
    }

    public static void requestAccess(Context context, SharedPreferences preferences,
                                     ActionCallback callback) {
        String collegeId = CollegeCatalog.normalize(
                preferences.getString("college_id", CollegeCatalog.NMIET));
        if (CollegeCatalog.CUSTOM.equals(collegeId)) {
            callback.onResult(false, "Importing a personal timetable does not enrol you in a college.");
            return;
        }
        FirebaseAuth auth = auth(context);
        FirebaseFirestore db = firestore(context);
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null || db == null) {
            callback.onResult(false, "Connect your NextBell account first.");
            return;
        }
        if (!bindLocalRecordsToUser(preferences, user)) {
            callback.onResult(false, "Campus records were reset because this device is now using a different account. You can continue with a fresh student record.");
            return;
        }

        Map<String, Object> request = new HashMap<>();
        request.put("studentUid", user.getUid());
        request.put("email", user.getEmail() == null ? "" : user.getEmail());
        request.put("studentName", preferences.getString("name", ""));
        request.put("rollNumber", preferences.getInt("roll_number", -1));
        request.put("divisionId", preferences.getString("division", "B"));
        request.put("batchId", CollegeCatalog.DYPIT.equals(collegeId)
                ? preferences.getString("practical_group", "")
                : CollegeScheduleData.batchForRoll(collegeId,
                    preferences.getString("division", "B"),
                    preferences.getInt("roll_number", -1)));
        request.put("departmentId", preferences.getString("department_id", ""));
        request.put("institutionId", collegeId);
        request.put("status", "PENDING");
        request.put("requestedAtMs", System.currentTimeMillis());
        request.put("source", "nextbell-student-app");
        db.collection("institutions").document(collegeId)
                .collection("enrollmentRequests").document(user.getUid())
                .set(request, SetOptions.merge())
                .addOnSuccessListener(unused ->
                        callback.onResult(true, "Your college access request has been submitted."))
                .addOnFailureListener(error ->
                        callback.onResult(false, "Could not submit your request. " + safeMessage(error)));
    }

    /** Replays local-first records after a student account is signed in and enrolled. */
    public static void syncPending(Context context, SharedPreferences preferences) {
        String collegeId = CollegeCatalog.normalize(
                preferences.getString("college_id", CollegeCatalog.NMIET));
        if (CollegeCatalog.CUSTOM.equals(collegeId)) return;
        FirebaseAuth auth = auth(context);
        FirebaseFirestore db = firestore(context);
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null || db == null) return;
        if (!bindLocalRecordsToUser(preferences, user)) return;

        db.collection("institutions").document(collegeId).collection("members")
                .document(user.getUid()).get().addOnSuccessListener(member -> {
                    if (!member.exists() || !"student".equals(member.getString("role"))) return;
                    String departmentId = value(member.getString("departmentId"));
                    for (CampusAttendanceStore.AttendanceRecord record
                            : CampusAttendanceStore.loadAttendance(preferences)) {
                        if (collegeId.equals(record.session.institutionId)) {
                            writeAttendance(db, user, preferences, record.session,
                                    record.status, record.recordedAtMs, departmentId);
                        }
                    }
                    for (CampusAttendanceStore.FeedbackRecord record
                            : CampusAttendanceStore.loadFeedback(preferences)) {
                        if (collegeId.equals(record.session.institutionId)) {
                            writeFeedback(db, user, preferences, record, departmentId);
                        }
                    }
                }).addOnFailureListener(error ->
                        Log.w(TAG, "Campus records remain saved locally; cloud sync will retry.", error));
    }

    public static void submitAttendance(Context context, SharedPreferences preferences,
                                        CampusAttendanceStore.Session session, String status) {
        if (session == null || (!CampusAttendanceStore.PRESENT.equals(status)
                && !CampusAttendanceStore.ABSENT.equals(status))) return;
        FirebaseAuth auth = auth(context);
        FirebaseFirestore db = firestore(context);
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null || db == null) return;
        if (!bindLocalRecordsToUser(preferences, user)) return;
        db.collection("institutions").document(session.institutionId).collection("members")
                .document(user.getUid()).get().addOnSuccessListener(member -> {
                    if (member.exists() && "student".equals(member.getString("role"))) {
                        writeAttendance(db, user, preferences, session, status,
                                System.currentTimeMillis(), value(member.getString("departmentId")));
                    }
                });
    }

    public static void submitFeedback(Context context, SharedPreferences preferences,
                                      CampusAttendanceStore.FeedbackRecord record) {
        if (record == null) return;
        FirebaseAuth auth = auth(context);
        FirebaseFirestore db = firestore(context);
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null || db == null) return;
        if (!bindLocalRecordsToUser(preferences, user)) return;
        db.collection("institutions").document(record.session.institutionId).collection("members")
                .document(user.getUid()).get().addOnSuccessListener(member -> {
                    if (member.exists() && "student".equals(member.getString("role"))) {
                        writeFeedback(db, user, preferences, record,
                                value(member.getString("departmentId")));
                    }
                });
    }

    private static void writeAttendance(FirebaseFirestore db, FirebaseUser user,
                                        SharedPreferences preferences,
                                        CampusAttendanceStore.Session session,
                                        String status, long recordedAtMs, String departmentId) {
        Map<String, Object> data = baseRecord(user, preferences, session, departmentId);
        data.put("status", status);
        data.put("recordedAtMs", recordedAtMs);
        data.put("source", "student-self-report");
        String recordId = session.id + "_" + user.getUid();
        if (isMarkedSynced(preferences, KEY_SYNCED_ATTENDANCE_IDS, recordId)) return;
        String workId = "attendance:" + user.getUid() + ":" + recordId;
        if (!beginWrite(workId)) return;

        DocumentReference target = db.collection("institutions").document(session.institutionId)
                .collection("attendance").document(recordId);
        target.get().addOnSuccessListener(existing -> {
            // Trusted functions may attach teacherUid after creation; never
            // merge a student payload back over that mapping.
            if (existing.exists()) {
                markSynced(preferences, KEY_SYNCED_ATTENDANCE_IDS, recordId);
                endWrite(workId);
                return;
            }
            target.set(data)
                    .addOnSuccessListener(unused -> {
                        markSynced(preferences, KEY_SYNCED_ATTENDANCE_IDS, recordId);
                        endWrite(workId);
                    })
                    .addOnFailureListener(error -> {
                        endWrite(workId);
                        Log.w(TAG, "Attendance remains local and will retry when access is available.", error);
                    });
        }).addOnFailureListener(error -> {
            endWrite(workId);
            Log.w(TAG, "Could not check attendance sync status; the local record is retained.", error);
        });
    }

    private static void writeFeedback(FirebaseFirestore db, FirebaseUser user,
                                      SharedPreferences preferences,
                                      CampusAttendanceStore.FeedbackRecord record,
                                      String departmentId) {
        Map<String, Object> data = baseRecord(user, preferences, record.session, departmentId);
        java.util.List<Integer> ratings = new java.util.ArrayList<>();
        for (int rating : record.ratings) ratings.add(rating);
        data.put("ratings", ratings);
        data.put("comment", record.comment);
        data.put("submittedAtMs", record.submittedAtMs);
        // Raw responses are immutable; staff read only server-produced aggregates.
        String recordId = record.session.id + "_" + user.getUid();
        if (isMarkedSynced(preferences, KEY_SYNCED_FEEDBACK_IDS, recordId)) return;
        String workId = "feedback:" + user.getUid() + ":" + recordId;
        if (!beginWrite(workId)) return;

        DocumentReference target = db.collection("institutions").document(record.session.institutionId)
                .collection("feedbackResponses").document(recordId);
        target.get().addOnSuccessListener(existing -> {
            if (existing.exists()) {
                markSynced(preferences, KEY_SYNCED_FEEDBACK_IDS, recordId);
                endWrite(workId);
                return;
            }
            target.set(data)
                    .addOnSuccessListener(unused -> {
                        markSynced(preferences, KEY_SYNCED_FEEDBACK_IDS, recordId);
                        endWrite(workId);
                    })
                    .addOnFailureListener(error -> {
                        endWrite(workId);
                        Log.w(TAG, "Feedback remains local and will retry when access is available.", error);
                    });
        }).addOnFailureListener(error -> {
            endWrite(workId);
            Log.w(TAG, "Could not check feedback sync status; the local response is retained.", error);
        });
    }

    private static boolean isMarkedSynced(
            SharedPreferences preferences, String key, String recordId) {
        Set<String> synced = preferences.getStringSet(key, Collections.emptySet());
        return synced != null && synced.contains(recordId);
    }

    private static void markSynced(
            SharedPreferences preferences, String key, String recordId) {
        Set<String> synced = new HashSet<>(
                preferences.getStringSet(key, Collections.emptySet()));
        synced.add(recordId);
        preferences.edit().putStringSet(key, synced).apply();
    }

    private static boolean beginWrite(String workId) {
        synchronized (IN_FLIGHT_WRITES) {
            return IN_FLIGHT_WRITES.add(workId);
        }
    }

    private static void endWrite(String workId) {
        synchronized (IN_FLIGHT_WRITES) {
            IN_FLIGHT_WRITES.remove(workId);
        }
    }

    private static Map<String, Object> baseRecord(FirebaseUser user,
                                                   SharedPreferences preferences,
                                                   CampusAttendanceStore.Session session,
                                                   String departmentId) {
        Map<String, Object> data = new HashMap<>();
        data.put("studentUid", user.getUid());
        data.put("studentName", preferences.getString("name", ""));
        data.put("rollNumber", preferences.getInt("roll_number", -1));
        data.put("institutionId", session.institutionId);
        data.put("departmentId", departmentId);
        data.put("divisionId", session.divisionId);
        data.put("batchId", session.batchId);
        data.put("sessionId", session.id);
        data.put("sessionDate", session.date.toString());
        data.put("subject", session.subject);
        data.put("subjectCode", session.subjectCode);
        data.put("teacherName", session.teacherName);
        data.put("teacherUid", "");
        data.put("room", session.room);
        data.put("startsAt", session.start);
        data.put("endsAt", session.end);
        data.put("schemaVersion", 1L);
        return data;
    }

    private static String value(String raw) { return raw == null ? "" : raw.trim(); }

    private static String safeMessage(Exception error) {
        if (error == null || error.getLocalizedMessage() == null) return "Please try again.";
        String message = error.getLocalizedMessage();
        return message.length() > 140 ? message.substring(0, 140) : message;
    }
}
