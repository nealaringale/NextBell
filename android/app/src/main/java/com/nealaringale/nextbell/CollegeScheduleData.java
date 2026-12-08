package com.nealaringale.nextbell;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Routes timetable queries to the selected institution's verified First Year schedule. */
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

    public static String[] days(String collegeId) {
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            return new String[]{"Monday", "Tuesday", "Wednesday", "Thursday",
                    "Friday", "Saturday", "Sunday"};
        }
        return WEEKDAYS.clone();
    }

    public static String[] divisions(String collegeId) {
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            return new String[]{"General"};
        }
        return CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                ? DYPIT_DIVISIONS.clone() : NMIET_DIVISIONS.clone();
    }

    public static boolean supportsDivision(String collegeId, String division) {
        if (division == null) return false;
        String normalized = division.trim().toUpperCase(Locale.ENGLISH);
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            return !normalized.isEmpty();
        }
        if (normalized.length() != 1) return false;
        char value = normalized.charAt(0);
        return CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                ? value >= 'A' && value <= 'T'
                : value >= 'A' && value <= 'P';
    }

    /** Returns a roll-derived NMIET batch. DYPIT groups are selected explicitly. */
    public static String batchForRoll(String collegeId, String division, int rollNumber) {
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                || CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) return "";
        return TimetableData.batchForDivisionRoll(division, rollNumber);
    }

    public static String[] practicalGroups(String collegeId, String division) {
        if (!CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                || !supportsDivision(collegeId, division)) return new String[0];
        String d = division.trim().toUpperCase(Locale.ENGLISH);
        return new String[]{d + "1", d + "2"};
    }

    public static String rollRangeForBatch(String collegeId, String division, String batch) {
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            return "Personal timetable";
        }
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))) {
            return "The supplied master timetable does not publish roll-number ranges for practical groups.";
        }
        return TimetableData.rollRangeForDivisionBatch(division, batch);
    }

    public static int maximumRoll(String collegeId, String division) {
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                || CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) return 999;
        return FirstYearTimetableData.maximumRoll(division);
    }

    public static boolean isValidRoll(String collegeId, String division, int rollNumber) {
        if (!supportsDivision(collegeId, division) || rollNumber < 1 || rollNumber > 999) {
            return false;
        }
        if (CollegeCatalog.DYPIT.equals(CollegeCatalog.normalize(collegeId))
                || CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) return true;
        return !batchForRoll(collegeId, division, rollNumber).isEmpty();
    }

    public static List<TimetableData.ClassItem> forDate(
            String collegeId, String division, int rollNumber, LocalDate date) {
        return forDate(collegeId, division, rollNumber, "", date);
    }

    public static List<TimetableData.ClassItem> forDate(
            String collegeId, String division, int rollNumber,
            String practicalGroup, LocalDate date) {
        if (date == null || CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            return Collections.emptyList();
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
        if (day == null || CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            return Collections.emptyList();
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
        if (CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(collegeId))) {
            return "Personal timetable";
        }
        String value = "Division " + division;
        if (practicalGroup != null && !practicalGroup.trim().isEmpty()) {
            value += "  •  " + practicalGroup.trim().toUpperCase(Locale.ENGLISH);
        }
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
            case SATURDAY: return "Saturday";
            case SUNDAY: return "Sunday";
            default: return "";
        }
    }
}