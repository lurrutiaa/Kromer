package com.kromer.app.finance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class ExpenseCategoriesTest {
    @Test public void oldNamesHaveDeterministicDestinations(){
        assertEquals("Supermercado",ExpenseCategories.current("Alimentación"));
        assertEquals("Vivienda y hogar",ExpenseCategories.current("Servicios del hogar"));
        assertEquals("Telefonía",ExpenseCategories.current("Comunicaciones"));
        assertEquals("Compras",ExpenseCategories.current("Compras y entretenimiento"));
        assertEquals("Otros",ExpenseCategories.current("Servicios electrónicos"));
    }
    @Test public void newCategorySetIncludesRequestedCategories(){
        java.util.List<String> all=java.util.Arrays.asList(ExpenseCategories.ALL);
        for(String value:new String[]{"Gastos financieros","Transporte","Telefonía","Salud","Educación",
            "Entretenimiento y Suscripciones"})assertTrue(all.contains(value));
    }
}
