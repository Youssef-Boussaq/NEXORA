package com.nexora.app.core.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nexora.app.R;
import com.nexora.app.databinding.ViewWeekDayBinding;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Seven selectable days in a row. A dot marks a day with something to do. */
public final class WeekStripView extends LinearLayout {

    /** What one column shows. */
    public static final class Day {
        @NonNull final LocalDate date;
        final int count;
        final boolean selected;
        final boolean today;

        public Day(@NonNull LocalDate date, int count, boolean selected, boolean today) {
            this.date = date;
            this.count = count;
            this.selected = selected;
            this.today = today;
        }
    }

    public interface OnDaySelectedListener {
        void onDaySelected(@NonNull LocalDate date);
    }

    private final List<ViewWeekDayBinding> columns = new ArrayList<>(7);
    @Nullable private OnDaySelectedListener listener;

    public WeekStripView(@NonNull Context context) {
        this(context, null);
    }

    public WeekStripView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int i = 0; i < 7; i++) {
            ViewWeekDayBinding column = ViewWeekDayBinding.inflate(inflater, this, false);
            columns.add(column);
            addView(column.getRoot(), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    public void setOnDaySelectedListener(@Nullable OnDaySelectedListener listener) {
        this.listener = listener;
    }

    public void setDays(@NonNull List<Day> days) {
        Locale locale = Locale.getDefault();
        DateTimeFormatter spoken = DateTimeFormatter.ofPattern("EEEE d MMMM", locale);
        for (int i = 0; i < columns.size() && i < days.size(); i++) {
            Day day = days.get(i);
            ViewWeekDayBinding column = columns.get(i);
            column.weekDayName.setText(day.date.getDayOfWeek().getDisplayName(TextStyle.SHORT, locale));
            column.weekDayNumber.setText(String.valueOf(day.date.getDayOfMonth()));
            column.weekDayNumber.setSelected(day.selected);
            column.weekDayNumber.setActivated(day.today);
            column.weekDayDot.setVisibility(day.count > 0 ? View.VISIBLE : View.INVISIBLE);
            View root = column.getRoot();
            root.setSelected(day.selected);
            root.setContentDescription(day.date.format(spoken) + ", "
                    + getResources().getQuantityString(R.plurals.week_day_open_tasks, day.count, day.count));
            root.setOnClickListener(v -> {
                if (listener != null) listener.onDaySelected(day.date);
            });
        }
    }
}
