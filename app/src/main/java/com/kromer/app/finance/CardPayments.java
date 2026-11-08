package com.kromer.app.finance;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CardPayments {
    private CardPayments() {}

    public static final class Breakdown {
        public final long capitalCents,interestCents,interestTaxCents,feesCents,installmentsCents,overdueCents,totalCents;
        public final boolean interestEstimated;
        private Breakdown(long capital,long interest,long tax,long fees,long installments,long overdue,boolean estimated){
            capitalCents=capital;interestCents=interest;interestTaxCents=tax;feesCents=fees;
            installmentsCents=installments;overdueCents=overdue;interestEstimated=estimated;
            totalCents=Math.addExact(Math.addExact(Math.addExact(capital,interest),Math.addExact(tax,fees)),
                Math.addExact(installments,overdue));
        }
    }

    public static Breakdown calculate(long balanceCents,int capitalRateBps,int annualRateBps,
                                      long interestAtCutCents,long feesCents,long installmentsCents,long overdueCents){
        if(balanceCents<0||capitalRateBps<0||capitalRateBps>10000||annualRateBps<0||annualRateBps>10000
            ||interestAtCutCents< -1||feesCents<0||installmentsCents<0||overdueCents<0)
            throw new IllegalArgumentException("Componentes inválidos");
        long capital=BigDecimal.valueOf(balanceCents).multiply(BigDecimal.valueOf(capitalRateBps))
            .divide(BigDecimal.valueOf(10000),0,RoundingMode.CEILING).longValueExact();
        long interest=interestAtCutCents>=0?interestAtCutCents:BigDecimal.valueOf(balanceCents)
            .multiply(BigDecimal.valueOf(annualRateBps)).divide(BigDecimal.valueOf(120000),0,RoundingMode.HALF_UP).longValueExact();
        long tax=BigDecimal.valueOf(interest).multiply(BigDecimal.valueOf(13))
            .divide(BigDecimal.valueOf(100),0,RoundingMode.HALF_UP).longValueExact();
        return new Breakdown(capital,interest,tax,feesCents,installmentsCents,overdueCents,interestAtCutCents<0);
    }

    public static int parseRateBps(String value){
        BigDecimal percent=new BigDecimal(value.trim().replace(',','.'));
        if(percent.signum()<0||percent.compareTo(BigDecimal.valueOf(100))>0)
            throw new IllegalArgumentException("El porcentaje debe estar entre 0 y 100");
        return percent.movePointRight(2).setScale(0,RoundingMode.UNNECESSARY).intValueExact();
    }
}
