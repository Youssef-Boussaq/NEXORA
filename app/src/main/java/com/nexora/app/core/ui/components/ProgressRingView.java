package com.nexora.app.core.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

/**
 * A circular percentage with the number in the middle, drawn on a Canvas. Shows a dash when there is no value.
 * Describe its meaning with {@link #setContentDescription}.
 */
public final class ProgressRingView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final float stroke;

    @Nullable private Integer percent;

    public ProgressRingView(@NonNull Context context) {
        this(context, null);
    }

    public ProgressRingView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        stroke = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10, getResources().getDisplayMetrics());
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHighest));
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(stroke);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setColor(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFontFeatureSettings("tnum");
        textPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 22,
                getResources().getDisplayMetrics()));
        textPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface));
    }

    /** @param value 0–100, or null when there is nothing to measure */
    public void setPercent(@Nullable Integer value) {
        percent = value == null ? null : Math.max(0, Math.min(100, value));
        invalidate();
    }

    @Nullable
    public Integer getPercent() {
        return percent;
    }

    @NonNull
    public String label() {
        return percent == null ? "–" : percent + "%";
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight()) - stroke;
        float left = (getWidth() - size) / 2f;
        float top = (getHeight() - size) / 2f;
        oval.set(left, top, left + size, top + size);
        canvas.drawOval(oval, trackPaint);
        if (percent != null && percent > 0) {
            canvas.drawArc(oval, -90, 360f * percent / 100f, false, arcPaint);
        }
        float baseline = getHeight() / 2f - (textPaint.ascent() + textPaint.descent()) / 2f;
        canvas.drawText(label(), getWidth() / 2f, baseline, textPaint);
    }
}
