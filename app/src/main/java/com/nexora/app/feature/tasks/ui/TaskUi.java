package com.nexora.app.feature.tasks.ui;

import android.content.Context;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.google.android.material.color.MaterialColors;
import com.nexora.app.R;
import com.nexora.app.feature.tasks.domain.RecurrenceType;
import com.nexora.app.feature.tasks.domain.ReminderOffset;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskSort;
import com.nexora.app.feature.tasks.domain.TaskStatus;
import com.nexora.app.feature.tasks.domain.TaskTab;

/** Maps domain enums to labels and colours. Kept out of the domain layer because it needs resources. */
public final class TaskUi {

    private TaskUi() {
    }

    @StringRes
    public static int priorityLabel(@NonNull TaskPriority priority) {
        switch (priority) {
            case LOW: return R.string.priority_low;
            case HIGH: return R.string.priority_high;
            case URGENT: return R.string.priority_urgent;
            default: return R.string.priority_medium;
        }
    }

    @StringRes
    public static int statusLabel(@NonNull TaskStatus status) {
        switch (status) {
            case IN_PROGRESS: return R.string.status_in_progress;
            case COMPLETED: return R.string.status_completed;
            case CANCELLED: return R.string.status_cancelled;
            default: return R.string.status_pending;
        }
    }

    @StringRes
    public static int recurrenceLabel(@NonNull RecurrenceType type) {
        switch (type) {
            case DAILY: return R.string.repeat_daily;
            case WEEKDAYS: return R.string.repeat_weekdays;
            case WEEKLY: return R.string.repeat_weekly;
            case MONTHLY: return R.string.repeat_monthly;
            case EVERY_N_DAYS: return R.string.repeat_every_n;
            default: return R.string.repeat_none;
        }
    }

    public static int sortLabel(@NonNull TaskSort sort) {
        return sort == TaskSort.PRIORITY ? R.string.sort_priority : R.string.sort_deadline;
    }

    @StringRes
    public static int reminderOffsetLabel(@NonNull ReminderOffset offset) {
        switch (offset) {
            case MINUTES_15: return R.string.reminder_15_min;
            case HOUR_1: return R.string.reminder_1_hour;
            case DAY_1: return R.string.reminder_1_day;
            default: return R.string.reminder_at_time;
        }
    }

    @StringRes
    public static int emptyTitle(@NonNull TaskTab tab) {
        switch (tab) {
            case UPCOMING: return R.string.tasks_empty_upcoming_title;
            case OVERDUE: return R.string.tasks_empty_overdue_title;
            case ALL: return R.string.tasks_empty_all_title;
            default: return R.string.tasks_empty_today_title;
        }
    }

    @StringRes
    public static int emptyMessage(@NonNull TaskTab tab) {
        switch (tab) {
            case UPCOMING: return R.string.tasks_empty_upcoming_message;
            case OVERDUE: return R.string.tasks_empty_overdue_message;
            case ALL: return R.string.tasks_empty_all_message;
            default: return R.string.tasks_empty_today_message;
        }
    }

    @ColorInt
    public static int priorityColor(@NonNull Context context, @NonNull TaskPriority priority) {
        return themeColor(context, priorityAttr(priority));
    }

    @ColorInt
    public static int themeColor(@NonNull Context context, @AttrRes int attr) {
        return MaterialColors.getColor(context, attr, 0xFF808080);
    }

    @AttrRes
    private static int priorityAttr(TaskPriority priority) {
        switch (priority) {
            case LOW: return R.attr.nxColorPriorityLow;
            case HIGH: return R.attr.nxColorPriorityHigh;
            case URGENT: return R.attr.nxColorPriorityUrgent;
            default: return R.attr.nxColorPriorityMedium;
        }
    }
}
