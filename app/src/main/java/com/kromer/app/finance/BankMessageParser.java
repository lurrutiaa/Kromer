package com.kromer.app.finance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BankMessageParser {
    private static final Pattern PURCHASE=Pattern.compile("(?iu)\\b(compra|consumo|purchase|compraste|pagaste|pago con tarjeta)\\b");
    private static final Pattern AMOUNT=Pattern.compile("(?i)(?:US\\$|USD\\s*|\\$)\\s*([0-9][0-9.,]*)");
    private BankMessageParser() {}
    public static final class Parsed {
        public final long amountCents;
        public final String sourceKey;
        Parsed(long amountCents,String sourceKey){this.amountCents=amountCents;this.sourceKey=sourceKey;}
    }
    public static Parsed parse(String sender,String message){
        if(sender==null||sender.trim().isEmpty()||message==null||!PURCHASE.matcher(message).find())return null;
        Matcher match=AMOUNT.matcher(message);if(!match.find())return null;
        String number=match.group(1);int comma=number.lastIndexOf(','),dot=number.lastIndexOf('.');
        if(comma>=0&&dot>=0)number=comma>dot?number.replace(".","").replace(',','.'):number.replace(",","");
        else if(comma>=0)number=number.length()-comma-1==2?number.replace(',','.'):number.replace(",","");
        else if(dot>=0&&number.length()-dot-1!=2)number=number.replace(".","");
        try{
            long cents=new BigDecimal(number).movePointRight(2).setScale(0,RoundingMode.UNNECESSARY).longValueExact();
            if(cents<=0||cents>100_000_000_00L)return null;
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] hash=digest.digest((sender.trim().toLowerCase(Locale.ROOT)+"\n"+message.trim()).getBytes(StandardCharsets.UTF_8));
            StringBuilder key=new StringBuilder("bank:");for(byte b:hash)key.append(String.format(Locale.ROOT,"%02x",b&0xff));
            return new Parsed(cents,key.toString());
        }catch(Exception ignored){return null;}
    }
}
