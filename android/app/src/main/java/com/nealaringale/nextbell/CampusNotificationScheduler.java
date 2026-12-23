package com.nealaringale.nextbell;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Schedules a ten-minute attendance prompt and an after-class feedback reminder. */
public final class CampusNotificationScheduler {
    private static final String KEY_ALARMS = "campus_scheduled_alarm_ids";
    private CampusNotificationScheduler() {}

    public static void scheduleUpcoming(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("nextbell_profile", Context.MODE_PRIVATE);
        cancel(context, prefs);
        String collegeId = CollegeCatalog.normalize(prefs.getString("college_id", CollegeCatalog.NMIET));
        if (CollegeCatalog.CUSTOM.equals(collegeId)) return;

        int roll = prefs.getInt("roll_number", -1);
        if (roll < 1) return;
        String division = prefs.getString("division", "B");
        String practicalGroup = prefs.getString("practical_group", "");
        String batch = CollegeCatalog.DYPIT.equals(collegeId)
                ? practicalGroup
                : CollegeScheduleData.batchForRoll(collegeId, division, roll);
        ZoneId zone = ZoneId.of("Asia/Kolkata");
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;

        long now = System.currentTimeMillis();
        LocalDate today = LocalDate.now(zone);
        Set<String> scheduled = new HashSet<>();
        for (int offset = 0; offset < 15; offset++) {
            LocalDate date = today.plusDays(offset);
            List<TimetableData.ClassItem> classes = CollegeScheduleData.forDate(
                    collegeId, division, roll, practicalGroup, date);
            for (TimetableData.ClassItem item : classes) {
                if (item == null || !item.isAcademic()) continue;
                CampusAttendanceStore.Session session =
                        CampusAttendanceStore.Session.from(collegeId, division, roll, batch, date, item);
                if (session == null) continue;

                long endMillis = LocalDateTime.of(date, LocalTime.parse(item.end))
                        .atZone(zone).toInstant().toEpochMilli();
                long attendanceMillis = endMillis - 10L * 60L * 1000L;
                String currentStatus = CampusAttendanceStore.attendanceStatus(prefs, session.id);
                if (attendanceMillis > now) {
                    schedule(manager, context, session,
                            CampusNotificationReceiver.ACTION_ATTENDANCE_PROMPT,
                            attendanceMillis, "attendance:" + session.id);
                    scheduled.add("attendance:" + session.id);
                } else if (now < endMillis && currentStatus.isEmpty()) {
                    // Rebuild after reboot/app update or a late app launch: surface the
                    // prompt immediately while the lecture is still within its window.
                    schedule(manager, context, session,
                            CampusNotificationReceiver.ACTION_ATTENDANCE_PROMPT,
                            now + 1_000L, "attendance:" + session.id);
                    scheduled.add("attendance:" + session.id);
                }
                String feedbackKey = "feedback:" + session.id;
                if (endMillis > now) {
                    schedule(manager, context, session,
                            CampusNotificationReceiver.ACTION_FEEDBACK_PROMPT,
                            endMillis, feedbackKey);
                    scheduled.add(feedbackKey);
                } else if (CampusAttendanceStore.PRESENT.equals(currentStatus)
                        && !CampusAttendanceStore.hasFeedback(prefs, session.id)) {
                    // If the app was inactive at lecture end, recover the feedback reminder.
                    schedule(manager, context, session,
                            CampusNotificationReceiver.ACTION_FEEDBACK_PROMPT,
                            now + 1_000L, feedbackKey);
                    scheduled.add(feedbackKey);
                }
            }
        }
        prefs.edit().putStringSet(KEY_ALARMS, scheduled).apply();
    }

    private static void schedule(AlarmManager manager, Context context,
                                 CampusAttendanceStore.Session session,
                                 String action, long triggerAt, String stableId) {
        Intent intent = CampusNotificationReceiver.intent(context, action, session);
        PendingIntent pending = PendingIntent.getBroadcast(context, requestCode(stableId),
                intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending);
    }

    private static void cancel(Context context, SharedPreferences prefs) {
        Set<String> ids = prefs.getStringSet(KEY_ALARMS, new HashSet<>());
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager != null) {
            for (String id : ids) {
                boolean attendance = id.startsWith("attendance:");
                String sessionId = id.substring(id.indexOf(':') + 1);
                Intent intent = new Intent(context, CampusNotificationReceiver.class);
                intent.setAction(attendance
                        ? CampusNotificationReceiver.ACTION_ATTENDANCE_PROMPT
                        : CampusNotificationReceiver.ACTION_FEEDBACK_PROMPT);
                PendingIntent pending = PendingIntent.getBroadcast(context, requestCode(id),
                        intent, PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pending != null) {
                    manager.cancel(pending);
                    pending.cancel();
                }
            }
        }
        prefs.edit().remove(KEY_ALARMS).apply();
    }

    private static int requestCode(String value) {
        return value.hashCode() & 0x7fffffff;
    }
}
