package com.kromer.app.finance;

import java.time.LocalDate;
import java.time.YearMonth;

public final class CardBilling {
    private CardBilling() {}

    public static final class Cycle {
        public final LocalDate cutDate;
        public final LocalDate dueDate;
        private Cycle(LocalDate cutDate){
            this.cutDate=cutDate;
            this.dueDate=cutDate.plusDays(14);
        }
    }

    public static Cycle nextCycle(int cutDay, LocalDate today){
        if(cutDay<1||cutDay>31)throw new IllegalArgumentException("Día de corte inválido");
        YearMonth month=YearMonth.from(today);
        for(int offset=-1;offset<=1;offset++){
            YearMonth candidate=month.plusMonths(offset);
            Cycle cycle=new Cycle(candidate.atDay(Math.min(cutDay,candidate.lengthOfMonth())));
            if(!cycle.dueDate.isBefore(today))return cycle;
        }
        throw new IllegalStateException("No se encontró el próximo ciclo");
    }
    public static LocalDate nextCutDate(int cutDay,LocalDate today){
        if(cutDay<1||cutDay>31)throw new IllegalArgumentException("Día de corte inválido");
        YearMonth month=YearMonth.from(today);
        LocalDate cut=month.atDay(Math.min(cutDay,month.lengthOfMonth()));
        if(cut.isBefore(today)){
            month=month.plusMonths(1);
            cut=month.atDay(Math.min(cutDay,month.lengthOfMonth()));
        }
        return cut;
    }
    public static String reminder(int cutDay,LocalDate today){
        if(cutDay<1||cutDay>31)return null;
        YearMonth month=YearMonth.from(today);
        for(int offset=-1;offset<=1;offset++){
            Cycle cycle=new Cycle(month.plusMonths(offset).atDay(Math.min(cutDay,month.plusMonths(offset).lengthOfMonth())));
            if(cycle.dueDate.equals(today))return "Pago vence hoy";
            if(cycle.dueDate.minusDays(1).equals(today))return "Pago vence mañana";
            if(cycle.cutDate.equals(today))return "Corte de tarjeta hoy";
        }
        return null;
    }
}
