package com.nexora.app.feature.habits.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.nexora.app.feature.habits.domain.DayState;
import com.nexora.app.feature.habits.domain.YearHeatmap;

/** The past year of one habit as a grid of small squares, one column per week (Monday on top). */
public class YearHeatmapView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cell = new RectF();
    private final float gap;
    private YearHeatmap.Cell[][] grid;
    private int done;
    private int partial;
    private int missed;
    private int pending;
    private int notScheduled;

    public YearHeatmapView(@NonNull Context context) {
        this(context, null);
    }

    public YearHeatmapView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float density = getResources().getDisplayMetrics().density;
        gap = 1.5f * density;
        int primary = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary);
        int onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface);
        done = primary;
        partial = androidx.core.graphics.ColorUtils.setAlphaComponent(primary, 110);
        missed = androidx.core.graphics.ColorUtils.setAlphaComponent(onSurface, 55);
        pending = androidx.core.graphics.ColorUtils.setAlphaComponent(onSurface, 90);
        notScheduled = androidx.core.graphics.ColorUtils.setAlphaComponent(onSurface, 18);
    }

    public void setGrid(@Nullable YearHeatmap.Cell[][] newGrid) {
        this.grid = newGrid;
        requestLayout();
        invalidate();
    }

    private float cellSize(int width) {
        return Math.max(1f, (width - getPaddingLeft() - getPaddingRight() - gap * (YearHeatmap.WEEKS - 1))
                / YearHeatmap.WEEKS);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        float size = cellSize(width);
        int height = (int) Math.ceil(7 * size + 6 * gap) + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (grid == null) {
            return;
        }
        float size = cellSize(getWidth());
        float radius = size / 4f;
        for (int week = 0; week < grid.length; week++) {
            for (int day = 0; day < grid[week].length; day++) {
                DayState state = grid[week][day].state;
                if (state == DayState.FUTURE) {
                    continue;
                }
                paint.setColor(colorFor(state));
                float left = getPaddingLeft() + week * (size + gap);
                float top = getPaddingTop() + day * (size + gap);
                cell.set(left, top, left + size, top + size);
                canvas.drawRoundRect(cell, radius, radius, paint);
            }
        }
    }

    private int colorFor(DayState state) {
        switch (state) {
            case DONE: return done;
            case PARTIAL: return partial;
            case MISSED: return missed;
            case PENDING: return pending;
            default: return notScheduled;
        }
    }
}
