package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

/**
 * Fingerprint / face unlock for the My Self gate. Everything is the platform API, so the app
 * needs no extra library. Android 9 and older have no BiometricManager, so the feature simply
 * stays hidden there and the PIN keeps working.
 */
final class Biometrics {

    private Biometrics() {
    }

    static boolean available(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false;
        }
        try {
            return Api29.canAuthenticate(context);
        } catch (RuntimeException failure) {
            Warn.log("Biometrics.available", failure);
            return false;
        }
    }

    static void prompt(Activity activity, String title, String cancel, Runnable onSuccess) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return;
        }
        try {
            Api29.show(activity, title, cancel, onSuccess);
        } catch (RuntimeException failure) {
            Warn.log("Biometrics.prompt", failure);
        }
    }

    /** Kept apart so an Android 9 phone never loads a class that mentions the API 29 types. */
    private static final class Api29 {
        static boolean canAuthenticate(Context context) {
            BiometricManager manager = context.getSystemService(BiometricManager.class);
            if (manager == null) {
                return false;
            }
            int result;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                result = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK);
            } else {
                result = manager.canAuthenticate();
            }
            return result == BiometricManager.BIOMETRIC_SUCCESS;
        }

        static void show(final Activity activity, String title, String cancel,
                         final Runnable onSuccess) {
            BiometricPrompt prompt = new BiometricPrompt.Builder(activity)
                    .setTitle(title)
                    .setNegativeButton(cancel, activity.getMainExecutor(),
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                }
                            })
                    .build();
            BiometricPrompt.AuthenticationCallback callback =
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(
                                BiometricPrompt.AuthenticationResult result) {
                            onSuccess.run();
                        }
                    };
            prompt.authenticate((CancellationSignal) null, activity.getMainExecutor(), callback);
        }
    }
}
