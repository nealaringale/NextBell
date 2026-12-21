package com.nealaringale.nextbell;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import com.google.firebase.FirebaseApp;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.Schema;
import com.nealaringale.nextbell.ai.NextBellAiConfig;
import com.nealaringale.nextbell.ai.NextBellAiEngine;
import com.nealaringale.nextbell.ai.NextBellAiErrorMapper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Multimodal timetable extraction through Firebase AI Logic; no Gemini key is embedded. */
public final class TimetableAiExtractor {
    private static final String TAG = "TimetableAiExtractor";
    private static final int MAX_FILE_BYTES = 18 * 1024 * 1024;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService IO = Executors.newCachedThreadPool();

    public interface Callback {
        void onSuccess(JSONObject result);
        void onError(String message);
    }

    private TimetableAiExtractor() {}

    public static void extract(Context context, Uri uri, String mimeType, Callback callback) {
        extract(context, uri, mimeType, "", callback);
    }

    /** OCR hints are secondary; Gemini must always inspect the original visual document. */
    public static void extract(Context context, Uri uri, String mimeType,
                               String positionedOcrHints, Callback callback) {
        if (context == null || uri == null || callback == null) {
            if (callback != null) callback.onError("A valid timetable file is required.");
            return;
        }
        if (FirebaseApp.getApps(context).isEmpty()) {
            callback.onError("Firebase is not configured. Add the NextBell Firebase Android configuration first.");
            return;
        }
        if (!NextBellAiEngine.hasNetwork(context)) {
            callback.onError("You appear to be offline. Reconnect to scan a timetable with Gemini.");
            return;
        }

        final String mime = mimeType == null ? "" : mimeType.trim().toLowerCase(java.util.Locale.ENGLISH);
        if (!"application/pdf".equals(mime) && !mime.startsWith("image/")) {
            callback.onError("Choose a PDF, JPG, PNG or WEBP timetable.");
            return;
        }

        IO.execute(() -> {
            try {
                byte[] bytes = readFile(context, uri);
                GenerationConfig.Builder config = new GenerationConfig.Builder();
                config.responseMimeType = "application/json";
                config.responseSchema = timetableSchema();

                GenerativeModel model = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                        .generativeModel(
                                NextBellAiConfig.MODEL_ID,
                                config.build(),
                                NextBellAiConfig.defaultSafetySettings(),
                                null,
                                null,
                                null,
                                NextBellAiConfig.scanRequestOptions()
                        );
                Content.Builder contentBuilder = new Content.Builder()
                        .addInlineData(bytes, mime)
                        .addText(buildPrompt());
                if (positionedOcrHints != null && !positionedOcrHints.trim().isEmpty()) {
                    contentBuilder.addText(buildOcrHintsPrompt(positionedOcrHints));
                }
                Content content = contentBuilder.build();

                GenerativeModelFutures futureModel = GenerativeModelFutures.from(model);
                ListenableFuture<GenerateContentResponse> future = futureModel.generateContent(content);
                Futures.addCallback(future, new FutureCallback<GenerateContentResponse>() {
                    @Override public void onSuccess(GenerateContentResponse response) {
                        try {
                            String raw = response.getText();
                            if (raw == null || raw.trim().isEmpty()) {
                                throw new IllegalArgumentException("Empty Gemini response");
                            }
                            // The structured response mode should return JSON; remove optional fences defensively.
                            String jsonText = raw.trim().replaceAll("(?s)^\\x60{3}(?:json)?\\s*|\\s*\\x60{3}$", "");
                            JSONObject json = new JSONObject(jsonText);
                            if (json.optJSONArray("entries") == null
                                    || json.optJSONArray("entries").length() == 0) {
                                throw new IllegalArgumentException("No timetable entries returned");
                            }
                            MAIN.post(() -> callback.onSuccess(json));
                        } catch (Exception error) {
                            Log.e(TAG, "Gemini returned an invalid timetable payload.", error);
                            MAIN.post(() -> callback.onError(
                                    "Gemini could not build a readable timetable. Try a clearer scan or the original PDF."));
                        }
                    }

                    @Override public void onFailure(Throwable error) {
                        Log.e(TAG, "Gemini timetable extraction failed.", error);
                        NextBellAiErrorMapper.MappedError mapped =
                                NextBellAiErrorMapper.map(error, NextBellAiEngine.hasNetwork(context));
                        MAIN.post(() -> callback.onError(mapped.userMessage));
                    }
                }, MoreExecutors.directExecutor());
            } catch (Exception error) {
                Log.e(TAG, "Could not prepare the timetable file.", error);
                String message = error.getMessage();
                MAIN.post(() -> callback.onError(message == null || message.trim().isEmpty()
                        ? "Could not read the selected timetable file." : message));
            }
        });
    }

