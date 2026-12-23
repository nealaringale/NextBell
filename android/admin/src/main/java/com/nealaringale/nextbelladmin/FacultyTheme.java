package com.nealaringale.nextbelladmin;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;

/**
 * NextBell Faculty — Editorial Intelligence Design System.
 * Semantic color tokens, spacing scale, and drawable factories for Light and Dark modes.
 */
final class FacultyTheme {
    // Spacing & Geometry Scale (dp)
    static final int GUTTER = 20;
    static final int SECTION_GAP = 22;
    static final int CARD_PAD_H = 16;
    static final int CARD_PAD_V = 14;
    static final int ITEM_GAP = 10;
    static final int RADIUS_CARD = 16;
    static final int RADIUS_INPUT = 12;
    static final int RADIUS_SHEET = 24;
    static final int RADIUS_PILL = 99;
    static final int BTN_HEIGHT = 48;

    final boolean dark;
    final int bg;
    final int surface;
    final int surfaceAlt;
    final int border;
    final int ink;
    final int muted;
    final int forest;
    final int accent;
    final int accentBg;
    final int onAccent;
    final int amber;
    final int amberText;
    final int amberBg;
    final int danger;
    final int dangerText;
    final int dangerBg;
    final int ripple;
    final int scrim;

    private FacultyTheme(boolean dark) {
        this.dark = dark;
        this.forest = 0xFF123B2E;
        if (dark) {
            bg = 0xFF101714;
            surface = 0xFF17211C;
            surfaceAlt = 0xFF202B25;
            border = 0xFF28352E;
            ink = 0xFFF2F5F1;
            muted = 0xFFA0ADA4;
            accent = 0xFF49B88B;
            accentBg = 0xFF19382B;
            onAccent = 0xFF091812;
            amber = 0xFFE5AD5B;
            amberText = 0xFFF0BE73;
            amberBg = 0xFF2D2415;
            danger = 0xFFE07A75;
            dangerText = 0xFFF29B96;
            dangerBg = 0xFF331D1C;
            ripple = 0x20FFFFFF;
            scrim = 0x88000000;
        } else {
            bg = 0xFFF6F5F0;
            surface = 0xFFFFFFFF;
            surfaceAlt = 0xFFECECE6;
            border = 0xFFE5E8E3;
            ink = 0xFF18211D;
            muted = 0xFF68746D;
            accent = 0xFF176B53;
            accentBg = 0xFFE4F0E9;
            onAccent = 0xFFFFFFFF;
            amber = 0xFFD99B43;
            amberText = 0xFF966010;
            amberBg = 0xFFFAF1E1;
            danger = 0xFFCA625D;
            dangerText = 0xFFB0413C;
            dangerBg = 0xFFFBEDEC;
            ripple = 0x14123B2E;
            scrim = 0x6618211D;
        }
    }

    static FacultyTheme resolve(Context context, String modePref) {
        boolean isDark;
        if ("dark".equals(modePref)) {
            isDark = true;
        } else if ("light".equals(modePref)) {
            isDark = false;
        } else {
            int night = context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK;
            isDark = night == Configuration.UI_MODE_NIGHT_YES;
        }
        return new FacultyTheme(isDark);
    }

    void applySystemBars(Activity activity) {
        Window window = activity.getWindow();
        window.setStatusBarColor(bg);
        window.setNavigationBarColor(surface);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            int flags = 0;
            if (!dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }
    }

    GradientDrawable rounded(Context context, int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(context, radiusDp));
        if (stroke != Color.TRANSPARENT) {
            d.setStroke(Math.max(1, dp(context, 1)), stroke);
        }
        return d;
    }

    GradientDrawable topRounded(Context context, int fill, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        float r = dp(context, radiusDp);
        d.setCornerRadii(new float[]{r, r, r, r, 0f, 0f, 0f, 0f});
        return d;
    }

    Drawable interactiveRounded(Context context, int fill, int stroke, int radiusDp) {
        GradientDrawable content = rounded(context, fill, stroke, radiusDp);
        GradientDrawable mask = rounded(context, Color.WHITE, Color.TRANSPARENT, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, mask);
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static float dpf(Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }
}
