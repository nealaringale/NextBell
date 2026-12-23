package com.nealaringale.nextbell;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Handles scheduled campus prompts and the one-tap self-reported attendance action. */
public class CampusNotificationReceiver extends BroadcastReceiver {
    public static final String ACTION_ATTENDANCE_PROMPT = "com.nealaringale.nextbell.CAMPUS_ATTENDANCE_PROMPT";
    public static final String ACTION_FEEDBACK_PROMPT = "com.nealaringale.nextbell.CAMPUS_FEEDBACK_PROMPT";
    public static final String ACTION_MARK_PRESENT = "com.nealaringale.nextbell.CAMPUS_MARK_PRESENT";
    public static final String CHANNEL_ID = "nextbell_campus";
    private static final String EXTRA_SESSION_ID = "campus_session_id";
    private static final String EXTRA_COLLEGE = "campus_college";
    private static final String EXTRA_DIVISION = "campus_division";
    private static final String EXTRA_BATCH = "campus_batch";
    private static final String EXTRA_SUBJECT = "campus_subject";
    private static final String EXTRA_CODE = "campus_code";
    private static final String EXTRA_TEACHER = "campus_teacher";
    private static final String EXTRA_ROOM = "campus_room";
    private static final String EXTRA_START = "campus_start";
    private static final String EXTRA_END = "campus_end";
    private static final String EXTRA_DATE = "campus_date";

    public static Intent intent(Context context, String action,
                                CampusAttendanceStore.Session session) {
        Intent intent = new Intent(context, CampusNotificationReceiver.class);
        intent.setAction(action);
        putSession(intent, session);
        return intent;
    }

    private static void putSession(Intent intent, CampusAttendanceStore.Session session) {
        intent.putExtra(EXTRA_SESSION_ID, session.id);
        intent.putExtra(EXTRA_COLLEGE, session.institutionId);
        intent.putExtra(EXTRA_DIVISION, session.divisionId);
        intent.putExtra(EXTRA_BATCH, session.batchId);
        intent.putExtra(EXTRA_SUBJECT, session.subject);
        intent.putExtra(EXTRA_CODE, session.subjectCode);
        intent.putExtra(EXTRA_TEACHER, session.teacherName);
        intent.putExtra(EXTRA_ROOM, session.room);
        intent.putExtra(EXTRA_START, session.start);
        intent.putExtra(EXTRA_END, session.end);
        intent.putExtra(EXTRA_DATE, session.date.toString());
    }

