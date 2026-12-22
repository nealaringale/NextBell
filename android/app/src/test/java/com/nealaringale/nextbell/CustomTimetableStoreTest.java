package com.nealaringale.nextbell;

import org.junit.Test;
import static org.junit.Assert.*;

public class CustomTimetableStoreTest {
    @Test public void normalizesAllSevenDays() {
        assertEquals("Monday", CustomTimetableStore.normalizeDay("Mon"));
        assertEquals("Saturday", CustomTimetableStore.normalizeDay("SAT."));
        assertEquals("Sunday", CustomTimetableStore.normalizeDay("sunday"));
        assertEquals("", CustomTimetableStore.normalizeDay("Funday"));
    }

    @Test public void normalizesTwelveAndTwentyFourHourTimes() {
        assertEquals("09:30", CustomTimetableStore.normalizeTime("9:30 AM"));
        assertEquals("13:15", CustomTimetableStore.normalizeTime("1:15 PM"));
        assertEquals("18:05", CustomTimetableStore.normalizeTime("18.05"));
        assertEquals("09:00", CustomTimetableStore.normalizeTime("9 AM"));
        assertEquals("09:30", CustomTimetableStore.normalizeTime("09:30AM"));
        assertEquals("13:30", CustomTimetableStore.normalizeTime("1.30 p.m."));
        assertEquals("00:00", CustomTimetableStore.normalizeTime("12:00 a.m."));
        assertEquals("12:00", CustomTimetableStore.normalizeTime("12 noon"));
        assertEquals("00:00", CustomTimetableStore.normalizeTime("midnight"));
        assertEquals("09:30", CustomTimetableStore.normalizeTime("930"));
        assertEquals("14:30", CustomTimetableStore.normalizeTime("1430"));
    }

    @Test public void preservesSpecialSaturdayRecurrence() {
        CustomTimetableStore.Entry entry = new CustomTimetableStore.Entry(
                "sat", "Saturday", "08:30", "09:20", "FWT", "CSE1004",
                "", "726", "F1", TimetableData.Kind.PRACTICAL,
                "SECOND_AND_FOURTH_SATURDAY");
        assertEquals("SECOND_AND_FOURTH_SATURDAY", entry.recurrence);
    }

    @Test public void defaultsUnknownRecurrenceToWeekly() {
        CustomTimetableStore.Entry entry = new CustomTimetableStore.Entry(
                "mon", "Monday", "09:00", "10:00", "Maths", "", "", "", "",
                TimetableData.Kind.CLASS, "unrecognised-value");
        assertEquals("WEEKLY", entry.recurrence);
    }

    @Test public void mapsStudentPrnToThePrintedBatchRange() {
        assertTrue(CustomTimetableStore.isIdentifierInRange(
                "26013010641", "26013010641", "26013010682"));
        assertTrue(CustomTimetableStore.isIdentifierInRange(
                "26013010682", "26013010641", "26013010682"));
        assertFalse(CustomTimetableStore.isIdentifierInRange(
                "26013010683", "26013010641", "26013010682"));
        assertTrue(CustomTimetableStore.isIdentifierInRange(
                "26013010725", "26013010683", "26013010725"));
        assertTrue(CustomTimetableStore.isIdentifierInRange(
                "26013010770", "26013010726", "26013010770"));
        assertFalse(CustomTimetableStore.isIdentifierInRange(
                "26013010771", "26013010726", "26013010770"));
    }

    @Test public void mapsTypedIdentifierWithSpacesOrLabels() {
        assertTrue(CustomTimetableStore.isIdentifierInRange(
                "PRN: 26013010690", "26013010683", "26013010725"));
    }

    @Test public void validatesStartBeforeEnd() {
        CustomTimetableStore.Entry valid = new CustomTimetableStore.Entry(
                "one", "Monday", "09:00", "10:00", "Maths", "", "", "", "",
                TimetableData.Kind.CLASS);
        CustomTimetableStore.Entry invalid = new CustomTimetableStore.Entry(
                "two", "Monday", "10:00", "09:00", "Maths", "", "", "", "",
                TimetableData.Kind.CLASS);

        assertTrue(CustomTimetableStore.validate(valid).isEmpty());
        assertFalse(CustomTimetableStore.validate(invalid).isEmpty());
    }
    @Test public void rejectsOverlappingSessionsForTheSameGroup() {
        CustomTimetableStore.Entry first = new CustomTimetableStore.Entry(
                "a", "Monday", "09:00", "10:00", "Programming", "", "", "", "F1",
                TimetableData.Kind.PRACTICAL);
        CustomTimetableStore.Entry second = new CustomTimetableStore.Entry(
                "b", "Monday", "09:45", "10:45", "Physics", "", "", "", "F1",
                TimetableData.Kind.PRACTICAL);
        assertTrue(CustomTimetableStore.validateSchedule(
                java.util.Arrays.asList(first, second)).contains("overlapping"));
    }

