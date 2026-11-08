package com.kromer.app.data;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public final class BackupCodec {
    private static final byte[] MAGIC="KROMER01".getBytes(StandardCharsets.US_ASCII);
    private static final int SALT_BYTES=16,IV_BYTES=12,ITERATIONS=150_000;
    private BackupCodec() {}
    private static SecretKeySpec key(char[] password,byte[] salt) throws Exception {
        PBEKeySpec spec=new PBEKeySpec(password,salt,ITERATIONS,256);
        try{return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES");}
        finally{spec.clearPassword();}
    }
    public static byte[] encrypt(String json,char[] password) throws Exception {
        if(password.length<8)throw new IllegalArgumentException("La clave debe tener al menos 8 caracteres");
        SecureRandom random=new SecureRandom();byte[] salt=new byte[SALT_BYTES],iv=new byte[IV_BYTES];
        random.nextBytes(salt);random.nextBytes(iv);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(password,salt),new GCMParameterSpec(128,iv));
        byte[] encrypted=cipher.doFinal(json.getBytes(StandardCharsets.UTF_8));
        return ByteBuffer.allocate(MAGIC.length+salt.length+iv.length+encrypted.length)
            .put(MAGIC).put(salt).put(iv).put(encrypted).array();
    }
    public static String decrypt(byte[] backup,char[] password) throws Exception {
        if(backup.length<MAGIC.length+SALT_BYTES+IV_BYTES+16||backup.length>25_000_000)
            throw new IllegalArgumentException("Archivo de respaldo inválido o demasiado grande");
        ByteBuffer data=ByteBuffer.wrap(backup);byte[] magic=new byte[MAGIC.length];data.get(magic);
        if(!Arrays.equals(MAGIC,magic))throw new IllegalArgumentException("No es un respaldo de Kromer");
        byte[] salt=new byte[SALT_BYTES],iv=new byte[IV_BYTES],encrypted=new byte[data.remaining()-SALT_BYTES-IV_BYTES];
        data.get(salt);data.get(iv);data.get(encrypted);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(password,salt),new GCMParameterSpec(128,iv));
        return new String(cipher.doFinal(encrypted),StandardCharsets.UTF_8);
    }
}
