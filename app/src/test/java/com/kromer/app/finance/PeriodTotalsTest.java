package com.kromer.app.finance;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import com.kromer.app.data.Transaction;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Arrays;

public class PeriodTotalsTest {
    private static final ZoneId ZONE=ZoneId.of("America/Guatemala");
    private Transaction income(String category,long cents,int month,boolean deduct){
        Transaction t=new Transaction();t.type="Ingreso";t.status="confirmed";t.category=category;t.amountCents=cents;t.applyLegalDeductions=deduct;
        t.occurredAt=LocalDate.of(2026,month,5).atStartOfDay(ZONE).toInstant().toEpochMilli();return t;
    }
    @Test public void annualIncomeKeepsMonthlyTaxBracketsAndFullBonuses(){
        Transaction januarySalary=income("Salario",100000,1,true);
        Transaction februarySalary=income("Salario",100000,2,true);
        Transaction bonus=income("Bono",50000,2,false);
        long expected=2*(100000-LegalDeductions.calculate(100000).totalCents)+50000;
        assertEquals(expected,PeriodTotals.total(Arrays.asList(januarySalary,februarySalary,bonus),"Ingreso",YearMonth.of(2026,1),true,ZONE));
        assertEquals(100000-LegalDeductions.calculate(100000).totalCents,PeriodTotals.total(Arrays.asList(januarySalary,februarySalary,bonus),"Ingreso",YearMonth.of(2026,1),false,ZONE));
    }
    @Test public void yearlySelectionIncludesAllMonthsInOnlyThatYear(){
        Transaction january=income("Bono",12000,1,false);
        Transaction december=income("Bono",34000,12,false);
        Transaction previousYear=income("Bono",99000,12,false);
        previousYear.occurredAt=LocalDate.of(2025,12,5).atStartOfDay(ZONE).toInstant().toEpochMilli();
        assertEquals(46000,PeriodTotals.total(Arrays.asList(january,december,previousYear),"Ingreso",YearMonth.of(2026,6),true,ZONE));
        assertEquals(99000,PeriodTotals.total(Arrays.asList(january,december,previousYear),"Ingreso",YearMonth.of(2025,6),true,ZONE));
    }
    @Test public void customRangeIncludesBothEndpointsAndSkipsOutsideDates(){
        Transaction first=income("Bono",12000,1,false);
        Transaction last=income("Bono",34000,2,false);
        Transaction outside=income("Bono",99000,3,false);
        assertEquals(46000,PeriodTotals.totalRange(Arrays.asList(first,last,outside),"Ingreso",
            LocalDate.of(2026,1,5),LocalDate.of(2026,2,5),ZONE));
    }
    @Test public void zeroInterestCardPurchaseCountsAsExpenseInItsPurchaseMonth(){
        Transaction purchase=new Transaction();purchase.type="Tasa 0%";purchase.status="confirmed";
        purchase.amountCents=12000;purchase.installmentMonths=12;purchase.debtId=7L;
        purchase.occurredAt=LocalDate.of(2026,11,15).atStartOfDay(ZONE).toInstant().toEpochMilli();
        assertEquals(12000,PeriodTotals.total(Arrays.asList(purchase),"Gasto",YearMonth.of(2026,11),false,ZONE));
        assertEquals(0,PeriodTotals.total(Arrays.asList(purchase),"Gasto",YearMonth.of(2026,12),false,ZONE));
    }
}
