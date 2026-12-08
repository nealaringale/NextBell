package com.nealaringale.nextbell;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Stores a student's AI-reviewed timetable locally and exposes native schedule entries. */
public final class CustomTimetableStore {
    public static final String PREFS_NAME = "nextbell_profile";
    public static final String KEY_JSON = "custom_timetable_json";
    public static final String KEY_NAME = "custom_timetable_name";
    public static final String KEY_DIVISION = "custom_timetable_division";
    public static final String KEY_BATCH = "custom_timetable_batch";

    private CustomTimetableStore() {}

    public static boolean hasSchedule(Context context) {
        String raw = prefs(context).getString(KEY_JSON, "");
        if (raw == null || raw.trim().isEmpty()) return false;
        try {
            JSONArray entries = new JSONObject(raw).optJSONArray("entries");
            return entries != null && entries.length() > 0;
        } catch (JSONException ignored) {
            return false;
        }
    }

    public static String collegeName(Context context) {
        return prefs(context).getString(KEY_NAME, "My college");
    }

    public static void save(
            Context context,
            JSONObject timetable,
            String collegeName,
            String division,
            String batch
    ) throws JSONException {
        JSONArray entries = timetable.optJSONArray("entries");
        if (entries == null || entries.length() == 0) {
            throw new JSONException("A timetable must contain at least one class.");
        }
        String normalizedDivision = clean(division, 40);
        SharedPreferences.Editor editor = prefs(context).edit()
                .putString(KEY_JSON, timetable.toString())
                .putString(KEY_NAME, clean(collegeName, 120))
                .putString(KEY_DIVISION, normalizedDivision)
                .putString(KEY_BATCH, clean(batch, 40))
                .putString("college_id", CollegeCatalog.CUSTOM)
                .remove("practical_group")
                .putBoolean("custom_timetable_changed", true);
        if (!normalizedDivision.isEmpty()) {
            editor.putString("division", normalizedDivision);
        }
        editor.apply();
    }

    public static void clear(Context context) {
        prefs(context).edit()
                .remove(KEY_JSON)
                .remove(KEY_NAME)
                .remove(KEY_DIVISION)
                .remove(KEY_BATCH)
                .putBoolean("custom_timetable_changed", true)
                .apply();
    }

    public static List<TimetableData.ClassItem> forDate(Context context, LocalDate date) {
        if (date == null) return Collections.emptyList();
        return forDay(context, dayName(date));
    }

    public static List<TimetableData.ClassItem> forDay(Context context, String day) {
        if (day == null || day.trim().isEmpty()) return Collections.emptyList();
        String raw = prefs(context).getString(KEY_JSON, "");
        if (raw == null || raw.trim().isEmpty()) return Collections.emptyList();

        try {
            JSONArray entries = new JSONObject(raw).optJSONArray("entries");
            if (entries == null) return Collections.emptyList();
            List<TimetableData.ClassItem> result = new ArrayList<>();
            String targetDay = day.trim().toLowerCase(Locale.ENGLISH);

            for (int i = 0; i < entries.length(); i++) {
                JSONObject item = entries.optJSONObject(i);
                if (item == null) continue;
                String itemDay = item.optString("day", "").trim().toLowerCase(Locale.ENGLISH);
                if (!targetDay.equals(itemDay)) continue;

                String start = item.optString("start", "");
                String end = item.optString("end", "");
                String subject = item.optString("subject", "").trim();
                if (subject.isEmpty()) continue;
                String kindValue = item.optString("kind", "CLASS").toUpperCase(Locale.ENGLISH);
                TimetableData.Kind kind;
                try {
                    kind = TimetableData.Kind.valueOf(kindValue);
                } catch (IllegalArgumentException ignored) {
                    kind = TimetableData.Kind.CLASS;
                }

                String code = item.optString("code", "");
                String teacher = item.optString("teacher", "");
                String room = item.optString("room", "");
                String batch = item.optString("batch", "");
                String audience = item.optString("audience", "COMMON");
                String id = "custom-" + targetDay + "-" + start.replace(':', '-') + "-"
                        + Integer.toHexString(subject.toLowerCase(Locale.ENGLISH).hashCode());
                result.add(new TimetableData.ClassItem(
                        id, start, end, subject, code, teacher, room, batch, audience, kind));
            }
            Collections.sort(result, (a, b) -> a.start.compareTo(b.start));
            return result;
        } catch (JSONException ignored) {
            return Collections.emptyList();
        }
    }

    public static String division(Context context) {
        return prefs(context).getString(KEY_DIVISION, "");
    }

    public static String batch(Context context) {
        return prefs(context).getString(KEY_BATCH, "");
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static String dayName(LocalDate date) {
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

    private static String clean(String value, int max) {
        if (value == null) return "";
        String result = value.trim();
        return result.length() <= max ? result : result.substring(0, max);
    }
}
