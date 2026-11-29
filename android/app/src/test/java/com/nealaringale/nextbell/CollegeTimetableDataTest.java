package com.nealaringale.nextbell;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;
/** Regression tests for the supported NMIET First Year timetable package. */
public class CollegeTimetableDataTest {
    @Test public void catalogExposesOnlyNMIET() {
        assertEquals(CollegeCatalog.NMIET, CollegeCatalog.normalize(CollegeCatalog.NMIET));
        assertTrue(CollegeCatalog.isSupported(CollegeCatalog.NMIET));
        assertFalse(CollegeCatalog.isSupported("UNKNOWN"));
        assertEquals(1, CollegeCatalog.ids().length);
        assertEquals(1, CollegeCatalog.names().length);
    }
    @Test public void timetableExposesSixteenFirstYearDivisions() {
        assertEquals(5, CollegeScheduleData.days(CollegeCatalog.NMIET).length);
        assertEquals(16, CollegeScheduleData.divisions(CollegeCatalog.NMIET).length);
        assertTrue(CollegeScheduleData.supportsDivision(CollegeCatalog.NMIET, "A"));
        assertTrue(CollegeScheduleData.supportsDivision(CollegeCatalog.NMIET, "P"));
        assertFalse(CollegeScheduleData.supportsDivision(CollegeCatalog.NMIET, "Q"));
    }
    @Test public void practicalBatchAndRollRangesAreValidated() {
        assertEquals("B2", CollegeScheduleData.batchForRoll(CollegeCatalog.NMIET, "B", 34));
        assertTrue(CollegeScheduleData.isValidRoll(CollegeCatalog.NMIET, "B", 34));
        assertFalse(CollegeScheduleData.isValidRoll(CollegeCatalog.NMIET, "J", 75));
        assertTrue(CollegeScheduleData.isValidRoll(CollegeCatalog.NMIET, "J", 74));
    }
    @Test public void collegeRouterMatchesExistingDivisionBTimetable() {
        List<TimetableData.ClassItem> legacy = TimetableData.forDivisionRollAndDay("B", 34, "Monday");
        List<TimetableData.ClassItem> routed = CollegeScheduleData.forDate(
                CollegeCatalog.NMIET, "B", 34, LocalDate.of(2026, 11, 30));
        assertEquals(legacy.size(), routed.size());
        for (int i = 0; i < legacy.size(); i++) {
            assertEquals(legacy.get(i).id, routed.get(i).id);
            assertEquals(legacy.get(i).start, routed.get(i).start);
            assertEquals(legacy.get(i).end, routed.get(i).end);
            assertEquals(legacy.get(i).subject, routed.get(i).subject);
        }
    }
    @Test public void sundayHasNoWeeklyClasses() {
        assertTrue(CollegeScheduleData.forDate(CollegeCatalog.NMIET, "B", 34,
                LocalDate.of(2026, 11, 29)).isEmpty());
    }
}