    private static CampusAttendanceStore.Session readSession(Intent intent) {
        try {
            return new CampusAttendanceStore.Session(
                    intent.getStringExtra(EXTRA_SESSION_ID),
                    intent.getStringExtra(EXTRA_COLLEGE),
                    intent.getStringExtra(EXTRA_DIVISION),
                    intent.getStringExtra(EXTRA_BATCH),
                    intent.getStringExtra(EXTRA_SUBJECT),
                    intent.getStringExtra(EXTRA_CODE),
                    intent.getStringExtra(EXTRA_TEACHER),
                    intent.getStringExtra(EXTRA_ROOM),
                    intent.getStringExtra(EXTRA_START),
                    intent.getStringExtra(EXTRA_END),
                    LocalDate.parse(intent.getStringExtra(EXTRA_DATE)));
        } catch (Exception ignored) {
            return null;
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        ensureChannel(context);
        CampusAttendanceStore.Session session = readSession(intent);
        if (session == null) return;

        switch (intent.getAction()) {
            case ACTION_ATTENDANCE_PROMPT:
                showAttendancePrompt(context, session);
                break;
            case ACTION_FEEDBACK_PROMPT:
                showFeedbackPrompt(context, session);
                break;
            case ACTION_MARK_PRESENT:
                markPresent(context, session);
                break;
            default:
                break;
        }
    }

    private void showAttendancePrompt(Context context, CampusAttendanceStore.Session session) {
        SharedPreferences preferences = context.getSharedPreferences(
                "nextbell_profile", Context.MODE_PRIVATE);
        if (!CampusAttendanceStore.attendanceStatus(preferences, session.id).isEmpty()) return;
        Intent actionIntent = intent(context, ACTION_MARK_PRESENT, session);
        PendingIntent markPresent = PendingIntent.getBroadcast(context,
                notificationId(session.id) + 17, actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return;
        android.app.Notification.Builder builder = builder(context)
                .setContentTitle("Your lecture ends in 10 minutes")
                .setContentText(session.subject + " · " + session.start + "–" + session.end)
                .setStyle(new android.app.Notification.BigTextStyle().bigText(
                        session.subject + "\n" + session.start + "–" + session.end
                                + (session.room.isEmpty() ? "" : " · " + session.room)
                                + "\nConfirm your attendance for this lecture."))
                .addAction(new android.app.Notification.Action.Builder(
                        null, "MARK PRESENT", markPresent).build())
                .setContentIntent(openCampus(context))
                .setAutoCancel(true);
        manager.notify(notificationId(session.id), builder.build());
    }

    private void showFeedbackPrompt(Context context, CampusAttendanceStore.Session session) {
        SharedPreferences preferences = context.getSharedPreferences(
                "nextbell_profile", Context.MODE_PRIVATE);
        if (!CampusAttendanceStore.PRESENT.equals(
                CampusAttendanceStore.attendanceStatus(preferences, session.id))
                || CampusAttendanceStore.hasFeedback(preferences, session.id)) return;
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return;
        android.app.Notification notification = builder(context)
                .setContentTitle("How was your lecture?")
                .setContentText("Share feedback on " + session.subject)
                .setStyle(new android.app.Notification.BigTextStyle().bigText(
                        "Your lecture has ended. Take a minute to share constructive feedback."))
                .setContentIntent(openCampus(context))
                .setAutoCancel(true)
                .build();
        manager.notify(notificationId(session.id) + 1, notification);
    }

    private void markPresent(Context context, CampusAttendanceStore.Session session) {
        SharedPreferences preferences = context.getSharedPreferences(
                "nextbell_profile", Context.MODE_PRIVATE);
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        manager.cancel(notificationId(session.id));

        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        if (!CampusAttendanceStore.isPresentWindowOpen(session, now)) {
            android.app.Notification expired = builder(context)
                    .setContentTitle("Attendance window closed")
                    .setContentText("Open NextBell to review this lecture.")
                    .setContentIntent(openCampus(context))
                    .setAutoCancel(true)
                    .build();
            manager.notify(notificationId(session.id) + 2, expired);
            return;
        }

        // Resolve account changes before checking local status, so an old
        // user's saved status cannot block the new user's fresh attendance.
        CampusCloudRepository.prepareLocalRecordsForCurrentUser(context, preferences);
        if (!CampusAttendanceStore.attendanceStatus(preferences, session.id).isEmpty()) {
            android.app.Notification existing = builder(context)
                    .setContentTitle("Attendance already recorded")
                    .setContentText(session.subject + " · Your choice is saved.")
                    .setContentIntent(openCampus(context))
                    .setAutoCancel(true)
                    .build();
            manager.notify(notificationId(session.id) + 2, existing);
            return;
        }

        boolean saved = CampusAttendanceStore.recordAttendance(
                preferences, session, CampusAttendanceStore.PRESENT);
        if (saved) {
            CampusCloudRepository.submitAttendance(context, preferences, session,
                    CampusAttendanceStore.PRESENT);
        }
        android.app.Notification notification = builder(context)
                .setContentTitle(saved ? "Attendance saved" : "Could not save attendance")
                .setContentText(saved
                        ? session.subject + " · Present"
                        : "Open NextBell and try again.")
                .setContentIntent(openCampus(context))
                .setAutoCancel(true)
                .build();
        manager.notify(notificationId(session.id) + 2, notification);
    }

    private PendingIntent openCampus(Context context) {
        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra(MainActivity.EXTRA_OPEN_CAMPUS, true);
        return PendingIntent.getActivity(context, 7719, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private android.app.Notification.Builder builder(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new android.app.Notification.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_nextbell_notification)
                    .setCategory(android.app.Notification.CATEGORY_REMINDER)
                    .setPriority(android.app.Notification.PRIORITY_HIGH);
        }
        return new android.app.Notification.Builder(context)
                .setSmallIcon(R.drawable.ic_nextbell_notification)
                .setCategory(android.app.Notification.CATEGORY_REMINDER)
                .setPriority(android.app.Notification.PRIORITY_HIGH);
    }

    private void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                "Campus attendance & feedback", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Lecture attendance prompts and post-lecture feedback reminders.");
        manager.createNotificationChannel(channel);
    }

    public static void dismissAttendancePrompt(Context context, String sessionId) {
        if (context == null || sessionId == null || sessionId.isEmpty()) return;
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.cancel(notificationId(sessionId));
    }

    private static int notificationId(String sessionId) {
        return 52000 + (sessionId.hashCode() & 0x0fff);
    }
}
