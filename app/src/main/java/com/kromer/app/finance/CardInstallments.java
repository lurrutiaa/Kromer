package com.kromer.app.finance;

import com.kromer.app.data.Debt;
import com.kromer.app.data.Transaction;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Separates the unpaid 0% principal from a card's interest-bearing balance. */
public final class CardInstallments {
    private CardInstallments() {}

    public static final class Purchase {
        public final long transactionId;
        public final String description;
        public final long originalCents;
        public final long remainingCents;
        public final long monthlyCents;
        public final int months;
        private Purchase(Item item){
            transactionId=item.transaction.id;description=item.transaction.description;
            originalCents=item.transaction.amountCents;remainingCents=item.remaining;
            months=item.transaction.installmentMonths;
            monthlyCents=(originalCents+months-1)/months;
        }
    }

    public static final class Summary {
        public final long revolvingCents;
        public final long installmentCents;
        public final List<Purchase> purchases;
        private Summary(long revolvingCents,long installmentCents,List<Purchase> purchases){
            this.revolvingCents=revolvingCents;this.installmentCents=installmentCents;this.purchases=purchases;
        }
    }

    private static final class Item {
        final Transaction transaction;
        final LocalDate firstCut;
        long remaining;
        Item(Transaction transaction,int cutDay,ZoneId zone){
            this.transaction=transaction;remaining=transaction.amountCents;
            LocalDate date=Instant.ofEpochMilli(transaction.occurredAt).atZone(zone).toLocalDate();
            firstCut=cutDay>0?CardBilling.nextCutDate(cutDay,date):date;
        }
        long billedRemaining(LocalDate paymentDate,int cutDay){
            if(paymentDate.isBefore(firstCut))return 0;
            int day=cutDay>0?cutDay:firstCut.getDayOfMonth();
            YearMonth month=YearMonth.from(paymentDate);
            long elapsed=ChronoUnit.MONTHS.between(YearMonth.from(firstCut),month);
            if(paymentDate.getDayOfMonth()<Math.min(day,month.lengthOfMonth()))elapsed--;
            long billedCount=Math.min(transaction.installmentMonths,elapsed+1);
            if(billedCount<=0)return 0;
            long amount=transaction.amountCents;
            long billed=(amount/transaction.installmentMonths)*billedCount
                +(amount%transaction.installmentMonths)*billedCount/transaction.installmentMonths;
            return Math.min(remaining,Math.max(0,billed-(amount-remaining)));
        }
    }

    public static Summary forCard(Debt card,List<Transaction> transactions,ZoneId zone){
        List<Transaction> history=new ArrayList<>();
        for(Transaction t:transactions)if(t.debtId!=null&&t.debtId==card.id&&"confirmed".equals(t.status)
            &&("Gasto".equals(t.type)||"Tasa 0%".equals(t.type)||"Pago de deuda".equals(t.type)
                ||"Descuento de tarjeta".equals(t.type)))history.add(t);
        history.sort(Comparator.comparingLong((Transaction t)->t.occurredAt).thenComparingLong(t->t.id));
        long revolving=Math.max(0,card.openingBalanceCents);
        for(Transaction t:history)revolving+="Pago de deuda".equals(t.type)||"Descuento de tarjeta".equals(t.type)
            ?t.amountCents:-t.amountCents;
        revolving=Math.max(0,revolving);
        List<Item> items=new ArrayList<>();
        for(Transaction t:history){
            if("Gasto".equals(t.type)){revolving+=t.amountCents;continue;}
            if("Tasa 0%".equals(t.type)){
                if(t.installmentMonths>0)items.add(new Item(t,card.cutDay,zone));
                else revolving+=t.amountCents;
                continue;
            }
            long payment=t.amountCents;
            if("Descuento de tarjeta".equals(t.type)){
                long applied=Math.min(payment,revolving);revolving-=applied;payment-=applied;
                for(Item item:items){
                    if(payment==0)break;
                    applied=Math.min(payment,item.remaining);item.remaining-=applied;payment-=applied;
                }
                continue;
            }
            LocalDate paymentDate=Instant.ofEpochMilli(t.occurredAt).atZone(zone).toLocalDate();
            for(Item item:items){
                long applied=Math.min(payment,item.billedRemaining(paymentDate,card.cutDay));
                item.remaining-=applied;payment-=applied;
                if(payment==0)break;
            }
            long appliedToRevolving=Math.min(payment,revolving);
            revolving-=appliedToRevolving;payment-=appliedToRevolving;
            for(Item item:items){
                if(payment==0)break;
                long applied=Math.min(payment,item.remaining);
                item.remaining-=applied;payment-=applied;
            }
        }
        long installmentTotal=0;for(Item item:items)installmentTotal+=item.remaining;
        long difference=Math.max(0,card.openingBalanceCents)-revolving-installmentTotal;
        if(difference>0)revolving+=difference;
        else if(difference<0){
            long reduction=-difference;
            long fromRevolving=Math.min(reduction,revolving);revolving-=fromRevolving;reduction-=fromRevolving;
            for(Item item:items){
                long applied=Math.min(reduction,item.remaining);item.remaining-=applied;reduction-=applied;
                if(reduction==0)break;
            }
        }
        List<Purchase> active=new ArrayList<>();installmentTotal=0;
        for(Item item:items)if(item.remaining>0){
            active.add(new Purchase(item));installmentTotal+=item.remaining;
        }
        return new Summary(revolving,installmentTotal,active);
    }
}
