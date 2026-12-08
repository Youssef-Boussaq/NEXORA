package com.nexora.app.feature.finance.domain;

import static com.nexora.app.feature.finance.TestFinance.FOOD;
import static com.nexora.app.feature.finance.TestFinance.SALARY;
import static com.nexora.app.feature.finance.TestFinance.TODAY;
import static com.nexora.app.feature.finance.TestFinance.TODAY_EPOCH;
import static com.nexora.app.feature.finance.TestFinance.category;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.nexora.app.feature.finance.data.FinanceCategoryEntity;

import org.junit.Test;

public class AmountAndTransactionValidatorTest {

    private static final FinanceCategoryEntity FOOD_CATEGORY = category(FOOD, "Food", TransactionType.EXPENSE);
    private static final FinanceCategoryEntity SALARY_CATEGORY = category(SALARY, "Salary", TransactionType.INCOME);

    private static TransactionValidationResult validate(String amount, TransactionType type,
                                                        FinanceCategoryEntity category, int date, String note) {
        return TransactionValidator.validate(amount, type, category, date, TODAY, note);
    }

    // ---- amounts

    @Test
    public void amount_parsesTypicalInputsToExactMinorUnits() {
        assertEquals(Long.valueOf(1_250), AmountInput.parse("12,50", false).minor);
        assertEquals(Long.valueOf(1_250), AmountInput.parse("12.5", false).minor);
        assertEquals(Long.valueOf(100), AmountInput.parse("1", false).minor);
        assertEquals(Long.valueOf(1), AmountInput.parse("0.01", false).minor);
        assertEquals(Long.valueOf(123_456), AmountInput.parse("1 234,56", false).minor);
        assertEquals(Long.valueOf(99_999_999_999L), AmountInput.parse("999999999.99", false).minor);
    }

    @Test
    public void amount_rejectsEveryInvalidKind() {
        assertEquals(AmountError.EMPTY, AmountInput.parse("", false).error);
        assertEquals(AmountError.EMPTY, AmountInput.parse(null, false).error);
        assertEquals(AmountError.INVALID, AmountInput.parse("abc", false).error);
        assertEquals(AmountError.INVALID, AmountInput.parse("1.2.3", false).error);
        assertEquals(AmountError.NEGATIVE, AmountInput.parse("-5", false).error);
        assertEquals(AmountError.TOO_MANY_DECIMALS, AmountInput.parse("1.234", false).error);
        assertEquals(AmountError.TOO_LARGE, AmountInput.parse("1000000000", false).error);
    }

    @Test
    public void amount_zeroIsRejectedUnlessAllowed() {
        assertEquals(AmountError.ZERO, AmountInput.parse("0", false).error);
        assertEquals(AmountError.ZERO, AmountInput.parse("0,00", false).error);
        assertEquals(Long.valueOf(0), AmountInput.parse("0", true).minor); // opening balance may be zero
        assertTrue(AmountInput.parse("0", true).isValid());
    }

    @Test
    public void amount_aValidResultHasNoError_andAnInvalidOneHasNoAmount() {
        AmountInput.Result ok = AmountInput.parse("5", false);
        assertNull(ok.error);
        AmountInput.Result bad = AmountInput.parse("x", false);
        assertNull(bad.minor);
    }

    // ---- transaction form

    @Test
    public void aValidExpense_hasNoErrors_andCarriesTheParsedAmount() {
        TransactionValidationResult r = validate("85,50", TransactionType.EXPENSE, FOOD_CATEGORY, (int) TODAY_EPOCH, "Lunch");
        assertTrue(r.isValid());
        assertEquals(Long.valueOf(8_550), r.amountMinor);
    }

    @Test
    public void anInvalidAmount_isReported_withoutAParsedValue() {
        TransactionValidationResult r = validate("0", TransactionType.EXPENSE, FOOD_CATEGORY, (int) TODAY_EPOCH, "");
        assertEquals(AmountError.ZERO, r.amount);
        assertNull(r.amountMinor);
    }

    @Test
    public void category_isRequired_andMustMatchTheType() {
        assertEquals(TransactionValidationResult.CategoryError.REQUIRED,
                validate("5", TransactionType.EXPENSE, null, (int) TODAY_EPOCH, "").category);
        assertEquals(TransactionValidationResult.CategoryError.WRONG_TYPE,
                validate("5", TransactionType.EXPENSE, SALARY_CATEGORY, (int) TODAY_EPOCH, "").category);
        assertEquals(TransactionValidationResult.CategoryError.WRONG_TYPE,
                validate("5", TransactionType.INCOME, FOOD_CATEGORY, (int) TODAY_EPOCH, "").category);
        assertNull(validate("5", TransactionType.INCOME, SALARY_CATEGORY, (int) TODAY_EPOCH, "").category);
    }

    @Test
    public void date_canBeTodayOrEarlier_butNotInTheFuture() {
        assertNull(validate("5", TransactionType.EXPENSE, FOOD_CATEGORY, (int) TODAY_EPOCH, "").date);
        assertNull(validate("5", TransactionType.EXPENSE, FOOD_CATEGORY, (int) TODAY_EPOCH - 400, "").date);
        assertEquals(TransactionValidationResult.DateError.IN_FUTURE,
                validate("5", TransactionType.EXPENSE, FOOD_CATEGORY, (int) TODAY_EPOCH + 1, "").date);
    }

    @Test
    public void note_isOptionalButLimitedTo200Characters() {
        String ok = new String(new char[200]).replace('\0', 'a');
        String tooLong = new String(new char[201]).replace('\0', 'a');
        assertNull(validate("5", TransactionType.EXPENSE, FOOD_CATEGORY, (int) TODAY_EPOCH, null).note);
        assertNull(validate("5", TransactionType.EXPENSE, FOOD_CATEGORY, (int) TODAY_EPOCH, ok).note);
        assertEquals(TransactionValidationResult.NoteError.TOO_LONG,
                validate("5", TransactionType.EXPENSE, FOOD_CATEGORY, (int) TODAY_EPOCH, tooLong).note);
    }

    @Test
    public void severalProblems_areAllReportedTogether() {
        TransactionValidationResult r = validate("", TransactionType.EXPENSE, null, (int) TODAY_EPOCH + 5, null);
        assertEquals(AmountError.EMPTY, r.amount);
        assertEquals(TransactionValidationResult.CategoryError.REQUIRED, r.category);
        assertEquals(TransactionValidationResult.DateError.IN_FUTURE, r.date);
    }
}
