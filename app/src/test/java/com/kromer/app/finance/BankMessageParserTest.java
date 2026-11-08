package com.kromer.app.finance;

import static org.junit.Assert.*;
import org.junit.Test;

public class BankMessageParserTest {
    @Test public void parsesSpanishPurchaseWithUsdAmount() {
        BankMessageParser.Parsed parsed=BankMessageParser.parse("BAC","Compra con tarjeta por USD 1,234.56 en supermercado");
        assertNotNull(parsed);
        assertEquals(123456,parsed.amountCents);
        assertEquals(parsed.sourceKey,BankMessageParser.parse("bac","Compra con tarjeta por USD 1,234.56 en supermercado").sourceKey);
    }

    @Test public void supportsCommaDecimalsAndRejectsNonPurchases() {
        assertEquals(4950,BankMessageParser.parse("Banco","Consumo por US$49,50 aprobado").amountCents);
        assertNull(BankMessageParser.parse("Banco","Tu saldo disponible es USD 49.50"));
        assertNull(BankMessageParser.parse("Banco","Compra aprobada sin monto"));
    }
}
