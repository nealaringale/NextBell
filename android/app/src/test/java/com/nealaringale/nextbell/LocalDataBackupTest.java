package com.nealaringale.nextbell;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LocalDataBackupTest {
    @Test
    public void allowsPortableStudentDataKeys() {
        assertTrue(LocalDataBackup.isPortablePreferenceKey("student_name"));
        assertTrue(LocalDataBackup.isPortablePreferenceKey("custom_timetable_json"));
        assertTrue(LocalDataBackup.isPortablePreferenceKey("attendance_records"));
        assertTrue(LocalDataBackup.isPortablePreferenceKey("expense_ledger"));
        assertTrue(LocalDataBackup.isPortablePreferenceKey("theme_index"));
    }

    @Test
    public void rejectsPermissionConsentAndRuntimeKeys() {
        assertFalse(LocalDataBackup.isPortablePreferenceKey("sms_transaction_tracking_enabled"));
        assertFalse(LocalDataBackup.isPortablePreferenceKey("payment_notification_tracking_enabled"));
        assertFalse(LocalDataBackup.isPortablePreferenceKey("payment_listener_connected"));
        assertFalse(LocalDataBackup.isPortablePreferenceKey("payment_alert_last_result"));
        assertFalse(LocalDataBackup.isPortablePreferenceKey("notification_permission_requested"));
        assertFalse(LocalDataBackup.isPortablePreferenceKey("study_coach_daily_count"));
        assertFalse(LocalDataBackup.isPortablePreferenceKey("firebase_runtime_state"));
    }

    @Test
    public void distinguishesMalformedKeysFromProtectedLegacyKeys() {
        assertTrue(LocalDataBackup.isValidPreferenceKey("sms_transaction_tracking_enabled"));
        assertFalse(LocalDataBackup.isPortablePreferenceKey("sms_transaction_tracking_enabled"));
        assertFalse(LocalDataBackup.isValidPreferenceKey("student\tname"));
    }

    @Test
    public void rejectsMalformedPreferenceKeys() {
        assertFalse(LocalDataBackup.isPortablePreferenceKey(null));
        assertFalse(LocalDataBackup.isPortablePreferenceKey(""));
        assertFalse(LocalDataBackup.isPortablePreferenceKey(new String(new char[151]).replace('\0', 'x')));
        assertFalse(LocalDataBackup.isPortablePreferenceKey("student\nname"));
    }
}
