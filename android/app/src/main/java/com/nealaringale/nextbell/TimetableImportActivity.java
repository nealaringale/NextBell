package com.nealaringale.nextbell;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Import, review, correct and activate a student's own AI-extracted timetable. */
public final class TimetableImportActivity extends ComponentActivity {
    private static final int MAX_READ_BYTES = TimetableAiService.MAX_DOCUMENT_BYTES;

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private ActivityResultLauncher<String[]> documentPicker;
    private Uri selectedUri;
    private String selectedMime = "";
    private String selectedName = "";

    private EditText divisionInput;
    private EditText batchInput;
    private TextView fileLabel;
    private TextView statusLabel;
    private TextView countLabel;
    private TextView notesLabel;
    private LinearLayout previewList;
    private TextView analyzeButton;
    private TextView activateButton;
    private android.widget.CheckBox reviewConfirm;
    private ProgressBar progress;
    private JSONObject extracted;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        documentPicker = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri == null) return;
                    selectedUri = uri;
                    selectedMime = getContentResolver().getType(uri);
                    selectedName = displayName(uri);
                    extracted = null;
                    activateButton.setEnabled(false);
                    fileLabel.setText(selectedName + "  ·  " + readableSize(uri));
                    statusLabel.setText("Ready to analyse locally. Your document stays on this phone.");
                    countLabel.setText("");
                    notesLabel.setText("");
                    previewList.removeAllViews();
                    analyzeButton.setEnabled(true);
                });

        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF0B111B);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(22), dp(20), dp(32));
        page.setBackgroundColor(0xFF0B111B);

        TextView close = text("‹   BACK", 13, 0xFF9DAABD, true);
        close.setPadding(0, 0, 0, dp(18));
        close.setOnClickListener(v -> finish());
        page.addView(close);

        TextView eyebrow = text("NEXTBELL LOCAL AI  /  PERSONAL TIMETABLE", 10, 0xFF8BEFC0, true);
        page.addView(eyebrow);

        TextView title = text("Make NextBell yours.", 28, 0xFFF5F8FC, true);
        title.setPadding(0, dp(7), 0, 0);
        page.addView(title);

        TextView subtitle = text(
                "Select your college timetable. NextBell reads it on this phone, builds your weekly "
                        + "schedule and prepares your reminders locally.",
                13, 0xFF9DAABD, false);
        subtitle.setPadding(0, dp(8), 0, dp(20));
        page.addView(subtitle);

        LinearLayout uploadCard = card();
        uploadCard.addView(text("1  ·  UPLOAD YOUR TIMETABLE", 11, 0xFF8BEFC0, true));
        TextView uploadHint = text("PDF up to 12 MB, or a clear JPG / PNG / WEBP image up to 5 MB.",
                11, 0xFF9DAABD, false);
        uploadHint.setPadding(0, dp(7), 0, dp(12));
        uploadCard.addView(uploadHint);

        TextView chooseButton = button("CHOOSE PDF / IMAGE", false);
        chooseButton.setOnClickListener(v ->
                documentPicker.launch(new String[]{"application/pdf", "image/*"}));
        uploadCard.addView(chooseButton);

        fileLabel = text("No document selected", 11, 0xFF9DAABD, false);
        fileLabel.setPadding(0, dp(12), 0, 0);
        uploadCard.addView(fileLabel);
        page.addView(uploadCard);

        LinearLayout contextCard = card();
        contextCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        contextCard.addView(text("2  ·  PERSONALIZE THE EXTRACTION", 11, 0xFF8BEFC0, true));

        divisionInput = field("Your division / section (e.g. B, CSE-A)");
        divisionInput.setText(getSharedPreferences(CustomTimetableStore.PREFS_NAME, MODE_PRIVATE)
                .getString(CustomTimetableStore.KEY_DIVISION,
                        getSharedPreferences(CustomTimetableStore.PREFS_NAME, MODE_PRIVATE)
                                .getString("division", "")));
        contextCard.addView(divisionInput);

        batchInput = field("Your practical batch + roll number (e.g. M2, 34)");
        String defaultBatch = getSharedPreferences(
                CustomTimetableStore.PREFS_NAME, MODE_PRIVATE).getString(
                CustomTimetableStore.KEY_BATCH,
                getSharedPreferences(CustomTimetableStore.PREFS_NAME, MODE_PRIVATE)
                        .getString("practical_group", ""));
        if (defaultBatch == null || defaultBatch.trim().isEmpty()) {
            int roll = getSharedPreferences(CustomTimetableStore.PREFS_NAME, MODE_PRIVATE)
                    .getInt("roll_number", -1);
            String college = getSharedPreferences(CustomTimetableStore.PREFS_NAME, MODE_PRIVATE)
                    .getString("college_id", CollegeCatalog.NMIET);
            String division = divisionInput.getText().toString().trim();
            defaultBatch = CollegeScheduleData.batchForRoll(college, division, roll);
        }
        batchInput.setText(defaultBatch);
        LinearLayout.LayoutParams batchParams = new LinearLayout.LayoutParams(-1, dp(50));
        batchParams.setMargins(0, dp(10), 0, 0);
        contextCard.addView(batchInput, batchParams);

        TextView batchHint = text(
                "For parallel M1/M2/M3 groups, enter your batch and roll number (for example M2, 34). "
                        + "NextBell filters other groups before preview. Check the batch/roll legend on your timetable.",
                10, 0xFF9DAABD, false);
        batchHint.setPadding(0, dp(7), 0, 0);
        contextCard.addView(batchHint);
        page.addView(contextCard);

        LinearLayout analysisCard = card();
        analysisCard.addView(text("3  ·  ON-DEVICE EXTRACTION", 11, 0xFF8BEFC0, true));
        TextView modelLabel = text(
                "Bundled on-device OCR  ·  local timetable grid parser  ·  no network",
                10, 0xFF9DAABD, false);
        modelLabel.setPadding(0, dp(7), 0, dp(13));
        analysisCard.addView(modelLabel);

        analyzeButton = button("READ TIMETABLE ON THIS PHONE", true);
        analyzeButton.setEnabled(false);
        analyzeButton.setOnClickListener(v -> analyze());
        analysisCard.addView(analyzeButton);

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(30), dp(30));
        progressParams.gravity = Gravity.CENTER_HORIZONTAL;
        progressParams.topMargin = dp(12);
        analysisCard.addView(progress, progressParams);

        statusLabel = text("Choose a document to begin.", 11, 0xFF9DAABD, false);
        statusLabel.setPadding(0, dp(12), 0, 0);
        analysisCard.addView(statusLabel);
        page.addView(analysisCard);

        LinearLayout reviewCard = card();
        reviewCard.addView(text("4  ·  REVIEW BEFORE ACTIVATING", 11, 0xFF8BEFC0, true));
        countLabel = text("Your extracted classes will appear here.", 11, 0xFF9DAABD, false);
        countLabel.setPadding(0, dp(7), 0, dp(5));
        reviewCard.addView(countLabel);
        notesLabel = text("", 10, 0xFFFFC27A, false);
        notesLabel.setPadding(0, dp(4), 0, dp(8));
        reviewCard.addView(notesLabel);

        reviewConfirm = new android.widget.CheckBox(this);
        reviewConfirm.setText("I compared every day, time and class with the original timetable.");
        reviewConfirm.setTextColor(0xFFE7EEF7);
        reviewConfirm.setTextSize(12);
        reviewConfirm.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF8BEFC0));
        reviewConfirm.setPadding(0, dp(8), 0, dp(8));
        reviewConfirm.setOnCheckedChangeListener((buttonView, checked) -> {
            if (activateButton != null) activateButton.setEnabled(canActivateExtracted());
        });
        reviewCard.addView(reviewConfirm);

        TextView addMissing = button("＋  ADD MISSING CLASS", false);
        addMissing.setOnClickListener(v -> addEntryManually());
        LinearLayout.LayoutParams addMissingParams = new LinearLayout.LayoutParams(-1, dp(44));
        addMissingParams.setMargins(0, dp(6), 0, dp(10));
        reviewCard.addView(addMissing, addMissingParams);

        previewList = new LinearLayout(this);
        previewList.setOrientation(LinearLayout.VERTICAL);
        reviewCard.addView(previewList);

        activateButton = button("ACTIVATE MY TIMETABLE", true);
        activateButton.setEnabled(false);
        LinearLayout.LayoutParams activateParams = new LinearLayout.LayoutParams(-1, dp(52));
        activateParams.setMargins(0, dp(16), 0, 0);
        reviewCard.addView(activateButton, activateParams);
        activateButton.setOnClickListener(v -> activateTimetable());
        page.addView(reviewCard);

        TextView privacy = text(
                "Privacy: the PDF or image is read on this phone using bundled OCR and local parsing. "
                        + "The original file is not retained by the importer. Your approved timetable "
                        + "is saved in app-private storage on this device.",
                10, 0xFF718096, false);
        privacy.setPadding(dp(4), dp(14), dp(4), 0);
        page.addView(privacy);

        scroll.addView(page);
        setContentView(scroll);
    }

    private void analyze() {
        analyzeButton.setEnabled(false);
        activateButton.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        statusLabel.setText("Reading the document on-device and reconstructing days, periods and batches…");

        String division = divisionInput.getText().toString().trim();
        String batch = batchInput.getText().toString().trim();
        ioExecutor.execute(() -> {
            try {
                byte[] bytes = readDocument(selectedUri);
                TimetableAiService.extract(
                        this, bytes, selectedMime, division, batch,
                        new TimetableAiService.Callback() {
                            @Override
                            public void onSuccess(JSONObject timetable) {
                                progress.setVisibility(View.GONE);
                                analyzeButton.setEnabled(true);
                                extracted = timetable;
                                renderPreview();
                                activateButton.setEnabled(canActivateExtracted());
                                statusLabel.setText("Extraction complete. Check every day, time "
                                        + "and batch against the uploaded original.");
                            }

                            @Override
                            public void onError(String message) {
                                progress.setVisibility(View.GONE);
                                analyzeButton.setEnabled(true);
                                statusLabel.setText(message);
                            }
                        });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    analyzeButton.setEnabled(true);
                    statusLabel.setText("Could not read the selected file: "
                            + (error.getMessage() == null ? "Unknown error" : error.getMessage()));
                });
            }
        });
    }

    private byte[] readDocument(Uri uri) throws Exception {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("The selected file cannot be opened.");
            byte[] buffer = new byte[8192];
            int total = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_READ_BYTES) {
                    throw new IllegalArgumentException("The selected file is larger than 12 MB.");
                }
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private void renderPreview() {
        previewList.removeAllViews();
        JSONArray entries = extracted == null ? null : extracted.optJSONArray("entries");
        int count = entries == null ? 0 : entries.length();
        countLabel.setText(count + " class / activity entries extracted. Tap an entry to edit it; "
                + "long-press to remove an incorrect entry.");

        JSONArray notes = extracted == null ? null : extracted.optJSONArray("notes");
        StringBuilder noteText = new StringBuilder();
        if (notes != null) {
            for (int i = 0; i < notes.length(); i++) {
                String note = notes.optString(i, "").trim();
                if (note.isEmpty()) continue;
                if (noteText.length() > 0) noteText.append("\n");
                noteText.append("• ").append(note);
            }
        }
        appendOverlapWarnings(entries, noteText);
        notesLabel.setText(noteText.toString());
        notesLabel.setVisibility(noteText.length() == 0 ? View.GONE : View.VISIBLE);

        if (entries == null) {
            activateButton.setEnabled(false);
            return;
        }
        for (int i = 0; i < entries.length(); i++) {
            JSONObject item = entries.optJSONObject(i);
            if (item == null) continue;
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setBackgroundColor(0xFF192433);
            int confidence = item.optInt("confidence", 70);
            boolean manuallyAdded = "MANUAL".equalsIgnoreCase(item.optString("source", ""));
            String sourceLabel = item.optString("source", "");
            String confidenceLabel = manuallyAdded ? "MANUAL"
                    : "LOCAL_GRID_OCR".equals(sourceLabel) ? "GRID OCR"
                    : "OCR " + confidence + "%";
            TextView heading = text(
                    item.optString("day") + "  ·  " + item.optString("start")
                            + "–" + item.optString("end") + "  ·  " + confidenceLabel,
                    10, !manuallyAdded && confidence < 70 ? 0xFFFFC27A : 0xFF8BEFC0, true);
            row.addView(heading);
            TextView subject = text(item.optString("subject"), 13, 0xFFF5F8FC, true);
            subject.setPadding(0, dp(3), 0, 0);
            row.addView(subject);
            String meta = item.optString("room", "");
            if (!item.optString("teacher", "").isEmpty()) {
                meta = meta.isEmpty() ? item.optString("teacher")
                        : meta + "  ·  " + item.optString("teacher");
            }
            if (!item.optString("batch", "").isEmpty()) {
                meta = meta.isEmpty() ? item.optString("batch")
                        : meta + "  ·  " + item.optString("batch");
            }
            TextView details = text(meta.isEmpty() ? "Details not shown in source" : meta,
                    10, 0xFF9DAABD, false);
            details.setPadding(0, dp(3), 0, 0);
            row.addView(details);
            row.setOnClickListener(v -> editEntry(index));
            row.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("Remove this entry?")
                        .setMessage(item.optString("subject") + " · " + item.optString("day"))
                        .setNegativeButton("Keep", null)
                        .setPositiveButton("Remove", (dialog, which) -> removeEntry(index))
                        .show();
                return true;
            });
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.setMargins(0, 0, 0, dp(7));
            previewList.addView(row, rowParams);
        }
        if (reviewConfirm != null) reviewConfirm.setChecked(false);
        activateButton.setEnabled(canActivateExtracted());
    }

    private void appendOverlapWarnings(JSONArray entries, StringBuilder warnings) {
        if (entries == null) return;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject first = entries.optJSONObject(i);
            if (first == null) continue;
            for (int j = i + 1; j < entries.length(); j++) {
                JSONObject second = entries.optJSONObject(j);
                if (second == null || !first.optString("day").equals(second.optString("day"))) continue;
                String firstStart = first.optString("start");
                String firstEnd = first.optString("end");
                String secondStart = second.optString("start");
                String secondEnd = second.optString("end");
                if (firstStart.compareTo(secondEnd) < 0 && secondStart.compareTo(firstEnd) < 0) {
                    String warning = "Overlapping entries on " + first.optString("day")
                            + ": " + first.optString("subject") + " / "
                            + second.optString("subject")
                            + ". Check your batch selection or edit the entries.";
                    if (!warnings.toString().contains(warning)) {
                        if (warnings.length() > 0) warnings.append("\n");
                        warnings.append("• ").append(warning);
                    }
                }
            }
        }
    }

    private void addEntryManually() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(4));

        String[] hints = {"Day (e.g. Monday)", "Start time (HH:mm)", "End time (HH:mm)",
                "Subject", "Faculty / teacher (optional)", "Room / venue (optional)"};
        EditText[] inputs = new EditText[hints.length];
        for (int i = 0; i < hints.length; i++) {
            inputs[i] = field(hints[i]);
            form.addView(inputs[i]);
            if (i > 0) {
                LinearLayout.LayoutParams params =
                        (LinearLayout.LayoutParams) inputs[i].getLayoutParams();
                params.topMargin = dp(7);
                inputs[i].setLayoutParams(params);
            }
        }
        inputs[0].setText("Monday");
        inputs[1].setText("09:00");
        inputs[2].setText("10:00");

        new AlertDialog.Builder(this)
                .setTitle("Add missing timetable entry")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add entry", (dialog, which) -> {
                    String day = canonicalDay(inputs[0].getText().toString());
                    String start = inputs[1].getText().toString().trim();
                    String end = inputs[2].getText().toString().trim();
                    String subject = inputs[3].getText().toString().trim();
                    if (day.isEmpty() || subject.isEmpty()) {
                        Toast.makeText(this, "A valid day and subject are required.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        LocalTime parsedStart = LocalTime.parse(
                                start, DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH));
                        LocalTime parsedEnd = LocalTime.parse(
                                end, DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH));
                        if (!parsedEnd.isAfter(parsedStart)) {
                            Toast.makeText(this, "End time must be after start time.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        JSONObject entry = new JSONObject();
                        entry.put("day", day);
                        entry.put("start", start);
                        entry.put("end", end);
                        entry.put("subject", subject);
                        entry.put("code", "");
                        entry.put("teacher", inputs[4].getText().toString().trim());
                        entry.put("room", inputs[5].getText().toString().trim());
                        entry.put("batch", batchInput.getText().toString().trim());
                        entry.put("audience", "COMMON");
                        entry.put("kind", "CLASS");
                        entry.put("confidence", 100);
                        entry.put("source", "MANUAL");
                        JSONArray entries = extracted.optJSONArray("entries");
                        entries.put(entry);
                        renderPreview();
                        activateButton.setEnabled(canActivateExtracted());
                    } catch (Exception invalidTime) {
                        Toast.makeText(this, "Use 24-hour HH:mm times, such as 08:30.",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void editEntry(int index) {
        JSONArray entries = extracted == null ? null : extracted.optJSONArray("entries");
        if (entries == null) return;
        JSONObject item = entries.optJSONObject(index);
        if (item == null) return;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(4));
        String[] keys = {"day", "start", "end", "subject", "teacher", "room"};
        String[] hints = {"Day (e.g. Monday)", "Start time (HH:mm)", "End time (HH:mm)",
                "Subject", "Faculty / teacher", "Room / venue"};
        EditText[] inputs = new EditText[keys.length];
        for (int i = 0; i < keys.length; i++) {
            inputs[i] = field(hints[i]);
            inputs[i].setText(item.optString(keys[i], ""));
            form.addView(inputs[i]);
            if (i > 0) {
                LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) inputs[i].getLayoutParams();
                p.topMargin = dp(7);
                inputs[i].setLayoutParams(p);
            }
        }

        new AlertDialog.Builder(this)
                .setTitle("Edit timetable entry")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save changes", (dialog, which) -> {
                    String day = canonicalDay(inputs[0].getText().toString());
                    String start = inputs[1].getText().toString().trim();
                    String end = inputs[2].getText().toString().trim();
                    String subject = inputs[3].getText().toString().trim();
                    if (day.isEmpty()) {
                        inputs[0].setError("Enter a weekday such as Monday.");
                        return;
                    }
                    if (subject.isEmpty()) {
                        inputs[3].setError("Subject is required.");
                        return;
                    }
                    try {
                        LocalTime parsedStart = LocalTime.parse(
                                start, DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH));
                        LocalTime parsedEnd = LocalTime.parse(
                                end, DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH));
                        if (!parsedEnd.isAfter(parsedStart)) {
                            inputs[2].setError("End time must be after start time.");
                            return;
                        }
                        item.put("day", day);
                        item.put("start", start);
                        item.put("end", end);
                        item.put("subject", subject);
                        item.put("teacher", inputs[4].getText().toString().trim());
                        item.put("room", inputs[5].getText().toString().trim());
                        renderPreview();
                    } catch (Exception invalidTime) {
                        inputs[1].setError("Use 24-hour HH:mm format, for example 08:30.");
                    }
                })
                .show();
    }

    private String canonicalDay(String raw) {
        if (raw == null) return "";
        String value = raw.trim().toLowerCase(Locale.ENGLISH);
        String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday",
                "Friday", "Saturday", "Sunday"};
        for (String day : days) {
            if (day.toLowerCase(Locale.ENGLISH).equals(value)
                    || day.toLowerCase(Locale.ENGLISH).startsWith(value) && value.length() >= 3) {
                return day;
            }
        }
        return "";
    }

    private void removeEntry(int index) {
        JSONArray old = extracted == null ? null : extracted.optJSONArray("entries");
        if (old == null || index < 0 || index >= old.length()) return;
        JSONArray replacement = new JSONArray();
        for (int i = 0; i < old.length(); i++) {
            if (i != index) replacement.put(old.opt(i));
        }
        try {
            extracted.put("entries", replacement);
        } catch (JSONException ignored) {
            return;
        }
        renderPreview();
        activateButton.setEnabled(canActivateExtracted());
    }

    private boolean canActivateExtracted() {
        if (extracted == null || batchInput == null
                || reviewConfirm == null || !reviewConfirm.isChecked()) return false;
        JSONArray entries = extracted.optJSONArray("entries");
        if (entries == null || entries.length() == 0) return false;
        String extractedSelector = extracted.optString("batchSelector", "").trim();
        String currentSelector = batchInput.getText().toString().trim();
        if (!extractedSelector.equalsIgnoreCase(currentSelector)) return false;
        return !extracted.optBoolean("requiresBatchSelection", false);
    }

    private void activateTimetable() {
        if (extracted != null && !canActivateExtracted()) {
            String extractedSelector = extracted.optString("batchSelector", "").trim();
            String currentSelector = batchInput.getText().toString().trim();
            String message;
            if (reviewConfirm == null || !reviewConfirm.isChecked()) {
                message = "Compare every day, time and class with the original timetable, then tick the confirmation box.";
            } else if (!extractedSelector.equalsIgnoreCase(currentSelector)) {
                message = "Your batch/roll selection changed. Tap READ TIMETABLE again so NextBell can apply it.";
            } else if (extracted.optBoolean("requiresBatchSelection", false)) {
                message = "This timetable contains parallel batches or roll-number groups. Enter your exact batch and roll number above, then read it again.";
            } else {
                message = "Review the timetable extraction before activating.";
            }
            statusLabel.setText(message);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            activateButton.setEnabled(false);
            return;
        }
        if (extracted == null || extracted.optJSONArray("entries") == null
                || extracted.optJSONArray("entries").length() == 0) {
            Toast.makeText(this, "There are no timetable entries to activate.", Toast.LENGTH_SHORT).show();
            return;
        }
        String division = divisionInput.getText().toString().trim();
        String batch = batchInput.getText().toString().trim();
        String collegeName = extracted.optString("collegeName", "").trim();
        if (collegeName.isEmpty()) {
            String currentCollegeId = getSharedPreferences(
                    CustomTimetableStore.PREFS_NAME, MODE_PRIVATE)
                    .getString("college_id", CollegeCatalog.NMIET);
            collegeName = CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(currentCollegeId))
                    && CustomTimetableStore.hasSchedule(this)
                    ? CustomTimetableStore.collegeName(this)
                    : CollegeCatalog.name(currentCollegeId);
        }
        try {
            int originalCount = extracted.optJSONArray("entries").length();
            JSONObject validated = TimetableAiService.validateAndNormalize(extracted);
            int validCount = validated.optJSONArray("entries").length();
            extracted = validated;
            if (validCount < originalCount) {
                renderPreview();
                statusLabel.setText("Some entries had missing or invalid fields and were removed. "
                        + "Review the updated list and compare it with your original timetable "
                        + "before activating.");
                activateButton.setEnabled(canActivateExtracted());
                return;
            }
            CustomTimetableStore.save(this, extracted, collegeName, division, batch);
            NotificationScheduler.scheduleUpcoming(this);
            NextClassWidgetProvider.refreshAll(this);
            LiveStatusReceiver.updateNow(this);
            Toast.makeText(this, "Your timetable is active in NextBell.", Toast.LENGTH_LONG).show();
            setResult(RESULT_OK);
            finish();
        } catch (Exception error) {
            Toast.makeText(this, "Could not save the timetable: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private String displayName(Uri uri) {
        try (android.database.Cursor cursor = getContentResolver().query(
                uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception ignored) {
        }
        return uri.getLastPathSegment() == null ? "Selected timetable" : uri.getLastPathSegment();
    }

    private String readableSize(Uri uri) {
        try (android.database.Cursor cursor = getContentResolver().query(
                uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (index >= 0 && !cursor.isNull(index)) {
                    long bytes = cursor.getLong(index);
                    return bytes < 1024 * 1024
                            ? (bytes / 1024) + " KB"
                            : String.format(Locale.ENGLISH, "%.1f MB", bytes / (1024.0 * 1024.0));
                }
            }
        } catch (Exception ignored) {
        }
        return "Selected";
    }

    private LinearLayout card() {
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        result.setPadding(dp(16), dp(16), dp(16), dp(16));
        result.setBackgroundColor(0xFF121C2A);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, 0, 0, dp(13));
        result.setLayoutParams(p);
        return result;
    }

    private TextView button(String label, boolean primary) {
        TextView result = new TextView(this);
        result.setText(label);
        result.setTextColor(primary ? 0xFF08130E : 0xFFF5F8FC);
        result.setTextSize(11);
        result.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        result.setGravity(Gravity.CENTER);
        result.setPadding(dp(12), dp(12), dp(12), dp(12));
        result.setBackgroundColor(primary ? 0xFF8BEFC0 : 0xFF28374A);
        return result;
    }

    private EditText field(String hint) {
        EditText result = new EditText(this);
        result.setSingleLine(true);
        result.setTextSize(13);
        result.setTextColor(0xFFF5F8FC);
        result.setHintTextColor(0xFF718096);
        result.setHint(hint);
        result.setPadding(dp(12), dp(8), dp(12), dp(8));
        result.setBackgroundColor(0xFF1C2939);
        result.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(50)));
        return result;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView result = new TextView(this);
        result.setText(value);
        result.setTextSize(size);
        result.setTextColor(color);
        if (bold) result.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return result;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        ioExecutor.shutdownNow();
        super.onDestroy();
    }
}
