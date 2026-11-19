package com.kromer.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONArray;
import org.json.JSONObject;

/** HTTPS client for ciphertext backups; session and backup secret are protected by Android Keystore. */
public final class CloudBackupClient {
    private static final String KEY_ALIAS="kromer_cloud_session";
    private static final String DEFAULT_URL="https://159.54.144.45";
    private final SharedPreferences prefs;
    public CloudBackupClient(Context context){
        prefs=context.getApplicationContext().getSharedPreferences("kromer_cloud",Context.MODE_PRIVATE);
        if(!DEFAULT_URL.equals(prefs.getString("url",DEFAULT_URL)))
            prefs.edit().remove("url").remove("session").remove("backup_secret")
                .remove("first").remove("last").remove("email").apply();
    }
    public String url(){return DEFAULT_URL;}
    public boolean signedIn(){return !prefs.getString("session","").isEmpty();}
    public boolean hasBackupSecret(){return !prefs.getString("backup_secret","").isEmpty();}
    public String name(){return prefs.getString("first","")+" "+prefs.getString("last","");}
    public String email(){return prefs.getString("email","");}
    private SecretKey key() throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(!store.containsAlias(KEY_ALIAS)){
            KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            generator.generateKey();
        }
        return ((KeyStore.SecretKeyEntry)store.getEntry(KEY_ALIAS,null)).getSecretKey();
    }
    private String readProtected(String name) throws Exception {
        String value=prefs.getString(name,"");if(value.isEmpty())throw new IllegalStateException("Inicia sesión de nuevo");
        byte[] payload=Base64.decode(value,Base64.NO_WRAP);
        if(payload.length<28)throw new IllegalStateException("Sesión inválida");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOfRange(payload,0,12)));
        return new String(cipher.doFinal(payload,12,payload.length-12),java.nio.charset.StandardCharsets.UTF_8);
    }
    private String protect(String value) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());
        byte[] iv=cipher.getIV(),encrypted=cipher.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        byte[] payload=new byte[iv.length+encrypted.length];System.arraycopy(iv,0,payload,0,iv.length);
        System.arraycopy(encrypted,0,payload,iv.length,encrypted.length);
        return Base64.encodeToString(payload,Base64.NO_WRAP);
    }
    private String token() throws Exception {return readProtected("session");}
    public char[] backupPassword() throws Exception {return readProtected("backup_secret").toCharArray();}
    private byte[] request(String method,String path,byte[] body,String contentType,boolean auth) throws Exception {
        if(url().isEmpty())throw new IllegalStateException("Configura la dirección HTTPS del servidor");
        HttpURLConnection connection=(HttpURLConnection)new URL(url()+path).openConnection();
        connection.setConnectTimeout(12000);connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(false);connection.setRequestMethod(method);
        if(auth)connection.setRequestProperty("Authorization","Bearer "+token());
        if(body!=null){connection.setDoOutput(true);connection.setRequestProperty("Content-Type",contentType);
            connection.setFixedLengthStreamingMode(body.length);try(OutputStream out=connection.getOutputStream()){out.write(body);}}
        int status=connection.getResponseCode();
        try(InputStream stream=status>=400?connection.getErrorStream():connection.getInputStream()){
            byte[] data=readLimited(stream,25_000_000);
            if(status>=400){String message="Error del servidor ("+status+")";
                try{message=new JSONObject(new String(data,java.nio.charset.StandardCharsets.UTF_8)).optString("detail",message);}catch(Exception ignored){}
                throw new IllegalStateException(message);}
            return data;
        }finally{connection.disconnect();}
    }
    private static byte[] readLimited(InputStream stream,int max) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();if(stream==null)return out.toByteArray();
        byte[] chunk=new byte[8192];int n;
        while((n=stream.read(chunk))!=-1){if(out.size()+n>max)throw new IllegalArgumentException("Respuesta demasiado grande");out.write(chunk,0,n);}
        return out.toByteArray();
    }
    public void authenticate(boolean create,String first,String last,String email,String password) throws Exception {
        JSONObject payload=new JSONObject();payload.put("email",email.trim());payload.put("password",password);
        if(create){payload.put("first_name",first.trim());payload.put("last_name",last.trim());}
        JSONObject result=new JSONObject(new String(request("POST",create?"/v1/register":"/v1/login",
            payload.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8),"application/json",false),java.nio.charset.StandardCharsets.UTF_8));
        String session=protect(result.getString("token"));
        String backupSecret=protect(password);
        prefs.edit().putString("session",session).putString("backup_secret",backupSecret)
            .putString("first",result.getString("firstName")).putString("last",result.getString("lastName"))
            .putString("email",result.getString("email")).apply();
    }
    public void logout(){prefs.edit().remove("session").remove("backup_secret")
        .remove("first").remove("last").remove("email").apply();}
    public void upload(byte[] encrypted) throws Exception {request("POST","/v1/backups",encrypted,"application/octet-stream",true);}
    public JSONArray backups() throws Exception {
        return new JSONArray(new String(request("GET","/v1/backups",null,null,true),java.nio.charset.StandardCharsets.UTF_8));
    }
    public byte[] download(String id) throws Exception {
        if(!id.matches("[0-9a-fA-F-]{36}"))throw new IllegalArgumentException("Identificador inválido");
        return request("GET","/v1/backups/"+id,null,null,true);
    }
}
