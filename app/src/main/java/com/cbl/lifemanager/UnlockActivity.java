package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import java.util.concurrent.Callable;

/**
 * The PIN gate. It covers whatever activity it was launched over, so the screen behind it is
 * already built and shows up the moment the right PIN is entered.
 */
public class UnlockActivity extends Activity {

    private static final int ATTEMPTS_BEFORE_COOLDOWN = 5;
    private static final long COOLDOWN_STEP_MS = 30_000L;
    private static final long COOLDOWN_MAX_MS = 300_000L;

    private EditText pinField;
    private TextView status;
    private TextView unlockButton;
    private int failedAttempts;
    private long blockedUntil;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_unlock);
        pinField = findViewById(R.id.vaultPin);
        status = findViewById(R.id.vaultStatus);
        unlockButton = findViewById(R.id.vaultUnlock);

        unlockButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submit();
            }
        });
        findViewById(R.id.vaultForgot).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                recover();
            }
        });
        pinField.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submit();
                    return true;
                }
                return false;
            }
        });
        setUpBiometric();
        pinField.requestFocus();
    }

    /** The PIN stays the fallback: it still works when no finger is enrolled. */
    private void setUpBiometric() {
        TextView biometric = findViewById(R.id.vaultBiometric);
        if (biometric == null || !Biometrics.available(this)) {
            return;
        }
        biometric.setVisibility(View.VISIBLE);
        biometric.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Biometrics.prompt(UnlockActivity.this, getString(R.string.vault_biometric),
                        getString(R.string.cancel), new Runnable() {
                            @Override
                            public void run() {
                                if (!isFinishing()) {
                                    unlocked();
                                }
                            }
                        });
            }
        });
    }

    private void unlocked() {
        Vault.unlock();
        Widgets.refresh(this);
        finish();
    }

    @Override
    public void onBackPressed() {
        moveTaskToBack(true);
    }

    private void submit() {
        if (System.currentTimeMillis() < blockedUntil) {
            showCooldown();
            return;
        }
        final String pin = pinField.getText().toString();
        if (TextUtils.isEmpty(pin)) {
            fail(getString(R.string.vault_enter_pin));
            return;
        }
        lockButton();
        checkPin(pin);
    }

    /** PBKDF2 at 120k rounds is slow enough to feel like a freeze, so it does not run on the UI thread. */
    private void checkPin(final String pin) {
        VaultWork.run(new Callable<Integer>() {
            @Override
            public Integer call() {
                return VaultLock.checkPassword(UnlockActivity.this, pin);
            }
        }, new VaultWork.Done() {
            @Override
            public void onResult(int outcome) {
                if (isFinishing()) {
                    return;
                }
                unlockButton.setEnabled(true);
                if (outcome == VaultWork.OK) {
                    unlocked();
                    return;
                }
                pinField.setText("");
                if (outcome == VaultWork.BROKEN) {
                    // A check that could not run is not a guess the user got wrong. Charging it
                    // to the counter would lock the owner out of their own vault for minutes.
                    fail(getString(R.string.vault_broken));
                    return;
                }
                failedAttempts++;
                if (failedAttempts >= ATTEMPTS_BEFORE_COOLDOWN) {
                    startCooldown();
                } else {
                    fail(getString(R.string.vault_wrong_pin));
                }
            }
        });
    }

    private void startCooldown() {
        long wait = Math.min(failedAttempts / ATTEMPTS_BEFORE_COOLDOWN * COOLDOWN_STEP_MS,
                COOLDOWN_MAX_MS);
        blockedUntil = System.currentTimeMillis() + wait;
        pinField.setText("");
        showCooldown();
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                status.setVisibility(View.INVISIBLE);
            }
        }, wait + 500L);
    }

    private void showCooldown() {
        long seconds = Math.max(1, (blockedUntil - System.currentTimeMillis() + 999) / 1000);
        fail(getString(R.string.vault_wait, seconds));
    }

    private void recover() {
        if (!VaultLock.hasRecovery(this)) {
            fail(getString(R.string.vault_no_recovery));
            return;
        }
        final EditText answer = new EditText(this);
        answer.setHint(R.string.vault_answer_hint);
        answer.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new android.app.AlertDialog.Builder(this)
                .setTitle(VaultLock.securityQuestion(this))
                .setView(answer)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.vault_next, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String text = answer.getText().toString();
                        VaultWork.run(new Callable<Integer>() {
                            @Override
                            public Integer call() {
                                return VaultLock.checkAnswer(UnlockActivity.this, text);
                            }
                        }, new VaultWork.Done() {
                            @Override
                            public void onResult(int outcome) {
                                if (isFinishing()) {
                                    return;
                                }
                                if (outcome == VaultWork.OK) {
                                    askNewPin();
                                } else {
                                    fail(getString(outcome == VaultWork.BROKEN
                                            ? R.string.vault_broken : R.string.vault_wrong_answer));
                                }
                            }
                        });
                    }
                })
                .show();
    }

    private void askNewPin() {
        final EditText input = new EditText(this);
        input.setHint(R.string.vault_new_pin_hint);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(8)});
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.vault_new_pin_title)
                .setMessage(R.string.vault_new_pin_sub)
                .setView(input)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.vault_save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String text = input.getText().toString();
                        VaultWork.run(new Callable<Integer>() {
                            @Override
                            public Integer call() {
                                return VaultLock.changePassword(UnlockActivity.this, text);
                            }
                        }, new VaultWork.Done() {
                            @Override
                            public void onResult(int outcome) {
                                if (isFinishing()) {
                                    return;
                                }
                                if (outcome == VaultWork.OK) {
                                    Vault.unlock();
                                    Widgets.refresh(UnlockActivity.this);
                                    finish();
                                } else {
                                    fail(getString(outcome == VaultWork.BROKEN
                                            ? R.string.vault_broken : R.string.vault_pin_too_short));
                                }
                            }
                        });
                    }
                })
                .show();
    }

    private void lockButton() {
        unlockButton.setEnabled(false);
        status.setVisibility(View.INVISIBLE);
    }

    private void fail(String message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }
}
