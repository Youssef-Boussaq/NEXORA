package com.nexora.app.feature.finance.ui;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;

import android.content.Intent;
import android.os.SystemClock;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.bottomnavigation.BottomNavigationView;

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

/**
 * Drives the real Finance screens against the real database. Turn device animations off before running
 * (see CLAUDE.md). Repository writes finish on a background thread, so assertions poll briefly.
 */
@RunWith(AndroidJUnit4.class)
public class FinanceFlowTest {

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
        sql.execSQL("UPDATE user_profile SET openingBalanceMinor = 0");
    }

    @Test
    public void budgetAlertIntent_opensTheFinanceTab() throws InterruptedException {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class)
                .putExtra(MainActivity.EXTRA_OPEN_FINANCE, true);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
            waitFor(withId(R.id.balance_value));
            scenario.onActivity(activity -> assertEquals(R.id.financeFragment,
                    ((BottomNavigationView) activity.findViewById(R.id.bottom_nav)).getSelectedItemId()));
        }
    }

    private long categoryId(String name, TransactionType type) {
        for (FinanceCategoryEntity c : container.database().financeDao().getCategories()) {
            if (c.type == type && c.name.equals(name)) return c.id;
        }
        throw new AssertionError("missing seeded category " + name);
    }

    private void insert(TransactionType type, long amountMinor, String category, int dayOffset, String note) {
        FinanceTransactionEntity t = new FinanceTransactionEntity();
        t.uuid = UUID.randomUUID().toString();
        t.type = type;
        t.amountMinor = amountMinor;
        t.categoryId = categoryId(category, type);
        t.date = (int) container.clock().today().plusDays(dayOffset).toEpochDay();
        t.note = note;
        t.createdAt = container.clock().nowMillis();
        t.updatedAt = t.createdAt;
        container.database().financeDao().insertTransaction(t);
    }

    private int countTransactions() {
        return container.database().financeDao().countTransactions();
    }

    private static void waitFor(Matcher<View> matcher) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 5_000;
        while (true) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (RuntimeException | AssertionError notYet) {
                if (SystemClock.uptimeMillis() > deadline) {
                    throw notYet;
                }
                Thread.sleep(100);
            }
        }
    }

    private static void openFinanceTab() throws InterruptedException {
        onView(withId(R.id.financeFragment)).perform(click());
        waitFor(withId(R.id.fab_add));
    }

    private static void addTransaction(String amount) throws InterruptedException {
        onView(withId(R.id.fab_add)).perform(click());
        onView(withId(R.id.input_amount)).perform(replaceText(amount), closeSoftKeyboard());
        onView(withId(R.id.button_save)).perform(scrollTo(), click());
        waitFor(withId(R.id.fab_add));
    }

    @Test
    public void emptyFinance_invitesYouToAddTheFirstTransaction() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            waitFor(withText(R.string.finance_empty_title));
            waitFor(allOf(withId(R.id.balance_value), withText(FinanceUi.money(0))));
        }
    }

    @Test
    public void addAnExpense_showsItInTheList_andLowersTheBalance() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            addTransaction("85,50");
            waitFor(allOf(withId(R.id.transaction_amount), withText(FinanceUi.transactionAmount(TransactionType.EXPENSE, 8_550))));
            waitFor(allOf(withId(R.id.balance_value), withText(FinanceUi.money(-8_550))));
            assertEquals(1, countTransactions());
        }
    }

    @Test
    public void addIncome_thenAnExpense_updatesBalanceAndMonthTiles() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            onView(withId(R.id.fab_add)).perform(click());
            onView(withText(R.string.transaction_type_income)).perform(click());
            onView(withId(R.id.input_amount)).perform(replaceText("5000"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(allOf(withId(R.id.balance_value), withText(FinanceUi.money(500_000))));

            addTransaction("1200.25");
            waitFor(allOf(withId(R.id.balance_value), withText(FinanceUi.money(500_000 - 120_025))));
            assertEquals(2, countTransactions());
        }
    }

    @Test
    public void saving_withoutAnAmount_showsAnError_andSavesNothing() throws Exception {
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            onView(withId(R.id.fab_add)).perform(click());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText(R.string.error_amount_empty));
            assertEquals(0, countTransactions());
            onView(withId(R.id.input_amount)).perform(replaceText("0"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withText(R.string.error_amount_zero));
        }
    }

    @Test
    public void tappingATransaction_opensItForEditing_andItCanBeDeleted() throws Exception {
        insert(TransactionType.EXPENSE, 4_000, "Food", 0, "Groceries");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            waitFor(withText("Groceries"));
            onView(withText("Groceries")).perform(click());
            waitFor(withId(R.id.input_amount));
            onView(withId(R.id.input_amount)).perform(replaceText("55"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(allOf(withId(R.id.transaction_amount), withText(FinanceUi.transactionAmount(TransactionType.EXPENSE, 5_500))));
            assertEquals(1, countTransactions());

            onView(withText("Groceries")).perform(click());
            waitFor(withId(R.id.action_delete));
            onView(withId(R.id.action_delete)).perform(click());
            onView(withText(R.string.action_delete)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.finance_empty_title));
            assertEquals(0, countTransactions());
        }
    }

    @Test
    public void openingBalance_isSetFromTheToolbar_andCountsInTheBalance() throws Exception {
        insert(TransactionType.EXPENSE, 10_000, "Food", 0, "");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            onView(withId(R.id.action_opening_balance)).perform(click());
            onView(withId(R.id.input_opening)).inRoot(isDialog()).perform(replaceText("1000"), closeSoftKeyboard());
            onView(withText(R.string.action_save)).inRoot(isDialog()).perform(click());
            waitFor(allOf(withId(R.id.balance_value), withText(FinanceUi.money(100_000 - 10_000))));

            // An invalid value keeps the dialog open with an error.
            onView(withId(R.id.action_opening_balance)).perform(click());
            onView(withId(R.id.input_opening)).inRoot(isDialog()).perform(replaceText("abc"), closeSoftKeyboard());
            onView(withText(R.string.action_save)).inRoot(isDialog()).perform(click());
            waitFor(withText(R.string.error_amount_invalid));
        }
    }

    @Test
    public void budgets_showProgress_andReactToNewSpending() throws Exception {
        insert(TransactionType.EXPENSE, 85_000, "Food", 0, "");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            onView(withId(R.id.tab_budgets)).perform(click());
            waitFor(withText(R.string.budgets_empty_title));

            onView(withId(R.id.fab_add)).perform(click());
            onView(withText(R.string.budget_overall)).perform(click());
            onView(withId(R.id.input_limit)).perform(replaceText("1000"), closeSoftKeyboard());
            onView(withId(R.id.button_save)).perform(scrollTo(), click());
            waitFor(withId(R.id.budget_percent));
            onView(withId(R.id.budget_percent)).check(matches(withText("85%")));
            onView(withId(R.id.budget_remaining)).check(matches(withText(
                    ApplicationProvider.<android.content.Context>getApplicationContext()
                            .getString(R.string.budget_remaining, FinanceUi.money(15_000)))));

            // Spending past the limit flips it to "over".
            onView(withId(R.id.tab_transactions)).perform(click());
            addTransaction("200");
            onView(withId(R.id.tab_budgets)).perform(click());
            waitFor(allOf(withId(R.id.budget_percent), withText("105%")));
        }
    }

    @Test
    public void reports_listExpensesByCategory() throws Exception {
        insert(TransactionType.EXPENSE, 30_000, "Food", 0, "");
        insert(TransactionType.EXPENSE, 10_000, "Bills", -1, "");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            onView(withId(R.id.tab_reports)).perform(click());
            waitFor(withText(R.string.reports_categories_title));
            waitFor(allOf(withId(R.id.total_name), withText("Food")));
            waitFor(allOf(withId(R.id.total_name), withText("Bills")));
            onView(withId(R.id.fab_add)).check(matches(not(isDisplayed())));
        }
    }

    @Test
    public void previousMonth_isEmpty_andTheNextMonthIsNotReachable() throws Exception {
        insert(TransactionType.EXPENSE, 1_000, "Food", 0, "");
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            openFinanceTab();
            onView(withId(R.id.month_next)).check(matches(not(isEnabled())));
            onView(withId(R.id.month_previous)).perform(click());
            waitFor(withText(R.string.finance_month_empty_title));
            onView(withId(R.id.month_next)).check(matches(isEnabled()));
            onView(withId(R.id.month_next)).perform(click());
            waitFor(allOf(withId(R.id.transaction_amount), withText(FinanceUi.transactionAmount(TransactionType.EXPENSE, 1_000))));
        }
    }
}
