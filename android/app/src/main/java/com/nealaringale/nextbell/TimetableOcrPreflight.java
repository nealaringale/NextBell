package com.nealaringale.nextbell;

import android.content.Context;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * A privacy-preserving OCR preflight for scanned timetable pages.
 *
 * OCR text is only a secondary hint for Gemini. The original PDF/image remains
 * the source of truth for visual table geometry, merged cells and alignment.
 */
public final class TimetableOcrPreflight {
    private static final int MAX_PAGES = 8;
    private static final int MAX_HINT_CHARS = 18000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    public interface Callback {
        void onComplete(String positionedTextHints, int pagesRead);
    }

    private TimetableOcrPreflight() {}

    public static void extract(Context context, List<Uri> pageUris, Callback callback) {
        if (callback == null) return;
        if (context == null || pageUris == null || pageUris.isEmpty()) {
            MAIN.post(() -> callback.onComplete("", 0));
            return;
        }

        Context appContext = context.getApplicationContext();
        List<Uri> pages = new ArrayList<>();
        for (Uri uri : pageUris) {
            if (uri != null && pages.size() < MAX_PAGES) pages.add(uri);
        }
        if (pages.isEmpty()) {
            MAIN.post(() -> callback.onComplete("", 0));
            return;
        }

        IO.execute(() -> {
            StringBuilder hints = new StringBuilder();
            int pagesRead = 0;
            TextRecognizer recognizer = null;
            try {
                recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {
                    Uri uri = pages.get(pageIndex);
                    try {
                        InputImage image = InputImage.fromFilePath(appContext, uri);
                        Text text = Tasks.await(
                                recognizer.process(image), 35, TimeUnit.SECONDS);
                        if (text.getTextBlocks().isEmpty()) continue;

                        pagesRead++;
                        hints.append("PAGE ").append(pageIndex + 1).append('\n');
                        for (Text.TextBlock block : text.getTextBlocks()) {
                            for (Text.Line line : block.getLines()) {
                                String value = line.getText() == null
                                        ? "" : line.getText().trim();
                                if (value.isEmpty()) continue;
                                Rect box = line.getBoundingBox();
                                if (box == null) {
                                    hints.append(value).append('\n');
                                } else {
                                    // Pixel positions preserve rough row/column relationships.
                                    hints.append("[x=").append(box.left)
                                            .append(", y=").append(box.top)
                                            .append(", w=").append(box.width())
                                            .append(", h=").append(box.height())
                                            .append("] ").append(value).append('\n');
                                }
                                if (hints.length() >= MAX_HINT_CHARS) break;
                            }
                            if (hints.length() >= MAX_HINT_CHARS) break;
                        }
                        hints.append('\n');
                    } catch (Exception pageError) {
                        // A damaged or unsupported page must not block Gemini from reading
                        // the complete original PDF. Keep processing the remaining pages.
                    }
                    if (hints.length() >= MAX_HINT_CHARS) break;
                }
            } catch (Exception ignored) {
                // OCR models may still be downloading. Visual Gemini extraction remains usable.
            } finally {
                if (recognizer != null) {
                    try { recognizer.close(); } catch (Exception ignored) {}
                }
            }

            String result = hints.length() > MAX_HINT_CHARS
                    ? hints.substring(0, MAX_HINT_CHARS) : hints.toString();
            int count = pagesRead;
            MAIN.post(() -> callback.onComplete(result, count));
        });
    }
}
