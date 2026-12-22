package com.nealaringale.nextbell;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** User-owned timetable data, independent of any built-in college schedule. */
public final class CustomTimetableStore {
    public static final String PREF_KEY = "custom_timetable_v1";
    public static final String GROUP_KEY = "custom_timetable_group";
    public static final String[] DAYS = {
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    };

    private CustomTimetableStore() {}

    public static final class Entry {
        public final String id, day, start, end, subject, code, teacher, room, group, recurrence;
        public final TimetableData.Kind kind;

        public Entry(String id, String day, String start, String end, String subject,
                     String code, String teacher, String room, String group,
                     TimetableData.Kind kind) {
            this(id, day, start, end, subject, code, teacher, room, group, kind, "WEEKLY");
        }

        public Entry(String id, String day, String start, String end, String subject,
                     String code, String teacher, String room, String group,
                     TimetableData.Kind kind, String recurrence) {
            this.id = blank(id) ? "custom-" + UUID.randomUUID() : id.trim();
            this.day = normalizeDay(day);
            this.start = normalizeTime(start);
            this.end = normalizeTime(end);
            this.subject = clean(subject);
            this.code = clean(code);
            this.teacher = clean(teacher);
            this.room = clean(room);
            this.group = normalizeGroup(group);
            this.kind = kind == null ? TimetableData.Kind.CLASS : kind;
            this.recurrence = normalizeRecurrence(recurrence);
        }

        public TimetableData.ClassItem toClassItem() {
            return new TimetableData.ClassItem(id, start, end, subject, code, teacher,
                    room, group, group.isEmpty() ? "COMMON" : group, kind);
        }

        JSONObject toJson() throws Exception {
            JSONObject value = new JSONObject();
            value.put("id", id);
            value.put("day", day);
            value.put("start", start);
            value.put("end", end);
            value.put("subject", subject);
            value.put("code", code);
            value.put("teacher", teacher);
            value.put("room", room);
            value.put("group", group);
            value.put("kind", kind.name());
            value.put("recurrence", recurrence);
            return value;
        }
    }

    public static JSONObject load(SharedPreferences prefs) {
        if (prefs == null) return new JSONObject();
        try {
            JSONObject value = new JSONObject(prefs.getString(PREF_KEY, "{}"));
            int version = value.optInt("schemaVersion", 0);
            if (version == 1 || version == 2) return value;
        } catch (Exception ignored) {}
        return new JSONObject();
    }

    public static JSONObject ensure(SharedPreferences prefs) {
        JSONObject value = load(prefs);
        try {
            value.put("schemaVersion", 2);
            if (!value.has("id")) value.put("id", "timetable-" + UUID.randomUUID());
            if (!value.has("institution")) value.put("institution", "");
            if (!value.has("programme")) value.put("programme", "");
            if (!value.has("term")) value.put("term", "");
            if (!value.has("timezone")) value.put("timezone", ZoneId.systemDefault().getId());
            if (!value.has("groups")) value.put("groups", new JSONArray());
            if (!value.has("entries")) value.put("entries", new JSONArray());
            if (!value.has("updatedAtMs")) value.put("updatedAtMs", System.currentTimeMillis());
            save(prefs, value);
        } catch (Exception ignored) {}
        return value;
    }

