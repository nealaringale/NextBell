package com.nealaringale.nextbell;

import android.graphics.Bitmap;
import android.graphics.Rect;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognizer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Conservative timetable parser for printed tables.
 *
 * It detects the printed table rules first, OCRs the header and weekday cells
 * independently, respects merged time cells, and OCRs each inner batch lane
 * separately. It returns null when the grid is not clear enough; callers can
 * then use the legacy text-only fallback.
 */
public final class TimetableGridParser {
    private static final int VERTICAL_DARK_THRESHOLD = 165;
    private static final int HORIZONTAL_DARK_THRESHOLD = 205;
    private static final int MIN_VERTICAL_RUN = 30;
    private static final long OCR_TIMEOUT_SECONDS = 8L;

    private static final Pattern TIME_RANGE = Pattern.compile(
            "(?i)(\\d{1,2})\\s*[:.]\\s*(\\d{2})\\s*(am|pm)?\\s*(?:-|–|—|to)\\s*(\\d{1,2})\\s*[:.]\\s*(\\d{2})\\s*(am|pm)?");
    private static final Pattern BATCH_MARKER = Pattern.compile(
            "(?i)(?<![A-Z0-9])([A-Z]{1,2}\\s*[0-9Il])(?![A-Z0-9])");
    private static final Pattern ROLL_RANGE = Pattern.compile(
            "(?i)(\\d{1,3})\\s*(?:to|[-–])\\s*(\\d{1,3})|\\b(\\d{1,3})\\s*onwards\\b");

    private TimetableGridParser() {}

    private static final class Slot {
        final int left;
        final int right;
        final String start;
        final String end;

        Slot(int left, int right, String start, String end) {
            this.left = left;
            this.right = right;
            this.start = start;
            this.end = end;
        }
    }

    private static final class DayRow {
        final int top;
        final int bottom;
        final String day;

        DayRow(int top, int bottom, String day) {
            this.top = top;
            this.bottom = bottom;
            this.day = day;
        }
    }

    private static final class TextCell {
        final int top;
        final int bottom;

        TextCell(int top, int bottom) {
            this.top = top;
            this.bottom = bottom;
        }
    }

    private static final class ImagePixels {
        final int width;
        final int height;
        final int[] colors;

        ImagePixels(Bitmap bitmap) {
            width = bitmap.getWidth();
            height = bitmap.getHeight();
            colors = new int[width * height];
            bitmap.getPixels(colors, 0, width, 0, 0, width, height);
        }

        int luminance(int x, int y) {
            int color = colors[y * width + x];
            int red = (color >> 16) & 0xFF;
            int green = (color >> 8) & 0xFF;
            int blue = color & 0xFF;
            return (red * 299 + green * 587 + blue * 114) / 1000;
        }

        int longestVerticalRun(int x, int top, int bottom, int threshold) {
            int longest = 0;
            int current = 0;
            for (int y = top; y < bottom; y++) {
                if (luminance(x, y) < threshold) {
                    current++;
                    if (current > longest) longest = current;
                } else {
                    current = 0;
                }
            }
            return longest;
        }

        int rowDarkCount(int y, int left, int right, int threshold) {
            int count = 0;
            for (int x = left; x < right; x++) {
                if (luminance(x, y) < threshold) count++;
            }
            return count;
        }

        int columnDarkCount(int x, int top, int bottom, int threshold) {
            int count = 0;
            for (int y = top; y < bottom; y++) {
                if (luminance(x, y) < threshold) count++;
            }
            return count;
        }
    }

