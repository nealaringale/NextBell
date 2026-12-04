package com.nealaringale.nextbell;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Single schedule router used by Home, Week, attendance, reminders and widgets. */
public final class CollegeScheduleData {
    private static final String[] NMIET_DAYS = {
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday"
    };
    private static final String[] NMIET_DIVISIONS = {
            "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M", "N", "O", "P"
    };

    private CollegeScheduleData() {}

    public static String[] days(String collegeId) {
        return CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))
                ? CustomTimetableStore.DAYS.clone() : NMIET_DAYS.clone();
    }

    public static String[] divisions(String collegeId) {
        return CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))
                ? new String[0] : NMIET_DIVISIONS.clone();
    }

    public static boolean supportsDivision(String collegeId, String division) {
        return !CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))
                && division != null && TimetableData.isSupportedDivision(
                division.trim().toUpperCase(Locale.ENGLISH));
    }

    public static String batchForRoll(String collegeId, String division, int rollNumber) {
        return CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))
                ? "" : TimetableData.batchForDivisionRoll(division, rollNumber);
    }

    public static String rollRangeForBatch(String collegeId, String division, String batch) {
        return CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))
                ? "" : TimetableData.rollRangeForDivisionBatch(division, batch);
    }

    public static int maximumRoll(String collegeId, String division) {
        return CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))
                ? Integer.MAX_VALUE : FirstYearTimetableData.maximumRoll(division);
    }

    public static boolean isValidRoll(String collegeId, String division, int rollNumber) {
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) return rollNumber >= 0;
        return rollNumber >= 1 && rollNumber <= 999 && supportsDivision(collegeId, division)
                && !batchForRoll(collegeId, division, rollNumber).isEmpty();
    }

    public static List<TimetableData.ClassItem> forDate(
            String collegeId, String division, int rollNumber, LocalDate date) {
        if (date == null) return Collections.emptyList();
        String day = dayName(date);
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            NextBellApplication app = NextBellApplication.getInstance();
            if (app == null) return Collections.emptyList();
            return CustomTimetableStore.forDate(
                    app.getSharedPreferences("nextbell_profile",
                            android.content.Context.MODE_PRIVATE), date, true);
        }
        return TimetableData.forDivisionRollAndDay(division, rollNumber, day);
    }

    public static List<TimetableData.ClassItem> forDay(
            String collegeId, String division, int rollNumber, String day, LocalDate anchorDate) {
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            NextBellApplication app = NextBellApplication.getInstance();
            if (app == null) return Collections.emptyList();
            LocalDate anchor = anchorDate == null ? LocalDate.now() : anchorDate;
            int selectedIndex = java.util.Arrays.asList(CustomTimetableStore.DAYS)
                    .indexOf(CustomTimetableStore.normalizeDay(day));
            if (selectedIndex < 0) return Collections.emptyList();
            LocalDate monday = anchor.with(java.time.temporal.TemporalAdjusters.previousOrSame(
                    java.time.DayOfWeek.MONDAY));
            LocalDate selectedDate = monday.plusDays(selectedIndex);
            return CustomTimetableStore.forDate(app.getSharedPreferences(
                    "nextbell_profile", android.content.Context.MODE_PRIVATE), selectedDate, true);
        }
        return TimetableData.forDivisionRollAndDay(division, rollNumber, day);
    }

    public static String studentGroupLabel(String collegeId, String division, int rollNumber) {
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            return CustomTimetableStore.activeGroupLabel();
        }
        String batch = batchForRoll(collegeId, division, rollNumber);
        String value = "Division " + division;
        if (!batch.isEmpty()) value += "  •  " + batch;
        return value + "  •  Roll " + rollNumber;
    }

    public static String dayName(LocalDate date) {
        if (date == null) return "";
        NextBellApplication app = NextBellApplication.getInstance();
        if (app != null) {
            String college = app.getSharedPreferences("nextbell_profile",
                    android.content.Context.MODE_PRIVATE)
                    .getString("college_id", CollegeCatalog.NMIET);
            if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(college))) {
                return date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
            }
        }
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
