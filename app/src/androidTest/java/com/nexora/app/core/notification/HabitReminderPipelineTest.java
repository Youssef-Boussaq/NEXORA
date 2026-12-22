package com.nexora.app.core.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.nexora.app.NexoraApp;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Habit reminders end to end on a device: alarm → receiver → notification → next alarm. */
@RunWith(AndroidJUnit4.class)
public class HabitReminderPipelineTest {

    private Context context;
    private AppContainer container;
    private NotificationManager notifications;
    private final List<Long> created = new ArrayList<>();

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        container = NexoraApp.container(context);
        notifications = context.getSystemService(NotificationManager.class);
        InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .grantRuntimePermission(context.getPackageName(), Manifest.permission.POST_NOTIFICATIONS);
        notifications.cancelAll();
    }

    @After
    public void tearDown() {
        for (long id : created) {
            container.habitReminderScheduler().cancel(id);
            container.database().habitDao().deleteById(id);
        }
        notifications.cancelAll();
    }

    private HabitEntity newHabit(String name, Integer reminderMinutes) {
        HabitEntity habit = new HabitEntity();
        habit.uuid = UUID.randomUUID().toString();
        habit.name = name;
        habit.startDate = (int) container.clock().today().minusDays(10).toEpochDay();
        habit.reminderTime = reminderMinutes;
        habit.createdAt = container.clock().nowMillis();
        habit.updatedAt = habit.createdAt;
        return habit;
    }

    private long insert(HabitEntity habit) {
        long id = container.database().habitDao().insert(habit);
        created.add(id);
        return id;
    }

    private void markDone(long habitId) {
        HabitCompletionEntity record = new HabitCompletionEntity();
        record.habitId = habitId;
        record.date = (int) container.clock().today().toEpochDay();
        record.count = 1;
        record.completedAt = container.clock().nowMillis();
        container.database().habitDao().upsertCompletion(record);
    }

    private PendingIntent existingAlarm(long habitId) {
        Intent intent = new Intent(context, HabitReminderReceiver.class)
                .setAction(HabitReminderReceiver.ACTION_HABIT_REMINDER)
                .setData(Uri.parse("nexora://habit/" + habitId));
        return PendingIntent.getBroadcast(context, (int) habitId + 1_000_000, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
    }

    private void fire(long habitId) {
        context.sendBroadcast(new Intent(context, HabitReminderReceiver.class)
                .setAction(HabitReminderReceiver.ACTION_HABIT_REMINDER)
                .putExtra(HabitReminderReceiver.EXTRA_HABIT_ID, habitId));
    }

    private StatusBarNotification waitForNotification(long habitId, long timeoutMillis) {
        long deadline = SystemClock.uptimeMillis() + timeoutMillis;
        while (SystemClock.uptimeMillis() < deadline) {
            for (StatusBarNotification n : notifications.getActiveNotifications()) {
                if (n.getId() == (int) habitId + 2_000_000) return n;
            }
            SystemClock.sleep(100);
        }
        return null;
    }

    private boolean noNotificationFor(long habitId) {
        SystemClock.sleep(2_500);
        for (StatusBarNotification n : notifications.getActiveNotifications()) {
            if (n.getId() == (int) habitId + 2_000_000) return false;
        }
        return true;
    }

    private void awaitMain(java.util.function.Consumer<com.nexora.app.core.common.ResultCallback<Void>> call) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> call.accept(result -> done.countDown()));
        assertTrue(done.await(15, TimeUnit.SECONDS));
    }

    @Test
    public void schedule_createsAnAlarm_andCancelRemovesIt() {
        long habitId = 987_101L;
        assertNull(existingAlarm(habitId));
        container.habitReminderScheduler().schedule(habitId, System.currentTimeMillis() + 3_600_000L);
        assertNotNull(existingAlarm(habitId));
        container.habitReminderScheduler().cancel(habitId);
        assertNull(existingAlarm(habitId));
    }

    @Test
    public void aHabitAndATaskWithTheSameId_doNotShareAnAlarm() {
        long id = 987_102L;
        container.habitReminderScheduler().schedule(id, System.currentTimeMillis() + 3_600_000L);
        Intent taskIntent = new Intent(context, TaskReminderReceiver.class)
                .setAction(TaskReminderReceiver.ACTION_TASK_REMINDER)
                .setData(Uri.parse("nexora://task/" + id));
        assertNull(PendingIntent.getBroadcast(context, (int) id, taskIntent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE));
        container.habitReminderScheduler().cancel(id);
    }

    @Test
    public void receiver_notifiesForADueHabit_andSchedulesTheNextReminder() {
        long id = insert(newHabit("Stretch", 20 * 60));
        assertNull(existingAlarm(id));
        fire(id);
        StatusBarNotification posted = waitForNotification(id, 8_000);
        assertNotNull("a notification should appear", posted);
        assertEquals("Stretch", posted.getNotification().extras.getString(android.app.Notification.EXTRA_TITLE));
        assertNotNull("tapping it opens the habit", posted.getNotification().contentIntent);
        assertEquals(NotificationChannels.HABIT_REMINDERS, posted.getNotification().getChannelId());
        long deadline = SystemClock.uptimeMillis() + 8_000;
        while (existingAlarm(id) == null && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(100);
        assertNotNull("the chain goes on with the next reminder", existingAlarm(id));
    }

    @Test
    public void receiver_staysQuiet_whenTheHabitIsAlreadyDoneToday_butKeepsTheChain() {
        long id = insert(newHabit("Read", 20 * 60));
        markDone(id);
        fire(id);
        assertTrue(noNotificationFor(id));
        assertNotNull("the next reminder is still planned", existingAlarm(id));
    }

    @Test
    public void receiver_staysQuiet_forAnArchivedHabit_andEndsTheChain() {
        HabitEntity habit = newHabit("Old", 20 * 60);
        habit.isArchived = true;
        long id = insert(habit);
        fire(id);
        assertTrue(noNotificationFor(id));
        assertNull(existingAlarm(id));
    }

    @Test
    public void receiver_staysQuiet_onADayTheHabitIsNotDue() {
        HabitEntity habit = newHabit("Gym", 20 * 60);
        habit.frequencyType = HabitFrequency.WEEKLY_DAYS;
        DayOfWeek tomorrow = container.clock().today().plusDays(1).getDayOfWeek();
        habit.daysOfWeekMask = HabitSchedule.dayBit(tomorrow); // due tomorrow only
        long id = insert(habit);
        fire(id);
        assertTrue(noNotificationFor(id));
        assertNotNull("but tomorrow's reminder is planned", existingAlarm(id));
    }

    @Test
    public void receiver_doesNothing_forADeletedHabit() {
        long id = insert(newHabit("Gone", 20 * 60));
        container.database().habitDao().deleteById(id);
        fire(id);
        assertTrue(noNotificationFor(id));
        assertNull(existingAlarm(id));
    }

    @Test
    public void savingAHabitWithAReminder_setsTheAlarm_andArchivingRemovesIt() throws Exception {
        HabitEntity habit = newHabit("Walk", 6 * 60);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> { });
        final long[] id = {0};
        awaitMain(cb -> container.habitRepository().save(habit, result -> {
            id[0] = result.getValue() == null ? 0 : result.getValue();
            cb.onResult(com.nexora.app.core.common.Result.success(null));
        }));
        created.add(id[0]);
        assertNotNull(existingAlarm(id[0]));

        awaitMain(cb -> container.habitRepository().setArchived(id[0], true, cb));
        assertNull(existingAlarm(id[0]));
        awaitMain(cb -> container.habitRepository().setArchived(id[0], false, cb));
        assertNotNull(existingAlarm(id[0]));
        assertFalse(notifications.areNotificationsPaused());
    }
}
