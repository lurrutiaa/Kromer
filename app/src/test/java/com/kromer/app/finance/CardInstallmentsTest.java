package com.kromer.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.kromer.app.data.Debt;
import com.kromer.app.data.Transaction;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class CardInstallmentsTest {
    private static final ZoneId ZONE=ZoneId.of("America/El_Salvador");
    private Debt card(long used){
        Debt card=new Debt();card.id=7;card.kind="Tarjeta";card.name="Amex";
        card.cutDay=10;card.annualInterestRateBps=4000;card.openingBalanceCents=used;
        return card;
    }
    private Transaction movement(long id,String type,long amount,LocalDate date){
        Transaction t=new Transaction();t.id=id;t.type=type;t.amountCents=amount;
        t.debtId=7L;t.status="confirmed";t.description="Compra "+id;
        t.occurredAt=date.atStartOfDay(ZONE).toInstant().toEpochMilli();
        return t;
    }
    @Test public void keepsFullPurchaseInUsedBalanceButExcludesItFromRevolvingInterest(){
        Debt card=card(30000);
        Transaction regular=movement(1,"Gasto",10000,LocalDate.of(2026,11,1));
        Transaction zero=movement(2,"Tasa 0%",20000,LocalDate.of(2026,11,2));zero.installmentMonths=2;
        List<Transaction> transactions=new ArrayList<>(List.of(regular,zero));
        CardInstallments.Summary summary=CardInstallments.forCard(card,transactions,ZONE);
        assertEquals(10000,summary.revolvingCents);
        assertEquals(20000,summary.installmentCents);
        assertEquals(10000,summary.purchases.get(0).monthlyCents);
        List<Debt> separated=DebtPlanning.separateCardInstallments(List.of(card),transactions,ZONE);
        assertEquals(2,separated.size());
        assertEquals(10000,separated.get(0).openingBalanceCents);
        assertEquals(0,separated.get(1).annualInterestRateBps);
        DebtPlanning.Plan plan=DebtPlanning.planWithinBudget(separated,DebtPlanning.AVALANCHE,16000);
        assertEquals(2,plan.monthsToDebtFree);
        assertTrue(plan.estimatedInterestCents<600);
        assertEquals(10000,plan.payments.get(1).amountCents);
    }

    @Test public void cardPaymentCoversBilledInstallmentThenRegularBalance(){
        Transaction regular=movement(1,"Gasto",10000,LocalDate.of(2026,11,1));
        Transaction zero=movement(2,"Tasa 0%",20000,LocalDate.of(2026,11,2));zero.installmentMonths=2;
        Transaction first=movement(3,"Pago de deuda",15000,LocalDate.of(2026,11,25));
        Transaction second=movement(4,"Pago de deuda",15000,LocalDate.of(2026,12,20));
        List<Transaction> history=List.of(regular,zero,first);
        CardInstallments.Summary afterFirst=CardInstallments.forCard(card(15000),history,ZONE);
        assertEquals(5000,afterFirst.revolvingCents);
        assertEquals(10000,afterFirst.installmentCents);
        CardInstallments.Summary afterSecond=CardInstallments.forCard(card(0),List.of(regular,zero,first,second),ZONE);
        assertEquals(0,afterSecond.installmentCents);
        Transaction later=movement(5,"Gasto",5000,LocalDate.of(2027,1,3));
        CardInstallments.Summary newSpending=CardInstallments.forCard(card(5000),List.of(regular,zero,first,second,later),ZONE);
        assertEquals(5000,newSpending.revolvingCents);
        assertEquals(0,newSpending.installmentCents);
    }

    @Test public void paymentBeforeFirstStatementDoesNotCountAsAnInstallment(){
        Transaction regular=movement(1,"Gasto",10000,LocalDate.of(2026,11,1));
        Transaction zero=movement(2,"Tasa 0%",20000,LocalDate.of(2026,11,2));zero.installmentMonths=2;
        Transaction payment=movement(3,"Pago de deuda",10000,LocalDate.of(2026,11,5));
        CardInstallments.Summary summary=CardInstallments.forCard(card(20000),List.of(regular,zero,payment),ZONE);
        assertEquals(0,summary.revolvingCents);
        assertEquals(20000,summary.installmentCents);
    }

    @Test public void bankDiscountReducesRevolvingBalanceBeforeZeroPercentPrincipal(){
        Transaction regular=movement(1,"Gasto",10000,LocalDate.of(2026,11,1));
        Transaction zero=movement(2,"Tasa 0%",20000,LocalDate.of(2026,11,2));zero.installmentMonths=2;
        Transaction credit=movement(3,"Descuento de tarjeta",500,LocalDate.of(2026,11,30));
        CardInstallments.Summary summary=CardInstallments.forCard(card(29500),List.of(regular,zero,credit),ZONE);
        assertEquals(9500,summary.revolvingCents);
        assertEquals(20000,summary.installmentCents);
    }
}
