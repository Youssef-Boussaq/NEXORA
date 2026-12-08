package com.nexora.app.feature.habits.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.color.MaterialColors;
import com.nexora.app.R;

/**
 * Round check button for a habit. Empty ring = not done, filled with a tick = done. For a habit with a
 * daily target the ring fills as the count grows and shows "3/8". Set a content description from outside.
 */
public final class HabitCheckView extends View {

    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();
    private final Drawable tick;
    private final float strokeWidth;

    private int count;
    private int target = 1;

    public HabitCheckView(@NonNull Context context) {
        this(context, null);
    }

    public HabitCheckView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float density = getResources().getDisplayMetrics().density;
        strokeWidth = 3 * density;
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(strokeWidth);
        ringPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline));
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(strokeWidth);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setColor(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary));
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
        textPaint.setFakeBoldText(true);
        textPaint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface));
        Drawable drawable = ContextCompat.getDrawable(context, R.drawable.ic_check);
        tick = drawable == null ? null : drawable.mutate();
        if (tick != null) {
            tick.setTint(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimary));
        }
        setClickable(true);
        setFocusable(true);
    }

    /** @param count progress recorded today; @param target completions needed (1 for a simple habit) */
    public void setProgress(int count, int target) {
        this.count = count;
        this.target = Math.max(1, target);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = (int) (48 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) / 2f - 4 * getResources().getDisplayMetrics().density;
        boolean done = count >= target;
        setAlpha(isEnabled() ? 1f : 0.45f);

        if (done) {
            canvas.drawCircle(cx, cy, radius, fillPaint);
            if (tick != null) {
                int half = (int) (radius * 0.62f);
                tick.setBounds((int) cx - half, (int) cy - half, (int) cx + half, (int) cy + half);
                tick.draw(canvas);
            }
            return;
        }
        canvas.drawCircle(cx, cy, radius - strokeWidth / 2f, ringPaint);
        if (count > 0) {
            arcBounds.set(cx - radius + strokeWidth / 2f, cy - radius + strokeWidth / 2f,
                    cx + radius - strokeWidth / 2f, cy + radius - strokeWidth / 2f);
            canvas.drawArc(arcBounds, -90f, 360f * count / target, false, arcPaint);
        }
        if (target > 1) {
            String label = count + "/" + target;
            float y = cy - (textPaint.descent() + textPaint.ascent()) / 2f;
            canvas.drawText(label, cx, y, textPaint);
        }
    }
}
