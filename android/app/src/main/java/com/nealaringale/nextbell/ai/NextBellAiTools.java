package com.nealaringale.nextbell.ai;

import com.google.firebase.ai.type.FunctionDeclaration;
import com.google.firebase.ai.type.Schema;
import com.google.firebase.ai.type.Tool;
import com.nealaringale.nextbell.CollegeScheduleData;
import com.nealaringale.nextbell.StudentPlannerStore;
import com.nealaringale.nextbell.TimetableData;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import kotlinx.serialization.json.JsonArray;
import kotlinx.serialization.json.JsonElement;
import kotlinx.serialization.json.JsonElementKt;
import kotlinx.serialization.json.JsonNull;
import kotlinx.serialization.json.JsonObject;

/**
 * Narrowly-scoped deterministic function tools exposed to Gemini via Firebase AI Logic.
 * Uses pure Java Maps/Lists for tool payloads so tool execution is 100% deterministic
 * on both Android devices and JVM unit tests.
 */
public final class NextBellAiTools {

    public static final class UiCardPayload {
        public static final String TYPE_NEXT_CLASS = "NEXT_CLASS";
        public static final String TYPE_DAY_SCHEDULE = "DAY_SCHEDULE";

        public final String type;
        public final String title;
        public final String subtitle;
        public final String badge;
        public final List<String> lines;

        public UiCardPayload(String type, String title, String subtitle,
                             String badge, List<String> lines) {
            this.type = type;
            this.title = title;
            this.subtitle = subtitle;
            this.badge = badge;
            this.lines = lines == null ? Collections.emptyList() : Collections.unmodifiableList(lines);
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("type", type);
                obj.put("title", title);
                obj.put("subtitle", subtitle);
                obj.put("badge", badge);
                JSONArray arr = new JSONArray();
                for (String l : lines) arr.put(l);
                obj.put("lines", arr);
            } catch (Exception ignored) {}
            return obj;
        }

