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
import androidx.work.ListenableWorker;
import androidx.work.testing.TestListenableWorkerBuilder;

import com.nexora.app.NexoraApp;
import com.nexora.app.core.work.RescheduleRemindersWorker;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;

/** The reminder chain end to end on a real device: alarm → receiver → notification, and boot restore. */
@RunWith(AndroidJUnit4.class)
public class ReminderPipelineTest {

    private Context context;
    private AppContainer container;
    private NotificationManager notifications;
    private final java.util.List<Long> createdIds = new java.util.ArrayList<>();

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
        for (long id : createdIds) {
            container.reminderScheduler().cancel(id);
            container.database().taskDao().deleteById(id);
        }
        notifications.cancelAll();
    }

    private long insertTask(String title, TaskStatus status, Long reminderAt) {
        TaskEntity task = new TaskEntity();
        task.uuid = UUID.randomUUID().toString();
        task.title = title;
        task.status = status;
        task.categoryId = container.database().taskCategoryDao().getAll().get(0).id;
        task.reminderAt = reminderAt;
        task.createdAt = container.clock().nowMillis();
        task.updatedAt = task.createdAt;
        long id = container.database().taskDao().insert(task);
        createdIds.add(id);
        return id;
    }

    /** Same intent the scheduler builds; PendingIntents are matched on action, data and component. */
    private PendingIntent existingAlarm(long taskId) {
        Intent intent = new Intent(context, TaskReminderReceiver.class)
                .setAction(TaskReminderReceiver.ACTION_TASK_REMINDER)
                .setData(Uri.parse("nexora://task/" + taskId));
        return PendingIntent.getBroadcast(context, (int) taskId, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
    }

    private void fireReminder(long taskId) {
        context.sendBroadcast(new Intent(context, TaskReminderReceiver.class)
                .setAction(TaskReminderReceiver.ACTION_TASK_REMINDER)
                .putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId));
    }

    private boolean waitForNotification(long taskId, long timeoutMillis) {
        long deadline = SystemClock.uptimeMillis() + timeoutMillis;
        while (SystemClock.uptimeMillis() < deadline) {
            for (StatusBarNotification n : notifications.getActiveNotifications()) {
                if (n.getId() == (int) taskId) {
                    return true;
                }
            }
            SystemClock.sleep(100);
        }
        return false;
    }

    @Test
    public void schedule_createsAnAlarm_andCancelRemovesIt() {
        long taskId = 987_001L;
        assertNull(existingAlarm(taskId));

        container.reminderScheduler().schedule(taskId, System.currentTimeMillis() + 3_600_000L);
        assertNotNull("alarm should exist after schedule()", existingAlarm(taskId));

        container.reminderScheduler().cancel(taskId);
        assertNull("alarm should be gone after cancel()", existingAlarm(taskId));
    }

    @Test
    public void schedulingAgain_replacesTheSameAlarmInsteadOfAddingAnother() {
        long taskId = 987_002L;
        container.reminderScheduler().schedule(taskId, System.currentTimeMillis() + 3_600_000L);
        container.reminderScheduler().schedule(taskId, System.currentTimeMillis() + 7_200_000L);
        container.reminderScheduler().cancel(taskId);
        assertNull("one cancel must remove it, so there was only one alarm", existingAlarm(taskId));
    }

    @Test
    public void receiver_postsANotification_forAnOpenTask() {
        long id = insertTask("Call the bank", TaskStatus.PENDING, System.currentTimeMillis() + 60_000L);
        fireReminder(id);
        assertTrue("a notification with the task id should appear", waitForNotification(id, 5_000));

        StatusBarNotification posted = null;
        for (StatusBarNotification n : notifications.getActiveNotifications()) {
            if (n.getId() == (int) id) posted = n;
        }
        assertNotNull(posted);
        assertEquals("Call the bank", posted.getNotification().extras.getString("android.title"));
        assertEquals(NotificationChannels.TASK_REMINDERS, posted.getNotification().getChannelId());
        assertNotNull("tapping must open the app", posted.getNotification().contentIntent);
    }

    @Test
    public void receiver_staysSilent_forACompletedTask() {
        long id = insertTask("Already done", TaskStatus.COMPLETED, System.currentTimeMillis() + 60_000L);
        fireReminder(id);
        assertFalse("completed tasks must not notify", waitForNotification(id, 2_000));
    }

    @Test
    public void receiver_staysSilent_forAnUnknownTask() {
        fireReminder(987_099L);
        assertFalse(waitForNotification(987_099L, 1_500));
    }

    @Test
    public void bootWorker_restoresAlarmsOfOpenTasksWithFutureReminders() throws Exception {
        long future = insertTask("Future", TaskStatus.PENDING, System.currentTimeMillis() + 3_600_000L);
        long past = insertTask("Past", TaskStatus.PENDING, System.currentTimeMillis() - 3_600_000L);
        long done = insertTask("Done", TaskStatus.COMPLETED, System.currentTimeMillis() + 3_600_000L);
        for (long id : new long[]{future, past, done}) {
            container.reminderScheduler().cancel(id); // simulate alarms lost at reboot
        }

        ListenableWorker.Result result = TestListenableWorkerBuilder
                .from(context, RescheduleRemindersWorker.class).build().doWork();

        assertEquals(ListenableWorker.Result.success(), result);
        assertNotNull("future reminder restored", existingAlarm(future));
        assertNull("past reminder not restored", existingAlarm(past));
        assertNull("completed task not restored", existingAlarm(done));
    }
}
