package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.SecureRandom;
import java.util.Locale;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Salted PBKDF2 hashes for the My Self lock. No password or answer is stored as text. */
final class VaultLock {
    private static final String PREFS = "cbl_store";
    private static final String KEY_SALT = "vault_salt";
    private static final String KEY_HASH = "vault_hash";
    private static final String KEY_QUESTION = "vault_question";
    private static final String KEY_ANSWER_SALT = "vault_answer_salt";
    private static final String KEY_ANSWER_HASH = "vault_answer_hash";
    private static final int ITERATIONS = 120000;
    private static final int BITS = 256;

    private VaultLock() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isSet(Context context) {
        SharedPreferences p = prefs(context);
        return !p.getString(KEY_SALT, "").isEmpty()
                && !p.getString(KEY_HASH, "").isEmpty();
    }

    static boolean hasRecovery(Context context) {
        SharedPreferences p = prefs(context);
        return !p.getString(KEY_QUESTION, "").isEmpty()
                && !p.getString(KEY_ANSWER_SALT, "").isEmpty()
                && !p.getString(KEY_ANSWER_HASH, "").isEmpty();
    }

    static int setup(Context context, String password, String question, String answer) {
        if (password == null || password.length() < 4
                || question == null || question.trim().isEmpty()
                || answer == null || answer.trim().isEmpty()) {
            return VaultWork.WRONG;
        }
        byte[] salt = newSalt();
        byte[] answerSalt = newSalt();
        String hash = derive(password, salt);
        String answerHash = derive(normalizeAnswer(answer), answerSalt);
        if (hash == null || answerHash == null) {
            return VaultWork.BROKEN;
        }
        prefs(context).edit()
                .putString(KEY_SALT, encode(salt))
                .putString(KEY_HASH, hash)
                .putString(KEY_QUESTION, question.trim())
                .putString(KEY_ANSWER_SALT, encode(answerSalt))
                .putString(KEY_ANSWER_HASH, answerHash)
                .apply();
        return VaultWork.OK;
    }

    static int checkPassword(Context context, String password) {
        SharedPreferences p = prefs(context);
        return matches(password, p.getString(KEY_SALT, ""), p.getString(KEY_HASH, ""));
    }

    static String securityQuestion(Context context) {
        return prefs(context).getString(KEY_QUESTION, "");
    }

    static int checkAnswer(Context context, String answer) {
        SharedPreferences p = prefs(context);
        return matches(normalizeAnswer(answer), p.getString(KEY_ANSWER_SALT, ""),
                p.getString(KEY_ANSWER_HASH, ""));
    }

    static int changePassword(Context context, String password) {
        if (password == null || password.length() < 4) {
            return VaultWork.WRONG;
        }
        byte[] salt = newSalt();
        String hash = derive(password, salt);
        if (hash == null) {
            return VaultWork.BROKEN;
        }
        prefs(context).edit()
                .putString(KEY_SALT, encode(salt))
                .putString(KEY_HASH, hash)
                .apply();
        return VaultWork.OK;
    }

    /** Turning the vault off removes every trace of it, recovery question included. */
    static void clear(Context context) {
        prefs(context).edit()
                .remove(KEY_SALT)
                .remove(KEY_HASH)
                .remove(KEY_QUESTION)
                .remove(KEY_ANSWER_SALT)
                .remove(KEY_ANSWER_HASH)
                .apply();
    }

    private static String normalizeAnswer(String answer) {
        return answer == null ? "" : answer.trim().toLowerCase(Locale.ENGLISH);
    }

    private static int matches(String value, String saltText, String expected) {
        if (value == null) {
            return VaultWork.WRONG;
        }
        if (saltText == null || saltText.isEmpty() || expected == null || expected.isEmpty()) {
            // Nothing to compare against: the vault was never written, or its stored halves
            // were lost. That is not a wrong guess, and must not be charged as one.
            Warn.log("VaultLock.matches", new IllegalStateException("vault hash or salt missing"));
            return VaultWork.BROKEN;
        }
        try {
            byte[] salt = Base64.decode(saltText, Base64.NO_WRAP);
            String actual = derive(value, salt);
            if (actual == null) {
                return VaultWork.BROKEN;
            }
            return constantTimeEquals(actual, expected) ? VaultWork.OK : VaultWork.WRONG;
        } catch (RuntimeException e) {
            Warn.log("VaultLock.matches", e);
            return VaultWork.BROKEN;
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < a.length(); i++) {
            result |= a.charAt(i) ^ b.charAt(i);
        }
        return result == 0;
    }

    private static byte[] newSalt() {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return salt;
    }

    private static String encode(byte[] value) {
        return Base64.encodeToString(value, Base64.NO_WRAP);
    }

    private static String derive(String value, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(value.toCharArray(), salt, ITERATIONS, BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return encode(factory.generateSecret(spec).getEncoded());
        } catch (Exception e) {
            Warn.log("VaultLock.derive", e);
            return null;
        } finally {
            spec.clearPassword();
        }
    }
}
