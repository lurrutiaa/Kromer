package com.kromer.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;
import org.junit.Test;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class BackupCodecTest {
    @Test public void encryptedBackupRoundTripsAndDoesNotExposePlaintext() throws Exception {
        String content="{\"movimientos\":\"salario $123.45\"}";
        char[] password="private-password".toCharArray();
        byte[] encrypted=BackupCodec.encrypt(content,password);
        assertFalse(new String(encrypted,StandardCharsets.ISO_8859_1).contains("salario"));
        assertEquals(content,BackupCodec.decrypt(encrypted,password));
    }

    @Test public void wrongPasswordAndTamperingAreRejected() throws Exception {
        byte[] encrypted=BackupCodec.encrypt("sensitive", "correct-password".toCharArray());
        try { BackupCodec.decrypt(encrypted,"wrong-password".toCharArray()); fail("Wrong password accepted"); }
        catch(javax.crypto.AEADBadTagException expected) { }
        byte[] changed=Arrays.copyOf(encrypted,encrypted.length);
        changed[changed.length-1]^=1;
        try { BackupCodec.decrypt(changed,"correct-password".toCharArray()); fail("Tampered backup accepted"); }
        catch(javax.crypto.AEADBadTagException expected) { }
    }
}
