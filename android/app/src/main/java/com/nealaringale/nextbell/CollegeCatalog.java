package com.nealaringale.nextbell;
import java.util.Locale;
/** Supported academic profile for the current NextBell release. */
public final class CollegeCatalog {
    public static final String NMIET = "NMIET";
    private CollegeCatalog() {}
    public static String normalize(String collegeId) {
        // Older profiles are safely migrated to the currently supported package.
        return NMIET;
    }
    public static boolean isSupported(String collegeId) {
        return collegeId != null && NMIET.equals(collegeId.trim().toUpperCase(Locale.ENGLISH));
    }
    public static String[] ids() { return new String[]{NMIET}; }
    public static String[] names() {
        return new String[]{"Nutan Maharashtra Institute of Engineering and Technology (NMIET)"};
    }
    public static String name(String collegeId) {
        return "Nutan Maharashtra Institute of Engineering and Technology";
    }
    public static String shortName(String collegeId) { return "NMIET"; }
    public static String academicLabel(String collegeId) {
        return "First Year Engineering  •  Semester I  •  AY 2026–27";
    }
    public static String timetableDescription(String collegeId) {
        return "NMIET First Year timetable, Academic Year 2026–27. Division-specific weekly schedules and practical batches are enabled.";
    }
}