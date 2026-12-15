package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * One onboarding screen: Google sign-in (optional) or start offline.
 *
 * <p>The old screen had an email and password form that checked nothing — any name opened the
 * app. It also filled in "Guest User", "Karachi" and "Product Designer". Both are gone.
 */
public class SignInActivity extends Activity {

    private static final String PREFS = "cbl_signin";
    private static final String KEY_VERIFIER = "verifier";
    private static final String KEY_STATE = "state";
    private static final String KEY_NONCE = "nonce";

    private View authFormContainer;
    private View authProgressContainer;
    private TextView message;
    private TextView action;
    private View googleButton;
    private ProgressBar progress;

    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_signin);

        authFormContainer = findViewById(R.id.authFormContainer);
        authProgressContainer = findViewById(R.id.authProgressContainer);
        message = findViewById(R.id.signinMessage);
        action = findViewById(R.id.signinDoneButton);
        progress = findViewById(R.id.signinProgress);
        googleButton = findViewById(R.id.btnGoogleSocial);

        // With no client id the OAuth flow cannot finish, so the button never shows.
        googleButton.setVisibility(Google.isConfigured() ? View.VISIBLE : View.GONE);
        googleButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startGoogleOAuth();
            }
        });

        findViewById(R.id.btnContinueGuest).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Store.setGuestMode(SignInActivity.this, true);
                goToMain();
            }
        });

        action.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                authProgressContainer.setVisibility(View.GONE);
                authFormContainer.setVisibility(View.VISIBLE);
            }
        });

        Uri data = getIntent() == null ? null : getIntent().getData();
        if (isRedirect(data)) {
            authFormContainer.setVisibility(View.GONE);
            authProgressContainer.setVisibility(View.VISIBLE);
            handleRedirect(data);
        }
    }

    private void goToMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (isRedirect(intent.getData())) {
            authFormContainer.setVisibility(View.GONE);
            authProgressContainer.setVisibility(View.VISIBLE);
            handleRedirect(intent.getData());
        }
    }

    private void startGoogleOAuth() {
        if (!Google.isConfigured()) {
            show(getString(R.string.signin_unconfigured));
            return;
        }
        if (!Google.isOnline(this)) {
            show(getString(R.string.signin_offline));
            return;
        }
        authFormContainer.setVisibility(View.GONE);
        authProgressContainer.setVisibility(View.VISIBLE);

        SharedPreferences state = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String verifier = Google.newVerifier();
        String nonce = Google.newNonce();
        String requestState = Google.newNonce();
        state.edit()
                .putString(KEY_VERIFIER, verifier)
                .putString(KEY_NONCE, nonce)
                .putString(KEY_STATE, requestState)
                .apply();

        Intent browser = new Intent(Intent.ACTION_VIEW,
                Uri.parse(Google.signInUrl(verifier, requestState, nonce)));
        browser.addCategory(Intent.CATEGORY_BROWSABLE);
        browser.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        browser.setPackage("com.android.chrome");
        try {
            startActivity(browser);
        } catch (Exception e) {
            browser.setPackage(null);
            try {
                startActivity(browser);
            } catch (Exception e2) {
                show(getString(R.string.signin_no_browser));
                return;
            }
        }
        show(getString(R.string.signin_in_progress));
    }

    private void handleRedirect(Uri data) {
        String denied = data.getQueryParameter("error");
        if (!TextUtils.isEmpty(denied)) {
            clearState();
            show(getString(R.string.signin_cancelled));
            return;
        }
        String code = data.getQueryParameter("code");
        if (TextUtils.isEmpty(code)) {
            show(getString(R.string.signin_failed));
            return;
        }
        SharedPreferences state = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String verifier = state.getString(KEY_VERIFIER, "");
        String nonce = state.getString(KEY_NONCE, "");
        String expected = state.getString(KEY_STATE, "");
        if (TextUtils.isEmpty(verifier) || !expected.equals(data.getQueryParameter("state"))) {
            clearState();
            show(getString(R.string.signin_failed));
            return;
        }
        clearState();
        show(getString(R.string.signin_finishing));
        finishWith(code, verifier, nonce);
    }

    private void finishWith(final String code, final String verifier, final String nonce) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Account account = attempt(code, verifier, nonce);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (account == null) {
                            show(getString(R.string.signin_failed));
                            return;
                        }
                        Store.saveAccount(SignInActivity.this, account);
                        Store.setAuthCompleted(SignInActivity.this, true);
                        Store.setGuestMode(SignInActivity.this, false);

                        String fallback = getString(R.string.settings_default_name);
                        if (!TextUtils.isEmpty(account.name)
                                && Store.getProfileName(SignInActivity.this).equals(fallback)) {
                            Store.setProfileName(SignInActivity.this, account.name);
                        }
                        show(getString(R.string.signin_restoring));
                        DriveSync.syncOnLogin(SignInActivity.this, new DriveSync.SyncCallback() {
                            @Override
                            public void onComplete(boolean success, String msg) {
                                goToMain();
                            }
                        });
                    }
                });
            }
        }).start();
    }

    private Account attempt(String code, String verifier, String nonce) {
        try {
            return Google.exchange(this, code, verifier, nonce);
        } catch (Exception e) {
            return null;
        }
    }

    private void clearState() {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private void show(String text) {
        authFormContainer.setVisibility(View.GONE);
        authProgressContainer.setVisibility(View.VISIBLE);
        message.setText(text);
        if (progress != null) {
            boolean inProgress = getString(R.string.signin_in_progress).equals(text)
                    || getString(R.string.signin_finishing).equals(text)
                    || getString(R.string.signin_restoring).equals(text);
            progress.setVisibility(inProgress ? View.VISIBLE : View.GONE);
        }
    }

    private boolean isRedirect(Uri data) {
        if (data == null || data.getScheme() == null) {
            return false;
        }
        String scheme = data.getScheme();
        return ("cblmanager".equalsIgnoreCase(scheme) && "oauth2redirect".equalsIgnoreCase(data.getHost()))
                || scheme.startsWith("com.googleusercontent.apps.")
                || "com.cbl.lifemanager".equalsIgnoreCase(scheme);
    }
}
