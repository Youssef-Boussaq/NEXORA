package com.nexora.app.core.notification;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.nexora.app.MainActivity;
import com.nexora.app.R;
import com.nexora.app.core.money.CurrencyCode;
import com.nexora.app.core.money.Money;
import com.nexora.app.core.money.MoneyFormatter;
import com.nexora.app.feature.finance.data.BillReminderNotifier;

import java.util.Locale;

/** Shows "bill due soon" reminders. Silent when notifications are switched off. */
public final class BillNotifications implements BillReminderNotifier {

    /** Notification ids for bills start here: tasks use their own id, budgets 1 000 000, habits 2 000 000. */
    private static final int ID_OFFSET = 3_000_000;

    private final Context context;

    public BillNotifications(@NonNull Context context) {
        this.context = context.getApplicationContext();
    }

    @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled()
    @Override
    public void notifyDueSoon(long recurringId, String name, long amountMinor, int dueEpochDay, int daysLeft) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!manager.areNotificationsEnabled()) {
            return;
        }
        String amount = new MoneyFormatter(Locale.getDefault()).format(Money.ofMinor(amountMinor, CurrencyCode.DEFAULT));
        String when = daysLeft <= 0 ? context.getString(R.string.bill_due_today)
                : context.getResources().getQuantityString(R.plurals.bill_due_in_days, daysLeft, daysLeft);
        Intent open = new Intent(context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_FINANCE, true);
        PendingIntent contentIntent = PendingIntent.getActivity(context, (int) (ID_OFFSET + recurringId), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NotificationChannels.BILL_REMINDERS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notification_bill_title, name))
                .setContentText(context.getString(R.string.notification_bill_text, amount, when))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);
        manager.notify((int) (ID_OFFSET + recurringId), builder.build());
    }
}
