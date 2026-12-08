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
        return NMIET;
    }

    public static boolean isSupported(String collegeId) {
        if (collegeId == null) return false;
        String value = collegeId.trim().toUpperCase(Locale.ENGLISH);
        return NMIET.equals(value) || DYPIT.equals(value) || CUSTOM.equals(value)
                || "DY_PATIL".equals(value) || "DYP".equals(value);
    }

    public static String[] ids() {
        return new String[]{NMIET, DYPIT, CUSTOM};
    }

    public static String[] names() {
        return new String[]{
                "Nutan Maharashtra Institute of Engineering and Technology (NMIET)",
                "Dr. D. Y. Patil Institute of Technology, Pimpri, Pune",
                "My college · Import my own timetable"
        };
    }

    public static String name(String collegeId) {
        String normalized = normalize(collegeId);
        if (CUSTOM.equals(normalized)) return "My college";
        return DYPIT.equals(normalized)
                ? "Dr. D. Y. Patil Institute of Technology, Pimpri, Pune"
                : "Nutan Maharashtra Institute of Engineering and Technology";
    }

    public static String legalName(String collegeId) {
        String normalized = normalize(collegeId);
        if (CUSTOM.equals(normalized)) return "Student-uploaded college timetable";
        return DYPIT.equals(normalized)
                ? "Dr. D. Y. Patil Unitech Society's Dr. D. Y. Patil Institute of Technology, Pimpri, Pune"
                : "Nutan Maharashtra Institute of Engineering and Technology";
    }

    public static String shortName(String collegeId) {
        String normalized = normalize(collegeId);
        if (CUSTOM.equals(normalized)) return "MY COLLEGE";
        return DYPIT.equals(normalized) ? "DY PATIL" : "NMIET";
    }

    public static String academicLabel(String collegeId) {
        if (CUSTOM.equals(normalize(collegeId))) return "Personal timetable  •  AI imported";
        return "First Year Engineering  •  Semester I  •  AY 2026–27";
    }

    public static String timetableDescription(String collegeId) {
        if (CUSTOM.equals(normalize(collegeId))) {
            return "Your personal timetable is extracted from a document you upload and approve. "
                    + "You can replace it at any time from Settings.";
        }
        return DYPIT.equals(normalize(collegeId))
                ? "Official D. Y. Patil Institute of Technology, Pimpri, Pune FE master timetable, AY 2026–27 Semester I, effective 5 October 2026. Divisions A–T are available Monday to Friday. Select the practical group printed on your timetable; the supplied master timetable does not include roll-number ranges for groups."
                : "NMIET First Year timetable, Academic Year 2026–27. Division-specific weekly schedules and practical batches are enabled.";
    }
}
