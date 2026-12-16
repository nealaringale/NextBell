package com.nealaringale.nextbell;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Single timetable router used by Home, Week, attendance, reminders and widgets.
 * Existing NMIET and DYPIT schedules remain the authoritative built-in sources.
 */
public final class CollegeScheduleData {
    private static final String[] WEEKDAYS = {
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday"
    };
    private static final String[] NMIET_DIVISIONS = {
            "A", "B", "C", "D", "E", "F", "G", "H",
            "I", "J", "K", "L", "M", "N", "O", "P"
    };
    private static final String[] DYPIT_DIVISIONS = {
            "A", "B", "C", "D", "E", "F", "G", "H", "I", "J",
            "K", "L", "M", "N", "O", "P", "Q", "R", "S", "T"
    };

    private CollegeScheduleData() {}

    private static boolean isCustom(String collegeId) {
        return CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId));
    }

    private static SharedPreferences customPreferences() {
        NextBellApplication app = NextBellApplication.getInstance();
        return app == null ? null
                : app.getSharedPreferences("nextbell_profile", Context.MODE_PRIVATE);
    }

    public static String[] days(String collegeId) {
        return isCustom(collegeId) ? CustomTimetableStore.DAYS.clone() : WEEKDAYS.clone();
    }

    public static String[] divisions(String collegeId) {
        if (isCustom(collegeId)) return new String[]{"CUSTOM"};
        return CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                ? DYPIT_DIVISIONS.clone() : NMIET_DIVISIONS.clone();
    }

    public static boolean supportsDivision(String collegeId, String division) {
        if (isCustom(collegeId)) return division != null && !division.trim().isEmpty();
        if (division == null) return false;
        String normalized = division.trim().toUpperCase(Locale.ENGLISH);
        if (normalized.length() != 1) return false;
        char value = normalized.charAt(0);
        return CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                ? value >= 'A' && value <= 'T'
                : value >= 'A' && value <= 'P';
    }

    /** Returns the selected custom group or a roll-derived NMIET batch. */
    public static String batchForRoll(String collegeId, String division, int rollNumber) {
        if (isCustom(collegeId)) {
            return CustomTimetableStore.selectedGroup(customPreferences());
        }
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))) return "";
        return TimetableData.batchForDivisionRoll(division, rollNumber);
    }

    public static String[] practicalGroups(String collegeId, String division) {
        if (isCustom(collegeId)) {
            List<String> groups = CustomTimetableStore.groups(customPreferences());
            return groups.toArray(new String[0]);
        }
        if (!CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                || !supportsDivision(collegeId, division)) return new String[0];
        String d = division.trim().toUpperCase(Locale.ENGLISH);
        return new String[]{d + "1", d + "2"};
    }

    public static String rollRangeForBatch(String collegeId, String division, String batch) {
        if (isCustom(collegeId)) return "Group selection is based on the imported timetable.";
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))) {
            return "The supplied master timetable does not publish roll-number ranges for practical groups.";
        }
        return TimetableData.rollRangeForDivisionBatch(division, batch);
    }

    public static int maximumRoll(String collegeId, String division) {
        if (isCustom(collegeId) || CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))) {
            return 999;
        }
        return FirstYearTimetableData.maximumRoll(division);
    }

    public static boolean isValidRoll(String collegeId, String division, int rollNumber) {
        if (rollNumber < 1 || rollNumber > 999) return false;
        if (isCustom(collegeId)) return true;
        if (!supportsDivision(collegeId, division)) return false;
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))) return true;
        return !batchForRoll(collegeId, division, rollNumber).isEmpty();
    }

    public static List<TimetableData.ClassItem> forDate(
            String collegeId, String division, int rollNumber, LocalDate date) {
        return forDate(collegeId, division, rollNumber, "", date);
    }

    public static List<TimetableData.ClassItem> forDate(
            String collegeId, String division, int rollNumber,
            String practicalGroup, LocalDate date) {
        if (date == null) return Collections.emptyList();
        if (isCustom(collegeId)) {
            SharedPreferences prefs = customPreferences();
            return prefs == null ? Collections.emptyList()
                    : CustomTimetableStore.forDate(prefs, date, true);
        }
        String day = dayName(date);
        if (day.isEmpty()) return Collections.emptyList();
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))) {
            return DyPatilTimetableData.forDay(division, practicalGroup, day);
        }
        return TimetableData.forDivisionRollAndDay(division, rollNumber, day);
    }

    public static List<TimetableData.ClassItem> forDay(
            String collegeId, String division, int rollNumber,
            String day, LocalDate anchorDate) {
        return forDay(collegeId, division, rollNumber, "", day, anchorDate);
    }

    public static List<TimetableData.ClassItem> forDay(
            String collegeId, String division, int rollNumber, String practicalGroup,
            String day, LocalDate anchorDate) {
        if (day == null) return Collections.emptyList();
        if (isCustom(collegeId)) {
            if (anchorDate != null) {
                try {
                    java.time.DayOfWeek selectedDay = java.time.DayOfWeek.valueOf(
                            day.trim().toUpperCase(Locale.ENGLISH));
                    LocalDate weekStart = anchorDate.with(
                            java.time.temporal.TemporalAdjusters.previousOrSame(
                                    java.time.DayOfWeek.MONDAY));
                    LocalDate selectedDate = weekStart.plusDays(selectedDay.getValue() - 1L);
                    return forDate(collegeId, division, rollNumber, practicalGroup, selectedDate);
                } catch (Exception ignored) {
                    return Collections.emptyList();
                }
            }
            SharedPreferences prefs = customPreferences();
            return prefs == null ? Collections.emptyList()
                    : CustomTimetableStore.forDay(prefs, day, true);
        }
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))) {
            return DyPatilTimetableData.forDay(division, practicalGroup, day);
        }
        return TimetableData.forDivisionRollAndDay(division, rollNumber, day);
    }

    public static String studentGroupLabel(String collegeId, String division, int rollNumber) {
        return studentGroupLabel(collegeId, division, rollNumber,
                batchForRoll(collegeId, division, rollNumber));
    }

    public static String studentGroupLabel(
            String collegeId, String division, int rollNumber, String practicalGroup) {
        if (isCustom(collegeId)) return CustomTimetableStore.groupLabel(customPreferences());
        String value = "Division " + division;
        if (practicalGroup != null && !practicalGroup.trim().isEmpty()) {
            value += "  •  " + practicalGroup.trim().toUpperCase(Locale.ENGLISH);
        }
        return value + "  •  Roll " + rollNumber;
    }

    /** Returns full weekday names, including weekend days for uploaded schedules. */
    public static String dayName(LocalDate date) {
        if (date == null) return "";
        switch (date.getDayOfWeek()) {
            case MONDAY: return "Monday";
            case TUESDAY: return "Tuesday";
            case WEDNESDAY: return "Wednesday";
            case THURSDAY: return "Thursday";
            case FRIDAY: return "Friday";
            case SATURDAY: return "Saturday";
            case SUNDAY: return "Sunday";
            default: return "";
        }
    }
}
