package com.nealaringale.nextbell;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative parser: only creates classes when day and both times are explicit. */
public final class CustomTimetableImportParser {
    private static final Pattern DAY_ROW = Pattern.compile(
        "(?i)^\\s*(Monday|Mon|Tuesday|Tue|Tues|Wednesday|Wed|Thursday|Thu|Thur|Thurs|Friday|Fri|Saturday|Sat|Sunday|Sun)\\s*[,|;\\t ]+"
        + "(\\d{1,2}[:.]\\d{2}(?:\\s*[AP]M)?)\\s*(?:-|–|—|to)\\s*"
        + "(\\d{1,2}[:.]\\d{2}(?:\\s*[AP]M)?)\\s*[,|;\\t ]*(.*?)\\s*$",
        Pattern.CASE_INSENSITIVE
    );

    public static final class ParsedEntry {
        public final String day, start, end, subject, teacher, room, group, kind, recurrence;

        ParsedEntry(String day, String start, String end, String subject,
                    String teacher, String room, String group, String kind,
                    String recurrence) {
            this.day = day;
            this.start = CustomTimetableStore.normalizeTime(start);
            this.end = CustomTimetableStore.normalizeTime(end);
            this.subject = clean(subject);
            this.teacher = clean(teacher);
            this.room = clean(room);
            this.group = clean(group);
            this.kind = clean(kind);
            this.recurrence = clean(recurrence).isEmpty() ? "WEEKLY" : clean(recurrence);
        }
    }

    private CustomTimetableImportParser() {}

    public static List<ParsedEntry> parse(String source) {
        List<ParsedEntry> result = new ArrayList<>();
        if (source == null || source.trim().isEmpty()) return result;
        String[] lines = source.replace("\r", "").split("\n");
        if (source.indexOf(',') >= 0 || source.indexOf('\t') >= 0) {
            parseDelimited(lines, result);
        }
        if (result.isEmpty()) parseDayRows(lines, result);
        return result;
    }

    private static void parseDelimited(String[] lines, List<ParsedEntry> result) {
        int day = 0, start = 1, end = 2, subject = 3;
        int teacher = 4, room = 5, group = 6, kind = 7, recurrence = 8;
        int firstDataRow = 0;

        if (lines.length > 0) {
            String[] header = splitDelimited(lines[0]);
            boolean hasHeader = false;
            for (String cell : header) {
                String candidate = cell.trim().toLowerCase(Locale.ENGLISH)
                        .replace("_", "").replace(" ", "");
                if (candidate.equals("day") || candidate.equals("weekday")
                        || candidate.equals("start") || candidate.equals("from")
                        || candidate.equals("starttime") || candidate.equals("end")
                        || candidate.equals("to") || candidate.equals("endtime")
                        || candidate.equals("subject") || candidate.equals("course")
                        || candidate.equals("activity")) {
                    hasHeader = true;
                    break;
                }
            }
            if (hasHeader) {
                for (int i = 0; i < header.length; i++) {
                    String key = header[i].trim().toLowerCase(Locale.ENGLISH)
                            .replace("_", "").replace(" ", "");
                    if (key.contains("day")) day = i;
                    else if (key.equals("start") || key.equals("from") || key.equals("starttime")) start = i;
                    else if (key.equals("end") || key.equals("to") || key.equals("endtime")) end = i;
                    else if (key.contains("subject") || key.contains("course") || key.contains("activity")) subject = i;
                    else if (key.contains("teacher") || key.contains("faculty")) teacher = i;
                    else if (key.contains("room") || key.contains("venue")) room = i;
                    else if (key.contains("group") || key.contains("batch") || key.contains("division")) group = i;
                    else if (key.contains("type") || key.contains("kind")) kind = i;
                    else if (key.contains("recurrence") || key.contains("frequency")
                            || key.equals("weekpattern") || key.equals("week")) recurrence = i;
                }
                firstDataRow = 1;
            }
        }

        int required = Math.max(Math.max(day, start), Math.max(end, subject));
        for (int row = firstDataRow; row < lines.length; row++) {
            if (lines[row].trim().isEmpty()) continue;
            String[] cells = splitDelimited(lines[row]);
            if (cells.length <= required) continue;
            String normalizedDay = CustomTimetableStore.normalizeDay(cell(cells, day));
            String from = cell(cells, start);
            String until = cell(cells, end);
            String course = cell(cells, subject);
            if (normalizedDay.isEmpty() || course.isEmpty() || !validRange(from, until)) continue;
            result.add(new ParsedEntry(normalizedDay, from, until, course,
                    cell(cells, teacher), cell(cells, room), cell(cells, group),
                    cell(cells, kind), cell(cells, recurrence)));
        }
    }

    private static void parseDayRows(String[] lines, List<ParsedEntry> result) {
        for (String line : lines) {
            Matcher match = DAY_ROW.matcher(line);
            if (!match.matches()) continue;
            String details = match.group(4);
            String[] parts = details.split("\\s*[|;]\\s*", 4);
            String course = parts.length > 0 ? parts[0] : details;
            if (course.trim().isEmpty() || !validRange(match.group(2), match.group(3))) continue;
            result.add(new ParsedEntry(CustomTimetableStore.normalizeDay(match.group(1)),
                    match.group(2), match.group(3), course,
                    parts.length > 1 ? parts[1] : "",
                    parts.length > 2 ? parts[2] : "",
                    parts.length > 3 ? parts[3] : "", "", "WEEKLY"));
        }
    }

    private static boolean validRange(String from, String until) {
        try {
            return LocalTime.parse(CustomTimetableStore.normalizeTime(from))
                    .isBefore(LocalTime.parse(CustomTimetableStore.normalizeTime(until)));
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String[] splitDelimited(String line) {
        char delimiter = line.indexOf('\t') >= 0 ? '\t' : ',';
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == delimiter && !quoted) {
                cells.add(cell.toString().trim());
                cell.setLength(0);
            } else {
                cell.append(c);
            }
        }
        cells.add(cell.toString().trim());
        return cells.toArray(new String[0]);
    }

    private static String cell(String[] values, int index) {
        return index >= 0 && index < values.length ? clean(values[index]) : "";
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
