package com.example.abonementmanager;

import java.io.*;
import java.security.*;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.*;

public final class CoachFlowBackupCipher {
    public static final int LIMIT = 24 * 1024 * 1024;
    private static final byte[] MAGIC = {'C','F','B','2'};
    private static final int ROUNDS = 600000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static Cipher cipher(int mode, char[] password, byte[] header) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, Arrays.copyOfRange(header,4,20), ROUNDS, 256);
        byte[] key = null;
        try {
            key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(key,"AES"), new GCMParameterSpec(128, Arrays.copyOfRange(header,20,32)));
            cipher.updateAAD(header);
            return cipher;
        } finally {
            spec.clearPassword();
            if(key != null) Arrays.fill(key,(byte)0);
        }
    }
    public static byte[] readLimit(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        int n, total=0;
        while ((n=in.read(buffer)) != -1) {
            if (n > limit-total) throw new IOException("Backup too large");
            out.write(buffer,0,n);
            total+=n;
        }
        return out.toByteArray();
    }
    public static boolean encrypted(byte[] data) {
        return data.length>=4 && Arrays.equals(MAGIC,Arrays.copyOf(data,4));
    }
    public static void encrypt(byte[] data, OutputStream out, char[] password) throws GeneralSecurityException, IOException {
        if(data.length>LIMIT || password.length<10) throw new IOException("Invalid backup size or password");
        byte[] header = new byte[32];
        RANDOM.nextBytes(header);
        System.arraycopy(MAGIC,0,header,0,4);
        Cipher c = cipher(Cipher.ENCRYPT_MODE,password,header);
        out.write(header);
        for(int p=0;p<data.length;p+=16384) {
            byte[] chunk=c.update(data,p,Math.min(16384,data.length-p));
            if(chunk!=null)out.write(chunk);
        }
        out.write(c.doFinal());
    }
    public static byte[] decrypt(byte[] data, char[] password) throws GeneralSecurityException, IOException {
        if(!encrypted(data) || data.length<48 || data.length>LIMIT+48) throw new IOException("Invalid backup");
        Cipher c=cipher(Cipher.DECRYPT_MODE,password,Arrays.copyOf(data,32));
        return c.doFinal(data,32,data.length-32);
    }
    public static void main(String[] args) throws Exception {
        byte[] plain="CoachFlow тест: 123".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        char[] pass="test-password-2026".toCharArray();
        ByteArrayOutputStream a=new ByteArrayOutputStream(), b=new ByteArrayOutputStream();
        encrypt(plain,a,pass); encrypt(plain,b,pass);
        byte[] encoded=a.toByteArray();
        if(Arrays.equals(encoded,b.toByteArray()) || !Arrays.equals(plain,decrypt(encoded,pass))) throw new AssertionError("round trip/randomness");
        try { decrypt(encoded,"wrong-password".toCharArray()); throw new AssertionError("wrong password accepted"); } catch(GeneralSecurityException expected) {}
        byte[] altered=encoded.clone(); altered[altered.length-1]^=1;
        try { decrypt(altered,pass); throw new AssertionError("tampering accepted"); } catch(GeneralSecurityException expected) {}
        try { decrypt(Arrays.copyOf(encoded,encoded.length-1),pass); throw new AssertionError("truncation accepted"); } catch(GeneralSecurityException expected) {}
        try { readLimit(new ByteArrayInputStream(new byte[100]),99); throw new AssertionError("limit accepted"); } catch(IOException expected) {}
        System.out.println("CoachFlow backup encryption tests passed");
    }
}
