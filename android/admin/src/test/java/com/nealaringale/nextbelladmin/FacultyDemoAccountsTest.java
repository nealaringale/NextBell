package com.nealaringale.nextbelladmin;

import org.junit.Test;

import static org.junit.Assert.*;

public class FacultyDemoAccountsTest {
    @Test
    public void exposesSevenUniqueTeacherAccountsWithSubjectScopes() {
        assertEquals(7, FacultyDemoAccounts.all().size());
        java.util.HashSet<String> usernames = new java.util.HashSet<>();
        java.util.HashSet<String> subjects = new java.util.HashSet<>();
        for (FacultyDemoAccounts.Account account : FacultyDemoAccounts.all()) {
            assertTrue(usernames.add(account.username));
            assertFalse(account.password.isEmpty());
            assertFalse(account.subjectCode.isEmpty());
        }
        for (FacultyDemoAccounts.Account account : FacultyDemoAccounts.all()) {
            assertTrue(subjects.add(account.subjectCode));
        }
    }

    @Test
    public void authenticatesOnlyExactUsernameAndPasswordPair() {
        assertNotNull(FacultyDemoAccounts.authenticate("VRUSHALI.GUJAR", "Try#LAM-7Qm26"));
        assertNull(FacultyDemoAccounts.authenticate("vrushali.gujar", "wrong-password"));
        assertNull(FacultyDemoAccounts.authenticate("unknown.teacher", "Try#LAM-7Qm26"));
    }

    @Test
    public void eachAccountIsScopedToItsOwnSubject() {
        FacultyDemoAccounts.Account physics =
                FacultyDemoAccounts.authenticate("rupali.jagnade", "Try#PHY-4Nk82");
        assertNotNull(physics);
        assertEquals("FE25BS102", physics.subjectCode);
        assertEquals("Engineering Physics", physics.subject);
    }
}
