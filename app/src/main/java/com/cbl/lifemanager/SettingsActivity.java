package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.Callable;

public class SettingsActivity extends Activity {
    private static final int REQ_EXPORT = 301;
    private static final int REQ_EXPORT_ICS = 302;
    private static final int REQ_IMPORT_ICS = 303;
    private static final int REQ_IMPORT_BACKUP = 304;
    private static final long MAX_ICS_BYTES = 5L * 1024L * 1024L;
    private static final long MAX_BACKUP_BYTES = 20L * 1024L * 1024L;

    private EditText settingsName;
    private LinearLayout snapshotsList;
    private TextView snapshotsNone;
    private TextView alertsState;
    private TextView alertsRowSub;
    private TextView vaultState;
    private TextView vaultRowSub;
    private TextView themeState;
    private TextView themeSub;
    private TextView currencyState;
    private View accountRow;
    private TextView accountAvatar;
    private TextView accountName;
    private TextView accountEmail;
    private TextView accountState;
    private TextView signOutButton;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        settingsName = findViewById(R.id.settingsName);
        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.settings_title);
        subtitle.setText(R.string.settings_subtitle);
        snapshotsList = findViewById(R.id.snapshotsList);
        snapshotsNone = findViewById(R.id.snapshotsNone);
        alertsState = findViewById(R.id.alertsState);
        alertsRowSub = findViewById(R.id.alertsRowSub);
        vaultState = findViewById(R.id.vaultState);
        vaultRowSub = findViewById(R.id.vaultRowSub);
        themeState = findViewById(R.id.themeState);
        themeSub = findViewById(R.id.themeSub);
        currencyState = findViewById(R.id.currencyState);
        accountRow = findViewById(R.id.accountRow);
        accountAvatar = findViewById(R.id.accountAvatar);
        accountName = findViewById(R.id.accountName);
        accountEmail = findViewById(R.id.accountEmail);
        accountState = findViewById(R.id.accountState);
        signOutButton = findViewById(R.id.signOutButton);
        signOutButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmSignOut();
            }
        });
        findViewById(R.id.googleSignInButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, SignInActivity.class));
            }
        });
        refreshAccount();
        refreshTheme();
        refreshCurrency();
        findViewById(R.id.themeRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTheme();
            }
        });
        findViewById(R.id.currencyRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickCurrency();
            }
        });
        TextView about = findViewById(R.id.aboutText);
        about.setText(getString(R.string.settings_about_text, versionName()));

        findViewById(R.id.profileButton).setVisibility(View.GONE);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        String name = Store.getProfileName(this);
        settingsName.setText(name);
        settingsName.setSelection(settingsName.getText().length());

        findViewById(R.id.saveNameButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = settingsName.getText().toString().trim();
                if (name.isEmpty()) {
                    name = getString(R.string.settings_default_name);
                }
                Store.setProfileName(SettingsActivity.this, name);
                settingsName.setText(name);
                settingsName.setSelection(settingsName.getText().length());
                Toast.makeText(SettingsActivity.this,
                        R.string.settings_name_saved, Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.exportBackupButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/json");
                intent.putExtra(Intent.EXTRA_TITLE, "cbl-life-manager-backup.json");
                startActivityForResult(intent, REQ_EXPORT);
            }
        });

        findViewById(R.id.importBackupButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, REQ_IMPORT_BACKUP);
            }
        });

        findViewById(R.id.exportIcsButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("text/calendar");
                intent.putExtra(Intent.EXTRA_TITLE, "cbl-events-" + Dates.today() + ".ics");
                startActivityForResult(intent, REQ_EXPORT_ICS);
            }
        });

        findViewById(R.id.importIcsButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, REQ_IMPORT_ICS);
            }
        });

        findViewById(R.id.clearDataButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.confirm(SettingsActivity.this,
                        getString(R.string.settings_clear_title),
                        getString(R.string.settings_clear_message),
                        getString(R.string.delete), new Runnable() {
                            @Override
                            public void run() {
                                Reminders.cancelAll(SettingsActivity.this);
                                Store.clearAll(SettingsActivity.this);
                                settingsName.setText(R.string.settings_default_name);
                                settingsName.setSelection(settingsName.getText().length());
                                refreshSnapshots();
                                Toast.makeText(SettingsActivity.this,
                                        R.string.settings_cleared, Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });

        findViewById(R.id.alertsRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAlertSettings();
            }
        });

        findViewById(R.id.vaultRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Vault.enabled(SettingsActivity.this)) {
                    vaultMenu();
                } else {
                    setupVault();
                }
            }
        });

        refreshAlerts();
        refreshSnapshots();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAlerts();
        refreshVault();
        refreshAccount();
    }

    // ----------------------------------------------------------------------- account

    /**
     * Signing in only ever says which Google account this phone uses. Data stays local, so the
     * signed-out copy has to make that clear rather than imply a missing sync.
     */
    private void refreshAccount() {
        Account account = Store.loadAccount(this);
        boolean signedIn = account != null;
        accountRow.setVisibility(signedIn ? View.VISIBLE : View.GONE);
        signOutButton.setVisibility(signedIn ? View.VISIBLE : View.GONE);
        if (!signedIn) {
            accountState.setText(Google.isConfigured()
                    ? R.string.signin_signed_out : R.string.signin_unconfigured);
            return;
        }
        accountAvatar.setText(account.initial());
        accountAvatar.setContentDescription(getString(R.string.signin_account_avatar));
        accountName.setText(account.name.isEmpty() ? account.email : account.name);
        accountEmail.setText(account.email);
        accountState.setText(getString(R.string.signin_signed_in, account.email));
    }

    private void confirmSignOut() {
        Dialogs.confirm(this,
                getString(R.string.signout_title),
                getString(R.string.signout_body),
                getString(R.string.signout_action), new Runnable() {
                    @Override
                    public void run() {
                        Store.clearAccount(SettingsActivity.this);
                        refreshAccount();
                        Toast.makeText(SettingsActivity.this,
                                R.string.signin_signed_out, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** ON/OFF read straight from the system, since a blocked app means no alerts at all. */
    private void refreshAlerts() {
        NotificationManager manager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean allowed = manager != null && manager.areNotificationsEnabled();
        alertsState.setText(allowed
                ? R.string.settings_alerts_on : R.string.settings_alerts_off);
        alertsState.setTextColor(getColor(allowed ? R.color.primary : R.color.danger));
        alertsRowSub.setText(allowed
                ? R.string.settings_alerts_row_sub : R.string.settings_alerts_blocked);
    }

    private void openAlertSettings() {
        Intent intent = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
        try {
            startActivity(intent);
        } catch (Exception e) {
            Warn.log("SettingsActivity.openAlertSettings", e);
            Toast.makeText(this, R.string.event_alert_no_screen,
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------------- appearance

    private void refreshTheme() {
        themeState.setText(Theme.stateLabel(this));
        themeSub.setText(Theme.subLabel(this));
    }

    private void pickTheme() {
        String[] labels = new String[]{
                getString(R.string.theme_light),
                getString(R.string.theme_dark),
                getString(R.string.theme_system)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.theme_pick_title)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Theme.setMode(SettingsActivity.this, which);
                        recreate();
                    }
                })
                .show();
    }

    private void refreshCurrency() {
        currencyState.setText(Money.symbol(this));
    }

    private void pickCurrency() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.currency_pick_title)
                .setSingleChoiceItems(Money.LABELS,
                        Money.indexOf(Money.symbol(this)),
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                Money.setSymbol(SettingsActivity.this, Money.SYMBOLS[which]);
                                refreshCurrency();
                                dialog.dismiss();
                            }
                        })
                .show();
    }

    // ---------------------------------------------------------------------- vault

    /** The chip says ON/OFF, the line under it says how soon the app snaps shut again. */
    private void refreshVault() {
        boolean on = Vault.enabled(this);
        vaultState.setText(on ? R.string.vault_on : R.string.vault_off);
        vaultState.setTextColor(getColor(on ? R.color.primary : R.color.danger));
        vaultRowSub.setText(on
                ? getString(R.string.vault_row_on_sub, Vault.timeoutLabel(this))
                : getString(R.string.vault_row_off_sub));
    }

    private void setupVault() {
        final String[] presets = getResources().getStringArray(R.array.vault_questions);
        String[] items = new String[presets.length + 1];
        System.arraycopy(presets, 0, items, 0, presets.length);
        items[presets.length] = getString(R.string.vault_question_custom);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

        final EditText customQuestion = vaultField(R.string.vault_question_custom_hint);
        customQuestion.setVisibility(View.GONE);
        // Null means the spinner is on "write my own", so the typed field wins.
        final String[] preset = new String[]{presets[0]};
        Spinner questions = new Spinner(this);
        questions.setAdapter(adapter);
        questions.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                boolean custom = position == presets.length;
                customQuestion.setVisibility(custom ? View.VISIBLE : View.GONE);
                preset[0] = custom ? null : presets[position];
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        showVaultDialog(R.string.vault_setup_title, R.string.vault_setup_sub,
                vaultForm(vaultPinField(R.string.vault_pin_hint),
                        vaultPinField(R.string.vault_pin_confirm_hint),
                        questions,
                        customQuestion,
                        vaultAnswerField(R.string.vault_answer_hint)),
                R.string.vault_turn_on,
                new VaultSave() {
                    @Override
                    public boolean onSave(String[] input) {
                        if (input[0].length() < 4) {
                            toast(R.string.vault_pin_too_short);
                            return false;
                        }
                        if (!input[0].equals(input[1])) {
                            toast(R.string.vault_pin_mismatch);
                            return false;
                        }
                        String question = preset[0] != null ? preset[0] : input[2].trim();
                        if (question.isEmpty() || input[3].trim().isEmpty()) {
                            toast(R.string.vault_question_needed);
                            return false;
                        }
                        if (!VaultLock.setup(SettingsActivity.this, input[0], question, input[3])) {
                            toast(R.string.vault_question_needed);
                            return false;
                        }
                        Vault.unlock();
                        Widgets.refresh(SettingsActivity.this);
                        toast(R.string.vault_enabled);
                        return true;
                    }
                });
    }

    private void vaultMenu() {
        String timeout = getString(R.string.vault_menu_timeout, Vault.timeoutLabel(this));
        String[] options = new String[]{
                getString(R.string.vault_menu_change),
                timeout,
                getString(R.string.vault_menu_lock_now),
                getString(R.string.vault_menu_off)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.vault_menu_title)
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            changeVaultPin();
                        } else if (which == 1) {
                            pickVaultTimeout();
                        } else if (which == 2) {
                            Vault.lock();
                            Widgets.refresh(SettingsActivity.this);
                            // A toast alone would leave every screen readable, which is the
                            // opposite of what the menu item just promised.
                            startActivity(new Intent(SettingsActivity.this, UnlockActivity.class));
                        } else {
                            turnVaultOff();
                        }
                    }
                })
                .show();
    }

    private void changeVaultPin() {
        showVaultDialog(R.string.vault_change_title, 0,
                vaultForm(vaultPinField(R.string.vault_current_hint),
                        vaultPinField(R.string.vault_new_pin_hint)),
                R.string.vault_save, new VaultSave() {
                    @Override
                    public boolean onSave(String[] input) {
                        if (!VaultLock.verifyPassword(SettingsActivity.this, input[0])) {
                            toast(R.string.vault_wrong_current);
                            return false;
                        }
                        if (!VaultLock.changePassword(SettingsActivity.this, input[1])) {
                            toast(R.string.vault_pin_too_short);
                            return false;
                        }
                        toast(R.string.vault_pin_changed);
                        return true;
                    }
                });
    }

    private void pickVaultTimeout() {
        final long[] values = new long[]{
                Vault.LOCK_IMMEDIATELY, Vault.LOCK_ONE_MINUTE,
                Vault.LOCK_FIVE_MINUTES, Vault.LOCK_ON_RESTART_ONLY};
        String[] labels = new String[]{
                getString(R.string.vault_lock_immediately),
                getString(R.string.vault_lock_after_one),
                getString(R.string.vault_lock_after_five),
                getString(R.string.vault_lock_on_restart)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.vault_timeout_title)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Vault.setTimeout(SettingsActivity.this, values[which]);
                        refreshVault();
                    }
                })
                .show();
    }

    private void turnVaultOff() {
        showVaultDialog(R.string.vault_off_title, R.string.vault_off_sub,
                vaultForm(vaultPinField(R.string.vault_current_hint)),
                R.string.vault_menu_off, new VaultSave() {
                    @Override
                    public boolean onSave(String[] input) {
                        if (!VaultLock.verifyPassword(SettingsActivity.this, input[0])) {
                            toast(R.string.vault_wrong_current);
                            return false;
                        }
                        VaultLock.clear(SettingsActivity.this);
                        Widgets.refresh(SettingsActivity.this);
                        toast(R.string.vault_disabled);
                        return true;
                    }
                });
    }

    private interface VaultSave {
        boolean onSave(String[] input);
    }

    /**
     * A dialog that closes on a mistake throws away everything typed, so the positive button
     * is rewired to stay put until the form actually accepts the input.
     */
    private void showVaultDialog(int title, int message, final LinearLayout form, int positive,
                                 final VaultSave save) {
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(form)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(positive, null)
                .create();
        if (message != 0) {
            dialog.setMessage(getString(message));
        }
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                final View go = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                go.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        final String[] input = formValues(form);
                        go.setEnabled(false);
                        VaultWork.run(new Callable<Boolean>() {
                            @Override
                            public Boolean call() {
                                return save.onSave(input);
                            }
                        }, new VaultWork.Done() {
                            @Override
                            public void onResult(boolean ok) {
                                go.setEnabled(true);
                                if (isFinishing() || !ok) {
                                    return;
                                }
                                dialog.dismiss();
                                refreshVault();
                            }
                        });
                    }
                });
            }
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    /** Read on the UI thread, because the worker that hashes them must not touch a text field. */
    private String[] formValues(LinearLayout form) {
        String[] values = new String[form.getChildCount()];
        int count = 0;
        for (int i = 0; i < form.getChildCount(); i++) {
            View child = form.getChildAt(i);
            if (child instanceof EditText) {
                values[count++] = ((EditText) child).getText().toString();
            }
        }
        String[] trimmed = new String[count];
        System.arraycopy(values, 0, trimmed, 0, count);
        return trimmed;
    }

    private EditText vaultPinField(int hintRes) {
        EditText field = vaultField(hintRes);
        field.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        return field;
    }

    private EditText vaultAnswerField(int hintRes) {
        EditText field = vaultField(hintRes);
        field.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return field;
    }

    private EditText vaultField(int hintRes) {
        EditText field = new EditText(this);
        field.setHint(hintRes);
        field.setTextSize(14);
        field.setSingleLine(true);
        return field;
    }

    private LinearLayout vaultForm(View... fields) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int side = Math.round(24 * getResources().getDisplayMetrics().density);
        int top = Math.round(12 * getResources().getDisplayMetrics().density);
        form.setPadding(side, top, side, 0);
        for (View field : fields) {
            form.addView(field);
        }
        return form;
    }

    /** Vault validation reports from a worker thread, so the toast has to find the UI thread. */
    private void toast(final int messageRes) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(SettingsActivity.this, messageRes, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            writeText(uri, Store.exportJson(this), R.string.settings_exported,
                    R.string.settings_export_failed);
        } else if (requestCode == REQ_EXPORT_ICS) {
            writeText(uri, Ics.export(Store.loadEvents(this)),
                    R.string.settings_ics_exported, R.string.settings_ics_failed);
        } else if (requestCode == REQ_IMPORT_ICS) {
            importIcs(uri);
        } else if (requestCode == REQ_IMPORT_BACKUP) {
            askRestore(uri);
        }
    }

    private void writeText(Uri uri, String text, int successMessage, int failureMessage) {
        OutputStream output = null;
        try {
            output = getContentResolver().openOutputStream(uri);
            if (output == null) {
                throw new Exception("no stream");
            }
            output.write(text.getBytes("UTF-8"));
            output.flush();
            Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Warn.log("SettingsActivity.writeText", e);
            Toast.makeText(this, getString(failureMessage) + " — " + detail(e),
                    Toast.LENGTH_LONG).show();
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (Exception failure) {
                    Warn.log("SettingsActivity.writeText", failure);
                }
            }
        }
    }

    private void importIcs(Uri uri) {
        try {
            int added = Ics.importInto(this, readFile(uri, MAX_ICS_BYTES));
            Toast.makeText(this, added > 0
                    ? getString(R.string.settings_ics_imported, added)
                    : getString(R.string.settings_ics_import_none), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Warn.log("SettingsActivity.importIcs", e);
            Toast.makeText(this, getString(R.string.settings_ics_import_failed) + " — " + detail(e),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void askRestore(Uri uri) {
        final String json;
        try {
            json = readFile(uri, MAX_BACKUP_BYTES);
        } catch (Exception e) {
            Warn.log("SettingsActivity.askRestore", e);
            Toast.makeText(this, getString(R.string.settings_restore_failed) + " — " + detail(e),
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (!Store.isBackupJson(json)) {
            Toast.makeText(this, R.string.settings_restore_bad, Toast.LENGTH_SHORT).show();
            return;
        }
        Dialogs.confirm(this,
                getString(R.string.settings_restore_title),
                getString(R.string.settings_restore_message),
                getString(R.string.restore), new Runnable() {
                    @Override
                    public void run() {
                        applyRestore(json);
                    }
                });
    }

    private void applyRestore(String json) {
        Reminders.cancelAll(this);
        if (!Store.importJson(this, json)) {
            Reminders.rescheduleAll(this);
            Toast.makeText(this, R.string.settings_restore_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        Reminders.rescheduleAll(this);
        String name = Store.getProfileName(this);
        settingsName.setText(name);
        settingsName.setSelection(name.length());
        refreshSnapshots();
        Toast.makeText(this, R.string.settings_restore_done, Toast.LENGTH_SHORT).show();
    }

    private void refreshSnapshots() {
        snapshotsList.removeAllViews();
        List<File> files = Snapshots.list(this);
        snapshotsNone.setVisibility(files.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (final File file : files) {
            View row = inflater.inflate(R.layout.item_snapshot, snapshotsList, false);
            ((TextView) row.findViewById(R.id.snapshotLabel)).setText(Snapshots.label(file));
            ((TextView) row.findViewById(R.id.snapshotMeta))
                    .setText(getString(R.string.settings_snapshot_size,
                            Snapshots.sizeInKb(file)));
            row.findViewById(R.id.snapshotRestore).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askRestoreSnapshot(file);
                }
            });
            row.findViewById(R.id.snapshotShare).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    shareSnapshot(file);
                }
            });
            snapshotsList.addView(row);
        }
    }

    /** Sends the snapshot file itself, so it can be kept off-phone without a full export. */
    private void shareSnapshot(File file) {
        Uri uri = Share.stage(this, file, file.getName());
        boolean sent = Share.send(this, uri, "application/json",
                getString(R.string.settings_snapshot_share_subject, Snapshots.label(file)),
                getString(R.string.settings_snapshot_share));
        if (!sent) {
            Toast.makeText(this, R.string.settings_snapshot_share_failed,
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void askRestoreSnapshot(final File file) {
        Dialogs.confirm(this,
                getString(R.string.settings_snapshot_restore_title, Snapshots.label(file)),
                getString(R.string.settings_snapshot_restore_message),
                getString(R.string.restore), new Runnable() {
                    @Override
                    public void run() {
                        Reminders.cancelAll(SettingsActivity.this);
                        boolean ok = Snapshots.restore(SettingsActivity.this, file);
                        Reminders.rescheduleAll(SettingsActivity.this);
                        if (!ok) {
                            Toast.makeText(SettingsActivity.this,
                                    R.string.settings_snapshot_restore_failed,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        String name = Store.getProfileName(SettingsActivity.this);
                        settingsName.setText(name);
                        settingsName.setSelection(name.length());
                        refreshSnapshots();
                        Toast.makeText(SettingsActivity.this,
                                R.string.settings_snapshot_restored, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    /** A bare "failed" toast is a dead end; the reason is what tells the user what to fix. */
    private static String detail(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.isEmpty()
                ? failure.getClass().getSimpleName()
                : failure.getClass().getSimpleName() + ": " + message;
    }

    private String readFile(Uri uri, long maxBytes) throws Exception {
        InputStream input = null;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try {
            input = getContentResolver().openInputStream(uri);
            if (input == null) {
                throw new Exception("no stream");
            }
            byte[] chunk = new byte[8192];
            long total = 0;
            int read;
            while ((read = input.read(chunk)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new Exception("too large");
                }
                buffer.write(chunk, 0, read);
            }
            return new String(buffer.toByteArray(), "UTF-8");
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception failure) {
                    Warn.log("SettingsActivity.readFile", failure);
                }
            }
        }
    }
}
