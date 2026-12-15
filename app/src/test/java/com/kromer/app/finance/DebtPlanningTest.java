package com.kromer.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.kromer.app.data.Debt;
import java.util.Arrays;
import org.junit.Test;

public class DebtPlanningTest {
    private Debt debt(long id, long balance, int rate) {
        Debt d = new Debt(); d.id = id; d.kind = "Tarjeta";
        d.openingBalanceCents = balance; d.annualInterestRateBps = rate; return d;
    }

    @Test public void strategiesUseDifferentPriority() {
        Debt small = debt(1, 20000, 1000), expensive = debt(2, 80000, 4200), paid = debt(3, 0, 9000);
        assertEquals(2, DebtPlanning.priority(Arrays.asList(small, expensive, paid), DebtPlanning.AVALANCHE).get(0).id);
        assertEquals(1, DebtPlanning.priority(Arrays.asList(small, expensive, paid), DebtPlanning.SNOWBALL).get(0).id);
        assertEquals(2, DebtPlanning.priority(Arrays.asList(small, expensive, paid), DebtPlanning.SNOWBALL).size());
    }

    @Test public void releasePaymentPrioritizesShortestCurrentPayoff() {
        Debt small = debt(1, 30000, 3000), large = debt(2, 60000, 1000);
        large.kind="Préstamo";large.monthlyPaymentCents=30000;
        assertEquals(2, DebtPlanning.priority(Arrays.asList(small, large), DebtPlanning.RELEASE_PAYMENT).get(0).id);
    }

    @Test public void personalLoansAreExcludedUnlessEnabled(){
        Debt card=debt(1,50000,3000),loan=debt(2,100000,1200),extra=debt(3,20000,1200);
        loan.kind="Préstamo";loan.monthlyPaymentCents=10000;
        extra.kind="Extra-financiamiento";
        assertEquals(2,DebtPlanning.strategyDebts(Arrays.asList(card,loan,extra),false).size());
        assertEquals(3,DebtPlanning.strategyDebts(Arrays.asList(card,loan,extra),true).size());
        DebtPlanning.Plan excluded=DebtPlanning.planWithinBudget(
            DebtPlanning.strategyDebts(Arrays.asList(card,loan,extra),false),DebtPlanning.AVALANCHE,20000);
        assertEquals(2,excluded.payments.size());
        assertTrue(excluded.payments.stream().noneMatch(payment->"Préstamo".equals(payment.debt.kind)));
    }

    @Test public void suggestedPlanIgnoresCommittedAmountsAndPaysOffByTarget(){
        Debt small=debt(1,20000,1000),expensive=debt(2,80000,4200);
        DebtPlanning.Plan avalanche=DebtPlanning.plan(Arrays.asList(small,expensive),DebtPlanning.AVALANCHE,12);
        assertEquals(2,DebtPlanning.plan(Arrays.asList(small,expensive),DebtPlanning.SNOWBALL,12).payments.size());
        assertEquals(2,avalanche.payments.get(0).debt.id);
        assertTrue(avalanche.monthsToDebtFree<=12);
        assertEquals(avalanche.monthlyTotalCents,avalanche.payments.get(0).amountCents+avalanche.payments.get(1).amountCents);
        small.committedPaymentCents=40000;expensive.committedPaymentCents=1000;
        DebtPlanning.Plan withCommitments=DebtPlanning.plan(Arrays.asList(small,expensive),DebtPlanning.AVALANCHE,12);
        assertEquals(avalanche.monthlyTotalCents,withCommitments.monthlyTotalCents);
        assertEquals(avalanche.payments.get(0).amountCents,withCommitments.payments.get(0).amountCents);
        DebtPlanning.Plan snowball=DebtPlanning.plan(Arrays.asList(small,expensive),DebtPlanning.SNOWBALL,12);
        assertTrue(avalanche.payments.get(0).amountCents>snowball.payments.get(1).amountCents);
    }

