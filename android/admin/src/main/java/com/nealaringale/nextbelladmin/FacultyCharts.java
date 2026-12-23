package com.nealaringale.nextbelladmin;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Custom Canvas visualizations for NextBell Faculty.
 * Includes interactive touch-scrubbing TrendChart, Pace-aware DistributionChart,
 * and proportional Attendance SegmentedBarView.
 */
final class FacultyCharts {
    private FacultyCharts() {}

    static final class TrendChart extends View {
        private final FacultyTheme theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<Double> values = new ArrayList<>();
        private final List<String> labels = new ArrayList<>();
        private final Path linePath = new Path();
        private final Path fillPath = new Path();
        private final List<float[]> pts = new ArrayList<>();

        private float reveal = 0f;
        private ValueAnimator revealAnim;
        private int selectedIndex = -1;

        TrendChart(Context context, FacultyTheme theme, List<TeacherActivity.FacultyRecord> summariesNewestFirst) {
            super(context);
            this.theme = theme;
            List<TeacherActivity.FacultyRecord> chronological = new ArrayList<>(summariesNewestFirst);
            Collections.reverse(chronological);
            for (TeacherActivity.FacultyRecord summary : chronological) {
                Object raw = summary.get("q1Average");
                if (raw instanceof Number) {
                    values.add(((Number) raw).doubleValue());
                    String date = summary.getString("sessionDate");
                    labels.add(date == null ? "" : date);
                }
            }
            if (!values.isEmpty()) {
                selectedIndex = values.size() - 1;
            }
            setLayoutParams(new LinearLayout.LayoutParams(-1, FacultyTheme.dp(context, 180)));
            gridPaint.setStyle(Paint.Style.STROKE);
            gridPaint.setStrokeWidth(dp(1));
            gridPaint.setPathEffect(new DashPathEffect(new float[]{dp(3), dp(4)}, 0));
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (revealAnim != null) revealAnim.cancel();
            revealAnim = ValueAnimator.ofFloat(0f, 1f);
            revealAnim.setDuration(460L);
            revealAnim.setInterpolator(FacultyMotion.EDITORIAL_EASE);
            revealAnim.addUpdateListener(anim -> {
                reveal = (float) anim.getAnimatedValue();
                invalidate();
            });
            revealAnim.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (revealAnim != null) {
                revealAnim.cancel();
                revealAnim = null;
            }
            super.onDetachedFromWindow();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (pts.isEmpty()) return super.onTouchEvent(event);
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                getParent().requestDisallowInterceptTouchEvent(true);
                float x = event.getX();
                int best = 0;
                float bestDist = Float.MAX_VALUE;
                for (int i = 0; i < pts.size(); i++) {
                    float d = Math.abs(pts.get(i)[0] - x);
                    if (d < bestDist) {
                        bestDist = d;
                        best = i;
                    }
                }
                if (best != selectedIndex) {
                    selectedIndex = best;
                    invalidate();
                }
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                getParent().requestDisallowInterceptTouchEvent(false);
            }
            return super.onTouchEvent(event);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (values.isEmpty()) return;

            float left = dp(28);
            float right = getWidth() - dp(12);
            float top = dp(34);
            float bottom = dp(152);
            float width = Math.max(1f, right - left);
            float height = Math.max(1f, bottom - top);

            paint.setTextSize(dp(10));
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            paint.setFontFeatureSettings("tnum");

            for (int tick : new int[]{1, 3, 5}) {
                float y = bottom - ((tick - 1) / 4f) * height;
                gridPaint.setColor(theme.border);
                canvas.drawLine(left, y, right, y, gridPaint);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(theme.muted);
                canvas.drawText(tick + ".0", dp(2), y + dp(3.5f), paint);
            }

            pts.clear();
            int valid = values.size();
            float step = valid <= 1 ? 0f : width / (valid - 1f);
            for (int i = 0; i < valid; i++) {
                double v = values.get(i);
                float clamped = (float) Math.max(1d, Math.min(5d, v));
                float x = valid == 1 ? left + width / 2f : left + i * step;
                float targetY = bottom - ((clamped - 1f) / 4f) * height;
                float animatedY = bottom - (bottom - targetY) * reveal;
                pts.add(new float[]{x, animatedY});
            }

