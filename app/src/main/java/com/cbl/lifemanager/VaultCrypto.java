package com.cbl.lifemanager;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Hardware-backed AES-256 GCM encryption via AndroidKeyStore.
 * Transparently encrypts sensitive user datasets (Khata, Profile, Letters, Rescue, Notes)
 * at rest so root inspection or storage dumping sees only authenticated cipher blobs.
 */
final class VaultCrypto {
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "cbl_vault_aes_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String PREFIX = "ENC_V1:";
    private static final int GCM_TAG_LENGTH = 128;
    private static volatile SecretKey cachedKey;

    private VaultCrypto() {
    }

    private static synchronized SecretKey getOrCreateKey() throws Exception {
        if (cachedKey != null) {
            return cachedKey;
        }
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            cachedKey = (SecretKey) keyStore.getKey(KEY_ALIAS, null);
            return cachedKey;
        }

        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        keyGenerator.init(spec);
        cachedKey = keyGenerator.generateKey();
        return cachedKey;
    }

    /**
     * Encrypts plaintext string using AES-GCM.
     * Returns "ENC_V1:<base64-iv>:<base64-ciphertext>" or original text on failure/empty.
     */
    static String encrypt(Context context, String plainText) {
        if (plainText == null || plainText.isEmpty()) {
            return plainText;
        }
        try {
            SecretKey secretKey = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);
            byte[] iv = cipher.getIV();
            byte[] cipherText = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return PREFIX + Base64.encodeToString(iv, Base64.NO_WRAP) + ":"
                    + Base64.encodeToString(cipherText, Base64.NO_WRAP);
        } catch (Exception e) {
            Warn.log("VaultCrypto.encrypt", e);
            return plainText;
        }
    }

    /**
     * Decrypts ciphertext string. If text does not start with "ENC_V1:",
     * it is unencrypted legacy data and returned as-is for backward compatibility.
     */
    static String decrypt(Context context, String storedText) {
        if (storedText == null || !storedText.startsWith(PREFIX)) {
            return storedText;
        }
        try {
            String payload = storedText.substring(PREFIX.length());
            int colon = payload.indexOf(':');
            if (colon <= 0) {
                return storedText;
            }
            byte[] iv = Base64.decode(payload.substring(0, colon), Base64.NO_WRAP);
            byte[] cipherText = Base64.decode(payload.substring(colon + 1), Base64.NO_WRAP);

            SecretKey secretKey = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec);
            byte[] plainBytes = cipher.doFinal(cipherText);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            Warn.log("VaultCrypto.decrypt", e);
            return storedText;
        }
    }
}
