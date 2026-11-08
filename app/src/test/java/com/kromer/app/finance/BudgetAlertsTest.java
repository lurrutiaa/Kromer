package com.kromer.app.finance;

import static org.junit.Assert.*;
import org.junit.Test;
import com.kromer.app.data.Transaction;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;

public class BudgetAlertsTest {
    private static final ZoneId ZONE=ZoneId.of("America/Guatemala");
    private Transaction expense(long cents,int month,String status) {
        Transaction t=new Transaction();t.type="Gasto";t.category="Alimentación";t.status=status;t.amountCents=cents;
        t.occurredAt=LocalDate.of(2026,month,5).atStartOfDay(ZONE).toInstant().toEpochMilli();return t;
    }
    @Test public void usesConfirmedExpensesFromSelectedMonthOnly() {
        assertEquals(0,BudgetAlerts.calculate(Arrays.asList(expense(7000,11,"confirmed"),expense(9000,11,"draft"),expense(9000,10,"confirmed")),
            YearMonth.of(2026,11),ZONE,Collections.singletonMap("Alimentación",10000L),80).size());
        BudgetAlerts.Alert alert=BudgetAlerts.calculate(Arrays.asList(expense(8500,11,"confirmed"),expense(9000,11,"draft")),
            YearMonth.of(2026,11),ZONE,Collections.singletonMap("Alimentación",10000L),80).get(0);
        assertEquals(85,alert.percent);
        assertEquals("Alimentación",alert.category);
    }
}