        public static UiCardPayload fromJson(JSONObject obj) {
            if (obj == null) return null;
            String type = obj.optString("type", "");
            String title = obj.optString("title", "");
            if (type.isEmpty() || title.isEmpty()) return null;
            List<String> lines = new ArrayList<>();
            JSONArray arr = obj.optJSONArray("lines");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    String s = arr.optString(i, "");
                    if (!s.isEmpty()) lines.add(s);
                }
            }
            return new UiCardPayload(
                    type, title, obj.optString("subtitle", ""),
                    obj.optString("badge", ""), lines);
        }
    }

    public static final class ToolExecutionResult {
        public final Map<String, Object> payload;
        public final UiCardPayload uiCard;

        public ToolExecutionResult(Map<String, Object> payload, UiCardPayload uiCard) {
            this.payload = Collections.unmodifiableMap(payload);
            this.uiCard = uiCard;
        }

        public JsonObject toKotlinJsonObject() {
            return mapToJsonObject(payload);
        }
    }

    private final StudentContextProvider provider;

    public NextBellAiTools(StudentContextProvider provider) {
        this.provider = provider;
    }

    public static Tool buildToolBundle() {
        List<FunctionDeclaration> declarations = Arrays.asList(
                new FunctionDeclaration(
                        "getStudentProfile",
                        "Get the active student's authorized academic profile (college, division, practical group/batch, and academic label). Contains no sensitive PII.",
                        Collections.emptyMap(),
                        Collections.emptyList()
                ),
                new FunctionDeclaration(
                        "getTodaySchedule",
                        "Get the student's authoritative timetable for today (device local date), including lectures, practicals, rooms, faculty, and breaks.",
                        Collections.emptyMap(),
                        Collections.emptyList()
                ),
                new FunctionDeclaration(
                        "getScheduleForDate",
                        "Get the student's authoritative timetable for a specific ISO calendar date (YYYY-MM-DD), e.g., tomorrow or a specific weekday.",
                        mapOf("date", Schema.str("ISO-8601 date in YYYY-MM-DD format.")),
                        Collections.emptyList()
                ),
                new FunctionDeclaration(
                        "getNextClass",
                        "Get the currently ongoing or next upcoming lecture/practical for today along with exact minutes remaining.",
                        Collections.emptyMap(),
                        Collections.emptyList()
                ),
                new FunctionDeclaration(
                        "getFreeTimeSlots",
                        "Find breaks and open study windows (>= 15 minutes) for a given ISO date (or today if omitted).",
                        mapOf("date", Schema.str("Optional ISO-8601 date YYYY-MM-DD. Defaults to today.")),
                        Collections.singletonList("date")
                ),
                new FunctionDeclaration(
                        "getStudyPlannerItems",
                        "Retrieve the student's saved assignments, exams, and tasks from the NextBell Study desk.",
                        Collections.emptyMap(),
                        Collections.emptyList()
                ),
                new FunctionDeclaration(
                        "getApplicationHelp",
                        "Get accurate documentation about NextBell features, settings, notifications, themes, backups, AI timetable scanning, privacy, or campus guide availability.",
                        mapOf("topic", Schema.enumeration(
                                Arrays.asList("timetable", "notifications", "themes", "privacy", "backup", "scanning", "campus_guide", "general"),
                                "Help topic identifier."
                        )),
                        Collections.singletonList("topic")
                )
        );
        return Tool.functionDeclarations(declarations);
    }

    public ToolExecutionResult execute(String functionName, Map<String, JsonElement> rawArgs) {
        if (functionName == null) {
            return errorResult("Missing tool name.");
        }
        try {
            switch (functionName) {
                case "getStudentProfile":
                    return handleGetStudentProfile();
                case "getTodaySchedule":
                    return handleGetScheduleForDate(provider.today());
                case "getScheduleForDate":
                    return handleGetScheduleForDateArg(rawArgs);
                case "getNextClass":
                    return handleGetNextClass();
                case "getFreeTimeSlots":
                    return handleGetFreeTimeSlots(rawArgs);
                case "getStudyPlannerItems":
                    return handleGetStudyPlannerItems();
                case "getApplicationHelp":
                    return handleGetApplicationHelp(rawArgs);
                default:
                    return errorResult("Unknown tool requested: " + functionName);
            }
        } catch (Exception e) {
            return errorResult("Unable to read requested NextBell data.");
        }
    }

    private ToolExecutionResult handleGetStudentProfile() {
        StudentContextProvider.ProfileSnapshot p = provider.getProfile();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("collegeId", p.collegeId);
        out.put("collegeName", p.collegeName);
        out.put("division", p.division);
        out.put("practicalGroup", p.practicalGroup);
        out.put("academicLabel", p.academicLabel);
        if (!p.firstName.isEmpty()) {
            out.put("firstName", p.firstName);
        }
        return new ToolExecutionResult(out, null);
    }

    private ToolExecutionResult handleGetScheduleForDateArg(Map<String, JsonElement> args) {
        String dateStr = stringArg(args, "date");
        if (dateStr.isEmpty()) {
            return errorResult("Argument 'date' (YYYY-MM-DD) is required.");
        }
        try {
            LocalDate parsed = LocalDate.parse(dateStr);
            LocalDate today = provider.today();
            if (parsed.isBefore(today.minusYears(1)) || parsed.isAfter(today.plusYears(1))) {
                return errorResult("Date must be within 1 year of today.");
            }
            return handleGetScheduleForDate(parsed);
        } catch (DateTimeParseException e) {
            return errorResult("Invalid date format. Expected YYYY-MM-DD.");
        }
    }

    private ToolExecutionResult handleGetScheduleForDate(LocalDate date) {
        List<TimetableData.ClassItem> items = provider.getScheduleForDate(date);
        String day = CollegeScheduleData.dayName(date);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("date", date.toString());
        out.put("day", day);
        out.put("totalEntries", items.size());

        List<Map<String, Object>> arr = new ArrayList<>();
        List<String> cardLines = new ArrayList<>();
        int academicCount = 0;

        for (TimetableData.ClassItem item : items) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("start", item.start);
            row.put("end", item.end);
            row.put("subject", item.subject);
            row.put("code", item.code);
            row.put("teacher", item.teacher);
            row.put("room", item.room);
            row.put("batch", item.batch);
            row.put("kind", item.kind.name());
            row.put("isBreak", item.isBreak());
            arr.add(row);

            if (item.isAcademic()) {
                academicCount++;
                if (cardLines.size() < 5) {
                    String roomPart = item.room.isEmpty() ? "" : " · " + item.room;
                    cardLines.add(item.start + "–" + item.end + "  " + item.subject + roomPart);
                }
            }
        }
        out.put("academicClassCount", academicCount);
        out.put("entries", arr);

        UiCardPayload card = academicCount > 0
                ? new UiCardPayload(
                        UiCardPayload.TYPE_DAY_SCHEDULE,
                        day + " · " + academicCount + (academicCount == 1 ? " class" : " classes"),
                        date.toString(),
                        "TIMETABLE",
                        cardLines
                )
                : null;
        return new ToolExecutionResult(out, card);
    }

    private ToolExecutionResult handleGetNextClass() {
        LocalDate today = provider.today();
        LocalTime now = provider.now();
        List<TimetableData.ClassItem> entries = provider.getScheduleForDate(today);
        ScheduleCalculator.NextClassInfo info =
                ScheduleCalculator.findNextOrOngoing(entries, today, now);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("date", today.toString());
        out.put("day", CollegeScheduleData.dayName(today));
        out.put("currentTime", ScheduleCalculator.formatMinutes(now.getHour() * 60 + now.getMinute()));

        if (info == null) {
            out.put("hasNextClassToday", false);
            out.put("reason", entries.isEmpty()
                    ? "No classes scheduled today."
                    : "All classes for today have finished.");
            return new ToolExecutionResult(out, null);
        }

        TimetableData.ClassItem c = info.item;
        out.put("hasNextClassToday", true);
        out.put("ongoing", info.ongoing);
        out.put("minutesRemaining", info.minutesRemaining);
        out.put("start", c.start);
        out.put("end", c.end);
        out.put("subject", c.subject);
        out.put("code", c.code);
        out.put("teacher", c.teacher);
        out.put("room", c.room);
        out.put("batch", c.batch);
        out.put("kind", c.kind.name());

        String badge = info.ongoing
                ? "IN PROGRESS · " + info.minutesRemaining + "m left"
                : "STARTS IN " + info.minutesRemaining + "m";
        List<String> lines = new ArrayList<>();
        lines.add(c.start + " – " + c.end + (c.room.isEmpty() ? "" : " · Room " + c.room));
        if (!c.teacher.isEmpty()) lines.add("Faculty: " + c.teacher);
        if (!c.batch.isEmpty()) lines.add("Batch: " + c.batch);

        UiCardPayload card = new UiCardPayload(
                UiCardPayload.TYPE_NEXT_CLASS,
                c.subject,
                CollegeScheduleData.dayName(today),
                badge,
                lines
        );
        return new ToolExecutionResult(out, card);
    }

    private ToolExecutionResult handleGetFreeTimeSlots(Map<String, JsonElement> args) {
        LocalDate date = provider.today();
        String dateStr = stringArg(args, "date");
        if (!dateStr.isEmpty()) {
            try {
                date = LocalDate.parse(dateStr);
            } catch (DateTimeParseException e) {
                return errorResult("Invalid date format. Expected YYYY-MM-DD.");
            }
        }
        List<TimetableData.ClassItem> entries = provider.getScheduleForDate(date);
        List<ScheduleCalculator.FreeSlot> free = ScheduleCalculator.findFreeSlots(entries);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("date", date.toString());
        out.put("day", CollegeScheduleData.dayName(date));
        out.put("hasScheduledDay", !entries.isEmpty());
        List<Map<String, Object>> arr = new ArrayList<>();
        for (ScheduleCalculator.FreeSlot slot : free) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("start", slot.start);
            s.put("end", slot.end);
            s.put("durationMinutes", slot.durationMinutes);
            s.put("label", slot.label);
            arr.add(s);
        }
        out.put("freeSlots", arr);
        return new ToolExecutionResult(out, null);
    }

    private ToolExecutionResult handleGetStudyPlannerItems() {
        List<StudentPlannerStore.Item> items = provider.getPlannerItems();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalCount", items.size());
        List<Map<String, Object>> arr = new ArrayList<>();
        int pending = 0;
        for (StudentPlannerStore.Item item : items) {
            if (!item.completed) pending++;
            if (arr.size() >= 20) continue;
            Map<String, Object> obj = new LinkedHashMap<>();
            obj.put("type", item.type);
            obj.put("title", item.title);
            obj.put("course", item.course);
            obj.put("dueDate", item.dueDate == null ? "" : item.dueDate.toString());
            obj.put("priority", item.priority);
            obj.put("completed", item.completed);
            arr.add(obj);
        }
        out.put("pendingCount", pending);
        out.put("items", arr);
        return new ToolExecutionResult(out, null);
    }

    private ToolExecutionResult handleGetApplicationHelp(Map<String, JsonElement> args) {
        String topic = stringArg(args, "topic").toLowerCase(Locale.ENGLISH);
        if (topic.isEmpty()) topic = "general";

        String answer;
        switch (topic) {
            case "timetable":
                answer = "NextBell supports bundled offline schedules for NMIET First Year (Divisions A–P, roll-derived practical batches) and D. Y. Patil Pimpri (Divisions A–T, A1/A2 practical groups), plus custom imported/AI-scanned schedules. Switch college or division in You (Settings) -> Profile.";
                break;
            case "notifications":
                answer = "NextBell schedules local reminders for upcoming classes and Study desk deadlines when Android notifications are allowed. Battery optimization settings on some phones (like ColorOS/realme) may delay alarms unless background activity is allowed.";
                break;
            case "themes":
                answer = "NextBell offers three built-in themes in You (Settings): Slate (calm dark), Porcelain (warm light), and Dusk (warm low-glare evening), plus a reduced-motion toggle.";
                break;
            case "scanning":
                answer = "From onboarding or Settings, open Upload or scan timetable to scan a PDF or photo using ML Kit + Gemini AI. Always review detected subjects, times, rooms, and batches—your active timetable never changes until you save.";
                break;
            case "backup":
                answer = "Your profile, tasks, and expenses are stored locally on your phone. You can export/import a readable JSON backup in Settings, or optionally sign in for Firebase Cloud Sync.";
                break;
            case "privacy":
                answer = "NextBell AI receives only your local date/time, academic profile (college, division, batch), timetable, and Study tasks when needed. It never accesses your SMS messages, call logs, or expense records.";
                break;
            case "campus_guide":
                answer = "Dedicated campus building maps and facility navigation are not included in this release yet. Room and wing labels appear wherever listed in the official timetable.";
                break;
            default:
                answer = "NextBell has five main areas: Today (live next class & countdown), Schedule (weekly classes & rooms), Study (assignments, exams & tasks), Money (daily/weekly expense tracking), and You (profile, themes, backups & cloud sync).";
                break;
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("topic", topic);
        out.put("help", answer);
        return new ToolExecutionResult(out, null);
    }

    private static ToolExecutionResult errorResult(String msg) {
        Map<String, Object> obj = new LinkedHashMap<>();
        obj.put("error", msg);
        return new ToolExecutionResult(obj, null);
    }

    private static Map<String, Schema> mapOf(String key, Schema value) {
        Map<String, Schema> map = new LinkedHashMap<>();
        map.put(key, value);
        return map;
    }

    private static String stringArg(Map<String, JsonElement> args, String key) {
        if (args == null || !args.containsKey(key)) return "";
        JsonElement el = args.get(key);
        if (el == null) return "";
        try {
            String content = JsonElementKt.getContentOrNull(JsonElementKt.getJsonPrimitive(el));
            return content == null ? "" : content.trim();
        } catch (Exception ignored) {
            return "";
        }
    }

    @SuppressWarnings("unchecked")
    private static JsonObject mapToJsonObject(Map<String, Object> map) {
        Map<String, JsonElement> converted = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            converted.put(entry.getKey(), toJsonElement(entry.getValue()));
        }
        return new JsonObject(converted);
    }

    @SuppressWarnings("unchecked")
    private static JsonElement toJsonElement(Object value) {
        if (value == null) return JsonNull.INSTANCE;
        if (value instanceof Boolean) return JsonElementKt.JsonPrimitive((Boolean) value);
        if (value instanceof Number) return JsonElementKt.JsonPrimitive((Number) value);
        if (value instanceof String) return JsonElementKt.JsonPrimitive((String) value);
        if (value instanceof Map) return mapToJsonObject((Map<String, Object>) value);
        if (value instanceof List) {
            List<JsonElement> list = new ArrayList<>();
            for (Object item : (List<?>) value) list.add(toJsonElement(item));
            return new JsonArray(list);
        }
        return JsonElementKt.JsonPrimitive(String.valueOf(value));
    }
}