    /**
     * Returns a grid-derived timetable, or null if this page does not contain a
     * sufficiently clear weekday/time table. It never invents a missing time.
     */
    public static JSONObject tryExtract(
            TextRecognizer recognizer,
            Bitmap bitmap,
            String division,
            String studentBatch
    ) throws Exception {
        if (recognizer == null || bitmap == null
                || bitmap.getWidth() < 500 || bitmap.getHeight() < 350) {
            return null;
        }

        ImagePixels pixels = new ImagePixels(bitmap);
        List<Integer> xRules = findVerticalRules(pixels);
        if (xRules.size() < 6 || xRules.size() > 16) return null;

        int tableLeft = xRules.get(0);
        int tableRight = xRules.get(xRules.size() - 1);
        if (tableRight - tableLeft < bitmap.getWidth() * 0.45f) return null;

        List<Integer> yRules = findHorizontalRules(pixels, tableLeft, tableRight);
        if (yRules.size() < 5) return null;

        int headerRuleIndex = -1;
        int headerBottomIndex = -1;
        List<Slot> slots = null;
        int bestHeaderScore = 0;
        int slotCount = xRules.size() - 2;
        if (slotCount < 3) return null;

        // OCR can create a false horizontal "rule" across the header text.
        // Search short bands across several consecutive detected rules instead
        // of assuming every neighbouring pair is a real table row.
        for (int i = 0; i < yRules.size() - 1; i++) {
            int top = yRules.get(i);
            if (top < bitmap.getHeight() * 0.10f
                    || top > bitmap.getHeight() * 0.48f) continue;
            for (int j = i + 1; j < yRules.size(); j++) {
                int bottom = yRules.get(j);
                int rowHeight = bottom - top;
                if (rowHeight > 85) break;
                if (rowHeight < 24) continue;

                List<Slot> candidate = new ArrayList<>();
                int score = 0;
                for (int column = 1; column < xRules.size() - 1; column++) {
                    int left = xRules.get(column);
                    int right = xRules.get(column + 1);
                    String headerText = readCrop(recognizer, bitmap,
                            left + 2, top + 2, right - 2, bottom - 2);
                    Slot parsed = parseTimeRange(headerText, left, right);
                    if (parsed != null) {
                        candidate.add(parsed);
                        score++;
                    } else {
                        candidate.add(null);
                    }
                }
                if (score == slotCount && score > bestHeaderScore) {
                    headerRuleIndex = i;
                    headerBottomIndex = j;
                    slots = candidate;
                    bestHeaderScore = score;
                }
            }
        }
        if (headerRuleIndex < 0 || headerBottomIndex < 0 || slots == null) return null;

        int headerBottom = yRules.get(headerBottomIndex);
        List<DayRow> dayRows = new ArrayList<>();
        for (int i = headerBottomIndex; i < yRules.size() - 1; i++) {
            int top = yRules.get(i);
            int bottom = yRules.get(i + 1);
            if (top < headerBottom || bottom - top < 25 || bottom - top > 170) continue;
            String label = readCrop(recognizer, bitmap,
                    tableLeft + 2, top + 2, xRules.get(1) - 2, bottom - 2);
            String day = findDay(label);
            if (!day.isEmpty()) dayRows.add(new DayRow(top, bottom, day));
        }
        if (dayRows.size() < 2) return null;

        JSONArray entries = new JSONArray();
        JSONArray notes = new JSONArray();
        Set<String> seen = new HashSet<>();
        boolean unresolvedBatch = false;
        boolean unresolvedRoll = false;
        boolean foundBatchMarker = false;
        boolean matchedBatchMarker = false;
        boolean foundRollMarker = false;
        boolean matchedRollMarker = false;
        String selectorBatch = extractBatchMarker(studentBatch);
        Integer selectorRoll = extractStandaloneNumber(studentBatch);

        int slotCountParsed = 0;
        for (Slot slot : slots) if (slot != null) slotCountParsed++;
        if (slotCountParsed != slotCount) return null;

        for (DayRow dayRow : dayRows) {
            int slotIndex = 0;
            while (slotIndex < slots.size()) {
                Slot first = slots.get(slotIndex);
                if (first == null) {
                    slotIndex++;
                    continue;
                }

                int lastSlotIndex = slotIndex;
                while (lastSlotIndex < slots.size() - 1) {
                    int boundaryX = slots.get(lastSlotIndex).right;
                    if (hasVerticalRule(pixels, boundaryX, dayRow.top, dayRow.bottom)) break;
                    Slot next = slots.get(lastSlotIndex + 1);
                    if (next == null) break;
                    lastSlotIndex++;
                }

                Slot last = slots.get(lastSlotIndex);
                int cellLeft = first.left;
                int cellRight = last.right;

                List<TextCell> subCells = findHorizontalSubCells(
                        pixels, cellLeft, cellRight, dayRow.top, dayRow.bottom);
                for (TextCell subCell : subCells) {
                    List<String> lines = readCropLines(recognizer, bitmap,
                            cellLeft + 3, subCell.top + 3,
                            cellRight - 3, subCell.bottom - 3);
                    if (lines.isEmpty()
                            || isVerticalBreakNoise(lines, cellRight - cellLeft)) continue;

                    List<String> alternatives = splitAlternatives(lines);
                    for (String raw : alternatives) {
                        String subject = cleanText(raw);
                        if (subject.length() < 2 || isAdministrativeNoise(subject)) continue;

                        // Never activate a cell that still contains multiple
                        // group labels after OCR; that means the OCR engine
                        // flattened parallel groups into one text line.
                        if (hasMultipleGroupMarkers(subject)) {
                            unresolvedBatch = true;
                            continue;
                        }

                        if (isBreakText(subject)) {
                            String breakKind = subject.toLowerCase(Locale.ENGLISH).contains("lunch")
                                    ? "LUNCH" : "SHORT_BREAK";
                            addEntry(entries, seen, dayRow.day, first.start, last.end,
                                    subject, "", "COMMON", breakKind, 92);
                            continue;
                        }

                        String batchMarker = extractBatchMarker(subject);
                        String rollMarker = extractRollMarker(subject);
                        if (!batchMarker.isEmpty()) {
                            foundBatchMarker = true;
                            if (selectorBatch.isEmpty()) {
                                unresolvedBatch = true;
                            } else if (!selectorBatch.equalsIgnoreCase(batchMarker)) {
                                continue;
                            } else {
                                matchedBatchMarker = true;
                            }
                        }
                        if (!rollMarker.isEmpty()) {
                            foundRollMarker = true;
                            if (selectorRoll == null) {
                                unresolvedRoll = true;
                            } else if (!rollMatches(rollMarker, selectorRoll)) {
                                continue;
                            } else {
                                matchedRollMarker = true;
                            }
                        }

                        String audience = !batchMarker.isEmpty() || !rollMarker.isEmpty()
                                ? "BATCH" : "COMMON";
                        String batchLabel = !batchMarker.isEmpty() ? batchMarker : rollMarker;
                        addEntry(entries, seen, dayRow.day, first.start, last.end,
                                subject, batchLabel, audience, inferKind(subject), 92);
                    }
                }

                slotIndex = lastSlotIndex + 1;
            }
        }

        if (foundBatchMarker && !matchedBatchMarker) unresolvedBatch = true;
        if (foundRollMarker && !matchedRollMarker) unresolvedRoll = true;
        if (entries.length() < 2) return null;
        if (unresolvedBatch) {
            notes.put("Parallel practical/tutorial groups were detected. Enter your exact batch (for example M2 or B2) and run extraction again. Activation stays locked until the batch is resolved.");
        }
        if (unresolvedRoll) {
            notes.put("Roll-number-specific alternatives were detected. Add your roll number with the batch (for example M2, 34) and run extraction again.");
        }
        notes.put("Grid-aware local OCR was used. Merged periods and separate batch lanes were read as separate cells; check the preview against the original.");

        JSONObject result = new JSONObject();
        result.put("collegeName", "");
        result.put("academicYear", "");
        result.put("semester", "");
        result.put("division", division == null ? "" : division.trim());
        result.put("entries", entries);
        result.put("notes", notes);
        result.put("parser", "GRID_CELL_OCR");
        result.put("batchSelector", studentBatch == null ? "" : studentBatch.trim());
        result.put("requiresBatchSelection", unresolvedBatch || unresolvedRoll);
        return result;
    }

