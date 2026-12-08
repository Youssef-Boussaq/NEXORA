package com.nexora.app.feature.finance;

import com.nexora.app.feature.finance.data.BudgetEntity;
import com.nexora.app.feature.finance.data.FinanceCategoryEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.domain.MonthKey;
import com.nexora.app.feature.finance.domain.TransactionType;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Builders for finance test data. The reference "today" is Monday 2026-03-16 (March 2026). */
public final class TestFinance {

    public static final LocalDate TODAY = LocalDate.of(2026, 3, 16);
    public static final long TODAY_EPOCH = TODAY.toEpochDay();
    public static final YearMonth MARCH = YearMonth.of(2026, 3);
    public static final int MARCH_KEY = MonthKey.of(MARCH);

    // Category ids, in the order the real seed creates them.
    public static final long SALARY = 1, FREELANCE = 2, BUSINESS = 3, INVESTMENTS = 4, INCOME_OTHER = 5;
    public static final long FOOD = 6, TRANSPORT = 7, SHOPPING = 8, EDUCATION = 9, HEALTH = 10,
            ENTERTAINMENT = 11, BILLS = 12, EXPENSE_OTHER = 13;

    private TestFinance() {
    }

    public static List<FinanceCategoryEntity> categories() {
        String[] income = {"Salary", "Freelance", "Business", "Investments", "Other"};
        String[] expense = {"Food", "Transportation", "Shopping", "Education", "Health", "Entertainment", "Bills", "Other"};
        List<FinanceCategoryEntity> list = new ArrayList<>();
        long id = 1;
        for (String name : income) list.add(category(id++, name, TransactionType.INCOME));
        for (String name : expense) list.add(category(id++, name, TransactionType.EXPENSE));
        return list;
    }

    public static FinanceCategoryEntity category(long id, String name, TransactionType type) {
        FinanceCategoryEntity c = new FinanceCategoryEntity();
        c.id = id;
        c.name = name;
        c.type = type;
        c.isDefault = true;
        return c;
    }

    /** A transaction {@code dayOffset} days from today (negative = in the past). */
    public static FinanceTransactionEntity tx(long id, TransactionType type, long amountMinor, long categoryId, int dayOffset) {
        FinanceTransactionEntity t = new FinanceTransactionEntity();
        t.id = id;
        t.uuid = "uuid-" + id;
        t.type = type;
        t.amountMinor = amountMinor;
        t.categoryId = categoryId;
        t.date = (int) (TODAY_EPOCH + dayOffset);
        t.createdAt = 1L;
        t.updatedAt = 1L;
        return t;
    }

    public static FinanceTransactionEntity expense(long id, long amountMinor, long categoryId, int dayOffset) {
        return tx(id, TransactionType.EXPENSE, amountMinor, categoryId, dayOffset);
    }

    public static FinanceTransactionEntity income(long id, long amountMinor, long categoryId, int dayOffset) {
        return tx(id, TransactionType.INCOME, amountMinor, categoryId, dayOffset);
    }

    public static BudgetEntity budget(long id, int month, long categoryId, long limitMinor) {
        BudgetEntity b = new BudgetEntity();
        b.id = id;
        b.month = month;
        b.categoryId = categoryId;
        b.limitMinor = limitMinor;
        return b;
    }
}