    public static void save(SharedPreferences prefs, JSONObject value) {
        if (prefs == null || value == null) return;
        try {
            value.put("schemaVersion", 2);
            value.put("updatedAtMs", System.currentTimeMillis());
            prefs.edit().putString(PREF_KEY, value.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void setMetadata(SharedPreferences prefs, String institution,
                                   String programme, String term, String timezone,
                                   List<String> groups) {
        JSONObject value = ensure(prefs);
        try {
            ZoneId zone = ZoneId.of(blank(timezone)
                    ? ZoneId.systemDefault().getId() : timezone.trim());
            JSONArray groupArray = new JSONArray();
            if (groups != null) {
                for (String raw : groups) {
                    String group = normalizeGroup(raw);
                    if (!group.isEmpty() && !containsIgnoreCase(groupArray, group)) {
                        groupArray.put(group);
                    }
                }
            }
            value.put("institution", clean(institution));
            value.put("programme", clean(programme));
            value.put("term", clean(term));
            value.put("timezone", zone.getId());
            value.put("groups", groupArray);
        } catch (Exception ignored) {}
        save(prefs, value);
    }

    public static String institution(SharedPreferences prefs) { return load(prefs).optString("institution", ""); }
    public static String programme(SharedPreferences prefs) { return load(prefs).optString("programme", ""); }
    public static String term(SharedPreferences prefs) { return load(prefs).optString("term", ""); }

    public static ZoneId zone(SharedPreferences prefs) {
        try {
            return ZoneId.of(load(prefs).optString("timezone", ZoneId.systemDefault().getId()));
        } catch (Exception ignored) {
            return ZoneId.systemDefault();
        }
    }

    public static List<String> groups(SharedPreferences prefs) {
        List<String> result = new ArrayList<>();
        JSONArray values = load(prefs).optJSONArray("groups");
        if (values != null) for (int i = 0; i < values.length(); i++) {
            String group = normalizeGroup(values.optString(i, ""));
            if (!group.isEmpty() && !containsIgnoreCase(result, group)) result.add(group);
        }
        return result;
    }

    public static String selectedGroup(SharedPreferences prefs) {
        String value = prefs == null ? "ALL" : prefs.getString(GROUP_KEY, "ALL");
        return blank(value) ? "ALL" : value.trim();
    }

    public static void setSelectedGroup(SharedPreferences prefs, String group) {
        if (prefs != null) prefs.edit().putString(GROUP_KEY, blank(group) ? "ALL" : group.trim()).apply();
    }

    public static String groupLabel(SharedPreferences prefs) {
        String group = selectedGroup(prefs);
        return "ALL".equalsIgnoreCase(group) ? "All groups" : "Group " + group;
    }

    public static void setGroupRules(SharedPreferences prefs, JSONArray rules) {
        JSONObject document = ensure(prefs);
        try {
            document.put("groupRules", rules == null ? new JSONArray() : rules);
            save(prefs, document);
        } catch (Exception ignored) {}
    }

    public static JSONArray groupRules(SharedPreferences prefs) {
        JSONArray rules = load(prefs).optJSONArray("groupRules");
        return rules == null ? new JSONArray() : rules;
    }

    /** Resolves a student's typed roll number / PRN against explicit ranges in the source timetable. */
    public static String matchGroup(JSONArray rules, String identifier) {
        if (rules == null || blank(identifier)) return "";
        String input = identifier.trim();
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null) continue;
            String label = rule.optString("label", rule.optString("id", "")).trim();
            if (!label.isEmpty() && label.equalsIgnoreCase(input)) return label;
        }
        java.math.BigInteger value = numericValue(identifier);
        if (value == null) return "";
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null) continue;
            if (isIdentifierInRange(identifier, rule.optString("rangeStart", ""),
                    rule.optString("rangeEnd", ""))) {
                return rule.optString("label", rule.optString("id", "")).trim();
            }
        }
        return "";
    }

    public static boolean isIdentifierInRange(String identifier, String rangeStart, String rangeEnd) {
        java.math.BigInteger value = numericValue(identifier);
        java.math.BigInteger first = numericValue(rangeStart);
        java.math.BigInteger last = numericValue(rangeEnd);
        return value != null && first != null && last != null
                && first.compareTo(last) <= 0
                && value.compareTo(first) >= 0 && value.compareTo(last) <= 0;
    }

    private static java.math.BigInteger numericValue(String raw) {
        if (raw == null) return null;
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return null;
        try { return new java.math.BigInteger(digits); }
        catch (Exception ignored) { return null; }
    }

    public static boolean hasEntries(SharedPreferences prefs) {
        JSONArray values = load(prefs).optJSONArray("entries");
        return values != null && values.length() > 0;
    }

    public static List<Entry> entries(SharedPreferences prefs) {
        List<Entry> result = new ArrayList<>();
        JSONArray values = load(prefs).optJSONArray("entries");
        if (values == null) return result;
        for (int i = 0; i < values.length(); i++) {
            Entry entry = fromJson(values.optJSONObject(i));
            if (entry != null) result.add(entry);
        }
        result.sort(Comparator.comparing((Entry item) -> dayIndex(item.day))
                .thenComparing(item -> item.start));
        return result;
    }

    public static List<TimetableData.ClassItem> forDay(SharedPreferences prefs,
                                                        String day, boolean filterGroup) {
        String normalized = normalizeDay(day);
        if (normalized.isEmpty()) return Collections.emptyList();
        String selected = selectedGroup(prefs);
        List<TimetableData.ClassItem> result = new ArrayList<>();
        for (Entry entry : entries(prefs)) {
            if (!normalized.equals(entry.day)) continue;
            if (filterGroup && !entry.group.isEmpty()
                    && ("ALL".equalsIgnoreCase(selected)
                    || !entry.group.equalsIgnoreCase(selected))) continue;
            result.add(entry.toClassItem());
        }
        result.sort(Comparator.comparing(item -> item.start));
        return result;
    }

    public static String putEntry(SharedPreferences prefs, Entry entry) {
        if (entry == null) return "Class details are missing.";
        String error = validate(entry);
        if (!error.isEmpty()) return error;

        // Concurrent sessions can belong to separate groups. A common class
        // overlaps every student's schedule and therefore conflicts with any
        // class at the same time.
        LocalTime start = LocalTime.parse(entry.start);
        LocalTime end = LocalTime.parse(entry.end);
        for (Entry current : entries(prefs)) {
            if (current.id.equals(entry.id) || !current.day.equals(entry.day)) continue;
            boolean sameAudience = current.group.isEmpty() || entry.group.isEmpty()
                    || current.group.equalsIgnoreCase(entry.group);
            if (!sameAudience || exclusiveAlternatingWeeks(current, entry)) continue;
            LocalTime otherStart = LocalTime.parse(current.start);
            LocalTime otherEnd = LocalTime.parse(current.end);
            if (start.isBefore(otherEnd) && otherStart.isBefore(end)) {
                return "This class overlaps " + current.subject + " for the same group.";
            }
        }

        JSONObject document = ensure(prefs);
        JSONArray old = document.optJSONArray("entries");
        JSONArray updated = new JSONArray();
        try {
            if (old != null) for (int i = 0; i < old.length(); i++) {
                JSONObject row = old.optJSONObject(i);
                if (row != null && !entry.id.equals(row.optString("id"))) updated.put(row);
            }
            updated.put(entry.toJson());
            document.put("entries", updated);
            save(prefs, document);
            return "";
        } catch (Exception ignored) {
            return "Could not save this class.";
        }
    }

    public static void removeEntry(SharedPreferences prefs, String id) {
        JSONObject document = load(prefs);
        JSONArray old = document.optJSONArray("entries");
        JSONArray updated = new JSONArray();
        if (old != null) for (int i = 0; i < old.length(); i++) {
            JSONObject row = old.optJSONObject(i);
            if (row != null && !id.equals(row.optString("id"))) updated.put(row);
        }
        try {
            document.put("entries", updated);
            save(prefs, document);
        } catch (Exception ignored) {}
    }

    /** Validates times and detects overlapping sessions for the same audience. */
    public static String validateSchedule(List<Entry> entries) {
        if (entries == null || entries.isEmpty()) return "No classes were found.";
        List<Entry> accepted = new ArrayList<>();
        for (Entry entry : entries) {
            String error = validate(entry);
            if (!error.isEmpty()) return error;
            LocalTime start = LocalTime.parse(entry.start);
            LocalTime end = LocalTime.parse(entry.end);
            for (Entry previous : accepted) {
                if (!previous.day.equals(entry.day)) continue;
                boolean sameAudience = previous.group.isEmpty() || entry.group.isEmpty()
                        || previous.group.equalsIgnoreCase(entry.group);
                if (!sameAudience || exclusiveAlternatingWeeks(previous, entry)) continue;
                LocalTime previousStart = LocalTime.parse(previous.start);
                LocalTime previousEnd = LocalTime.parse(previous.end);
                if (start.isBefore(previousEnd) && previousStart.isBefore(end)) {
                    return entry.day + " has overlapping sessions for the same group: "
                            + previous.subject + " and " + entry.subject + ".";
                }
            }
            accepted.add(entry);
        }
        return "";
    }

    /** Replaces a complete reviewed import in one write, so a partial parse never activates. */
    public static String replaceEntries(SharedPreferences prefs, List<Entry> entries) {
        if (prefs == null || entries == null || entries.isEmpty()) return "No classes were found.";
        String scheduleError = validateSchedule(entries);
        if (!scheduleError.isEmpty()) return scheduleError;
        JSONArray array = new JSONArray();
        for (Entry entry : entries) {
            try { array.put(entry.toJson()); }
            catch (Exception ignored) { return "Could not encode a timetable class."; }
        }
        JSONObject document = ensure(prefs);
        try {
            document.put("entries", array);
            save(prefs, document);
            return "";
        } catch (Exception ignored) {
            return "Could not save the imported timetable.";
        }
    }

    /** Date-aware schedule lookup supports first/second/fourth Saturday rules. */
    public static List<TimetableData.ClassItem> forDate(
            SharedPreferences prefs, java.time.LocalDate date, boolean filterGroup) {
        if (date == null) return Collections.emptyList();
        String day = date.getDayOfWeek().getDisplayName(
                java.time.format.TextStyle.FULL, Locale.ENGLISH);
        String selected = selectedGroup(prefs);
        List<TimetableData.ClassItem> result = new ArrayList<>();
        int saturdayOccurrence = (date.getDayOfMonth() - 1) / 7 + 1;
        for (Entry entry : entries(prefs)) {
            if (!day.equals(entry.day)) continue;
            if (!occursInRotationWeek(entry.recurrence, date, rotationAnchorMonday(prefs))) continue;
            if ("SECOND_AND_FOURTH_SATURDAY".equals(entry.recurrence)
                    && (saturdayOccurrence != 2 && saturdayOccurrence != 4)) continue;
            if ("FIRST_AND_THIRD_SATURDAY".equals(entry.recurrence)
                    && (saturdayOccurrence != 1 && saturdayOccurrence != 3)) continue;
            if (filterGroup && !entry.group.isEmpty()
                    && ("ALL".equalsIgnoreCase(selected)
                    || !entry.group.equalsIgnoreCase(selected))) continue;
            result.add(entry.toClassItem());
        }
        result.sort(Comparator.comparing(item -> item.start));
        return result;
    }

    public static void setRotationAnchorMonday(
            SharedPreferences prefs, String dateValue) {
        if (prefs == null) return;
        JSONObject document = ensure(prefs);
        String normalized = "";
        try {
            if (dateValue != null && !dateValue.trim().isEmpty()) {
                java.time.LocalDate date = java.time.LocalDate.parse(dateValue.trim());
                normalized = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(
                        java.time.DayOfWeek.MONDAY)).toString();
            }
            document.put("rotationAnchorMonday", normalized);
            save(prefs, document);
        } catch (Exception ignored) {}
    }

    public static String rotationAnchorMonday(SharedPreferences prefs) {
        return prefs == null ? "" : load(prefs).optString("rotationAnchorMonday", "");
    }

    public static boolean hasAlternatingWeekEntries(List<Entry> entries) {
        if (entries == null) return false;
        for (Entry entry : entries) {
            if ("WEEK_A".equals(entry.recurrence) || "WEEK_B".equals(entry.recurrence)) {
                return true;
            }
        }
        return false;
    }

    /** An A/B entry is inactive without a student-confirmed Week A Monday. */
    public static boolean occursInRotationWeek(
            String recurrence, java.time.LocalDate date, String anchorMondayValue) {
        if (!"WEEK_A".equals(recurrence) && !"WEEK_B".equals(recurrence)) return true;
        if (date == null || blank(anchorMondayValue)) return false;
        try {
            java.time.LocalDate anchor = java.time.LocalDate.parse(anchorMondayValue)
                    .with(java.time.temporal.TemporalAdjusters.previousOrSame(
                            java.time.DayOfWeek.MONDAY));
            java.time.LocalDate weekStart = date.with(
                    java.time.temporal.TemporalAdjusters.previousOrSame(
                            java.time.DayOfWeek.MONDAY));
            long weeks = java.time.temporal.ChronoUnit.WEEKS.between(anchor, weekStart);
            boolean weekA = Math.floorMod(weeks, 2L) == 0L;
            return "WEEK_A".equals(recurrence) == weekA;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean exclusiveAlternatingWeeks(Entry first, Entry second) {
        return ("WEEK_A".equals(first.recurrence) && "WEEK_B".equals(second.recurrence))
                || ("WEEK_B".equals(first.recurrence) && "WEEK_A".equals(second.recurrence));
    }

    public static String validate(Entry entry) {
        if (entry.day.isEmpty()) return "Choose a valid day.";
        if (entry.subject.isEmpty()) return "Enter a subject or activity name.";
        try {
            LocalTime start = LocalTime.parse(entry.start);
            LocalTime end = LocalTime.parse(entry.end);
            if (!start.isBefore(end)) return "The end time must be later than the start time.";
        } catch (Exception ignored) {
            return "Use valid time values such as 09:30 or 1:30 PM.";
        }
        return "";
    }

    public static String normalizeDay(String value) {
        if (value == null) return "";
        switch (value.trim().toLowerCase(Locale.ENGLISH).replace(".", "")) {
            case "mon": case "monday": return "Monday";
            case "tue": case "tues": case "tuesday": return "Tuesday";
            case "wed": case "wednesday": return "Wednesday";
            case "thu": case "thur": case "thurs": case "thursday": return "Thursday";
            case "fri": case "friday": return "Friday";
            case "sat": case "saturday": return "Saturday";
            case "sun": case "sunday": return "Sunday";
            default: return "";
        }
    }

    /**
     * Normalises the time formats commonly printed on college timetables.
     * Accepts 24-hour times, AM/PM with or without spaces, dotted separators,
     * A.M./P.M. suffixes and compact values such as 930 or 1430.
     */
    public static String normalizeTime(String raw) {
        if (raw == null) return "";
        String original = raw.trim();
        if (original.isEmpty()) return "";

        String value = original.toUpperCase(Locale.ENGLISH)
                .replaceAll("(?i)A\\s*\\.\\s*M\\.?", "AM")
                .replaceAll("(?i)P\\s*\\.\\s*M\\.?", "PM")
                .replaceAll("\\s+", " ")
                .trim();

        if ("NOON".equals(value)) return "12:00";
        if ("MIDNIGHT".equals(value)) return "00:00";

        // Compact clocks are common in printed timetable legends (e.g. 930, 1430).
        Matcher compact = Pattern.compile("^(\\d{3,4})\\s*(AM|PM)?$").matcher(value);
        if (compact.matches()) {
            String digits = compact.group(1);
            int hour;
            int minute;
            if (digits.length() == 3) {
                hour = Integer.parseInt(digits.substring(0, 1));
                minute = Integer.parseInt(digits.substring(1));
            } else {
                hour = Integer.parseInt(digits.substring(0, 2));
                minute = Integer.parseInt(digits.substring(2));
            }
            return formatNormalizedTime(original, hour, minute, compact.group(2));
        }

        Matcher clock = Pattern.compile(
                "(?<!\\d)(\\d{1,2})(?:\\s*[:.]\\s*(\\d{1,2}))?\\s*(AM|PM)?(?!\\s*\\d)"
        ).matcher(value);
        if (!clock.find()) return original;

        int hour;
        int minute;
        try {
            hour = Integer.parseInt(clock.group(1));
            minute = clock.group(2) == null ? 0 : Integer.parseInt(clock.group(2));
        } catch (NumberFormatException ignored) {
            return original;
        }
        return formatNormalizedTime(original, hour, minute, clock.group(3));
    }

    private static String formatNormalizedTime(
            String original, int hour, int minute, String meridiem) {
        if (minute < 0 || minute > 59) return original;
        if (meridiem != null) {
            if (hour < 1 || hour > 12) return original;
            if ("AM".equals(meridiem)) {
                if (hour == 12) hour = 0;
            } else if (hour != 12) {
                hour += 12;
            }
        } else if (hour < 0 || hour > 23) {
            return original;
        }
        return String.format(Locale.ENGLISH, "%02d:%02d", hour, minute);
    }

    private static Entry fromJson(JSONObject value) {
        if (value == null) return null;
        try {
            TimetableData.Kind kind;
            try { kind = TimetableData.Kind.valueOf(value.optString("kind", "CLASS")); }
            catch (Exception ignored) { kind = TimetableData.Kind.CLASS; }
            Entry entry = new Entry(value.optString("id", ""), value.optString("day", ""),
                    value.optString("start", ""), value.optString("end", ""),
                    value.optString("subject", ""), value.optString("code", ""),
                    value.optString("teacher", ""), value.optString("room", ""),
                    value.optString("group", ""), kind,
                    value.optString("recurrence", "WEEKLY"));
            return validate(entry).isEmpty() ? entry : null;
        } catch (Exception ignored) { return null; }
    }

    private static String normalizeRecurrence(String value) {
        String recurrence = clean(value).toUpperCase(Locale.ENGLISH).replace(' ', '_');
        if ("SECOND_AND_FOURTH_SATURDAY".equals(recurrence)
                || "FIRST_AND_THIRD_SATURDAY".equals(recurrence)
                || "WEEK_A".equals(recurrence)
                || "WEEK_B".equals(recurrence)
                || "WEEKLY".equals(recurrence)) return recurrence;
        return "WEEKLY";
    }

    private static String normalizeGroup(String value) {
        String group = clean(value);
        if ("ALL".equalsIgnoreCase(group) || "COMMON".equalsIgnoreCase(group)) return "";
        return group;
    }
    private static String clean(String value) { return value == null ? "" : value.trim(); }
    private static boolean blank(String value) { return value == null || value.trim().isEmpty(); }
    private static int dayIndex(String day) {
        return Arrays.asList(DAYS).indexOf(day);
    }
    private static boolean containsIgnoreCase(JSONArray values, String target) {
        for (int i = 0; i < values.length(); i++)
            if (target.equalsIgnoreCase(values.optString(i, ""))) return true;
        return false;
    }
    private static boolean containsIgnoreCase(List<String> values, String target) {
        for (String value : values) if (target.equalsIgnoreCase(value)) return true;
        return false;
    }

    public static List<TimetableData.ClassItem> forDay(String day) {
        NextBellApplication app = NextBellApplication.getInstance();
        if (app == null) return Collections.emptyList();
        SharedPreferences prefs = app.getSharedPreferences("nextbell_profile", android.content.Context.MODE_PRIVATE);
        return forDay(prefs, day, true);
    }

    public static String activeGroupLabel() {
        NextBellApplication app = NextBellApplication.getInstance();
        if (app == null) return "All groups";
        return groupLabel(app.getSharedPreferences("nextbell_profile", android.content.Context.MODE_PRIVATE));
    }
}
