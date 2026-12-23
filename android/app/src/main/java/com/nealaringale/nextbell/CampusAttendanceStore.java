package com.nealaringale.nextbell;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Local-first student campus ledger. It deliberately stores only self-reported
 * attendance; classroom/proxy verification is a separate future capability.
 */
public final class CampusAttendanceStore {
    public static final String ATTENDANCE_KEY = "campus_attendance_v1";
    public static final String FEEDBACK_KEY = "campus_feedback_v1";
    public static final String PRESENT = "PRESENT";
    public static final String ABSENT = "ABSENT";

    public static final class Session {
        public final String id;
        public final String institutionId;
        public final String divisionId;
        public final String batchId;
        public final String subject;
        public final String subjectCode;
        public final String teacherName;
        public final String room;
        public final String start;
        public final String end;
        public final LocalDate date;

        public Session(String id, String institutionId, String divisionId, String batchId,
                       String subject, String subjectCode, String teacherName, String room,
                       String start, String end, LocalDate date) {
            this.id = clean(id, 100);
            this.institutionId = CollegeCatalog.normalize(institutionId);
            this.divisionId = clean(divisionId, 40);
            this.batchId = clean(batchId, 40);
            this.subject = clean(subject, 160);
            this.subjectCode = clean(subjectCode, 40);
            this.teacherName = clean(teacherName, 120);
            this.room = clean(room, 80);
            this.start = clean(start, 8);
            this.end = clean(end, 8);
            this.date = date;
        }

