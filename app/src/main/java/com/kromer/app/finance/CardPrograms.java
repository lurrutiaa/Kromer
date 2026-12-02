package com.kromer.app.finance;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.Locale;

/** Card programs published by the Salvadoran issuers. No reward rates are calculated here. */
public final class CardPrograms {
    public static final String NONE = "Sin programa / Otro";

    private static final class Entry {
        final String bank, network, tiers, name, artwork;
        Entry(String bank, String network, String tiers, String name, String artwork) {
            this.bank=bank;this.network=network;this.tiers=tiers;this.name=name;this.artwork=artwork;
        }
        boolean matches(String selectedBank,String selectedTier,String selectedNetwork) {
            return bank.equals(bankKey(selectedBank))
                && (network.equals("*") || network.equals(selectedNetwork))
                && (tiers.equals("*") || (selectedTier!=null && ("|"+tiers+"|").contains("|"+selectedTier+"|")));
        }
    }

    private static Entry entry(String bank,String network,String tiers,String name,String artwork) {
        return new Entry(bank,network,tiers,name,artwork);
    }

    private static final Entry[] ENTRIES = {
        // BAC El Salvador: tarjetas y beneficios adicionales.
        entry("BAC","Visa","Clásica|Oro|Platinum|Black","Puntos BAC","bac_clasica"),
        entry("BAC","Mastercard","Clásica|Oro|Platinum|Black","Puntos BAC",null),
        entry("BAC","American Express","Clásica|Oro|Platinum|Black","Puntos BAC",null),
        entry("BAC","Visa","Clásica","CashBAC EconoMía","bac_economia_clasica"),
        entry("BAC","Visa","Oro","CashBAC EconoMía","bac_economia_oro"),
        entry("BAC","American Express","*","Cashback Amex Blue","bac_amex_blue"),
        entry("BAC","Visa","Clásica|Oro|Platinum|Black","PriceCash PriceSmart","bac_pricesmart"),
        entry("BAC","Mastercard","Clásica|Oro|Platinum","Dólares Selectos","bac_selectos"),
        entry("BAC","Mastercard","Clásica|Oro|Platinum","Dólares Fáciles Walmart","bac_walmart_clasica"),
        entry("BAC","Visa","Oro|Platinum|Black","LifeMiles",null),
        entry("BAC","American Express","Oro|Platinum|Black","LifeMiles",null),
        entry("BAC","Visa","Oro|Platinum|Black","Millas Plus",null),
        entry("BAC","American Express","Oro|Platinum","AAdvantage",null),
        entry("BAC","Visa","Oro|Platinum|Black","ConnectMiles",null),
        entry("BAC","American Express","Platinum|Black","Membership Rewards",null),
        entry("BAC","Visa","Clásica|Oro|Platinum","CashBack Gasolineras",null),
        entry("BAC","Mastercard","Clásica|Oro|Platinum","CashBack Gasolineras",null),
        entry("BAC","Visa","Clásica|Oro|Platinum","CashBack Restaurantes",null),
        entry("BAC","Mastercard","Clásica|Oro|Platinum","CashBack Restaurantes",null),
        entry("BAC","Visa","Clásica|Oro|Platinum","CashBack Tiendas",null),
        entry("BAC","Mastercard","Clásica|Oro|Platinum","CashBack Tiendas",null),
        entry("BAC","Visa","Clásica|Oro|Platinum","CashBack Telefonía",null),
        entry("BAC","Mastercard","Clásica|Oro|Platinum","CashBack Telefonía",null),
        // Bancoagrícola: Puntos, LifeMiles y tarjetas de comercios aliados.
        entry("Agrícola","Visa","Clásica|Oro|Platinum|Black","Puntos Bancoagrícola",null),
        entry("Agrícola","Mastercard","Clásica|Oro|Platinum|Black","Puntos Bancoagrícola",null),
        entry("Agrícola","Visa","Platinum","LifeMiles","agricola_lifemiles_platinum"),
        entry("Agrícola","Visa","Clásica","Súper Selectos · Puntos Bancoagrícola","agricola_selectos"),
        entry("Agrícola","Mastercard","Clásica|Platinum","San Nicolás · Puntos Bancoagrícola","agricola_sannicolas_clasica"),
        entry("Agrícola","Visa","Clásica","Joven · Puntos Bancoagrícola","agricola_joven"),
        // Banco CUSCATLAN: programas y tarjetas de marca compartida.
        entry("Cuscatlán","Visa","Clásica|Oro|Platinum|Black","MultiPuntos",null),
        entry("Cuscatlán","Mastercard","Oro|Platinum|Black","MultiPuntos","cuscatlan_multipuntos_mcblack"),
        entry("Cuscatlán","Visa","Oro|Platinum|Black","LifeMiles","cuscatlan_lifemilesoro"),
        entry("Cuscatlán","Visa","Clásica|Oro","Selectos CUSCATLAN","cuscatlan_selectosclasica"),
        entry("Cuscatlán","Visa","Clásica","UNO CUSCATLAN","cuscatlan_unoclasica"),
        entry("Cuscatlán","Visa","Clásica|Oro|Platinum","PedidosYa CUSCATLAN","cuscatlan_pedidosya"),
        entry("Cuscatlán","Visa","Clásica|Oro|Platinum","Cash Back CUSCATLAN","cuscatlan_cashback"),
        entry("Cuscatlán","Visa","Platinum","United MileagePlus",null),
        entry("Cuscatlán","Visa","Clásica|Oro|Platinum","Cash Back Tigo",null),
        entry("Cuscatlán","Mastercard","Platinum","Cash Back e-p@y",null),
        // Banco Promerica: puntos, viajes y ahorro.
        entry("Promerica","Visa","Clásica|Oro|Platinum|Black","Puntos Promerica",null),
        entry("Promerica","Mastercard","Black","Puntos Promerica",null),
        entry("Promerica","Visa","Clásica|Oro|Platinum","Mi Tarjeta · descuentos","promerica_mitarjeta"),
        entry("Promerica","Mastercard","Clásica|Oro|Platinum","Mi Súper · Cashback","promerica_misuper_clasica"),
        entry("Promerica","Visa","Platinum|Black","Iberia Plus",null),
        entry("Promerica","Visa","Platinum","Mi Tarjeta Estudio",null),
        entry("Promerica","Visa","Oro|Platinum","Libre Retorno · Cashback",null),
        entry("Promerica","Mastercard","Oro","Free Spirit",null),
        // Otros emisores con programas publicados.
        entry("Credisiman","Visa","*","Rombos de Oro", "credisiman_clasica"),
        entry("Davivienda","Visa","*","DaviPuntos",null),
        entry("Davivienda","Mastercard","*","DaviPuntos",null),
        entry("Atlántida","Visa","*","One · MegaPuntos Compras",null),
        entry("Atlántida","Visa","*","One · Cashback",null),
        entry("Atlántida","Visa","*","One · MegaPuntos Viajes",null),
        entry("Banco Azul","Visa","Clásica|Oro|Platinum","Puntos Azul",null),
        entry("Hipotecario","Visa","Clásica|Oro|Platinum","Puntos BH",null)
    };

