package com.nealaringale.nextbell;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import com.google.common.util.concurrent.*;
import com.google.firebase.FirebaseApp;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.Schema;
import org.json.JSONObject;
import java.io.*;
import java.util.concurrent.Executors;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TimetableAiExtractor {
  private static final Handler MAIN = new Handler(Looper.getMainLooper());
  private static final java.util.concurrent.ExecutorService IO = Executors.newSingleThreadExecutor();
  public interface Callback { void onSuccess(JSONObject result); void onError(String message); }
  private TimetableAiExtractor() {}
  public static void extract(Context context, Uri uri, String mime, Callback callback) {
    if (FirebaseApp.getApps(context).isEmpty()) { callback.onError("Firebase is not configured for AI timetable import."); return; }
    IO.execute(() -> {
      try {
        byte[] bytes;
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
          if (in == null) throw new IOException("Cannot read file");
          byte[] buf = new byte[8192]; int n, total = 0;
          while ((n = in.read(buf)) != -1) { total += n; if (total > 18000000) throw new IOException("File is larger than 18 MB"); out.write(buf,0,n); }
          bytes = out.toByteArray();
        }
        GenerationConfig.Builder cfg = new GenerationConfig.Builder();
        cfg.responseMimeType = "application/json";
        cfg.responseSchema = timetableSchema();
        GenerativeModel base = FirebaseAI.getInstance(GenerativeBackend.googleAI()).generativeModel("gemini-3.8-flash", cfg.build());
        GenerativeModelFutures model = GenerativeModelFutures.from(base);
        String prompt = "You are NextBell's timetable reconstruction engine. Read the ATTACHED ORIGINAL TIMETABLE as a visual document, not as a flat OCR dump. Reconstruct the table grid and return every scheduled class, lab, tutorial, library hour, lunch, sports/office hour and other activity as JSON matching the supplied schema.\n\n"
            + "GRID: identify weekday column headers, the time column, each row boundary, merged cells and the text inside each cell. A vertically merged cell spanning two or more time rows is ONE event from the first row's start to the final row's end. Process every day and every page. Empty cells are not events. Do not discard content because a separate legend or course table appears elsewhere on the page.\n\n"
            + "LEGEND: cross-reference the course-code / subject-name / abbreviation / faculty table. Expand abbreviations into full subject names wherever the legend provides a mapping. Put the exact code in courseCode, faculty in teacher only when printed, and room numbers in room. Never mistake room numbers, course codes, group labels or teacher names for subjects. The legend explains subjects; it is not a timetable.\n\n"
            + "GROUPS AND LABS: identify section, division, subgroup and lab batch labels. Common classes have an empty group. Assign a subgroup only when the cell clearly applies to that subgroup. If a combined practical cell clearly maps different courses, groups and rooms, split it into simultaneous group-specific events only when the mapping is unambiguous. Otherwise preserve the combined activity as one practical and explain uncertainty in notes. Never invent a group-to-room or course-to-group mapping. Add detected group labels to groups.\n\n"
            + "PARALLEL LAB ROTATIONS: inside one occupied cell, if course abbreviations, batch labels and room numbers are printed as slash-separated lists with the same number of items (for example BEE/FWT/PP, F2/F3/F1, 749/740/741), align these lists by position and create one event per aligned course, batch and room. Preserve the full cell time span for each simultaneous batch event. This positional mapping is valid only when the lists are visibly aligned and have equal item counts. If they do not align exactly, do not split and explain the ambiguity in notes.\n\n"
            + "ROLL / PRN MAPPING: inspect the entire bottom legend and side notes for explicit roll-number or PRN ranges assigned to groups. For every printed range, create a groupRules item with label (for example F1), identifierType (ROLL or PRN), rangeStart and rangeEnd as digit strings, and section when printed. Copy the exact endpoints. Do not infer missing endpoints or invent a batch allocation. The student will enter their roll number or PRN once; NextBell will use these ranges to select the correct group automatically.\n\n"
            + "TIME: use exact 24-hour HH:mm. Respect each printed slot boundary. An afternoon 1:30 slot is 13:30, never 01:30. If one event spans adjacent rows, combine its duration. Do not create events from blank cells.\n\n"
            + "RECURRENCE: use WEEKLY by default. If the heading says Saturday 2nd and 4th, use SECOND_AND_FOURTH_SATURDAY for those Saturday entries. If it says first and third, use FIRST_AND_THIRD_SATURDAY. Never turn a restricted Saturday timetable into a weekly Saturday schedule.\n\n"
            + "COMPLETENESS AUDIT: before returning the JSON, perform a second internal scan of the original image. Visit every weekday column and every printed time row from top to bottom. Compare every non-empty timetable cell against the entries array. Add any occupied cell that is missing, combine vertically merged cells into one event, and remove duplicates. Check that the course legend was applied to abbreviated cells and that each group-specific practical rotation is represented. Do not count the subject legend as scheduled classes. If a cell cannot be read, leave it out and explain it in notes rather than guessing.\\n\\n"
            + "QUALITY: deduplicate repeated OCR fragments, preserve every distinct occupied day/time cell, use empty strings for unknown values, and do not create sessions from the legend alone. Return JSON only; no markdown or prose.";
        Content content = new Content.Builder().addInlineData(bytes,mime).addText(prompt).build();
        ListenableFuture<GenerateContentResponse> future = model.generateContent(content);
        Futures.addCallback(future, new FutureCallback<GenerateContentResponse>() {
          @Override public void onSuccess(GenerateContentResponse response) {
            try {
              JSONObject result = new JSONObject(response.getText());
              if (result.optJSONArray("entries") == null || result.optJSONArray("entries").length() == 0) throw new IllegalArgumentException("No classes recognised");
              MAIN.post(() -> callback.onSuccess(result));
            } catch (Exception e) { MAIN.post(() -> callback.onError("The AI could not construct a timetable. Try a clearer photo or PDF.")); }
          }
          @Override public void onFailure(Throwable e) {
            MAIN.post(() -> callback.onError("AI timetable import failed. Check Firebase AI Logic, App Check and your internet connection."));
          }
        }, MoreExecutors.directExecutor());
      } catch (Exception e) {
        MAIN.post(() -> callback.onError(e.getMessage() == null ? "Could not read timetable." : e.getMessage()));
      }
    });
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

    Map<String, Schema> root = new LinkedHashMap<>();
    root.put("institution", Schema.str());
    root.put("programme", Schema.str());
    root.put("term", Schema.str());
    root.put("timezone", Schema.str());
    root.put("groups", Schema.array(Schema.str()));

    Map<String, Schema> groupRule = new LinkedHashMap<>();
    groupRule.put("label", Schema.str());
    groupRule.put("identifierType", Schema.str());
    groupRule.put("rangeStart", Schema.str());
    groupRule.put("rangeEnd", Schema.str());
    groupRule.put("section", Schema.str());
    root.put("groupRules", Schema.array(Schema.obj(groupRule, List.of())));

    root.put("entries", Schema.array(Schema.obj(event, List.of())));
    return Schema.obj(root, List.of());
  }

}
