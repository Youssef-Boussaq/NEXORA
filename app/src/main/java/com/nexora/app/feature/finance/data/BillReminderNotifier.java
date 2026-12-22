package com.nexora.app.feature.finance.data;

/** Shows the "bill due soon" reminder. The repository decides when; this decides how, so it stays testable. */
public interface BillReminderNotifier {

    /**
     * @param recurringId stable id, so a newer reminder replaces an older one for the same item
     * @param name        what is due (the note, or the category)
     * @param daysLeft    0 = today, 1 = tomorrow, ...
     */
    void notifyDueSoon(long recurringId, String name, long amountMinor, int dueEpochDay, int daysLeft);
}
