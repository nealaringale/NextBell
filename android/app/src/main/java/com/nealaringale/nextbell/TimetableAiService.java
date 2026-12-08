package com.nealaringale.nextbell;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.Schema;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * Multimodal timetable extraction. The source document is sent to Gemini through
 * Firebase AI Logic; only the approved structured schedule is persisted by NextBell.
 */
public final class TimetableAiService {
    public static final String MODEL_NAME = "gemini-4-carbon";
    public static final int MAX_DOCUMENT_BYTES = 12 * 1024 * 1024;
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    public interface Callback {
        void onSuccess(JSONObject timetable);
        void onError(String message);
    }

    private TimetableAiService() {}

    public static void extract(
            Context context,
            byte[] document,
            String mimeType,
            String division,
            String studentBatch,
            Callback callback
    ) {
        if (document == null || document.length == 0) {
            callback.onError("The selected file is empty.");
            return;
        }
        if (document.length > MAX_DOCUMENT_BYTES) {
            callback.onError("Please use a file smaller than 15 MB.");
            return;
        }
        if (!"application/pdf".equals(mimeType)
                && !"image/jpeg".equals(mimeType)
                && !"image/png".equals(mimeType)
                && !"image/webp".equals(mimeType)) {
            callback.onError("Choose a PDF, JPG, PNG or WEBP timetable.");
            return;
        }
        if (mimeType.startsWith("image/") && document.length > MAX_IMAGE_BYTES) {
            callback.onError("Images must be 5 MB or smaller. Crop the timetable or export a "
                    + "smaller image, then try again.");
            return;
        }

        try {
            Schema entrySchema = buildEntrySchema();
            Map<String, Schema> rootProperties = new HashMap<>();
            rootProperties.put("collegeName", Schema.str());
            rootProperties.put("academicYear", Schema.str());
            rootProperties.put("semester", Schema.str());
            rootProperties.put("division", Schema.str());
            rootProperties.put("entries", Schema.array(entrySchema));
            rootProperties.put("notes", Schema.array(Schema.str()));

            Schema responseSchema = Schema.obj(rootProperties, Collections.emptyList());
            GenerationConfig.Builder configBuilder = new GenerationConfig.Builder();
            configBuilder.responseMimeType = "application/json";
            configBuilder.responseSchema = responseSchema;

            GenerativeModel model = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                    .generativeModel(MODEL_NAME, configBuilder.build());
            GenerativeModelFutures futuresModel = GenerativeModelFutures.from(model);

            String prompt = buildPrompt(division, studentBatch);
            Content content = new Content.Builder()
                    .addInlineData(document, mimeType)
                    .addText(prompt)
                    .build();

            Executor mainExecutor = command -> new Handler(Looper.getMainLooper()).post(command);
            Futures.addCallback(
                    futuresModel.generateContent(content),
                    new FutureCallback<GenerateContentResponse>() {
                        @Override
                        public void onSuccess(GenerateContentResponse result) {
                            String text = result == null ? null : result.getText();
                            try {
                                JSONObject parsed = parseResponse(text);
                                JSONObject normalized = validateAndNormalize(parsed);
                                callback.onSuccess(normalized);
                            } catch (Exception e) {
                                callback.onError("The timetable could not be read reliably. "
                                        + "Try a clearer image or PDF. Details: " + safeMessage(e));
                            }
                        }

                        @Override
                        public void onFailure(Throwable error) {
                            callback.onError(friendlyError(error));
                        }
                    },
                    mainExecutor
            );
        } catch (Exception e) {
            callback.onError(friendlyError(e));
        }
    }

    private static Schema buildEntrySchema() {
        Map<String, Schema> properties = new HashMap<>();
        properties.put("day", Schema.enumeration(Arrays.asList(
                "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")));
        properties.put("start", Schema.str());
        properties.put("end", Schema.str());
        properties.put("subject", Schema.str());
        properties.put("code", Schema.str());
        properties.put("teacher", Schema.str());
        properties.put("room", Schema.str());
        properties.put("batch", Schema.str());
        properties.put("audience", Schema.str());
        properties.put("kind", Schema.enumeration(Arrays.asList(
                "CLASS", "PRACTICAL", "TUTORIAL", "LIBRARY", "SPECIAL",
                "SELF_LEARNING", "SHORT_BREAK", "LUNCH")));
        properties.put("confidence", Schema.numInt());
        return Schema.obj(properties, Collections.emptyList());
    }

