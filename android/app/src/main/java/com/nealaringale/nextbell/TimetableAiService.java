package com.nealaringale.nextbell;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.pdf.PdfRenderer;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Entirely on-device timetable extraction.
 *
 * OCR uses the bundled ML Kit Latin model. PDF pages are rasterized with Android
 * PdfRenderer. The parser uses detected weekday/time geometry to reconstruct a
 * best-effort weekly grid. No Firebase, cloud inference, HTTP request, or remote
 * model is called by this class.
 */
public final class TimetableAiService {
    public static final int MAX_DOCUMENT_BYTES = 12 * 1024 * 1024;
    private static final int MAX_IMAGE_SIDE = 2600;
    private static final int MAX_PDF_PAGES = 12;
    private static final long OCR_TIMEOUT_SECONDS = 45L;

    private static final Pattern DAY_PATTERN = Pattern.compile(
            "(?i)\\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)\\b");
    private static final Pattern TIME_RANGE_PATTERN = Pattern.compile(
            "(?i)\\b(\\d{1,2})\\s*[:.]\\s*(\\d{2})\\s*(am|pm)?\\s*(?:-|–|—|to)\\s*(\\d{1,2})\\s*[:.]\\s*(\\d{2})\\s*(am|pm)?\\b");
    private static final Pattern SINGLE_TIME_PATTERN = Pattern.compile(
            "(?i)\\b(\\d{1,2})\\s*[:.]\\s*(\\d{2})\\s*(am|pm)?\\b");
    private static final String[] DAYS = {
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    };

    public interface Callback {
        void onSuccess(JSONObject timetable);
        void onError(String message);
    }

    private static final class OcrLine {
        final String text;
        final float centerX;
        final float centerY;
        final int page;
        final int pageWidth;
        final int pageHeight;

        OcrLine(String text, Rect bounds, int page, int pageWidth, int pageHeight) {
            this.text = text == null ? "" : text.trim();
            this.centerX = bounds == null ? 0f : (bounds.left + bounds.right) / 2f;
            this.centerY = bounds == null ? 0f : (bounds.top + bounds.bottom) / 2f;
            this.page = page;
            this.pageWidth = pageWidth;
            this.pageHeight = pageHeight;
        }
    }

    private static final class TimeSlot {
        final float position;
        final String start;
        String end;

        TimeSlot(float position, String start, String end) {
            this.position = position;
            this.start = start;
            this.end = end;
        }
    }

    private static final class DayHeader {
        final String day;
        final float position;

        DayHeader(String day, float position) {
            this.day = day;
            this.position = position;
        }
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
            postError(callback, "The selected file is empty.");
            return;
        }
        if (document.length > MAX_DOCUMENT_BYTES) {
            postError(callback, "Choose a timetable smaller than 12 MB.");
            return;
        }
        if (!"application/pdf".equals(mimeType)
                && !"image/jpeg".equals(mimeType)
                && !"image/png".equals(mimeType)
                && !"image/webp".equals(mimeType)) {
            postError(callback, "Choose a PDF, JPG, PNG or WEBP timetable.");
            return;
        }

