package com.nexora.app.feature.habits.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.TestLock;
import com.nexora.app.TestProfile;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.habits.data.HabitCompletionEntity;
import com.nexora.app.feature.habits.data.HabitEntity;
import com.nexora.app.feature.habits.domain.HabitFrequency;
import com.nexora.app.feature.habits.domain.HabitSchedule;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.DayOfWeek;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** The habits widget: its rows, its lock behaviour and its check boxes. */
@RunWith(AndroidJUnit4.class)
public class HabitWidgetTest {

    private Context context;
    private AppContainer container;

    @Before
    public void start() {
        context = ApplicationProvider.getApplicationContext();
        container = NexoraApp.container(context);
        TestProfile.markOnboarded(container);
        TestLock.reset(container);
        container.database().getOpenHelper().getWritableDatabase().execSQL("DELETE FROM habit");
    }

    @After
    public void cleanUp() {
        TestLock.reset(container);
        container.database().getOpenHelper().getWritableDatabase().execSQL("DELETE FROM habit");
    }

    private HabitEntity insertHabit(String name, int target, String unit) {
        HabitEntity h = new HabitEntity();
        h.uuid = UUID.randomUUID().toString();
        h.name = name;
        h.targetCount = target;
        h.targetUnit = unit;
        h.startDate = (int) container.clock().today().minusDays(10).toEpochDay();
        h.createdAt = container.clock().nowMillis();
        h.updatedAt = h.createdAt;
        h.id = container.database().habitDao().insert(h);
        return h;
    }

    private void setCount(long habitId, int count) {
        HabitCompletionEntity c = new HabitCompletionEntity();
        c.habitId = habitId;
        c.date = (int) container.clock().today().toEpochDay();
        c.count = count;
        c.completedAt = container.clock().nowMillis();
        container.database().habitDao().upsertCompletion(c);
    }

    private int count(long habitId) {
        HabitCompletionEntity c = container.database().habitDao().getCompletion(habitId,
                (int) container.clock().today().toEpochDay());
        return c == null ? 0 : c.count;
    }

