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
import android.widget.TextView;

/**
 * Drives one Sign in with Google attempt: opens the consent page in the browser, receives the
 * cblmanager:// redirect back, and swaps the code for the profile. Nothing here syncs — the
 * result is only which Google account this phone is signed in as.
 */
public class SignInActivity extends Activity {

    private static final String PREFS = "cbl_signin";
    private static final String KEY_VERIFIER = "verifier";
    private static final String KEY_STATE = "state";
    private static final String KEY_NONCE = "nonce";

    private TextView message;
    private TextView action;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_signin);
        message = findViewById(R.id.signinMessage);
        action = findViewById(R.id.signinDoneButton);
        action.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        Uri data = getIntent() == null ? null : getIntent().getData();
        if (isRedirect(data)) {
            handleRedirect(data);
        } else {
            start();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (isRedirect(intent.getData())) {
            handleRedirect(intent.getData());
        }
    }

    private void start() {
        if (!Google.isConfigured()) {
            show(getString(R.string.signin_unconfigured));
            return;
        }
        if (!Google.isOnline(this)) {
            show(getString(R.string.signin_offline));
            return;
        }
        SharedPreferences state = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String verifier = Google.newVerifier();
        String nonce = Google.newNonce();
        String requestState = Google.newNonce();
        state.edit()
                .putString(KEY_VERIFIER, verifier)
                .putString(KEY_NONCE, nonce)
                .putString(KEY_STATE, requestState)
                .apply();

        Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse(Google.signInUrl(verifier, requestState, nonce)));
        browser.addCategory(Intent.CATEGORY_BROWSABLE);
        browser.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(browser);
        } catch (Exception e) {
            show(getString(R.string.signin_no_browser));
            return;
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
        // The state must match the request this screen started, or the redirect came from elsewhere.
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
                        String fallback = getString(R.string.settings_default_name);
                        if (!TextUtils.isEmpty(account.name)
                                && Store.getProfileName(SignInActivity.this).equals(fallback)) {
                            Store.setProfileName(SignInActivity.this, account.name);
                        }
                        finish();                    }
                });
            }
        }).start();
    }

    private Account attempt(String code, String verifier, String nonce) {
        try {
            return Google.exchange(code, verifier, nonce);
        } catch (Exception e) {
            return null;
        }
    }

    private void clearState() {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private void show(String text) {
        message.setText(text);
    }

    private static boolean isRedirect(Uri data) {
        return data != null && "cblmanager".equals(data.getScheme());
    }
}
