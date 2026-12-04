package com.nealaringale.nextbell;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Import, review and manage the personal timetable that powers NextBell. */
public final class CustomTimetableActivity extends ComponentActivity {
    private static final int REQUEST_IMPORT = 7421;
    private static final int MAX_TEXT_BYTES = 1_500_000;
    private static final int MAX_PDF_PAGES = 5;

    private SharedPreferences preferences;
    private LinearLayout content;
    private EditText institutionInput;
    private EditText programmeInput;
    private EditText termInput;
    private EditText timezoneInput;
    private EditText groupsInput;
    private Spinner groupSpinner;
    private TextView countLabel;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("nextbell_profile", MODE_PRIVATE);
        CustomTimetableStore.ensure(preferences);
        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF0B111B);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(20), dp(20), dp(30));
        scroll.addView(content);
        setContentView(scroll);

        TextView back = action("‹  Back", false);
        back.setOnClickListener(v -> finish());
        content.addView(back);

        TextView title = label("Your timetable", 28, 0xFFF5F8FC, true);
        title.setPadding(0, dp(18), 0, dp(5));
        content.addView(title);
        TextView intro = label(
                "Import your college schedule or create it manually. After activation, the same timetable drives Home, Week, attendance, class reminders and the home-screen widget.",
                12, 0xFF9DAABD, false);
        intro.setPadding(0, 0, 0, dp(15));
        content.addView(intro);

        section("COLLEGE DETAILS");
        institutionInput = field("College / university name");
        programmeInput = field("Course / programme");
        termInput = field("Semester / term / academic year");
        timezoneInput = field("IANA time zone, e.g. Asia/Kolkata");
        institutionInput.setText(CustomTimetableStore.institution(preferences));
        programmeInput.setText(CustomTimetableStore.programme(preferences));
        termInput.setText(CustomTimetableStore.term(preferences));
        timezoneInput.setText(CustomTimetableStore.zone(preferences).getId());
        LinearLayout details = card();
        addTo(details, institutionInput);
        addTo(details, programmeInput);
        addTo(details, termInput);
        addTo(details, timezoneInput);
        content.addView(details);

        section("STUDENT GROUPS");
        groupsInput = field("Comma-separated groups, e.g. B1, B2, B3");
        groupsInput.setText(join(CustomTimetableStore.groups(preferences)));
        addTo(content, groupsInput);
        TextView groupHint = label(
                "Leave groups empty for a timetable shared by everyone. Classes can also be assigned to a specific group or batch.",
                10, 0xFF9DAABD, false);
        groupHint.setPadding(0, dp(4), 0, dp(7));
        content.addView(groupHint);

        section("YOUR GROUP");
        groupSpinner = new Spinner(this);
        content.addView(groupSpinner, matchWrap());
        refreshGroups();

        section("IMPORT OR CREATE");
        LinearLayout actions = card();
        TextView importButton = action("Import PDF / timetable photo / CSV / TXT", true);
        importButton.setOnClickListener(v -> pickFile());
        addTo(actions, importButton);

        TextView manualButton = action("+  Add class manually", false);
        manualButton.setOnClickListener(v -> showEntryDialog(null));
        addTo(actions, manualButton);

        TextView saveButton = action("Save and use this timetable", true);
        saveButton.setOnClickListener(v -> activate());
        addTo(actions, saveButton);
        content.addView(actions);

        section("TIMETABLE ENTRIES");
        countLabel = label("", 11, 0xFF9DAABD, false);
        content.addView(countLabel);
        renderEntries();
    }

    private void refreshGroups() {
        if (groupSpinner == null) return;
        List<String> options = new ArrayList<>();
        options.add("ALL");
        options.addAll(CustomTimetableStore.groups(preferences));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        groupSpinner.setAdapter(adapter);
        int selected = options.indexOf(CustomTimetableStore.selectedGroup(preferences));
        groupSpinner.setSelection(Math.max(0, selected));
        groupSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view,
                                                 int position, long id) {
                CustomTimetableStore.setSelectedGroup(preferences, options.get(position));
                if (countLabel != null) renderEntries();
                NotificationScheduler.scheduleUpcoming(CustomTimetableActivity.this);
                NextClassWidgetProvider.refreshAll(CustomTimetableActivity.this);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void renderEntries() {
        if (content == null || countLabel == null) return;
        int marker = content.indexOfChild(countLabel);
        if (marker < 0) return;
        while (content.getChildCount() > marker + 1) {
            content.removeViewAt(content.getChildCount() - 1);
        }

        List<CustomTimetableStore.Entry> entries = CustomTimetableStore.entries(preferences);
        countLabel.setText(entries.size() + " saved class slots  ·  "
                + CustomTimetableStore.groupLabel(preferences));

        if (entries.isEmpty()) {
            TextView empty = label(
                    "Nothing added yet. Import a timetable or tap Add class manually. CSV format: day,start,end,subject,teacher,room,group,type.",
                    11, 0xFF9DAABD, false);
            empty.setPadding(0, dp(10), 0, dp(12));
            content.addView(empty);
            return;
        }

        for (CustomTimetableStore.Entry entry : entries) {
            LinearLayout row = card();
            TextView heading = label(entry.day + "  ·  " + entry.start + "–" + entry.end
                    + "\n" + entry.subject, 13, 0xFFF5F8FC, true);
            TextView details = label(entryDetails(entry), 10, 0xFF9DAABD, false);
            details.setPadding(0, dp(5), 0, dp(8));
            addTo(row, heading);
            addTo(row, details);

            LinearLayout buttons = new LinearLayout(this);
            buttons.setGravity(Gravity.CENTER_VERTICAL);
            TextView edit = action("Edit", false);
            edit.setOnClickListener(v -> showEntryDialog(entry));
            TextView delete = action("Delete", false);
            delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Delete class?")
                    .setMessage(entry.subject + " · " + entry.day)
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (dialog, which) -> {
                        CustomTimetableStore.removeEntry(preferences, entry.id);
                        syncMetadata();
                        renderEntries();
                        NotificationScheduler.scheduleUpcoming(this);
                        NextClassWidgetProvider.refreshAll(this);
                    }).show());
            buttons.addView(edit, new LinearLayout.LayoutParams(0, dp(42), 1f));
            buttons.addView(delete, new LinearLayout.LayoutParams(0, dp(42), 1f));
            addTo(row, buttons);
            content.addView(row, sectionParams(0, 8));
        }
    }

    private void showEntryDialog(CustomTimetableStore.Entry old) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(4));

        Spinner day = spinner(Arrays.asList(CustomTimetableStore.DAYS));
        List<String> kinds = Arrays.asList("CLASS", "PRACTICAL", "TUTORIAL", "LIBRARY",
                "SPECIAL", "SELF_LEARNING", "SHORT_BREAK", "LUNCH");
        Spinner kind = spinner(kinds);
        EditText subject = field("Subject / activity name");
        EditText start = field("Start time (e.g. 09:00 or 9:00 AM)");
        EditText end = field("End time (e.g. 10:00 or 10:00 AM)");
        EditText teacher = field("Teacher / faculty (optional)");
        EditText room = field("Room / location (optional)");
        EditText group = field("Group / batch (blank means everyone)");

        if (old != null) {
            day.setSelection(Math.max(0, Arrays.asList(CustomTimetableStore.DAYS).indexOf(old.day)));
            kind.setSelection(Math.max(0, kinds.indexOf(old.kind.name())));
            subject.setText(old.subject);
            start.setText(old.start);
            end.setText(old.end);
            teacher.setText(old.teacher);
            room.setText(old.room);
            group.setText(old.group);
        } else {
            start.setText("09:00");
            end.setText("10:00");
        }

        addTo(form, label("DAY", 10, 0xFF9DAABD, true));
        addTo(form, day);
        addTo(form, label("CLASS TYPE", 10, 0xFF9DAABD, true));
        addTo(form, kind);
        addTo(form, subject);
        addTo(form, start);
        addTo(form, end);
        addTo(form, teacher);
        addTo(form, room);
        addTo(form, group);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(old == null ? "Add class" : "Edit class")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();
        dialog.setOnShowListener(ignored ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    TimetableData.Kind selectedKind;
                    try { selectedKind = TimetableData.Kind.valueOf(kind.getSelectedItem().toString()); }
                    catch (Exception error) { selectedKind = TimetableData.Kind.CLASS; }

                    CustomTimetableStore.Entry entry = new CustomTimetableStore.Entry(
                            old == null ? "" : old.id,
                            day.getSelectedItem().toString(),
                            start.getText().toString(), end.getText().toString(),
                            subject.getText().toString(), "",
                            teacher.getText().toString(), room.getText().toString(),
                            group.getText().toString(), selectedKind);

                    String error = CustomTimetableStore.putEntry(preferences, entry);
                    if (!error.isEmpty()) {
                        Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                        return;
                    }
                    syncMetadata();
                    refreshGroups();
                    renderEntries();
                    dialog.dismiss();
                    NotificationScheduler.scheduleUpcoming(this);
                    NextClassWidgetProvider.refreshAll(this);
                }));
        dialog.show();
    }

    private void activate() {
        String institution = institutionInput.getText().toString().trim();
        String timezone = timezoneInput.getText().toString().trim();
        if (institution.isEmpty()) {
            institutionInput.setError("Enter your college or university.");
            return;
        }
        if (!CustomTimetableStore.hasEntries(preferences)) {
            Toast.makeText(this, "Add at least one class before activating.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        boolean hasGroupSpecificClasses = false;
        for (CustomTimetableStore.Entry entry : CustomTimetableStore.entries(preferences)) {
            if (!entry.group.isEmpty()) {
                hasGroupSpecificClasses = true;
                break;
            }
        }
        if (hasGroupSpecificClasses
                && "ALL".equalsIgnoreCase(CustomTimetableStore.selectedGroup(preferences))) {
            Toast.makeText(this, "Choose your student group before activating the timetable.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        try {
            java.time.ZoneId.of(timezone.isEmpty()
                    ? java.time.ZoneId.systemDefault().getId() : timezone);
            syncMetadata();
            CustomTimetableStore.setMetadata(preferences, institution,
                    programmeInput.getText().toString(), termInput.getText().toString(),
                    timezone.isEmpty() ? java.time.ZoneId.systemDefault().getId() : timezone,
                    collectGroups());
            preferences.edit().putString("college_id", CollegeCatalog.CUSTOM)
                    .remove("roll_number").remove("division").apply();
            NotificationScheduler.scheduleUpcoming(this);
            NextClassWidgetProvider.refreshAll(this);
            LiveStatusReceiver.updateNow(this);
            Toast.makeText(this, "Your custom timetable is now active.", Toast.LENGTH_LONG).show();
            setResult(RESULT_OK);
            finish();
        } catch (Exception error) {
            timezoneInput.setError("Use a valid time zone such as Asia/Kolkata.");
        }
    }

    private void syncMetadata() {
        String timezone = timezoneInput.getText().toString().trim();
        CustomTimetableStore.setMetadata(preferences,
                institutionInput.getText().toString(),
                programmeInput.getText().toString(),
                termInput.getText().toString(),
                timezone.isEmpty() ? java.time.ZoneId.systemDefault().getId() : timezone,
                collectGroups());
    }

    private List<String> collectGroups() {
        List<String> values = new ArrayList<>();
        String raw = groupsInput.getText().toString();
        for (String part : raw.split(",")) addGroup(values, part);
        for (CustomTimetableStore.Entry entry : CustomTimetableStore.entries(preferences)) {
            addGroup(values, entry.group);
        }
        return values;
    }

    private void addGroup(List<String> values, String raw) {
        String group = raw == null ? "" : raw.trim();
        if (group.isEmpty() || "ALL".equalsIgnoreCase(group)) return;
        for (String existing : values) if (existing.equalsIgnoreCase(group)) return;
        values.add(group);
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/pdf", "image/*", "text/csv", "text/plain",
                "text/tab-separated-values"
        });
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_IMPORT);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT || resultCode != RESULT_OK
                || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        String mime = getContentResolver().getType(uri);
        String name = displayName(uri).toLowerCase(Locale.ENGLISH);
        if ((mime != null && (mime.startsWith("text/") || mime.contains("csv")))
                || name.endsWith(".csv") || name.endsWith(".txt") || name.endsWith(".tsv")) {
            readTextFile(uri);
        } else if ("application/pdf".equals(mime) || name.endsWith(".pdf")) {
            readPdf(uri);
        } else if ((mime != null && mime.startsWith("image/"))
                || name.endsWith(".jpg") || name.endsWith(".jpeg")
                || name.endsWith(".png") || name.endsWith(".webp")) {
            readImage(uri);
        } else {
            Toast.makeText(this, "Supported formats: PDF, JPG, PNG, WEBP, CSV and TXT.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void readTextFile(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("Could not open the selected file.");
            byte[] buffer = new byte[8192];
            int count, total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_TEXT_BYTES) throw new IllegalStateException("File is larger than 1.5 MB.");
                output.write(buffer, 0, count);
            }
            handleExtractedText(new String(output.toByteArray(), StandardCharsets.UTF_8),
                    "CSV / text file");
        } catch (Exception error) {
            showError(error);
        }
    }

    private void readImage(Uri uri) {
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        try {
            recognizer.process(InputImage.fromFilePath(this, uri))
                    .addOnSuccessListener(this, result -> {
                        recognizer.close();
                        handleExtractedText(result.getText(), "Timetable image OCR");
                    })
                    .addOnFailureListener(this, error -> {
                        recognizer.close();
                        showError(error);
                    });
        } catch (Exception error) {
            recognizer.close();
            showError(error);
        }
    }

    private void readPdf(Uri uri) {
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        List<Bitmap> bitmaps = new ArrayList<>();
        try (ParcelFileDescriptor descriptor = getContentResolver().openFileDescriptor(uri, "r")) {
            if (descriptor == null) throw new IllegalStateException("Could not open the selected PDF.");
            PdfRenderer renderer = new PdfRenderer(descriptor);
            int pageCount = Math.min(renderer.getPageCount(), MAX_PDF_PAGES);
            List<Task<Text>> tasks = new ArrayList<>();

            for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
                PdfRenderer.Page page = renderer.openPage(pageIndex);
                int scale = Math.max(1, Math.min(2, 1400 / Math.max(1, page.getWidth())));
                Bitmap bitmap = Bitmap.createBitmap(
                        Math.max(1, page.getWidth() * scale),
                        Math.max(1, page.getHeight() * scale),
                        Bitmap.Config.ARGB_8888);
                Matrix matrix = new Matrix();
                matrix.setScale(scale, scale);
                page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                page.close();
                bitmaps.add(bitmap);
                tasks.add(recognizer.process(InputImage.fromBitmap(bitmap, 0)));
            }
            renderer.close();

            if (tasks.isEmpty()) throw new IllegalStateException("The PDF has no pages to read.");
            Tasks.whenAllSuccess(tasks).addOnSuccessListener(this, values -> {
                StringBuilder extracted = new StringBuilder();
                for (Object value : values) {
                    if (value instanceof Text) extracted.append(((Text) value).getText()).append("\n");
                }
                recycle(bitmaps);
                recognizer.close();
                handleExtractedText(extracted.toString(),
                        "PDF OCR (" + pageCount + " page(s) scanned)");
            }).addOnFailureListener(this, error -> {
                recycle(bitmaps);
                recognizer.close();
                showError(error);
            });
        } catch (Exception error) {
            recycle(bitmaps);
            recognizer.close();
            showError(error);
        }
    }

    private void recycle(List<Bitmap> bitmaps) {
        for (Bitmap bitmap : bitmaps) if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
        bitmaps.clear();
    }

    private void handleExtractedText(String source, String origin) {
        List<CustomTimetableImportParser.ParsedEntry> rows =
                CustomTimetableImportParser.parse(source);
        if (!rows.isEmpty()) {
            int added = 0;
            int rejected = 0;
            for (CustomTimetableImportParser.ParsedEntry row : rows) {
                TimetableData.Kind kind = parseKind(row.kind);
                CustomTimetableStore.Entry entry = new CustomTimetableStore.Entry(
                        "", row.day, row.start, row.end, row.subject, "",
                        row.teacher, row.room, row.group, kind);
                if (CustomTimetableStore.putEntry(preferences, entry).isEmpty()) added++;
                else rejected++;
            }
            syncMetadata();
            refreshGroups();
            renderEntries();
            NotificationScheduler.scheduleUpcoming(this);
            NextClassWidgetProvider.refreshAll(this);
            String message = added + " class row(s) imported.";
            if (rejected > 0) message += " " + rejected + " row(s) need correction.";
            message += " Review the entries below before using the timetable.";
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        } else {
            String preview = source == null ? "" : source.trim();
            if (preview.length() > 5500) preview = preview.substring(0, 5500) + "\n…";
            if (preview.isEmpty()) preview = "No readable text was detected.";
            new AlertDialog.Builder(this)
                    .setTitle(origin + " captured")
                    .setMessage("The file was read, but its table layout could not be mapped safely "
                            + "to day / start / end / subject. No classes were guessed. You can add "
                            + "the rows manually, or use a CSV with columns "
                            + "day,start,end,subject,teacher,room,group,type.\n\n"
                            + "Extracted text:\n" + preview)
                    .setPositiveButton("Add a class", (dialog, which) -> showEntryDialog(null))
                    .setNegativeButton("Close", null)
                    .show();
        }
    }

    private TimetableData.Kind parseKind(String raw) {
        if (raw == null || raw.trim().isEmpty()) return TimetableData.Kind.CLASS;
        String normalized = raw.trim().toUpperCase(Locale.ENGLISH).replace(' ', '_');
        try { return TimetableData.Kind.valueOf(normalized); }
        catch (Exception ignored) { return TimetableData.Kind.CLASS; }
    }

    private String displayName(Uri uri) {
        try (android.database.Cursor cursor = getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception ignored) {}
        return uri.getLastPathSegment() == null ? "" : uri.getLastPathSegment();
    }

    private void showError(Exception error) {
        String message = error.getLocalizedMessage();
        Toast.makeText(this, "Import failed: " +
                (message == null ? error.getClass().getSimpleName() : message),
                Toast.LENGTH_LONG).show();
    }

    private void showError(Throwable error) {
        String message = error.getLocalizedMessage();
        Toast.makeText(this, "Import failed: " +
                (message == null ? error.getClass().getSimpleName() : message),
                Toast.LENGTH_LONG).show();
    }

    private String entryDetails(CustomTimetableStore.Entry entry) {
        String value = entry.kind.name().replace('_', ' ');
        if (!entry.teacher.isEmpty()) value += " · " + entry.teacher;
        if (!entry.room.isEmpty()) value += " · " + entry.room;
        if (!entry.group.isEmpty()) value += " · " + entry.group;
        return value;
    }

    private Spinner spinner(List<String> values) {
        Spinner view = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        view.setAdapter(adapter);
        return view;
    }

    private EditText field(String hint) {
        EditText view = new EditText(this);
        view.setHint(hint);
        view.setSingleLine(true);
        view.setTextSize(14);
        view.setPadding(dp(12), dp(5), dp(12), dp(5));
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(50)));
        return view;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private TextView action(String value, boolean primary) {
        TextView view = label(value, 13, primary ? 0xFF09131E : 0xFFF5F8FC, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(10), dp(12), dp(10));
        view.setBackgroundColor(primary ? 0xFF8BF0BE : 0xFF1A2635);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private void section(String value) {
        TextView heading = label(value, 10, 0xFF8BF0BE, true);
        heading.setPadding(0, dp(19), 0, dp(7));
        content.addView(heading);
    }

    private LinearLayout card() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(dp(14), dp(12), dp(14), dp(12));
        view.setBackgroundColor(0xFF111A27);
        return view;
    }

    private void addTo(LinearLayout parent, View child) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(4), 0, dp(4));
        parent.addView(child, params);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private LinearLayout.LayoutParams sectionParams(int left, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(4), 0, dp(bottom));
        return params;
    }

    private String join(List<String> values) {
        return values == null ? "" : String.join(", ", values);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
