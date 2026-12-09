package com.kromer.app.finance;

import com.kromer.app.data.Account;
import com.kromer.app.data.Transaction;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BalanceTotals {
    private BalanceTotals() {}

    /** Available money across bank accounts and cash, as of now. Card purchases are paid later. */
    public static long available(List<Account> accounts, List<Transaction> transactions, long now, ZoneId zone) {
        long balance = 0;
        for (Account account : accounts) balance += account.openingBalanceCents;
        Map<YearMonth, Long> salaries = new HashMap<>();
        for (Transaction transaction : transactions) {
            if (!"confirmed".equals(transaction.status) || transaction.occurredAt > now) continue;
            if ("Ingreso".equals(transaction.type)) {
                balance += transaction.amountCents;
                if (transaction.applyLegalDeductions && "Salario".equals(transaction.category))
                    salaries.merge(PeriodTotals.transactionMonth(transaction, zone), transaction.amountCents, Long::sum);
            } else if ("Pago de deuda".equals(transaction.type)
                || ("Gasto".equals(transaction.type) && transaction.debtId == null)) {
                balance -= transaction.amountCents;
            } else if ("Transferencia".equals(transaction.type) && transaction.transferToAccount != null) {
                boolean originExists = hasAccount(accounts, transaction.account);
                boolean destinationExists = hasAccount(accounts, transaction.transferToAccount);
                if (originExists && !destinationExists) balance -= transaction.amountCents;
                if (!originExists && destinationExists) balance += transaction.amountCents;
            }
        }
        for (long gross : salaries.values()) balance -= LegalDeductions.calculate(gross).totalCents;
        return balance;
    }

    private static boolean hasAccount(List<Account> accounts, String name) {
        for (Account account : accounts) if (account.name.equals(name)) return true;
        return false;
    }
}
