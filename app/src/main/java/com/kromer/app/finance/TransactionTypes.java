package com.kromer.app.finance;

public final class TransactionTypes {
    private TransactionTypes() {}

    public static boolean isExpense(String type) {
        return "Gasto".equals(type) || "Tasa 0%".equals(type);
    }

    public static boolean isCardPurchase(String type, Long debtId) {
        return debtId != null && isExpense(type);
    }
}