    private static List<Integer> findVerticalRules(ImagePixels pixels) {
        int top = Math.max(0, Math.round(pixels.height * 0.16f));
        int bottom = Math.min(pixels.height, Math.round(pixels.height * 0.72f));
        List<Integer> candidates = new ArrayList<>();
        for (int x = 0; x < pixels.width; x++) {
            if (pixels.longestVerticalRun(x, top, bottom, VERTICAL_DARK_THRESHOLD)
                    >= MIN_VERTICAL_RUN) {
                candidates.add(x);
            }
        }
        return cluster(candidates, 3);
    }

    private static List<Integer> findHorizontalRules(
            ImagePixels pixels, int left, int right
    ) {
        int top = Math.max(0, Math.round(pixels.height * 0.10f));
        int bottom = Math.min(pixels.height, Math.round(pixels.height * 0.75f));
        int required = Math.max(200, Math.round((right - left) * 0.52f));
        List<Integer> candidates = new ArrayList<>();
        for (int y = top; y < bottom; y++) {
            if (pixels.rowDarkCount(y, left, right, HORIZONTAL_DARK_THRESHOLD) >= required) {
                candidates.add(y);
            }
        }
        return cluster(candidates, 3);
    }

    private static List<Integer> cluster(List<Integer> positions, int maxGap) {
        if (positions.isEmpty()) return positions;
        Collections.sort(positions);
        List<Integer> result = new ArrayList<>();
        int sum = positions.get(0);
        int count = 1;
        int previous = positions.get(0);
        for (int i = 1; i < positions.size(); i++) {
            int next = positions.get(i);
            if (next - previous <= maxGap) {
                sum += next;
                count++;
            } else {
                result.add(Math.round(sum / (float) count));
                sum = next;
                count = 1;
            }
            previous = next;
        }
        result.add(Math.round(sum / (float) count));
        return result;
    }