    private static String buildPrompt(String division, String batch) {
        String safeDivision = division == null ? "" : division.trim();
        String safeBatch = batch == null ? "" : batch.trim();
        return "You are an expert academic timetable digitizer. Read the attached college "
                + "timetable document visually and convert it into a faithful weekly schedule. "
                + "Do not summarize it. Do not invent missing information.\n"
                + "STUDENT CONTEXT: division/section = "
                + (safeDivision.isEmpty() ? "not specified" : safeDivision)
                + "; student's practical/lab batch = "
                + (safeBatch.isEmpty() ? "not specified" : safeBatch) + ".\n"
                + "PERSONALIZATION: extract classes shared by the whole division and, when the "
                + "student batch is supplied, only the classes for that exact batch. Do not "
                + "include parallel classes belonging exclusively to other batches. If the "
                + "division or batch cannot be identified confidently, retain the relevant "
                + "entries and explain the ambiguity in notes instead of guessing.\n"
                + "For every timetable entry return: day (full English weekday), start and end "
                + "in 24-hour HH:mm, subject, short subject code, teacher/faculty, room/venue, "
                + "batch label, audience (COMMON for a division-wide entry; otherwise the exact "
                + "group label), kind, and confidence from 0 to 100. Use empty strings for fields "
                + "that are genuinely absent.\n"
                + "Kinds: CLASS, PRACTICAL, TUTORIAL, LIBRARY, SPECIAL, SELF_LEARNING, "
                + "SHORT_BREAK, LUNCH. A multi-period lab must remain one continuous entry when "
                + "the source shows one continuous block. Preserve separate periods when the "
                + "source shows separate periods. Include Saturday/Sunday only if they appear. "
                + "Read merged cells and multi-page tables carefully. Do not turn a break into "
                + "a class.\n"
                + "Return all source-derived entries in chronological order within each day. "
                + "Return notes for unreadable text, ambiguous merged cells, missing timing, "
                + "unresolved batch mapping, or any interpretation that needs student review. "
                + "Use only information visible in the uploaded document.";
    }

