package com.nexora.app.feature.habits.domain;

import static com.nexora.app.feature.habits.TestHabits.TODAY;
import static com.nexora.app.feature.habits.TestHabits.completion;
import static com.nexora.app.feature.habits.TestHabits.daily;
import static com.nexora.app.feature.habits.TestHabits.weekly;
import static com.nexora.app.feature.habits.TestHabits.withTarget;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;

import org.junit.Test;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HabitListBuilderTest {

    private static List<String> layout(List<HabitListItem> items) {
        List<String> out = new ArrayList<>();
        for (HabitListItem item : items) {
            out.add(item.type == HabitListItem.Type.HEADER ? "[" + item.section + "]" : item.row.habit.name);
        }
        return out;
    }

    private final HabitEntity readBook = daily(1, "Read", -10);
    private final HabitEntity water = withTarget(daily(2, "Water", -10), 8);
    private final HabitEntity gym = weekly(3, "Gym", -10, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY); // not due Monday
    private final HabitEntity old = archived(daily(4, "Old habit", -50));

    private static HabitEntity archived(HabitEntity h) {
        h.isArchived = true;
        return h;
    }

    private final List<HabitEntity> habits = Arrays.asList(readBook, water, gym, old);

    @Test
    public void sections_dueFirst_thenOthers_archivedHiddenByDefault() {
        List<HabitListItem> items = HabitListBuilder.build(habits, new ArrayList<>(), TODAY, false);
        assertEquals(Arrays.asList("[DUE_TODAY]", "Read", "Water", "[OTHER]", "Gym"), layout(items));
    }

    @Test
    public void archivedHabits_appearLastWhenRequested() {
        List<HabitListItem> items = HabitListBuilder.build(habits, new ArrayList<>(), TODAY, true);
        assertEquals(Arrays.asList("[DUE_TODAY]", "Read", "Water", "[OTHER]", "Gym", "[ARCHIVED]", "Old habit"),
                layout(items));
    }

    @Test
    public void inTheDueSection_unfinishedHabitsComeBeforeFinishedOnes() {
        List<HabitCompletionEntity> completions = Arrays.asList(completion(1, 0, 1)); // "Read" done today
        List<HabitListItem> items = HabitListBuilder.build(habits, completions, TODAY, false);
        assertEquals(Arrays.asList("[DUE_TODAY]", "Water", "Read", "[OTHER]", "Gym"), layout(items));
    }

    @Test
    public void emptyHabitList_givesEmptyList() {
        assertTrue(HabitListBuilder.build(new ArrayList<>(), new ArrayList<>(), TODAY, true).isEmpty());
    }

    @Test
    public void rows_carryTodaysCount_streak_andWeek() {
        List<HabitCompletionEntity> completions = Arrays.asList(
                completion(1, -2, 1), completion(1, -1, 1), completion(1, 0, 1), completion(2, 0, 3));
        List<HabitRowModel> rows = HabitListBuilder.rows(habits, completions, TODAY);

        HabitRowModel read = rows.get(0);
        assertEquals(3, read.currentStreak);
        assertTrue(read.doneToday);
        assertTrue(read.scheduledToday);
        assertEquals(7, read.week.size());
        assertEquals(DayState.DONE, read.week.get(6));

        HabitRowModel waterRow = rows.get(1);
        assertEquals(3, waterRow.todayCount);
        assertFalse(waterRow.doneToday); // 3 of 8
        assertEquals(DayState.PARTIAL, waterRow.week.get(6));

        assertFalse(rows.get(2).scheduledToday); // Gym is not due on Monday
    }

    @Test
    public void summary_countsActiveHabitsAndTodaysProgress() {
        List<HabitCompletionEntity> completions = Arrays.asList(completion(1, 0, 1));
        HabitListBuilder.Summary s = HabitListBuilder.summary(habits, completions, TODAY);
        assertEquals(3, s.activeHabits);   // Read, Water, Gym (archived excluded)
        assertEquals(2, s.dueToday);       // Read and Water
        assertEquals(1, s.doneToday);
        assertEquals(50, s.percent());
    }

    @Test
    public void summary_withNothingDue_hasZeroPercentNotAnError() {
        HabitListBuilder.Summary s = HabitListBuilder.summary(Arrays.asList(gym), new ArrayList<>(), TODAY);
        assertEquals(1, s.activeHabits);
        assertEquals(0, s.dueToday);
        assertEquals(0, s.percent());
    }

    @Test
    public void listItems_haveStableKeysAndDetectChanges() {
        HabitRowModel row = HabitListBuilder.rows(Arrays.asList(readBook), new ArrayList<>(), TODAY).get(0);
        HabitListItem item = HabitListItem.habit(HabitListItem.Section.DUE_TODAY, row);
        assertEquals("habit:1", item.key());
        assertEquals("h:OTHER", HabitListItem.header(HabitListItem.Section.OTHER).key());

        HabitRowModel doneRow = HabitListBuilder.rows(Arrays.asList(readBook),
                Arrays.asList(completion(1, 0, 1)), TODAY).get(0);
        assertTrue(item.sameContent(HabitListItem.habit(HabitListItem.Section.DUE_TODAY, row)));
        assertFalse(item.sameContent(HabitListItem.habit(HabitListItem.Section.DUE_TODAY, doneRow)));
    }
}