    private static boolean hasVerticalRule(
            ImagePixels pixels, int x, int top, int bottom
    ) {
        int from = Math.max(0, top + 4);
        int to = Math.min(pixels.height, bottom - 4);
        if (to <= from) return false;
        int longest = 0;
        int current = 0;
        for (int y = from; y < to; y++) {
            boolean dark = false;
            for (int offset = -1; offset <= 1; offset++) {
                int checkX = x + offset;
                if (checkX >= 0 && checkX < pixels.width
                        && pixels.luminance(checkX, y) < HORIZONTAL_DARK_THRESHOLD) {
                    dark = true;
                    break;
                }
            }
            if (dark) {
                current++;
                if (current > longest) longest = current;
            } else {
                current = 0;
            }
        }
        // Printed borders form one long connected stroke; text glyphs merely
        // cross the x-position for a few pixels and must not split a merged cell.
        return longest >= Math.max(16, Math.round((to - from) * 0.35f));
    }

    private static List<TextCell> findHorizontalSubCells(
            ImagePixels pixels, int left, int right, int top, int bottom
    ) {
        List<Integer> separators = new ArrayList<>();
        int width = right - left;
        if (width < 45 || bottom - top < 48) {
            return Collections.singletonList(new TextCell(top, bottom));
        }
        int required = Math.max(22, Math.round(width * 0.56f));
        int from = top + 5;
        int to = bottom - 5;
        List<Integer> candidates = new ArrayList<>();
        for (int y = from; y < to; y++) {
            if (pixels.rowDarkCount(y, left + 2, right - 2,
                    HORIZONTAL_DARK_THRESHOLD) >= required) {
                candidates.add(y);
            }
        }
        separators.addAll(cluster(candidates, 2));

        List<TextCell> cells = new ArrayList<>();
        int currentTop = top;
        for (int separator : separators) {
            if (separator - currentTop >= 18 && bottom - separator >= 18) {
                cells.add(new TextCell(currentTop, separator));
                currentTop = separator;
            }
        }
        if (bottom - currentTop >= 18) cells.add(new TextCell(currentTop, bottom));
        if (cells.isEmpty()) cells.add(new TextCell(top, bottom));
        return cells;
    }

