package com.nexora.app.feature.tasks.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.TestLock;
import com.nexora.app.TestProfile;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.tasks.data.TaskEntity;
import com.nexora.app.feature.tasks.domain.TaskStatus;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** The home-screen widget: its list, its lock behaviour and its check boxes. */
@RunWith(AndroidJUnit4.class)
public class TaskWidgetTest {

    private Context context;
    private AppContainer container;

    @Before
    public void start() {
        context = ApplicationProvider.getApplicationContext();
        container = NexoraApp.container(context);
        TestProfile.markOnboarded(container);
        TestLock.reset(container);
        container.database().getOpenHelper().getWritableDatabase().execSQL("DELETE FROM task");
    }

    @After
    public void cleanUp() {
        TestLock.reset(container);
        container.database().getOpenHelper().getWritableDatabase().execSQL("DELETE FROM task");
    }

    private TaskEntity insertTask(String title, int dayOffset, TaskStatus status) {
        TaskEntity task = new TaskEntity();
        task.uuid = UUID.randomUUID().toString();
        task.title = title;
        task.status = status;
        task.categoryId = container.database().taskCategoryDao().getAll().get(0).id;
        task.dueDate = (int) container.clock().today().plusDays(dayOffset).toEpochDay();
        task.createdAt = container.clock().nowMillis();
        task.updatedAt = task.createdAt;
        task.id = container.database().taskDao().insert(task);
        return task;
    }

    private View inflate(android.widget.RemoteViews views) {
        AtomicReference<View> result = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> result.set(views.apply(context, new FrameLayout(context))));
        return result.get();
    }

    @Test
    public void theList_hasTodayAndOverdueOpenTasks_oldestFirst() {
        insertTask("Today task", 0, TaskStatus.PENDING);
        insertTask("Overdue task", -2, TaskStatus.PENDING);
        insertTask("Tomorrow task", 1, TaskStatus.PENDING);
        insertTask("Done today", 0, TaskStatus.COMPLETED);
        insertTask("Cancelled", 0, TaskStatus.CANCELLED);

        TodayTasksWidgetService.Factory factory = new TodayTasksWidgetService.Factory(context);
        factory.onDataSetChanged();
        assertEquals(2, factory.getCount());

        TextView first = inflate(factory.getViewAt(0)).findViewById(R.id.widget_item_title);
        TextView firstDetail = inflate(factory.getViewAt(0)).findViewById(R.id.widget_item_detail);
        TextView second = inflate(factory.getViewAt(1)).findViewById(R.id.widget_item_title);
        assertEquals("Overdue task", first.getText().toString());
        assertEquals(context.getString(R.string.task_overdue), firstDetail.getText().toString());
        assertEquals("Today task", second.getText().toString());
        assertTrue(factory.hasStableIds());
    }

    /** The launcher inflates these as RemoteViews: a view class that widgets may not use makes them fail to load. */
    @Test
    public void everyWidgetLayout_inflatesAsRemoteViews() {
        int[] layouts = {R.layout.widget_today, R.layout.widget_habits, R.layout.widget_item, R.layout.widget_preview,
                R.layout.widget_preview_row};
        for (int layout : layouts) {
            assertNotNull("layout " + layout, inflate(new android.widget.RemoteViews(context.getPackageName(), layout)));
        }
    }

    @Test
    public void theWidget_showsOnlyALockedMessage_whileTheAppLockIsOn() throws Exception {
        insertTask("Secret title", 0, TaskStatus.PENDING);
        TestLock.enable(container, "2468");

        TodayTasksWidgetService.Factory factory = new TodayTasksWidgetService.Factory(context);
        factory.onDataSetChanged();
        assertEquals("no rows, so no titles, while locked", 0, factory.getCount());

        View widget = inflate(TodayTasksWidgetProvider.build(context, 1));
        assertEquals(View.VISIBLE, widget.findViewById(R.id.widget_locked).getVisibility());
        assertEquals(View.GONE, widget.findViewById(R.id.widget_list).getVisibility());
    }

    @Test
    public void theWidget_showsTheListWhenThereIsNoLock() {
        View widget = inflate(TodayTasksWidgetProvider.build(context, 1));
        assertEquals(View.GONE, widget.findViewById(R.id.widget_locked).getVisibility());
        // no adapter in this test, so the list is empty and its empty view takes over
        assertEquals(View.VISIBLE, widget.findViewById(R.id.widget_empty).getVisibility());
        assertNotNull(widget.findViewById(R.id.widget_date));
    }

    @Test
    public void aCheckBox_completesItsTask() throws Exception {
        TaskEntity task = insertTask("Tick me", 0, TaskStatus.PENDING);
        sendComplete(task.id);
        assertTrue("the task becomes completed", waitForStatus(task.id, TaskStatus.COMPLETED));
    }

    @Test
    public void aCheckBox_doesNothing_whileTheAppLockIsOn() throws Exception {
        TaskEntity task = insertTask("Locked task", 0, TaskStatus.PENDING);
        TestLock.enable(container, "2468");
        sendComplete(task.id);
        Thread.sleep(2_000);
        assertEquals(TaskStatus.PENDING, container.database().taskDao().getById(task.id).status);
    }

    @Test
    public void otherActionsAndMissingIds_areIgnored() throws Exception {
        TaskEntity task = insertTask("Safe", 0, TaskStatus.PENDING);
        context.sendBroadcast(new Intent(context, TaskWidgetActionReceiver.class)
                .setAction("some.other.action").putExtra(TaskWidgetActionReceiver.EXTRA_TASK_ID, task.id));
        context.sendBroadcast(new Intent(context, TaskWidgetActionReceiver.class)
                .setAction(TaskWidgetActionReceiver.ACTION_COMPLETE));
        Thread.sleep(2_000);
        assertEquals(TaskStatus.PENDING, container.database().taskDao().getById(task.id).status);
    }

    @Test
    public void theReceiverAndTheService_areNotOpenToOtherApps() throws Exception {
        android.content.pm.PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(),
                android.content.pm.PackageManager.GET_RECEIVERS | android.content.pm.PackageManager.GET_SERVICES);
        boolean checkedReceiver = false;
        for (android.content.pm.ActivityInfo receiver : info.receivers) {
            if (receiver.name.endsWith("TaskWidgetActionReceiver")) {
                assertFalse(receiver.exported);
                checkedReceiver = true;
            }
        }
        assertTrue(checkedReceiver);
        boolean checkedService = false;
        for (android.content.pm.ServiceInfo service : info.services) {
            if (service.name.endsWith("TodayTasksWidgetService")) {
                assertFalse(service.exported);
                assertEquals("android.permission.BIND_REMOTEVIEWS", service.permission);
                checkedService = true;
            }
        }
        assertTrue(checkedService);
    }

    private void sendComplete(long taskId) {
        context.sendBroadcast(new Intent(context, TaskWidgetActionReceiver.class)
                .setAction(TaskWidgetActionReceiver.ACTION_COMPLETE)
                .putExtra(TaskWidgetActionReceiver.EXTRA_TASK_ID, taskId));
    }

    private boolean waitForStatus(long taskId, TaskStatus status) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (SystemClock.uptimeMillis() < deadline) {
            if (container.database().taskDao().getById(taskId).status == status) return true;
            Thread.sleep(100);
        }
        return false;
    }
}
