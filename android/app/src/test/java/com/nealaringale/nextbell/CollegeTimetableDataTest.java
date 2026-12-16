package com.nealaringale.nextbell;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;
/** Regression tests for both supported First Year college timetable packages. */
public class CollegeTimetableDataTest {
    @Test public void catalogExposesNMIETAndDYPIT() {
        assertEquals(CollegeCatalog.NMIET, CollegeCatalog.normalize(CollegeCatalog.NMIET));
        assertEquals(CollegeCatalog.DYPIT, CollegeCatalog.normalize(CollegeCatalog.DYPIT));
        assertTrue(CollegeCatalog.isSupported(CollegeCatalog.NMIET));
        assertTrue(CollegeCatalog.isSupported(CollegeCatalog.DYPIT));
        assertFalse(CollegeCatalog.isSupported("UNKNOWN"));
        assertEquals(2, CollegeCatalog.ids().length);
        assertEquals(2, CollegeCatalog.names().length);
        assertEquals("Dr. D. Y. Patil Institute of Technology, Pimpri, Pune",
                CollegeCatalog.name(CollegeCatalog.DYPIT));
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
    @Test public void dypitHasTwentyDivisionsAndExplicitPracticalGroups() {
        assertEquals(20, CollegeScheduleData.divisions(CollegeCatalog.DYPIT).length);
        assertTrue(CollegeScheduleData.supportsDivision(CollegeCatalog.DYPIT, "T"));
        assertFalse(CollegeScheduleData.supportsDivision(CollegeCatalog.DYPIT, "U"));
        assertEquals("A1", CollegeScheduleData.practicalGroups(
                CollegeCatalog.DYPIT, "A")[0]);
        assertEquals("A2", CollegeScheduleData.practicalGroups(
                CollegeCatalog.DYPIT, "A")[1]);
        assertEquals("", CollegeScheduleData.batchForRoll(
                CollegeCatalog.DYPIT, "A", 34));
        assertTrue(CollegeScheduleData.isValidRoll(CollegeCatalog.DYPIT, "A", 34));
    }
    @Test public void sundayHasNoWeeklyClasses() {
        assertTrue(CollegeScheduleData.forDate(CollegeCatalog.NMIET, "B", 34,
                LocalDate.of(2026, 11, 29)).isEmpty());
    }
    @Test public void customImportedTimetableIsASeparateSevenDayScheduleSource() {
        assertEquals(CollegeCatalog.CUSTOM, CollegeCatalog.normalize(CollegeCatalog.CUSTOM));
        assertTrue(CollegeCatalog.isSupported(CollegeCatalog.CUSTOM));
        assertEquals("My timetable", CollegeCatalog.name(CollegeCatalog.CUSTOM));
        assertEquals(7, CollegeScheduleData.days(CollegeCatalog.CUSTOM).length);
        assertEquals("Saturday", CollegeScheduleData.days(CollegeCatalog.CUSTOM)[5]);
        assertEquals("Sunday", CollegeScheduleData.days(CollegeCatalog.CUSTOM)[6]);
    }

    @Test public void scheduleDayNameIncludesWeekendDaysForImportedTimetables() {
        assertEquals("Saturday",
                CollegeScheduleData.dayName(LocalDate.of(2026, 12, 19)));
        assertEquals("Sunday",
                CollegeScheduleData.dayName(LocalDate.of(2026, 12, 20)));
    }

}