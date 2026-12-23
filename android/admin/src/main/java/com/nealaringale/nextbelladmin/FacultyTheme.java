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
 * Semantic design tokens and drawable factories for NextBell Faculty.
 * Supports adaptive Light and Dark palettes with >=4.5:1 text contrast.
 */
final class FacultyTheme {
    final boolean dark;
    final int bg;
    final int surface;
    final int surfaceAlt;
    final int border;
    final int ink;
    final int muted;
    final int accent;
    final int accentBg;
    final int onAccent;
    final int amber;
    final int amberBg;
    final int danger;
    final int dangerBg;
    final int ripple;

    private FacultyTheme(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF0D0F0E;
            surface = 0xFF151817;
            surfaceAlt = 0xFF1E2321;
            border = 0xFF282E2B;
            ink = 0xFFF3F5F4;
            muted = 0xFF9BA39E;
            accent = 0xFF34D399;
            accentBg = 0xFF123026;
            onAccent = 0xFF071912;
            amber = 0xFFFBBF24;
            amberBg = 0xFF2E230B;
            danger = 0xFFF87171;
            dangerBg = 0xFF331414;
            ripple = 0x22FFFFFF;
        } else {
            bg = 0xFFF6F6F4;
            surface = 0xFFFFFFFF;
            surfaceAlt = 0xFFEEEEEC;
            border = 0xFFE3E4E0;
            ink = 0xFF141715;
            muted = 0xFF5A605C;
            accent = 0xFF176B53;
            accentBg = 0xFFE5F1EC;
            onAccent = 0xFFFFFFFF;
            amber = 0xFFB45309;
            amberBg = 0xFFFEF3C7;
            danger = 0xFFB91C1C;
            dangerBg = 0xFFFEE2E2;
            ripple = 0x18000000;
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

    Drawable interactiveRounded(Context context, int fill, int stroke, int radiusDp) {
        GradientDrawable content = rounded(context, fill, stroke, radiusDp);
        GradientDrawable mask = rounded(context, Color.WHITE, Color.TRANSPARENT, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, mask);
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
