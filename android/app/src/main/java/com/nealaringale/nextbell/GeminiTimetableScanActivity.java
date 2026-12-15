package com.nealaringale.nextbell;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** Standalone Gemini scan and review screen. It never changes the active timetable. */
public final class GeminiTimetableScanActivity extends ComponentActivity {
    private static final int REQUEST_PICK_TIMETABLE = 7412;
    private static final int BACKGROUND = 0xFF0B111B;
    private static final int CARD = 0xFF141E2B;
    private static final int TEXT = 0xFFF4F7FB;
    private static final int MUTED = 0xFF9BAABD;
    private static final int ACCENT = 0xFF8BF0BE;
    private static final int WARNING = 0xFFFFC47A;

    private TextView status;
    private TextView result;
    private ProgressBar progress;
    private TextView scanButton;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(content);
        setContentView(scroll);

        TextView back = label("‹  BACK", 12, MUTED, true);
        back.setPadding(0, 0, 0, dp(18));
        back.setOnClickListener(v -> finish());
        content.addView(back);

        content.addView(label("Scan your timetable.", 27, TEXT, true));
        TextView subtitle = label(
                "Choose the original PDF or a clear timetable photo. Gemini will reconstruct the class grid and prepare a review.",
                12, MUTED, false);
        subtitle.setPadding(0, dp(8), 0, dp(18));
        content.addView(subtitle);

        LinearLayout uploadCard = card();
        add(uploadCard, label("GEMINI AI SCANNING", 10, ACCENT, true));
        TextView explanation = label(
                "Supports PDF, JPG, PNG and WEBP. Keep the whole timetable page visible and upload the highest-quality original available.",
                11, MUTED, false);
        explanation.setPadding(0, dp(8), 0, dp(14));
        add(uploadCard, explanation);

        scanButton = action("CHOOSE PDF OR PHOTO");
        scanButton.setOnClickListener(v -> pickFile());
        add(uploadCard, scanButton);

        progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        add(uploadCard, progress);

        status = label("Your current timetable will not be changed by this scan.", 10, MUTED, false);
        status.setPadding(0, dp(10), 0, 0);
        add(uploadCard, status);
        content.addView(uploadCard, sectionParams(0, 16));

        result = label("", 11, TEXT, false);
        result.setGravity(Gravity.TOP | Gravity.START);
        result.setPadding(dp(14), dp(14), dp(14), dp(14));
        result.setBackgroundColor(CARD);
        result.setTextIsSelectable(true);
        result.setVisibility(View.GONE);
        content.addView(result, sectionParams(0, 12));

