package com.kromer.app.finance;

import static org.junit.Assert.*;
import org.junit.Test;

public class BankMessageParserTest {
    @Test public void parsesSpanishPurchaseWithUsdAmount() {
        BankMessageParser.Parsed parsed=BankMessageParser.parse("BAC","Compra con tarjeta por USD 1,234.56 en supermercado");
        assertNotNull(parsed);
        assertEquals(123456,parsed.amountCents);
        assertEquals(parsed.sourceKey,BankMessageParser.parse("bac","Compra con tarjeta por USD 1,234.56 en supermercado").sourceKey);
        assertEquals(parsed.sourceKey,BankMessageParser.parse("OTRO-BANCO","Compra con tarjeta por USD 1,234.56 en supermercado").sourceKey);
    }

    @Test public void supportsCommaDecimalsAndRejectsNonPurchases() {
        assertEquals(4950,BankMessageParser.parse("Banco","Consumo por US$49,50 aprobado").amountCents);
        assertNull(BankMessageParser.parse("Banco","Tu saldo disponible es USD 49.50"));
        assertNull(BankMessageParser.parse("Banco","Compra aprobada sin monto"));
    }

    @Test public void extractsMerchantsFromBankExamples() {
        BankMessageParser.Parsed cuscatlan=BankMessageParser.parse("B.CUSCATLAN",
            "Alerta de compra B.CUSCATLAN con su Tarjeta de Credito Titular 0000 por USD11.04 en FARM UNO MACHU PICCHU el 2026-09-20 20:49. Mas inf. 00000000");
        assertEquals(1104,cuscatlan.amountCents);
        assertEquals("FARM UNO MACHU PICCHU",cuscatlan.merchant);
        BankMessageParser.Parsed amex=BankMessageParser.parse("+50370000000",
            "Alertas PRF AMEX 0000: has realizado una compra por USD 6.99 en el comercio: AMAZON DIGITAL DOWNLOA 2026/09/20 02:50:55 Inf. https://example.com/x");
        assertEquals("AMAZON DIGITAL DOWNLOA",amex.merchant);
    }

    @Test public void configurableKeywordsDoNotDependOnSender() {
        assertNotNull(BankMessageParser.parse("BANCO-NUEVO","Cargo por USD 3.25 en CAFÉ el 2026-11-11","cargo"));
        assertNull(BankMessageParser.parse("BANCO-NUEVO","Tu saldo es USD 3.25","cargo"));
        assertFalse(BankMessageParser.matchesKeyword("recompra", "compra"));
    }

    @Test public void distinguishesReceivedAndSentTransfer365Notices() {
        BankMessageParser.Parsed received=BankMessageParser.parse("B.CUSCATLAN",
            "Ha recibido un abono a su CUENTA DE AHORRO por USD 50.00 en 01/12/2026 06:34:10 P.M. de PERSONA EJEMPLO en concepto de Transfer365",
            "compra");
        assertNotNull(received);
        assertEquals("Ingreso",received.type);
        assertEquals(5000,received.amountCents);
        assertEquals("Transferencia recibida",received.merchant);

        BankMessageParser.Parsed sent=BankMessageParser.parse("NUMERO-NUEVO",
            "Su Op. Transfer365 AHORRO XXXXX1234 a PERSONA EJEMPLO por USD 350.00 ha sido aplicada el dia 01/12/2026 10:00:3 A.M.",
            "compra");
        assertNotNull(sent);
        assertEquals("Gasto",sent.type);
        assertEquals(35000,sent.amountCents);
        assertEquals("Transferencia enviada",sent.merchant);
        assertNull(BankMessageParser.parse("B.CUSCATLAN","Saldo de cuenta USD 50.00 en Transfer365","compra"));
    }
}
