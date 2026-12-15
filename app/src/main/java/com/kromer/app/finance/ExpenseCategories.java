package com.kromer.app.finance;

public final class ExpenseCategories {
    private ExpenseCategories() {}

    public static final String[] ALL = {
        "Supermercado", "Restaurantes y cafeterías", "Vivienda y hogar", "Compras",
        "Entretenimiento y Suscripciones", "Transporte", "Telefonía", "Salud",
        "Educación", "Gastos financieros", "Otros"
    };

    public static String current(String category) {
        if (category == null) return "Otros";
        switch (category.trim()) {
            case "Alimentación": return "Supermercado";
            case "Servicios del hogar": return "Vivienda y hogar";
            case "Comunicaciones": return "Telefonía";
            case "Gasolina": return "Transporte";
            case "Compras y entretenimiento": return "Compras";
            case "Servicios electrónicos": return "Otros";
            default: return category.trim();
        }
    }
}
