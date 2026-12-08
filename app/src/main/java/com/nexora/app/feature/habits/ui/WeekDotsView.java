package com.nexora.app.feature.habits.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.nexora.app.feature.habits.domain.DayState;

import java.util.Collections;
import java.util.List;

/**
 * Seven small markers, one per day, with the weekday letter underneath. Shapes differ as well as
 * colours (filled, half, ring, cross, dot), so the state is readable without seeing colour.
 */
public final class WeekDotsView extends View {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final int primary;
    private final int primaryContainer;
    private final int error;
    private final int outline;
    private final int faint;

    private List<DayState> states = Collections.emptyList();
    private List<String> labels = Collections.emptyList();

    public WeekDotsView(@NonNull Context context) {
        this(context, null);
    }

    public WeekDotsView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        primary = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary);
        primaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer);
        error = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorError);
        outline = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline);
        faint = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant);
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2 * density);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        label.setTextAlign(Paint.Align.CENTER);
        label.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        label.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** @param states seven states oldest first; @param labels the weekday letter for each */
    public void setDays(@NonNull List<DayState> states, @NonNull List<String> labels) {
        this.states = states;
        this.labels = labels;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int height = (int) (16 * density + 10 * density + label.getTextSize() + 6 * density);
        setMeasuredDimension(resolveSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int n = states.size();
        if (n == 0) {
            return;
        }
        float slot = (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) n;
        float radius = Math.min(slot * 0.3f, 8 * density);
        float cy = getPaddingTop() + radius + 2 * density;
        for (int i = 0; i < n; i++) {
            float cx = getPaddingLeft() + slot * i + slot / 2f;
            drawDay(canvas, states.get(i), cx, cy, radius);
            if (i < labels.size()) {
                canvas.drawText(labels.get(i), cx, cy + radius + 4 * density + label.getTextSize(), label);
            }
        }
    }

    private void drawDay(Canvas canvas, DayState state, float cx, float cy, float r) {
        switch (state) {
            case DONE:
                fill.setColor(primary);
                canvas.drawCircle(cx, cy, r, fill);
                break;
            case PARTIAL:
                fill.setColor(primaryContainer);
                canvas.drawCircle(cx, cy, r, fill);
                stroke.setColor(primary);
                canvas.drawCircle(cx, cy, r - stroke.getStrokeWidth() / 2f, stroke);
                break;
            case MISSED:
                stroke.setColor(error);
                float d = r * 0.5f;
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, stroke);
                canvas.drawLine(cx - d, cy + d, cx + d, cy - d, stroke);
                break;
            case PENDING:
                stroke.setColor(primary);
                canvas.drawCircle(cx, cy, r - stroke.getStrokeWidth() / 2f, stroke);
                break;
            case FUTURE:
                stroke.setColor(faint);
                canvas.drawCircle(cx, cy, r - stroke.getStrokeWidth() / 2f, stroke);
                break;
            default: // NOT_SCHEDULED: a tiny dot
                fill.setColor(outline);
                fill.setAlpha(110);
                canvas.drawCircle(cx, cy, 2.5f * density, fill);
                fill.setAlpha(255);
                break;
        }
    }
}
