package com.kromer.app.finance;

import com.kromer.app.data.Debt;
import com.kromer.app.data.Transaction;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class DebtPlanning {
    public static final int AVALANCHE = 0, SNOWBALL = 1, RELEASE_PAYMENT = 2;
    private DebtPlanning() {}

    public static final class PaymentSuggestion {
        public final Debt debt;
        public final long amountCents;
        public final int payoffMonth;
        private PaymentSuggestion(Debt debt,long amountCents,int payoffMonth){
            this.debt=debt;this.amountCents=amountCents;this.payoffMonth=payoffMonth;
        }
    }

    public static final class Plan {
        public final List<PaymentSuggestion> payments;
        public final long monthlyTotalCents;
        public final int monthsToDebtFree;
        public final long estimatedInterestCents;
        public final boolean salaryLimitReached;
        public final boolean affordable;
        private Plan(List<PaymentSuggestion> payments,long monthlyTotalCents,int monthsToDebtFree,long estimatedInterestCents,
                     boolean salaryLimitReached,boolean affordable){
            this.payments=payments;this.monthlyTotalCents=monthlyTotalCents;
            this.monthsToDebtFree=monthsToDebtFree;this.estimatedInterestCents=estimatedInterestCents;
            this.salaryLimitReached=salaryLimitReached;this.affordable=affordable;
        }
    }

    private static final class Simulation {
        final long[] firstPayments;
        final int[] payoffMonths;
        final int months;
        final long interest;
        final boolean finished;
        final boolean insufficientForMinimum;
        Simulation(long[] firstPayments,int[] payoffMonths,int months,long interest,boolean finished,boolean insufficientForMinimum){
            this.firstPayments=firstPayments;this.payoffMonths=payoffMonths;
            this.months=months;this.interest=interest;this.finished=finished;this.insufficientForMinimum=insufficientForMinimum;
        }
    }

    public static int parseRateBps(String value) {
        BigDecimal percent = new BigDecimal(value.trim().replace(',', '.'));
        if (percent.signum() < 0 || percent.compareTo(BigDecimal.valueOf(100)) > 0)
            throw new IllegalArgumentException("El porcentaje debe estar entre 0 y 100");
        return percent.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).intValueExact();
    }

    public static List<Debt> priority(List<Debt> debts, int strategy) {
        List<Debt> ordered = new ArrayList<>();
        for (Debt debt : debts) if (debt.openingBalanceCents > 0) ordered.add(debt);
        Comparator<Debt> byBalance = Comparator.comparingLong(d -> d.openingBalanceCents);
        if (strategy == AVALANCHE) ordered.sort(Comparator.<Debt>comparingInt(d -> d.annualInterestRateBps)
            .reversed().thenComparing(byBalance).thenComparingLong(d -> d.id));
        else if (strategy == RELEASE_PAYMENT) ordered.sort(Comparator
            .comparingDouble((Debt d) -> planningFloor(d,d.openingBalanceCents) > 0
                ? d.openingBalanceCents / (double) planningFloor(d,d.openingBalanceCents) : Double.POSITIVE_INFINITY)
            .thenComparing(Comparator.comparingInt((Debt d) -> d.annualInterestRateBps).reversed())
            .thenComparing(byBalance).thenComparingLong(d -> d.id));
        else ordered.sort(byBalance.thenComparing(Comparator.comparingInt((Debt d) -> d.annualInterestRateBps).reversed())
            .thenComparingLong(d -> d.id));
        return ordered;
    }

    public static long estimatedLoanPayment(long principalCents, int annualRateBps, int months) {
        if (principalCents <= 0 || months <= 0) return 0;
        double rate = annualRateBps / 120000.0;
        double payment = rate == 0 ? (double) principalCents / months
            : principalCents * rate / (1 - Math.pow(1 + rate, -months));
        return Math.round(payment);
    }

    private static long monthlyInterest(long balance,int annualRateBps){
        return Math.round(balance * (annualRateBps / 120000.0));
    }

    private static long planningFloor(Debt debt,long balance){
        long interest=monthlyInterest(balance,debt.annualInterestRateBps);
        long due=balance+interest;
        if("Préstamo".equals(debt.kind)||"Cuota 0%".equals(debt.kind))
            return Math.min(due,Math.max(0,debt.monthlyPaymentCents));
        long principalPart=Math.max(1,(balance+99)/100);
        return Math.min(due,interest+principalPart);
    }

    public static List<Debt> strategyDebts(List<Debt> debts,boolean includePersonalLoans){
        List<Debt> included=new ArrayList<>();
        for(Debt debt:debts)if(includePersonalLoans||!"Préstamo".equals(debt.kind))included.add(debt);
        return included;
    }

    public static List<Debt> separateCardInstallments(List<Debt> debts,List<Transaction> transactions,ZoneId zone){
        List<Debt> separated=new ArrayList<>();
        for(Debt debt:debts){
            if(!"Tarjeta".equals(debt.kind)){separated.add(debt);continue;}
            CardInstallments.Summary installments=CardInstallments.forCard(debt,transactions,zone);
            if(installments.installmentCents==0){separated.add(debt);continue;}
            Debt revolving=new Debt();revolving.id=debt.id;revolving.kind=debt.kind;
            revolving.name=debt.name;revolving.alias=debt.alias;
            revolving.openingBalanceCents=installments.revolvingCents;
            revolving.annualInterestRateBps=debt.annualInterestRateBps;
            if(revolving.openingBalanceCents>0)separated.add(revolving);
            for(CardInstallments.Purchase purchase:installments.purchases){
                Debt installment=new Debt();installment.id=-purchase.transactionId;
                installment.parentCardId=debt.id;installment.kind="Cuota 0%";
                installment.name="Tasa 0% · "+purchase.description;
                installment.openingBalanceCents=purchase.remainingCents;
                installment.monthlyPaymentCents=Math.min(purchase.remainingCents,purchase.monthlyCents);
                separated.add(installment);
            }
        }
        return separated;
    }

    public static Plan plan(List<Debt> debts,int strategy,int targetMonths){
        return plan(debts,strategy,targetMonths,Long.MAX_VALUE);
    }

    public static Plan planWithinBudget(List<Debt> debts,int strategy,long monthlyBudgetCents){
        if(monthlyBudgetCents<0)throw new IllegalArgumentException("Presupuesto mensual inválido");
        List<Debt> ordered=priority(debts,strategy);
        if(ordered.isEmpty())return new Plan(new ArrayList<>(),0,0,0,false,true);
        Simulation result=simulate(ordered,monthlyBudgetCents,600);
        if(result.insufficientForMinimum)
            return new Plan(new ArrayList<>(),0,0,0,true,false);
        List<PaymentSuggestion> payments=new ArrayList<>();long firstTotal=0;
        for(int i=0;i<ordered.size();i++){
            payments.add(new PaymentSuggestion(ordered.get(i),result.firstPayments[i],result.payoffMonths[i]));
            firstTotal+=result.firstPayments[i];
        }
        return new Plan(payments,firstTotal,result.finished?result.months:0,result.interest,false,true);
    }

    public static Plan plan(List<Debt> debts,int strategy,int targetMonths,long monthlyCapCents){
        if(targetMonths<1||targetMonths>360)throw new IllegalArgumentException("Plazo objetivo inválido");
        List<Debt> ordered=priority(debts,strategy);
        if(ordered.isEmpty())return new Plan(new ArrayList<>(),0,0,0,false,true);
        long high=0;
        for(Debt debt:ordered)high=Math.addExact(high,Math.addExact(debt.openingBalanceCents,
            monthlyInterest(debt.openingBalanceCents,debt.annualInterestRateBps)));
        long low=0;
        while(low<high){
            long mid=low+(high-low)/2;
            if(simulate(ordered,mid,targetMonths).finished)high=mid;
            else low=mid+1;
        }
        boolean capped=monthlyCapCents<Long.MAX_VALUE&&low>monthlyCapCents;
        Simulation result=capped?simulate(ordered,Math.max(0,monthlyCapCents),600):simulate(ordered,low,targetMonths);
        if(result.insufficientForMinimum)
            return new Plan(new ArrayList<>(),0,0,0,capped,false);
        List<PaymentSuggestion> payments=new ArrayList<>();long firstTotal=0;
        for(int i=0;i<ordered.size();i++){
            payments.add(new PaymentSuggestion(ordered.get(i),result.firstPayments[i],result.payoffMonths[i]));
            firstTotal+=result.firstPayments[i];
        }
        return new Plan(payments,firstTotal,result.finished?result.months:0,result.interest,capped,true);
    }

    private static Simulation simulate(List<Debt> debts,long monthlyBudget,int maxMonths){
        int size=debts.size();long[] balances=new long[size],first=new long[size];int[] payoff=new int[size];
        for(int i=0;i<size;i++)balances[i]=debts.get(i).openingBalanceCents;
        long totalInterest=0;
        for(int month=1;month<=maxMonths;month++){
            long[] due=new long[size],payment=new long[size];long required=0;
            for(int i=0;i<size;i++)if(balances[i]>0){
                long interest=monthlyInterest(balances[i],debts.get(i).annualInterestRateBps);
                totalInterest+=interest;due[i]=balances[i]+interest;
                payment[i]=planningFloor(debts.get(i),balances[i]);required+=payment[i];
            }
            if(required>monthlyBudget)return new Simulation(first,payoff,month,totalInterest,false,true);
            long extra=monthlyBudget-required;
            for(int i=0;i<size&&extra>0;i++){
                if("Cuota 0%".equals(debts.get(i).kind))continue;
                long add=Math.min(extra,due[i]-payment[i]);payment[i]+=add;extra-=add;
            }
            boolean finished=true;
            for(int i=0;i<size;i++){
                balances[i]=due[i]-payment[i];
                if(month==1)first[i]=payment[i];
                if(balances[i]==0&&due[i]>0&&payoff[i]==0)payoff[i]=month;
                if(balances[i]>0)finished=false;
            }
            if(finished)return new Simulation(first,payoff,month,totalInterest,true,false);
        }
        return new Simulation(first,payoff,maxMonths,totalInterest,false,false);
    }
}
