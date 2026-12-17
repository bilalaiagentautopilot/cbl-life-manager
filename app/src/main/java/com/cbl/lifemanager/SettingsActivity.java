package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import org.json.JSONObject;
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
    /** Same limit as the backup writer and Drive sync use; see BackupStore.MAX_BACKUP_BYTES. */
    private static final long MAX_BACKUP_BYTES = BackupStore.MAX_BACKUP_BYTES;

    private EditText settingsName;
    private LinearLayout snapshotsList;
    private TextView snapshotsNone;
    private TextView alertsState;
    private TextView alertsRowSub;
    private TextView reminderCheckStatus;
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
    private TextView googleSignInButton;
    private View driveSyncSection;
    private View driveStatusCard;
    private TextView driveSyncStatusBadge;
    private TextView driveSyncStatusDetail;
    private TextView driveSyncStatus;
    private android.widget.Switch driveAutoSyncSwitch;
    private TextView driveSyncButton;
    private TextView driveRestoreButton;
    private TextView currencyFormatState;
    /** Held between the password prompt and the file picker coming back. */
    private char[] exportPassword;
    /** The checked backup JSON, held from the Export tap until the file picker returns. */
    private String pendingBackupJson;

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
        reminderCheckStatus = findViewById(R.id.reminderCheckStatus);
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
        googleSignInButton = findViewById(R.id.googleSignInButton);
        googleSignInButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, SignInActivity.class));
            }
        });

        driveSyncSection = findViewById(R.id.driveSyncSection);
        driveStatusCard = findViewById(R.id.driveStatusCard);
        driveSyncStatusBadge = findViewById(R.id.driveSyncStatusBadge);
        driveSyncStatusDetail = findViewById(R.id.driveSyncStatusDetail);
        driveSyncStatus = findViewById(R.id.driveSyncStatus);
        driveAutoSyncSwitch = findViewById(R.id.driveAutoSyncSwitch);
        driveSyncButton = findViewById(R.id.driveSyncButton);
        driveRestoreButton = findViewById(R.id.driveRestoreButton);

        driveAutoSyncSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                DriveSync.setAutoSyncEnabled(SettingsActivity.this, isChecked);
            }
        });

        driveSyncButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                syncDriveNow();
            }
        });

        driveRestoreButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                restoreDriveNow();
            }
        });

        View btnExport = findViewById(R.id.btnExportOfflineBackup);
        if (btnExport != null) {
            btnExport.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    exportEncryptedBackup();
                }
            });
        }
        View btnImport = findViewById(R.id.btnImportOfflineBackup);
        if (btnImport != null) {
            btnImport.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    importEncryptedBackup();
                }
            });
        }

        findViewById(R.id.trashRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, TrashActivity.class));
            }
        });

        findViewById(R.id.expensesRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, ExpensesActivity.class));
            }
        });

        currencyFormatState = findViewById(R.id.currencyFormatState);
        findViewById(R.id.currencyFormatRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickCurrencyFormat();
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
                exportEncryptedBackup();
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
                confirmClearAll();
            }
        });

        findViewById(R.id.alertsRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, EventAlertsActivity.class));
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

        findViewById(R.id.reminderCheckFix).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openReminderFix();
            }
        });

        findViewById(R.id.reminderCheckTest).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendTestReminder();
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
        // With no client id in local.properties the OAuth call cannot complete, so a button
        // that only ever reports "not configured" stays off the screen.
        googleSignInButton.setVisibility(!signedIn && Google.isConfigured()
                ? View.VISIBLE : View.GONE);
        accountRow.setVisibility(signedIn ? View.VISIBLE : View.GONE);
        signOutButton.setVisibility(signedIn ? View.VISIBLE : View.GONE);
        if (driveSyncSection != null) {
            driveSyncSection.setVisibility(signedIn ? View.VISIBLE : View.GONE);
        }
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

        if (driveAutoSyncSwitch != null) {
            driveAutoSyncSwitch.setChecked(DriveSync.isAutoSyncEnabled(this));
        }
        refreshDriveStatus();
    }

    /**
     * The backup is locked with a password the user types, so the word "encrypted" is true and
     * the file still opens on a new phone. A keystore key would not survive a phone change.
     */
    private void exportEncryptedBackup() {
        String json;
        try {
            json = Store.exportJson(this);
        } catch (RuntimeException e) {
            Warn.log("SettingsActivity.exportEncryptedBackup", e);
            Toast.makeText(this, R.string.backup_export_failed, Toast.LENGTH_LONG).show();
            return;
        }
        // Check before the password prompt and the file picker: an oversized backup must
        // not leave an empty file behind after the picker creates the document.
        if (!BackupStore.fitsLimit(json)
                || BackupStore.lockedSize(BackupStore.utf8Bytes(json))
                        > BackupStore.MAX_BACKUP_BYTES) {
            showBackupTooLarge(R.string.backup_too_large_export);
            return;
        }
        pendingBackupJson = json;
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint(R.string.backup_password_hint);
        input.setTextSize(14f);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        TextView note = new TextView(this);
        note.setText(R.string.backup_password_note);
        note.setTextSize(12.5f);
        box.addView(note);
        box.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(R.string.backup_export_title)
                .setView(box)
                .setPositiveButton(R.string.backup_encrypt_action, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String password = input.getText().toString();
                        if (password.trim().length() < 4) {
                            Toast.makeText(SettingsActivity.this,
                                    R.string.backup_password_too_short, Toast.LENGTH_LONG).show();
                            return;
                        }
                        exportPassword = password.toCharArray();
                        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("application/octet-stream");
                        intent.putExtra(Intent.EXTRA_TITLE,
                                "cbl-backup-" + Dates.today() + ".cbl");
                        startActivityForResult(intent, REQ_EXPORT);
                    }
                })
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        pendingBackupJson = null;
                    }
                })
                .show();
    }

    private void importEncryptedBackup() {
        final EditText input = new EditText(this);
        input.setHint(R.string.backup_import_hint);
        input.setTextSize(12f);
        input.setMinLines(3);
        input.setMaxLines(6);

        final EditText password = new EditText(this);
        password.setHint(R.string.backup_password_hint);
        password.setTextSize(14f);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        box.addView(password);

        new AlertDialog.Builder(this)
                .setTitle(R.string.backup_import_title)
                .setView(box)
                .setPositiveButton(R.string.backup_import_action, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String raw = input.getText().toString().trim();
                        if (raw.isEmpty()) {
                            return;
                        }
                        if (!BackupStore.fitsLimit(raw)) {
                            showBackupTooLarge(R.string.backup_too_large_import);
                            return;
                        }
                        char[] pass = password.getText().toString().toCharArray();
                        try {
                            String json = EncryptedBackup.isEncrypted(raw)
                                    ? EncryptedBackup.decrypt(raw, pass)
                                    : raw;
                            if (Store.mergeBackupJson(SettingsActivity.this, json)) {
                                Toast.makeText(SettingsActivity.this,
                                        R.string.backup_import_done, Toast.LENGTH_LONG).show();
                            } else {
                                Toast.makeText(SettingsActivity.this,
                                        R.string.backup_import_invalid, Toast.LENGTH_LONG).show();
                            }
                        } catch (Exception e) {
                            Warn.log("importEncryptedBackup", e);
                            Toast.makeText(SettingsActivity.this,
                                    R.string.backup_import_wrong_password, Toast.LENGTH_LONG).show();
                        } finally {
                            java.util.Arrays.fill(pass, '\0');
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refreshDriveStatus() {
        if (driveSyncStatusBadge == null && driveSyncStatus == null) {
            return;
        }
        long last = DriveSync.getLastSyncTime(this);
        String status = DriveSync.getLastStatus(this);

        boolean isError = status.toLowerCase().contains("failed")
                || status.toLowerCase().contains("error")
                || status.toLowerCase().contains("disabled");

        if (isError) {
            if (driveStatusCard != null) {
                driveStatusCard.setBackgroundResource(R.drawable.status_error_bg);
            }
            if (driveSyncStatusBadge != null) {
                driveSyncStatusBadge.setText("✕ Cloud Sync Failed");
                driveSyncStatusBadge.setTextColor(getColor(R.color.danger));
            }
            final boolean isApiDisabled = status.contains("Google Drive API is disabled")
                    || status.contains("drive.googleapis.com")
                    || status.contains("SERVICE_DISABLED")
                    || status.contains("403");
            if (driveSyncStatusDetail != null) {
                if (isApiDisabled) {
                    driveSyncStatusDetail.setText("Google Drive API is disabled for this project.\n👉 Tap here to Enable Google Drive API in Cloud Console");
                    driveSyncStatusDetail.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            try {
                                startActivity(new Intent(Intent.ACTION_VIEW,
                                        Uri.parse("https://console.developers.google.com/apis/api/drive.googleapis.com/overview?project=739953016846")));
                            } catch (Exception ignored) {
                            }
                        }
                    });
                } else {
                    driveSyncStatusDetail.setText(status.replace("Sync failed: ", ""));
                }
                driveSyncStatusDetail.setTextColor(getColor(R.color.danger));
            }
            if (driveSyncStatus != null) {
                driveSyncStatus.setText(status);
            }
        } else if (last > 0) {
            if (driveStatusCard != null) {
                driveStatusCard.setBackgroundResource(R.drawable.status_success_bg);
            }
            String dateStr = Dates.shortDate(Dates.key(new java.util.Date(last)));
            String timeStr = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                    .format(new java.util.Date(last));
            boolean stale = System.currentTimeMillis() - last > 7L * 24L * 60L * 60L * 1000L;
            if (driveSyncStatusBadge != null) {
                driveSyncStatusBadge.setText(stale ? "\u26a0 Backup is old" : "\u2714 Synced");
                driveSyncStatusBadge.setTextColor(getColor(stale ? R.color.danger : R.color.accent_dot));
            }
            if (driveSyncStatusDetail != null) {
                driveSyncStatusDetail.setText(stale
                        ? getString(R.string.drive_backup_old, dateStr + " " + timeStr)
                        : getString(R.string.drive_sync_status_idle, dateStr + " \u00b7 " + timeStr));
                driveSyncStatusDetail.setTextColor(getColor(stale ? R.color.danger : R.color.text_secondary));
            }
            if (driveSyncStatus != null) {
                driveSyncStatus.setText(getString(R.string.drive_sync_status_idle, dateStr + " \u00b7 " + timeStr));
            }
        } else {
            if (driveStatusCard != null) {
                driveStatusCard.setBackgroundResource(R.drawable.status_info_bg);
            }
            if (driveSyncStatusBadge != null) {
                driveSyncStatusBadge.setText("☁ Ready to Sync");
                driveSyncStatusBadge.setTextColor(getColor(R.color.primary));
            }
            if (driveSyncStatusDetail != null) {
                driveSyncStatusDetail.setText(status.isEmpty()
                        ? getString(R.string.drive_sync_explainer) : status);
                driveSyncStatusDetail.setTextColor(getColor(R.color.text_secondary));
            }
            if (driveSyncStatus != null) {
                driveSyncStatus.setText(status.isEmpty()
                        ? getString(R.string.drive_sync_status_never) : status);
            }
        }
    }

    private void syncDriveNow() {
        if (!DrivePassword.hasPassword(this)) {
            askDrivePassword(true);
            return;
        }
        syncDriveNow(null);
    }

    /** Asks for the Drive password the first time, then continues. */
    private void askDrivePassword(final boolean forSync) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint(R.string.drive_password_hint);
        input.setTextSize(14f);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        TextView note = new TextView(this);
        note.setText(R.string.drive_password_note);
        note.setTextSize(12.5f);
        box.addView(note);
        box.addView(input);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.drive_password_title)
                .setView(box)
                .setPositiveButton(R.string.backup_encrypt_action, null)
                .setNegativeButton(R.string.drive_password_skip, null)
                .show();
        // Set the click listener here so a short password keeps the dialog open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String password = input.getText().toString();
                        if (password.trim().length() < 4) {
                            Toast.makeText(SettingsActivity.this,
                                    R.string.drive_password_too_short, Toast.LENGTH_LONG).show();
                            return;
                        }
                        dialog.dismiss();
                        char[] pass = password.toCharArray();
                        if (forSync) {
                            syncDriveNow(pass);
                        } else {
                            restoreDriveNow(pass);
                        }
                    }
                });
    }

    private void syncDriveNow(final char[] password) {
        if (driveStatusCard != null) {
            driveStatusCard.setBackgroundResource(R.drawable.status_info_bg);
        }
        if (driveSyncStatusBadge != null) {
            driveSyncStatusBadge.setText("⏳ Syncing with Google Drive...");
            driveSyncStatusBadge.setTextColor(getColor(R.color.primary));
        }
        if (driveSyncStatusDetail != null) {
            driveSyncStatusDetail.setText(R.string.drive_sync_uploading);
            driveSyncStatusDetail.setTextColor(getColor(R.color.text_secondary));
        }
        if (driveSyncStatus != null) {
            driveSyncStatus.setText(R.string.drive_sync_status_syncing);
        }
        if (driveSyncButton != null) {
            driveSyncButton.setEnabled(false);
            driveSyncButton.setAlpha(0.6f);
        }
        DriveSync.syncNow(this, new DriveSync.SyncCallback() {
            @Override
            public void onComplete(final boolean success, final String message) {
                if (driveSyncButton != null) {
                    driveSyncButton.setEnabled(true);
                    driveSyncButton.setAlpha(1.0f);
                }
                refreshDriveStatus();
                Toast.makeText(SettingsActivity.this,
                        success ? "✔ Google Drive Sync Complete!" : message,
                        Toast.LENGTH_LONG).show();
            }
        }, password);
    }

    private void restoreDriveNow() {
        restoreDriveNow(null);
    }

    private void restoreDriveNow(final char[] password) {
        if (!DrivePassword.hasPassword(this) && password == null) {
            askDrivePassword(false);
            return;
        }
        Dialogs.confirm(this,
                getString(R.string.drive_restore_confirm_title),
                getString(R.string.drive_restore_confirm_message),
                getString(R.string.settings_restore),
                new Runnable() {
                    @Override
                    public void run() {
                        if (driveStatusCard != null) {
                            driveStatusCard.setBackgroundResource(R.drawable.status_info_bg);
                        }
                        if (driveSyncStatusBadge != null) {
                            driveSyncStatusBadge.setText("⏳ Restoring Backup from Google Drive...");
                            driveSyncStatusBadge.setTextColor(getColor(R.color.primary));
                        }
                        if (driveSyncStatusDetail != null) {
                            driveSyncStatusDetail.setText("Downloading latest backup...");
                            driveSyncStatusDetail.setTextColor(getColor(R.color.text_secondary));
                        }
                        if (driveSyncStatus != null) {
                            driveSyncStatus.setText(R.string.drive_sync_status_restoring);
                        }
                        if (driveRestoreButton != null) {
                            driveRestoreButton.setEnabled(false);
                            driveRestoreButton.setAlpha(0.6f);
                        }
                        DriveSync.restoreNow(SettingsActivity.this, new DriveSync.RestoreCallback() {
                            @Override
                            public void onComplete(boolean success, String message) {
                                if (driveRestoreButton != null) {
                                    driveRestoreButton.setEnabled(true);
                                    driveRestoreButton.setAlpha(1.0f);
                                }
                                refreshDriveStatus();
                                refreshSnapshots();
                                Toast.makeText(SettingsActivity.this,
                                        success ? "✔ Restored Successfully from Google Drive!" : message,
                                        Toast.LENGTH_LONG).show();
                            }
                        }, password);
                    }
                });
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
        refreshReminderCheck();
    }

    /** Small health check: can a reminder actually appear here, and at the right time? */
    private void refreshReminderCheck() {
        if (reminderCheckStatus == null) {
            return;
        }
        boolean canNotify = Reminders.canPost(this);
        AlarmManager alarms = (AlarmManager) getSystemService(ALARM_SERVICE);
        boolean exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms == null
                || alarms.canScheduleExactAlarms();
        if (canNotify && exact) {
            reminderCheckStatus.setText(R.string.settings_reminder_check_ok);
            reminderCheckStatus.setTextColor(getColor(R.color.success));
        } else if (!canNotify && !exact) {
            reminderCheckStatus.setText(R.string.settings_reminder_check_blocked_both);
            reminderCheckStatus.setTextColor(getColor(R.color.danger));
        } else if (!canNotify) {
            reminderCheckStatus.setText(R.string.settings_reminder_check_blocked_notif);
            reminderCheckStatus.setTextColor(getColor(R.color.danger));
        } else {
            reminderCheckStatus.setText(R.string.settings_reminder_check_blocked_exact);
            reminderCheckStatus.setTextColor(getColor(R.color.danger));
        }
    }

    /** Opens the system screen for whichever part is blocked, like EventAlertsActivity does. */
    private void openReminderFix() {
        if (!Reminders.canPost(this)) {
            Intent notify = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            notify.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(notify);
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent exact = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            exact.setData(Uri.parse("package:" + getPackageName()));
            startActivity(exact);
            return;
        }
        Toast.makeText(this, R.string.settings_reminder_check_ok, Toast.LENGTH_SHORT).show();
    }

    /** Reuses the same test path as the scheduled-reminders panel. */
    private void sendTestReminder() {
        java.util.ArrayList<ScheduledCalls.Item> calls = ScheduledCalls.load(this);
        ScheduledCalls.Item test = new ScheduledCalls.Item(
                Store.newId(), "Test reminder", "This is a scheduled reminder",
                System.currentTimeMillis() + 8000, false);
        calls.add(0, test);
        ScheduledCalls.save(this, calls);
        Reminders.scheduleCall(this, test);
        Toast.makeText(this, R.string.settings_reminder_check_test_sent,
                Toast.LENGTH_LONG).show();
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
        if (currencyFormatState != null) {
            currencyFormatState.setText(Money.format(this, 15000));
        }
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

    private void pickCurrencyFormat() {
        String sym = Money.symbol(this);
        String[] options = new String[]{
                String.format(getString(R.string.currency_format_suffix), sym),
                String.format(getString(R.string.currency_format_prefix), sym)
        };
        int currentChoice = Money.isSuffix(this) ? 0 : 1;
        new AlertDialog.Builder(this)
                .setTitle(R.string.currency_format_pick_title)
                .setSingleChoiceItems(options, currentChoice, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Money.setPosition(SettingsActivity.this,
                                which == 0 ? Money.POSITION_SUFFIX : Money.POSITION_PREFIX);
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
                    public int onSave(String[] input) {
                        if (input[0].length() < 4) {
                            return wrong(R.string.vault_pin_too_short);
                        }
                        if (!input[0].equals(input[1])) {
                            return wrong(R.string.vault_pin_mismatch);
                        }
                        String question = preset[0] != null ? preset[0] : input[2].trim();
                        if (question.isEmpty() || input[3].trim().isEmpty()) {
                            return wrong(R.string.vault_question_needed);
                        }
                        int outcome = VaultLock.setup(SettingsActivity.this, input[0], question, input[3]);
                        if (outcome != VaultWork.OK) {
                            toast(outcome == VaultWork.BROKEN
                                    ? R.string.vault_broken : R.string.vault_pin_too_short);
                            return outcome;
                        }
                        Vault.unlock();
                        Widgets.refresh(SettingsActivity.this);
                        toast(R.string.vault_enabled);
                        return VaultWork.OK;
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
                    public int onSave(String[] input) {
                        int check = VaultLock.checkPassword(SettingsActivity.this, input[0]);
                        if (check != VaultWork.OK) {
                            toast(check == VaultWork.BROKEN
                                    ? R.string.vault_broken : R.string.vault_wrong_current);
                            return check;
                        }
                        int changed = VaultLock.changePassword(SettingsActivity.this, input[1]);
                        if (changed != VaultWork.OK) {
                            toast(changed == VaultWork.BROKEN
                                    ? R.string.vault_broken : R.string.vault_pin_too_short);
                            return changed;
                        }
                        toast(R.string.vault_pin_changed);
                        return VaultWork.OK;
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
                    public int onSave(String[] input) {
                        int check = VaultLock.checkPassword(SettingsActivity.this, input[0]);
                        if (check != VaultWork.OK) {
                            toast(check == VaultWork.BROKEN
                                    ? R.string.vault_broken : R.string.vault_wrong_current);
                            return check;
                        }
                        VaultLock.clear(SettingsActivity.this);
                        Widgets.refresh(SettingsActivity.this);
                        toast(R.string.vault_disabled);
                        return VaultWork.OK;
                    }
                });
    }

    private interface VaultSave {
        /** One of the VaultWork outcomes: OK closes the dialog, the others leave it open. */
        int onSave(String[] input);
    }

    private int wrong(int message) {
        toast(message);
        return VaultWork.WRONG;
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
                        VaultWork.run(new Callable<Integer>() {
                            @Override
                            public Integer call() {
                                return save.onSave(input);
                            }
                        }, new VaultWork.Done() {
                            @Override
                            public void onResult(int outcome) {
                                go.setEnabled(true);
                                if (isFinishing() || outcome != VaultWork.OK) {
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
            if (requestCode == REQ_EXPORT) {
                forgetExportPassword();
                pendingBackupJson = null;
            }
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            writeEncryptedBackup(uri);
        } else if (requestCode == REQ_EXPORT_ICS) {
            writeText(uri, Ics.export(Store.loadEvents(this)),
                    R.string.settings_ics_exported, R.string.settings_ics_failed);
        } else if (requestCode == REQ_IMPORT_ICS) {
            importIcs(uri);
        } else if (requestCode == REQ_IMPORT_BACKUP) {
            askRestore(uri);
        }
    }

    /** The password never leaves memory: the file holds the locked text and nothing else. */
    private void writeEncryptedBackup(Uri uri) {
        char[] password = exportPassword;
        exportPassword = null;
        String json = pendingBackupJson;
        pendingBackupJson = null;
        if (json == null) {
            json = Store.exportJson(this);
        }
        // The backup must stay inside the same limit that import and Drive sync use,
        // otherwise the app would save a file it can never open again on a phone.
        if (!BackupStore.fitsLimit(json)) {
            if (password != null) {
                java.util.Arrays.fill(password, '\0');
            }
            showBackupTooLarge(R.string.backup_too_large_export);
            return;
        }
        if (password == null) {
            writeText(uri, json, R.string.settings_exported, R.string.settings_export_failed);
            return;
        }
        String locked = null;
        try {
            locked = EncryptedBackup.encrypt(json, password);
        } catch (Exception e) {
            Warn.log("SettingsActivity.writeEncryptedBackup", e);
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
        if (locked == null) {
            Toast.makeText(this, R.string.backup_export_failed, Toast.LENGTH_LONG).show();
            return;
        }
        // Locking adds Base64 overhead, so check the locked text as well, not only the JSON.
        if (!BackupStore.fitsLimit(locked)) {
            showBackupTooLarge(R.string.backup_too_large_export);
            return;
        }
        writeText(uri, locked, R.string.settings_exported, R.string.settings_export_failed);
    }

    /** One clear message for a backup larger than BackupStore.MAX_BACKUP_BYTES. */
    private void showBackupTooLarge(int messageRes) {
        Toast.makeText(this,
                getString(messageRes, BackupStore.MAX_BACKUP_BYTES / (1024L * 1024L)),
                Toast.LENGTH_LONG).show();
    }

    private void forgetExportPassword() {
        if (exportPassword != null) {
            java.util.Arrays.fill(exportPassword, '\0');
            exportPassword = null;
        }
    }

    /**
     * Everything goes in one keystroke, so the last press has to be deliberate: the user types
     * the word. A snapshot is taken first, so the wipe is still recoverable from Settings.
     */
    private void confirmClearAll() {
        final EditText input = new EditText(this);
        input.setHint(R.string.settings_clear_word_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setTextSize(14f);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        TextView note = new TextView(this);
        note.setText(R.string.settings_clear_message);
        note.setTextSize(13f);
        box.addView(note);
        box.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_clear_title)
                .setView(box)
                .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String typed = input.getText().toString().trim();
                        if (!"DELETE".equalsIgnoreCase(typed)) {
                            Toast.makeText(SettingsActivity.this,
                                    R.string.settings_clear_word_wrong, Toast.LENGTH_LONG).show();
                            return;
                        }
                        Reminders.cancelAll(SettingsActivity.this);
                        Store.clearAll(SettingsActivity.this);
                        settingsName.setText(R.string.settings_default_name);
                        settingsName.setSelection(settingsName.getText().length());
                        refreshSnapshots();
                        Toast.makeText(SettingsActivity.this,
                                R.string.settings_cleared, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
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
        final String text;
        try {
            text = readFile(uri, MAX_BACKUP_BYTES);
        } catch (TooLargeException e) {
            showBackupTooLarge(R.string.backup_too_large_import);
            return;
        } catch (Exception e) {
            Warn.log("SettingsActivity.askRestore", e);
            Toast.makeText(this, getString(R.string.settings_restore_failed) + " — " + detail(e),
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (EncryptedBackup.isEncrypted(text)) {
            askBackupPassword(text);
            return;
        }
        if (!Store.isBackupJson(text)) {
            Toast.makeText(this, R.string.settings_restore_bad, Toast.LENGTH_SHORT).show();
            return;
        }
        confirmRestore(text);
    }

    /** A locked file needs the password it was written with; there is no other way in. */
    private void askBackupPassword(final String locked) {
        final EditText input = new EditText(this);
        input.setHint(R.string.backup_password_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setTextSize(14f);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);

        new AlertDialog.Builder(this)
                .setTitle(R.string.backup_import_title)
                .setView(box)
                .setPositiveButton(R.string.backup_import_action,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                char[] pass = input.getText().toString().toCharArray();
                                String json = null;
                                try {
                                    json = EncryptedBackup.decrypt(locked, pass);
                                } catch (Exception e) {
                                    Warn.log("SettingsActivity.askBackupPassword", e);
                                } finally {
                                    java.util.Arrays.fill(pass, '\0');
                                }
                                if (json == null || !Store.isBackupJson(json)) {
                                    Toast.makeText(SettingsActivity.this,
                                            R.string.backup_import_wrong_password,
                                            Toast.LENGTH_LONG).show();
                                    return;
                                }
                                confirmRestore(json);
                            }
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmRestore(final String json) {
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

    /** The picked file is bigger than the importer is allowed to read. */
    private static final class TooLargeException extends Exception {
        TooLargeException() {
            super("too large");
        }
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
                    throw new TooLargeException();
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
