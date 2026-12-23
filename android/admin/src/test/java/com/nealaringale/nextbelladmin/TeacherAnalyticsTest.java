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

    @Test public void paceIndexUsesThreeAsIdealAndKeepsExtremesVisible() {
        assertEquals(100, TeacherAnalytics.paceFitIndex(3d));
        assertEquals(50, TeacherAnalytics.paceFitIndex(2d));
        assertEquals(0, TeacherAnalytics.paceFitIndex(5d));
        assertEquals(-1, TeacherAnalytics.paceFitIndex(Double.NaN));
    }

    @Test public void gradeAndAttendanceBandsAreConsistent() {
        assertEquals("Critical support", TeacherAnalytics.gradeBand(35));
        assertEquals("Strong", TeacherAnalytics.gradeBand(80));
        assertEquals("HIGH", TeacherAnalytics.attendanceRisk(60));
        assertEquals("WATCH", TeacherAnalytics.attendanceRisk(70));
        assertEquals("OK", TeacherAnalytics.attendanceRisk(85));
    }
}
