package com.nealaringale.nextbell;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Base64;
import java.util.zip.GZIPInputStream;

/**
 * Official Dr. D. Y. Patil Institute of Technology, Pimpri FE Master Time Table.
 * Academic Year 2026-27, Semester I, effective 05-10-2026.
 *
 * Source: user-supplied "FE nextbell Master TT 05.10.26(2).pdf", pages 1-5.
 * The six teaching periods are 09:00-10:00, 10:00-11:00, 11:30-12:30,
 * 12:30-13:30, 14:30-15:30 and 15:30-16:30. Breaks are inserted separately.
 *
 * Source label anomalies normalized by row placement:
 * Friday Division I's "S2" line is treated as I2; Friday Division T's "J1/J2"
 * lines are treated as T1/T2. The PDF labels are preserved in the source history
 * and should be checked against a corrected master timetable if one is issued.
 */
public final class DyPatilTimetableData {
    private static final String COMPRESSED_DATA =
            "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";
    private static final String[] DIVISIONS = {
            "A","B","C","D","E","F","G","H","I","J",
            "K","L","M","N","O","P","Q","R","S","T"
    };
    private static final Map<String, Map<String, List<TimetableData.ClassItem>>> DATA = load();

    private DyPatilTimetableData() {}

    public static String[] divisions() { return DIVISIONS.clone(); }

    public static String[] groups(String division) {
        if (!isSupportedDivision(division)) return new String[0];
        String d = normalizeDivision(division);
        return new String[]{d + "1", d + "2"};
    }

    public static boolean isSupportedDivision(String division) {
        String d = normalizeDivision(division);
        return d.length() == 1 && d.charAt(0) >= 'A' && d.charAt(0) <= 'T';
    }

    public static List<TimetableData.ClassItem> forDay(
            String division, String practicalGroup, String day) {
        String d = normalizeDivision(division);
        String group = practicalGroup == null ? "" : practicalGroup.trim().toUpperCase(Locale.ENGLISH);
        if (!isSupportedDivision(d) || group.isEmpty()
                || !group.equals(d + "1") && !group.equals(d + "2")) {
            return Collections.emptyList();
        }
        Map<String, List<TimetableData.ClassItem>> byDay = DATA.get(d);
        if (byDay == null) return Collections.emptyList();
        List<TimetableData.ClassItem> source = byDay.get(dayName(day));
        if (source == null) return Collections.emptyList();
        List<TimetableData.ClassItem> result = new ArrayList<>();
        for (TimetableData.ClassItem item : source) {
            if ("COMMON".equals(item.audience) || group.equals(item.audience)) {
                result.add(item);
            }
        }
        result.sort(Comparator.comparing((TimetableData.ClassItem item) -> item.start)
                .thenComparing(item -> item.id));
        return Collections.unmodifiableList(result);
    }

