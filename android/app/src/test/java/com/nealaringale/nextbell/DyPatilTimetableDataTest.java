package com.nealaringale.nextbell;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

/** Regression tests for the supplied D. Y. Patil FE Master Time Table, AY 2026-27 Sem I. */
public class DyPatilTimetableDataTest {
    @Test
    public void exposesAllTwentyDivisionsAndTheirTwoPrintedGroups() {
        assertEquals(20, DyPatilTimetableData.divisions().length);
        for (char division = 'A'; division <= 'T'; division++) {
            String d = String.valueOf(division);
            assertTrue(DyPatilTimetableData.isSupportedDivision(d));
            assertEquals(d + "1", DyPatilTimetableData.groups(d)[0]);
            assertEquals(d + "2", DyPatilTimetableData.groups(d)[1]);
        }
        assertFalse(DyPatilTimetableData.isSupportedDivision("U"));
    }

    @Test
    public void subgroupEntriesAreFilteredButCommonClassesRemain() {
        List<TimetableData.ClassItem> a1 = DyPatilTimetableData.forDay("A", "A1", "Monday");
        List<TimetableData.ClassItem> a2 = DyPatilTimetableData.forDay("A", "A2", "Monday");
        assertTrue(has(a1, "09:00", "10:00", "FPL", "A1"));
        assertFalse(has(a1, "09:00", "10:00", "EM", "A2"));
        assertTrue(has(a2, "09:00", "10:00", "EM", "A2"));
        assertFalse(has(a2, "09:00", "10:00", "FPL", "A1"));
        assertTrue(has(a1, "11:30", "12:30", "PHY", "COMMON"));
        assertTrue(has(a2, "11:30", "12:30", "PHY", "COMMON"));
    }

    @Test
    public void dailyBreaksAndPeriodsMatchTheMasterTimetable() {
        List<TimetableData.ClassItem> monday = DyPatilTimetableData.forDay("A", "A1", "Monday");
        assertTrue(has(monday, "11:00", "11:30", "Short Break", "COMMON"));
        assertTrue(has(monday, "13:30", "14:30", "Lunch Break", "COMMON"));
        assertTrue(has(monday, "15:30", "16:30", "BXE", "COMMON"));
    }

    @Test
    public void everyDivisionAndGroupHasWeekdaySchedule() {
        for (String division : DyPatilTimetableData.divisions()) {
            for (String group : DyPatilTimetableData.groups(division)) {
                for (String day : TimetableData.DAYS) {
                    List<TimetableData.ClassItem> entries =
                            DyPatilTimetableData.forDay(division, group, day);
                    assertFalse(division + group + " should have entries on " + day, entries.isEmpty());
                    for (TimetableData.ClassItem item : entries) {
                        assertTrue(item.audience.equals("COMMON") || item.audience.equals(group));
                    }
                }
            }
        }
    }

    @Test
    public void collegeRouterUsesOnlyTheSelectedDypSubgroup() {
        List<TimetableData.ClassItem> a1 = CollegeScheduleData.forDay(
                CollegeCatalog.DYPIT, "A", 34, "A1", "Monday", null);
        List<TimetableData.ClassItem> a2 = CollegeScheduleData.forDay(
                CollegeCatalog.DYPIT, "A", 34, "A2", "Monday", null);
        assertTrue(has(a1, "09:00", "10:00", "FPL", "A1"));
        assertTrue(has(a2, "09:00", "10:00", "EM", "A2"));
        assertTrue(CollegeScheduleData.isValidRoll(CollegeCatalog.DYPIT, "T", 150));
        assertFalse(CollegeScheduleData.isValidRoll(CollegeCatalog.DYPIT, "U", 1));
        assertEquals(20, CollegeScheduleData.divisions(CollegeCatalog.DYPIT).length);
    }

    private static boolean has(
            List<TimetableData.ClassItem> items, String start, String end,
            String codeOrSubject, String audience) {
        for (TimetableData.ClassItem item : items) {
            if (item.start.equals(start) && item.end.equals(end)
                    && (item.code.equals(codeOrSubject) || item.subject.equals(codeOrSubject))
                    && item.audience.equals(audience)) return true;
        }
        return false;
    }
}
