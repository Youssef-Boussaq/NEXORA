package com.nexora.app.feature.tasks.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.tasks.data.TaskEntity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** The seven days (Monday to Sunday) shown by the planner's week strip. */
public final class WeekDays {

    public static final class Day {
        @NonNull public final LocalDate date;
        /** Open tasks due that day. */
        public final int openTasks;
        public final boolean selected;
        public final boolean today;

        Day(@NonNull LocalDate date, int openTasks, boolean selected, boolean today) {
            this.date = date;
            this.openTasks = openTasks;
            this.selected = selected;
            this.today = today;
        }
    }

    private WeekDays() {
    }

    /** The week that contains {@code selected}. */
    @NonNull
    public static List<Day> of(@NonNull List<TaskEntity> tasks, @NonNull LocalDate selected, @NonNull LocalDate today) {
        LocalDate monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<Day> days = new ArrayList<>(7);
        for (int i = 0; i < 7; i++) {
            LocalDate date = monday.plusDays(i);
            int open = 0;
            for (TaskEntity task : tasks) {
                if (task.status.isOpen() && TaskRules.isDueOn(task, date)) {
                    open++;
                }
            }
            days.add(new Day(date, open, date.equals(selected), date.equals(today)));
        }
        return days;
    }
}
