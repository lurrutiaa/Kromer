package com.kromer.app.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.kromer.app.finance.ExpenseCategories;

public final class BackupJson {
    private BackupJson() {}
    public static final class Snapshot {
        public final List<Transaction> transactions;
        public final List<Debt> debts;
        public final List<Account> accounts;
        public final JSONObject settings;
        Snapshot(List<Transaction> transactions,List<Debt> debts,List<Account> accounts,JSONObject settings){
            this.transactions=transactions;this.debts=debts;this.accounts=accounts;this.settings=settings;
        }
    }
    private static Object nullable(String value){return value==null?JSONObject.NULL:value;}
    private static String optional(JSONObject json,String key){return json.isNull(key)?null:json.optString(key,null);}
    public static String encode(List<Transaction> transactions,List<Debt> debts,JSONObject settings) throws JSONException {
        return encode(transactions,debts,new ArrayList<>(),settings);
    }
    public static String encode(List<Transaction> transactions,List<Debt> debts,List<Account> accounts,JSONObject settings) throws JSONException {
        JSONObject root=new JSONObject();root.put("format",1);root.put("settings",settings);
        JSONArray accountRows=new JSONArray();for(Account a:accounts){JSONObject row=new JSONObject();row.put("id",a.id);
            row.put("name",a.name);row.put("bank",a.bank);row.put("type",a.type);
            row.put("openingBalanceCents",a.openingBalanceCents);accountRows.put(row);}root.put("accounts",accountRows);
        JSONArray debtRows=new JSONArray();
        for(Debt d:debts){
            JSONObject row=new JSONObject();row.put("id",d.id);row.put("kind",nullable(d.kind));row.put("alias",nullable(d.alias));
            row.put("name",nullable(d.name));row.put("bank",nullable(d.bank));row.put("cardType",nullable(d.cardType));
            row.put("cardNetwork",nullable(d.cardNetwork));row.put("loyaltyProgram",nullable(d.loyaltyProgram));row.put("artworkKey",nullable(d.artworkKey));row.put("cutDay",d.cutDay);row.put("paymentDueDate",nullable(d.paymentDueDate));
            row.put("parentCardId",d.parentCardId==null?JSONObject.NULL:d.parentCardId);
            row.put("openingBalanceCents",d.openingBalanceCents);row.put("limitOrOriginalCents",d.limitOrOriginalCents);
            row.put("monthlyPaymentCents",d.monthlyPaymentCents);row.put("termMonths",d.termMonths);row.put("capitalRateBps",d.capitalRateBps);
            row.put("annualInterestRateBps",d.annualInterestRateBps);row.put("interestAtCutCents",d.interestAtCutCents);
            row.put("feesCents",d.feesCents);row.put("installmentsCents",d.installmentsCents);row.put("overdueCents",d.overdueCents);
            row.put("committedPaymentCents",d.committedPaymentCents);row.put("fuelDiscountBps",d.fuelDiscountBps);
            row.put("fuelDiscountCapCents",d.fuelDiscountCapCents);row.put("updatedAt",d.updatedAt);debtRows.put(row);
        }
        root.put("debts",debtRows);
        JSONArray transactionRows=new JSONArray();
        for(Transaction t:transactions){
            JSONObject row=new JSONObject();row.put("id",t.id);row.put("occurredAt",t.occurredAt);
            row.put("amountCents",t.amountCents);row.put("type",nullable(t.type));row.put("category",nullable(t.category));
            row.put("description",nullable(t.description));row.put("note",nullable(t.note));row.put("account",nullable(t.account));
            row.put("transferToAccount",nullable(t.transferToAccount));row.put("source",nullable(t.source));
            row.put("status",nullable(t.status));row.put("debtId",t.debtId==null?JSONObject.NULL:t.debtId);
            row.put("applyLegalDeductions",t.applyLegalDeductions);row.put("sourceKey",nullable(t.sourceKey));
            row.put("installmentMonths",t.installmentMonths);transactionRows.put(row);
        }
        root.put("transactions",transactionRows);return root.toString();
    }
    public static Snapshot decode(String json) throws JSONException {
        JSONObject root=new JSONObject(json);
        if(root.getInt("format")!=1)throw new JSONException("Versión de respaldo no compatible");
        JSONArray debtRows=root.getJSONArray("debts"),transactionRows=root.getJSONArray("transactions");
        if(debtRows.length()>10000||transactionRows.length()>100000)throw new JSONException("Respaldo demasiado grande");
        List<Debt> debts=new ArrayList<>();Set<Long> debtIds=new HashSet<>();
        for(int i=0;i<debtRows.length();i++){
            JSONObject row=debtRows.getJSONObject(i);Debt d=new Debt();d.id=row.getLong("id");d.kind=row.getString("kind");
            d.alias=optional(row,"alias");d.name=row.getString("name");d.bank=optional(row,"bank");
            d.cardType=optional(row,"cardType");d.cardNetwork=optional(row,"cardNetwork");d.loyaltyProgram=optional(row,"loyaltyProgram");d.artworkKey=optional(row,"artworkKey");d.cutDay=row.optInt("cutDay",0);d.paymentDueDate=optional(row,"paymentDueDate");
            d.parentCardId=row.isNull("parentCardId")?null:row.getLong("parentCardId");
            d.openingBalanceCents=row.getLong("openingBalanceCents");d.limitOrOriginalCents=row.getLong("limitOrOriginalCents");
            d.monthlyPaymentCents=row.getLong("monthlyPaymentCents");d.termMonths=row.optInt("termMonths",0);d.capitalRateBps=row.optInt("capitalRateBps",300);
            d.annualInterestRateBps=row.optInt("annualInterestRateBps",0);d.interestAtCutCents=row.optLong("interestAtCutCents",-1);
            d.feesCents=row.optLong("feesCents",0);d.installmentsCents=row.optLong("installmentsCents",0);
            d.overdueCents=row.optLong("overdueCents",0);d.committedPaymentCents=row.optLong("committedPaymentCents",0);
            d.fuelDiscountBps=row.optInt("fuelDiscountBps",0);d.fuelDiscountCapCents=row.optLong("fuelDiscountCapCents",0);
            d.updatedAt=row.getLong("updatedAt");
            if(d.paymentDueDate!=null)try{java.time.LocalDate.parse(d.paymentDueDate);}
            catch(RuntimeException invalidDate){throw new JSONException("Fecha de pago inválida en el respaldo");}
            if(d.id<=0||!debtIds.add(d.id)||d.name.trim().isEmpty()||d.openingBalanceCents<0||d.limitOrOriginalCents<0||d.monthlyPaymentCents<0||d.termMonths<0
                ||d.cutDay<0||d.cutDay>31||d.capitalRateBps<0||d.capitalRateBps>10000||d.annualInterestRateBps<0||d.annualInterestRateBps>10000
                ||d.interestAtCutCents< -1||d.feesCents<0||d.installmentsCents<0||d.overdueCents<0||d.committedPaymentCents<0
                ||d.fuelDiscountBps<0||d.fuelDiscountBps>10000||d.fuelDiscountCapCents<0
                ||(d.parentCardId!=null&&d.parentCardId<=0))
                throw new JSONException("Deuda inválida en el respaldo");
            debts.add(d);
        }
        for(Debt d:debts)if(d.parentCardId!=null){
            boolean found=false;for(Debt parent:debts)if(parent.id==d.parentCardId&&"Tarjeta".equals(parent.kind)){found=true;break;}
            if(!found||!"Extra-financiamiento".equals(d.kind))throw new JSONException("Extra-financiamiento sin tarjeta en el respaldo");
        }
        Set<Long> cardIds=new HashSet<>();for(Debt debt:debts)if("Tarjeta".equals(debt.kind))cardIds.add(debt.id);
        List<Transaction> transactions=new ArrayList<>();Set<Long> transactionIds=new HashSet<>();
        for(int i=0;i<transactionRows.length();i++){
            JSONObject row=transactionRows.getJSONObject(i);Transaction t=new Transaction();t.id=row.getLong("id");
            t.occurredAt=row.getLong("occurredAt");t.amountCents=row.getLong("amountCents");t.type=row.getString("type");
            t.category=optional(row,"category");
            if(t.category!=null)t.category=ExpenseCategories.current(t.category);
            t.description=row.getString("description");t.note=optional(row,"note");t.account=optional(row,"account");
            t.transferToAccount=optional(row,"transferToAccount");
            t.source=optional(row,"source");t.status=row.getString("status");
            t.debtId=row.isNull("debtId")?null:row.getLong("debtId");t.applyLegalDeductions=row.optBoolean("applyLegalDeductions",false);
            t.sourceKey=optional(row,"sourceKey");t.installmentMonths=row.optInt("installmentMonths",0);
            if(t.id<=0||!transactionIds.add(t.id)||t.occurredAt<=0||t.amountCents<=0||t.description.trim().isEmpty()
                ||!(t.type.equals("Gasto")||t.type.equals("Ingreso")||t.type.equals("Pago de deuda")||t.type.equals("Transferencia")||t.type.equals("Tasa 0%")||t.type.equals("Descuento de tarjeta"))
                ||(t.type.equals("Descuento de tarjeta")&&t.debtId!=null&&!cardIds.contains(t.debtId))
                ||(t.type.equals("Tasa 0%")&&!validInstallmentMonths(t.installmentMonths))
                ||(t.type.equals("Tasa 0%")&&t.debtId!=null&&!cardIds.contains(t.debtId))
                ||(!t.type.equals("Tasa 0%")&&t.installmentMonths!=0)
                ||!(t.status.equals("confirmed")||t.status.equals("draft"))||(t.debtId!=null&&!debtIds.contains(t.debtId))
                ||(t.transferToAccount!=null&&(!"Transferencia".equals(t.type)||t.account==null||t.account.equals(t.transferToAccount))))
                throw new JSONException("Movimiento inválido en el respaldo");
            transactions.add(t);
        }
        List<Account> accounts=new ArrayList<>();JSONArray accountRows=root.optJSONArray("accounts");
        if(accountRows!=null){if(accountRows.length()>10000)throw new JSONException("Demasiadas cuentas");
            Set<Long> accountIds=new HashSet<>();for(int i=0;i<accountRows.length();i++){
                JSONObject row=accountRows.getJSONObject(i);Account a=new Account();a.id=row.getLong("id");
                a.name=row.getString("name");a.bank=row.getString("bank");a.type=row.getString("type");
                a.openingBalanceCents=row.getLong("openingBalanceCents");
                if(a.id<=0||!accountIds.add(a.id)||a.name.trim().isEmpty()||a.bank.trim().isEmpty()||a.openingBalanceCents<0)
                    throw new JSONException("Cuenta inválida en el respaldo");accounts.add(a);
            }}
        return new Snapshot(transactions,debts,accounts,root.getJSONObject("settings"));
    }
    private static boolean validInstallmentMonths(int months){
        return months==2||months==3||months==6||months==12||months==18||months==24||months==36;
    }
}
