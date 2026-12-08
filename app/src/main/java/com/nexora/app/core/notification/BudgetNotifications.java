package com.nexora.app.core.notification;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.nexora.app.MainActivity;
import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.core.money.MoneyFormatter;
import com.nexora.app.feature.finance.data.BudgetAlertNotifier;
import com.nexora.app.feature.finance.domain.BudgetEvaluator;

import java.util.Locale;

/** Shows the "approaching" and "exceeded" budget notifications. Silent if notifications are switched off. */
public final class BudgetNotifications implements BudgetAlertNotifier {

    /** Notification ids for budgets start here so they never clash with task reminder ids. */
    private static final int ID_OFFSET = 1_000_000;

    private final Context context;

    public BudgetNotifications(@NonNull Context context) {
        this.context = context.getApplicationContext();
    }

    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    @Override
    public void notifyBudget(long budgetId, @Nullable String categoryName, int level, long spentMinor, long limitMinor) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!manager.areNotificationsEnabled()) {
            return;
        }
        MoneyFormatter formatter = new MoneyFormatter(Locale.getDefault());
        String spent = formatter.format(Money.ofMinor(spentMinor, CurrencyCode.DEFAULT));
        String limit = formatter.format(Money.ofMinor(limitMinor, CurrencyCode.DEFAULT));
        boolean exceeded = level >= BudgetEvaluator.LEVEL_EXCEEDED;
        String title;
        if (categoryName == null) {
            title = context.getString(exceeded ? R.string.notification_budget_exceeded_overall
                    : R.string.notification_budget_warning_overall);
        } else {
            title = context.getString(exceeded ? R.string.notification_budget_exceeded_category
                    : R.string.notification_budget_warning_category, categoryName);
        }

        Intent open = new Intent(context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_FINANCE, true);
        PendingIntent contentIntent = PendingIntent.getActivity(context, (int) (ID_OFFSET + budgetId), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NotificationChannels.BUDGET_ALERTS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(context.getString(R.string.notification_budget_text, spent, limit))
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);
        manager.notify((int) (ID_OFFSET + budgetId), builder.build());
    }
}
