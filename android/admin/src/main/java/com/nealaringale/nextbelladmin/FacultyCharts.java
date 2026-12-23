package com.nealaringale.nextbelladmin;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;

import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Clean Canvas charts for anonymous lecture feedback trends and distributions. */
final class FacultyCharts {
    private FacultyCharts() {}

    static final class TrendChart extends View {
        private final FacultyTheme theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<Double> values = new ArrayList<>();
        private final Path linePath = new Path();
        private final Path fillPath = new Path();

        TrendChart(Context context, FacultyTheme theme, List<DocumentSnapshot> summariesNewestFirst) {
            super(context);
            this.theme = theme;
            List<DocumentSnapshot> chronological = new ArrayList<>(summariesNewestFirst);
            Collections.reverse(chronological);
            for (DocumentSnapshot summary : chronological) {
                Object raw = summary.get("q1Average");
                if (raw instanceof Number) {
                    values.add(((Number) raw).doubleValue());
                }
            }
            setLayoutParams(new LinearLayout.LayoutParams(-1, FacultyTheme.dp(context, 152)));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (values.isEmpty()) return;
            float left = dp(26);
            float right = getWidth() - dp(12);
            float top = dp(12);
            float bottom = dp(122);
            float width = Math.max(1f, right - left);
            float height = Math.max(1f, bottom - top);

            paint.setStrokeWidth(Math.max(1f, dp(1)));
            paint.setTextSize(dp(9));
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

            for (int tick : new int[]{1, 3, 5}) {
                float y = bottom - ((tick - 1) / 4f) * height;
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(theme.border);
                canvas.drawLine(left, y, right, y, paint);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(theme.muted);
                canvas.drawText(String.valueOf(tick), dp(4), y + dp(3), paint);
            }

            List<float[]> pts = new ArrayList<>();
            int valid = 0;
            for (Double v : values) {
                if (v != null && !Double.isNaN(v) && !Double.isInfinite(v)) valid++;
            }
            if (valid == 0) return;

            float step = valid <= 1 ? 0f : width / (valid - 1f);
            int idx = 0;
            for (Double v : values) {
                if (v == null || Double.isNaN(v) || Double.isInfinite(v)) continue;
                float clamped = (float) Math.max(1d, Math.min(5d, v));
                float x = valid == 1 ? left + width / 2f : left + idx * step;
                float y = bottom - ((clamped - 1f) / 4f) * height;
                pts.add(new float[]{x, y});
                idx++;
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
                int topFill = (theme.accent & 0x00FFFFFF) | 0x33000000;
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

            for (float[] pt : pts) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(theme.accent);
                canvas.drawCircle(pt[0], pt[1], dp(4.5f), paint);
                paint.setColor(theme.surface);
                canvas.drawCircle(pt[0], pt[1], dp(2f), paint);
            }

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(theme.muted);
            paint.setTextSize(dp(9));
            if (pts.size() == 1) {
                String lbl = "LATEST SESSION";
                canvas.drawText(lbl, left + width / 2f - paint.measureText(lbl) / 2f, dp(144), paint);
            } else {
                canvas.drawText("OLDER", left, dp(144), paint);
                String end = "LATEST";
                canvas.drawText(end, right - paint.measureText(end), dp(144), paint);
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

        DistributionChart(Context context, FacultyTheme theme,
                          List<Integer> values, boolean highlightIdealCenter) {
            super(context);
            this.theme = theme;
            this.values = values;
            this.highlightIdealCenter = highlightIdealCenter;
            setLayoutParams(new LinearLayout.LayoutParams(-1, FacultyTheme.dp(context, 64)));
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

            float barTop = dp(14);
            float barBottom = dp(46);
            float trackH = barBottom - barTop;
            float radius = dp(6);

            paint.setTextSize(dp(9));
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

            for (int i = 0; i < 5; i++) {
                int count = i < values.size() && values.get(i) != null ? values.get(i) : 0;
                float left = i * (barWidth + gap);
                float barH = count == 0 ? 0f : Math.max(dp(4), trackH * (count / (float) max));

                paint.setColor(theme.surfaceAlt);
                canvas.drawRoundRect(left, barTop, left + barWidth, barBottom, radius, radius, paint);

                if (barH > 0f) {
                    boolean centerBar = highlightIdealCenter && i == 2;
                    paint.setColor(highlightIdealCenter && !centerBar ? theme.amber : theme.accent);
                    canvas.drawRoundRect(left, barBottom - barH, left + barWidth, barBottom,
                            radius, radius, paint);
                }

                String countText = String.valueOf(count);
                paint.setColor(count > 0 ? theme.ink : theme.muted);
                canvas.drawText(countText,
                        left + barWidth / 2f - paint.measureText(countText) / 2f,
                        dp(10), paint);

                String axis = String.valueOf(i + 1);
                paint.setColor(theme.muted);
                canvas.drawText(axis,
                        left + barWidth / 2f - paint.measureText(axis) / 2f,
                        dp(60), paint);
            }
        }

        private float dp(float v) {
            return v * getResources().getDisplayMetrics().density;
        }
    }
}
