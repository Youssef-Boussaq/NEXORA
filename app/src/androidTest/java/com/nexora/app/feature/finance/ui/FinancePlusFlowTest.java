package com.nexora.app.feature.finance.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.nexora.app.MainActivity;
import com.nexora.app.NexoraApp;
import com.nexora.app.R;
import com.nexora.app.TestProfile;
import com.nexora.app.di.AppContainer;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.TransactionType;

import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;

/** Finance+ screens on the real database: accounts and transfers, goals, categories, repeats and search. */
@RunWith(AndroidJUnit4.class)
public class FinancePlusFlowTest {

    private AppContainer container;

    @Before
    public void emptyTheFinanceTables() {
        container = NexoraApp.container(ApplicationProvider.getApplicationContext());
        TestProfile.markOnboarded(container);
        androidx.sqlite.db.SupportSQLiteDatabase sql = container.database().getOpenHelper().getWritableDatabase();
        sql.execSQL("DELETE FROM budget");
        sql.execSQL("DELETE FROM transfer");
        sql.execSQL("DELETE FROM savings_goal");
        sql.execSQL("DELETE FROM recurring_transaction");
        sql.execSQL("DELETE FROM transactions");
        sql.execSQL("DELETE FROM account WHERE isDefault = 0");
        sql.execSQL("DELETE FROM finance_category WHERE isDefault = 0");
        sql.execSQL("UPDATE user_profile SET openingBalanceMinor = 0");
    }

