package com.cbl.lifemanager;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.Locale;

public class AttachmentProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File file = resolve(uri);
        if (file == null) {
            return null;
        }
        MatrixCursor cursor = new MatrixCursor(new String[]{
                OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        cursor.addRow(new Object[]{file.getName(), file.length()});
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        File file = resolve(uri);
        if (file == null) {
            return null;
        }
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            String extension = name.substring(dot + 1).toLowerCase(Locale.ENGLISH);
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
            if (mime != null && !mime.isEmpty()) {
                return mime;
            }
        }
        return "application/octet-stream";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = resolve(uri);
        if (file == null || !file.exists()) {
            throw new FileNotFoundException(uri.toString());
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    private File resolve(Uri uri) {
        if (getContext() == null || uri == null) {
            return null;
        }
        List<String> segments = uri.getPathSegments();
        if (segments.size() == 1) {
            // Saved attachments, plus the throwaway files built for a share sheet.
            File attachments = new File(getContext().getFilesDir(), "attachments");
            File shared = new File(getContext().getCacheDir(), "share");
            File file = childOf(attachments, segments.get(0));
            return file != null ? file : childOf(shared, segments.get(0));
        }
        if (segments.size() == 3 && "documents".equals(segments.get(0))) {
            File root = new File(getContext().getFilesDir(), "documents");
            // "-" is the root folder itself, which also holds files that sit outside one.
            if ("-".equals(segments.get(1))) {
                return childOf(root, segments.get(2));
            }
            File folder = childOf(root, segments.get(1));
            return folder == null ? null : childOf(folder, segments.get(2));
        }
        return null;
    }

    /** A file that really exists directly inside {@code dir}; never a path escape. */
    private File childOf(File dir, String name) {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("..")) {
            return null;
        }
        File file = new File(dir, name);
        try {
            if (!file.getCanonicalFile().getParentFile().getCanonicalPath()
                    .equals(dir.getCanonicalPath())) {
                return null;
            }
        } catch (Exception failure) {
            Warn.log("AttachmentProvider.childOf", failure);
            return null;
        }
        return file.exists() ? file : null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
