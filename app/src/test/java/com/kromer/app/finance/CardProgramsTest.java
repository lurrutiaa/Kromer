package com.kromer.app.finance;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.Arrays;

public class CardProgramsTest {
    @Test public void filtersByBankNetworkAndTier() {
        String[] bac=CardPrograms.options("BAC Credomatic","Clásica","Mastercard");
        assertTrue(Arrays.asList(bac).contains("Dólares Fáciles Walmart"));
        assertFalse(Arrays.asList(bac).contains("PriceCash PriceSmart"));
        assertFalse(Arrays.asList(bac).contains("LifeMiles"));
        assertEquals(CardPrograms.NONE,CardPrograms.options("Abank","Clásica","Visa")[0]);
    }

    @Test public void selectedProgramUsesMatchingArtworkOnly() {
        assertEquals("cuscatlan_lifemilesoro",
            CardPrograms.suggestedArtwork("Banco Cuscatlán","Oro","Visa","LifeMiles"));
        assertNull(CardPrograms.suggestedArtwork("Banco Cuscatlán","Platinum","Visa","LifeMiles"));
        assertEquals("agricola_black_mc",
            CardPrograms.suggestedArtwork("Banco Agrícola","Black","Mastercard","Puntos Bancoagrícola"));
        assertNull(CardPrograms.suggestedArtwork("BAC","Clásica","Mastercard","PriceCash PriceSmart"));
    }

    @Test public void artworkFollowsProductAndFallsBackWhenNoImageMatches() {
        assertEquals("bac_economia_oro",CardPrograms.artworkFor(
            "BAC","EconoMía","Oro","Visa",CardPrograms.NONE,null));
        assertEquals("bac_amex_blue",CardPrograms.artworkFor(
            "BAC","Tarjeta diaria","Clásica","American Express",null,"bac_amex_blue"));
        assertNull(CardPrograms.artworkFor(
            "BAC","Tarjeta diaria","Black","Visa","ConnectMiles",null));
        assertNull(CardPrograms.artworkFor(
            "Abank","Tarjeta diaria","Clásica","Visa",CardPrograms.NONE,null));
    }

    @Test public void amexBlueIsAvailableForGoldAndUsesItsArtwork() {
        assertTrue(Arrays.asList(CardPrograms.options("BAC","Oro","American Express"))
            .contains("Cashback Amex Blue"));
        assertEquals("bac_amex_blue",CardPrograms.artworkFor(
            "BAC","Amex","Oro","American Express","Cashback Amex Blue","generic"));
        assertEquals("bac_amex_blue",CardPrograms.suggestedArtwork(
            "BAC","Oro","American Express","CashBack Blue"));
        assertFalse(Arrays.asList(CardPrograms.options("BAC","Oro","Visa"))
            .contains("Cashback Amex Blue"));
    }
}
