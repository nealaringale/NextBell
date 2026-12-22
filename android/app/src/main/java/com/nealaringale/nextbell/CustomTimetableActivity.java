package com.nealaringale.nextbell;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.mlkit.vision.documentscanner.GmsDocumentScanning;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanner;
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Locale;

/** One-upload timetable onboarding with an editable, validated AI draft. */
public final class CustomTimetableActivity extends ComponentActivity {
    private static final int REQUEST_IMPORT = 7421;
    private static final int MAX_TEXT_BYTES = 1500000;

    private SharedPreferences preferences;
    private LinearLayout content;
    private Spinner groupSpinner;
    private ActivityResultLauncher<IntentSenderRequest> documentScannerLauncher;
    private TextView scanButton;
    private TextView pickButton;
    private TextView connectionButton;
    private int appliedThemeIndex = -1;

    private int BACKGROUND, CARD, CARD_ALT, TEXT, MUTED, SUBTLE;
    private int ACCENT, ACCENT_BG, ACCENT_TEXT, BORDER, WARNING, DANGER;

    private static final int[][] TIMETABLE_THEMES = {
            // 0 · Slate (calm neutral dark)
            {0xFF0E1116, 0xFF151A22, 0xFF1D2430, 0xFF2A3342, 0xFFEEF2F6, 0xFF9AA6B8, 0xFF7CC4B8, 0xFF19302E, 0xFFA7B8D8},
            // 1 · Porcelain (calm warm editorial light)
            {0xFFF5F4F0, 0xFFFCFBF9, 0xFFEBE9E2, 0xFFDAD6CC, 0xFF1C2026, 0xFF5B626E, 0xFF2E5E7A, 0xFFE3ECF1, 0xFF4A786C},
            // 2 · Dusk (calm warm low-glare evening)
            {0xFF161311, 0xFF201B18, 0xFF2B2520, 0xFF3E352E, 0xFFF4EEE7, 0xFFB4A698, 0xFFDFB889, 0xFF362A1E, 0xFF9AB8A8}
    };

