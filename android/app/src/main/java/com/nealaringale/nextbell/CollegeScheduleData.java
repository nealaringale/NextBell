package com.nealaringale.nextbell;
import java.time.LocalDate;
import java.util.List;
/** Routes timetable queries to the verified NMIET First Year schedule. */
public final class CollegeScheduleData {
    private static final String[] NMIET_DAYS = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday"};
    private static final String[] NMIET_DIVISIONS = {
        "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N", "O", "P"
    };
    private CollegeScheduleData() {}
    public static String[] days(String collegeId) { return NMIET_DAYS.clone(); }
    public static String[] divisions(String collegeId) { return NMIET_DIVISIONS.clone(); }
    public static boolean supportsDivision(String collegeId, String division) {
        return division != null && TimetableData.isSupportedDivision(
                division.trim().toUpperCase(java.util.Locale.ENGLISH));
    }
    public static String batchForRoll(String collegeId, String division, int rollNumber) {
        return TimetableData.batchForDivisionRoll(division, rollNumber);
    }
    public static String rollRangeForBatch(String collegeId, String division, String batch) {
        return TimetableData.rollRangeForDivisionBatch(division, batch);
    }
    public static int maximumRoll(String collegeId, String division) {
        return FirstYearTimetableData.maximumRoll(division);
    }
    public static boolean isValidRoll(String collegeId, String division, int rollNumber) {
        return rollNumber >= 1 && rollNumber <= 999 && supportsDivision(collegeId, division)
                && !batchForRoll(collegeId, division, rollNumber).isEmpty();
    }
    public static List<TimetableData.ClassItem> forDate(
            String collegeId, String division, int rollNumber, LocalDate date) {
        if (date == null) return java.util.Collections.emptyList();
        return TimetableData.forDivisionRollAndDay(division, rollNumber, dayName(date));
    }
    public static List<TimetableData.ClassItem> forDay(
            String collegeId, String division, int rollNumber, String day, LocalDate anchorDate) {
        return TimetableData.forDivisionRollAndDay(division, rollNumber, day);
    }
    public static String studentGroupLabel(String collegeId, String division, int rollNumber) {
        String batch = batchForRoll(collegeId, division, rollNumber);
        String value = "Division " + division;
        if (!batch.isEmpty()) value += "  •  " + batch;
        return value + "  •  Roll " + rollNumber;
    }
    public static String dayName(LocalDate date) {
        if (date == null) return "";
        switch (date.getDayOfWeek()) {
            case MONDAY: return "Monday";
            case TUESDAY: return "Tuesday";
            case WEDNESDAY: return "Wednesday";
            case THURSDAY: return "Thursday";
            case FRIDAY: return "Friday";
            default: return "";
        }
    }
}