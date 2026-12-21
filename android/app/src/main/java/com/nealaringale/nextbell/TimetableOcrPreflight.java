package com.nealaringale.nextbell;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.pdf.PdfRenderer;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * A privacy-preserving, memory-safe OCR preflight for scanned timetable pages and PDFs.
 *
 * OCR text is only a secondary hint for Gemini. The original PDF/image remains
 * the source of truth for visual table geometry, merged cells and alignment.
 * OCR failures never block Gemini from inspecting the original visual document.
 */
public final class TimetableOcrPreflight {
    private static final String TAG = "TimetableOcrPreflight";
    public static final int MAX_PAGES = 8;
    private static final int MAX_HINT_CHARS = 18000;
    private static final int MAX_OCR_IMAGE_DIM_PX = 2048;
    private static final int MAX_PDF_RENDER_WIDTH_PX = 1600;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    public interface Callback {
        void onComplete(String positionedTextHints, int pagesRead);
    }

    public static final class OcrResult {
        public final String positionedTextHints;
        public final int pagesRead;
        public final int pagesAttempted;
        public final boolean ocrFailed;

        public OcrResult(String positionedTextHints, int pagesRead, int pagesAttempted, boolean ocrFailed) {
            this.positionedTextHints = positionedTextHints == null ? "" : positionedTextHints;
            this.pagesRead = pagesRead;
            this.pagesAttempted = pagesAttempted;
            this.ocrFailed = ocrFailed;
        }
    }

    public interface StatusCallback {
        void onComplete(OcrResult result);
    }

    private TimetableOcrPreflight() {}

    public static void extract(Context context, List<Uri> pageUris, Callback callback) {
        if (callback == null) return;
        extractWithStatus(context, pageUris, null, result ->
                callback.onComplete(result.positionedTextHints, result.pagesRead));
    }

    public static void extractWithStatus(Context context, List<Uri> pageUris,
                                         Uri pdfUri, StatusCallback callback) {
        if (callback == null) return;
        if (context == null) {
            MAIN.post(() -> callback.onComplete(new OcrResult("", 0, 0, false)));
            return;
        }

        Context appContext = context.getApplicationContext();
        List<Uri> pages = new ArrayList<>();
        if (pageUris != null) {
            for (Uri uri : pageUris) {
                if (uri != null && pages.size() < MAX_PAGES) pages.add(uri);
            }
        }
        if (pages.isEmpty() && pdfUri == null) {
            MAIN.post(() -> callback.onComplete(new OcrResult("", 0, 0, false)));
            return;
        }

        IO.execute(() -> {
            StringBuilder hints = new StringBuilder();
            int pagesRead = 0;
            int pagesAttempted = 0;
            boolean ocrFailed = false;
            TextRecognizer recognizer = null;
            try {
                recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                if (!pages.isEmpty()) {
                    for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {
                        pagesAttempted++;
                        Uri uri = pages.get(pageIndex);
                        try {
                            if (processImageUri(appContext, recognizer, uri, pageIndex + 1, hints)) {
                                pagesRead++;
                            }
                        } catch (Throwable pageError) {
                            ocrFailed = true;
                            Log.w(TAG, "Image OCR preflight skipped page " + (pageIndex + 1)
                                    + ": " + pageError.getClass().getSimpleName());
                        }
                        if (hints.length() >= MAX_HINT_CHARS) break;
                    }
                } else {
                    try (ParcelFileDescriptor pfd =
                                 appContext.getContentResolver().openFileDescriptor(pdfUri, "r")) {
                        if (pfd != null) {
                            try (PdfRenderer renderer = new PdfRenderer(pfd)) {
                                int pageCount = Math.min(renderer.getPageCount(), MAX_PAGES);
                                for (int i = 0; i < pageCount; i++) {
                                    pagesAttempted++;
                                    try {
                                        if (processPdfPage(renderer, recognizer, i, hints)) {
                                            pagesRead++;
                                        }
                                    } catch (Throwable pageError) {
                                        ocrFailed = true;
                                        Log.w(TAG, "PDF OCR preflight skipped page " + (i + 1)
                                                + ": " + pageError.getClass().getSimpleName());
                                    }
                                    if (hints.length() >= MAX_HINT_CHARS) break;
                                }
                            }
                        }
                    } catch (Throwable pdfError) {
                        ocrFailed = true;
                        Log.w(TAG, "PDF OCR preflight unavailable: " + pdfError.getClass().getSimpleName());
                    }
                }
            } catch (Throwable initError) {
                ocrFailed = true;
                Log.w(TAG, "ML Kit OCR preflight unavailable: " + initError.getClass().getSimpleName());
            } finally {
                if (recognizer != null) {
                    try { recognizer.close(); } catch (Exception ignored) {}
                }
            }

            String resultText = hints.length() > MAX_HINT_CHARS
                    ? hints.substring(0, MAX_HINT_CHARS) : hints.toString();
            OcrResult result = new OcrResult(resultText, pagesRead, pagesAttempted,
                    ocrFailed && pagesRead == 0);
            MAIN.post(() -> callback.onComplete(result));
        });
    }