    private static Map<String, Map<String, List<TimetableData.ClassItem>>> load() {
        Map<String, Map<String, List<TimetableData.ClassItem>>> result = new HashMap<>();
        for (String division : DIVISIONS) {
            Map<String, List<TimetableData.ClassItem>> days = new HashMap<>();
            for (String day : TimetableData.DAYS) days.put(day, new ArrayList<>());
            result.put(division, days);
        }

        try {
            byte[] packed = Base64.getDecoder().decode(COMPRESSED_DATA);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new GZIPInputStream(new ByteArrayInputStream(packed)),
                    StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split("\\|", 6);
                    if (fields.length != 6) continue;
                    String day = dayName(fields[0]);
                    String division = normalizeDivision(fields[1]);
                    if (day.isEmpty() || !isSupportedDivision(division)) continue;
                    String group = fields[4];
                    TimetableData.ClassItem item = parseItem(
                            day, division, fields[2], fields[3], group, fields[5]);
                    if (item != null) result.get(division).get(day).add(item);
                }
            }
        } catch (Exception error) {
            throw new IllegalStateException("The D. Y. Patil timetable data could not be loaded.", error);
        }

        // The printed master timetable has the same short and lunch breaks for every division.
        for (String division : DIVISIONS) {
            Map<String, List<TimetableData.ClassItem>> days = result.get(division);
            for (String day : TimetableData.DAYS) {
                List<TimetableData.ClassItem> items = days.get(day);
                items.add(new TimetableData.ClassItem(
                        "dyp-" + division + "-" + day.substring(0, 3).toLowerCase(Locale.ENGLISH) + "-short-break",
                        "11:00", "11:30", "Short Break", "", "", "", "", "COMMON",
                        TimetableData.Kind.SHORT_BREAK));
                items.add(new TimetableData.ClassItem(
                        "dyp-" + division + "-" + day.substring(0, 3).toLowerCase(Locale.ENGLISH) + "-lunch",
                        "13:30", "14:30", "Lunch Break", "", "", "", "", "COMMON",
                        TimetableData.Kind.LUNCH));
                items.sort(Comparator.comparing((TimetableData.ClassItem item) -> item.start)
                        .thenComparing(item -> item.id));
                days.put(day, Collections.unmodifiableList(items));
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static TimetableData.ClassItem parseItem(
            String day, String division, String start, String end,
            String group, String source) {
        String raw = source == null ? "" : source.trim();
        if (raw.isEmpty()) return null;

        String normalizedGroup = "COMMON".equals(group) ? "" : group;
        // Practical timetable cells start with their audience tag (A1-, B2-, etc.).
        // Remove that tag before parsing the subject/faculty/location fields.
        if (!normalizedGroup.isEmpty()
                && raw.regionMatches(true, 0, normalizedGroup + "-", 0, normalizedGroup.length() + 1)) {
            raw = raw.substring(normalizedGroup.length() + 1).trim();
        }

        String code;
        String faculty = "";
        String room = "";
        if ("LIBRARY".equalsIgnoreCase(raw)) {
            code = "LIBRARY";
            room = "Library";
        } else {
            String[] parts = raw.split("-", 3);
            code = parts[0].trim().toUpperCase(Locale.ENGLISH);
            if (parts.length > 1) faculty = parts[1].trim();
            if (parts.length > 2) room = parts[2].trim();
            if ("WORKSHOP".equals(code)) {
                java.util.regex.Matcher location = java.util.regex.Pattern
                        .compile("\\(([^)]+)\\)").matcher(raw);
                if (location.find()) room = "Workshop · " + location.group(1);
                else room = "Workshop";
            } else if (room.matches("[A-Z]\\-\\d{3}")) {
                room = "Wing " + room.charAt(0) + " · " + room;
            }
        }

        String subject;
        switch (code) {
            case "FPL": subject = "Fundamentals of Programming Languages"; break;
            case "PHY": subject = "Engineering Physics"; break;
            case "EM": subject = "Engineering Mechanics"; break;
            case "MATH": subject = "Mathematics"; break;
            case "BXE": subject = "Elements of Electronics"; break;
            case "BEE": subject = "Basic Electrical Engineering"; break;
            case "EG": subject = "Engineering Graphics"; break;
            case "DTL": subject = "Design Thinking Lab"; break;
            case "CHEM": subject = "Engineering Chemistry"; break;
            case "WORKSHOP": subject = "Workshop"; break;
            case "LIBRARY": subject = "Library"; break;
            default: subject = code;
        }

        String teacher = faculty.isEmpty() ? "" : "Faculty " + faculty;
        TimetableData.Kind kind = "LIBRARY".equals(code)
                ? TimetableData.Kind.LIBRARY
                : (!normalizedGroup.isEmpty() || "WORKSHOP".equals(code)
                    ? TimetableData.Kind.PRACTICAL : TimetableData.Kind.CLASS);
        String id = "dyp-" + division.toLowerCase(Locale.ENGLISH) + "-"
                + day.substring(0, 3).toLowerCase(Locale.ENGLISH) + "-"
                + start.replace(":", "") + "-"
                + (normalizedGroup.isEmpty() ? "common" : normalizedGroup.toLowerCase(Locale.ENGLISH))
                + "-" + code.toLowerCase(Locale.ENGLISH);
        return new TimetableData.ClassItem(
                id, start, end, subject, code, teacher, room,
                normalizedGroup, normalizedGroup.isEmpty() ? "COMMON" : normalizedGroup, kind);
    }

    private static String normalizeDivision(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ENGLISH);
    }

    private static String dayName(String value) {
        if (value == null) return "";
        String normalized = value.trim().toLowerCase(Locale.ENGLISH);
        switch (normalized) {
            case "mon": case "monday": return "Monday";
            case "tue": case "tuesday": return "Tuesday";
            case "wed": case "wednesday": return "Wednesday";
            case "thu": case "thursday": return "Thursday";
            case "fri": case "friday": return "Friday";
            default: return "";
        }
    }
}
