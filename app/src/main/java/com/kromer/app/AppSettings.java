package com.kromer.app;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;
import com.kromer.app.finance.ExpenseCategories;

public final class AppSettings {
    private static final String REMOVED_CATEGORY="Servicios electrónicos";
    public static final String[] CATEGORIES=ExpenseCategories.ALL;
    private final SharedPreferences prefs;
    public AppSettings(Context context){
        prefs=context.getSharedPreferences("kromer_settings",Context.MODE_PRIVATE);
        synchronized(AppSettings.class){
            if(!prefs.getBoolean("electronic_services_category_migrated",false)){
                long legacy=Math.max(0,prefs.getLong("budget_"+REMOVED_CATEGORY,0));
                SharedPreferences.Editor edit=prefs.edit()
                    .putBoolean("electronic_services_category_migrated",true)
                    .remove("budget_"+REMOVED_CATEGORY);
                if(legacy>0)edit.putLong("budget_Otros",sumBudget(Math.max(0,prefs.getLong("budget_Otros",0)),legacy));
                if(REMOVED_CATEGORY.equals(prefs.getString("default_expense_category","")))
                    edit.putString("default_expense_category","Otros");
                edit.apply();
            }
            if(!prefs.getBoolean("expense_categories_v2_migrated",false)){
                SharedPreferences.Editor edit=prefs.edit().putBoolean("expense_categories_v2_migrated",true);
                for(String oldName:new String[]{"Alimentación","Servicios del hogar","Comunicaciones","Compras y entretenimiento"}){
                    String current=ExpenseCategories.current(oldName);
                    long oldAmount=Math.max(0,prefs.getLong("budget_"+oldName,0));
                    if(oldAmount>0)edit.putLong("budget_"+current,sumBudget(Math.max(0,prefs.getLong("budget_"+current,0)),oldAmount));
                    edit.remove("budget_"+oldName);
                }
                edit.putString("default_expense_category",ExpenseCategories.current(prefs.getString("default_expense_category","Supermercado")));
                edit.apply();
            }
            if(!prefs.getBoolean("gasoline_category_removed",false)){
                long legacy=Math.max(0,prefs.getLong("budget_Gasolina",0));
                SharedPreferences.Editor edit=prefs.edit().putBoolean("gasoline_category_removed",true)
                    .remove("budget_Gasolina");
                if(legacy>0)edit.putLong("budget_Transporte",sumBudget(Math.max(0,prefs.getLong("budget_Transporte",0)),legacy));
                if("Gasolina".equals(prefs.getString("default_expense_category","")))
                    edit.putString("default_expense_category","Transporte");
                edit.apply();
            }
        }
    }
    private static long sumBudget(long first,long second){return first>Long.MAX_VALUE-second?Long.MAX_VALUE:first+second;}
    public String defaultAccount(){return prefs.getString("default_account","Efectivo");}
    public void setDefaultAccount(String value){prefs.edit().putString("default_account",value).apply();}
    public String defaultExpenseCategory(){
        String category=ExpenseCategories.current(prefs.getString("default_expense_category","Supermercado"));
        for(String allowed:CATEGORIES)if(allowed.equals(category))return category;
        return "Supermercado";
    }
    public void setDefaultExpenseCategory(String value){prefs.edit().putString("default_expense_category",value).apply();}
    public boolean defaultYearly(){return prefs.getBoolean("default_yearly",false);}
    public void setDefaultYearly(boolean value){prefs.edit().putBoolean("default_yearly",value).apply();}
    public long monthlySalaryCents(){return Math.max(0,prefs.getLong("monthly_salary_cents",0));}
    public void setMonthlySalaryCents(long cents){prefs.edit().putLong("monthly_salary_cents",Math.max(0,cents)).apply();}
    public int debtSalaryPercent(){return Math.max(0,Math.min(100,prefs.getInt("debt_salary_percent",50)));}
    public void setDebtSalaryPercent(int percent){prefs.edit().putInt("debt_salary_percent",Math.max(0,Math.min(100,percent))).apply();}
    public boolean includePersonalLoansInStrategies(){return prefs.getBoolean("include_personal_loans_in_strategies",false);}
    public void setIncludePersonalLoansInStrategies(boolean value){prefs.edit().putBoolean("include_personal_loans_in_strategies",value).apply();}
    public long monthlyDebtCapCents(){long salary=monthlySalaryCents();return salary/100*debtSalaryPercent()+(salary%100)*debtSalaryPercent()/100;}
    public boolean budgetEnabled(){return prefs.getBoolean("budget_enabled",true);}
    public void setBudgetEnabled(boolean value){prefs.edit().putBoolean("budget_enabled",value).apply();}
    public int budgetThreshold(){return prefs.getInt("budget_threshold",80);}
    public void setBudgetThreshold(int value){prefs.edit().putInt("budget_threshold",value==100?100:80).apply();}
    public long budget(String category){return prefs.getLong("budget_"+category,0);}
    public void setBudget(String category,long cents){prefs.edit().putLong("budget_"+category,Math.max(0,cents)).apply();}
    public Map<String,Long> budgets(){
        Map<String,Long> result=new LinkedHashMap<>();
        for(String category:CATEGORIES){long amount=budget(category);if(amount>0)result.put(category,amount);}
        return result;
    }
    public boolean bankEnabled(){return prefs.getBoolean("bank_enabled",false);}
    public void setBankEnabled(boolean value){prefs.edit().putBoolean("bank_enabled",value).apply();}
    public static final String DEFAULT_BANK_KEYWORDS="compra, consumo, purchase, compraste, pagaste, pago con tarjeta";
    public String bankKeywords(){String value=prefs.getString("bank_keywords",DEFAULT_BANK_KEYWORDS);
        return value==null||value.trim().isEmpty()?DEFAULT_BANK_KEYWORDS:value;}
    public void setBankKeywords(String value){prefs.edit().putString("bank_keywords",value.trim().isEmpty()?DEFAULT_BANK_KEYWORDS:value.trim()).apply();}
    public JSONObject toJson() throws JSONException {
        JSONObject json=new JSONObject();
        json.put("appearance",prefs.getString("appearance","dark"));
        json.put("themePalette",prefs.getString("theme_palette","default"));
        json.put("defaultAccount",defaultAccount());json.put("defaultExpenseCategory",defaultExpenseCategory());json.put("defaultYearly",defaultYearly());
        json.put("budgetEnabled",budgetEnabled());json.put("budgetThreshold",budgetThreshold());
        JSONObject limits=new JSONObject();for(String category:CATEGORIES)limits.put(category,budget(category));json.put("budgets",limits);
        json.put("bankEnabled",bankEnabled());json.put("bankKeywords",bankKeywords());
        json.put("monthlySalaryCents",monthlySalaryCents());json.put("debtSalaryPercent",debtSalaryPercent());
        json.put("includePersonalLoansInStrategies",includePersonalLoansInStrategies());return json;
    }
    public void applyJson(JSONObject json) throws JSONException {
        String mode=json.optString("appearance","dark");
        if(!mode.equals("dark")&&!mode.equals("light")&&!mode.equals("system")&&!mode.equals("material_you"))mode="dark";
        String theme=json.optString("themePalette","default");
        if(mode.equals("material_you")){mode="system";theme="pixies";}
        if(theme.equals("material")||theme.equals("material_you"))theme="pixies";
        if(!theme.equals("default")&&!theme.equals("ice")&&!theme.equals("pixies"))theme="default";
        String account=json.optString("defaultAccount","Efectivo");
        if(account.trim().isEmpty())account="Efectivo";
        String category=ExpenseCategories.current(json.optString("defaultExpenseCategory","Supermercado"));
        boolean validCategory=false;for(String allowed:CATEGORIES)if(allowed.equals(category)){validCategory=true;break;}
        if(!validCategory)category="Supermercado";
        SharedPreferences.Editor edit=prefs.edit().putString("appearance",mode).putString("theme_palette",theme).putString("default_account",account)
            .putString("default_expense_category",category)
            .putBoolean("default_yearly",json.optBoolean("defaultYearly",false))
            .putBoolean("budget_enabled",json.optBoolean("budgetEnabled",true))
            .putInt("budget_threshold",json.optInt("budgetThreshold",80)==100?100:80)
            .putBoolean("bank_enabled",json.optBoolean("bankEnabled",false))
            .putString("bank_keywords",json.optString("bankKeywords",DEFAULT_BANK_KEYWORDS))
            .putLong("monthly_salary_cents",Math.max(0,json.optLong("monthlySalaryCents",0)))
            .putInt("debt_salary_percent",Math.max(0,Math.min(100,json.optInt("debtSalaryPercent",50))))
            .putBoolean("include_personal_loans_in_strategies",json.optBoolean("includePersonalLoansInStrategies",false));
        JSONObject limits=json.optJSONObject("budgets");
        for(String budgetCategory:CATEGORIES){
            long amount=limits==null?0:Math.max(0,limits.optLong(budgetCategory,0));
            if(limits!=null)for(String oldName:new String[]{"Alimentación","Servicios del hogar","Comunicaciones","Compras y entretenimiento","Gasolina",REMOVED_CATEGORY})
                if(budgetCategory.equals(ExpenseCategories.current(oldName)))amount=sumBudget(amount,Math.max(0,limits.optLong(oldName,0)));
            edit.putLong("budget_"+budgetCategory,amount);
        }
        for(String oldName:new String[]{"Alimentación","Servicios del hogar","Comunicaciones","Compras y entretenimiento","Gasolina",REMOVED_CATEGORY})edit.remove("budget_"+oldName);
        edit.apply();
    }
}
