package com.kromer.app.finance;

import static org.junit.Assert.*;
import org.junit.Test;

public class CardPaymentsTest {
    @Test public void minimumIncludesCapitalInterestTaxAndCharges(){
        CardPayments.Breakdown result=CardPayments.calculate(100000,300,3590,2992,450,0,0);
        assertEquals(3000,result.capitalCents);
        assertEquals(2992,result.interestCents);
        assertEquals(389,result.interestTaxCents);
        assertEquals(6831,result.totalCents);
        assertFalse(result.interestEstimated);
    }
    @Test public void annualRateEstimatesMonthlyInterestAndBalanceChangesCapital(){
        CardPayments.Breakdown first=CardPayments.calculate(100000,300,3590,-1,0,0,0);
        CardPayments.Breakdown second=CardPayments.calculate(50000,300,3590,-1,0,0,0);
        assertEquals(2992,first.interestCents);
        assertTrue(first.interestEstimated);
        assertTrue(second.totalCents<first.totalCents);
        assertEquals(0,CardPayments.calculate(0,300,3590,-1,0,0,0).totalCents);
    }
    @Test public void rateIsEditableWithTwoDecimals(){
        assertEquals(725,CardPayments.parseRateBps("7,25"));
        try{CardPayments.parseRateBps("100.01");fail("Rate above 100 accepted");}
        catch(IllegalArgumentException expected){}
    }
}