        TextView safety = label(
                "Review every detected subject, time, batch, room and faculty. Low-quality scans can be misread. This screen is a preview only and does not activate or replace your weekly timetable.",
                10, WARNING, false);
        safety.setPadding(0, dp(8), 0, 0);
        content.addView(safety);
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/pdf", "image/jpeg", "image/png", "image/webp"
        });
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_PICK_TIMETABLE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PICK_TIMETABLE || resultCode != RESULT_OK
                || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // Some document providers grant temporary URI permission only.
        }

        String mime = getContentResolver().getType(uri);
        if (mime == null || mime.trim().isEmpty()) mime = guessMime(uri.toString());
        beginScan(uri, mime);
    }

    private void beginScan(Uri uri, String mime) {
        setBusy(true, "Reading the timetable and reconstructing its grid…");
        result.setVisibility(View.GONE);

        TimetableAiExtractor.extract(this, uri, mime, new TimetableAiExtractor.Callback() {
            @Override public void onSuccess(JSONObject data) {
                setBusy(false, "Scan complete. Review the detected entries carefully.");
                showResult(data);
            }

            @Override public void onError(String message) {
                setBusy(false, message);
                status.setTextColor(WARNING);
                Toast.makeText(GeminiTimetableScanActivity.this, message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showResult(JSONObject data) {
        JSONArray entries = data.optJSONArray("entries");
        if (entries == null || entries.length() == 0) {
            status.setText("Gemini did not return any class entries. Try a clearer scan.");
            status.setTextColor(WARNING);
            return;
        }

        StringBuilder out = new StringBuilder();
        String institution = data.optString("institution", "").trim();
        String programme = data.optString("programme", "").trim();
        String term = data.optString("term", "").trim();

        if (!institution.isEmpty()) out.append(institution).append('\n');
        if (!programme.isEmpty()) out.append(programme);
        if (!term.isEmpty()) out.append(programme.isEmpty() ? term : "  ·  " + term);
        if (!programme.isEmpty() || !term.isEmpty()) out.append("\n\n");

        int validCount = 0;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject item = entries.optJSONObject(i);
            if (item == null) continue;
            String day = item.optString("day", "").trim();
            String start = item.optString("start", "").trim();
            String end = item.optString("end", "").trim();
            String subject = item.optString("subject", "").trim();
            if (day.isEmpty() || start.isEmpty() || end.isEmpty() || subject.isEmpty()) continue;

            validCount++;
            out.append(day).append("  ·  ").append(start).append("–").append(end)
                    .append('\n').append(subject);
            appendField(out, "Code", item.optString("courseCode", ""));
            appendField(out, "Faculty", item.optString("teacher", ""));
            appendField(out, "Room", item.optString("room", ""));
            appendField(out, "Group", item.optString("group", ""));

            String recurrence = item.optString("recurrence", "WEEKLY");
            if (!recurrence.isEmpty() && !"WEEKLY".equalsIgnoreCase(recurrence)) {
                appendField(out, "Recurrence", recurrence.replace('_', ' '));
            }
            appendField(out, "Note", item.optString("notes", ""));
            out.append("\n\n");
        }

        JSONArray groups = data.optJSONArray("groups");
        if (groups != null && groups.length() > 0) {
            out.append("DETECTED GROUPS\n");
            for (int i = 0; i < groups.length(); i++) {
                if (i > 0) out.append(", ");
                out.append(groups.optString(i, ""));
            }
            out.append("\n\n");
        }

        JSONArray rules = data.optJSONArray("groupRules");
        if (rules != null && rules.length() > 0) {
            out.append("ROLL / PRN BATCH RANGES\n");
            for (int i = 0; i < rules.length(); i++) {
                JSONObject rule = rules.optJSONObject(i);
                if (rule == null) continue;
                out.append(rule.optString("label", "Group")).append(": ")
                        .append(rule.optString("rangeStart", "?")).append(" – ")
                        .append(rule.optString("rangeEnd", "?")).append(" (")
                        .append(rule.optString("identifierType", "identifier")).append(")\n");
            }
        }

        if (validCount == 0) {
            status.setText("Gemini returned data, but no complete class rows passed the preview checks.");
            status.setTextColor(WARNING);
            return;
        }

        status.setText(validCount + " timetable entries detected. Nothing has been saved or activated.");
        status.setTextColor(ACCENT);
        result.setText(out.toString().trim());
        result.setVisibility(View.VISIBLE);
    }

    private void appendField(StringBuilder out, String key, String value) {
        if (value == null || value.trim().isEmpty()) return;
        out.append("\n  ").append(key).append(": ").append(value.trim());
    }

    private String guessMime(String uri) {
        String value = uri.toLowerCase(Locale.ENGLISH);
        if (value.endsWith(".pdf")) return "application/pdf";
        if (value.endsWith(".png")) return "image/png";
        if (value.endsWith(".webp")) return "image/webp";
        if (value.endsWith(".jpg") || value.endsWith(".jpeg")) return "image/jpeg";
        return "";
    }

    private void setBusy(boolean busy, String message) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        scanButton.setEnabled(!busy);
        scanButton.setAlpha(busy ? 0.55f : 1f);
        status.setText(message);
        status.setTextColor(MUTED);
    }

    private LinearLayout card() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(dp(15), dp(15), dp(15), dp(15));
        view.setBackgroundColor(CARD);
        return view;
    }

    private void add(LinearLayout parent, View child) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(3), 0, dp(3));
        parent.addView(child, params);
    }

    private LinearLayout.LayoutParams sectionParams(int top, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(top), 0, dp(bottom));
        return params;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD);
        return view;
    }

    private TextView action(String value) {
        TextView view = label(value, 12, 0xFF0A151E, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(14), dp(12), dp(14));
        view.setBackgroundColor(ACCENT);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