            if (pts.size() >= 2) {
                linePath.reset();
                fillPath.reset();
                linePath.moveTo(pts.get(0)[0], pts.get(0)[1]);
                fillPath.moveTo(pts.get(0)[0], bottom);
                fillPath.lineTo(pts.get(0)[0], pts.get(0)[1]);

                for (int i = 1; i < pts.size(); i++) {
                    float[] prev = pts.get(i - 1);
                    float[] curr = pts.get(i);
                    float cx = (prev[0] + curr[0]) / 2f;
                    linePath.cubicTo(cx, prev[1], cx, curr[1], curr[0], curr[1]);
                    fillPath.cubicTo(cx, prev[1], cx, curr[1], curr[0], curr[1]);
                }
                fillPath.lineTo(pts.get(pts.size() - 1)[0], bottom);
                fillPath.close();

                paint.setStyle(Paint.Style.FILL);
                int topFill = (theme.accent & 0x00FFFFFF) | 0x36000000;
                int botFill = (theme.accent & 0x00FFFFFF);
                paint.setShader(new LinearGradient(0, top, 0, bottom, topFill, botFill, Shader.TileMode.CLAMP));
                canvas.drawPath(fillPath, paint);
                paint.setShader(null);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2.5f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setColor(theme.accent);
                canvas.drawPath(linePath, paint);
            }

            if (selectedIndex >= 0 && selectedIndex < pts.size()) {
                float[] sel = pts.get(selectedIndex);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1));
                paint.setColor(theme.border);
                canvas.drawLine(sel[0], top - dp(6), sel[0], bottom, paint);

                String tip = String.format(Locale.ENGLISH, "%.2f / 5", values.get(selectedIndex));
                if (!labels.get(selectedIndex).isEmpty()) {
                    tip = labels.get(selectedIndex) + " · " + tip;
                }
                paint.setTextSize(dp(10));
                float tw = paint.measureText(tip);
                float padH = dp(9);
                float pillW = tw + padH * 2;
                float pillH = dp(22);
                float pillX = Math.max(left, Math.min(right - pillW, sel[0] - pillW / 2f));
                float pillY = dp(4);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(theme.accentBg);
                canvas.drawRoundRect(new RectF(pillX, pillY, pillX + pillW, pillY + pillH), dp(99), dp(99), paint);

