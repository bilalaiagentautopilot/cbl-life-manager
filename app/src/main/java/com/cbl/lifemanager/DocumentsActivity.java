package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

/**
 * Files kept inside the app: one folder level, copied in so the document survives the
 * picker's permission expiring. The folder on disk is the only source of truth.
 */
public class DocumentsActivity extends Activity {
    public static final String EXTRA_FOLDER = "extra_folder";
    public static final String EXTRA_FILE = "extra_file";

    private static final int REQ_ADD = 501;
    private static final long MAX_BYTES = 60L * 1024L * 1024L;

    private LinearLayout docsList;
    private TextView folderPath;
    private String currentFolder = "";

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_documents);

        docsList = findViewById(R.id.docsList);
        folderPath = findViewById(R.id.folderPath);
        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.documents_title);
        subtitle.setText(R.string.documents_subtitle);
        findViewById(R.id.profileButton).setVisibility(View.GONE);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                upOrFinish();
            }
        });
        findViewById(R.id.addFile).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickFile();
            }
        });
        findViewById(R.id.addFolder).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                newFolder();
            }
        });

        String folder = getIntent().getStringExtra(EXTRA_FOLDER);
        currentFolder = folder == null ? "" : folder;
        render();

        String wanted = getIntent().getStringExtra(EXTRA_FILE);
        if (wanted != null) {
            File file = new File(currentDir(), wanted);
            if (file.isFile()) {
                open(file);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    public void onBackPressed() {
        upOrFinish();
    }

    private void upOrFinish() {
        if (currentFolder.isEmpty()) {
            finish();
            return;
        }
        currentFolder = "";
        render();
    }

    private File root() {
        return new File(getFilesDir(), "documents");
    }

    private File currentDir() {
        return currentFolder.isEmpty() ? root() : new File(root(), currentFolder);
    }

    // ------------------------------------------------------------------ render

    private void render() {
        docsList.removeAllViews();
        File dir = currentDir();
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        folderPath.setText(currentFolder.isEmpty()
                ? getString(R.string.documents_all) : currentFolder);

        int shown = 0;
        File[] children = dir.listFiles();
        ArrayList<File> folders = new ArrayList<>();
        ArrayList<File> files = new ArrayList<>();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory()) {
                    folders.add(child);
                } else {
                    files.add(child);
                }
            }
        }
        sortFolders(folders);
        sortFiles(files);

        if (currentFolder.isEmpty()) {
            for (File folder : folders) {
                docsList.addView(folderRow(folder));
                shown++;
            }
        }
        if (currentFolder.isEmpty() && !folders.isEmpty() && !files.isEmpty()) {
            docsList.addView(sectionLabel(getString(R.string.documents_unfiled)));
        }
        for (File file : files) {
            docsList.addView(fileRow(file));
            shown++;
        }

        if (shown == 0) {
            TextView hint = new TextView(this);
            hint.setText(currentFolder.isEmpty()
                    ? getString(R.string.documents_empty)
                    : getString(R.string.documents_empty_folder));
            hint.setTextColor(getColor(R.color.text_tertiary));
            hint.setTextSize(12.5f);
            hint.setGravity(Gravity.CENTER);
            hint.setLineSpacing(dp(3), 1f);
            hint.setPadding(dp(10), dp(30), dp(10), dp(10));
            docsList.addView(hint);
        }
    }

    private TextView sectionLabel(String text) {
        TextView header = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(18);
        params.bottomMargin = dp(2);
        params.leftMargin = dp(4);
        header.setLayoutParams(params);
        header.setText(text);
        header.setTextColor(getColor(R.color.primary));
        header.setTextSize(11f);
        header.setTypeface(null, Typeface.BOLD);
        header.setLetterSpacing(0.08f);
        return header;
    }

    private void sortFolders(ArrayList<File> folders) {
        Collections.sort(folders, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
    }

    private void sortFiles(ArrayList<File> files) {
        Collections.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                long delta = b.lastModified() - a.lastModified();
                if (delta != 0) {
                    return delta < 0 ? -1 : 1;
                }
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
    }

    private View folderRow(final File folder) {
        LinearLayout row = baseRow();
        row.addView(icon(R.drawable.ic_notes));

        LinearLayout column = column();
        TextView name = title(folder.getName());
        column.addView(name);
        int count = fileCount(folder);
        TextView meta = subtitle(count == 1
                ? getString(R.string.documents_file_count_one)
                : getString(R.string.documents_file_count, count));
        column.addView(meta);
        row.addView(column);
        row.addView(chevron());

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentFolder = folder.getName();
                render();
            }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                new AlertDialog.Builder(DocumentsActivity.this)
                        .setTitle(folder.getName())
                        .setItems(new String[]{getString(R.string.documents_rename),
                                getString(R.string.delete)},
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        if (which == 0) {
                                            rename(folder);
                                        } else {
                                            confirmDelete(folder, true);
                                        }
                                    }
                                })
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                return true;
            }
        });
        return row;
    }

    private View fileRow(final File file) {
        LinearLayout row = baseRow();
        row.addView(icon(iconFor(file)));

        LinearLayout column = column();
        column.addView(title(file.getName()));
        column.addView(subtitle(sizeText(file.length()) + " · "
                + Dates.shortDate(Dates.key(new java.util.Date(file.lastModified())))));
        row.addView(column);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(file);
            }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                new AlertDialog.Builder(DocumentsActivity.this)
                        .setTitle(file.getName())
                        .setItems(new String[]{getString(R.string.documents_rename),
                                getString(R.string.documents_move),
                                getString(R.string.delete)},
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        if (which == 0) {
                                            rename(file);
                                        } else if (which == 1) {
                                            move(file);
                                        } else {
                                            confirmDelete(file, false);
                                        }
                                    }
                                })
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                return true;
            }
        });
        return row;
    }

    private LinearLayout baseRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.row_card_bg);
        row.setPadding(dp(12), dp(11), dp(12), dp(11));
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(8);
        row.setLayoutParams(params);
        return row;
    }

    private ImageView icon(int res) {
        ImageView view = new ImageView(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        view.setBackgroundResource(R.drawable.profile_bg);
        view.setPadding(dp(8), dp(8), dp(8), dp(8));
        view.setImageResource(res);
        view.setColorFilter(getColor(R.color.primary));
        return view;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        params.leftMargin = dp(12);
        column.setLayoutParams(params);
        return column;
    }

    private TextView title(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(getColor(R.color.text));
        view.setTextSize(13.5f);
        view.setTypeface(null, Typeface.BOLD);
        view.setMaxLines(1);
        view.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        return view;
    }

    private TextView subtitle(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(getColor(R.color.text_secondary));
        view.setTextSize(12f);
        view.setPadding(0, dp(2), 0, 0);
        return view;
    }

    private TextView chevron() {
        TextView view = new TextView(this);
        view.setText("›");
        view.setTextColor(getColor(R.color.primary));
        view.setTextSize(20f);
        return view;
    }

    private int fileCount(File folder) {
        File[] children = folder.listFiles();
        if (children == null) {
            return 0;
        }
        int count = 0;
        for (File child : children) {
            if (child.isFile()) {
                count++;
            }
        }
        return count;
    }

    private int iconFor(File file) {
        String mime = mimeOf(file.getName());
        if (mime.startsWith("image/")) {
            return R.drawable.ic_attachment_image;
        }
        if (mime.startsWith("audio/") || mime.startsWith("video/")) {
            return R.drawable.ic_attachment_voice;
        }
        return R.drawable.ic_attachment_file;
    }

    private String mimeOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            String mime = MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(name.substring(dot + 1).toLowerCase(Locale.ENGLISH));
            if (mime != null && !mime.isEmpty()) {
                return mime;
            }
        }
        return "application/octet-stream";
    }

    private String sizeText(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024L) {
            return Math.max(1, Math.round(bytes / 1024f)) + " KB";
        }
        return String.format(Locale.ENGLISH, "%.1f MB", bytes / (1024f * 1024f));
    }

    // ------------------------------------------------------------------- files

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_ADD);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_ADD || resultCode != RESULT_OK || data == null
                || data.getData() == null) {
            return;
        }
        importFile(data.getData());
    }

    private void importFile(Uri uri) {
        File dir = currentDir();
        if (!dir.isDirectory() && !dir.mkdirs()) {
            Toast.makeText(this, R.string.documents_import_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        File target = unique(dir, safeName(displayName(uri)));
        InputStream input = null;
        OutputStream output = null;
        try {
            input = getContentResolver().openInputStream(uri);
            if (input == null) {
                throw new IOException("no stream");
            }
            output = new FileOutputStream(target);
            byte[] chunk = new byte[8192];
            long total = 0;
            int read;
            while ((read = input.read(chunk)) != -1) {
                total += read;
                if (total > MAX_BYTES) {
                    throw new IOException("too large");
                }
                output.write(chunk, 0, read);
            }
            output.flush();
            Toast.makeText(this, getString(R.string.documents_imported, target.getName()),
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            target.delete();
            Toast.makeText(this, R.string.documents_import_failed, Toast.LENGTH_SHORT).show();
        } finally {
            close(input);
            close(output);
        }
        render();
    }

    private String displayName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME},
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null && !name.trim().isEmpty()) {
                    return name;
                }
            }
        } catch (Exception failure) {
            Warn.log("DocumentsActivity.displayName", failure);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return "document";
    }

    private String safeName(String name) {
        String clean = name.replace('/', '_').replace('\\', '_').trim();
        return clean.isEmpty() || clean.contains("..") ? "document" : clean;
    }

    private File unique(File dir, String name) {
        File target = new File(dir, name);
        if (!target.exists()) {
            return target;
        }
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";
        for (int i = 2; i < 500; i++) {
            target = new File(dir, base + " (" + i + ")" + extension);
            if (!target.exists()) {
                return target;
            }
        }
        return new File(dir, base + "-" + System.currentTimeMillis() + extension);
    }

    private void open(File file) {
        Uri uri = new Uri.Builder().scheme("content")
                .authority(getPackageName() + ".files")
                .appendPath("documents")
                .appendPath(currentFolder.isEmpty() ? "-" : currentFolder)
                .appendPath(file.getName())
                .build();
        Intent view = new Intent(Intent.ACTION_VIEW);
        view.setDataAndType(uri, mimeOf(file.getName()));
        view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(view);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.attachments_no_viewer, Toast.LENGTH_SHORT).show();
        }
    }

    private void newFolder() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setHint(R.string.documents_folder_hint);
        new AlertDialog.Builder(this)
                .setTitle(R.string.documents_folder_new)
                .setView(input)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.add, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = safeName(input.getText().toString());
                        if (TextUtils.isEmpty(input.getText().toString().trim())) {
                            return;
                        }
                        File dir = new File(root(), name);
                        if (dir.exists()) {
                            Toast.makeText(DocumentsActivity.this,
                                    R.string.documents_folder_exists, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        dir.mkdirs();
                        render();
                    }
                })
                .show();
    }

    private void rename(final File file) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(file.getName());
        input.setSelection(input.getText().length());
        new AlertDialog.Builder(this)
                .setTitle(R.string.documents_rename)
                .setView(input)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.documents_rename,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                String name = safeName(input.getText().toString());
                                if (TextUtils.isEmpty(input.getText().toString().trim())) {
                                    Toast.makeText(DocumentsActivity.this,
                                            R.string.documents_need_name, Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                File target = new File(file.getParentFile(), name);
                                if (!target.exists()) {
                                    file.renameTo(target);
                                }
                                render();
                            }
                        })
                .show();
    }

    private void move(final File file) {
        File[] children = root().listFiles();
        final ArrayList<String> names = new ArrayList<>();
        names.add(getString(R.string.documents_move_none));
        if (children != null) {
            ArrayList<File> folders = new ArrayList<>();
            for (File child : children) {
                if (child.isDirectory()) {
                    folders.add(child);
                }
            }
            sortFolders(folders);
            for (File folder : folders) {
                names.add(folder.getName());
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.documents_move)
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        File dir = which == 0 ? root() : new File(root(), names.get(which));
                        dir.mkdirs();
                        file.renameTo(unique(dir, file.getName()));
                        if (!currentFolder.isEmpty() && !file.exists()) {
                            currentFolder = "";
                        }
                        render();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmDelete(final File target, final boolean folder) {
        String message = folder
                ? getString(R.string.documents_delete_folder)
                : sizeText(target.length());
        Dialogs.confirm(this, getString(R.string.documents_delete_title, target.getName()),
                message, getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        deleteRecursive(target);
                        Toast.makeText(DocumentsActivity.this, R.string.documents_deleted,
                                Toast.LENGTH_SHORT).show();
                        render();
                    }
                });
    }

    private void deleteRecursive(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        file.delete();
    }

    private void close(java.io.Closeable stream) {
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException failure) {
                Warn.log("DocumentsActivity.close", failure);
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