        public static Session from(String collegeId, String division, int rollNumber,
                                   String batch, LocalDate date,
                                   TimetableData.ClassItem item) {
            if (date == null || item == null || !item.isAcademic()) return null;
            String institution = CollegeCatalog.normalize(collegeId);
            String safeDivision = division == null ? "" : division.trim().toUpperCase(java.util.Locale.ENGLISH);
            String safeBatch = batch == null ? "" : batch.trim().toUpperCase(java.util.Locale.ENGLISH);
            String audience = item.audience == null || item.audience.trim().isEmpty()
                    || "COMMON".equalsIgnoreCase(item.audience.trim())
                    ? "COMMON"
                    : (item.batch == null || item.batch.trim().isEmpty()
                        ? item.audience.trim().toUpperCase(java.util.Locale.ENGLISH)
                        : item.batch.trim().toUpperCase(java.util.Locale.ENGLISH));
            // The same scheduled lecture must have the same ID for every student
            // in that lecture. Never include an individual roll number in this key.
            String identity = institution + "|" + date + "|" + item.id + "|"
                    + safeDivision + "|" + audience;
            String id = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8)).toString();
            return new Session(id, institution, safeDivision, safeBatch, item.subject,
                    item.code, item.teacher, item.room, item.start, item.end, date);
        }
    }

    public static final class AttendanceRecord {
        public final Session session;
        public final String status;
        public final long recordedAtMs;

        AttendanceRecord(Session session, String status, long recordedAtMs) {
            this.session = session;
            this.status = status;
            this.recordedAtMs = recordedAtMs;
        }
    }

    public static final class FeedbackRecord {
        public final Session session;
        public final int[] ratings;
        public final String comment;
        public final long submittedAtMs;

        FeedbackRecord(Session session, int[] ratings, String comment, long submittedAtMs) {
            this.session = session;
            this.ratings = ratings.clone();
            this.comment = comment;
            this.submittedAtMs = submittedAtMs;
        }
    }

    private CampusAttendanceStore() {}

    /**
     * Present can be self-reported only during the final ten minutes of the
     * scheduled lecture. The screen and notification action share this rule.
     */
    public static boolean isPresentWindowOpen(Session session, LocalDateTime now) {
        if (session == null || session.date == null || now == null
                || !session.date.equals(now.toLocalDate())) return false;
        try {
            LocalTime end = LocalTime.parse(session.end);
            LocalDateTime opensAt = LocalDateTime.of(session.date, end.minusMinutes(10));
            LocalDateTime endsAt = LocalDateTime.of(session.date, end);
            return !now.isBefore(opensAt) && now.isBefore(endsAt);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static boolean recordAttendance(SharedPreferences preferences, Session session,
                                           String status) {
        if (preferences == null || session == null
                || (!PRESENT.equals(status) && !ABSENT.equals(status))) return false;
        JSONArray current = safeArray(preferences, ATTENDANCE_KEY);
        JSONArray updated = new JSONArray();
        for (int i = 0; i < current.length(); i++) {
            JSONObject row = current.optJSONObject(i);
            if (row == null) continue;
            // A self-report is immutable after the first saved choice.
            if (session.id.equals(row.optString("sessionId"))) return false;
            updated.put(row);
        }
        try {
            JSONObject value = sessionJson(session);
            value.put("status", status);
            value.put("recordedAtMs", System.currentTimeMillis());
            updated.put(value);
            preferences.edit().putString(ATTENDANCE_KEY, updated.toString()).apply();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static String attendanceStatus(SharedPreferences preferences, String sessionId) {
        if (preferences == null || sessionId == null) return "";
        JSONArray values = safeArray(preferences, ATTENDANCE_KEY);
        for (int i = 0; i < values.length(); i++) {
            JSONObject row = values.optJSONObject(i);
            if (row != null && sessionId.equals(row.optString("sessionId"))) {
                String status = row.optString("status", "");
                return PRESENT.equals(status) || ABSENT.equals(status) ? status : "";
            }
        }
        return "";
    }

    public static List<AttendanceRecord> loadAttendance(SharedPreferences preferences) {
        List<AttendanceRecord> result = new ArrayList<>();
        JSONArray values = safeArray(preferences, ATTENDANCE_KEY);
        for (int i = 0; i < values.length(); i++) {
            JSONObject row = values.optJSONObject(i);
            if (row == null) continue;
            Session session = readSession(row);
            String status = row.optString("status", "");
            if (session == null || (!PRESENT.equals(status) && !ABSENT.equals(status))) continue;
            result.add(new AttendanceRecord(session, status, row.optLong("recordedAtMs", 0L)));
        }
        result.sort(Comparator.comparing((AttendanceRecord value) -> value.session.date).reversed()
                .thenComparing(value -> value.session.start, Comparator.reverseOrder()));
        return result;
    }

    public static boolean hasFeedback(SharedPreferences preferences, String sessionId) {
        if (preferences == null || sessionId == null) return false;
        JSONArray values = safeArray(preferences, FEEDBACK_KEY);
        for (int i = 0; i < values.length(); i++) {
            JSONObject row = values.optJSONObject(i);
            if (row != null && sessionId.equals(row.optString("sessionId"))) return true;
        }
        return false;
    }

    /** A feedback response can be submitted only once per local lecture session. */
    public static boolean saveFeedback(SharedPreferences preferences, Session session,
                                       int[] ratings, String comment) {
        if (preferences == null || session == null || ratings == null || ratings.length != 5
                || hasFeedback(preferences, session.id)) return false;
        for (int rating : ratings) if (rating < 1 || rating > 5) return false;

        JSONArray current = safeArray(preferences, FEEDBACK_KEY);
        try {
            JSONObject value = sessionJson(session);
            JSONArray scores = new JSONArray();
            for (int rating : ratings) scores.put(rating);
            value.put("ratings", scores);
            value.put("comment", clean(comment, 500));
            value.put("submittedAtMs", System.currentTimeMillis());
            current.put(value);
            preferences.edit().putString(FEEDBACK_KEY, current.toString()).apply();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static List<FeedbackRecord> loadFeedback(SharedPreferences preferences) {
        List<FeedbackRecord> result = new ArrayList<>();
        JSONArray values = safeArray(preferences, FEEDBACK_KEY);
        for (int i = 0; i < values.length(); i++) {
            JSONObject row = values.optJSONObject(i);
            if (row == null) continue;
            Session session = readSession(row);
            JSONArray rawRatings = row.optJSONArray("ratings");
            if (session == null || rawRatings == null || rawRatings.length() != 5) continue;
            int[] ratings = new int[5];
            boolean valid = true;
            for (int j = 0; j < 5; j++) {
                ratings[j] = rawRatings.optInt(j, 0);
                if (ratings[j] < 1 || ratings[j] > 5) valid = false;
            }
            if (!valid) continue;
            result.add(new FeedbackRecord(session, ratings,
                    clean(row.optString("comment", ""), 500),
                    row.optLong("submittedAtMs", 0L)));
        }
        result.sort(Comparator.comparingLong((FeedbackRecord value) -> value.submittedAtMs).reversed());
        return result;
    }

    public static List<AttendanceRecord> attendanceForSubject(
            SharedPreferences preferences, String subject) {
        List<AttendanceRecord> result = new ArrayList<>();
        if (subject == null) return result;
        for (AttendanceRecord record : loadAttendance(preferences)) {
            if (subject.equals(record.session.subject)) result.add(record);
        }
        return result;
    }

    public static int feedbackAverage(int[] ratings) {
        if (ratings == null || ratings.length == 0) return 0;
        int total = 0;
        for (int rating : ratings) total += rating;
        return Math.round(total / (float) ratings.length);
    }

    private static JSONObject sessionJson(Session session) throws Exception {
        JSONObject value = new JSONObject();
        value.put("sessionId", session.id);
        value.put("institutionId", session.institutionId);
        value.put("divisionId", session.divisionId);
        value.put("batchId", session.batchId);
        value.put("subject", session.subject);
        value.put("subjectCode", session.subjectCode);
        value.put("teacherName", session.teacherName);
        value.put("room", session.room);
        value.put("start", session.start);
        value.put("end", session.end);
        value.put("date", session.date.toString());
        return value;
    }

    private static Session readSession(JSONObject value) {
        try {
            String dateValue = value.optString("date", "");
            if (dateValue.isEmpty()) return null;
            return new Session(value.optString("sessionId", ""),
                    value.optString("institutionId", CollegeCatalog.NMIET),
                    value.optString("divisionId", ""), value.optString("batchId", ""),
                    value.optString("subject", ""), value.optString("subjectCode", ""),
                    value.optString("teacherName", ""), value.optString("room", ""),
                    value.optString("start", ""), value.optString("end", ""),
                    LocalDate.parse(dateValue));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static JSONArray safeArray(SharedPreferences preferences, String key) {
        try {
            return new JSONArray(preferences.getString(key, "[]"));
        } catch (Exception ignored) {
            return new JSONArray();
        }
    }

    static String clean(String value, int maxLength) {
        if (value == null) return "";
        String clean = value.trim().replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "");
        return clean.length() > maxLength ? clean.substring(0, maxLength) : clean;
    }
}
