package com.kromer.app.finance;

import static org.junit.Assert.assertEquals;
import com.kromer.app.data.Account;
import com.kromer.app.data.Transaction;
import java.time.ZoneId;
import java.util.Arrays;
import org.junit.Test;

public class BalanceTotalsTest {
    private Transaction movement(String type, long cents, Long debtId) {
        Transaction t = new Transaction(); t.type = type; t.amountCents = cents;
        t.debtId = debtId; t.status = "confirmed"; t.occurredAt = 1; return t;
    }

    @Test public void includesSavingsAndCashButNotCardPurchasesUntilPaid() {
        Account savings = new Account(); savings.openingBalanceCents = 20000;
        Transaction cashExpense = movement("Gasto", 12500, null);
        Transaction cardPurchase = movement("Gasto", 5000, 7L);
        Transaction payment = movement("Pago de deuda", 3000, 7L);
        assertEquals(4500, BalanceTotals.available(Arrays.asList(savings),
            Arrays.asList(cashExpense, cardPurchase, payment), 2, ZoneId.of("UTC")));
    }
    @Test public void zeroInterestPurchaseDoesNotReduceCashBeforeCardPayment(){
        Account savings=new Account();savings.openingBalanceCents=20000;
        Transaction purchase=movement("Tasa 0%",12000,7L);purchase.installmentMonths=12;
        Transaction payment=movement("Pago de deuda",1000,7L);
        assertEquals(19000,BalanceTotals.available(Arrays.asList(savings),
            Arrays.asList(purchase,payment),2,ZoneId.of("UTC")));
    }
    @Test public void ownTransferMovesMoneyWithoutCreatingIncomeOrExpense(){
        Account origin=new Account();origin.name="Origen";origin.openingBalanceCents=20000;
        Account destination=new Account();destination.name="Destino";destination.openingBalanceCents=5000;
        Transaction transfer=movement("Transferencia",7000,null);
        transfer.account="Origen";transfer.transferToAccount="Destino";
        assertEquals(13000,AccountBalances.current(origin,Arrays.asList(transfer),ZoneId.of("UTC")));
        assertEquals(12000,AccountBalances.current(destination,Arrays.asList(transfer),ZoneId.of("UTC")));
        assertEquals(25000,BalanceTotals.available(Arrays.asList(origin,destination),
            Arrays.asList(transfer),2,ZoneId.of("UTC")));
    }
    @Test public void removingOneAccountLeavesOnlyTheOtherSideInAvailableBalance(){
        Account destination=new Account();destination.name="Destino";destination.openingBalanceCents=5000;
        Transaction transfer=movement("Transferencia",7000,null);
        transfer.account="Cuenta eliminada · Origen";transfer.transferToAccount="Destino";
        assertEquals(12000,BalanceTotals.available(Arrays.asList(destination),
            Arrays.asList(transfer),2,ZoneId.of("UTC")));
    }
}