    private static void waitFor(Matcher<View> matcher) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 5_000;
        while (true) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (RuntimeException | AssertionError notYet) {
                if (SystemClock.uptimeMillis() > deadline) throw notYet;
                Thread.sleep(100);
            }
        }
    }

    private static void openFromMenu(int titleRes) throws InterruptedException {
        onView(withId(R.id.financeFragment)).perform(click());
        waitFor(withId(R.id.fab_add));
        onView(withContentDescription("More options")).perform(click());
        onView(withText(titleRes)).perform(click());
        waitFor(withId(R.id.fab_add));
    }

    private static void typeInDialog(int inputId, String text) {
        onView(withId(inputId)).inRoot(isDialog()).perform(replaceText(text), closeSoftKeyboard());
    }

    private static void saveDialog() {
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
    }

    private FinanceCategoryEntity category(String name) {
        for (FinanceCategoryEntity c : container.database().financeDao().getCategories()) {
            if (c.name.equals(name)) return c;
        }
        throw new AssertionError("missing category " + name);
    }

    @Test
    public void addAnAccount_andMoveMoneyToIt() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFromMenu(R.string.finance_menu_accounts);
            onView(withId(R.id.fab_add)).perform(click());
            typeInDialog(R.id.input_account_name, "Savings jar");
            typeInDialog(R.id.input_account_opening, "100");
            saveDialog();
            waitFor(allOf(withId(R.id.row_title), withText("Savings jar")));
            waitFor(allOf(withId(R.id.list_header), withText(containsString(FinanceUi.money(10_000)))));

            onView(withContentDescription(R.string.transfer_action)).perform(click());
            typeInDialog(R.id.input_transfer_amount, "40");
            saveDialog();
            // The two balances moved, the total did not.
            waitFor(allOf(withId(R.id.row_trailing), withText(FinanceUi.money(14_000))));
            waitFor(allOf(withId(R.id.row_trailing), withText(FinanceUi.money(-4_000))));
            waitFor(allOf(withId(R.id.list_header), withText(containsString(FinanceUi.money(10_000)))));
            assertEquals(1, container.database().financePlusDao().getTransfers().size());
        }
    }

    @Test
    public void aTransferNeverTouchesIncomeExpensesOrTheFinanceBalance() throws Exception {
        long bank = com.nexora.app.feature.finance.data.AccountEntity.DEFAULT_ID + 1;
        com.nexora.app.feature.finance.data.AccountEntity a = new com.nexora.app.feature.finance.data.AccountEntity();
        a.name = "Bank";
        a.openingBalanceMinor = 50_000;
        a.sortOrder = 1;
        bank = container.database().financePlusDao().insertAccount(a);
        com.nexora.app.feature.finance.data.TransferEntity t = new com.nexora.app.feature.finance.data.TransferEntity();
        t.fromAccountId = bank;
        t.toAccountId = 1;
        t.amountMinor = 20_000;
        t.date = (int) container.clock().today().toEpochDay();
        container.database().financePlusDao().insertTransfer(t);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.financeFragment)).perform(click());
            // Total = main opening 0 + bank opening 500.00; the transfer cancels out.
            waitFor(allOf(withId(R.id.balance_value), withText(FinanceUi.money(50_000))));
        }
    }

    @Test
    public void aSavingsGoal_showsItsProgress_andTakesMoney() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFromMenu(R.string.finance_menu_goals);
            waitFor(withText(R.string.goals_empty_title));
            onView(withId(R.id.fab_add)).perform(click());
            typeInDialog(R.id.input_goal_name, "New phone");
            typeInDialog(R.id.input_goal_target, "1000");
            saveDialog();
            waitFor(allOf(withId(R.id.row_title), withText("New phone")));

            onView(withText("New phone")).perform(click());
            onView(withText(R.string.goal_add_money)).inRoot(isDialog()).perform(click());
            typeInDialog(R.id.input_goal_amount, "250");
            saveDialog();
            waitFor(allOf(withId(R.id.row_subtitle), withText(containsString(FinanceUi.money(100_000)))));
            try (android.database.Cursor c = container.database().getOpenHelper().getReadableDatabase()
                    .query("SELECT savedMinor FROM savings_goal")) {
                assertTrue(c.moveToFirst());
                assertEquals(25_000L, c.getLong(0));
            }
        }
    }

    @Test
    public void aCustomCategory_canBeAdded_andUsedWhenItHasNoTransactions() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFromMenu(R.string.finance_menu_categories);
            onView(withId(R.id.fab_add)).perform(click());
            typeInDialog(R.id.input_category_name, "Pets");
            onView(withText(R.string.color_teal)).inRoot(isDialog()).perform(click());
            saveDialog();
            waitFor(allOf(withId(R.id.row_title), withText("Pets")));
            FinanceCategoryEntity pets = category("Pets");
            assertEquals("teal", pets.colorKey);
            assertTrue(!pets.isDefault);

            SystemClock.sleep(3500); // the "Category saved" message covers the new row until it fades
            onView(withText("Pets")).perform(click());
            onView(withId(android.R.id.button3)).inRoot(isDialog()).perform(click()); // Delete
            SystemClock.sleep(400);
            onView(allOf(withId(R.id.row_title), withText("Pets"))).check(doesNotExist());
        }
    }

    @Test
    public void aRepeatingBill_canBeAdded() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFromMenu(R.string.finance_menu_recurring);
            waitFor(withText(R.string.recurring_empty_title));
            onView(withId(R.id.fab_add)).perform(click());
            typeInDialog(R.id.input_recurring_amount, "3000");
            typeInDialog(R.id.input_recurring_note, "Rent");
            onView(withText("Bills")).inRoot(isDialog()).perform(click());
            saveDialog();
            waitFor(allOf(withId(R.id.row_title), withText("Rent")));
            assertEquals(1, container.database().financePlusDao().getActiveRecurring().size());
            assertEquals(300_000L, container.database().financePlusDao().getActiveRecurring().get(0).amountMinor);
        }
    }

    private void insert(long amountMinor, String category, int dayOffset, String note) {
        FinanceTransactionEntity t = new FinanceTransactionEntity();
        t.uuid = UUID.randomUUID().toString();
        t.type = TransactionType.EXPENSE;
        t.amountMinor = amountMinor;
        t.categoryId = category(category).id;
        t.date = (int) container.clock().today().plusDays(dayOffset).toEpochDay();
        t.note = note;
        t.createdAt = container.clock().nowMillis();
        t.updatedAt = t.createdAt;
        container.database().financeDao().insertTransaction(t);
    }

    @Test
    public void search_findsTransactionsFromOtherMonths_andClears() throws Exception {
        insert(4_000, "Food", -70, "Pizza night");
        insert(900, "Food", -1, "Bread");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.financeFragment)).perform(click());
            waitFor(withId(R.id.fab_add));
            onView(withId(R.id.action_search)).perform(click());
            typeInDialog(R.id.input_filter_text, "pizza");
            onView(withText(R.string.filter_apply)).inRoot(isDialog()).perform(click());
            waitFor(allOf(withId(R.id.transaction_note), withText("Pizza night")));
            waitFor(allOf(withId(R.id.filter_banner_text), withText(containsString("1"))));
            onView(allOf(withId(R.id.transaction_note), withText("Bread"))).check(doesNotExist());

            onView(withId(R.id.action_search)).perform(click());
            onView(withText(R.string.filter_clear)).inRoot(isDialog()).perform(click());
            waitFor(allOf(withId(R.id.transaction_note), withText("Bread")));
            onView(allOf(withId(R.id.transaction_note), withText("Pizza night"))).check(doesNotExist());
        }
    }
}
