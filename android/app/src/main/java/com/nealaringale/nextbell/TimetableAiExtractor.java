package com.nealaringale.nextbell;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Candidate;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.FinishReason;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.Schema;
import com.nealaringale.nextbell.ai.AiUsageLimiter;
import com.nealaringale.nextbell.ai.NextBellAiConfig;
import com.nealaringale.nextbell.ai.NextBellAiEngine;
import com.nealaringale.nextbell.ai.NextBellAiErrorMapper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Multimodal timetable extraction through Firebase AI Logic; no Gemini key is embedded. */
public final class TimetableAiExtractor {
    private static final String TAG = "TimetableAiExtractor";
    // Source files are bounded separately from the smaller inline request budgets.
    public static final int MAX_FILE_BYTES = 50 * 1024 * 1024;
    public static final int MAX_INLINE_IMAGE_BYTES = 4 * 1024 * 1024;
    public static final int MAX_INLINE_PDF_BYTES = 12 * 1024 * 1024;
    private static final int MAX_INLINE_MEDIA_BYTES = 12 * 1024 * 1024;
    private static final int MAX_PDF_PAGE_IMAGES = 8;
    private static final int MAX_SCAN_OUTPUT_TOKENS = 16384;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService IO = Executors.newCachedThreadPool();

    public interface Callback {
        void onSuccess(JSONObject result);
        void onError(String message);
    }

    public interface ConnectionCallback {
        void onSuccess(String modelId);
        void onError(String message);
    }

    private static final class FileValidationException extends IOException {
        FileValidationException(String message) { super(message); }
    }

    private static final class InlinePart {
        final byte[] bytes;
        final String mimeType;

        InlinePart(byte[] bytes, String mimeType) {
            this.bytes = bytes;
            this.mimeType = mimeType;
        }
    }

    private TimetableAiExtractor() {}

    public static void extract(Context context, Uri uri, String mimeType, Callback callback) {
        extract(context, uri, mimeType, "", callback);
    }

    /** OCR hints are secondary; Gemini must always inspect the original visual document. */
    public static void extract(Context context, Uri uri, String mimeType,
                               String positionedOcrHints, Callback callback) {
        if (callback == null) return;
        if (context == null || uri == null) {
            callback.onError("A valid timetable file is required.");
            return;
        }
        Context appContext = context.getApplicationContext();
        if (!NextBellApplication.ensureFirebaseAndAppCheck(appContext)
                || FirebaseApp.getApps(appContext).isEmpty()) {
            callback.onError("NextBell could not start its AI timetable service. Please update the app and try again.");
            return;
        }
        if (!NextBellAiEngine.hasNetwork(appContext)) {
            callback.onError("You appear to be offline. Reconnect to the internet to scan a timetable.");
            return;
        }

        final String resolvedMime = resolveSupportedMime(appContext, uri, mimeType);
        if (resolvedMime.isEmpty()) {
            callback.onError("Unsupported file format. Choose a PDF, JPG, PNG, or WEBP timetable.");
            return;
        }

        final AiUsageLimiter limiter = AiUsageLimiter.shared(appContext);
        AiUsageLimiter.Decision usageDecision = limiter.tryBeginScan();
        if (!usageDecision.allowed) {
            callback.onError(usageDecision.userMessage);
            return;
        }

        IO.execute(() -> {
            try {
                long declaredSize = queryDeclaredFileSize(appContext, uri);
                if (declaredSize > MAX_FILE_BYTES) {
                    throw new FileValidationException(
                            "The selected file is larger than 50 MB. Choose a smaller PDF or photo.");
                }
                if (declaredSize == 0L) {
                    throw new FileValidationException("The selected timetable file is empty.");
                }

                byte[] bytes = readFile(appContext, uri);
                String sniffedMime = sniffMimeFromBytes(bytes);
                String effectiveMime = resolvedMime;
                if (!sniffedMime.isEmpty()) {
                    effectiveMime = sniffedMime;
                } else if (isClearlyUnsupportedHeader(bytes)) {
                    throw new FileValidationException(
                            "Unsupported file format. Choose a valid PDF, JPG, PNG, or WEBP timetable.");
                }

                List<InlinePart> inlineParts = prepareInlineParts(appContext, bytes, effectiveMime);
                long inlineBytes = 0L;
                for (InlinePart part : inlineParts) inlineBytes += part.bytes.length;
                Log.i(TAG, "Prepared " + inlineParts.size() + " media part(s), "
                        + inlineBytes + " bytes, model=" + NextBellAiConfig.MODEL_ID);

                GenerationConfig.Builder config = new GenerationConfig.Builder();
                config.responseMimeType = "application/json";
                config.responseSchema = timetableSchema();
                config.temperature = 0.1f;
                config.maxOutputTokens = MAX_SCAN_OUTPUT_TOKENS;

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
                Content.Builder contentBuilder = new Content.Builder();
                // Keep every source page as a distinct visual part. Large images are
                // JPEG-compressed; large PDFs are rasterized page-by-page to stay within
                // Gemini Developer API inline payload limits.
                for (InlinePart part : inlineParts) {
                    contentBuilder.addInlineData(part.bytes, part.mimeType);
                }
                contentBuilder.addText(buildPrompt());
                if (positionedOcrHints != null && !positionedOcrHints.trim().isEmpty()) {
                    contentBuilder.addText(buildOcrHintsPrompt(positionedOcrHints));
                }
                Content content = contentBuilder.build();
                GenerativeModelFutures futureModel = GenerativeModelFutures.from(model);

                limiter.recordScanDispatched();
                JSONObject parsed = executeWithRetry(appContext, futureModel, content);
                MAIN.post(() -> callback.onSuccess(parsed));
            } catch (FileValidationException validationError) {
                MAIN.post(() -> callback.onError(validationError.getMessage()));
            } catch (IOException ioError) {
                Log.w(TAG, "Could not read selected timetable file: " + ioError.getClass().getSimpleName());
                String message = ioError.getMessage();
                MAIN.post(() -> callback.onError(message == null || message.trim().isEmpty()
                        ? "Could not read the selected timetable file." : message));
            } catch (Throwable error) {
                Throwable unwrapped = unwrap(error);
                Log.e(TAG, "Gemini timetable extraction failed: "
                        + unwrapped.getClass().getSimpleName() + ": "
                        + safeLogMessage(unwrapped.getMessage()), unwrapped);
                NextBellAiErrorMapper.MappedError mapped =
                        NextBellAiErrorMapper.map(unwrapped, NextBellAiEngine.hasNetwork(appContext));
                MAIN.post(() -> callback.onError(mapped.userMessage));
            } finally {
                limiter.finishScan();
            }
        });
    }

