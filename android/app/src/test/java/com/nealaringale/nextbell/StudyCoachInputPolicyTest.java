package com.nealaringale.nextbell;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StudyCoachInputPolicyTest {
    @Test
    public void rejectsEmptyAndOversizedTopics() {
        assertNotNull(StudyCoachInputPolicy.validate(null));
        assertNotNull(StudyCoachInputPolicy.validate("   "));
        assertNotNull(StudyCoachInputPolicy.validate(
                new String(new char[StudyCoachInputPolicy.MAX_TOPIC_CHARS + 1]).replace('\0', 'x')));
    }

    @Test
    public void rejectsLikelyContactAndIdentifierData() {
        assertNotNull(StudyCoachInputPolicy.validate("Email neal@example.com"));
        assertNotNull(StudyCoachInputPolicy.validate("Call me at +91 9876543210"));
        assertNotNull(StudyCoachInputPolicy.validate("Student ID 123456789"));
    }

    @Test
    public void allowsNormalAcademicTopics() {
        assertNull(StudyCoachInputPolicy.validate("Eigenvalues and eigenvectors"));
        assertNull(StudyCoachInputPolicy.validate("Heisenberg uncertainty principle"));
    }

    @Test
    public void promptModesHaveDistinctStudyTasks() {
        String explain = StudyCoachInputPolicy.buildPrompt(
                "Explain concept", "Eigenvalues");
        String plan = StudyCoachInputPolicy.buildPrompt(
                "Build a study plan", "Eigenvalues");
        String quiz = StudyCoachInputPolicy.buildPrompt(
                "Practice quiz", "Eigenvalues");

        assertTrue(explain.contains("worked example"));
        assertTrue(plan.contains("5-day study plan"));
        assertTrue(quiz.contains("exactly 5 progressive practice questions"));
        assertTrue(explain.contains("Eigenvalues"));
    }

    @Test
    public void dailyLimitIsConservative() {
        assertEquals(5, StudyCoachInputPolicy.MAX_REQUESTS_PER_DAY);
    }
}
