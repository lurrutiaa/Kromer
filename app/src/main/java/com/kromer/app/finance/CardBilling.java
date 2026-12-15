package com.kromer.app.finance;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class CardBilling {
    private CardBilling() {}

    public static final class Cycle {
        public final LocalDate cutDate;
        public final LocalDate dueDate;
        public final boolean estimated;
        private Cycle(LocalDate cutDate,LocalDate exactDueDate){
            this.cutDate=cutDate;
            this.dueDate=exactDueDate==null?cutDate.plusDays(20):exactDueDate;
            this.estimated=exactDueDate==null;
        }
    }

    public static final class Reminder {
        public static final int AFTER_CUT=0, WEEK_BEFORE_DUE=1, DAY_BEFORE_DUE=2, DUE_TODAY=3;
        public final int event;
        public final LocalDate dueDate;
        private Reminder(int event,LocalDate dueDate){this.event=event;this.dueDate=dueDate;}
        public String title(String cardName){
            return (event==AFTER_CUT?"Fecha de corte tarjeta ":"Fecha de pago tarjeta ")+cardName;
        }
        public String body(){
            return "Fecha máxima de pago: "+dueDate.format(DateTimeFormatter.ofPattern("d MMM yyyy",new Locale("es","SV")));
        }
    }

    public static Cycle nextCycle(int cutDay, LocalDate today){
        return nextCycle(cutDay,today,null);
    }
    public static Cycle nextCycle(int cutDay, LocalDate today,String exactDueDate){
        if(cutDay<1||cutDay>31)throw new IllegalArgumentException("Día de corte inválido");
        LocalDate exact=parseExactDate(exactDueDate);
        YearMonth month=YearMonth.from(today);
        for(int offset=-2;offset<=2;offset++){
            YearMonth candidate=month.plusMonths(offset);
            LocalDate cut=candidate.atDay(Math.min(cutDay,candidate.lengthOfMonth()));
            Cycle cycle=new Cycle(cut,belongsToCut(exact,cut)?exact:null);
            if(!cycle.dueDate.isBefore(today))return cycle;
        }
        throw new IllegalStateException("No se encontró el próximo ciclo");
    }
    private static LocalDate parseExactDate(String value){
        if(value==null||value.isEmpty())return null;
        try{return LocalDate.parse(value);}catch(RuntimeException ignored){return null;}
    }
    private static boolean belongsToCut(LocalDate due,LocalDate cut){
        return due!=null&&due.isAfter(cut)&&!due.isAfter(cut.plusDays(45));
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
    public static Reminder reminder(int cutDay,LocalDate today){
        return reminder(cutDay,today,null);
    }
    public static Reminder reminder(int cutDay,LocalDate today,String exactDueDate){
        if(cutDay<1||cutDay>31)return null;
        LocalDate exact=parseExactDate(exactDueDate);
        YearMonth month=YearMonth.from(today);
        for(int offset=-2;offset<=1;offset++){
            YearMonth candidate=month.plusMonths(offset);
            LocalDate cut=candidate.atDay(Math.min(cutDay,candidate.lengthOfMonth()));
            Cycle cycle=new Cycle(cut,belongsToCut(exact,cut)?exact:null);
            if(cycle.dueDate.equals(today))return new Reminder(Reminder.DUE_TODAY,cycle.dueDate);
            if(cycle.dueDate.minusDays(1).equals(today))return new Reminder(Reminder.DAY_BEFORE_DUE,cycle.dueDate);
            if(cycle.dueDate.minusDays(7).equals(today))return new Reminder(Reminder.WEEK_BEFORE_DUE,cycle.dueDate);
            if(cycle.cutDate.plusDays(1).equals(today))return new Reminder(Reminder.AFTER_CUT,cycle.dueDate);
        }
        return null;
    }
}