                paint.setColor(theme.accent);
                canvas.drawText(tip, pillX + padH, pillY + dp(14.5f), paint);
            }

            for (int i = 0; i < pts.size(); i++) {
                float[] pt = pts.get(i);
                boolean isSel = i == selectedIndex;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(theme.accent);
                canvas.drawCircle(pt[0], pt[1], dp(isSel ? 5.5f : 3.8f), paint);
                paint.setColor(theme.surface);
                canvas.drawCircle(pt[0], pt[1], dp(isSel ? 2.5f : 1.8f), paint);
            }

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(theme.muted);
            paint.setTextSize(dp(9.5f));
            if (pts.size() == 1) {
                String lbl = "LATEST SESSION";
                canvas.drawText(lbl, left + width / 2f - paint.measureText(lbl) / 2f, dp(172), paint);
            } else {
                canvas.drawText("EARLIER", left, dp(172), paint);
                String end = "LATEST";
                canvas.drawText(end, right - paint.measureText(end), dp(172), paint);
            }
        }

        private float dp(float v) {
            return v * getResources().getDisplayMetrics().density;
        }
    }

    static final class DistributionChart extends View {
        private final FacultyTheme theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<Integer> values;
        private final boolean highlightIdealCenter;
        private float reveal = 0f;
        private ValueAnimator revealAnim;

        DistributionChart(Context context, FacultyTheme theme,
                          List<Integer> values, boolean highlightIdealCenter) {
            super(context);
            this.theme = theme;
            this.values = values;
            this.highlightIdealCenter = highlightIdealCenter;
            setLayoutParams(new LinearLayout.LayoutParams(-1, FacultyTheme.dp(context, 72)));
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (revealAnim != null) revealAnim.cancel();
            revealAnim = ValueAnimator.ofFloat(0f, 1f);
            revealAnim.setDuration(420L);
            revealAnim.setInterpolator(FacultyMotion.EDITORIAL_EASE);
            revealAnim.addUpdateListener(anim -> {
                reveal = (float) anim.getAnimatedValue();
                invalidate();
            });
            revealAnim.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (revealAnim != null) {
                revealAnim.cancel();
                revealAnim = null;
            }
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth();
            float gap = dp(8);
            float barWidth = (width - 4 * gap) / 5f;
            int max = 1;
            for (Integer v : values) {
                if (v != null) max = Math.max(max, v);
            }

            float barTop = dp(16);
            float barBottom = dp(52);
            float trackH = barBottom - barTop;
            float radius = dp(6);

            paint.setTextSize(dp(9.5f));
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            paint.setFontFeatureSettings("tnum");

            for (int i = 0; i < 5; i++) {
                int count = i < values.size() && values.get(i) != null ? values.get(i) : 0;
                float left = i * (barWidth + gap);
                float targetH = count == 0 ? 0f : Math.max(dp(4), trackH * (count / (float) max));
                float barH = targetH * reveal;

                paint.setColor(theme.surfaceAlt);
                canvas.drawRoundRect(left, barTop, left + barWidth, barBottom, radius, radius, paint);

                if (barH > 0f) {
                    if (highlightIdealCenter) {
                        if (i == 2) paint.setColor(theme.accent);
                        else if (i == 1 || i == 3) paint.setColor(theme.amber);
                        else paint.setColor(theme.danger);
                    } else {
                        paint.setColor(theme.accent);
                    }
                    canvas.drawRoundRect(left, barBottom - barH, left + barWidth, barBottom,
                            radius, radius, paint);
                }

                String countText = String.valueOf(count);
                paint.setColor(count > 0 ? theme.ink : theme.muted);
                canvas.drawText(countText,
                        left + barWidth / 2f - paint.measureText(countText) / 2f,
                        dp(11), paint);

                String axis = highlightIdealCenter && i == 2 ? "3*" : String.valueOf(i + 1);
                paint.setColor(highlightIdealCenter && i == 2 ? theme.accent : theme.muted);
                canvas.drawText(axis,
                        left + barWidth / 2f - paint.measureText(axis) / 2f,
                        dp(66), paint);
            }
        }

        private float dp(float v) {
            return v * getResources().getDisplayMetrics().density;
        }
    }

    /** Proportional horizontal stacked bar for Present / Late / Absent / Excused breakdown. */
    static final class SegmentedBarView extends View {
        private final FacultyTheme theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int present;
        private final int late;
        private final int absent;
        private final int excused;

        SegmentedBarView(Context context, FacultyTheme theme, int present, int late, int absent, int excused) {
            super(context);
            this.theme = theme;
            this.present = Math.max(0, present);
            this.late = Math.max(0, late);
            this.absent = Math.max(0, absent);
            this.excused = Math.max(0, excused);
            setLayoutParams(new LinearLayout.LayoutParams(-1, FacultyTheme.dp(context, 8)));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float r = h / 2f;
            int total = present + late + absent + excused;

            paint.setColor(theme.surfaceAlt);
            canvas.drawRoundRect(0, 0, w, h, r, r, paint);
            if (total <= 0) return;

            int[] counts = {present, late, absent, excused};
            int[] colors = {theme.accent, theme.amber, theme.danger, theme.muted};
            float x = 0f;
            for (int i = 0; i < counts.length; i++) {
                if (counts[i] <= 0) continue;
                float segW = (counts[i] / (float) total) * w;
                paint.setColor(colors[i]);
                canvas.drawRoundRect(x, 0, Math.min(w, x + segW), h, r, r, paint);
                x += segW;
            }
        }
    }
}
