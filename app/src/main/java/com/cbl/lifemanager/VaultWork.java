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
    /**
     * A vault check has three endings, and only WRONG is something the user did. Reporting a
     * BROKEN check as a wrong guess would charge them for it in the cooldown.
     */
    static final int OK = 0;
    static final int WRONG = 1;
    static final int BROKEN = 2;

    interface Done {
        void onResult(int outcome);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private VaultWork() {
    }

    static void run(final Callable<Integer> work, final Done done) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                int result;
                try {
                    Integer outcome = work.call();
                    result = outcome == null ? BROKEN : outcome.intValue();
                } catch (Exception e) {
                    Warn.log("VaultWork.run", e);
                    result = BROKEN;
                }
                report(result, done);
            }
        }).start();
    }

    private static void report(final int result, final Done done) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                done.onResult(result);
            }
        });
    }
}
