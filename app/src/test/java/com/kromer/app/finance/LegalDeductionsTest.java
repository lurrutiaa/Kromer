package com.kromer.app.finance;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class LegalDeductionsTest {
    @Test public void belowRentaThreshold() {
        LegalDeductions.Breakdown b=LegalDeductions.calculate(50000);
        assertEquals(3625,b.afpCents);
        assertEquals(1500,b.isssCents);
        assertEquals(0,b.rentaCents);
        assertEquals(5125,b.totalCents);
    }
    @Test public void isssCapAndSecondRentaBracket() {
        LegalDeductions.Breakdown b=LegalDeductions.calculate(100000);
        assertEquals(7250,b.afpCents);
        assertEquals(3000,b.isssCents);
        assertEquals(6045,b.rentaCents);
        assertEquals(16295,b.totalCents);
    }
    @Test public void thirdRentaBracket() {
        LegalDeductions.Breakdown b=LegalDeductions.calculate(300000);
        assertEquals(21750,b.afpCents);
        assertEquals(3000,b.isssCents);
        assertEquals(50289,b.rentaCents);
        assertEquals(75039,b.totalCents);
    }
    @Test public void zeroGrossHasNoDeductions() {
        assertEquals(0,LegalDeductions.calculate(0).totalCents);
    }
}
