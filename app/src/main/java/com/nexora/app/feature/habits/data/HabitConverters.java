package com.nexora.app.feature.habits.data;

import androidx.annotation.NonNull;
import androidx.room.TypeConverter;

import com.nexora.app.feature.habits.domain.HabitCategory;
import com.nexora.app.feature.habits.domain.HabitFrequency;

/** Stores habit enums as their names, so reordering an enum never corrupts saved data. */
public final class HabitConverters {

    @TypeConverter
    @NonNull
    public static String categoryToString(@NonNull HabitCategory category) {
        return category.name();
    }

    @TypeConverter
    @NonNull
    public static HabitCategory categoryFromString(@NonNull String value) {
        return HabitCategory.valueOf(value);
    }

    @TypeConverter
    @NonNull
    public static String frequencyToString(@NonNull HabitFrequency frequency) {
        return frequency.name();
    }

    @TypeConverter
    @NonNull
    public static HabitFrequency frequencyFromString(@NonNull String value) {
        return HabitFrequency.valueOf(value);
    }
}