    @Test public void allowsParallelSessionsForDifferentGroups() {
        CustomTimetableStore.Entry first = new CustomTimetableStore.Entry(
                "a", "Monday", "09:00", "10:00", "Programming", "", "", "Lab 1", "F1",
                TimetableData.Kind.PRACTICAL);
        CustomTimetableStore.Entry second = new CustomTimetableStore.Entry(
                "b", "Monday", "09:00", "10:00", "Physics", "", "", "Lab 2", "F2",
                TimetableData.Kind.PRACTICAL);
        assertTrue(CustomTimetableStore.validateSchedule(
                java.util.Arrays.asList(first, second)).isEmpty());
    }

    @Test public void commonSessionCannotOverlapAGroupSpecificSession() {
        CustomTimetableStore.Entry common = new CustomTimetableStore.Entry(
                "a", "Tuesday", "09:00", "10:00", "Mathematics", "", "", "", "",
                TimetableData.Kind.CLASS);
        CustomTimetableStore.Entry group = new CustomTimetableStore.Entry(
                "b", "Tuesday", "09:30", "10:30", "Programming Lab", "", "", "", "F1",
                TimetableData.Kind.PRACTICAL);
        assertFalse(CustomTimetableStore.validateSchedule(
                java.util.Arrays.asList(common, group)).isEmpty());
    }

    @Test public void recognizesAlternatingWeekRecurrences() {
        CustomTimetableStore.Entry weekA = new CustomTimetableStore.Entry(
                "a", "Monday", "09:00", "10:00", "Maths", "", "", "", "",
                TimetableData.Kind.CLASS, "WEEK_A");
        CustomTimetableStore.Entry weekB = new CustomTimetableStore.Entry(
                "b", "Monday", "09:00", "10:00", "Physics", "", "", "", "",
                TimetableData.Kind.CLASS, "WEEK_B");
        assertEquals("WEEK_A", weekA.recurrence);
        assertEquals("WEEK_B", weekB.recurrence);
    }

    @Test public void alternatesWeekAAndWeekBFromAnExplicitMondayAnchor() {
        assertTrue(CustomTimetableStore.occursInRotationWeek(
                "WEEK_A", java.time.LocalDate.of(2026, 10, 5), "2026-10-05"));
        assertFalse(CustomTimetableStore.occursInRotationWeek(
                "WEEK_B", java.time.LocalDate.of(2026, 10, 5), "2026-10-05"));
        assertTrue(CustomTimetableStore.occursInRotationWeek(
                "WEEK_B", java.time.LocalDate.of(2026, 10, 12), "2026-10-05"));
        assertTrue(CustomTimetableStore.occursInRotationWeek(
                "WEEK_A", java.time.LocalDate.of(2026, 10, 19), "2026-10-05"));
        assertFalse(CustomTimetableStore.occursInRotationWeek(
                "WEEK_A", java.time.LocalDate.of(2026, 10, 12), ""));
    }

    @Test public void permitsSameTimeParallelClassesInDifferentAlternatingWeeks() {
        CustomTimetableStore.Entry weekA = new CustomTimetableStore.Entry(
                "a", "Wednesday", "10:00", "11:00", "Physics", "", "", "", "",
                TimetableData.Kind.CLASS, "WEEK_A");
        CustomTimetableStore.Entry weekB = new CustomTimetableStore.Entry(
                "b", "Wednesday", "10:00", "11:00", "Chemistry", "", "", "", "",
                TimetableData.Kind.CLASS, "WEEK_B");
        assertTrue(CustomTimetableStore.validateSchedule(
                java.util.Arrays.asList(weekA, weekB)).isEmpty());
    }

    @Test public void weeklyClassStillConflictsWithAnAlternatingWeekClass() {
        CustomTimetableStore.Entry weekly = new CustomTimetableStore.Entry(
                "a", "Wednesday", "10:00", "11:00", "Maths", "", "", "", "",
                TimetableData.Kind.CLASS, "WEEKLY");
        CustomTimetableStore.Entry weekA = new CustomTimetableStore.Entry(
                "b", "Wednesday", "10:00", "11:00", "Physics", "", "", "", "",
                TimetableData.Kind.CLASS, "WEEK_A");
        assertFalse(CustomTimetableStore.validateSchedule(
                java.util.Arrays.asList(weekly, weekA)).isEmpty());
    }

}
