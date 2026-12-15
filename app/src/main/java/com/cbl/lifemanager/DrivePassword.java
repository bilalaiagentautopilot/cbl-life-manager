package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Holds the Drive backup password on this phone.
 *
 * <p>The password can open a Drive backup on any phone, because it locks the cloud file
 * itself (see {@link EncryptedBackup}). Here it is kept locked with the device key in
 * {@link VaultCrypto}, so the plain password is not sitting in the settings file. It is
 * only a shortcut: if the phone is lost, the user types the password again on the new phone.
 * An older masked value does not decrypt to text, so it reads as no password.
 */
final class DrivePassword {
    private static final String KEY_LOCKED = "drive_backup_password_locked_v1";

    private DrivePassword() {
    }

    static boolean hasPassword(Context context) {
        return !Store.prefs(context).getString(KEY_LOCKED, "").isEmpty();
    }

    /** Locks and saves the password. Callers keep their copy in memory and wipe it after. */
    static void save(Context context, char[] password) {
        String locked = VaultCrypto.encrypt(context, new String(password));
        if (locked == null || !locked.startsWith("ENC_V1:")) {
            // The lock failed; never write the plain password to the settings file.
            Warn.log("DrivePassword.save", new IllegalStateException("password not locked; not saved"));
            return;
        }
        Store.prefs(context).edit()
                .putString(KEY_LOCKED, locked)
                .remove("drive_backup_password_masked_v1")
                .remove("drive_backup_password_salt_v1")
                .apply();
    }

    /** Returns the saved password, or null if none is saved on this phone. Caller wipes it. */
    static char[] load(Context context) {
        SharedPreferences p = Store.prefs(context);
        String locked = p.getString(KEY_LOCKED, "");
        if (locked.isEmpty() || !locked.startsWith("ENC_V1:")) {
            return null;
        }
        // VaultCrypto.decrypt returns the stored text unchanged when the lock fails,
        // so a value that still starts with ENC_V1: after decrypt means it did not open.
        String plain = VaultCrypto.decrypt(context, locked);
        if (plain == null || plain.startsWith("ENC_V1:")) {
            return null;
        }
        return plain.toCharArray();
    }

    static void clear(Context context) {
        Store.prefs(context).edit().remove(KEY_LOCKED).apply();
    }
}
