package com.nexora.app.feature.habits.ui;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.nexora.app.R;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.DayState;
import com.nexora.app.feature.habits.domain.HabitCategory;
import com.nexora.app.feature.habits.domain.HabitFrequency;
import com.nexora.app.feature.habits.domain.HabitListItem;
import com.nexora.app.feature.habits.domain.HabitSchedule;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Maps habit enums to labels and builds readable summaries. Needs resources, so it lives in the UI layer. */
public final class HabitUi {

    private HabitUi() {
    }

    @StringRes
    public static int categoryLabel(@NonNull HabitCategory category) {
        switch (category) {
            case HEALTH: return R.string.habit_category_health;
            case FITNESS: return R.string.habit_category_fitness;
            case LEARNING: return R.string.habit_category_learning;
            case PRODUCTIVITY: return R.string.habit_category_productivity;
            case OTHER: return R.string.habit_category_other;
            default: return R.string.habit_category_personal;
        }
    }

    @StringRes
    public static int frequencyLabel(@NonNull HabitFrequency frequency) {
        switch (frequency) {
            case WEEKLY_DAYS: return R.string.habit_frequency_weekly;
            case INTERVAL: return R.string.habit_frequency_interval;
            default: return R.string.habit_frequency_daily;
        }
    }

    @StringRes
    public static int sectionTitle(@NonNull HabitListItem.Section section) {
        switch (section) {
            case OTHER: return R.string.habits_section_other;
            case ARCHIVED: return R.string.habits_section_archived;
            default: return R.string.habits_section_due;
        }
    }

    @StringRes
    public static int dayStateDescription(@NonNull DayState state) {
        switch (state) {
            case DONE: return R.string.day_state_done;
            case PARTIAL: return R.string.day_state_partial;
            case MISSED: return R.string.day_state_missed;
            case PENDING: return R.string.day_state_pending;
            case FUTURE: return R.string.day_state_future;
            default: return R.string.day_state_not_due;
        }
    }

    /** "Every day", "Mon, Wed, Fri" or "Every 3 days". */
    @NonNull
    public static String scheduleSummary(@NonNull Context context, @NonNull HabitEntity habit) {
        switch (habit.frequencyType) {
            case WEEKLY_DAYS:
                if ((habit.daysOfWeekMask & HabitSchedule.ALL_DAYS_MASK) == HabitSchedule.ALL_DAYS_MASK) {
                    return context.getString(R.string.habit_frequency_daily);
                }
                List<String> names = new ArrayList<>();
                for (DayOfWeek day : DayOfWeek.values()) {
                    if ((habit.daysOfWeekMask & HabitSchedule.dayBit(day)) != 0) {
                        names.add(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()));
                    }
                }
                return String.join(", ", names);
            case INTERVAL:
                return context.getResources().getQuantityString(
                        R.plurals.habit_every_n_days, habit.intervalDays, habit.intervalDays);
            default:
                return context.getString(R.string.habit_frequency_daily);
        }
    }

    /** "8 glasses a day", "3 times a day", or an empty string for a simple habit. */
    @NonNull
    public static String targetSummary(@NonNull Context context, @NonNull HabitEntity habit) {
        if (habit.targetCount <= 1 && habit.targetUnit.isEmpty()) {
            return "";
        }
        String unit = habit.targetUnit.isEmpty() ? context.getString(R.string.habit_target_times) : habit.targetUnit;
        return context.getString(R.string.habit_target_summary, habit.targetCount, unit);
    }

    /** Category, schedule and target in one line, e.g. "Health · Every day · 8 glasses a day". */
    @NonNull
    public static String metaLine(@NonNull Context context, @NonNull HabitEntity habit) {
        StringBuilder sb = new StringBuilder(context.getString(categoryLabel(habit.category)))
                .append(" · ").append(scheduleSummary(context, habit));
        String target = targetSummary(context, habit);
        if (!target.isEmpty()) {
            sb.append(" · ").append(target);
        }
        return sb.toString();
    }

    /** One-letter weekday labels for the last seven days, oldest first, ending today. */
    @NonNull
    public static List<String> weekLabels(@NonNull java.time.LocalDate today) {
        List<String> labels = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            labels.add(today.minusDays(i).getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.getDefault()));
        }
        return labels;
    }
}
