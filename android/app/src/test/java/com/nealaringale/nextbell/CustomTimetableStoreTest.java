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
