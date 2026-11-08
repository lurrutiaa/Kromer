package com.kromer.app.finance;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Implements the workbook's monthly AFP, ISSS, and Renta formula in USD cents. */
public final class LegalDeductions {
    private LegalDeductions() {}

    public static final class Breakdown {
        public final long afpCents, isssCents, rentaCents, totalCents;
        private Breakdown(long afpCents, long isssCents, long rentaCents, long totalCents) {
            this.afpCents=afpCents;this.isssCents=isssCents;this.rentaCents=rentaCents;this.totalCents=totalCents;
        }
    }

    private static BigDecimal dollars(String value) { return new BigDecimal(value); }
    private static long cents(BigDecimal value) { return value.movePointRight(2).setScale(0,RoundingMode.HALF_UP).longValueExact(); }

    public static Breakdown calculate(long grossCents) {
        if(grossCents<0)throw new IllegalArgumentException("grossCents must be nonnegative");
        BigDecimal base=BigDecimal.valueOf(grossCents,2);
        BigDecimal afp=base.multiply(dollars("0.0725"));
        BigDecimal isss=base.multiply(dollars("0.03")).min(dollars("30"));
        BigDecimal taxable=base.subtract(afp).subtract(isss);
        BigDecimal renta;
        if(taxable.compareTo(dollars("472"))<=0)renta=BigDecimal.ZERO;
        else if(taxable.compareTo(dollars("895.24"))<=0)renta=taxable.subtract(dollars("472")).multiply(dollars("0.1")).add(dollars("17.67"));
        else if(taxable.compareTo(dollars("2038.1"))<=0)renta=taxable.subtract(dollars("895.24")).multiply(dollars("0.2")).add(dollars("60"));
        else renta=taxable.subtract(dollars("2038.1")).multiply(dollars("0.3")).add(dollars("288.57"));
        return new Breakdown(cents(afp),cents(isss),cents(renta),cents(afp.add(isss).add(renta)));
    }
}