    private static String readCrop(
            TextRecognizer recognizer, Bitmap page,
            int left, int top, int right, int bottom
    ) throws Exception {
        List<String> lines = readCropLines(recognizer, page, left, top, right, bottom);
        StringBuilder result = new StringBuilder();
        for (String line : lines) {
            if (result.length() > 0) result.append(' ');
            result.append(line);
        }
        return result.toString();
    }

    private static List<String> readCropLines(
            TextRecognizer recognizer, Bitmap page,
            int left, int top, int right, int bottom
    ) throws Exception {
        List<String> lines = new ArrayList<>();
        int safeLeft = Math.max(0, left);
        int safeTop = Math.max(0, top);
        int safeRight = Math.min(page.getWidth(), right);
        int safeBottom = Math.min(page.getHeight(), bottom);
        int width = safeRight - safeLeft;
        int height = safeBottom - safeTop;
        if (width < 18 || height < 12) return lines;

        Bitmap crop = Bitmap.createBitmap(page, safeLeft, safeTop, width, height);
        Bitmap input = crop;
        try {
            if (Math.max(width, height) < 1200) {
                input = Bitmap.createScaledBitmap(crop, width * 2, height * 2, true);
            }
            Text result = Tasks.await(
                    recognizer.process(InputImage.fromBitmap(input, 0)),
                    OCR_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            for (Text.TextBlock block : result.getTextBlocks()) {
                for (Text.Line line : block.getLines()) {
                    String text = cleanText(line.getText());
                    if (!text.isEmpty()) lines.add(text);
                }
            }
        } finally {
            if (input != crop) input.recycle();
            crop.recycle();
        }
        return lines;
    }

    private static List<String> splitAlternatives(List<String> lines) {
        if (lines.size() < 2) {
            return Collections.singletonList(lines.get(0));
        }
        Set<String> markers = new HashSet<>();
        for (String line : lines) {
            String marker = extractBatchMarker(line);
            if (!marker.isEmpty()) markers.add(marker);
        }
        if (markers.size() < 2) {
            Set<String> ranges = new HashSet<>();
            for (String line : lines) {
                String marker = extractRollMarker(line);
                if (!marker.isEmpty()) ranges.add(marker);
            }
            if (ranges.size() < 2) {
                StringBuilder joined = new StringBuilder();
                for (String line : lines) {
                    if (joined.length() > 0) joined.append(" · ");
                    joined.append(line);
                }
                return Collections.singletonList(joined.toString());
            }
        }

        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        String currentMarker = "";
        for (String line : lines) {
            String marker = extractBatchMarker(line);
            if (marker.isEmpty()) marker = extractRollMarker(line);
            if (!marker.isEmpty() && !currentMarker.isEmpty()
                    && !currentMarker.equalsIgnoreCase(marker)) {
                if (current.length() > 0) result.add(current.toString());
                current = new StringBuilder();
            }
            if (!marker.isEmpty()) currentMarker = marker;
            if (current.length() > 0) current.append(" · ");
            current.append(line);
        }
        if (current.length() > 0) result.add(current.toString());
        return result.isEmpty() ? Collections.singletonList(lines.get(0)) : result;
    }

    private static Slot parseTimeRange(String text, int left, int right) {
        if (text == null) return null;
        String cleaned = text.replace(',', ' ')
                .replaceAll("(?i)\\bom\\b", "pm")
                .replaceAll("(?i)\\b0m\\b", "pm");
        Matcher matcher = TIME_RANGE.matcher(cleaned);
        if (!matcher.find()) {
            // Some OCR engines drop the dot in narrow timetable columns:
            // "1.30 pm" can be returned as "130 pm". Only accept this
            // compact form when it still yields a valid increasing time range.
            Pattern compact = Pattern.compile(
                    "(?i)(\\d{1,2})\\s*[:.]?\\s*(\\d{2})\\s*(am|pm)?\\s*(?:-|–|—|to)\\s*(\\d{1,2})\\s*[:.]?\\s*(\\d{2})\\s*(am|pm)?");
            matcher = compact.matcher(cleaned);
            if (!matcher.find()) return null;
        }
        String startMeridiem = matcher.group(3);
        String endMeridiem = matcher.group(6);
        if (endMeridiem == null && startMeridiem != null) {
            endMeridiem = startMeridiem;
        }
        String start = toTime(matcher.group(1), matcher.group(2), startMeridiem);
        String end = toTime(matcher.group(4), matcher.group(5), endMeridiem);
        if (start.isEmpty() || end.isEmpty()) return null;
        try {
            if (!LocalTime.parse(end).isAfter(LocalTime.parse(start))) return null;
        } catch (Exception ignored) {
            return null;
        }
        return new Slot(left, right, start, end);
    }

    private static String toTime(String hourText, String minuteText, String meridiem) {
        try {
            int hour = Integer.parseInt(hourText);
            int minute = Integer.parseInt(minuteText);
            if (minute < 0 || minute > 59) return "";
            if (meridiem != null) {
                String mer = meridiem.trim().toUpperCase(Locale.ENGLISH);
                if ("OM".equals(mer) || "0M".equals(mer)) mer = "PM";
                if (hour < 1 || hour > 12) return "";
                if ("AM".equals(mer)) hour = hour == 12 ? 0 : hour;
                else if ("PM".equals(mer)) hour = hour == 12 ? 12 : hour + 12;
                else return "";
            }
            if (hour < 0 || hour > 23) return "";
            return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String findDay(String raw) {
        String value = raw == null ? "" : raw.toLowerCase(Locale.ENGLISH)
                .replaceAll("[^a-z]", "");
        if (value.contains("monday") || value.equals("mon")) return "Monday";
        if (value.contains("tuesday") || value.equals("tue") || value.equals("tues")) return "Tuesday";
        if (value.contains("wednesday") || value.equals("wed")) return "Wednesday";
        if (value.contains("thursday") || value.equals("thu")
                || value.equals("thur") || value.equals("thurs")) return "Thursday";
        if (value.contains("friday") || value.equals("fri")) return "Friday";
        if (value.contains("saturday") || value.equals("sat")) return "Saturday";
        if (value.contains("sunday") || value.equals("sun")) return "Sunday";
        return "";
    }

    private static String cleanText(String raw) {
        if (raw == null) return "";
        return raw.replace('\u2022', ' ')
                .replace('|', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static boolean isVerticalBreakNoise(List<String> lines, int cellWidth) {
        if (cellWidth > 135 || lines == null || lines.isEmpty()) return false;
        int letterCount = 0;
        StringBuilder compact = new StringBuilder();
        int substantialLines = 0;
        for (String line : lines) {
            String value = cleanText(line);
            String letters = value.replaceAll("[^A-Za-z]", "");
            letterCount += letters.length();
            compact.append(letters.toLowerCase(Locale.ENGLISH));
            if (value.length() > 3) substantialLines++;
        }
        // Narrow columns contain vertically printed "Short Break" / "Lunch
        // Break". Their OCR fragments are isolated letters, not course names.
        String joined = compact.toString();
        return joined.contains("lunch") || joined.contains("shortbreak")
                || (substantialLines == 0 && letterCount <= 5);
    }

    private static boolean isAdministrativeNoise(String raw) {
        String text = raw.toLowerCase(Locale.ENGLISH);
        return text.contains("time/day")
                || text.contains("w.e.f")
                || text.contains("revision")
                || text.contains("academic year")
                || text.contains("semester")
                || text.contains("class teacher")
                || text.contains("class time table")
                || text.equals("time")
                || text.equals("day");
    }

    private static boolean isBreakText(String raw) {
        String text = raw.toLowerCase(Locale.ENGLISH);
        return text.contains("short break") || text.contains("lunch break");
    }

    private static boolean hasMultipleGroupMarkers(String raw) {
        if (raw == null) return false;
        Set<String> batchMarkers = new HashSet<>();
        Matcher batches = BATCH_MARKER.matcher(raw);
        while (batches.find()) {
            batchMarkers.add(normalizeBatchMarker(batches.group(1)));
        }
        if (batchMarkers.size() > 1) return true;

        Set<String> rollMarkers = new HashSet<>();
        Matcher rolls = ROLL_RANGE.matcher(raw);
        while (rolls.find()) {
            String marker = rolls.group(1) != null
                    ? "ROLL_" + rolls.group(1) + "_" + rolls.group(2)
                    : "ROLL_" + rolls.group(3) + "_PLUS";
            rollMarkers.add(marker);
        }
        return rollMarkers.size() > 1;
    }

    private static String normalizeBatchMarker(String raw) {
        if (raw == null) return "";
        String value = raw.replaceAll("\\s+", "").toUpperCase(Locale.ENGLISH);
        if (value.endsWith("I") || value.endsWith("L")) {
            value = value.substring(0, value.length() - 1) + "1";
        }
        return value;
    }

    private static String extractBatchMarker(String raw) {
        if (raw == null) return "";
        Matcher matcher = BATCH_MARKER.matcher(raw);
        if (!matcher.find()) return "";
        return normalizeBatchMarker(matcher.group(1));
    }

    private static String extractRollMarker(String raw) {
        if (raw == null) return "";
        Matcher matcher = ROLL_RANGE.matcher(raw);
        if (!matcher.find()) return "";
        if (matcher.group(1) != null && matcher.group(2) != null) {
            return "ROLL_" + matcher.group(1) + "_" + matcher.group(2);
        }
        if (matcher.group(3) != null) return "ROLL_" + matcher.group(3) + "_PLUS";
        return "";
    }

    private static Integer extractStandaloneNumber(String raw) {
        if (raw == null) return null;
        String withoutBatch = BATCH_MARKER.matcher(raw).replaceAll(" ");
        Matcher matcher = Pattern.compile("(?<![A-Z0-9])\\d{1,3}(?![A-Z0-9])")
                .matcher(withoutBatch);
        if (!matcher.find()) return null;
        try {
            return Integer.parseInt(matcher.group());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static boolean rollMatches(String marker, int roll) {
        Matcher matcher = Pattern.compile("ROLL_(\\d+)_(\\d+|PLUS)").matcher(marker);
        if (!matcher.matches()) return false;
        int first = Integer.parseInt(matcher.group(1));
        if ("PLUS".equals(matcher.group(2))) return roll >= first;
        int last = Integer.parseInt(matcher.group(2));
        return roll >= first && roll <= last;
    }

    private static String inferKind(String raw) {
        String text = raw.toLowerCase(Locale.ENGLISH);
        if (text.contains("lunch")) return "LUNCH";
        if (text.contains("break")) return "SHORT_BREAK";
        if (text.contains("library")) return "LIBRARY";
        if (text.contains("self learning")) return "SELF_LEARNING";
        if (text.contains("practical") || text.contains("lab")) return "PRACTICAL";
        if (text.contains("tutorial") || text.contains("/tu")) return "TUTORIAL";
        return "CLASS";
    }

    private static void addEntry(
            JSONArray entries, Set<String> seen, String day,
            String start, String end, String subject,
            String batch, String audience, String kind, int confidence
    ) throws Exception {
        String key = day + "|" + start + "|" + end + "|"
                + subject.toLowerCase(Locale.ENGLISH);
        if (!seen.add(key)) return;
        JSONObject entry = new JSONObject();
        entry.put("day", day);
        entry.put("start", start);
        entry.put("end", end);
        entry.put("subject", cleanText(subject));
        entry.put("code", "");
        entry.put("teacher", "");
        entry.put("room", "");
        entry.put("batch", batch == null ? "" : batch);
        entry.put("audience", audience);
        entry.put("kind", kind);
        entry.put("confidence", confidence);
        entry.put("source", "LOCAL_GRID_OCR");
        entries.put(entry);
    }
}
