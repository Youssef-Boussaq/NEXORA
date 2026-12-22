package com.nexora.app.feature.habits.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.nexora.app.R;
import com.nexora.app.databinding.ItemCalendarDayBinding;
import com.nexora.app.feature.habits.domain.DayState;
import com.nexora.app.feature.habits.domain.HabitStatsCalculator.CalendarCell;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/** Month grid for the habit detail screen. Each day is a text view, so TalkBack reads it natively. */
public final class CalendarDayAdapter extends RecyclerView.Adapter<CalendarDayAdapter.Holder> {

    /** Called when the user taps a real day. */
    public interface OnDayClickListener {
        void onDayClicked(@NonNull CalendarCell cell);

        /** Called when the user presses and holds a real day (to add a note). */
        default void onDayLongClicked(@NonNull CalendarCell cell) {
        }
    }

    private final OnDayClickListener listener;
    private List<CalendarCell> cells = Collections.emptyList();

    public CalendarDayAdapter(@NonNull OnDayClickListener listener) {
        this.listener = listener;
    }

    public void submit(@NonNull List<CalendarCell> newCells) {
        this.cells = newCells;
        notifyDataSetChanged(); // at most 42 cells, so a full refresh is cheaper than diffing
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemCalendarDayBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(cells.get(position));
    }

    @Override
    public int getItemCount() {
        return cells.size();
    }

    final class Holder extends RecyclerView.ViewHolder {
        private final TextView text;

        Holder(ItemCalendarDayBinding binding) {
            super(binding.getRoot());
            this.text = binding.dayText;
        }

        void bind(CalendarCell cell) {
            Context context = itemView.getContext();
            if (cell.date == null) {
                text.setText("");
                text.setBackground(null);
                text.setContentDescription(null);
                text.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                text.setOnClickListener(null);
                text.setOnLongClickListener(null);
                text.setClickable(false);
                return;
            }
            text.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            text.setText(String.valueOf(cell.date.getDayOfMonth()));
            style(context, cell.state);
            text.setContentDescription(describe(context, cell.date, cell.state));

            boolean tappable = cell.state == DayState.DONE || cell.state == DayState.PARTIAL
                    || cell.state == DayState.MISSED || cell.state == DayState.PENDING;
            text.setClickable(tappable);
            text.setOnClickListener(tappable ? v -> listener.onDayClicked(cell) : null);
            text.setOnLongClickListener(v -> {
                listener.onDayLongClicked(cell);
                return true;
            });
        }

        private String describe(Context context, LocalDate date, DayState state) {
            String day = java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG)
                    .withLocale(java.util.Locale.getDefault()).format(date);
            return day + ", " + context.getString(HabitUi.dayStateDescription(state));
        }

        private void style(Context context, DayState state) {
            int onSurface = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, 0);
            int variant = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, 0);
            int primary = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, 0);
            float density = context.getResources().getDisplayMetrics().density;

            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            int textColor = onSurface;
            float alpha = 1f;
            switch (state) {
                case DONE:
                    shape.setColor(primary);
                    textColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnPrimary, 0);
                    break;
                case PARTIAL:
                    shape.setColor(MaterialColors.getColor(context,
                            com.google.android.material.R.attr.colorPrimaryContainer, 0));
                    shape.setStroke((int) (2 * density), primary);
                    textColor = MaterialColors.getColor(context,
                            com.google.android.material.R.attr.colorOnPrimaryContainer, 0);
                    break;
                case MISSED:
                    shape.setColor(MaterialColors.getColor(context,
                            com.google.android.material.R.attr.colorErrorContainer, 0));
                    textColor = MaterialColors.getColor(context,
                            com.google.android.material.R.attr.colorOnErrorContainer, 0);
                    break;
                case PENDING:
                    shape.setColor(android.graphics.Color.TRANSPARENT);
                    shape.setStroke((int) (2 * density), primary);
                    break;
                case FUTURE:
                    shape.setColor(android.graphics.Color.TRANSPARENT);
                    textColor = variant;
                    break;
                default: // NOT_SCHEDULED
                    shape.setColor(android.graphics.Color.TRANSPARENT);
                    textColor = variant;
                    alpha = 0.45f;
                    break;
            }
            text.setBackground(shape);
            text.setTextColor(textColor);
            text.setAlpha(alpha);
        }
    }
}