    private CardPrograms() {}

    public static String[] options(String bank,String tier,String network) {
        LinkedHashSet<String> names=new LinkedHashSet<>();names.add(NONE);
        for(Entry entry:ENTRIES)if(entry.matches(bank,tier,network))names.add(entry.name);
        return names.toArray(new String[0]);
    }

    public static String suggestedArtwork(String bank,String tier,String network,String program) {
        program=canonicalProgram(program);
        if(program==null||NONE.equals(program))return null;
        for(Entry entry:ENTRIES)if(entry.matches(bank,tier,network)&&entry.name.equals(program)){
            if("Puntos Bancoagrícola".equals(program)) {
                if("Mastercard".equals(network)&&"Black".equals(tier))return "agricola_black_mc";
                if("Visa".equals(network)) {
                    if("Clásica".equals(tier))return "agricola_clasica";
                    if("Oro".equals(tier))return "agricola_oro";
                    if("Platinum".equals(tier))return "agricola_platinum";
                }
            }
            if("MultiPuntos".equals(program)&&"Mastercard".equals(network)&&!"Black".equals(tier))return null;
            if("LifeMiles".equals(program)&&"Cuscatlán".equals(bankKey(bank))&&!"Oro".equals(tier))return null;
            if("Selectos CUSCATLAN".equals(program)&&!"Clásica".equals(tier))return null;
            if("Dólares Fáciles Walmart".equals(program)&&!"Clásica".equals(tier))return null;
            if("Mi Súper · Cashback".equals(program)&&!"Clásica".equals(tier))return null;
            if("Rombos de Oro".equals(program)&&!"Clásica".equals(tier))return null;
            return entry.artwork;
        }
        return null;
    }

