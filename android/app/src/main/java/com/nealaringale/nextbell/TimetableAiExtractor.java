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
        String prompt = "Read this timetable visually as a grid, not as flat OCR. Identify all day columns, time rows, cell contents, merged cells, class names, course-code legend, teachers, room numbers and groups. Expand course abbreviations using the legend. Use exact 24-hour times. Merge vertically merged time slots into one event. Empty cells are not events. If Saturday says 2nd and 4th, set recurrence SECOND_AND_FOURTH_SATURDAY. Return JSON only with institution, programme, term, timezone, groups (array of labels), entries (array of objects with day,start,end,subject,courseCode,teacher,room,group,kind,recurrence,notes). All entry values must be strings; use empty strings for unknown fields. Never invent missing information.";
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
    root.put("entries", Schema.array(Schema.obj(event, List.of())));
    return Schema.obj(root, List.of());
  }

}
