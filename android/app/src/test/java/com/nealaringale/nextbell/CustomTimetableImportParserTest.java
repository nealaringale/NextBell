package com.nealaringale.nextbell;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class CustomTimetableImportParserTest {
    @Test public void parsesCsvWithOnlyRequiredColumns() {
        String csv = "day,start,end,subject\n"
                + "Monday,09:00,10:00,Mathematics\n"
                + "Saturday,11:00,12:00,Programming Lab\n";

        List<CustomTimetableImportParser.ParsedEntry> rows =
                CustomTimetableImportParser.parse(csv);

        assertEquals(2, rows.size());
        assertEquals("Monday", rows.get(0).day);
        assertEquals("Mathematics", rows.get(0).subject);
        assertEquals("Saturday", rows.get(1).day);
        assertEquals("11:00", rows.get(1).start);
    }

    @Test public void parsesExplicitOcrTextRowsAndDetails() {
        List<CustomTimetableImportParser.ParsedEntry> rows =
                CustomTimetableImportParser.parse(
                        "Tue 09:00 - 10:00 Physics | Dr Rao | Room 204 | B2");

        assertEquals(1, rows.size());
        assertEquals("Tuesday", rows.get(0).day);
        assertEquals("Physics", rows.get(0).subject);
        assertEquals("Dr Rao", rows.get(0).teacher);
        assertEquals("Room 204", rows.get(0).room);
        assertEquals("B2", rows.get(0).group);
    }

    @Test public void ignoresRowsWhenTimeOrDayCannotBeProven() {
        assertTrue(CustomTimetableImportParser.parse(
                "Monday Mathematics Physics Chemistry").isEmpty());
        assertTrue(CustomTimetableImportParser.parse(
                "Funday 09:00 - 10:00 Mathematics").isEmpty());
    }

    @Test public void parsesTwelveHourTimeInCsv() {
        List<CustomTimetableImportParser.ParsedEntry> rows =
                CustomTimetableImportParser.parse(
                        "day,start,end,subject\nWednesday,1:15 PM,2:00 PM,Physics");
        assertEquals(1, rows.size());
        assertEquals("13:15", rows.get(0).start);
        assertEquals("14:00", rows.get(0).end);
    }
    @Test public void preservesWeekRotationInCsvImports() {
        String csv = "day,start,end,subject,teacher,room,group,type,recurrence\\n"
                + "Monday,09:00,10:00,Mathematics,,,,CLASS,WEEK_A\\n"
                + "Monday,09:00,10:00,Physics,,,,CLASS,WEEK_B\\n";
        List<CustomTimetableImportParser.ParsedEntry> rows =
                CustomTimetableImportParser.parse(csv);
        assertEquals(2, rows.size());
        assertEquals("WEEK_A", rows.get(0).recurrence);
        assertEquals("WEEK_B", rows.get(1).recurrence);
    }

    @Test public void defaultsCsvRowsToWeeklyWhenRecurrenceIsMissing() {
        List<CustomTimetableImportParser.ParsedEntry> rows =
                CustomTimetableImportParser.parse(
                        "day,start,end,subject\\nMonday,09:00,10:00,Maths");
        assertEquals(1, rows.size());
        assertEquals("WEEKLY", rows.get(0).recurrence);
    }

}
