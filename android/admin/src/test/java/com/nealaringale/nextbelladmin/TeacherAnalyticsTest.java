package com.nealaringale.nextbelladmin;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TeacherAnalyticsTest {
    @Test public void meanIgnoresNullAndNonFiniteValues() {
        assertEquals(4d, TeacherAnalytics.mean(Arrays.asList(3d, null, 5d)), 0.0001d);
        assertTrue(Double.isNaN(TeacherAnalytics.mean(Collections.emptyList())));
    }

    @Test public void attendanceNeverDividesByZeroOrExceedsBounds() {
        assertEquals(0, TeacherAnalytics.attendancePercentage(0, 0));
        assertEquals(75, TeacherAnalytics.attendancePercentage(3, 4));
        assertEquals(100, TeacherAnalytics.attendancePercentage(5, 4));
    }

    @Test public void ratingDistributionCountsOnlyValidOneToFiveValues() {
        assertArrayEquals(new int[]{1, 0, 1, 0, 2},
                TeacherAnalytics.distribution(Arrays.asList(1, 3, 5, 5, 0, 7, null)));
    }

    @Test public void paceIndexScoresIndividualResponsesBeforeAveraging() {
        assertEquals(100, TeacherAnalytics.paceFitIndex(new int[]{0, 0, 5, 0, 0}));
        assertEquals(50, TeacherAnalytics.paceFitIndex(new int[]{0, 5, 0, 0, 0}));
        assertEquals(0, TeacherAnalytics.paceFitIndex(new int[]{5, 0, 0, 0, 5}));
        assertEquals(-1, TeacherAnalytics.paceFitIndex(new int[]{0, 0, 0, 0, 0}));
        assertEquals(-1, TeacherAnalytics.paceFitIndex((int[]) null));
    }

    @Test public void listPaceFitUsesTheFullDistribution() {
        assertEquals(0, TeacherAnalytics.paceFitIndex(Arrays.asList(1, 1, 5, 5)));
        assertEquals(100, TeacherAnalytics.paceFitIndex(Arrays.asList(3, 3, 3)));
    }

    @Test public void gradeAndAttendanceBandsAreConsistent() {
        assertEquals("Critical support", TeacherAnalytics.gradeBand(35));
        assertEquals("Strong", TeacherAnalytics.gradeBand(80));
        assertEquals("HIGH", TeacherAnalytics.attendanceRisk(60));
        assertEquals("WATCH", TeacherAnalytics.attendanceRisk(70));
        assertEquals("OK", TeacherAnalytics.attendanceRisk(85));
    }
}
