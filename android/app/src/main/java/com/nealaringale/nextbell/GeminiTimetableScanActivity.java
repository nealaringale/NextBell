package com.nealaringale.nextbell;

import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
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
    private int BACKGROUND, CARD, CARD_ALT, BORDER, TEXT, MUTED, ACCENT, ACCENT_BG, WARNING;

    private TextView status;
    private TextView result;
    private ProgressBar progress;
    private TextView scanButton;
    private int themeIndex;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        themeIndex = Math.max(0, Math.min(7,
                getSharedPreferences("nextbell_profile", MODE_PRIVATE).getInt("theme", 0)));
        applyTheme();
        buildScreen();
    }

    private boolean isSystemNightMode() {
        return (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    private int[] fallbackPalette() {
        int[][] palettes = {
                {0xFF0B1018,0xFF131B27,0xFF1B2635,0xFF2B3A4B,0xFFF4F7FB,0xFFA6B3C3,0xFF91E2BB,0xFF1C3E31,0xFF85BEDC},
                {0xFF091421,0xFF112335,0xFF1A3045,0xFF2B465F,0xFFF3F8FD,0xFFA9BED1,0xFF6FD3E7,0xFF143E4C,0xFFA6B3FF},
                {0xFF19111A,0xFF271B29,0xFF352538,0xFF4E3651,0xFFFAF4FA,0xFFC3AEC4,0xFFEEA3CC,0xFF4C2B45,0xFFEFC599},
                {0xFF0D1611,0xFF16231B,0xFF1F3025,0xFF304838,0xFFF4F8F2,0xFFB0C2B3,0xFF97D7A5,0xFF22432C,0xFFC6DAAE},
                {0xFF18140E,0xFF262017,0xFF352C1E,0xFF4D402A,0xFFFAF6EC,0xFFC5B597,0xFFF1BE67,0xFF4E3A1C,0xFFE2916F},
                {0xFFF7F6F1,0xFFFFFEFA,0xFFEFEDE5,0xFFDCD9CF,0xFF23282F,0xFF69707A,0xFF3D57A5,0xFFE2E8F9,0xFF3A8477},
                {0xFF141322,0xFF1F1D31,0xFF2C2943,0xFF443E63,0xFFF7F5FF,0xFFB9B4D3,0xFFB7A6FF,0xFF3F3567,0xFF8BD8DC},
                {0xFF0B1018,0xFF131B27,0xFF1B2635,0xFF2B3A4B,0xFFF4F7FB,0xFFA6B3C3,0xFF91E2BB,0xFF1C3E31,0xFF85BEDC}
        };
        int index = themeIndex == 7 ? (isSystemNightMode() ? 0 : 5) : themeIndex;
        return palettes[index];
    }

    private int systemColor(String name, int fallback) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fallback;
        int id = getResources().getIdentifier(name, "color", "android");
        if (id == 0) return fallback;
        try {
            return getResources().getColor(id, getTheme());
        } catch (Resources.NotFoundException ignored) {
            return fallback;
        }
    }

    private int[] resolvePalette() {
        int[] fallback = fallbackPalette();
        if (themeIndex != 7 || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fallback;
        if (!isSystemNightMode()) {
            return new int[] {
                    systemColor("system_neutral1_50",fallback[0]),
                    systemColor("system_neutral1_100",fallback[1]),
                    systemColor("system_neutral2_100",fallback[2]),
                    systemColor("system_neutral2_200",fallback[3]),
                    systemColor("system_neutral1_900",fallback[4]),
                    systemColor("system_neutral2_700",fallback[5]),
                    systemColor("system_accent1_600",fallback[6]),
                    systemColor("system_accent1_100",fallback[7]),
                    systemColor("system_accent2_600",fallback[8])
            };
        }
        return new int[] {
                systemColor("system_neutral1_900",fallback[0]),
                systemColor("system_neutral1_800",fallback[1]),
                systemColor("system_neutral2_800",fallback[2]),
                systemColor("system_neutral2_700",fallback[3]),
                systemColor("system_neutral1_100",fallback[4]),
                systemColor("system_neutral2_300",fallback[5]),
                systemColor("system_accent1_200",fallback[6]),
                systemColor("system_accent1_800",fallback[7]),
                systemColor("system_accent2_200",fallback[8])
        };
    }

    private void applyTheme() {
        int[] p = resolvePalette();
        BACKGROUND=p[0]; CARD=p[1]; CARD_ALT=p[2]; BORDER=p[3];
        TEXT=p[4]; MUTED=p[5]; ACCENT=p[6]; ACCENT_BG=p[7];
        boolean light = themeIndex == 5 || (themeIndex == 7 && !isSystemNightMode());
        WARNING = light ? 0xFF8A4B08 : 0xFFFFC47A;
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            getWindow().getDecorView().setSystemUiVisibility(light
                    ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    : 0);
        }
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(18), dp(20), dp(30));
        scroll.addView(content);
        setContentView(scroll);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("‹", 28, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setBackground(round(BACKGROUND, BORDER, 999));
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));
        back.setOnClickListener(v -> finish());
        TextView eyebrow = label("  TIMETABLE PREVIEW", 10, ACCENT, true);
        eyebrow.setLetterSpacing(0.10f);
        header.addView(eyebrow);
        content.addView(header);

        TextView title = label("Check your timetable.", 28, TEXT, true);
        title.setPadding(0, dp(25), 0, dp(6));
        content.addView(title);
        TextView subtitle = label(
                "Choose the original PDF or a clear photo. Gemini reconstructs the timetable grid and prepares a preview.",
                12, MUTED, false);
        subtitle.setPadding(0, 0, 0, dp(18));
        subtitle.setLineSpacing(dp(3), 1f);
        content.addView(subtitle);

        LinearLayout uploadCard = card();
        TextView section = label("GEMINI AI SCANNING", 10, ACCENT, true);
        section.setLetterSpacing(0.09f);
        add(uploadCard, section);
        TextView explanation = label(
                "Supports PDF, JPG, PNG and WEBP. Keep the whole timetable page visible and choose the highest-quality original.",
                11, MUTED, false);
        explanation.setPadding(0, dp(8), 0, dp(14));
        explanation.setLineSpacing(dp(3), 1f);
        add(uploadCard, explanation);

        scanButton = action("Choose PDF or photo");
        scanButton.setOnClickListener(v -> pickFile());
        add(uploadCard, scanButton);

        progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        add(uploadCard, progress);

        status = label("Your active timetable stays unchanged until you choose to replace it.", 10, MUTED, false);
        status.setPadding(0, dp(10), 0, 0);
        add(uploadCard, status);
        content.addView(uploadCard, sectionParams(0, 16));

        result = label("", 11, TEXT, false);
        result.setGravity(Gravity.TOP | Gravity.START);
        result.setPadding(dp(15), dp(15), dp(15), dp(15));
        result.setBackground(round(CARD, BORDER, 20));
        result.setTextIsSelectable(true);
        result.setVisibility(View.GONE);
        content.addView(result, sectionParams(0, 12));

        TextView safety = label(
                "Review every detected subject, time, batch, room and faculty. Low-quality scans can be misread. This is a preview only; it never silently activates or replaces your timetable.",
                10, WARNING, false);
        safety.setLineSpacing(dp(3), 1f);
        safety.setPadding(dp(3), dp(8), dp(3), 0);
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
        view.setPadding(dp(17), dp(16), dp(17), dp(16));
        view.setBackground(round(CARD, BORDER, 22));
        view.setElevation(dp(2));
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
        boolean light = themeIndex == 5 || (themeIndex == 7 && !isSystemNightMode());
        TextView view = label(value, 12, light ? Color.WHITE : 0xFF102019, true);
        view.setGravity(Gravity.CENTER);
        view.setLetterSpacing(0.02f);
        view.setPadding(dp(12), dp(13), dp(12), dp(13));
        view.setMinHeight(dp(48));
        view.setBackground(round(ACCENT, ACCENT, 16));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private GradientDrawable round(int fill, int stroke, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        shape.setStroke(dp(1), stroke);
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
