package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

import java.io.File;
import java.util.Locale;

final class Attachments {
    static final String AUTHORITY = "com.cbl.lifemanager.files";

    private Attachments() {
    }

    static Uri uriFor(Attachment attachment) {
        String name = new File(attachment.path).getName();
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath("attachment")
                .appendPath(name)
                .build();
    }

    static String mimeFor(Attachment attachment) {
        if (attachment.mime != null && !attachment.mime.isEmpty()) {
            return attachment.mime;
        }
        String name = new File(attachment.path).getName();
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            String extension = name.substring(dot + 1).toLowerCase(Locale.ENGLISH);
            String type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
            if (type != null && !type.isEmpty()) {
                return type;
            }
        }
        return "application/octet-stream";
    }

    static void open(Activity activity, Attachment attachment) {
        if (attachment == null || attachment.path == null || attachment.path.isEmpty()) {
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uriFor(attachment), mimeFor(attachment));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(activity, "Is file ko kholnay wali app nahi mili",
                    Toast.LENGTH_SHORT).show();
        }
    }

    static String typeLabel(Attachment attachment) {
        if (attachment.isImage()) {
            return "Photo";
        }
        if (attachment.isAudio()) {
            return "Voice";
        }
        return "File";
    }

    static String sizeLabel(long bytes) {
        if (bytes <= 0) {
            return "";
        }
        if (bytes >= 1024 * 1024) {
            return String.format(Locale.ENGLISH, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return Math.max(1, bytes / 1024) + " KB";
    }
}