    private static boolean processImageUri(Context context, TextRecognizer recognizer,
                                           Uri uri, int pageNumber, StringBuilder hints) throws Exception {
        Bitmap bitmap = null;
        try {
            bitmap = decodeSampledBitmap(context, uri, MAX_OCR_IMAGE_DIM_PX);
            if (bitmap == null) return false;
            int rotation = readExifRotationDegrees(context, uri);
            InputImage image = InputImage.fromBitmap(bitmap, rotation);
            Text text = Tasks.await(recognizer.process(image), 35, TimeUnit.SECONDS);
            return appendPositionedHints(text, pageNumber, hints);
        } finally {
            if (bitmap != null && !bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }
    }

    private static boolean processPdfPage(PdfRenderer renderer, TextRecognizer recognizer,
                                          int pageIndex, StringBuilder hints) throws Exception {
        Bitmap bitmap = null;
        try (PdfRenderer.Page page = renderer.openPage(pageIndex)) {
            int srcW = Math.max(1, page.getWidth());
            int srcH = Math.max(1, page.getHeight());
            float scale = Math.min(2.0f, (float) MAX_PDF_RENDER_WIDTH_PX / Math.max(srcW, srcH));
            if (scale <= 0f) scale = 1.0f;
            int targetW = Math.max(1, Math.round(srcW * scale));
            int targetH = Math.max(1, Math.round(srcH * scale));
            bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.WHITE);
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            InputImage image = InputImage.fromBitmap(bitmap, 0);
            Text text = Tasks.await(recognizer.process(image), 35, TimeUnit.SECONDS);
            return appendPositionedHints(text, pageIndex + 1, hints);
        } finally {
            if (bitmap != null && !bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }
    }

    private static boolean appendPositionedHints(Text text, int pageNumber, StringBuilder hints) {
        if (text == null || text.getTextBlocks().isEmpty()) return false;
        hints.append("PAGE ").append(pageNumber).append('\n');
        for (Text.TextBlock block : text.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                String value = line.getText() == null ? "" : line.getText().trim();
                if (value.isEmpty()) continue;
                Rect box = line.getBoundingBox();
                if (box == null) {
                    hints.append(value).append('\n');
                } else {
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
        return true;
    }

    private static Bitmap decodeSampledBitmap(Context context, Uri uri, int maxDimensionPx) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            if (stream == null) return null;
            BitmapFactory.decodeStream(stream, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        BitmapFactory.Options decode = new BitmapFactory.Options();
        decode.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx);
        decode.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            if (stream == null) return null;
            return BitmapFactory.decodeStream(stream, null, decode);
        }
    }

    public static int calculateInSampleSize(int width, int height, int maxDimensionPx) {
        int inSampleSize = 1;
        if (width > maxDimensionPx || height > maxDimensionPx) {
            int halfW = width / 2;
            int halfH = height / 2;
            while ((halfW / inSampleSize) >= maxDimensionPx
                    || (halfH / inSampleSize) >= maxDimensionPx) {
                inSampleSize *= 2;
            }
        }
        return Math.max(1, inSampleSize);
    }

    private static int readExifRotationDegrees(Context context, Uri uri) {
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            if (stream == null) return 0;
            ExifInterface exif = new ExifInterface(stream);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90: return 90;
                case ExifInterface.ORIENTATION_ROTATE_180: return 180;
                case ExifInterface.ORIENTATION_ROTATE_270: return 270;
                default: return 0;
            }
        } catch (Exception ignored) {
            return 0;
        }
    }
}