    private static JSONObject executeWithRetry(
            Context context,
            GenerativeModelFutures futureModel,
            Content content) throws Throwable {
        int attempt = 0;
        while (true) {
            try {
                GenerateContentResponse response = futureModel.generateContent(content)
                        .get(NextBellAiConfig.SCAN_TIMEOUT_MS + 5_000L, TimeUnit.MILLISECONDS);
                return parseModelResponse(response);
            } catch (Throwable error) {
                Throwable unwrapped = unwrap(error);
                NextBellAiErrorMapper.MappedError mapped =
                        NextBellAiErrorMapper.map(unwrapped, NextBellAiEngine.hasNetwork(context));
                boolean retryable = mapped.retryable
                        && attempt < NextBellAiConfig.MAX_TRANSIENT_RETRIES
                        && NextBellAiEngine.hasNetwork(context);
                if (!retryable) {
                    throw unwrapped;
                }
                attempt++;
                long backoffMs = NextBellAiConfig.INITIAL_RETRY_BACKOFF_MS * (1L << (attempt - 1));
                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw interrupted;
                }
            }
        }
    }

    /**
     * Checks the same Firebase AI Logic + App Check path used by timetable scanning.
     * This intentionally uses no student-supplied API key and does not consume the local scan quota.
     */
    public static void testConnection(Context context, ConnectionCallback callback) {
        if (callback == null) return;
        if (context == null) {
            callback.onError("NextBell could not access the app context. Restart the app and try again.");
            return;
        }
        Context appContext = context.getApplicationContext();
        if (!NextBellApplication.ensureFirebaseAndAppCheck(appContext)
                || FirebaseApp.getApps(appContext).isEmpty()) {
            callback.onError("NextBell could not start the secure AI connection. Please update the app and try again.");
            return;
        }
        if (!NextBellAiEngine.hasNetwork(appContext)) {
            callback.onError("You appear to be offline. Reconnect to the internet and check the Gemini connection again.");
            return;
        }

        IO.execute(() -> {
            try {
                GenerationConfig.Builder config = new GenerationConfig.Builder();
                config.temperature = 0f;
                config.maxOutputTokens = 32;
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
                Content ping = new Content.Builder()
                        .addText("Reply with exactly this token and nothing else: NEXTBELL_GEMINI_OK")
                        .build();
                GenerateContentResponse response = GenerativeModelFutures.from(model)
                        .generateContent(ping)
                        .get(NextBellAiConfig.SCAN_TIMEOUT_MS + 5_000L, TimeUnit.MILLISECONDS);
                String responseText = response == null ? "" : response.getText();
                if (responseText == null || !responseText.contains("NEXTBELL_GEMINI_OK")) {
                    throw new IllegalStateException("Gemini connection check returned an unexpected response.");
                }
                Log.i(TAG, "Gemini connection check succeeded; model=" + NextBellAiConfig.MODEL_ID);
                MAIN.post(() -> callback.onSuccess(NextBellAiConfig.MODEL_ID));
            } catch (Throwable error) {
                Throwable unwrapped = unwrap(error);
                Log.e(TAG, "Gemini connection check failed: "
                        + unwrapped.getClass().getSimpleName() + ": "
                        + safeLogMessage(unwrapped.getMessage()), unwrapped);
                NextBellAiErrorMapper.MappedError mapped =
                        NextBellAiErrorMapper.map(unwrapped, NextBellAiEngine.hasNetwork(appContext));
                MAIN.post(() -> callback.onError(mapped.userMessage));
            }
        });
    }

    private static JSONObject parseModelResponse(GenerateContentResponse response) throws Exception {
        if (response == null) {
            throw new IllegalStateException("Empty Gemini response");
        }
        String raw = null;
        try {
            raw = response.getText();
        } catch (Exception ignored) {}

        if (raw == null || raw.trim().isEmpty()) {
            String diagnostic = diagnoseEmptyResponse(response);
            throw new IllegalStateException(diagnostic);
        }
        String jsonText = extractJsonText(raw);
        JSONObject json = new JSONObject(jsonText);
        JSONArray entries = json.optJSONArray("entries");
        if (entries == null || entries.length() == 0) {
            throw new FileValidationException(
                    "Gemini could not detect any scheduled classes in this file. Try a sharper scan or original PDF.");
        }
        return json;
    }

    private static String diagnoseEmptyResponse(GenerateContentResponse response) {
        try {
            List<Candidate> candidates = response.getCandidates();
            if (candidates != null && !candidates.isEmpty()) {
                FinishReason reason = candidates.get(0).getFinishReason();
                if (reason != null) {
                    String name = reason.getName();
                    if ("MAX_TOKENS".equalsIgnoreCase(name)) {
                        return "Empty response: timetable output exceeded token limit.";
                    }
                    if ("SAFETY".equalsIgnoreCase(name) || "RECITATION".equalsIgnoreCase(name)
                            || "PROHIBITED_CONTENT".equalsIgnoreCase(name)) {
                        return "Response blocked by safety filter (" + name + ").";
                    }
                }
            }
        } catch (Exception ignored) {}
        return "Empty Gemini response";
    }

    private static Throwable unwrap(Throwable error) {
        Throwable cur = error;
        int depth = 0;
        while (cur instanceof ExecutionException && cur.getCause() != null && depth < 6) {
            cur = cur.getCause();
            depth++;
        }
        return cur == null ? new RuntimeException("Unknown extraction error") : cur;
    }

    public static String resolveSupportedMime(Context context, Uri uri, String providedMime) {
        String normalized = normalizeMime(providedMime);
        if (!normalized.isEmpty()) return normalized;

        if (context != null && uri != null) {
            try {
                String resolverMime = normalizeMime(context.getContentResolver().getType(uri));
                if (!resolverMime.isEmpty()) return resolverMime;
            } catch (Exception ignored) {}

            String displayName = queryDisplayName(context, uri);
            String fromName = extensionToMime(displayName);
            if (!fromName.isEmpty()) return fromName;
        }
        if (uri != null) {
            String fromUri = extensionToMime(uri.toString());
            if (!fromUri.isEmpty()) return fromUri;
        }
        return "";
    }

    public static String normalizeMime(String rawMime) {
        if (rawMime == null) return "";
        String value = rawMime.trim().toLowerCase(Locale.ENGLISH);
        int semi = value.indexOf(';');
        if (semi > 0) value = value.substring(0, semi).trim();
        if ("application/pdf".equals(value)) return "application/pdf";
        if ("image/jpeg".equals(value) || "image/jpg".equals(value)
                || "image/pjpeg".equals(value)) return "image/jpeg";
        if ("image/png".equals(value)) return "image/png";
        if ("image/webp".equals(value)) return "image/webp";
        return "";
    }

    public static String extensionToMime(String nameOrPath) {
        if (nameOrPath == null) return "";
        String value = nameOrPath.trim().toLowerCase(Locale.ENGLISH);
        int query = value.indexOf('?');
        if (query >= 0) value = value.substring(0, query);
        if (value.endsWith(".pdf")) return "application/pdf";
        if (value.endsWith(".jpg") || value.endsWith(".jpeg")) return "image/jpeg";
        if (value.endsWith(".png")) return "image/png";
        if (value.endsWith(".webp")) return "image/webp";
        return "";
    }

    public static String sniffMimeFromBytes(byte[] bytes) {
        if (bytes == null || bytes.length < 4) return "";
        // %PDF-
        if (bytes.length >= 5 && bytes[0] == 0x25 && bytes[1] == 0x50
                && bytes[2] == 0x44 && bytes[3] == 0x46 && bytes[4] == 0x2D) {
            return "application/pdf";
        }
        // JPEG: FF D8 FF
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (bytes.length >= 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50
                && bytes[2] == 0x4E && bytes[3] == 0x47) {
            return "image/png";
        }
        // WEBP: RIFF....WEBP
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I'
                && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E'
                && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }
        return "";
    }

    private static boolean isClearlyUnsupportedHeader(byte[] bytes) {
        if (bytes == null || bytes.length < 4) return false;
        // GIF, BMP, ZIP, HTML
        if (bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F') return true;
        if (bytes[0] == 'B' && bytes[1] == 'M') return true;
        if (bytes[0] == 'P' && bytes[1] == 'K') return true;
        if (bytes[0] == '<') return true;
        return false;
    }

    public static String extractJsonText(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().replaceAll("(?s)^\\x60{3}(?:json)?\\s*|\\s*\\x60{3}$", "").trim();
        int firstBrace = cleaned.indexOf('{');
        int lastBrace = cleaned.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return cleaned.substring(firstBrace, lastBrace + 1);
        }
        return cleaned;
    }

    private static String queryDisplayName(Context context, Uri uri) {
        try (Cursor cursor = context.getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = cursor.getString(idx);
                    if (name != null) return name;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static long queryDeclaredFileSize(Context context, Uri uri) {
        try (Cursor cursor = context.getContentResolver().query(
                uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cursor.isNull(idx)) {
                    return cursor.getLong(idx);
                }
            }
        } catch (Exception ignored) {}
        try (AssetFileDescriptor afd = context.getContentResolver().openAssetFileDescriptor(uri, "r")) {
            if (afd != null && afd.getLength() >= 0) {
                return afd.getLength();
            }
        } catch (Exception ignored) {}
        return -1L;
    }

    private static List<InlinePart> prepareInlineParts(
            Context context, byte[] sourceBytes, String mimeType) throws IOException {
        if ("application/pdf".equals(mimeType)) {
            if (sourceBytes.length <= MAX_INLINE_PDF_BYTES) {
                return java.util.Collections.singletonList(
                        new InlinePart(sourceBytes, "application/pdf"));
            }
            return renderLargePdfAsImages(context, sourceBytes);
        }

        if (mimeType != null && mimeType.startsWith("image/")) {
            if (sourceBytes.length <= MAX_INLINE_IMAGE_BYTES) {
                return java.util.Collections.singletonList(new InlinePart(sourceBytes, mimeType));
            }
            byte[] compressed = compressOversizedImage(sourceBytes);
            return java.util.Collections.singletonList(new InlinePart(compressed, "image/jpeg"));
        }

        throw new FileValidationException(
                "Unsupported file format. Choose a valid PDF, JPG, PNG, or WEBP timetable.");
    }

    /**
     * Gemini's inline image limit is based on the base64-encoded payload, not the
     * source file size. Re-encode large phone photos so they stay below the
     * per-image limit without requiring the student to resize them manually.
     */
    private static byte[] compressOversizedImage(byte[] sourceBytes) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new FileValidationException("This image could not be decoded. Try another photo.");
        }

        int[] maxDimensions = {3072, 2560, 2048, 1600};
        for (int maxDimension : maxDimensions) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = calculateBitmapSampleSize(
                    bounds.outWidth, bounds.outHeight, maxDimension);
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap decoded = BitmapFactory.decodeByteArray(
                    sourceBytes, 0, sourceBytes.length, options);
            if (decoded == null) continue;

            Bitmap oriented = applyExifRotation(decoded, sourceBytes);
            try {
                byte[] result = compressBitmap(oriented, MAX_INLINE_IMAGE_BYTES);
                if (result != null) return result;
            } finally {
                if (!oriented.isRecycled()) oriented.recycle();
            }
        }
        throw new FileValidationException(
                "This photo is too detailed to send safely. Crop it around the timetable and try again.");
    }

    static int calculateBitmapSampleSize(int width, int height, int maxDimension) {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1;
        int sampleSize = 1;
        int longestSide = Math.max(width, height);
        while ((longestSide / sampleSize) > maxDimension && sampleSize <= (1 << 20)) {
            sampleSize *= 2;
        }
        return sampleSize;
    }

    private static Bitmap applyExifRotation(Bitmap bitmap, byte[] sourceBytes) {
        int degrees = 0;
        try (InputStream stream = new ByteArrayInputStream(sourceBytes)) {
            ExifInterface exif = new ExifInterface(stream);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) degrees = 90;
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) degrees = 180;
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) degrees = 270;
        } catch (Exception ignored) {}
        if (degrees == 0) return bitmap;

        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        try {
            Bitmap rotated = Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (rotated != bitmap && !bitmap.isRecycled()) bitmap.recycle();
            return rotated;
        } catch (Exception ignored) {
            return bitmap;
        }
    }

    private static byte[] compressBitmap(Bitmap bitmap, int maxBytes) {
        int[] qualities = {88, 82, 76, 70};
        for (int quality : qualities) {
            try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) continue;
                byte[] candidate = output.toByteArray();
                if (candidate.length <= maxBytes) return candidate;
            } catch (Exception ignored) {}
        }
        return null;
    }

    /**
     * The Developer API request has a 20 MB total limit. Large PDFs are therefore
     * rendered locally into up to eight page images, preserving the complete scan
     * while keeping the combined payload under a conservative 12 MiB budget.
     */
    private static List<InlinePart> renderLargePdfAsImages(
            Context context, byte[] pdfBytes) throws IOException {
        File temporaryPdf = null;
        List<InlinePart> parts = new java.util.ArrayList<>();
        long totalBytes = 0L;
        try {
            temporaryPdf = File.createTempFile("nextbell-timetable-", ".pdf", context.getCacheDir());
            try (FileOutputStream output = new FileOutputStream(temporaryPdf)) {
                output.write(pdfBytes);
                output.flush();
            }

            try (ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(
                    temporaryPdf, ParcelFileDescriptor.MODE_READ_ONLY);
                 PdfRenderer renderer = new PdfRenderer(descriptor)) {
                int pageCount = renderer.getPageCount();
                if (pageCount < 1) {
                    throw new FileValidationException("This PDF does not contain any readable pages.");
                }
                if (pageCount > MAX_PDF_PAGE_IMAGES) {
                    throw new FileValidationException(
                            "This PDF has " + pageCount + " pages. Split it into files of "
                                    + MAX_PDF_PAGE_IMAGES + " pages or fewer, then scan each part.");
                }

                for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
                    Bitmap bitmap = null;
                    try (PdfRenderer.Page page = renderer.openPage(pageIndex)) {
                        int sourceWidth = Math.max(1, page.getWidth());
                        int sourceHeight = Math.max(1, page.getHeight());
                        float scale = Math.min(2.5f,
                                2048f / Math.max(sourceWidth, sourceHeight));
                        int width = Math.max(1, Math.round(sourceWidth * scale));
                        int height = Math.max(1, Math.round(sourceHeight * scale));
                        bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                        Canvas canvas = new Canvas(bitmap);
                        canvas.drawColor(Color.WHITE);
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);

                        byte[] jpeg = compressBitmap(bitmap, MAX_INLINE_IMAGE_BYTES);
                        if (jpeg == null) {
                            throw new FileValidationException(
                                    "Page " + (pageIndex + 1)
                                            + " is too detailed. Export a clearer, smaller PDF and retry.");
                        }
                        totalBytes += jpeg.length;
                        if (totalBytes > MAX_INLINE_MEDIA_BYTES) {
                            throw new FileValidationException(
                                    "This PDF is too large to scan in one request. Split it into smaller PDFs and retry.");
                        }
                        parts.add(new InlinePart(jpeg, "image/jpeg"));
                    } catch (FileValidationException validationError) {
                        throw validationError;
                    } catch (Exception pageError) {
                        throw new FileValidationException(
                                "Could not prepare PDF page " + (pageIndex + 1)
                                        + " for Gemini. Try exporting the PDF again.");
                    } finally {
                        if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
                    }
                }
            }
            Log.i(TAG, "Large PDF converted to " + parts.size() + " compressed page image(s).");
            return parts;
        } catch (FileValidationException validationError) {
            throw validationError;
        } catch (Exception renderError) {
            Log.w(TAG, "Could not rasterize large PDF: "
                    + renderError.getClass().getSimpleName());
            throw new FileValidationException(
                    "This PDF could not be prepared for scanning. Try exporting it as a smaller PDF.");
        } finally {
            if (temporaryPdf != null && temporaryPdf.exists() && !temporaryPdf.delete()) {
                Log.w(TAG, "Temporary timetable PDF could not be deleted from cache.");
            }
        }
    }

    private static String safeLogMessage(String message) {
        if (message == null) return "";
        String safe = message.replaceAll("(?i)(key=)[^&\\s]+", "$1[redacted]");
        return safe.length() > 400 ? safe.substring(0, 400) : safe;
    }

    private static byte[] readFile(Context context, Uri uri) throws IOException {
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new FileValidationException("Android could not open that file.");
            byte[] buffer = new byte[16384];
            int count;
            int total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_FILE_BYTES) {
                    throw new FileValidationException(
                            "The selected file is larger than 50 MB. Choose a smaller PDF or photo.");
                }
                output.write(buffer, 0, count);
            }
            if (total == 0) throw new FileValidationException("The selected file is empty.");
            return output.toByteArray();
        }
    }

    private static String buildPrompt() {
        return "You are NextBell's timetable reconstruction engine. Read the attached original "
                + "timetable as a visual document, not as a flat OCR dump. Return JSON matching "
                + "the supplied schema. Do not return markdown.\n\n"
                + "METADATA: extract institution name, programme/branch, and semester/term if printed.\n\n"
                + "GRID: identify every weekday column, time row, cell boundary and merged cell. "
                + "A vertically or horizontally merged cell spanning adjacent slots is one event from the "
                + "first slot's start to the last slot's end. Process every page. Empty cells are not events.\n\n"
                + "LEGEND: cross-reference subject codes, abbreviations, subject names, room legends and faculty "
                + "legends. Expand a code only when the legend explicitly maps it. Keep course "
                + "codes, faculty names, room numbers and group/division/batch labels in their correct fields. "
                + "Never treat a legend row as a scheduled class.\n\n"
                + "GROUPS AND LABS: detect divisions, sections, practical batches and subgroup labels. "
                + "Split parallel practical sessions only when printed course, group/batch and room lists are "
                + "visibly aligned and have equal item counts. Otherwise keep the combined activity "
                + "intact and explain uncertainty in notes. Never invent a group or room mapping.\n\n"
                + "ROLL / PRN: inspect side notes and bottom legends for explicit inclusive roll "
                + "number or PRN ranges. Copy exact numeric endpoints into groupRules (including section/division). Do not guess.\n\n"
                + "TIME: use 24-hour HH:mm. An afternoon 1:30 PM is 13:30. Combine merged cells. "
                + "Do not create events from blank cells.\n\n"
                + "RECURRENCE: use WEEKLY unless the document explicitly specifies Saturday or alternating week rotations. "
                + "Supported values: WEEKLY, WEEK_A, WEEK_B, FIRST_AND_THIRD_SATURDAY, SECOND_AND_FOURTH_SATURDAY.\n\n"
                + "COMPLETENESS: perform a second pass over every day and occupied time row. "
                + "Deduplicate OCR fragments, add missing occupied cells and leave unreadable fields "
                + "blank. Never fabricate a subject, teacher, room or batch.\n\n"
                + "Return institution, programme, term, timezone, rotationAnchorMonday, groups, groupRules and entries. "
                + "Each entry needs day, start, end, subject, courseCode, teacher, room, group, "
                + "kind (CLASS, PRACTICAL, TUTORIAL, LIBRARY, SPECIAL, SELF_LEARNING, SHORT_BREAK, LUNCH), "
                + "recurrence, confidence (HIGH, MEDIUM, or LOW) and notes. "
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
