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
}