    private static JSONObject parseResponse(String raw) throws JSONException {
        if (raw == null || raw.trim().isEmpty()) {
            throw new JSONException("The AI returned an empty response.");
        }
        String value = raw.trim();
        if (value.startsWith("```")) {
            int firstNewline = value.indexOf('\n');
            int lastFence = value.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                value = value.substring(firstNewline + 1, lastFence).trim();
            }
        }
        int firstObject = value.indexOf('{');
        int lastObject = value.lastIndexOf('}');
        if (firstObject < 0 || lastObject <= firstObject) {
            throw new JSONException("No structured timetable was returned.");
        }
        return new JSONObject(value.substring(firstObject, lastObject + 1));
    }

    static JSONObject validateAndNormalize(JSONObject source) throws JSONException {
        JSONArray input = source.optJSONArray("entries");
        if (input == null || input.length() == 0) {
            throw new JSONException("No classes were found in this document.");
        }
        if (input.length() > 300) {
            throw new JSONException("The document contains too many entries to import at once.");
        }

        JSONArray normalized = new JSONArray();
        JSONArray notes = source.optJSONArray("notes");
        if (notes == null) notes = new JSONArray();

        int skipped = 0;
        for (int i = 0; i < input.length(); i++) {
            JSONObject item = input.optJSONObject(i);
            if (item == null) {
                skipped++;
                continue;
            }
            String day = normalizeDay(item.optString("day", ""));
            String start = item.optString("start", "").trim();
            String end = item.optString("end", "").trim();
            String subject = clean(item.optString("subject", ""), 120);
            try {
                LocalTime parsedStart = LocalTime.parse(start, DateTimeFormatter.ofPattern("HH:mm"));
                LocalTime parsedEnd = LocalTime.parse(end, DateTimeFormatter.ofPattern("HH:mm"));
                if (parsedEnd.isBefore(parsedStart) || parsedEnd.equals(parsedStart)) {
                    throw new IllegalArgumentException("End time must be after start time.");
                }
            } catch (Exception invalidTime) {
                skipped++;
                continue;
            }
            if (day.isEmpty() || subject.isEmpty()) {
                skipped++;
                continue;
            }

            JSONObject cleanItem = new JSONObject();
            cleanItem.put("day", day);
            cleanItem.put("start", start);
            cleanItem.put("end", end);
            cleanItem.put("subject", subject);
            cleanItem.put("code", clean(item.optString("code", ""), 30));
            cleanItem.put("teacher", clean(item.optString("teacher", ""), 100));
            cleanItem.put("room", clean(item.optString("room", ""), 80));
            cleanItem.put("batch", clean(item.optString("batch", ""), 40));
            cleanItem.put("audience", clean(item.optString("audience", "COMMON"), 40));
            cleanItem.put("kind", normalizeKind(item.optString("kind", "CLASS")));
            int confidence = item.optInt("confidence", 70);
            cleanItem.put("confidence", Math.max(0, Math.min(100, confidence)));
            if ("MANUAL".equalsIgnoreCase(item.optString("source", ""))) {
                cleanItem.put("source", "MANUAL");
            }
            normalized.put(cleanItem);
        }

        if (normalized.length() == 0) {
            throw new JSONException("No valid class entries were found. Check the image quality.");
        }
        if (skipped > 0) {
            notes.put(skipped + " entry/entries were skipped because the day, subject or time "
                    + "was missing or invalid. Compare the preview with the original timetable.");
        }

        JSONObject result = new JSONObject();
        result.put("collegeName", clean(source.optString("collegeName", ""), 120));
        result.put("academicYear", clean(source.optString("academicYear", ""), 40));
        result.put("semester", clean(source.optString("semester", ""), 40));
        result.put("division", clean(source.optString("division", ""), 40));
        result.put("entries", normalized);
        result.put("notes", notes);
        return result;
    }

    private static String normalizeDay(String value) {
        String day = value == null ? "" : value.trim().toLowerCase(Locale.ENGLISH);
        String[] days = {"monday", "tuesday", "wednesday", "thursday",
                "friday", "saturday", "sunday"};
        for (String candidate : days) {
            if (candidate.equals(day) || candidate.startsWith(day) && day.length() >= 3) {
                return Character.toUpperCase(candidate.charAt(0)) + candidate.substring(1);
            }
        }
        return "";
    }

    private static String normalizeKind(String value) {
        String kind = value == null ? "" : value.trim().toUpperCase(Locale.ENGLISH);
        if ("LAB".equals(kind) || "LABORATORY".equals(kind)) return "PRACTICAL";
        if ("LECTURE".equals(kind)) return "CLASS";
        try {
            TimetableData.Kind.valueOf(kind);
            return kind;
        } catch (Exception ignored) {
            return "CLASS";
        }
    }

    private static String clean(String value, int max) {
        if (value == null) return "";
        String result = value.replace('\n', ' ').replace('\r', ' ').trim();
        return result.length() <= max ? result : result.substring(0, max);
    }

    private static String friendlyError(Throwable error) {
        String message = safeMessage(error);
        String lower = message.toLowerCase(Locale.ENGLISH);
        if (lower.contains("app check") || lower.contains("403")) {
            return "AI access is blocked by Firebase App Check. Register this app's debug token "
                    + "in Firebase Console → App Check, or check Play Integrity for release builds.";
        }
        if (lower.contains("firebase") && (lower.contains("default") || lower.contains("initialize"))) {
            return "Connect the Android app to its Firebase project by adding "
                    + "android/app/google-services.json, then enable Firebase AI Logic.";
        }
        if (lower.contains("quota") || lower.contains("resource_exhausted")) {
            return "The AI service quota has been reached. Check Gemini API billing and quotas.";
        }
        if (lower.contains("network") || lower.contains("unable to resolve") || lower.contains("timeout")) {
            return "Couldn't reach Gemini. Check your internet connection and try again.";
        }
        return "Timetable analysis failed: " + message;
    }

    private static String safeMessage(Throwable error) {
        if (error == null) return "Unknown error";
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.trim().isEmpty()
                ? current.getClass().getSimpleName() : message;
    }
}
