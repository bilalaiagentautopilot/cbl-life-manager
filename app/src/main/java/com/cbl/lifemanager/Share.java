package com.cbl.lifemanager;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Hands a file to another app. Everything goes through cache/share and the files
 * ContentProvider, because a raw file:// uri is refused by every receiver since Nougat.
 */
final class Share {
    private Share() {
    }

    static Uri stage(Context context, File source, String name) {
        File target = staged(context, name);
        if (target == null) {
            return null;
        }
        FileInputStream input = null;
        OutputStream output = null;
        try {
            input = new FileInputStream(source);
            output = new FileOutputStream(target);
            byte[] chunk = new byte[8192];
            int read;
            while ((read = input.read(chunk)) != -1) {
                output.write(chunk, 0, read);
            }
            output.flush();
            return uri(context, name);
        } catch (Exception e) {
            Warn.log("Share.copy", e);
            return null;
        } finally {
            close(input);
            close(output);
        }
    }

    static Uri stage(Context context, String name, byte[] bytes) {
        File target = staged(context, name);
        if (target == null) {
            return null;
        }
        OutputStream output = null;
        try {
            output = new FileOutputStream(target);
            output.write(bytes);
            output.flush();
            return uri(context, name);
        } catch (Exception e) {
            Warn.log("Share.stage", e);
            return null;
        } finally {
            close(output);
        }
    }

    /** @return false when nothing on the phone accepts this file type. */
    static boolean send(Activity activity, Uri uri, String mime, String subject, String title) {
        if (uri == null) {
            return false;
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(mime);
        send.putExtra(Intent.EXTRA_STREAM, uri);
        if (subject != null) {
            send.putExtra(Intent.EXTRA_SUBJECT, subject);
        }
        send.setClipData(ClipData.newRawUri(title, uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivity(Intent.createChooser(send, title));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static File staged(Context context, String name) {
        File dir = new File(context.getCacheDir(), "share");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            return null;
        }
        return new File(dir, name);
    }

    private static Uri uri(Context context, String name) {
        return Uri.parse("content://" + context.getPackageName() + ".files/" + name);
    }

    private static void close(java.io.Closeable value) {
        if (value != null) {
            try {
                value.close();
            } catch (Exception failure) {
                Warn.log("Share.close", failure);
            }
        }
    }
}
