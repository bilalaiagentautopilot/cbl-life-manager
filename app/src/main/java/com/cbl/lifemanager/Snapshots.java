package com.cbl.lifemanager;

import android.content.Context;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Rolling local copies of the whole store, written via AtomicFile to guarantee zero
 * file corruption even on unexpected app kill or power loss.
 */
final class Snapshots {

    private static final String DIR = "cbl_snapshots";
    private static final String PREFIX = "snapshot-";
    private static final String SUFFIX = ".json";
    private static final int SLOTS = 5;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private static final java.util.concurrent.ExecutorService SNAPSHOT_EXEC =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    /** Avoids touching the filesystem on every store read. */
    private static volatile String checkedFor;

    private Snapshots() {
    }

    static File dir(Context context) {
        return new File(context.getFilesDir(), DIR);
    }

    /** Takes today's snapshot if nothing has been captured for today yet (runs off UI thread). */
    static void maybeDaily(final Context context) {
        final String today = Dates.today();
        if (today.equals(checkedFor)) {
            return;
        }
        checkedFor = today;
        final Context app = context.getApplicationContext();
        SNAPSHOT_EXEC.execute(new Runnable() {
            @Override
            public void run() {
                for (File file : list(app)) {
                    if (file.getName().startsWith(PREFIX + today)) {
                        DriveSync.maybeAutoSync(app);
                        return;
                    }
                }
                write(app, PREFIX + today + SUFFIX);
                DriveSync.maybeAutoSync(app);
            }
        });
    }

    /**
     * Captures the current state ahead of an operation that replaces or erases data
     * wholesale. Named by time as well as date so it gets its own slot.
     */
    static void beforeBulkChange(Context context) {
        String stamp = new SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.ENGLISH)
                .format(new Date());
        checkedFor = Dates.today();
        write(context, PREFIX + stamp + SUFFIX);
    }

    /** Newest first. */
    static List<File> list(Context context) {
        List<File> out = new ArrayList<>();
        File[] files = dir(context).listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().startsWith(PREFIX)
                        && file.getName().endsWith(SUFFIX)) {
                    out.add(file);
                }
            }
        }
        Collections.sort(out, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                long delta = b.lastModified() - a.lastModified();
                if (delta != 0) {
                    return delta < 0 ? -1 : 1;
                }
                return b.getName().compareTo(a.getName());
            }
        });
        return out;
    }

    static String label(File file) {
        String name = file.getName()
                .substring(PREFIX.length(), file.getName().length() - SUFFIX.length());
        if (name.length() != 10 && name.length() != 17) {
            return name;
        }
        return Dates.shortDate(name.substring(0, 10)) + " · " + Dates.time(file.lastModified());
    }

    /** Newest snapshot as a one-line label, or "" when the phone keeps none. */
    static String newestLabel(Context context) {
        List<File> files = list(context);
        return files.isEmpty() ? "" : label(files.get(0));
    }

    static String sizeInKb(File file) {
        return String.valueOf((file.length() + 1023) / 1024);
    }

    static boolean restore(Context context, File file) {
        try {
            return Store.importJson(context, read(file));
        } catch (IOException e) {
            Warn.log("Snapshots.restore", e);
            return false;
        }
    }

    private static void write(Context context, String fileName) {
        String json;
        try {
            json = Store.exportJson(context);
        } catch (RuntimeException e) {
            Warn.log("Snapshots.write.export", e);
            return;
        }
        if (isEmptyStore(json)) {
            return;
        }
        File target = new File(dir(context), fileName);
        List<File> existing = list(context);
        if (!existing.isEmpty()) {
            try {
                if (json.equals(read(existing.get(0)))) {
                    return;
                }
            } catch (IOException e) {
                // Fall through and write rather than skip a snapshot we cannot compare.
            }
        }
        File dir = dir(context);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            Warn.log("Snapshots.write", new java.io.IOException("cannot create " + dir));
            return;
        }

        AtomicFile atomicFile = new AtomicFile(target);
        FileOutputStream out = null;
        try {
            out = atomicFile.startWrite();
            out.write(json.getBytes(UTF8));
            atomicFile.finishWrite(out);
        } catch (IOException e) {
            if (out != null) {
                atomicFile.failWrite(out);
            }
            Warn.log("Snapshots.write " + fileName, e);
            return;
        }

        existing = list(context);
        for (int i = SLOTS; i < existing.size(); i++) {
            existing.get(i).delete();
        }
    }

    private static boolean isEmptyStore(String json) {
        try {
            JSONObject root = new JSONObject(json);
            String[] arrays = {"tasks", "notes", "events", "habits", "workItems",
                    "lifetimeGoals", "khata", "categories"};
            for (String field : arrays) {
                JSONArray value = root.optJSONArray(field);
                if (value != null && value.length() > 0) {
                    return false;
                }
            }
            JSONObject profile = root.optJSONObject("myProfile");
            return profile == null || profile.length() == 0;
        } catch (org.json.JSONException e) {
            return true;
        }
    }

    private static String read(File file) throws IOException {
        AtomicFile atomicFile = new AtomicFile(file);
        byte[] buf = atomicFile.readFully();
        return new String(buf, UTF8);
    }
}
