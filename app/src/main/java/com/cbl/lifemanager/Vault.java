package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Whether the app is standing behind the PIN right now. The unlocked flag is memory only,
 * so a killed process always starts locked; going to the background re-arms it after a grace
 * period so that a quick app switch does not ask for the PIN again.
 */
final class Vault {
    static final long LOCK_IMMEDIATELY = 0;
    static final long LOCK_ONE_MINUTE = 60_000L;
    static final long LOCK_FIVE_MINUTES = 300_000L;
    /** Long enough that only a fresh process ever asks again. */
    static final long LOCK_ON_RESTART_ONLY = Long.MAX_VALUE;

    private static final String PREFS = "cbl_store";
    private static final String KEY_TIMEOUT = "vault_timeout_ms";

    private static boolean unlocked;
    private static long backgroundAt;

    private Vault() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean enabled(Context context) {
        return VaultLock.isSet(context);
    }

    static long timeout(Context context) {
        return prefs(context).getLong(KEY_TIMEOUT, LOCK_ONE_MINUTE);
    }

    static void setTimeout(Context context, long millis) {
        prefs(context).edit().putLong(KEY_TIMEOUT, millis).apply();
    }

    static String timeoutLabel(Context context) {
        long millis = timeout(context);
        if (millis == LOCK_IMMEDIATELY) {
            return context.getString(R.string.vault_lock_immediately);
        }
        if (millis == LOCK_FIVE_MINUTES) {
            return context.getString(R.string.vault_lock_after_five);
        }
        if (millis == LOCK_ON_RESTART_ONLY) {
            return context.getString(R.string.vault_lock_on_restart);
        }
        return context.getString(R.string.vault_lock_after_one);
    }

    /**
     * Leaving the screen starts the grace countdown, but only for a session that was actually
     * open. Re-arming an already locked vault would otherwise hand back a grace period to someone
     * who was refused a PIN.
     */
    static void onBackground() {
        if (unlocked) {
            unlocked = false;
            backgroundAt = System.currentTimeMillis();
        }
    }

    static void unlock() {
        unlocked = true;
        backgroundAt = 0;
    }

    /** A deliberate lock: no grace period, unlike the countdown started by onBackground(). */
    static void lock() {
        unlocked = false;
        backgroundAt = 0;
    }

    static boolean isLocked(Context context) {
        if (!enabled(context) || unlocked) {
            return false;
        }
        if (backgroundAt == 0) {
            return true;
        }
        return System.currentTimeMillis() - backgroundAt >= timeout(context);
    }

    /**
     * How long the grace countdown still has, or -1 when nothing is counting down. The home
     * screen widget needs this because it has to blank itself when the countdown runs out,
     * and by then no activity of the app is alive to trigger it.
     */
    static long msUntilArmed(Context context) {
        if (isLocked(context) || !enabled(context) || backgroundAt == 0) {
            return -1;
        }
        long remaining = timeout(context) - (System.currentTimeMillis() - backgroundAt);
        return remaining > 0 ? remaining : -1;
    }
}
