package com.kromer.app.finance;

import static org.junit.Assert.assertEquals;
import java.time.LocalDate;
import org.junit.Test;

public class CardBillingTest {
    @Test public void usesCurrentCycleWhenDueDateIsStillAhead(){
        CardBilling.Cycle cycle=CardBilling.nextCycle(10,LocalDate.of(2026,11,11));
        assertEquals(LocalDate.of(2026,11,10),cycle.cutDate);
        assertEquals(LocalDate.of(2026,11,24),cycle.dueDate);
    }

    @Test public void rollsToNextCycleAfterPaymentDeadline(){
        CardBilling.Cycle cycle=CardBilling.nextCycle(10,LocalDate.of(2026,11,25));
        assertEquals(LocalDate.of(2026,12,10),cycle.cutDate);
        assertEquals(LocalDate.of(2026,12,24),cycle.dueDate);
    }

    @Test public void clampsDay31InShortMonth(){
        CardBilling.Cycle cycle=CardBilling.nextCycle(31,LocalDate.of(2027,2,20));
        assertEquals(LocalDate.of(2027,2,28),cycle.cutDate);
        assertEquals(LocalDate.of(2027,3,14),cycle.dueDate);
    }
    @Test public void nextCutAndPaymentDeadlineCanBelongToDifferentCycles(){
        LocalDate today=LocalDate.of(2026,11,25);
        assertEquals(LocalDate.of(2026,12,12),CardBilling.nextCutDate(12,today));
        assertEquals(LocalDate.of(2026,11,26),CardBilling.nextCycle(12,today).dueDate);
        assertEquals(LocalDate.of(2027,2,28),CardBilling.nextCutDate(31,LocalDate.of(2027,2,20)));
    }
    @Test public void remindersCoverCutAndBothPaymentDates(){
        assertEquals("Corte de tarjeta hoy",CardBilling.reminder(10,LocalDate.of(2026,11,10)));
        assertEquals("Pago vence mañana",CardBilling.reminder(10,LocalDate.of(2026,11,23)));
        assertEquals("Pago vence hoy",CardBilling.reminder(10,LocalDate.of(2026,11,24)));
        assertEquals(null,CardBilling.reminder(10,LocalDate.of(2026,11,22)));
    }
}
