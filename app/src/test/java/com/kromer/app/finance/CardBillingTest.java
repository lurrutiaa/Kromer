package com.kromer.app.finance;

import static org.junit.Assert.assertEquals;
import java.time.LocalDate;
import org.junit.Test;

public class CardBillingTest {
    @Test public void usesCurrentCycleWhenDueDateIsStillAhead(){
        CardBilling.Cycle cycle=CardBilling.nextCycle(10,LocalDate.of(2026,11,11));
        assertEquals(LocalDate.of(2026,11,10),cycle.cutDate);
        assertEquals(LocalDate.of(2026,11,30),cycle.dueDate);
        assertEquals(true,cycle.estimated);
    }

    @Test public void rollsToNextCycleAfterPaymentDeadline(){
        CardBilling.Cycle cycle=CardBilling.nextCycle(10,LocalDate.of(2026,12,1));
        assertEquals(LocalDate.of(2026,12,10),cycle.cutDate);
        assertEquals(LocalDate.of(2026,12,30),cycle.dueDate);
    }

    @Test public void clampsDay31InShortMonth(){
        CardBilling.Cycle cycle=CardBilling.nextCycle(31,LocalDate.of(2027,2,21));
        assertEquals(LocalDate.of(2027,2,28),cycle.cutDate);
        assertEquals(LocalDate.of(2027,3,20),cycle.dueDate);
    }
    @Test public void nextCutAndPaymentDeadlineCanBelongToDifferentCycles(){
        LocalDate today=LocalDate.of(2026,11,25);
        assertEquals(LocalDate.of(2026,12,12),CardBilling.nextCutDate(12,today));
        assertEquals(LocalDate.of(2026,12,2),CardBilling.nextCycle(12,today).dueDate);
        assertEquals(LocalDate.of(2027,2,28),CardBilling.nextCutDate(31,LocalDate.of(2027,2,20)));
    }
    @Test public void remindersCoverCutAndBothPaymentDates(){
        assertEquals("Corte de tarjeta hoy",CardBilling.reminder(10,LocalDate.of(2026,11,10)));
        assertEquals("Pago estimado mañana",CardBilling.reminder(10,LocalDate.of(2026,11,29)));
        assertEquals("Pago estimado hoy",CardBilling.reminder(10,LocalDate.of(2026,11,30)));
        assertEquals(null,CardBilling.reminder(10,LocalDate.of(2026,11,28)));
    }
    @Test public void statementDateOverridesEstimateForOneCycle(){
        CardBilling.Cycle cycle=CardBilling.nextCycle(9,LocalDate.of(2026,12,14),"2027-01-05");
        assertEquals(LocalDate.of(2026,12,9),cycle.cutDate);
        assertEquals(LocalDate.of(2027,1,5),cycle.dueDate);
        assertEquals(false,cycle.estimated);
        assertEquals("Pago vence mañana",CardBilling.reminder(9,LocalDate.of(2027,1,4),"2027-01-05"));
        assertEquals("Pago vence hoy",CardBilling.reminder(9,LocalDate.of(2027,1,5),"2027-01-05"));
        assertEquals(LocalDate.of(2027,2,9),CardBilling.nextCycle(9,LocalDate.of(2027,1,30),"2027-01-05").cutDate);
    }
    @Test public void statementDatesFromThreeBanksTakePrecedence(){
        assertEquals(LocalDate.of(2027,1,2),CardBilling.nextCycle(9,LocalDate.of(2026,12,14),"2027-01-02").dueDate);
        assertEquals(LocalDate.of(2026,12,4),CardBilling.nextCycle(15,LocalDate.of(2026,11,20),"2026-12-04").dueDate);
        assertEquals(LocalDate.of(2026,12,4),CardBilling.nextCycle(12,LocalDate.of(2026,11,20),"2026-12-04").dueDate);
        assertEquals(LocalDate.of(2026,12,8),CardBilling.nextCycle(9,LocalDate.of(2026,11,15),"2026-12-08").dueDate);
    }
}