    private View inflate(RemoteViews views) {
        AtomicReference<View> result = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> result.set(views.apply(context, new FrameLayout(context))));
        return result.get();
    }

    private void sendAdd(long habitId) {
        context.sendBroadcast(new Intent(context, HabitWidgetActionReceiver.class)
                .setAction(HabitWidgetActionReceiver.ACTION_ADD)
                .putExtra(HabitWidgetActionReceiver.EXTRA_HABIT_ID, habitId));
    }

    private boolean waitForCount(long habitId, int wanted) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (SystemClock.uptimeMillis() < deadline) {
            if (count(habitId) == wanted) return true;
            Thread.sleep(100);
        }
        return false;
    }

    @Test
    public void theList_hasTheHabitsDueToday_thatAreNotDoneYet() {
        insertHabit("Read", 1, "");
        HabitEntity water = insertHabit("Drink water", 8, "glasses");
        setCount(water.id, 3);
        HabitEntity done = insertHabit("Stretch", 1, "");
        setCount(done.id, 1);
        HabitEntity archived = insertHabit("Old", 1, "");
        archived.isArchived = true;
        container.database().habitDao().update(archived);
        HabitEntity otherDay = insertHabit("Gym", 1, "");
        otherDay.frequencyType = HabitFrequency.WEEKLY_DAYS;
        otherDay.daysOfWeekMask = HabitSchedule.dayBit(container.clock().today().plusDays(1).getDayOfWeek());
        container.database().habitDao().update(otherDay);

        TodayHabitsWidgetService.Factory factory = new TodayHabitsWidgetService.Factory(context);
        factory.onDataSetChanged();
        assertEquals(2, factory.getCount()); // Drink water and Read

        StringBuilder titles = new StringBuilder();
        String waterDetail = "";
        for (int i = 0; i < factory.getCount(); i++) {
            View row = inflate(factory.getViewAt(i));
            String title = ((TextView) row.findViewById(R.id.widget_item_title)).getText().toString();
            titles.append(title).append('|');
            if (title.equals("Drink water")) {
                waterDetail = ((TextView) row.findViewById(R.id.widget_item_detail)).getText().toString();
            }
        }
        assertTrue(titles.toString(), titles.toString().contains("Read") && titles.toString().contains("Drink water"));
        assertEquals("3 of 8 glasses", waterDetail);
        assertTrue(factory.hasStableIds());
    }

    @Test
    public void whileTheAppLockIsOn_theWidgetShowsOnlyALockedMessage() throws Exception {
        insertHabit("Secret habit", 1, "");
        TestLock.enable(container, "2468");
        TodayHabitsWidgetService.Factory factory = new TodayHabitsWidgetService.Factory(context);
        factory.onDataSetChanged();
        assertEquals(0, factory.getCount());

        View widget = inflate(TodayHabitsWidgetProvider.build(context, 1));
        assertEquals(View.VISIBLE, widget.findViewById(R.id.widget_locked).getVisibility());
        assertEquals(View.GONE, widget.findViewById(R.id.widget_list).getVisibility());
    }

    @Test
    public void theWidgetShowsItsListWhenThereIsNoLock() {
        View widget = inflate(TodayHabitsWidgetProvider.build(context, 1));
        assertEquals(View.GONE, widget.findViewById(R.id.widget_locked).getVisibility());
        assertEquals(View.VISIBLE, widget.findViewById(R.id.widget_empty).getVisibility()); // no adapter here
    }

    @Test
    public void aCheckBox_addsOne_untilTheGoalIsReached() throws Exception {
        HabitEntity water = insertHabit("Drink water", 2, "glasses");
        sendAdd(water.id);
        assertTrue(waitForCount(water.id, 1));
        sendAdd(water.id);
        assertTrue(waitForCount(water.id, 2));
        sendAdd(water.id); // done: the widget never undoes
        Thread.sleep(2_000);
        assertEquals(2, count(water.id));
    }

    @Test
    public void aCheckBox_doesNothing_whileLocked_orForAHabitNotDueToday() throws Exception {
        HabitEntity read = insertHabit("Read", 1, "");
        HabitEntity gym = insertHabit("Gym", 1, "");
        gym.frequencyType = HabitFrequency.WEEKLY_DAYS;
        DayOfWeek tomorrow = container.clock().today().plusDays(1).getDayOfWeek();
        gym.daysOfWeekMask = HabitSchedule.dayBit(tomorrow);
        container.database().habitDao().update(gym);
        sendAdd(gym.id);
        Thread.sleep(2_000);
        assertEquals(0, count(gym.id));

        TestLock.enable(container, "2468");
        sendAdd(read.id);
        Thread.sleep(2_000);
        assertEquals(0, count(read.id));
    }

    @Test
    public void otherActionsAndMissingIds_areIgnored() throws Exception {
        HabitEntity read = insertHabit("Read", 1, "");
        context.sendBroadcast(new Intent(context, HabitWidgetActionReceiver.class)
                .setAction("some.other.action").putExtra(HabitWidgetActionReceiver.EXTRA_HABIT_ID, read.id));
        context.sendBroadcast(new Intent(context, HabitWidgetActionReceiver.class)
                .setAction(HabitWidgetActionReceiver.ACTION_ADD));
        Thread.sleep(2_000);
        assertEquals(0, count(read.id));
    }

    @Test
    public void theReceiverAndTheService_areNotOpenToOtherApps() throws Exception {
        android.content.pm.PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(),
                android.content.pm.PackageManager.GET_RECEIVERS | android.content.pm.PackageManager.GET_SERVICES);
        boolean receiver = false;
        for (android.content.pm.ActivityInfo r : info.receivers) {
            if (r.name.endsWith("HabitWidgetActionReceiver") || r.name.endsWith("HabitReminderReceiver")) {
                assertFalse(r.name, r.exported);
                receiver = true;
            }
        }
        assertTrue(receiver);
        boolean service = false;
        for (android.content.pm.ServiceInfo s : info.services) {
            if (s.name.endsWith("TodayHabitsWidgetService")) {
                assertFalse(s.exported);
                assertEquals("android.permission.BIND_REMOTEVIEWS", s.permission);
                service = true;
            }
        }
        assertTrue(service);
    }
}
