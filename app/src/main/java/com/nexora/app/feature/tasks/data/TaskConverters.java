package com.nexora.app.feature.tasks.data;

import androidx.annotation.NonNull;
import androidx.room.TypeConverter;

import com.nexora.app.feature.tasks.domain.RecurrenceType;
import com.nexora.app.feature.tasks.domain.TaskPriority;
import com.nexora.app.feature.tasks.domain.TaskStatus;

/** Stores task enums as their names, so reordering an enum never corrupts saved data. */
public final class TaskConverters {

    @TypeConverter
    @NonNull
    public static String priorityToString(@NonNull TaskPriority priority) {
        return priority.name();
    }

    @TypeConverter
    @NonNull
    public static TaskPriority priorityFromString(@NonNull String value) {
        return TaskPriority.valueOf(value);
    }

    @TypeConverter
    @NonNull
    public static String recurrenceToString(@NonNull RecurrenceType type) {
        return type.name();
    }

    @TypeConverter
    @NonNull
    public static RecurrenceType recurrenceFromString(@NonNull String value) {
        return RecurrenceType.valueOf(value);
    }

    @TypeConverter
    @NonNull
    public static String statusToString(@NonNull TaskStatus status) {
        return status.name();
    }

    @TypeConverter
    @NonNull
    public static TaskStatus statusFromString(@NonNull String value) {
        return TaskStatus.valueOf(value);
    }
}
