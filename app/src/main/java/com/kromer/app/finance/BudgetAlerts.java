package com.kromer.app.finance;

import com.kromer.app.data.Transaction;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class BudgetAlerts {
    private BudgetAlerts() {}
    public static final class Alert {
        public final String category;
        public final long spentCents, limitCents;
        public final int percent;
        Alert(String category,long spentCents,long limitCents){
            this.category=category;this.spentCents=spentCents;this.limitCents=limitCents;
            this.percent=(int)Math.min(Integer.MAX_VALUE,spentCents*100.0/limitCents);
        }
    }
    public static List<Alert> calculate(List<Transaction> transactions,YearMonth month,ZoneId zone,Map<String,Long> limits,int threshold){
        List<Alert> result=new ArrayList<>();
        for(Map.Entry<String,Long> entry:limits.entrySet()){
            long limit=entry.getValue();if(limit<=0)continue;
            long spent=0;
            for(Transaction t:transactions)if("confirmed".equals(t.status)&&TransactionTypes.isExpense(t.type)
                &&entry.getKey().equals(t.category)&&PeriodTotals.matches(t,month,false,zone))spent+=t.amountCents;
            if(spent*100.0/limit>=threshold)result.add(new Alert(entry.getKey(),spent,limit));
        }
        result.sort((a,b)->Integer.compare(b.percent,a.percent));
        return result;
    }
}