        File pdfFile = null;
        TextRecognizer recognizer = null;
        TextRecognizer devanagariRecognizer = null;
        try {
            recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            devanagariRecognizer = TextRecognition.getClient(
                    new DevanagariTextRecognizerOptions.Builder().build());
            List<OcrLine> lines = new ArrayList<>();
            JSONObject gridTimetable = null;

            if ("application/pdf".equals(mimeType)) {
                pdfFile = File.createTempFile("nextbell-local-timetable-", ".pdf",
                        context.getCacheDir());
                try (FileOutputStream output = new FileOutputStream(pdfFile)) {
                    output.write(document);
                    output.flush();
                }
                try (ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(
                        pdfFile, ParcelFileDescriptor.MODE_READ_ONLY);
                     PdfRenderer renderer = new PdfRenderer(descriptor)) {
                    int pages = Math.min(renderer.getPageCount(), MAX_PDF_PAGES);
                    if (renderer.getPageCount() > MAX_PDF_PAGES) {
                        postError(callback, "This PDF has more than 12 pages. Export only the timetable pages and try again.");
                        return;
                    }
                    for (int pageNumber = 0; pageNumber < pages; pageNumber++) {
                        try (PdfRenderer.Page page = renderer.openPage(pageNumber)) {
                            Bitmap bitmap = renderPdfPage(page);
                            try {
                                JSONObject gridPage = null;
                                try {
                                    gridPage = TimetableGridParser.tryExtract(
                                            recognizer, bitmap, division, studentBatch);
                                } catch (Exception gridError) {
                                    // A page that cannot be parsed as a ruled grid
                                    // falls back to the text-position parser below.
                                }
                                if (gridPage != null) {
                                    gridTimetable = mergeGridPages(gridTimetable, gridPage);
                                } else {
                                    lines.addAll(recognizePage(recognizer, devanagariRecognizer,
                                            bitmap, pageNumber, bitmap.getWidth(), bitmap.getHeight()));
                                }
                            } finally {
                                bitmap.recycle();
                            }
                        }
                    }
                }
            } else {
                Bitmap bitmap = decodeImage(document);
                if (bitmap == null) {
                    postError(callback, "The selected image could not be decoded. Try a JPG or PNG image.");
                    return;
                }
                try {
                    JSONObject gridPage = null;
                    try {
                        gridPage = TimetableGridParser.tryExtract(
                                recognizer, bitmap, division, studentBatch);
                    } catch (Exception gridError) {
                        // Keep the legacy OCR path available for photos or layouts
                        // whose table rules cannot be detected reliably.
                    }
                    if (gridPage != null) {
                        gridTimetable = mergeGridPages(gridTimetable, gridPage);
                    } else {
                        lines.addAll(recognizePage(recognizer, devanagariRecognizer, bitmap, 0,
                                bitmap.getWidth(), bitmap.getHeight()));
                    }
                } finally {
                    bitmap.recycle();
                }
            }

            if (gridTimetable == null && lines.isEmpty()) {
                postError(callback, "No readable timetable grid or text was found. Try a sharper, straight-on image with the full timetable visible.");
                return;
            }
            if (gridTimetable == null && hasParallelBatchLayout(lines)) {
                postError(callback, "NextBell detected multiple parallel timetable batches, but could not verify their exact grid positions. It has not created or activated a timetable. Upload the original PDF or a sharper, straight-on scan and make sure the full table is visible.");
                return;
            }

            JSONObject timetable = gridTimetable != null
                    ? gridTimetable : parseTimetable(lines, division, studentBatch);
            new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(timetable));
        } catch (Exception error) {
            String detail = error.getMessage();
            String message = detail == null || detail.trim().isEmpty()
                    ? error.getClass().getSimpleName() : detail;
            postError(callback, "On-device timetable reading failed: " + message);
        } finally {
            if (recognizer != null) recognizer.close();
            if (devanagariRecognizer != null) devanagariRecognizer.close();
            if (pdfFile != null && pdfFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                pdfFile.delete();
            }
        }
    }

    private static JSONObject mergeGridPages(JSONObject current, JSONObject next)
            throws JSONException {
        if (current == null) return next;
        JSONArray mergedEntries = current.optJSONArray("entries");
        JSONArray nextEntries = next.optJSONArray("entries");
        if (mergedEntries == null) mergedEntries = new JSONArray();
        if (nextEntries != null) {
            for (int i = 0; i < nextEntries.length(); i++) {
                mergedEntries.put(nextEntries.opt(i));
            }
        }
        JSONArray mergedNotes = current.optJSONArray("notes");
        if (mergedNotes == null) mergedNotes = new JSONArray();
        JSONArray nextNotes = next.optJSONArray("notes");
        if (nextNotes != null) {
            for (int i = 0; i < nextNotes.length(); i++) {
                String note = nextNotes.optString(i, "");
                if (!note.isEmpty()) mergedNotes.put(note);
            }
        }
        current.put("entries", mergedEntries);
        current.put("notes", mergedNotes);
        current.put("requiresBatchSelection",
                current.optBoolean("requiresBatchSelection", false)
                        || next.optBoolean("requiresBatchSelection", false));
        return current;
    }

    private static Bitmap renderPdfPage(PdfRenderer.Page page) {
        float scale = Math.min(2.6f, MAX_IMAGE_SIDE
                / (float) Math.max(page.getWidth(), page.getHeight()));
        int width = Math.max(1, Math.round(page.getWidth() * scale));
        int height = Math.max(1, Math.round(page.getHeight() * scale));
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xFFFFFFFF);
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
        return bitmap;
    }

    private static Bitmap decodeImage(byte[] bytes) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        int sample = 1;
        while (Math.max(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_IMAGE_SIDE) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    }

    private static List<OcrLine> recognizePage(
            TextRecognizer recognizer,
            TextRecognizer devanagariRecognizer,
            Bitmap bitmap,
            int page,
            int width,
            int height
    ) throws Exception {
        Text result = Tasks.await(
                recognizer.process(InputImage.fromBitmap(bitmap, 0)),
                OCR_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        List<OcrLine> lines = new ArrayList<>();
        for (Text.TextBlock block : result.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                String text = line.getText();
                if (text == null || text.trim().isEmpty()) continue;
                lines.add(new OcrLine(text, line.getBoundingBox(), page, width, height));
            }
        }

        // If Latin OCR could not read the page, retry with the bundled Devanagari
        // recognizer for campuses that print headings in Hindi/Marathi.
        if (lines.size() < 5 && devanagariRecognizer != null) {
            Text devResult = Tasks.await(
                    devanagariRecognizer.process(InputImage.fromBitmap(bitmap, 0)),
                    OCR_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            List<OcrLine> devLines = new ArrayList<>();
            for (Text.TextBlock block : devResult.getTextBlocks()) {
                for (Text.Line line : block.getLines()) {
                    String text = line.getText();
                    if (text == null || text.trim().isEmpty()) continue;
                    devLines.add(new OcrLine(text, line.getBoundingBox(), page, width, height));
                }
            }
            if (devLines.size() > lines.size()) return devLines;
        }
        return lines;
    }

    private static void postError(Callback callback, String message) {
        if (callback == null) return;
        new Handler(Looper.getMainLooper()).post(() -> callback.onError(message));
    }

    /**
     * Do not fall back to nearest-text parsing for a multi-batch timetable.
     * That legacy method flattens separate groups and is unsafe for schedules
     * such as M1/M2/M3 lanes. If the grid parser cannot resolve them, fail closed.
     */
    private static String normalizeBatchLabel(String raw) {
        if (raw == null) return "";
        String value = raw.replaceAll("\\s+", "").toUpperCase(Locale.ENGLISH);
        if (value.endsWith("I") || value.endsWith("L")) {
            value = value.substring(0, value.length() - 1) + "1";
        }
        return value;
    }

    private static boolean hasParallelBatchLayout(List<OcrLine> lines) {
        Set<String> days = new HashSet<>();
        Set<String> batches = new HashSet<>();
        Pattern batchPattern = Pattern.compile(
                "(?i)(?<![A-Z0-9])([A-Z]{1,2}\\s*[0-9Il])(?![A-Z0-9])");
        for (OcrLine line : lines) {
            String day = findDay(line.text);
            if (!day.isEmpty()) days.add(day);
            Matcher matcher = batchPattern.matcher(line.text);
            while (matcher.find()) {
                batches.add(normalizeBatchLabel(matcher.group(1)));
            }
        }
        return days.size() >= 3 && batches.size() >= 2;
    }

    private static JSONObject parseTimetable(
            List<OcrLine> allLines,
            String division,
            String studentBatch
    ) throws Exception {
        JSONArray entries = new JSONArray();
        JSONArray notes = new JSONArray();
        Set<String> dedupe = new HashSet<>();
        Map<Integer, List<OcrLine>> pages = new HashMap<>();
        StringBuilder recognizedText = new StringBuilder();

        for (OcrLine line : allLines) {
            pages.computeIfAbsent(line.page, ignored -> new ArrayList<>()).add(line);
            if (recognizedText.length() < 5000) {
                recognizedText.append(line.text).append('\n');
            }
        }

        for (List<OcrLine> pageLines : pages.values()) {
            Collections.sort(pageLines, Comparator.comparingDouble((OcrLine line) -> line.centerY)
                    .thenComparingDouble(line -> line.centerX));
            Set<OcrLine> consumed = new HashSet<>();

            // First pass: rows where the day and period are printed on the same line.
            for (OcrLine line : pageLines) {
                String day = findDay(line.text);
                TimeSlot slot = parseRange(line.text, line.centerY);
                if (!day.isEmpty() && slot != null) {
                    String subject = removeDayAndTime(line.text);
                    addEntry(entries, dedupe, day, slot, subject, studentBatch, 86);
                    consumed.add(line);
                }
            }

            // Second pass: common college timetable layout with weekdays as columns.
            List<DayHeader> columnDays = findDayHeaders(pageLines, true);
            List<TimeSlot> rowSlots = findTimeSlots(pageLines, true, columnDays);
            if (columnDays.size() >= 2 && !rowSlots.isEmpty()) {
                addColumnGridEntries(pageLines, columnDays, rowSlots, consumed,
                        entries, dedupe, studentBatch);
            }

            // Third pass: transpose layout with weekdays as rows and periods as columns.
            List<DayHeader> rowDays = findDayHeaders(pageLines, false);
            List<TimeSlot> columnSlots = findTimeSlots(pageLines, false, rowDays);
            if (rowDays.size() >= 2 && !columnSlots.isEmpty()) {
                addRowGridEntries(pageLines, rowDays, columnSlots, consumed,
                        entries, dedupe, studentBatch);
            }
        }

        if (entries.length() == 0) {
            notes.put("The on-device OCR read the document, but its table layout was not clear enough to assign days and times automatically.");
            notes.put("Try a sharper image, crop to one timetable page, or add the classes manually below. Nothing was uploaded.");
            if (recognizedText.length() > 0) {
                String excerpt = recognizedText.toString().replace('\n', ' ').trim();
                if (excerpt.length() > 500) excerpt = excerpt.substring(0, 500);
                notes.put("Text detected locally: " + excerpt);
            }
        } else {
            notes.put("Extracted locally on this phone. Compare each entry with the original before activating.");
            notes.put("Parallel practical / tutorial batches may need manual correction. The parser never sends the file to a server.");
        }

        JSONObject result = new JSONObject();
        result.put("collegeName", "");
        result.put("academicYear", "");
        result.put("semester", "");
        result.put("division", division == null ? "" : division.trim());
        result.put("entries", entries);
        result.put("notes", notes);
        result.put("batchSelector", studentBatch == null ? "" : studentBatch.trim());
        result.put("requiresBatchSelection", false);
        result.put("parser", "TEXT_POSITION_FALLBACK");
        return result;
    }

    private static List<DayHeader> findDayHeaders(List<OcrLine> lines, boolean columns) {
        List<DayHeader> result = new ArrayList<>();
        for (OcrLine line : lines) {
            String day = findDay(line.text);
            if (day.isEmpty()) continue;
            float position = columns ? line.centerX : line.centerY;
            boolean duplicate = false;
            for (DayHeader header : result) {
                if (header.day.equals(day) || Math.abs(header.position - position) < 16f) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) result.add(new DayHeader(day, position));
        }
        Collections.sort(result, Comparator.comparingDouble(header -> header.position));
        return result;
    }

    private static List<TimeSlot> findTimeSlots(
            List<OcrLine> lines,
            boolean rows,
            List<DayHeader> days
    ) {
        List<TimeSlot> slots = new ArrayList<>();
        if (days.isEmpty()) return slots;
        float firstDay = days.get(0).position;
        float lastDay = days.get(days.size() - 1).position;
        for (OcrLine line : lines) {
            if (!findDay(line.text).isEmpty()) continue;
            boolean candidatePosition = rows
                    ? line.centerX < firstDay - 10f
                    : line.centerY < firstDay - 10f;
            if (!candidatePosition) continue;
            TimeSlot slot = parseRange(line.text, rows ? line.centerY : line.centerX);
            if (slot == null) {
                String single = parseSingleTime(line.text);
                if (!single.isEmpty()) slot = new TimeSlot(
                        rows ? line.centerY : line.centerX, single, "");
            }
            if (slot == null) continue;
            boolean duplicate = false;
            for (TimeSlot existing : slots) {
                if (existing.start.equals(slot.start)
                        || Math.abs(existing.position - slot.position) < 12f) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) slots.add(slot);
        }

        Collections.sort(slots, Comparator.comparingDouble(slot -> slot.position));
        for (int i = 0; i < slots.size(); i++) {
            TimeSlot current = slots.get(i);
            if (current.end.isEmpty()) {
                if (i + 1 < slots.size()) current.end = slots.get(i + 1).start;
                else current.end = plusMinutes(current.start, 50);
            }
        }
        return slots;
    }

    private static void addColumnGridEntries(
            List<OcrLine> lines,
            List<DayHeader> days,
            List<TimeSlot> slots,
            Set<OcrLine> consumed,
            JSONArray entries,
            Set<String> dedupe,
            String batch
    ) throws Exception {
        Map<String, List<OcrLine>> cells = new HashMap<>();
        for (OcrLine line : lines) {
            if (consumed.contains(line) || !findDay(line.text).isEmpty()
                    || parseRange(line.text, line.centerY) != null
                    || !parseSingleTime(line.text).isEmpty() || isHeaderNoise(line.text)) continue;
            int dayIndex = nearestIndex(days, line.centerX);
            int slotIndex = nearestSlot(slots, line.centerY);
            if (dayIndex < 0 || slotIndex < 0 || !insideBand(days, dayIndex, line.centerX)
                    || !insideBandSlots(slots, slotIndex, line.centerY)) continue;
            String key = days.get(dayIndex).day + "|" + slotIndex;
            cells.computeIfAbsent(key, ignored -> new ArrayList<>()).add(line);
        }
        for (int d = 0; d < days.size(); d++) {
            for (int s = 0; s < slots.size(); s++) {
                String key = days.get(d).day + "|" + s;
                List<OcrLine> cell = cells.get(key);
                String subject = joinCell(cell, true);
                if (!subject.isEmpty()) {
                    addEntry(entries, dedupe, days.get(d).day, slots.get(s),
                            subject, batch, 68);
                }
            }
        }
    }

    private static void addRowGridEntries(
            List<OcrLine> lines,
            List<DayHeader> days,
            List<TimeSlot> slots,
            Set<OcrLine> consumed,
            JSONArray entries,
            Set<String> dedupe,
            String batch
    ) throws Exception {
        Map<String, List<OcrLine>> cells = new HashMap<>();
        for (OcrLine line : lines) {
            if (consumed.contains(line) || !findDay(line.text).isEmpty()
                    || parseRange(line.text, line.centerY) != null
                    || !parseSingleTime(line.text).isEmpty() || isHeaderNoise(line.text)) continue;
            int dayIndex = nearestIndex(days, line.centerY);
            int slotIndex = nearestSlot(slots, line.centerX);
            if (dayIndex < 0 || slotIndex < 0 || !insideBand(days, dayIndex, line.centerY)
                    || !insideBandSlots(slots, slotIndex, line.centerX)) continue;
            String key = days.get(dayIndex).day + "|" + slotIndex;
            cells.computeIfAbsent(key, ignored -> new ArrayList<>()).add(line);
        }
        for (int d = 0; d < days.size(); d++) {
            for (int s = 0; s < slots.size(); s++) {
                String key = days.get(d).day + "|" + s;
                List<OcrLine> cell = cells.get(key);
                String subject = joinCell(cell, false);
                if (!subject.isEmpty()) {
                    addEntry(entries, dedupe, days.get(d).day, slots.get(s),
                            subject, batch, 68);
                }
            }
        }
    }

    private static String joinCell(List<OcrLine> cell, boolean vertical) {
        if (cell == null || cell.isEmpty()) return "";
        Collections.sort(cell, vertical
                ? Comparator.comparingDouble(line -> line.centerY)
                : Comparator.comparingDouble(line -> line.centerX));
        List<String> parts = new ArrayList<>();
        for (OcrLine line : cell) {
            String value = cleanCellText(line.text);
            if (value.isEmpty() || isHeaderNoise(value)) continue;
            if (!parts.contains(value)) parts.add(value);
        }
        if (parts.isEmpty()) return "";
        // Multi-line cells often contain subject, faculty and venue. Keep the
        // subject readable without guessing which short line is a teacher name.
        StringBuilder result = new StringBuilder(parts.get(0));
        for (int i = 1; i < parts.size() && i < 3; i++) {
            if (parts.get(i).length() <= 35) result.append(" · ").append(parts.get(i));
        }
        return result.toString();
    }

    private static boolean insideBand(List<DayHeader> days, int index, float position) {
        float lower = index == 0 ? Float.NEGATIVE_INFINITY
                : (days.get(index - 1).position + days.get(index).position) / 2f;
        float upper = index == days.size() - 1 ? Float.POSITIVE_INFINITY
                : (days.get(index).position + days.get(index + 1).position) / 2f;
        return position >= lower && position <= upper;
    }

    private static boolean insideBandSlots(List<TimeSlot> slots, int index, float position) {
        float lower = index == 0 ? Float.NEGATIVE_INFINITY
                : (slots.get(index - 1).position + slots.get(index).position) / 2f;
        float upper = index == slots.size() - 1 ? Float.POSITIVE_INFINITY
                : (slots.get(index).position + slots.get(index + 1).position) / 2f;
        return position >= lower && position <= upper;
    }

    private static int nearestIndex(List<DayHeader> values, float position) {
        int best = -1;
        float distance = Float.MAX_VALUE;
        for (int i = 0; i < values.size(); i++) {
            float next = Math.abs(values.get(i).position - position);
            if (next < distance) {
                distance = next;
                best = i;
            }
        }
        return best;
    }

    private static int nearestSlot(List<TimeSlot> values, float position) {
        int best = -1;
        float distance = Float.MAX_VALUE;
        for (int i = 0; i < values.size(); i++) {
            float next = Math.abs(values.get(i).position - position);
            if (next < distance) {
                distance = next;
                best = i;
            }
        }
        return best;
    }

    private static void addEntry(
            JSONArray entries,
            Set<String> dedupe,
            String day,
            TimeSlot slot,
            String rawSubject,
            String batch,
            int confidence
    ) throws Exception {
        String subject = cleanCellText(rawSubject);
        if (day.isEmpty() || slot == null || slot.start.isEmpty()
                || slot.end.isEmpty() || subject.length() < 2
                || isHeaderNoise(subject)) return;
        String key = day + "|" + slot.start + "|" + subject.toLowerCase(Locale.ENGLISH);
        if (!dedupe.add(key)) return;
        JSONObject item = new JSONObject();
        item.put("day", day);
        item.put("start", slot.start);
        item.put("end", slot.end);
        item.put("subject", subject);
        item.put("code", "");
        item.put("teacher", "");
        item.put("room", "");
        item.put("batch", batch == null ? "" : batch.trim());
        item.put("audience", "COMMON");
        item.put("kind", inferKind(subject));
        item.put("confidence", confidence);
        item.put("source", "LOCAL_OCR");
        entries.put(item);
    }

    private static String inferKind(String subject) {
        String text = subject.toLowerCase(Locale.ENGLISH);
        if (text.contains("break") || text.contains("lunch")) return "LUNCH";
        if (text.contains("practical") || text.contains("lab")) return "PRACTICAL";
        if (text.contains("tutorial") || text.contains("tut")) return "TUTORIAL";
        return "CLASS";
    }

    private static TimeSlot parseRange(String text, float position) {
        Matcher matcher = TIME_RANGE_PATTERN.matcher(text == null ? "" : text);
        if (!matcher.find()) return null;
        String start = toTime(matcher.group(1), matcher.group(2), matcher.group(3));
        String end = toTime(matcher.group(4), matcher.group(5), matcher.group(6));
        if (start.isEmpty() || end.isEmpty()) return null;
        try {
            if (!LocalTime.parse(end).isAfter(LocalTime.parse(start))) return null;
        } catch (Exception ignored) {
            return null;
        }
        return new TimeSlot(position, start, end);
    }

    private static String parseSingleTime(String text) {
        Matcher matcher = SINGLE_TIME_PATTERN.matcher(text == null ? "" : text);
        if (!matcher.find()) return "";
        return toTime(matcher.group(1), matcher.group(2), matcher.group(3));
    }

    private static String toTime(String hourText, String minuteText, String meridiem) {
        try {
            int hour = Integer.parseInt(hourText);
            int minute = Integer.parseInt(minuteText);
            if (minute < 0 || minute > 59) return "";
            if (meridiem != null) {
                String value = meridiem.toUpperCase(Locale.ENGLISH);
                if (hour < 1 || hour > 12) return "";
                if ("AM".equals(value)) hour = hour == 12 ? 0 : hour;
                else hour = hour == 12 ? 12 : hour + 12;
            }
            if (hour < 0 || hour > 23) return "";
            return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String plusMinutes(String time, int minutes) {
        try {
            return LocalTime.parse(time).plusMinutes(minutes)
                    .format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception ignored) {
            return "";
        }
    }

    /**
     * Re-validates the locally inferred timetable before storing it.
     * Never repairs uncertain data by inventing a day, time or subject.
     */
    public static JSONObject validateAndNormalize(JSONObject source) throws Exception {
        if (source == null) throw new IllegalArgumentException("The timetable result is empty.");
        JSONArray original = source.optJSONArray("entries");
        if (original == null) throw new IllegalArgumentException("No timetable entries were produced.");

        JSONArray normalized = new JSONArray();
        JSONArray notes = source.optJSONArray("notes") == null
                ? new JSONArray() : new JSONArray(source.optJSONArray("notes").toString());
        Set<String> seen = new HashSet<>();
        int skipped = 0;

        for (int i = 0; i < original.length(); i++) {
            JSONObject entry = original.optJSONObject(i);
            if (entry == null) {
                skipped++;
                continue;
            }

            String day = normalizeDayName(entry.optString("day", ""));
            String start = normalizeTime(entry.optString("start", ""));
            String end = normalizeTime(entry.optString("end", ""));
            String subject = cleanCellText(entry.optString("subject", ""));
            if (day.isEmpty() || start.isEmpty() || end.isEmpty() || subject.length() < 2) {
                skipped++;
                continue;
            }
            try {
                if (!LocalTime.parse(end).isAfter(LocalTime.parse(start))) {
                    skipped++;
                    continue;
                }
            } catch (Exception invalidRange) {
                skipped++;
                continue;
            }

            String unique = day + "|" + start + "|" + end + "|" + subject.toLowerCase(Locale.ENGLISH);
            if (!seen.add(unique)) continue;

            JSONObject item = new JSONObject();
            item.put("day", day);
            item.put("start", start);
            item.put("end", end);
            item.put("subject", subject);
            item.put("code", cleanCellText(entry.optString("code", "")));
            item.put("teacher", cleanCellText(entry.optString("teacher", "")));
            item.put("room", cleanCellText(entry.optString("room", "")));
            item.put("batch", cleanCellText(entry.optString("batch", "")));
            item.put("audience", cleanCellText(entry.optString("audience", "COMMON")));
            item.put("kind", normalizeKind(entry.optString("kind", "CLASS")));
            item.put("confidence", Math.max(0, Math.min(100, entry.optInt("confidence", 60))));
            String sourceLabel = entry.optString("source", "LOCAL_OCR");
            item.put("source", sourceLabel.isEmpty() ? "LOCAL_OCR" : sourceLabel);
            normalized.put(item);
        }

        if (skipped > 0) {
            notes.put(skipped + " entry/entries were skipped because the day, subject or time "
                    + "was missing or invalid. Compare the preview with the original timetable.");
        }

        JSONObject result = new JSONObject();
        result.put("collegeName", cleanCellText(source.optString("collegeName", "")));
        result.put("academicYear", cleanCellText(source.optString("academicYear", "")));
        result.put("semester", cleanCellText(source.optString("semester", "")));
        result.put("division", cleanCellText(source.optString("division", "")));
        result.put("entries", normalized);
        result.put("notes", notes);
        result.put("batchSelector", source.optString("batchSelector", ""));
        result.put("requiresBatchSelection", source.optBoolean("requiresBatchSelection", false));
        result.put("parser", source.optString("parser", ""));
        return result;
    }

    private static String normalizeDayName(String raw) {
        String day = findDay(raw);
        if (!day.isEmpty()) return day;
        return "";
    }

    private static String normalizeTime(String raw) {
        if (raw == null) return "";
        String value = raw.trim().toLowerCase(Locale.ENGLISH)
                .replace('.', ':')
                .replaceAll("\\s+", " ");
        Matcher matcher = Pattern.compile("^(\\d{1,2}):(\\d{2})\\s*(am|pm)?$").matcher(value);
        if (!matcher.matches()) return "";
        return toTime(matcher.group(1), matcher.group(2), matcher.group(3));
    }

    private static String normalizeKind(String raw) {
        String kind = raw == null ? "" : raw.trim().toUpperCase(Locale.ENGLISH);
        if ("LAB".equals(kind) || "LABORATORY".equals(kind)) return "PRACTICAL";
        if ("LECTURE".equals(kind)) return "CLASS";
        if (Arrays.asList("CLASS", "PRACTICAL", "TUTORIAL", "LIBRARY", "SPECIAL",
                "SELF_LEARNING", "SHORT_BREAK", "LUNCH").contains(kind)) return kind;
        return "CLASS";
    }

    private static String findDay(String text) {
        String original = text == null ? "" : text;
        if (original.contains("सोमवार")) return "Monday";
        if (original.contains("मंगळवार") || original.contains("मंगलवार")) return "Tuesday";
        if (original.contains("बुधवार")) return "Wednesday";
        if (original.contains("गुरुवार") || original.contains("बृहस्पतिवार")) return "Thursday";
        if (original.contains("शुक्रवार")) return "Friday";
        if (original.contains("शनिवार")) return "Saturday";
        if (original.contains("रविवार")) return "Sunday";
        Matcher matcher = DAY_PATTERN.matcher(original);
        if (!matcher.find()) return "";
        String value = matcher.group(1).toLowerCase(Locale.ENGLISH);
        for (String day : DAYS) {
            String lower = day.toLowerCase(Locale.ENGLISH);
            if (lower.equals(value) || lower.startsWith(value)) return day;
        }
        if (value.startsWith("tue")) return "Tuesday";
        if (value.startsWith("thu")) return "Thursday";
        if (value.startsWith("wed")) return "Wednesday";
        if (value.startsWith("sat")) return "Saturday";
        if (value.startsWith("sun")) return "Sunday";
        return "";
    }

    private static String removeDayAndTime(String text) {
        String value = DAY_PATTERN.matcher(text).replaceAll(" ");
        value = TIME_RANGE_PATTERN.matcher(value).replaceAll(" ");
        value = SINGLE_TIME_PATTERN.matcher(value).replaceAll(" ");
        return cleanCellText(value);
    }

    private static String cleanCellText(String value) {
        if (value == null) return "";
        return value.replaceAll("[|_]+", " ")
                .replaceAll("\\s+", " ")
                .replaceAll("^[\\s:;,.-]+|[\\s:;,.-]+$", "")
                .trim();
    }

    private static boolean isHeaderNoise(String text) {
        String value = cleanCellText(text).toLowerCase(Locale.ENGLISH)
                .replaceAll("[^a-z ]", "").trim();
        return value.isEmpty() || value.equals("time") || value.equals("day")
                || value.equals("days") || value.equals("subject")
                || value.equals("monday") || value.equals("tuesday")
                || value.equals("wednesday") || value.equals("thursday")
                || value.equals("friday") || value.equals("saturday")
                || value.equals("sunday") || value.equals("period")
                || value.equals("lecture") || value.equals("timetable")
                || value.equals("class timetable") || value.equals("division")
                || value.equals("semester") || value.equals("academic year");
    }
}