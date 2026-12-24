package com.nealaringale.nextbelladmin;

import java.util.Collections;
import java.util.List;

/** Release-build stub: trial accounts are deliberately unavailable in production. */
final class FacultyDemoAccounts {
    static final class Account {
        final String username = "";
        final String password = "";
        final String teacherName = "";
        final String subject = "";
        final String subjectCode = "";
        final String department = "";
    }

    private FacultyDemoAccounts() { }

    static boolean isEnabled() { return false; }
    static Account authenticate(String username, String password) { return null; }
    static Account findByUsername(String username) { return null; }
    static List<Account> all() { return Collections.emptyList(); }
}
