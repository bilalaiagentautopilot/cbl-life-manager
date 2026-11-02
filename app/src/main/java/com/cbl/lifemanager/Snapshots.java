package com.cbl.lifemanager;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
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
 * Rolling local copies of the whole store, written in the same envelope as a manual export.
 *
 * Every save replaces one SharedPreferences string outright, so a single bad bulk write -
 * a failed restore, a botched import, a migration bug - destroys the only copy that exists.
 * These snapshots are the net under that.
 */
final class Snapshots {

    private static final String DIR = "cbl_snapshots";
    private static final String PREFIX = "snapshot-";
    private static final String SUFFIX = ".json";
    private static final int SLOTS = 5;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    /** Avoids touching the filesystem on every store read. */
    private static String checkedFor;

    private Snapshots() {
    }

    static File dir(Context context) {
        return new File(context.getFilesDir(), DIR);
    }

    /** Takes today's snapshot if nothing has been captured for today yet. */
    static void maybeDaily(Context context) {
        String today = Dates.today();
        if (today.equals(checkedFor)) {
            return;
        }
        checkedFor = today;
        for (File file : list(context)) {
            if (file.getName().startsWith(PREFIX + today)) {
                return;
            }
        }
        write(context, PREFIX + today + SUFFIX);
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
        // Names cannot be compared directly: "snapshot-2026-10-31.json" sorts above
        // "snapshot-2026-10-31-115045.json" even though it is the older of the two.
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
            return false;
        }
    }

    private static void write(Context context, String fileName) {
        String json;
        try {
            json = Store.exportJson(context);
        } catch (RuntimeException e) {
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
            return;
        }
        try {
            FileOutputStream out = new FileOutputStream(target);
            try {
                out.write(json.getBytes(UTF8));
            } finally {
                out.close();
            }
        } catch (IOException e) {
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
        byte[] buf = new byte[(int) file.length()];
        FileInputStream in = new FileInputStream(file);
        try {
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) {
                    break;
                }
                off += n;
            }
            return new String(buf, 0, off, UTF8);
        } finally {
            in.close();
        }
    }
}
