package com.nexora.app.core.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.nexora.app.NexoraApp;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.MonthKey;
import com.nexora.app.feature.finance.domain.TransactionType;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.YearMonth;
import java.util.UUID;

/** The budget alert chain on a real device: save a budget, spend past 80% and 100%, see the notifications. */
@RunWith(AndroidJUnit4.class)
public class BudgetAlertPipelineTest {

    private Context context;
    private AppContainer container;
    private NotificationManager notifications;
    private long foodId;
    private int month;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        container = NexoraApp.container(context);
        notifications = context.getSystemService(NotificationManager.class);
        InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .grantRuntimePermission(context.getPackageName(), Manifest.permission.POST_NOTIFICATIONS);
        androidx.sqlite.db.SupportSQLiteDatabase sql = container.database().getOpenHelper().getWritableDatabase();
        sql.execSQL("DELETE FROM budget");
        sql.execSQL("DELETE FROM transactions");
        notifications.cancelAll();
        for (FinanceCategoryEntity c : container.database().financeDao().getCategories()) {
            if (c.type == TransactionType.EXPENSE && c.name.equals("Food")) foodId = c.id;
        }
        month = MonthKey.of(YearMonth.from(container.clock().today()));
    }

    @After
    public void tearDown() {
        androidx.sqlite.db.SupportSQLiteDatabase sql = container.database().getOpenHelper().getWritableDatabase();
        sql.execSQL("DELETE FROM budget");
        sql.execSQL("DELETE FROM transactions");
        notifications.cancelAll();
    }

    private void saveBudget(long limitMinor) {
        BudgetEntity b = new BudgetEntity();
        b.month = month;
        b.categoryId = foodId;
        b.limitMinor = limitMinor;
        container.financeRepository().saveBudget(b, r -> assertTrue(String.valueOf(r.getError()), r.isSuccess()));
    }

    private void spend(long amountMinor) {
        FinanceTransactionEntity t = new FinanceTransactionEntity();
        t.uuid = UUID.randomUUID().toString();
        t.type = TransactionType.EXPENSE;
        t.amountMinor = amountMinor;
        t.categoryId = foodId;
        t.date = (int) container.clock().today().toEpochDay();
        container.financeRepository().saveTransaction(t, r -> assertTrue(String.valueOf(r.getError()), r.isSuccess()));
    }

    private StatusBarNotification waitForAlert() throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 5_000;
        while (SystemClock.uptimeMillis() < deadline) {
            StatusBarNotification[] active = notifications.getActiveNotifications();
            for (StatusBarNotification n : active) {
                if (NotificationChannels.BUDGET_ALERTS.equals(n.getNotification().getChannelId())) return n;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("no budget alert was posted");
    }

    private int alertCount() {
        int count = 0;
        for (StatusBarNotification n : notifications.getActiveNotifications()) {
            if (NotificationChannels.BUDGET_ALERTS.equals(n.getNotification().getChannelId())) count++;
        }
        return count;
    }

    private static String title(StatusBarNotification n) {
        return n.getNotification().extras.getString(Notification.EXTRA_TITLE);
    }

    @Test
    public void crossingEightyThenOneHundredPercent_postsAWarningThenReplacesItWithAnExceededAlert() throws Exception {
        saveBudget(100_000);
        spend(50_000);
        SystemClock.sleep(300);
        assertEquals(0, alertCount()); // 50% is silent

        spend(35_000); // 85%
        StatusBarNotification warning = waitForAlert();
        assertTrue(title(warning), title(warning).contains("Food"));
        assertTrue(title(warning), title(warning).toLowerCase().contains("close"));

        spend(500); // still a warning: must not post another
        SystemClock.sleep(300);
        assertEquals(1, alertCount());

        spend(20_000); // 105.5%
        long deadline = SystemClock.uptimeMillis() + 5_000;
        while (!title(waitForAlert()).toLowerCase().contains("exceeded") && SystemClock.uptimeMillis() < deadline) {
            Thread.sleep(100);
        }
        assertTrue(title(waitForAlert()).toLowerCase().contains("exceeded"));
        assertEquals(1, alertCount()); // the exceeded alert replaced the warning (same id)
    }
}
