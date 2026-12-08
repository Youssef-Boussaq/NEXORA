package com.nexora.app.feature.habits.ui;

import androidx.annotation.NonNull;

import com.nexora.app.feature.habits.domain.HabitListBuilder;
import com.nexora.app.feature.habits.domain.HabitListItem;

import java.time.LocalDate;
import java.util.List;

/** Everything the habits screen needs to render. Immutable. */
public final class HabitsUiState {

    @NonNull public final List<HabitListItem> items;
    @NonNull public final HabitListBuilder.Summary summary;
    @NonNull public final LocalDate today;
    /** False when no habit exists at all (shows the "first habit" empty state). */
    public final boolean hasAnyHabits;
    public final boolean showArchived;

    public HabitsUiState(@NonNull List<HabitListItem> items, @NonNull HabitListBuilder.Summary summary,
                         @NonNull LocalDate today, boolean hasAnyHabits, boolean showArchived) {
        this.items = items;
        this.summary = summary;
        this.today = today;
        this.hasAnyHabits = hasAnyHabits;
        this.showArchived = showArchived;
    }
}
