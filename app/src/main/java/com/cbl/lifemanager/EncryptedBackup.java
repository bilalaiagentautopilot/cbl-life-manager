package com.cbl.lifemanager;

import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Password-locked backup text.
 *
 * <p>The key comes from the password the user types, not from the Android keystore, so a backup
 * can be opened on a new phone. Format: {@code CBL_ENC_V1:<salt>:<iv>:<ciphertext>}, all base64.
 */
final class EncryptedBackup {
    static final String PREFIX = "CBL_ENC_V1:";

    private static final int ITERATIONS = 120000;
    private static final int KEY_BITS = 256;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private EncryptedBackup() {
    }

    static boolean isEncrypted(String text) {
        return text != null && text.startsWith(PREFIX);
    }

    static String encrypt(String plainText, char[] password) throws Exception {
        if (plainText == null) {
            throw new IllegalArgumentException("Nothing to encrypt");
        }
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);

        SecretKeySpec key = derive(password, salt);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] iv = cipher.getIV();
        byte[] cipherText = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

        return PREFIX
                + Base64.encodeToString(salt, Base64.NO_WRAP) + ":"
                + Base64.encodeToString(iv, Base64.NO_WRAP) + ":"
                + Base64.encodeToString(cipherText, Base64.NO_WRAP);
    }

    static String decrypt(String storedText, char[] password) throws Exception {
        if (!isEncrypted(storedText)) {
            throw new IllegalArgumentException("Not an encrypted backup");
        }
        String payload = storedText.substring(PREFIX.length());
        String[] parts = payload.split(":");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Broken backup header");
        }
        byte[] salt = Base64.decode(parts[0], Base64.NO_WRAP);
        byte[] iv = Base64.decode(parts[1], Base64.NO_WRAP);
        byte[] cipherText = Base64.decode(parts[2], Base64.NO_WRAP);

        SecretKeySpec key = derive(password, salt);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
        byte[] plain = cipher.doFinal(cipherText);
        String text = new String(plain, StandardCharsets.UTF_8);
        Arrays.fill(plain, (byte) 0);
        return text;
    }

    private static SecretKeySpec derive(char[] password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return new SecretKeySpec(factory.generateSecret(spec).getEncoded(), "AES");
        } finally {
            spec.clearPassword();
        }
    }
}
