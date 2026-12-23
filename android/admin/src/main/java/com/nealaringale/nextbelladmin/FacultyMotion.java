package com.nealaringale.nextbelladmin;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;

/**
 * Coherent, hardware-friendly motion primitives for NextBell Faculty.
 * Uses editorial ease-out curves, zero bounce, and lifecycle-safe cleanup.
 */
final class FacultyMotion {
    static final Interpolator EDITORIAL_EASE = new PathInterpolator(0.22f, 1f, 0.36f, 1f);

    private FacultyMotion() {}

    static void animatePageEnter(View view) {
        if (view == null) return;
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(FacultyTheme.dpf(view.getContext(), 10f));
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(210L)
                .setInterpolator(EDITORIAL_EASE)
                .start();
    }

    static void animateStagger(ViewGroup container) {
        if (container == null) return;
        int count = Math.min(container.getChildCount(), 6);
        float offset = FacultyTheme.dpf(container.getContext(), 10f);
        for (int i = 0; i < count; i++) {
            View child = container.getChildAt(i);
            child.animate().cancel();
            child.setAlpha(0f);
            child.setTranslationY(offset);
            child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * 32L)
                    .setDuration(220L)
                    .setInterpolator(EDITORIAL_EASE)
                    .start();
        }
    }

    static void attachPressScale(View view) {
        if (view == null) return;
        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.985f).scaleY(0.985f)
                        .setDuration(85L).setInterpolator(EDITORIAL_EASE).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(140L).setInterpolator(EDITORIAL_EASE).start();
            }
            return false;
        });
    }

    static void pulseConfirm(View view) {
        if (view == null) return;
        view.animate().cancel();
        view.animate().scaleX(1.03f).scaleY(1.03f).setDuration(90L)
                .withEndAction(() -> view.animate().scaleX(1f).scaleY(1f)
                        .setDuration(130L).setInterpolator(EDITORIAL_EASE).start())
                .start();
    }

    /** Lightweight pulsing skeleton block that automatically stops when detached. */
    static final class SkeletonBlock extends View {
        private ObjectAnimator pulse;

        SkeletonBlock(Context context, FacultyTheme theme, int heightDp, int radiusDp) {
            super(context);
            setBackground(theme.rounded(context, theme.surfaceAlt, Color.TRANSPARENT, radiusDp));
            setLayoutParams(new LinearLayout.LayoutParams(-1, FacultyTheme.dp(context, heightDp)));
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            pulse = ObjectAnimator.ofFloat(this, View.ALPHA, 0.45f, 0.9f);
            pulse.setDuration(800L);
            pulse.setRepeatMode(ValueAnimator.REVERSE);
            pulse.setRepeatCount(ValueAnimator.INFINITE);
            pulse.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (pulse != null) {
                pulse.cancel();
                pulse = null;
            }
            super.onDetachedFromWindow();
        }
    }
}
