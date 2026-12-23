package com.nealaringale.nextbelladmin;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;
import java.util.function.Consumer;

/**
 * Reusable component library for NextBell Faculty — Editorial Intelligence.
 * All components adapt automatically to Light and Dark FacultyTheme tokens.
 */
final class FacultyUI {
    private final Activity activity;
    private FacultyTheme theme;

    FacultyUI(Activity activity, FacultyTheme theme) {
        this.activity = activity;
        this.theme = theme;
    }

    void setTheme(FacultyTheme theme) {
        this.theme = theme;
    }

    // -------------------------------------------------------------------------
    // Typography
    // -------------------------------------------------------------------------

    TextView display(String value, int color) {
        TextView tv = text(value, 26, color, false);
        tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tv.setLetterSpacing(-0.025f);
        return tv;
    }

    TextView pageTitle(String value) {
        TextView tv = text(value, 20, theme.ink, true);
        tv.setLetterSpacing(-0.02f);
        tv.setMaxLines(1);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    TextView metric(String value, float sp, int color) {
        TextView tv = text(value, sp, color, true);
        tv.setLetterSpacing(-0.025f);
        tv.setFontFeatureSettings("tnum");
        return tv;
    }

    TextView microLabel(String value) {
        TextView tv = text(value, 10, theme.muted, true);
        tv.setLetterSpacing(0.09f);
        return tv;
    }

    TextView text(String value, float sp, int color, boolean medium) {
        TextView tv = new TextView(activity);
        tv.setText(value == null ? "" : value);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif",
                medium ? Typeface.BOLD : Typeface.NORMAL));
        tv.setIncludeFontPadding(false);
        return tv;
    }

    // -------------------------------------------------------------------------
    // Layout Containers & Cards
    // -------------------------------------------------------------------------

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout row(int gravity) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(gravity);
        return layout;
    }

    LinearLayout card() {
        LinearLayout card = column();
        card.setPadding(dp(FacultyTheme.CARD_PAD_H), dp(FacultyTheme.CARD_PAD_V),
                dp(FacultyTheme.CARD_PAD_H), dp(FacultyTheme.CARD_PAD_V));
        card.setBackground(theme.rounded(activity, theme.surface, theme.border, FacultyTheme.RADIUS_CARD));
        return card;
    }

    LinearLayout interactiveCard() {
        LinearLayout card = column();
        card.setPadding(dp(FacultyTheme.CARD_PAD_H), dp(FacultyTheme.CARD_PAD_V),
                dp(FacultyTheme.CARD_PAD_H), dp(FacultyTheme.CARD_PAD_V));
        card.setBackground(theme.interactiveRounded(activity, theme.surface, theme.border, FacultyTheme.RADIUS_CARD));
        card.setClickable(true);
        card.setFocusable(true);
        FacultyMotion.attachPressScale(card);
        return card;
    }

    LinearLayout heroCard() {
        LinearLayout card = column();
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(theme.interactiveRounded(activity,
                theme.dark ? theme.surfaceAlt : theme.forest, Color.TRANSPARENT, FacultyTheme.RADIUS_CARD));
        card.setClickable(true);
        card.setFocusable(true);
        FacultyMotion.attachPressScale(card);
        return card;
    }

    View divider() {
        View v = new View(activity);
        v.setBackgroundColor(theme.border);
        return v;
    }

    void sectionHeader(LinearLayout parent, String title, String trailing) {
        LinearLayout r = row(Gravity.CENTER_VERTICAL);
        TextView left = microLabel(title);
        r.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
        if (trailing != null && !trailing.isEmpty()) {
            r.addView(text(trailing, 11, theme.muted, false));
        }
        addTop(parent, r, FacultyTheme.SECTION_GAP);
    }

    LinearLayout compactMetricCell(String value, String label, int valueColor) {
        LinearLayout cell = card();
        cell.setPadding(dp(12), dp(12), dp(12), dp(12));
        cell.addView(metric(value, 21, valueColor));
        addTop(cell, microLabel(label), 5);
        return cell;
    }

    LinearLayout.LayoutParams metricCellParams(boolean gapLeft) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        if (gapLeft) lp.leftMargin = dp(8);
        return lp;
    }

    // -------------------------------------------------------------------------
    // Badges, Avatars & States
    // -------------------------------------------------------------------------

    TextView badge(String label, int textColor, int bgColor) {
        TextView tv = text(label, 10, textColor, true);
        tv.setLetterSpacing(0.05f);
        tv.setFontFeatureSettings("tnum");
        tv.setPadding(dp(9), dp(4), dp(9), dp(4));
        tv.setBackground(theme.rounded(activity, bgColor, Color.TRANSPARENT, FacultyTheme.RADIUS_PILL));
        return tv;
    }

    TextView avatar(String initials, int textColor, int bgColor, int sizeDp) {
        TextView tv = text(initials, sizeDp >= 44 ? 14 : 12, textColor, true);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(theme.rounded(activity, bgColor, Color.TRANSPARENT, FacultyTheme.RADIUS_PILL));
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return tv;
    }

    void emptyState(LinearLayout parent, String title, String subtitle) {
        LinearLayout card = column();
        card.setPadding(dp(18), dp(20), dp(18), dp(20));
        card.setBackground(theme.rounded(activity, theme.surfaceAlt, Color.TRANSPARENT, FacultyTheme.RADIUS_CARD));
        card.addView(text(title, 14, theme.ink, true));
        addTop(card, text(subtitle, 12, theme.muted, false), 5);
        addTop(parent, card, 10);
    }

    void errorBanner(LinearLayout parent, String message, int topMarginDp) {
        LinearLayout alert = column();
        alert.setPadding(dp(14), dp(12), dp(14), dp(12));
        alert.setBackground(theme.rounded(activity, theme.dangerBg, Color.TRANSPARENT, FacultyTheme.RADIUS_INPUT));
        alert.addView(text(message, 12, theme.dangerText, true));
        addTop(parent, alert, topMarginDp);
    }

    void skeletonList(LinearLayout parent, int count) {
        parent.removeAllViews();
        LinearLayout kpis = row(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 3; i++) {
            FacultyMotion.SkeletonBlock b = new FacultyMotion.SkeletonBlock(activity, theme, 66, FacultyTheme.RADIUS_CARD);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(66), 1f);
            if (i > 0) lp.leftMargin = dp(8);
            kpis.addView(b, lp);
        }
        parent.addView(kpis);
        for (int i = 0; i < count; i++) {
            FacultyMotion.SkeletonBlock row = new FacultyMotion.SkeletonBlock(activity, theme, 84, FacultyTheme.RADIUS_CARD);
            addTop(parent, row, 10);
        }
    }

    // -------------------------------------------------------------------------
    // Controls, Inputs & Search
    // -------------------------------------------------------------------------

    TextView button(String value, boolean primary) {
        TextView btn = text(value, 13, primary ? theme.onAccent : theme.accent, true);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(FacultyTheme.BTN_HEIGHT));
        btn.setPadding(dp(16), dp(12), dp(16), dp(12));
        btn.setBackground(theme.interactiveRounded(activity,
                primary ? theme.accent : theme.accentBg, Color.TRANSPARENT, FacultyTheme.RADIUS_INPUT));
        btn.setClickable(true);
        btn.setFocusable(true);
        FacultyMotion.attachPressScale(btn);
        return btn;
    }

    TextView pillButton(String value, boolean primary) {
        TextView btn = text(value, 11, primary ? theme.onAccent : theme.accent, true);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(40));
        btn.setPadding(dp(14), dp(8), dp(14), dp(8));
        btn.setBackground(theme.interactiveRounded(activity,
                primary ? theme.accent : theme.accentBg, Color.TRANSPARENT, FacultyTheme.RADIUS_PILL));
        btn.setClickable(true);
        btn.setFocusable(true);
        FacultyMotion.attachPressScale(btn);
        return btn;
    }

    ImageView iconButton(int drawableRes, int tint, String contentDesc) {
        ImageView view = new ImageView(activity);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setImageDrawable(tintedDrawable(drawableRes, tint));
        view.setContentDescription(contentDesc);
        view.setBackground(theme.interactiveRounded(activity, Color.TRANSPARENT, Color.TRANSPARENT, FacultyTheme.RADIUS_PILL));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    EditText input(String hint, int inputType) {
        EditText edit = new EditText(activity);
        edit.setSingleLine(true);
        edit.setInputType(inputType);
        edit.setTextSize(14);
        edit.setTextColor(theme.ink);
        edit.setHintTextColor(theme.muted);
        edit.setHint(hint);
        edit.setMinimumHeight(dp(FacultyTheme.BTN_HEIGHT));
        edit.setPadding(dp(14), dp(10), dp(14), dp(10));
        edit.setBackground(theme.rounded(activity, theme.surfaceAlt, theme.border, FacultyTheme.RADIUS_INPUT));
        return edit;
    }

    EditText multiInput(String hint, int minLines) {
        EditText edit = input(hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        edit.setSingleLine(false);
        edit.setMinLines(minLines);
        edit.setGravity(Gravity.TOP | Gravity.START);
        return edit;
    }

    LinearLayout searchBar(String hint, String currentQuery, Consumer<String> onQueryChanged) {
        LinearLayout bar = row(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), 0, dp(8), 0);
        bar.setMinimumHeight(dp(46));
        bar.setBackground(theme.rounded(activity, theme.surface, theme.border, FacultyTheme.RADIUS_INPUT));

        ImageView icon = new ImageView(activity);
        icon.setImageDrawable(tintedDrawable(R.drawable.ic_search, theme.muted));
        bar.addView(icon, params(dp(18), dp(18)));

        EditText edit = new EditText(activity);
        edit.setBackground(null);
        edit.setSingleLine(true);
        edit.setTextSize(13.5f);
        edit.setTextColor(theme.ink);
        edit.setHintTextColor(theme.muted);
        edit.setHint(hint);
        edit.setText(currentQuery);
        edit.setPadding(dp(10), dp(10), dp(8), dp(10));
        bar.addView(edit, new LinearLayout.LayoutParams(0, -2, 1f));

        ImageView clear = iconButton(R.drawable.ic_close, theme.muted, "Clear search");
        clear.setVisibility(currentQuery == null || currentQuery.isEmpty() ? View.GONE : View.VISIBLE);
        clear.setOnClickListener(v -> {
            haptic(v);
            edit.setText("");
        });
        bar.addView(clear, params(dp(36), dp(36)));

        edit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s == null ? "" : s.toString();
                clear.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                onQueryChanged.accept(q);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        return bar;
    }

    Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(activity);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, values);
        spinner.setAdapter(adapter);
        spinner.setMinimumHeight(dp(FacultyTheme.BTN_HEIGHT));
        spinner.setPadding(dp(10), 0, dp(10), 0);
        spinner.setBackground(theme.rounded(activity, theme.surfaceAlt, theme.border, FacultyTheme.RADIUS_INPUT));
        return spinner;
    }

    void addFilterChips(LinearLayout parent, List<String> options, String selected, Consumer<String> onSelect) {
        HorizontalScrollView scroll = new HorizontalScrollView(activity);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout strip = row(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < options.size(); i++) {
            final String opt = options.get(i);
            boolean active = opt.equals(selected);
            TextView chip = text(opt, 11.5f, active ? theme.onAccent : theme.muted, true);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setMinimumHeight(dp(38));
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(active
                    ? theme.rounded(activity, theme.accent, Color.TRANSPARENT, FacultyTheme.RADIUS_PILL)
                    : theme.interactiveRounded(activity, theme.surface, theme.border, FacultyTheme.RADIUS_PILL));
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setOnClickListener(v -> {
                haptic(v);
                onSelect.accept(opt);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(38));
            if (i > 0) lp.leftMargin = dp(8);
            strip.addView(chip, lp);
        }
        scroll.addView(strip);
        addTop(parent, scroll, 10);
    }

    // -------------------------------------------------------------------------
    // Modal Bottom Sheet
    // -------------------------------------------------------------------------

    Dialog showBottomSheet(String title, String subtitle, Consumer<LinearLayout> bodyBuilder,
                           String primaryLabel, Consumer<Dialog> onPrimary) {
        Dialog sheet = new Dialog(activity);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = column();
        container.setBackground(theme.topRounded(activity, theme.surface, FacultyTheme.RADIUS_SHEET));
        container.setPadding(dp(20), dp(10), dp(20), dp(22));

        // Drag handle
        View handle = new View(activity);
        handle.setBackground(theme.rounded(activity, theme.border, Color.TRANSPARENT, 99));
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(dp(38), dp(4));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.bottomMargin = dp(14);
        container.addView(handle, handleLp);

        // Header
        LinearLayout header = row(Gravity.CENTER_VERTICAL);
        LinearLayout titleCol = column();
        titleCol.addView(text(title, 18, theme.ink, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            addTop(titleCol, text(subtitle, 12, theme.muted, false), 3);
        }
        header.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView close = iconButton(R.drawable.ic_close, theme.muted, "Close");
        close.setOnClickListener(v -> sheet.dismiss());
        header.addView(close, params(dp(44), dp(44)));
        container.addView(header);

        ScrollView scroll = new ScrollView(activity);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout body = column();
        body.setPadding(0, dp(12), 0, dp(8));
        bodyBuilder.accept(body);
        scroll.addView(body);
        addTop(container, scroll, 4);

        if (primaryLabel != null && onPrimary != null) {
            LinearLayout footer = row(Gravity.CENTER_VERTICAL);
            TextView cancel = button("Cancel", false);
            TextView submit = button(primaryLabel, true);
            cancel.setOnClickListener(v -> {
                haptic(v);
                sheet.dismiss();
            });
            submit.setOnClickListener(v -> {
                haptic(v);
                onPrimary.accept(sheet);
            });
            footer.addView(cancel, new LinearLayout.LayoutParams(0, dp(FacultyTheme.BTN_HEIGHT), 1f));
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(FacultyTheme.BTN_HEIGHT), 1.4f);
            p2.leftMargin = dp(10);
            footer.addView(submit, p2);
            addTop(container, footer, 14);
        }

        FrameLayout wrapper = new FrameLayout(activity);
        wrapper.addView(container, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        sheet.setContentView(wrapper);

        Window win = sheet.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            win.setGravity(Gravity.BOTTOM);
            win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            win.setDimAmount(theme.dark ? 0.65f : 0.40f);
        }

        container.setTranslationY(dp(40));
        container.setAlpha(0f);
        sheet.show();
        container.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(220L)
                .setInterpolator(FacultyMotion.EDITORIAL_EASE)
                .start();
        return sheet;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    Drawable tintedDrawable(int resId, int color) {
        Drawable d = activity.getDrawable(resId);
        if (d != null) {
            d = d.mutate();
            d.setTint(color);
        }
        return d;
    }

    void haptic(View v) {
        if (v != null) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    LinearLayout.LayoutParams params(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    void addTop(ViewGroup parent, View child, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(marginDp);
        parent.addView(child, lp);
    }

    int dp(int value) {
        return FacultyTheme.dp(activity, value);
    }
}
