package com.kromer.app.finance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BankMessageParser {
    private static final Pattern AMOUNT=Pattern.compile("(?i)(?:US\\$|USD\\s*|\\$)\\s*([0-9][0-9.,]*)");
    private static final Pattern MERCHANT=Pattern.compile("(?iu)\\ben\\s+(?:el\\s+comercio\\s*:\\s*)?(.+?)(?=\\s+(?:el\\s+)?\\d{4}[-/]\\d{2}[-/]\\d{2}|\\s+(?:m[aá]s\\s+inf|inf\\b|https?://)|$)");
    private static final Pattern RECEIVED=Pattern.compile("(?isu)\\bha\\s+recibido\\s+un\\s+abono\\s+a\\s+su\\s+cuenta\\b.*?\\bpor\\s+(?:USD|US\\$)\\s*[0-9]");
    private static final Pattern SENT=Pattern.compile("(?isu)\\bsu\\s+op\\.?\\s+transfer365\\b.*?\\ba\\s+.+?\\bpor\\s+(?:USD|US\\$)\\s*[0-9].*?\\bha\\s+sido\\s+aplicada\\b");
    private BankMessageParser() {}
    public static final class Parsed {
        public final long amountCents;
        public final String sourceKey;
        public final String merchant;
        public final String type;
        Parsed(long amountCents,String sourceKey,String merchant,String type){this.amountCents=amountCents;this.sourceKey=sourceKey;this.merchant=merchant;this.type=type;}
    }
    public static Parsed parse(String sender,String message){
        return parse(sender,message,"compra, consumo, purchase, compraste, pagaste, pago con tarjeta");
    }
    public static Parsed parse(String sender,String message,String keywords){
        if(sender==null||sender.trim().isEmpty()||message==null)return null;
        boolean received=RECEIVED.matcher(message).find();
        boolean sent=!received&&SENT.matcher(message).find();
        if(!received&&!sent&&!matchesKeyword(message,keywords))return null;
        Matcher match=AMOUNT.matcher(message);if(!match.find())return null;
        String number=match.group(1);int comma=number.lastIndexOf(','),dot=number.lastIndexOf('.');
        if(comma>=0&&dot>=0)number=comma>dot?number.replace(".","").replace(',','.'):number.replace(",","");
        else if(comma>=0)number=number.length()-comma-1==2?number.replace(',','.'):number.replace(",","");
        else if(dot>=0&&number.length()-dot-1!=2)number=number.replace(".","");
        try{
            long cents=new BigDecimal(number).movePointRight(2).setScale(0,RoundingMode.UNNECESSARY).longValueExact();
            if(cents<=0||cents>100_000_000_00L)return null;
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] hash=digest.digest(message.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder key=new StringBuilder("bank:");for(byte b:hash)key.append(String.format(Locale.ROOT,"%02x",b&0xff));
            Matcher merchantMatch=MERCHANT.matcher(message);
            String merchant=received?"Transferencia recibida":sent?"Transferencia enviada":merchantMatch.find()?merchantMatch.group(1).trim():null;
            if(merchant!=null){merchant=merchant.replaceAll("[\\s.,;:-]+$","").trim();
                if(merchant.isEmpty())merchant=null;else if(merchant.length()>60)merchant=merchant.substring(0,60).trim();}
            return new Parsed(cents,key.toString(),merchant,received?"Ingreso":"Gasto");
        }catch(Exception ignored){return null;}
    }
    public static boolean matchesKeyword(String message,String keywords){
        if(message==null||keywords==null)return false;
        String normalized=Normalizer.normalize(message,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
        for(String raw:keywords.split("[,;\\n]")){
            String keyword=Normalizer.normalize(raw.trim(),Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
            if(!keyword.isEmpty()&&Pattern.compile("(?<![\\p{L}\\p{N}])"+Pattern.quote(keyword)+"(?![\\p{L}\\p{N}])").matcher(normalized).find())return true;
        }
        return false;
    }
}
