package com.nexora.app.feature.habits.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/** One row of the habits list: a section header or a habit. */
public final class HabitListItem {

    public enum Type { HEADER, HABIT }

    /** The three sections of the list. */
    public enum Section { DUE_TODAY, OTHER, ARCHIVED }

    @NonNull public final Type type;
    @NonNull public final Section section;
    @Nullable public final HabitRowModel row;

    private HabitListItem(@NonNull Type type, @NonNull Section section, @Nullable HabitRowModel row) {
        this.type = type;
        this.section = section;
        this.row = row;
    }

    @NonNull
    public static HabitListItem header(@NonNull Section section) {
        return new HabitListItem(Type.HEADER, section, null);
    }

    @NonNull
    public static HabitListItem habit(@NonNull Section section, @NonNull HabitRowModel row) {
        return new HabitListItem(Type.HABIT, section, row);
    }

    @NonNull
    public String key() {
        return type == Type.HEADER ? "h:" + section : "habit:" + Objects.requireNonNull(row).habit.id;
    }

    public boolean sameContent(@NonNull HabitListItem o) {
        if (type != o.type || section != o.section) return false;
        return type == Type.HEADER || Objects.requireNonNull(row).sameContent(Objects.requireNonNull(o.row));
    }
}
