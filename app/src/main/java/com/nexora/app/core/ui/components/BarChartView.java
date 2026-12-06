package com.nexora.app.core.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

import java.util.Collections;
import java.util.List;

/**
 * Minimal grouped bar chart drawn on a Canvas (no chart library). Each category has a light "planned"
 * bar and a solid "done" bar. Provide a text summary through {@link #setContentDescription}.
 */
public final class BarChartView extends android.view.View {

    private final Paint plannedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint donePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private List<String> labels = Collections.emptyList();
    private List<Integer> planned = Collections.emptyList();
    private List<Integer> done = Collections.emptyList();

    public BarChartView(@NonNull Context context) {
        this(context, null);
    }

    public BarChartView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float density = getResources().getDisplayMetrics().density;
        float scaledDensity = getResources().getDisplayMetrics().scaledDensity;
        plannedPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer));
        donePaint.setColor(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary));
        int onSurfaceVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);
        labelPaint.setColor(onSurfaceVariant);
        labelPaint.setTextSize(12 * scaledDensity);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface));
        valuePaint.setTextSize(11 * scaledDensity);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        basePaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant));
        basePaint.setStrokeWidth(density);
    }

    public void setData(@NonNull List<String> labels, @NonNull List<Integer> planned, @NonNull List<Integer> done) {
        this.labels = labels;
        this.planned = planned;
        this.done = done;
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int n = labels.size();
        if (n == 0) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float labelHeight = labelPaint.getTextSize() + 8 * density;
        float valueHeight = valuePaint.getTextSize() + 4 * density;
        float chartTop = getPaddingTop() + valueHeight;
        float chartBottom = getHeight() - getPaddingBottom() - labelHeight;
        float chartHeight = Math.max(1, chartBottom - chartTop);
        float left = getPaddingLeft();
        float slot = (getWidth() - left - getPaddingRight()) / n;
        float barWidth = Math.min(slot * 0.32f, 18 * density);
        float gap = 2 * density;

        int max = 1;
        for (int i = 0; i < n; i++) {
            max = Math.max(max, Math.max(planned.get(i), done.get(i)));
        }

        canvas.drawLine(left, chartBottom, getWidth() - getPaddingRight(), chartBottom, basePaint);
        for (int i = 0; i < n; i++) {
            float cx = left + slot * i + slot / 2f;
            drawBar(canvas, cx - barWidth - gap / 2f, barWidth, chartBottom, chartHeight, planned.get(i), max, plannedPaint);
            drawBar(canvas, cx + gap / 2f, barWidth, chartBottom, chartHeight, done.get(i), max, donePaint);
            canvas.drawText(labels.get(i), cx, getHeight() - getPaddingBottom() - 4 * density, labelPaint);
            if (done.get(i) > 0) {
                float y = chartBottom - chartHeight * done.get(i) / max - 4 * density;
                canvas.drawText(String.valueOf(done.get(i)), cx + gap / 2f + barWidth / 2f, y, valuePaint);
            }
        }
    }

    private void drawBar(Canvas canvas, float x, float width, float bottom, float chartHeight, int value, int max,
                         Paint paint) {
        if (value <= 0) {
            return;
        }
        float top = bottom - chartHeight * value / max;
        float radius = Math.min(width / 2f, 6 * getResources().getDisplayMetrics().density);
        rect.set(x, top, x + width, bottom);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }
}