    @Test public void singleDebtHasSameSuggestionAcrossStrategies(){
        Debt only=debt(1,100000,3600);
        long avalanche=DebtPlanning.plan(Arrays.asList(only),DebtPlanning.AVALANCHE,24).monthlyTotalCents;
        assertEquals(avalanche,DebtPlanning.plan(Arrays.asList(only),DebtPlanning.SNOWBALL,24).monthlyTotalCents);
        assertEquals(avalanche,DebtPlanning.plan(Arrays.asList(only),DebtPlanning.RELEASE_PAYMENT,24).monthlyTotalCents);
    }

    @Test public void salaryCapLimitsSuggestionAndExtendsPayoffTime(){
        Debt card=debt(1,120000,2400);
        DebtPlanning.Plan target=DebtPlanning.plan(Arrays.asList(card),DebtPlanning.AVALANCHE,12);
        DebtPlanning.Plan capped=DebtPlanning.plan(Arrays.asList(card),DebtPlanning.AVALANCHE,12,8000);
        assertTrue(target.monthlyTotalCents>8000);
        assertTrue(capped.salaryLimitReached);
        assertTrue(capped.affordable);
        assertTrue(capped.monthlyTotalCents<=8000);
        assertTrue(capped.monthsToDebtFree>12);
    }
    @Test public void everyStrategyRespectsTheConfiguredMonthlyCap(){
        Debt high=debt(1,120000,5000),low=debt(2,70000,2000);
        for(int strategy:new int[]{DebtPlanning.AVALANCHE,DebtPlanning.SNOWBALL,DebtPlanning.RELEASE_PAYMENT}){
            DebtPlanning.Plan plan=DebtPlanning.plan(Arrays.asList(high,low),strategy,6,48750);
            assertTrue(plan.affordable);
            assertTrue(plan.monthlyTotalCents<=48750);
            long allocated=0;for(DebtPlanning.PaymentSuggestion payment:plan.payments)allocated+=payment.amountCents;
            assertEquals(plan.monthlyTotalCents,allocated);
        }
    }

    @Test public void salaryBelowRequiredPaymentHasNoSuggestion(){
        Debt loan=debt(1,120000,1200);loan.kind="Préstamo";loan.monthlyPaymentCents=12000;
        DebtPlanning.Plan capped=DebtPlanning.plan(Arrays.asList(loan),DebtPlanning.AVALANCHE,12,8000);
        assertTrue(capped.salaryLimitReached);
        assertTrue(!capped.affordable);
        assertTrue(capped.payments.isEmpty());
    }

    @Test public void budgetPlanEstimatesPayoffWithoutASelectedTerm(){
        Debt expensive=debt(1,80000,4200),small=debt(2,20000,1000);
        for(int strategy:new int[]{DebtPlanning.AVALANCHE,DebtPlanning.SNOWBALL,DebtPlanning.RELEASE_PAYMENT}){
            DebtPlanning.Plan plan=DebtPlanning.planWithinBudget(Arrays.asList(expensive,small),strategy,12000);
            assertTrue(plan.affordable);
            assertTrue(plan.monthlyTotalCents<=12000);
            assertTrue(plan.monthsToDebtFree>0);
            assertTrue(plan.payments.get(0).payoffMonth>0);
            assertTrue(plan.payments.get(1).payoffMonth>0);
        }
    }

    @Test public void budgetBelowMinimumDoesNotSuggestPayments(){
        Debt loan=debt(1,120000,1200);loan.kind="Préstamo";loan.monthlyPaymentCents=12000;
        DebtPlanning.Plan plan=DebtPlanning.planWithinBudget(Arrays.asList(loan),DebtPlanning.AVALANCHE,8000);
        assertTrue(!plan.affordable);
        assertTrue(plan.payments.isEmpty());
    }

    @Test public void loanEstimateIncludesInterest() {
        assertEquals(10000, DebtPlanning.estimatedLoanPayment(120000, 0, 12));
        assertEquals(10550, DebtPlanning.estimatedLoanPayment(120000, 1000, 12));
    }

    @Test public void annualRateParsesAsPercent() {
        assertEquals(1250, DebtPlanning.parseRateBps("12.5"));
        assertEquals(4704, DebtPlanning.parseRateBps("47,04"));
    }
}
