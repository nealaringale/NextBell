package com.nealaringale.nextbell;

import java.util.Locale;

/** Built-in NMIET data plus user-owned schedules. */
public final class CollegeCatalog {
    public static final String NMIET = "NMIET";
    public static final String CUSTOM = "CUSTOM";
    private CollegeCatalog() {}

    public static String normalize(String collegeId) {
        return collegeId != null && CUSTOM.equals(collegeId.trim().toUpperCase(Locale.ENGLISH))
                ? CUSTOM : NMIET;
    }

    public static boolean isSupported(String collegeId) {
        if (collegeId == null) return false;
        String id = collegeId.trim().toUpperCase(Locale.ENGLISH);
        return NMIET.equals(id) || CUSTOM.equals(id);
    }

    public static String[] ids() { return new String[]{NMIET, CUSTOM}; }

    public static String[] names() {
        return new String[]{
                "Nutan Maharashtra Institute of Engineering and Technology (NMIET)",
                "Use my own timetable"
        };
    }

    public static String name(String collegeId) {
        return CUSTOM.equals(normalize(collegeId))
                ? "Your institution"
                : "Nutan Maharashtra Institute of Engineering and Technology";
    }

    public static String shortName(String collegeId) {
        return CUSTOM.equals(normalize(collegeId)) ? "CUSTOM" : "NMIET";
    }

    public static String academicLabel(String collegeId) {
        return CUSTOM.equals(normalize(collegeId))
                ? "Custom timetable • Your course and term"
                : "First Year Engineering  •  Semester I  •  AY 2026–27";
    }

    public static String timetableDescription(String collegeId) {
        return CUSTOM.equals(normalize(collegeId))
                ? "Your uploaded or manually created timetable drives the week, attendance, reminders and widget."
                : "NMIET First Year timetable, Academic Year 2026–27. Division-specific weekly schedules and practical batches are enabled.";
    }
}
