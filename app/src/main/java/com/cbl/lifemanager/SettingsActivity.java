package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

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
                    name = "Friend";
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
                                settingsName.setText("Friend");
                                settingsName.setSelection(settingsName.getText().length());
                                refreshSnapshots();
                                Toast.makeText(SettingsActivity.this,
                                        R.string.settings_cleared, Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        });

        refreshSnapshots();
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
            Toast.makeText(this, failureMessage, Toast.LENGTH_SHORT).show();
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (Exception ignored) {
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
            Toast.makeText(this, R.string.settings_ics_import_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void askRestore(Uri uri) {
        final String json;
        try {
            json = readFile(uri, MAX_BACKUP_BYTES);
        } catch (Exception e) {
            Toast.makeText(this, R.string.settings_restore_failed, Toast.LENGTH_SHORT).show();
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
            snapshotsList.addView(row);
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
                } catch (Exception ignored) {
                }
            }
        }
    }
}
