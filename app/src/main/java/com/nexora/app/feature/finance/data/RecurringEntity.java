package com.nexora.app.feature.finance.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.nexora.app.feature.finance.domain.TransactionType;
import com.nexora.app.feature.tasks.domain.RecurrenceType;

/**
 * A salary, a rent or a subscription that comes back by itself. When its date arrives the app adds the real
 * transaction and moves {@code nextDate} on; {@code remindDaysBefore} asks for a reminder before it is due.
 */
@Entity(tableName = "recurring_transaction")
public class RecurringEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public TransactionType type = TransactionType.EXPENSE;

    public long amountMinor;

    public long categoryId;

    public long accountId = AccountEntity.DEFAULT_ID;

    /** Shown as the note of every transaction it creates, and as its name in the list. */
    @NonNull
    public String note = "";

    @NonNull
    public RecurrenceType recurrenceType = RecurrenceType.MONTHLY;

    /** Days between repeats, used only by EVERY_N_DAYS. */
    public int recurrenceInterval = 2;

    /** Day of the month a MONTHLY item started on (see RecurrenceRules). 0 = unset. */
    public int anchorDay;

    /** The next day it is due, as an epoch day. */
    public int nextDate;

    /** 0 = no reminder, otherwise remind this many days before. */
    public int remindDaysBefore;

    /** The due date a reminder was already sent for, so it is sent once. 0 = none yet. */
    public int lastRemindedFor;

    public boolean isActive = true;

    public long createdAt;

    @NonNull
    public RecurringEntity copy() {
        RecurringEntity c = new RecurringEntity();
        c.id = id;
        c.type = type;
        c.amountMinor = amountMinor;
        c.categoryId = categoryId;
        c.accountId = accountId;
        c.note = note;
        c.recurrenceType = recurrenceType;
        c.recurrenceInterval = recurrenceInterval;
        c.anchorDay = anchorDay;
        c.nextDate = nextDate;
        c.remindDaysBefore = remindDaysBefore;
        c.lastRemindedFor = lastRemindedFor;
        c.isActive = isActive;
        c.createdAt = createdAt;
        return c;
    }
}
