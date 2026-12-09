package com.kromer.app.finance;

import com.kromer.app.data.Account;
import com.kromer.app.data.Transaction;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AccountBalances {
    private AccountBalances() {}

    public static long current(Account account, List<Transaction> transactions, ZoneId zone) {
        long balance=account.openingBalanceCents;
        Map<YearMonth,Long> salaries=new HashMap<>();
        for(Transaction t:transactions){
            if(!"confirmed".equals(t.status)||TransactionTypes.isCardPurchase(t.type,t.debtId))continue;
            if("Transferencia".equals(t.type)){
                if(account.name.equals(t.account))balance-=t.amountCents;
                if(account.name.equals(t.transferToAccount))balance+=t.amountCents;
                continue;
            }
            if(!account.name.equals(t.account))continue;
            if("Ingreso".equals(t.type)){
                balance+=t.amountCents;
                if(t.applyLegalDeductions&&"Salario".equals(t.category))
                    salaries.merge(PeriodTotals.transactionMonth(t,zone),t.amountCents,Long::sum);
            }else if("Gasto".equals(t.type)||"Pago de deuda".equals(t.type))balance-=t.amountCents;
        }
        for(long gross:salaries.values())balance-=LegalDeductions.calculate(gross).totalCents;
        return balance;
    }
}
