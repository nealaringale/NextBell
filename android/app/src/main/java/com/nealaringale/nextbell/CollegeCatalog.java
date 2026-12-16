package com.nealaringale.nextbell;

import java.util.Locale;

/** Supported academic profiles and their official timetable metadata. */
public final class CollegeCatalog {
    public static final String NMIET = "NMIET";
    public static final String DYPIT = "DYPIT";
    public static final String CUSTOM = "CUSTOM";

    private CollegeCatalog() {}

    public static String normalize(String collegeId) {
        if (collegeId == null) return NMIET;
        String value = collegeId.trim().toUpperCase(Locale.ENGLISH);
        if (NMIET.equals(value)) return NMIET;
        if (CUSTOM.equals(value)) return CUSTOM;
        if (DYPIT.equals(value) || "DY_PATIL".equals(value) || "DYP".equals(value)) {
            return DYPIT;
        }
        // Unknown or legacy values safely retain the original NMIET profile.
        return NMIET;
    }

    public static boolean isSupported(String collegeId) {
        if (collegeId == null) return false;
        String value = collegeId.trim().toUpperCase(Locale.ENGLISH);
        return NMIET.equals(value) || DYPIT.equals(value) || CUSTOM.equals(value)
                || "DY_PATIL".equals(value) || "DYP".equals(value);
    }

    public static String[] ids() {
        return new String[]{NMIET, DYPIT};
    }

    public static String[] names() {
        return new String[]{
                "Nutan Maharashtra Institute of Engineering and Technology (NMIET)",
                "Dr. D. Y. Patil Institute of Technology, Pimpri, Pune"
        };
    }

    public static String name(String collegeId) {
        if (CUSTOM.equals(normalize(collegeId))) return "My timetable";
        return DYPIT.equals(normalize(collegeId))
                ? "Dr. D. Y. Patil Institute of Technology, Pimpri, Pune"
                : "Nutan Maharashtra Institute of Engineering and Technology";
    }

    public static String legalName(String collegeId) {
        if (CUSTOM.equals(normalize(collegeId))) return "User-imported timetable";
        return DYPIT.equals(normalize(collegeId))
                ? "Dr. D. Y. Patil Unitech Society's Dr. D. Y. Patil Institute of Technology, Pimpri, Pune"
                : "Nutan Maharashtra Institute of Engineering and Technology";
    }

    public static String shortName(String collegeId) {
        if (CUSTOM.equals(normalize(collegeId))) return "MY TIMETABLE";
        return DYPIT.equals(normalize(collegeId)) ? "DY PATIL" : "NMIET";
    }

    public static String academicLabel(String collegeId) {
        if (CUSTOM.equals(normalize(collegeId))) return "Personal timetable  •  Imported with Gemini";
        return DYPIT.equals(normalize(collegeId))
                ? "First Year Engineering  •  Semester I  •  AY 2026–27"
                : "First Year Engineering  •  Semester I  •  AY 2026–27";
    }

    public static String timetableDescription(String collegeId) {
        if (CUSTOM.equals(normalize(collegeId))) return "Your reviewed timetable is active across Home, Week, attendance, reminders and the home-screen widget. You can replace or edit it at any time.";
        return DYPIT.equals(normalize(collegeId))
                ? "Official D. Y. Patil Institute of Technology FE master timetable, AY 2026–27 Semester I, effective 5 October 2026. Divisions A–T are available Monday to Friday. Select the practical group printed on your timetable; the supplied master timetable does not include roll-number ranges for groups."
                : "NMIET First Year timetable, Academic Year 2026–27. Division-specific weekly schedules and practical batches are enabled.";
    }
}