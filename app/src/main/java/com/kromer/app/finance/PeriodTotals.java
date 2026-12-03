package com.kromer.app.finance;

import com.kromer.app.data.Transaction;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PeriodTotals {
    private PeriodTotals() {}

    public static YearMonth transactionMonth(Transaction transaction, ZoneId zone) {
        return YearMonth.from(Instant.ofEpochMilli(transaction.occurredAt).atZone(zone));
    }
    public static boolean matches(Transaction transaction, YearMonth selectedMonth, boolean yearly, ZoneId zone) {
        YearMonth transactionMonth=transactionMonth(transaction,zone);
        return yearly?transactionMonth.getYear()==selectedMonth.getYear():transactionMonth.equals(selectedMonth);
    }
    public static long total(List<Transaction> transactions, String type, YearMonth selectedMonth, boolean yearly, ZoneId zone) {
        long gross=0;
        Map<YearMonth,Long> salaryByMonth=new HashMap<>();
        for(Transaction transaction:transactions){
            if(!"confirmed".equals(transaction.status)||!matchesType(type,transaction.type)||!matches(transaction,selectedMonth,yearly,zone))continue;
            gross+=transaction.amountCents;
            if("Ingreso".equals(type)&&transaction.applyLegalDeductions&&"Salario".equals(transaction.category))
                salaryByMonth.merge(transactionMonth(transaction,zone),transaction.amountCents,Long::sum);
        }
        if("Ingreso".equals(type))for(long salary:salaryByMonth.values())gross-=LegalDeductions.calculate(salary).totalCents;
        return gross;
    }
    public static long totalRange(List<Transaction> transactions,String type,LocalDate from,LocalDate through,ZoneId zone){
        if(from.isAfter(through))throw new IllegalArgumentException("Rango de fechas inválido");
        long gross=0;Map<YearMonth,Long> salaryByMonth=new HashMap<>();
        for(Transaction transaction:transactions){
            if(!"confirmed".equals(transaction.status)||!matchesType(type,transaction.type))continue;
            LocalDate date=Instant.ofEpochMilli(transaction.occurredAt).atZone(zone).toLocalDate();
            if(date.isBefore(from)||date.isAfter(through))continue;
            gross+=transaction.amountCents;
            if("Ingreso".equals(type)&&transaction.applyLegalDeductions&&"Salario".equals(transaction.category))
                salaryByMonth.merge(YearMonth.from(date),transaction.amountCents,Long::sum);
        }
        if("Ingreso".equals(type))for(long salary:salaryByMonth.values())gross-=LegalDeductions.calculate(salary).totalCents;
        return gross;
    }
    private static boolean matchesType(String requested,String actual){
        return "Gasto".equals(requested)?TransactionTypes.isExpense(actual):requested.equals(actual);
    }
}