    /** Resolves card art from the registered product, then the card name and compatible legacy art. */
    public static String artworkFor(String bank,String name,String tier,String network,String program,String previousArtwork) {
        program=canonicalProgram(program);
        if(program!=null&&!NONE.equals(program))
            return suggestedArtwork(bank,tier,network,program);

        String issuer=bankKey(bank), product=normalized(name);
        if("BAC".equals(issuer)) {
            if("Visa".equals(network)) {
                if(product.contains("pricesmart"))return "bac_pricesmart";
                if(product.contains("economia")) {
                    if("Clásica".equals(tier))return "bac_economia_clasica";
                    if("Oro".equals(tier))return "bac_economia_oro";
                }
            }
            if("Mastercard".equals(network)) {
                if(product.contains("selectos"))return "bac_selectos";
                if(product.contains("walmart")&&"Clásica".equals(tier))return "bac_walmart_clasica";
            }
            if("American Express".equals(network)&&product.contains("blue"))
                return "bac_amex_blue";
        }
        if("Agrícola".equals(issuer)) {
            if("Visa".equals(network)) {
                if(product.contains("lifemiles")&&"Platinum".equals(tier))return "agricola_lifemiles_platinum";
                if(product.contains("selectos")&&"Clásica".equals(tier))return "agricola_selectos";
                if(product.contains("joven")&&"Clásica".equals(tier))return "agricola_joven";
                if(product.contains("infinite")&&"Black".equals(tier))return "agricola_infinite";
            }
            if("Mastercard".equals(network)) {
                if(product.contains("nicolas")&&("Clásica".equals(tier)||"Platinum".equals(tier)))
                    return "agricola_sannicolas_clasica";
            }
        }
        if("Cuscatlán".equals(issuer)) {
            if("Visa".equals(network)) {
                if(product.contains("lifemiles")&&"Oro".equals(tier))return "cuscatlan_lifemilesoro";
                if(product.contains("pedidosya"))return "cuscatlan_pedidosya";
                if(product.contains("selectos")&&"Clásica".equals(tier))return "cuscatlan_selectosclasica";
                if(product.contains("uno")&&"Clásica".equals(tier))return "cuscatlan_unoclasica";
                if(product.contains("cashback")&&!product.contains("tigo"))return "cuscatlan_cashback";
            }
            if("Mastercard".equals(network)&&"Black".equals(tier)&&product.contains("multipuntos"))
                return "cuscatlan_multipuntos_mcblack";
        }
        if("Promerica".equals(issuer)) {
            if("Visa".equals(network)&&product.contains("mitarjeta"))return "promerica_mitarjeta";
            if("Mastercard".equals(network)&&"Clásica".equals(tier)&&product.contains("misuper"))
                return "promerica_misuper_clasica";
        }
        if(program==null&&previousArtwork!=null) {
            String previousProgram=programForArtwork(previousArtwork);
            if(previousProgram!=null&&previousArtwork.equals(suggestedArtwork(bank,tier,network,previousProgram)))
                return previousArtwork;
        }
        if("BAC".equals(issuer)&&"Visa".equals(network)&&"Clásica".equals(tier))return "bac_clasica";
        if("Agrícola".equals(issuer)) {
            if("Visa".equals(network)) {
                if("Clásica".equals(tier))return "agricola_clasica";
                if("Oro".equals(tier))return "agricola_oro";
                if("Platinum".equals(tier))return "agricola_platinum";
            }
            if("Mastercard".equals(network)&&"Black".equals(tier))return "agricola_black_mc";
        }
        if("Credisiman".equals(issuer)&&"Visa".equals(network)&&"Clásica".equals(tier))
            return "credisiman_clasica";
        return null;
    }

    public static String programForArtwork(String artwork) {
        if(artwork==null)return null;
        for(Entry entry:ENTRIES)if(artwork.equals(entry.artwork))return entry.name;
        if(artwork.startsWith("agricola_"))return "Puntos Bancoagrícola";
        return null;
    }

    public static String canonicalProgram(String program) {
        return "CashBack Blue".equals(program)?"Cashback Amex Blue":program;
    }

    private static String bankKey(String bank) {
        if(bank==null)return "";
        String normalized=normalized(bank);
        if(normalized.contains("cuscat"))return "Cuscatlán";
        if(normalized.contains("bac"))return "BAC";
        if(normalized.contains("agricola"))return "Agrícola";
        if(normalized.contains("promerica"))return "Promerica";
        if(normalized.contains("davivienda"))return "Davivienda";
        if(normalized.contains("credisiman")||normalized.contains("siman"))return "Credisiman";
        if(normalized.contains("atlantida"))return "Atlántida";
        if(normalized.contains("bancoazul"))return "Banco Azul";
        if(normalized.contains("hipotecario"))return "Hipotecario";
        return bank;
    }

    private static String normalized(String value) {
        if(value==null)return "";
        return Normalizer.normalize(value,Normalizer.Form.NFD)
            .replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
    }
}
