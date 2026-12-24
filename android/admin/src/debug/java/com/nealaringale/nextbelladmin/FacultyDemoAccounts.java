package com.nealaringale.nextbelladmin;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Temporary offline evaluation accounts. This source exists only in the debug APK.
 * These credentials must never be used for institutional data or production access.
 */
final class FacultyDemoAccounts {
    static final class Account {
        final String username;
        final String password;
        final String teacherName;
        final String subject;
        final String subjectCode;
        final String department;

        Account(String username, String password, String teacherName,
                String subject, String subjectCode, String department) {
            this.username = username;
            this.password = password;
            this.teacherName = teacherName;
            this.subject = subject;
            this.subjectCode = subjectCode;
            this.department = department;
        }
    }

    private static final List<Account> ACCOUNTS = Collections.unmodifiableList(Arrays.asList(
            new Account("vrushali.gujar", "Try#LAM-7Qm26", "Prof. Vrushali Gujar",
                    "Linear Algebra & Mathematics", "FE25BS101", "First Year Engineering"),
            new Account("rupali.jagnade", "Try#PHY-4Nk82", "Prof. Rupali Jagnade",
                    "Engineering Physics", "FE25BS102", "First Year Engineering"),
            new Account("arti.bindu", "Try#EEE-9Rt51", "Prof. Arti S. Bindu",
                    "Basic Electrical Engineering", "FE25ES102", "First Year Engineering"),
            new Account("santosh.dabhole", "Try#EG-3Wp74", "Prof. Santosh Dabhole",
                    "Engineering Graphics", "FE25ES103", "First Year Engineering"),
            new Account("sanket.sontakke", "Try#FPL-6Jx28", "Prof. Sanket Sontakke",
                    "Fundamentals of Programming", "FE25ES105", "First Year Engineering"),
            new Account("mujaid.shaikh", "Try#DTI-8Lv43", "Prof. Mujaid Shaikh",
                    "Design Thinking & Innovation", "FE25VS101", "First Year Engineering"),
            new Account("amol.bade", "Try#CS-2Bd95", "Prof. Amol Bade",
                    "Communication Skills", "FE25AE101", "First Year Engineering")
    ));

    private FacultyDemoAccounts() { }

    static boolean isEnabled() {
        return true;
    }

    static Account authenticate(String username, String password) {
        if (username == null || password == null) return null;
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        for (Account account : ACCOUNTS) {
            if (account.username.equals(normalized) && account.password.equals(password)) {
                return account;
            }
        }
        return null;
    }

    static Account findByUsername(String username) {
        if (username == null) return null;
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        for (Account account : ACCOUNTS) {
            if (account.username.equals(normalized)) return account;
        }
        return null;
    }

    static List<Account> all() {
        return ACCOUNTS;
    }
}