    private static byte[] readFile(Context context, Uri uri) throws IOException {
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IOException("Android could not open that file.");
            byte[] buffer = new byte[8192];
            int count;
            int total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_FILE_BYTES) {
                    throw new IOException("The selected file is larger than 18 MB. Choose a smaller PDF or photo.");
                }
                output.write(buffer, 0, count);
            }
            if (total == 0) throw new IOException("The selected file is empty.");
            return output.toByteArray();
        }
    }

    private static String buildPrompt() {
        return "You are NextBell's timetable reconstruction engine. Read the attached original "
                + "timetable as a visual document, not as a flat OCR dump. Return JSON matching "
                + "the supplied schema. Do not return markdown.\n\n"
                + "GRID: identify every weekday column, time row, cell boundary and merged cell. "
                + "A vertically merged cell spanning adjacent time rows is one event from the "
                + "first row's start to the last row's end. Process every page. Empty cells are not events.\n\n"
                + "LEGEND: cross-reference subject codes, abbreviations, subject names and faculty "
                + "legends. Expand a code only when the legend explicitly maps it. Keep course "
                + "codes, faculty names, room numbers and group labels in their correct fields. "
                + "Never treat a legend as a scheduled class.\n\n"
                + "GROUPS AND LABS: detect sections, divisions, batches and practical groups. "
                + "Split parallel activities only when printed course, group and room lists are "
                + "visibly aligned and have equal item counts. Otherwise keep the combined activity "
                + "intact and explain uncertainty in notes. Never invent a group or room mapping.\n\n"
                + "ROLL / PRN: inspect side notes and bottom legends for explicit inclusive roll "
                + "number or PRN ranges. Copy exact numeric endpoints into groupRules. Do not guess.\n\n"
                + "TIME: use 24-hour HH:mm. An afternoon 1:30 PM is 13:30. Combine vertically "
                + "merged cells. Do not create events from blank cells.\n\n"
                + "RECURRENCE: use WEEKLY unless the document explicitly limits Saturday sessions. "
                + "Supported values: WEEKLY, FIRST_AND_THIRD_SATURDAY, SECOND_AND_FOURTH_SATURDAY.\n\n"
                + "COMPLETENESS: perform a second scan of every day and occupied time row. "
                + "Deduplicate OCR fragments, add missing occupied cells and leave unreadable fields "
                + "blank. Never fabricate a subject, teacher, room or batch.\n\n"
                + "Return institution, programme, term, timezone, groups, groupRules and entries. "
                + "Each entry needs day, start, end, subject, courseCode, teacher, room, group, "
                + "kind, recurrence, confidence and notes. Confidence must be HIGH, MEDIUM or LOW. "
                + "Choose LOW when a cell boundary, time, code or group mapping is uncertain. "
                + "Use empty strings for unknown optional text.";
    }

    private static String buildOcrHintsPrompt(String hints) {
        return "SECONDARY ON-DEVICE OCR HINTS (not the source of truth):\n"
                + hints
                + "\nUse the coordinates to help associate OCR lines with table rows and columns. "
                + "Cross-check every line against the original page image/PDF. OCR may confuse "
                + "O/0, I/1, 5/S, course codes, times and faculty names. Do not create a class "
                + "from an OCR hint unless the original visual document supports it. When OCR "
                + "and the visual source disagree, prefer the visible source and lower confidence "
                + "with a short explanation in notes.\n";
    }

    private static Schema timetableSchema() {
        Map<String, Schema> event = new LinkedHashMap<>();
        event.put("day", Schema.str());
        event.put("start", Schema.str());
        event.put("end", Schema.str());
        event.put("subject", Schema.str());
        event.put("courseCode", Schema.str());
        event.put("teacher", Schema.str());
        event.put("room", Schema.str());
        event.put("group", Schema.str());
        event.put("kind", Schema.str());
        event.put("recurrence", Schema.str());
        event.put("notes", Schema.str());
        event.put("confidence", Schema.str());

        Map<String, Schema> rule = new LinkedHashMap<>();
        rule.put("label", Schema.str());
        rule.put("identifierType", Schema.str());
        rule.put("rangeStart", Schema.str());
        rule.put("rangeEnd", Schema.str());
        rule.put("section", Schema.str());

        Map<String, Schema> root = new LinkedHashMap<>();
        root.put("institution", Schema.str());
        root.put("programme", Schema.str());
        root.put("term", Schema.str());
        root.put("timezone", Schema.str());
        root.put("rotationAnchorMonday", Schema.str());
        root.put("groups", Schema.array(Schema.str()));
        root.put("groupRules", Schema.array(Schema.obj(rule, List.of())));
        root.put("entries", Schema.array(Schema.obj(event, List.of())));
        return Schema.obj(root, List.of());
    }
}