    private static final class ScanInsight {
        final String confidence;
        final String notes;
        ScanInsight(String confidence, String notes) {
            String value = confidence == null ? "" : confidence.trim().toUpperCase(Locale.ENGLISH);
            this.confidence = ("HIGH".equals(value) || "LOW".equals(value))
                    ? value : "MEDIUM";
            this.notes = notes == null ? "" : notes.trim();
        }
    }
    private EditText identifierInput;
    private TextView groupMatchStatus;
    private JSONArray draftGroupRules = new JSONArray();
    private TextView importStatus;
    private ProgressBar progress;
    private List<CustomTimetableStore.Entry> draftEntries = new ArrayList<>();
    private List<String> draftGroups = new ArrayList<>();
    private final Map<String, ScanInsight> draftInsights = new LinkedHashMap<>();
    private final List<String> draftWarnings = new ArrayList<>();
    private int draftSkippedRows = 0;
    private String scanSourceDescription = "";
    private int scannedPageCount = 0;
    private String draftInstitution = "";
    private String draftProgramme = "";
    private String draftTerm = "";
    private String draftTimezone = "";
    private String draftSource = "";
    private String draftSelectedGroup = "ALL";
    private String draftRotationAnchorMonday = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("nextbell_profile", MODE_PRIVATE);
        CustomTimetableStore.ensure(preferences);
        applySelectedTheme();
        documentScannerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> handleDocumentScanResult(result.getResultCode(), result.getData()));
        buildScreen();
    }

    @Override protected void onResume() {
        super.onResume();
        int selected = clampTheme(preferences == null ? 0 : preferences.getInt("theme", 0));
        if (selected != appliedThemeIndex) {
            applySelectedTheme();
            buildScreen();
        }
    }

    private int clampTheme(int value) {
        return Math.max(0, Math.min(TIMETABLE_THEMES.length - 1, value));
    }

    private boolean isLightPalette() {
        return appliedThemeIndex == 1;
    }

    private int[] resolveThemePalette() {
        return TIMETABLE_THEMES[clampTheme(appliedThemeIndex)];
    }

    private void applySelectedTheme() {
        appliedThemeIndex = clampTheme(preferences.getInt("theme", 0));
        int[] palette = resolveThemePalette();
        BACKGROUND = palette[0];
        CARD = palette[1];
        CARD_ALT = palette[2];
        BORDER = palette[3];
        TEXT = palette[4];
        MUTED = palette[5];
        ACCENT = palette[6];
        ACCENT_BG = palette[7];
        SUBTLE = blend(MUTED, BACKGROUND, 0.42f);
        ACCENT_TEXT = isLightPalette() ? Color.WHITE : BACKGROUND;
        WARNING = isLightPalette() ? 0xFF8A4B08 : 0xFFFFC47A;
        DANGER = isLightPalette() ? 0xFFB3261E : 0xFFFF8F87;
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            getWindow().getDecorView().setSystemUiVisibility(isLightPalette()
                    ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    : 0);
        }
    }

    private int blend(int from, int to, float amount) {
        float f = Math.max(0f, Math.min(1f, amount));
        return Color.rgb(
                Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * f),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * f),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f));
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipToPadding(false);
        content.setPadding(dp(20), dp(18), dp(20), dp(32));
        scroll.addView(content);
        setContentView(scroll);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("‹", 28, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setBackground(roundBackground(CARD, BORDER, 999));
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(42)));
        back.setOnClickListener(v -> finish());
        header.addView(back);
        TextView headerLabel = label("  YOUR SCHEDULE", 10, ACCENT, true);
        headerLabel.setLetterSpacing(0.10f);
        header.addView(headerLabel);
        content.addView(header);

        TextView title = label("Bring your timetable in.", 29, TEXT, true);
        title.setPadding(0, dp(25), 0, dp(6));
        content.addView(title);
        TextView subtitle = label(
                "A clear scan becomes an editable weekly schedule. Review every class before NextBell uses it.",
                12, MUTED, false);
        subtitle.setLineSpacing(dp(3), 1f);
        subtitle.setPadding(0, 0, 0, dp(20));
        content.addView(subtitle);

        LinearLayout uploadCard = card();
        TextView eyebrow = label("SMART IMPORT", 10, ACCENT, true);
        eyebrow.setLetterSpacing(0.10f);
        addTo(uploadCard, eyebrow);
        TextView explanation = label(
                "Use the camera for a clean multipage scan, or choose the original timetable file.",
                12, TEXT, false);
        explanation.setLineSpacing(dp(3), 1f);
        explanation.setPadding(0, dp(7), 0, dp(14));
        addTo(uploadCard, explanation);

        scanButton = action("Scan with camera", true);
        scanButton.setOnClickListener(v -> startDocumentScanner());
        addTo(uploadCard, scanButton);

        pickButton = action("Choose a file", false);
        pickButton.setOnClickListener(v -> pickFile());
        addTo(uploadCard, pickButton);

        connectionButton = action("Check Gemini connection", false);
        connectionButton.setOnClickListener(v -> testGeminiConnection());
        addTo(uploadCard, connectionButton);

        TextView scanTip = label(
                "AUTO CROP  ·  MULTIPAGE  ·  ON-DEVICE OCR  ·  GEMINI",
                9, MUTED, true);
        scanTip.setLetterSpacing(0.04f);
        scanTip.setPadding(0, dp(8), 0, dp(5));
        addTo(uploadCard, scanTip);

        progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        addTo(uploadCard, progress);
        importStatus = label("", 11, MUTED, false);
        importStatus.setPadding(0, dp(7), 0, 0);
        addTo(uploadCard, importStatus);
        content.addView(uploadCard, sectionParams(0, 14));

        LinearLayout formatCard = card();
        addTo(formatCard, label("SUPPORTED FILES", 9, ACCENT, true));
        TextView formats = label("PDF   JPG   PNG   WEBP   CSV   TXT   TSV", 11, TEXT, true);
        formats.setPadding(0, dp(6), 0, 0);
        addTo(formatCard, formats);
        content.addView(formatCard, sectionParams(0, 18));

        if (!draftEntries.isEmpty()) renderReview();
        else renderActiveTimetable();

        TextView manual = label("+  Add a class manually", 11, ACCENT, true);
        manual.setGravity(Gravity.CENTER);
        manual.setBackground(roundBackground(CARD, BORDER, 16));
        manual.setPadding(0, dp(15), 0, dp(15));
        manual.setOnClickListener(v -> {
            if (draftEntries.isEmpty()) showManualEntry(null);
            else showDraftEntryDialog(-1);
        });
        content.addView(manual);
    }

    private void renderReview() {
        section("REVIEW YOUR NEW TIMETABLE");
        LinearLayout review = card();
        TextView count = label(draftEntries.size() + " class slots detected", 18,
                TEXT, true);
        addTo(review, count);

        int dayCount = countDays(draftEntries);
        StringBuilder metaText = new StringBuilder();
        metaText.append(safe(draftInstitution, "College not identified"));
        if (!draftProgramme.isEmpty()) metaText.append("  ·  ").append(draftProgramme);
        metaText.append("  ·  ").append(dayCount).append(dayCount == 1 ? " day" : " days");
        if (!draftTerm.isEmpty()) metaText.append("  ·  ").append(draftTerm);
        TextView meta = label(metaText.toString(), 10, MUTED, false);
        meta.setPadding(0, dp(5), 0, dp(10));
        addTo(review, meta);

        if (!draftSource.isEmpty()) {
            String sourceLine = "SOURCE  ·  " + draftSource;
            if (scannedPageCount > 0) {
                sourceLine += "  ·  " + scannedPageCount
                        + (scannedPageCount == 1 ? " page" : " pages");
            }
            addTo(review, label(sourceLine, 9, SUBTLE, true));
        }

        int needsReview = 0;
        int highConfidence = 0;
        for (CustomTimetableStore.Entry entry : draftEntries) {
            ScanInsight insight = draftInsights.get(entry.id);
            if (insight == null) {
                needsReview++;
            } else if ("HIGH".equals(insight.confidence) && insight.notes.isEmpty()) {
                highConfidence++;
            } else {
                needsReview++;
            }
        }
        TextView confidenceSummary = label(
                highConfidence + " higher-confidence rows  ·  "
                        + needsReview + " rows to verify",
                10, needsReview > 0 ? WARNING : ACCENT, true);
        confidenceSummary.setPadding(0, dp(8), 0, dp(4));
        addTo(review, confidenceSummary);
        if (draftSkippedRows > 0) {
            TextView skipped = label(
                    draftSkippedRows + " row(s) could not be imported because a day, time or subject was unclear. Check these against the original before activating.",
                    10, WARNING, true);
            skipped.setPadding(0, dp(8), 0, dp(3));
            addTo(review, skipped);
            for (String warning : draftWarnings) {
                addTo(review, label("• " + warning, 9, MUTED, false));
            }
        }
        TextView reviewHelp = label(
                "AI confidence is a review hint, not a guarantee. Always compare the schedule with the original.",
                9, MUTED, false);
        addTo(review, reviewHelp);

        if (CustomTimetableStore.hasAlternatingWeekEntries(draftEntries)) {
            LinearLayout rotationCard = card();
            addTo(rotationCard, label("ALTERNATING WEEK SCHEDULE", 10, ACCENT, true));
            addTo(rotationCard, label(
                    "Week A and Week B repeat every seven days. Choose a calendar date that is definitely in Week A; NextBell anchors the rotation to that week’s Monday.",
                    10, MUTED, false));
            TextView anchor = action(
                    draftRotationAnchorMonday.isEmpty()
                            ? "CHOOSE A WEEK A DATE"
                            : "WEEK A STARTS  ·  " + draftRotationAnchorMonday,
                    !draftRotationAnchorMonday.isEmpty());
            anchor.setOnClickListener(v -> chooseRotationAnchor());
            addTo(rotationCard, anchor);
            addTo(review, rotationCard);
        }

        if (draftGroupRules.length() > 0) {
            TextView identifierTitle = label("YOUR ROLL NUMBER / PRN", 10, ACCENT, true);
            identifierTitle.setPadding(0, dp(8), 0, dp(4));
            addTo(review, identifierTitle);
            identifierInput = field("Enter your roll number or PRN");
            addTo(review, identifierInput);
            groupMatchStatus = label(
                    "NextBell will match this with the ranges printed in your timetable.",
                    10, MUTED, false);
            groupMatchStatus.setPadding(0, dp(3), 0, dp(6));
            addTo(review, groupMatchStatus);
            identifierInput.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence value, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable value) {
                    resolveStudentGroup(value == null ? "" : value.toString());
                }
            });
        }

        if (!draftGroups.isEmpty()) {
            TextView groupTitle = label(
                    draftGroupRules.length() > 0 ? "OR CHOOSE YOUR GROUP MANUALLY" : "WHICH GROUP ARE YOU IN?",
                    10, ACCENT, true);
            groupTitle.setPadding(0, dp(8), 0, dp(4));
            addTo(review, groupTitle);
            groupSpinner = new Spinner(this);
            List<String> options = new ArrayList<>();
            options.add("ALL");
            options.addAll(draftGroups);
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                    android.R.layout.simple_spinner_item, options);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            groupSpinner.setAdapter(adapter);
            // Preserve only the current draft's explicit selection when the review redraws.
            int selectedIndex = 0;
            for (int option = 0; option < options.size(); option++) {
                if (options.get(option).equalsIgnoreCase(draftSelectedGroup)) {
                    selectedIndex = option;
                    break;
                }
            }
            groupSpinner.setSelection(selectedIndex);
            groupSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> parent, View view,
                                                     int position, long id) {
                    Object selected = parent.getItemAtPosition(position);
                    draftSelectedGroup = selected == null ? "ALL" : selected.toString();
                }
                @Override public void onNothingSelected(AdapterView<?> parent) {
                    draftSelectedGroup = "ALL";
                }
            });
            addTo(review, groupSpinner);
        }

        TextView listTitle = label("CLASSES FOUND", 10, ACCENT, true);
        listTitle.setPadding(0, dp(13), 0, dp(6));
        addTo(review, listTitle);
        for (String day : CustomTimetableStore.DAYS) {
            List<CustomTimetableStore.Entry> dayEntries = new ArrayList<>();
            for (CustomTimetableStore.Entry entry : draftEntries) {
                if (day.equals(entry.day)) dayEntries.add(entry);
            }
            if (dayEntries.isEmpty()) continue;
            TextView dayTitle = label(day.toUpperCase(Locale.ENGLISH), 9,
                    ACCENT, true);
            dayTitle.setPadding(0, dp(8), 0, dp(3));
            addTo(review, dayTitle);
            for (CustomTimetableStore.Entry entry : dayEntries) {
                String line = entry.start + "–" + entry.end + "   " + entry.subject;
                if (!entry.code.isEmpty()) line += "  ·  " + entry.code;
                String detail = detail(entry);
                if (!detail.isEmpty()) line += "   (" + detail + ")";
                if (!"WEEKLY".equals(entry.recurrence)) {
                    line += "   ·   " + entry.recurrence.replace('_', ' ').toLowerCase(Locale.ENGLISH);
                }
                LinearLayout entryCard = new LinearLayout(this);
                entryCard.setOrientation(LinearLayout.VERTICAL);
                entryCard.setPadding(dp(10), dp(8), dp(10), dp(8));
                entryCard.setBackground(roundBackground(CARD_ALT, BORDER, 14));

                LinearLayout entryRow = new LinearLayout(this);
                entryRow.setGravity(Gravity.CENTER_VERTICAL);
                TextView row = label(line, 10, TEXT, true);
                row.setMaxLines(3);
                row.setPadding(dp(2), dp(5), dp(5), dp(5));
                entryRow.addView(row, new LinearLayout.LayoutParams(0, -2, 1f));
                ScanInsight insight = draftInsights.get(entry.id);
                if (insight != null) {
                    String confidenceLabel = "HIGH".equals(insight.confidence)
                            ? "HIGH CONFIDENCE" : "LOW".equals(insight.confidence)
                            ? "CHECK THIS ROW" : "VERIFY THIS ROW";
                    int confidenceColor = "HIGH".equals(insight.confidence)
                            && insight.notes.isEmpty() ? ACCENT : WARNING;
                    String noteText = insight.notes.isEmpty()
                            ? confidenceLabel : confidenceLabel + "  ·  " + insight.notes;
                    TextView note = label(noteText, 9, confidenceColor, true);
                    note.setPadding(dp(2), dp(2), dp(3), dp(5));
                    addTo(entryCard, note);
                }
                TextView edit = label("EDIT", 9, ACCENT, true);
                edit.setGravity(Gravity.CENTER);
                edit.setPadding(dp(8), dp(7), dp(4), dp(7));
                edit.setOnClickListener(v -> showDraftEntryDialog(draftEntries.indexOf(entry)));
                entryRow.addView(edit);

                TextView remove = label("REMOVE", 9, DANGER, true);
                remove.setGravity(Gravity.CENTER);
                remove.setPadding(dp(8), dp(7), dp(2), dp(7));
                remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                        .setTitle("Remove detected class?")
                        .setMessage(entry.day + " · " + entry.start + "–" + entry.end
                                + " · " + entry.subject)
                        .setNegativeButton("Keep", null)
                        .setPositiveButton("Remove", (dialog, which) -> {
                            draftEntries.remove(entry);
                            draftInsights.remove(entry.id);
                            draftGroups.clear();
                            for (int ruleIndex = 0; ruleIndex < draftGroupRules.length(); ruleIndex++) {
                                JSONObject rule = draftGroupRules.optJSONObject(ruleIndex);
                                if (rule != null) addGroup(draftGroups,
                                        rule.optString("label", rule.optString("id", "")));
                            }
                            for (CustomTimetableStore.Entry remaining : draftEntries) {
                                addGroup(draftGroups, remaining.group);
                            }
                            draftSelectedGroup = "ALL";
                            buildScreen();
                        }).show());
                entryRow.addView(remove);
                addTo(entryCard, entryRow);
                addTo(review, entryCard);
            }
        }

        TextView info = label(
                "Check the classes and group before activating. Unknown rooms or teachers stay blank instead of being guessed.",
                10, MUTED, false);
        info.setPadding(0, dp(12), 0, dp(10));
        addTo(review, info);

        TextView activate = action("Use this timetable", true);
        activate.setOnClickListener(v -> activateDraft());
        addTo(review, activate);
        TextView discard = label("Discard and upload another file", 10,
                MUTED, true);
        discard.setGravity(Gravity.CENTER);
        discard.setPadding(0, dp(12), 0, dp(4));
        discard.setOnClickListener(v -> {
            draftEntries.clear();
            draftGroups.clear();
            draftInsights.clear();
            draftWarnings.clear();
            draftSkippedRows = 0;
            draftSelectedGroup = "ALL";
            draftGroupRules = new JSONArray();
            draftSelectedGroup = "ALL";
            draftRotationAnchorMonday = "";
            buildScreen();
        });
        addTo(review, discard);
        content.addView(review, sectionParams(0, 12));
    }

    private void renderActiveTimetable() {
        List<CustomTimetableStore.Entry> entries = CustomTimetableStore.entries(preferences);
        if (entries.isEmpty()) {
            TextView hint = label("Your weekly schedule will appear here after the first import.",
                    10, SUBTLE, false);
            content.addView(hint);
            return;
        }

        boolean active = CollegeCatalog.CUSTOM.equals(CollegeCatalog.normalize(
                preferences.getString("college_id", CollegeCatalog.NMIET)));
        section(active ? "ACTIVE IMPORTED TIMETABLE" : "SAVED IMPORTED TIMETABLE");
        LinearLayout current = card();
        addTo(current, label(CustomTimetableStore.institution(preferences), 16,
                TEXT, true));
        addTo(current, label(entries.size() + " saved class slots  ·  "
                + CustomTimetableStore.groupLabel(preferences), 10, MUTED, false));

        if (active) {
            TextView restore = action("USE MY COLLEGE TIMETABLE", false);
            restore.setOnClickListener(v -> confirmSwitchToCollegeTimetable());
            addTo(current, restore);
        } else {
            TextView activate = action("USE THIS IMPORTED TIMETABLE", true);
            activate.setOnClickListener(v -> activateSavedTimetable());
            addTo(current, activate);
        }

        TextView replace = action("Replace with a new upload", false);
        replace.setOnClickListener(v -> pickFile());
        addTo(current, replace);
        content.addView(current, sectionParams(0, 12));

        section("SAVED CLASSES");
        for (String day : CustomTimetableStore.DAYS) {
            for (CustomTimetableStore.Entry entry : entries) {
                if (!day.equals(entry.day)) continue;
                LinearLayout row = card();
                addTo(row, label(entry.start + "–" + entry.end + "   " + entry.subject,
                        12, TEXT, true));
                String details = detail(entry);
                if (!details.isEmpty()) addTo(row, label(details, 9, MUTED, false));
                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                TextView edit = label("EDIT", 9, ACCENT, true);
                edit.setPadding(dp(8), dp(7), dp(8), dp(7));
                edit.setOnClickListener(v -> showManualEntry(entry));
                actions.addView(edit);
                TextView remove = label("DELETE", 9, DANGER, true);
                remove.setPadding(dp(8), dp(7), 0, dp(7));
                remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                        .setTitle("Delete this timetable class?")
                        .setMessage(entry.day + " · " + entry.start + "–" + entry.end
                                + " · " + entry.subject)
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (dialog, which) -> {
                            CustomTimetableStore.removeEntry(preferences, entry.id);
                            String selected = CustomTimetableStore.selectedGroup(preferences);
                            if (!"ALL".equalsIgnoreCase(selected)) {
                                boolean selectedGroupStillExists = false;
                                for (CustomTimetableStore.Entry remaining
                                        : CustomTimetableStore.entries(preferences)) {
                                    if (selected.equalsIgnoreCase(remaining.group)) {
                                        selectedGroupStillExists = true;
                                        break;
                                    }
                                }
                                if (!selectedGroupStillExists) {
                                    CustomTimetableStore.setSelectedGroup(preferences, "ALL");
                                }
                            }
                            refreshScheduleConsumers();
                            buildScreen();
                        }).show());
                actions.addView(remove);
                addTo(row, actions);
                content.addView(row, sectionParams(0, 5));
            }
        }
    }

    private void startDocumentScanner() {
        GmsDocumentScannerOptions options = new GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(8)
                .setResultFormats(
                        GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                        GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build();

        GmsDocumentScanner scanner = GmsDocumentScanning.getClient(options);
        setLoading(true, "Opening the document scanner…");
        scanner.getStartScanIntent(this)
                .addOnSuccessListener(intentSender -> {
                    setLoading(false, "Capture each timetable page, then check the crop.");
                    documentScannerLauncher.launch(
                            new IntentSenderRequest.Builder(intentSender).build());
                })
                .addOnFailureListener(error -> {
                    setLoading(false, "");
                    showStatus("The scanner could not start on this device. You can still import the original PDF or photo.");
                    Toast.makeText(this, "Document scanner unavailable: "
                            + error.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
                });
    }

    private void handleDocumentScanResult(int resultCode, Intent data) {
        setLoading(false, "");
        if (resultCode != Activity.RESULT_OK || data == null) {
            showStatus("Camera scan cancelled. Your active timetable is unchanged.");
            return;
        }

        GmsDocumentScanningResult scanResult =
                GmsDocumentScanningResult.fromActivityResultIntent(data);
        if (scanResult == null) {
            showStatus("The scanner did not return a readable scan. Try again or choose the original file.");
            return;
        }

        List<Uri> pageUris = new ArrayList<>();
        List<GmsDocumentScanningResult.Page> pages = scanResult.getPages();
        if (pages != null) {
            for (GmsDocumentScanningResult.Page page : pages) {
                if (page != null && page.getImageUri() != null) {
                    pageUris.add(page.getImageUri());
                }
            }
        }

        GmsDocumentScanningResult.Pdf pdf = scanResult.getPdf();
        if (pdf != null && pdf.getUri() != null) {
            int pageCount = pdf.getPageCount() > 0 ? pdf.getPageCount() : pageUris.size();
            pageCount = Math.max(1, pageCount);
            String summary = "Camera scan · " + pageCount
                    + (pageCount == 1 ? " page" : " pages")
                    + " · corrected and cleaned";
            importWithAi(pdf.getUri(), "application/pdf", pageUris, summary, pageCount);
        } else if (!pageUris.isEmpty()) {
            String summary = "Camera scan · 1 page · corrected and cleaned";
            importWithAi(pageUris.get(0), "image/jpeg",
                    Collections.singletonList(pageUris.get(0)), summary, 1);
        } else {
            showStatus("The scanner did not return a readable PDF or image. Try again or choose the original file.");
        }
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/pdf", "image/jpeg", "image/png", "image/webp",
                "text/csv", "text/plain", "text/tab-separated-values"
        });
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_IMPORT);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT || resultCode != RESULT_OK
                || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // Some document providers grant temporary read permission only.
        }
        String mime = getContentResolver().getType(uri);
        String name = displayName(uri).toLowerCase(Locale.ENGLISH);
        if ((mime != null && (mime.startsWith("text/") || mime.contains("csv")))
                || name.endsWith(".csv") || name.endsWith(".txt") || name.endsWith(".tsv")) {
            importText(uri);
            return;
        }
        String supportedAiMime = TimetableAiExtractor.resolveSupportedMime(this, uri, mime);
        if (!supportedAiMime.isEmpty()) {
            importWithAi(uri, supportedAiMime);
        } else {
            showStatus("Unsupported file format. Choose a PDF, JPG, PNG, WEBP, CSV, TSV, or TXT timetable.");
        }
    }

    private void testGeminiConnection() {
        setLoading(true, "Checking the secure Gemini connection…");
        TimetableAiExtractor.testConnection(this,
                new TimetableAiExtractor.ConnectionCallback() {
            @Override public void onSuccess(String modelId) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false, "Gemini is connected. " + modelId + " is ready to read your timetable.");
                if (importStatus != null) importStatus.setTextColor(ACCENT);
            }
            @Override public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false, "");
                showStatus(message);
            }
        });
    }

    private void importWithAi(Uri uri, String mime) {
        List<Uri> ocrPages = mime != null && mime.startsWith("image/")
                ? Collections.singletonList(uri) : Collections.emptyList();
        importWithAi(uri, mime, ocrPages, displayName(uri), ocrPages.size());
    }

    private void importWithAi(Uri uri, String mime, List<Uri> ocrPages,
                              String sourceSummary, int pageCount) {
        scanSourceDescription = sourceSummary == null ? "Imported timetable" : sourceSummary;
        scannedPageCount = Math.max(0, pageCount);
        setLoading(true, "Checking page text and table positions on this device…");

        // ML Kit reads text and approximate cell positions locally. Gemini still receives
        // the original full PDF/image and must visually verify every OCR hint.
        Uri pdfForOcr = "application/pdf".equals(mime) && (ocrPages == null || ocrPages.isEmpty())
                ? uri : null;
        TimetableOcrPreflight.extractWithStatus(this, ocrPages, pdfForOcr, ocrResult -> {
            if (isFinishing() || isDestroyed()) return;
            if (scannedPageCount == 0 && ocrResult.pagesAttempted > 0) {
                scannedPageCount = ocrResult.pagesAttempted;
            }
            String ocrStatus;
            if (ocrResult.pagesRead > 0) {
                ocrStatus = ocrResult.pagesRead + " page(s) pre-read on device. Gemini is checking the original layout…";
            } else if (ocrResult.ocrFailed) {
                ocrStatus = "On-device OCR unavailable; Gemini is reading the original document directly…";
            } else {
                ocrStatus = "Reading the original timetable and reconstructing its grid with Gemini…";
            }
            setLoading(true, ocrStatus);
            TimetableAiExtractor.extract(this, uri, mime, ocrResult.positionedTextHints,
                    new TimetableAiExtractor.Callback() {
                @Override public void onSuccess(JSONObject result) {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false, "");
                    try {
                        buildDraft(result);
                        if (draftEntries.isEmpty()) {
                            String detail = draftWarnings.isEmpty()
                                    ? "Gemini did not return any usable day/time/subject rows."
                                    : draftWarnings.get(0);
                            showStatus("No usable classes were found. " + detail
                                    + " Try the original PDF or a sharper scan.");
                            return;
                        }
                        buildScreen();
                    } catch (Exception error) {
                        showStatus("I couldn't validate the timetable. Try a clearer image or PDF.");
                    }
                }
                @Override public void onError(String message) {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false, "");
                    showStatus(message);
                }
            });
        });
    }

    private void buildDraft(JSONObject result) {
        draftEntries.clear();
        draftGroups.clear();
        draftInsights.clear();
        draftWarnings.clear();
        draftSkippedRows = 0;
        draftSelectedGroup = "ALL";
        draftGroupRules = result.optJSONArray("groupRules") == null
                ? new JSONArray() : result.optJSONArray("groupRules");
        draftInstitution = firstNonBlank(result, "institution", "college", "university");
        draftProgramme = firstNonBlank(result, "programme", "program", "branch", "course");
        draftTerm = firstNonBlank(result, "term", "semester", "academicYear");
        draftTimezone = firstNonBlank(result, "timezone", "timeZone");
        draftRotationAnchorMonday = normalizeMonday(
                firstNonBlank(result, "rotationAnchorMonday", "weekARotationStart"));
        draftSource = scanSourceDescription.isEmpty()
                ? firstNonBlank(result, "source") : scanSourceDescription;

        JSONArray groups = result.optJSONArray("groups");
        if (groups != null) for (int i = 0; i < groups.length(); i++) {
            addGroup(draftGroups, groups.optString(i, ""));
        }

        for (int i = 0; i < draftGroupRules.length(); i++) {
            JSONObject rule = draftGroupRules.optJSONObject(i);
            if (rule != null) addGroup(draftGroups,
                    firstNonBlank(rule, "label", "id", "group", "batch"));
        }

        JSONArray rows = firstArray(result, "entries", "classes", "schedule");
        if (rows == null) {
            draftWarnings.add("Gemini did not return a timetable entries list.");
            return;
        }

        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) {
                recordSkippedRow("Row " + (i + 1) + " was not a readable class object.");
                continue;
            }

            String rawDay = firstNonBlank(row, "day", "weekday", "dayOfWeek");
            String day = CustomTimetableStore.normalizeDay(rawDay);
            String rawStart = firstNonBlank(row, "start", "startTime", "from", "begin");
            String rawEnd = firstNonBlank(row, "end", "endTime", "to", "finish");
            String start = CustomTimetableStore.normalizeTime(rawStart);
            String end = CustomTimetableStore.normalizeTime(rawEnd);
            String subject = firstNonBlank(row,
                    "subject", "subjectName", "course", "courseName", "activity", "name").trim();

            String reason = "";
            if (day.isEmpty()) reason = "day is missing or unclear";
            else if (!validTimeRange(start, end)) reason = "start/end time is missing or invalid";
            else if (subject.isEmpty()) reason = "subject/activity name is missing";
            if (!reason.isEmpty()) {
                recordSkippedRow("Row " + (i + 1) + ": " + reason + ".");
                continue;
            }

            String code = firstNonBlank(row, "courseCode", "subjectCode", "code");
            String group = firstNonBlank(row, "group", "batch", "division", "section");
            TimetableData.Kind kind = parseKind(firstNonBlank(row, "kind", "type", "sessionType"));
            String recurrence = firstNonBlank(row, "recurrence", "weekPattern", "week");
            CustomTimetableStore.Entry entry = new CustomTimetableStore.Entry(
                    "", day, start, end, subject, code,
                    firstNonBlank(row, "teacher", "faculty", "instructor"),
                    firstNonBlank(row, "room", "venue", "location"),
                    group, kind, recurrence.isEmpty() ? "WEEKLY" : recurrence);
            if (CustomTimetableStore.validate(entry).isEmpty()
                    && !containsDuplicateEntry(entry)) {
                draftEntries.add(entry);
                addGroup(draftGroups, entry.group);
                draftInsights.put(entry.id, new ScanInsight(
                        firstNonBlank(row, "confidence", "confidenceLevel"),
                        firstNonBlank(row, "notes", "extractionNotes")));
            } else if (!CustomTimetableStore.validate(entry).isEmpty()) {
                recordSkippedRow("Row " + (i + 1) + ": " + CustomTimetableStore.validate(entry));
            }
        }

        draftEntries.sort((a, b) -> {
            int dayCompare = Integer.compare(
                    Arrays.asList(CustomTimetableStore.DAYS).indexOf(a.day),
                    Arrays.asList(CustomTimetableStore.DAYS).indexOf(b.day));
            return dayCompare != 0 ? dayCompare : a.start.compareTo(b.start);
        });
        if (draftEntries.isEmpty() && draftSkippedRows == 0) {
            draftWarnings.add("No scheduled classes were detected. Make sure the timetable grid is visible.");
        }
    }

    private void recordSkippedRow(String message) {
        draftSkippedRows++;
        if (draftWarnings.size() < 5) draftWarnings.add(message);
    }

    private static JSONArray firstArray(JSONObject object, String... keys) {
        if (object == null || keys == null) return null;
        for (String key : keys) {
            JSONArray array = object.optJSONArray(key);
            if (array != null) return array;
        }
        return null;
    }

    private static String firstNonBlank(JSONObject object, String... keys) {
        if (object == null || keys == null) return "";
        for (String key : keys) {
            Object value = object.opt(key);
            if (value == null || value == JSONObject.NULL) continue;
            String text = String.valueOf(value).trim();
            if (!text.isEmpty() && !"null".equalsIgnoreCase(text)) return text;
        }
        return "";
    }

    private boolean containsDuplicateEntry(CustomTimetableStore.Entry candidate) {
        for (CustomTimetableStore.Entry current : draftEntries) {
            if (current.id.equals(candidate.id)) continue;
            if (current.day.equals(candidate.day)
                    && current.start.equals(candidate.start)
                    && current.end.equals(candidate.end)
                    && current.subject.equalsIgnoreCase(candidate.subject)
                    && current.code.equalsIgnoreCase(candidate.code)
                    && current.teacher.equalsIgnoreCase(candidate.teacher)
                    && current.room.equalsIgnoreCase(candidate.room)
                    && current.group.equalsIgnoreCase(candidate.group)
                    && current.kind == candidate.kind
                    && current.recurrence.equals(candidate.recurrence)) {
                return true;
            }
        }
        return false;
    }

    private void importText(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("Could not open the selected file.");
            byte[] buffer = new byte[8192];
            int count, total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_TEXT_BYTES) throw new IllegalStateException("The text file is larger than 1.5 MB.");
                output.write(buffer, 0, count);
            }
            List<CustomTimetableImportParser.ParsedEntry> parsed =
                    CustomTimetableImportParser.parse(new String(output.toByteArray(), StandardCharsets.UTF_8));
            draftEntries.clear();
            draftGroups.clear();
            draftInsights.clear();
            draftGroupRules = new JSONArray();
            for (CustomTimetableImportParser.ParsedEntry item : parsed) {
                CustomTimetableStore.Entry entry = new CustomTimetableStore.Entry(
                        "", item.day, item.start, item.end, item.subject, "",
                        item.teacher, item.room, item.group, parseKind(item.kind),
                        item.recurrence);
                if (CustomTimetableStore.validate(entry).isEmpty()
                        && !containsDuplicateEntry(entry)) {
                    draftEntries.add(entry);
                    addGroup(draftGroups, entry.group);
                    draftInsights.put(entry.id, new ScanInsight(
                            "MEDIUM", "Parsed from CSV/TXT. Check the source row."));
                }
            }
            draftInstitution = CustomTimetableStore.institution(preferences);
            draftProgramme = CustomTimetableStore.programme(preferences);
            draftTerm = CustomTimetableStore.term(preferences);
            draftTimezone = CustomTimetableStore.zone(preferences).getId();
            draftRotationAnchorMonday = "";
            draftSource = displayName(uri);
            scanSourceDescription = draftSource;
            scannedPageCount = 0;
            if (draftEntries.isEmpty()) {
                showStatus("This CSV/TXT doesn't contain rows with day, start, end and subject columns.");
                return;
            }
            buildScreen();
        } catch (Exception error) {
            showStatus(error.getMessage() == null ? "Could not read that file." : error.getMessage());
        }
    }

    private String normalizeMonday(String dateValue) {
        if (dateValue == null || dateValue.trim().isEmpty()) return "";
        try {
            return java.time.LocalDate.parse(dateValue.trim())
                    .with(java.time.temporal.TemporalAdjusters.previousOrSame(
                            java.time.DayOfWeek.MONDAY)).toString();
        } catch (Exception ignored) {
            return "";
        }
    }

    private void chooseRotationAnchor() {
        java.time.LocalDate initial;
        try {
            initial = draftRotationAnchorMonday.isEmpty()
                    ? java.time.LocalDate.now()
                    : java.time.LocalDate.parse(draftRotationAnchorMonday);
        } catch (Exception ignored) {
            initial = java.time.LocalDate.now();
        }
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, day) -> {
                    java.time.LocalDate selected = java.time.LocalDate.of(year, month + 1, day);
                    draftRotationAnchorMonday = normalizeMonday(selected.toString());
                    buildScreen();
                },
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        picker.setTitle("Choose a date in Week A");
        picker.show();
    }

    private void resolveStudentGroup(String identifier) {
        String matched = CustomTimetableStore.matchGroup(draftGroupRules, identifier);
        if (matched.isEmpty()) {
            // A non-matching PRN must never erase a group the student selected manually.
            if (draftSelectedGroup == null || draftSelectedGroup.trim().isEmpty()) {
                draftSelectedGroup = "ALL";
            }
            if (groupMatchStatus != null) {
                groupMatchStatus.setText(identifier == null || identifier.trim().isEmpty()
                        ? "Enter your roll number or PRN to detect your group, or choose it manually."
                        : "No printed range matched. Your current manual group selection is unchanged.");
                groupMatchStatus.setTextColor(WARNING);
            }
            return;
        }
        // Keep this selection inside the pending draft. Persist it only on activation.
        if (groupSpinner != null && groupSpinner.getAdapter() != null) {
            for (int i = 0; i < groupSpinner.getAdapter().getCount(); i++) {
                if (matched.equalsIgnoreCase(groupSpinner.getAdapter().getItem(i).toString())) {
                    groupSpinner.setSelection(i);
                    break;
                }
            }
        }
        draftSelectedGroup = matched;
        if (groupMatchStatus != null) {
            groupMatchStatus.setText("Matched automatically: " + matched);
            groupMatchStatus.setTextColor(ACCENT);
        }
    }

    private void activateDraft() {
        // TextWatcher already resolved a valid PRN as the student typed it.
        // Do not overwrite a manual group choice when the entered identifier is unknown.
        if (draftEntries.isEmpty()) {
            showStatus("No complete classes are ready to activate.");
            return;
        }
        if (CustomTimetableStore.hasAlternatingWeekEntries(draftEntries)
                && draftRotationAnchorMonday.isEmpty()) {
            showStatus("Choose a known Week A date before activating this alternating timetable.");
            chooseRotationAnchor();
            return;
        }
        boolean groupSpecific = false;
        for (CustomTimetableStore.Entry entry : draftEntries) {
            if (!entry.group.isEmpty()) { groupSpecific = true; break; }
        }
        if (groupSpecific && (groupSpinner == null
                || groupSpinner.getSelectedItem() == null
                || "ALL".equalsIgnoreCase(groupSpinner.getSelectedItem().toString()))) {
            List<String> options = new ArrayList<>(draftGroups);
            new AlertDialog.Builder(this)
                    .setTitle("Choose your group")
                    .setMessage("This timetable contains subgroup-specific practicals. Which group should NextBell use?")
                    .setItems(options.toArray(new String[0]), (dialog, which) -> {
                        draftSelectedGroup = options.get(which);
                        saveAndActivate();
                    }).setNegativeButton("Cancel", null).show();
            return;
        }
        if (groupSpinner != null && groupSpinner.getSelectedItem() != null) {
            draftSelectedGroup = groupSpinner.getSelectedItem().toString();
        } else if (draftSelectedGroup == null || draftSelectedGroup.trim().isEmpty()) {
            draftSelectedGroup = "ALL";
        }
        saveAndActivate();
    }

    private void saveAndActivate() {
        String timezone = draftTimezone.trim().isEmpty()
                ? ZoneId.systemDefault().getId() : draftTimezone.trim();
        try { ZoneId.of(timezone); }
        catch (Exception error) { timezone = ZoneId.systemDefault().getId(); }

        List<String> allGroups = new ArrayList<>(draftGroups);
        for (CustomTimetableStore.Entry entry : draftEntries) addGroup(allGroups, entry.group);
        String institution = draftInstitution.trim().isEmpty()
                ? "My college" : draftInstitution.trim();
        String error = CustomTimetableStore.replaceEntries(preferences, draftEntries);
        if (!error.isEmpty()) {
            showStatus(error);
            new AlertDialog.Builder(this)
                    .setTitle("Check overlapping classes")
                    .setMessage(error + "\n\nEdit or remove the conflicting row above before activating.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        CustomTimetableStore.setMetadata(preferences, institution, draftProgramme,
                draftTerm, timezone, allGroups);
        CustomTimetableStore.setGroupRules(preferences, draftGroupRules);
        CustomTimetableStore.setSelectedGroup(preferences, draftSelectedGroup);
        CustomTimetableStore.setRotationAnchorMonday(preferences,
                CustomTimetableStore.hasAlternatingWeekEntries(draftEntries)
                        ? draftRotationAnchorMonday : "");
        // Preserve the previously selected built-in college so the student can switch
        // back later without losing their profile or the imported timetable.
        String currentCollege = CollegeCatalog.normalize(
                preferences.getString("college_id", CollegeCatalog.NMIET));
        SharedPreferences.Editor activation = preferences.edit();
        if (!CollegeCatalog.CUSTOM.equals(currentCollege)) {
            activation.putString("custom_timetable_previous_college_id", currentCollege);
        }
        activation.putString("college_id", CollegeCatalog.CUSTOM).apply();
        NotificationScheduler.scheduleUpcoming(this);
        NextClassWidgetProvider.refreshAll(this);
        LiveStatusReceiver.updateNow(this);
        draftEntries.clear();
        draftGroups.clear();
        draftInsights.clear();
        draftWarnings.clear();
        draftSkippedRows = 0;
        draftGroupRules = new JSONArray();
        draftSelectedGroup = "ALL";
        Toast.makeText(this, "Your timetable is ready. NextBell has updated your schedule.",
                Toast.LENGTH_LONG).show();
        setResult(RESULT_OK);
        if (getIntent().getBooleanExtra("from_onboarding", false)) {
            finish();
            return;
        }
        buildScreen();
    }

    /** Edit the pending import only. The active timetable is not changed until activation. */
    private void showDraftEntryDialog(int index) {
        CustomTimetableStore.Entry old = index >= 0 && index < draftEntries.size()
                ? draftEntries.get(index) : null;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(4));

        Spinner day = spinner(Arrays.asList(CustomTimetableStore.DAYS));
        List<String> kinds = new ArrayList<>();
        for (TimetableData.Kind value : TimetableData.Kind.values()) kinds.add(value.name());
        Spinner kind = spinner(kinds);
        List<String> recurrenceValues = Arrays.asList(
                "WEEKLY", "WEEK_A", "WEEK_B",
                "FIRST_AND_THIRD_SATURDAY", "SECOND_AND_FOURTH_SATURDAY");
        Spinner recurrence = spinner(recurrenceValues);

        EditText subject = field("Subject / activity");
        EditText code = field("Course code (optional)");
        EditText start = field("Start time, e.g. 09:00");
        EditText end = field("End time, e.g. 10:00");
        EditText teacher = field("Teacher (optional)");
        EditText room = field("Room (optional)");
        EditText group = field("Group / batch (optional)");

        if (old != null) {
            day.setSelection(Math.max(0,
                    Arrays.asList(CustomTimetableStore.DAYS).indexOf(old.day)));
            kind.setSelection(Math.max(0, kinds.indexOf(old.kind.name())));
            recurrence.setSelection(Math.max(0, recurrenceValues.indexOf(old.recurrence)));
            subject.setText(old.subject);
            code.setText(old.code);
            start.setText(old.start);
            end.setText(old.end);
            teacher.setText(old.teacher);
            room.setText(old.room);
            group.setText(old.group);
        } else {
            start.setText("09:00");
            end.setText("10:00");
            kind.setSelection(Math.max(0, kinds.indexOf(TimetableData.Kind.CLASS.name())));
            recurrence.setSelection(0);
        }

        addTo(form, label("DAY", 10, MUTED, true));
        addTo(form, day);
        addTo(form, label("CLASS TYPE", 10, MUTED, true));
        addTo(form, kind);
        addTo(form, label("RECURRENCE", 10, MUTED, true));
        addTo(form, recurrence);
        addTo(form, subject);
        addTo(form, code);
        addTo(form, start);
        addTo(form, end);
        addTo(form, teacher);
        addTo(form, room);
        addTo(form, group);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(old == null ? "Add to timetable draft" : "Edit detected class")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();
        dialog.setOnShowListener(ignored ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    TimetableData.Kind selectedKind;
                    try {
                        selectedKind = TimetableData.Kind.valueOf(kind.getSelectedItem().toString());
                    } catch (Exception error) {
                        selectedKind = TimetableData.Kind.CLASS;
                    }
                    String selectedRecurrence = recurrence.getSelectedItem() == null
                            ? "WEEKLY" : recurrence.getSelectedItem().toString();
                    CustomTimetableStore.Entry edited = new CustomTimetableStore.Entry(
                            old == null ? "" : old.id,
                            day.getSelectedItem().toString(),
                            start.getText().toString(),
                            end.getText().toString(),
                            subject.getText().toString(),
                            code.getText().toString(),
                            teacher.getText().toString(),
                            room.getText().toString(),
                            group.getText().toString(),
                            selectedKind,
                            selectedRecurrence
                    );
                    String error = CustomTimetableStore.validate(edited);
                    if (!error.isEmpty()) {
                        Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (containsDuplicateEntry(edited)) {
                        Toast.makeText(this, "That class is already in the draft.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (index >= 0 && index < draftEntries.size()) {
                        draftEntries.set(index, edited);
                    } else {
                        draftEntries.add(edited);
                    }
                    addGroup(draftGroups, edited.group);
                    draftEntries.sort((a, b) -> {
                        int dayOrder = Integer.compare(
                                Arrays.asList(CustomTimetableStore.DAYS).indexOf(a.day),
                                Arrays.asList(CustomTimetableStore.DAYS).indexOf(b.day));
                        return dayOrder != 0 ? dayOrder : a.start.compareTo(b.start);
                    });
                    String scheduleError = CustomTimetableStore.validateSchedule(draftEntries);
                    if (!scheduleError.isEmpty()) {
                        // Restore by identity so sorting cannot replace the wrong draft row.
                        draftEntries.remove(edited);
                        if (old != null) draftEntries.add(old);
                        draftEntries.sort((a, b) -> {
                            int dayOrder = Integer.compare(
                                    Arrays.asList(CustomTimetableStore.DAYS).indexOf(a.day),
                                    Arrays.asList(CustomTimetableStore.DAYS).indexOf(b.day));
                            return dayOrder != 0 ? dayOrder : a.start.compareTo(b.start);
                        });
                        Toast.makeText(this, scheduleError, Toast.LENGTH_LONG).show();
                        return;
                    }
                    draftInsights.put(edited.id,
                            new ScanInsight("HIGH", "Edited and reviewed manually."));
                    dialog.dismiss();
                    buildScreen();
                }));
        dialog.show();
    }

    private void showManualEntry(CustomTimetableStore.Entry old) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(4));

        Spinner day = spinner(Arrays.asList(CustomTimetableStore.DAYS));
        List<String> kindValues = new ArrayList<>();
        for (TimetableData.Kind kind : TimetableData.Kind.values()) kindValues.add(kind.name());
        Spinner kind = spinner(kindValues);
        List<String> recurrenceValues = Arrays.asList(
                "WEEKLY", "WEEK_A", "WEEK_B",
                "FIRST_AND_THIRD_SATURDAY", "SECOND_AND_FOURTH_SATURDAY");
        Spinner recurrence = spinner(recurrenceValues);

        EditText subject = field("Subject / activity");
        EditText code = field("Course code (optional)");
        EditText start = field("Start time, e.g. 09:00");
        EditText end = field("End time, e.g. 10:00");
        EditText teacher = field("Teacher (optional)");
        EditText room = field("Room (optional)");
        EditText group = field("Group / batch (optional)");

        if (old != null) {
            day.setSelection(Math.max(0,
                    Arrays.asList(CustomTimetableStore.DAYS).indexOf(old.day)));
            kind.setSelection(Math.max(0, kindValues.indexOf(old.kind.name())));
            recurrence.setSelection(Math.max(0, recurrenceValues.indexOf(old.recurrence)));
            subject.setText(old.subject);
            code.setText(old.code);
            start.setText(old.start);
            end.setText(old.end);
            teacher.setText(old.teacher);
            room.setText(old.room);
            group.setText(old.group);
        } else {
            start.setText("09:00");
            end.setText("10:00");
            kind.setSelection(Math.max(0, kindValues.indexOf(TimetableData.Kind.CLASS.name())));
            recurrence.setSelection(0);
        }

        addTo(form, label("DAY", 10, MUTED, true));
        addTo(form, day);
        addTo(form, label("CLASS TYPE", 10, MUTED, true));
        addTo(form, kind);
        addTo(form, label("RECURRENCE", 10, MUTED, true));
        addTo(form, recurrence);
        addTo(form, subject);
        addTo(form, code);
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
                    try {
                        selectedKind = TimetableData.Kind.valueOf(kind.getSelectedItem().toString());
                    } catch (Exception error) {
                        selectedKind = TimetableData.Kind.CLASS;
                    }
                    String selectedRecurrence = recurrence.getSelectedItem() == null
                            ? "WEEKLY" : recurrence.getSelectedItem().toString();

                    CustomTimetableStore.Entry entry = new CustomTimetableStore.Entry(
                            old == null ? "" : old.id,
                            day.getSelectedItem().toString(),
                            start.getText().toString(),
                            end.getText().toString(),
                            subject.getText().toString(),
                            code.getText().toString(),
                            teacher.getText().toString(),
                            room.getText().toString(),
                            group.getText().toString(),
                            selectedKind,
                            selectedRecurrence
                    );
                    boolean alternating = "WEEK_A".equals(entry.recurrence)
                            || "WEEK_B".equals(entry.recurrence);
                    if (alternating && CustomTimetableStore.rotationAnchorMonday(preferences).isEmpty()) {
                        chooseStoredRotationAnchor(() -> saveManualEntry(entry, dialog));
                        return;
                    }
                    saveManualEntry(entry, dialog);
                }));
        dialog.show();
    }

    private void saveManualEntry(
            CustomTimetableStore.Entry entry, AlertDialog dialog) {
        String error = CustomTimetableStore.putEntry(preferences, entry);
        if (!error.isEmpty()) {
            Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            return;
        }

        List<String> knownGroups = CustomTimetableStore.groups(preferences);
        addGroup(knownGroups, entry.group);
        CustomTimetableStore.setMetadata(preferences,
                CustomTimetableStore.institution(preferences),
                CustomTimetableStore.programme(preferences),
                CustomTimetableStore.term(preferences),
                CustomTimetableStore.zone(preferences).getId(),
                knownGroups);

        refreshScheduleConsumers();
        dialog.dismiss();
        buildScreen();
    }

    private void chooseStoredRotationAnchor(Runnable onChosen) {
        java.time.LocalDate initial = java.time.LocalDate.now();
        String savedAnchor = CustomTimetableStore.rotationAnchorMonday(preferences);
        if (!savedAnchor.isEmpty()) {
            try { initial = java.time.LocalDate.parse(savedAnchor); }
            catch (Exception ignored) {}
        }
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, day) -> {
                    java.time.LocalDate selected = java.time.LocalDate.of(year, month + 1, day);
                    String monday = normalizeMonday(selected.toString());
                    CustomTimetableStore.setRotationAnchorMonday(preferences, monday);
                    if (onChosen != null) onChosen.run();
                },
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        picker.setTitle("Choose a date that belongs to Week A");
        picker.show();
    }

    private void activateSavedTimetable() {
        if (!CustomTimetableStore.hasEntries(preferences)) {
            showStatus("There is no saved imported timetable to activate.");
            return;
        }
        if (CustomTimetableStore.hasAlternatingWeekEntries(
                CustomTimetableStore.entries(preferences))
                && CustomTimetableStore.rotationAnchorMonday(preferences).isEmpty()) {
            showStatus("Choose a known Week A date before activating this alternating timetable.");
            chooseStoredRotationAnchor(this::activateSavedTimetable);
            return;
        }
        preferences.edit().putString("college_id", CollegeCatalog.CUSTOM).apply();
        refreshScheduleConsumers();
        Toast.makeText(this, "Imported timetable is now active.", Toast.LENGTH_LONG).show();
        setResult(RESULT_OK);
        if (getIntent().getBooleanExtra("from_onboarding", false)) {
            finish();
            return;
        }
        buildScreen();
    }

    private void confirmSwitchToCollegeTimetable() {
        new AlertDialog.Builder(this)
                .setTitle("Switch to your college timetable?")
                .setMessage("Your imported timetable will remain saved. NextBell will switch the active schedule back to your previous college timetable.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Switch", (dialog, which) -> {
                    String previous = preferences.getString(
                            "custom_timetable_previous_college_id", CollegeCatalog.NMIET);
                    previous = CollegeCatalog.normalize(previous);
                    if (CollegeCatalog.CUSTOM.equals(previous)) previous = CollegeCatalog.NMIET;
                    preferences.edit().putString("college_id", previous).apply();
                    refreshScheduleConsumers();
                    Toast.makeText(this, "College timetable is now active. Your imported timetable is saved.",
                            Toast.LENGTH_LONG).show();
                    setResult(RESULT_OK);
                    buildScreen();
                })
                .show();
    }

    private void refreshScheduleConsumers() {
        NotificationScheduler.scheduleUpcoming(this);
        NextClassWidgetProvider.refreshAll(this);
        LiveStatusReceiver.updateNow(this);
    }

    private void setLoading(boolean loading, String message) {
        if (progress != null) progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (scanButton != null) {
            scanButton.setEnabled(!loading);
            scanButton.setAlpha(loading ? 0.55f : 1f);
        }
        if (pickButton != null) {
            pickButton.setEnabled(!loading);
            pickButton.setAlpha(loading ? 0.55f : 1f);
        }
        if (connectionButton != null) {
            connectionButton.setEnabled(!loading);
            connectionButton.setAlpha(loading ? 0.55f : 1f);
        }
        if (importStatus != null) {
            importStatus.setText(message);
            importStatus.setTextColor(MUTED);
        }
    }

    private void showStatus(String message) {
        if (importStatus != null) {
            importStatus.setText(message);
            importStatus.setTextColor(WARNING);
        } else {
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        }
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

    private TimetableData.Kind parseKind(String raw) {
        String value = raw == null ? "" : raw.trim().toUpperCase(Locale.ENGLISH).replace(' ', '_');
        if (value.contains("LUNCH")) return TimetableData.Kind.LUNCH;
        if (value.contains("LIBRARY")) return TimetableData.Kind.LIBRARY;
        if (value.contains("BREAK") || value.contains("SPORT") || value.contains("OFFICE")) return TimetableData.Kind.SHORT_BREAK;
        if (value.contains("PRACTICAL") || value.contains("LAB")) return TimetableData.Kind.PRACTICAL;
        if (value.contains("TUTORIAL")) return TimetableData.Kind.TUTORIAL;
        try { return TimetableData.Kind.valueOf(value); }
        catch (Exception ignored) { return TimetableData.Kind.CLASS; }
    }

    private boolean validTimeRange(String start, String end) {
        try { return java.time.LocalTime.parse(start).isBefore(java.time.LocalTime.parse(end)); }
        catch (Exception ignored) { return false; }
    }

    private int countDays(List<CustomTimetableStore.Entry> entries) {
        List<String> days = new ArrayList<>();
        for (CustomTimetableStore.Entry entry : entries) if (!days.contains(entry.day)) days.add(entry.day);
        return days.size();
    }

    private String detail(CustomTimetableStore.Entry entry) {
        String value = entry.code;
        if (!entry.teacher.isEmpty()) value += (value.isEmpty() ? "" : " · ") + entry.teacher;
        if (!entry.room.isEmpty()) value += (value.isEmpty() ? "" : " · ") + entry.room;
        if (!entry.group.isEmpty()) value += (value.isEmpty() ? "" : " · ") + entry.group;
        return value;
    }

    private void addGroup(List<String> groups, String raw) {
        if (raw == null) return;
        String group = raw.trim();
        if (group.isEmpty() || "ALL".equalsIgnoreCase(group)) return;
        for (String current : groups) if (current.equalsIgnoreCase(group)) return;
        groups.add(group);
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
        view.setTextColor(TEXT);
        view.setHintTextColor(MUTED);
        view.setPadding(dp(13), dp(5), dp(13), dp(5));
        view.setBackground(roundBackground(CARD_ALT, BORDER, 13));
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(48)));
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
        TextView view = label(value, 12, primary ? ACCENT_TEXT : TEXT, true);
        view.setGravity(Gravity.CENTER);
        view.setLetterSpacing(0.015f);
        view.setPadding(dp(14), dp(13), dp(14), dp(13));
        view.setMinHeight(dp(48));
        view.setBackground(roundBackground(
                primary ? ACCENT : CARD_ALT,
                primary ? ACCENT : BORDER,
                16
        ));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private GradientDrawable roundBackground(int fill, int stroke, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void section(String value) {
        TextView heading = label(value, 10, ACCENT, true);
        heading.setPadding(0, dp(17), 0, dp(8));
        content.addView(heading);
    }

    private LinearLayout card() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(dp(17), dp(16), dp(17), dp(16));
        view.setBackground(roundBackground(CARD, BORDER, 22));
        view.setElevation(dp(2));
        return view;
    }

    private void addTo(LinearLayout parent, View child) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(3), 0, dp(3));
        parent.addView(child, params);
    }

    private LinearLayout.LayoutParams sectionParams(int left, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(3), 0, dp(bottom));
        return params;
    }

    private String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
