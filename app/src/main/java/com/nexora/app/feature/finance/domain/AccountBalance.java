package com.nexora.app.feature.finance.domain;

import androidx.annotation.NonNull;

import com.nexora.app.feature.finance.data.AccountEntity;
import com.nexora.app.feature.finance.data.FinanceTransactionEntity;
import com.nexora.app.feature.finance.data.TransferEntity;

import java.util.ArrayList;
import java.util.List;

/** An account with what it holds now. */
public final class AccountBalance {

    @NonNull public final AccountEntity account;
    public final long balanceMinor;

    public AccountBalance(@NonNull AccountEntity account, long balanceMinor) {
        this.account = account;
        this.balanceMinor = balanceMinor;
    }

    /**
     * Balance of every account: its opening balance, plus income, minus expenses, plus transfers in, minus
     * transfers out. All exact integer sums. Transactions of an unknown account are not counted anywhere.
     */
    @NonNull
    public static List<AccountBalance> of(@NonNull List<AccountEntity> accounts,
                                          @NonNull List<FinanceTransactionEntity> transactions,
                                          @NonNull List<TransferEntity> transfers) {
        List<AccountBalance> result = new ArrayList<>(accounts.size());
        for (AccountEntity account : accounts) {
            long balance = account.openingBalanceMinor;
            for (FinanceTransactionEntity t : transactions) {
                if (t.accountId != account.id) continue;
                balance = t.type == TransactionType.INCOME
                        ? Math.addExact(balance, t.amountMinor) : Math.subtractExact(balance, t.amountMinor);
            }
            for (TransferEntity move : transfers) {
                if (move.toAccountId == account.id) balance = Math.addExact(balance, move.amountMinor);
                if (move.fromAccountId == account.id) balance = Math.subtractExact(balance, move.amountMinor);
            }
            result.add(new AccountBalance(account, balance));
        }
        return result;
    }

    /** The sum of all accounts. Transfers cancel out, so it equals opening balances plus income minus expenses. */
    public static long total(@NonNull List<AccountBalance> balances) {
        long total = 0;
        for (AccountBalance b : balances) total = Math.addExact(total, b.balanceMinor);
        return total;
    }
}
