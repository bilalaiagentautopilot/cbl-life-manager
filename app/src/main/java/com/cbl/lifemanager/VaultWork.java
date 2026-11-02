package com.cbl.lifemanager;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Callable;

/**
 * One PBKDF2 round takes seconds on a phone, so no vault check may run on the UI thread — the
 * screen freezes and the user assumes the app crashed. The work happens on a worker thread and
 * the answer is posted back where the screen is allowed to react to it.
 */
final class VaultWork {
    interface Done {
        void onResult(boolean ok);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private VaultWork() {
    }

    static void run(final Callable<Boolean> work, final Done done) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean result;
                try {
                    result = work.call().booleanValue();
                } catch (Exception e) {
                    Warn.log("VaultWork.run", e);
                    result = false;
                }
                report(result, done);
            }
        }).start();
    }

    private static void report(final boolean result, final Done done) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                done.onResult(result);
            }
        });
    }
}
