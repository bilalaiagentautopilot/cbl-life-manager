package com.cbl.lifemanager;

import android.util.Log;

/** Every best-effort read/write that still has to fail quietly reports here instead of swallowing the reason. */
final class Warn {
    private static final String TAG = "CBL";

    static void log(String where, Throwable failure) {
        Log.w(TAG, where + " — " + failure);
    }
}
