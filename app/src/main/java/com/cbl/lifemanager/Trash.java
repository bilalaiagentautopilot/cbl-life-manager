package com.cbl.lifemanager;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Deleted tasks, notes, khata entries and expiries wait here for 30 days, then go for good.
 * The list is encrypted with the same vault cipher the live records use.
 */
final class Trash {
    static final String TYPE_TASK = "task";
    static final String TYPE_NOTE = "note";
    static final String TYPE_KHATA = "khata";
    static final String TYPE_EXPIRY = "expiry";
    static final String TYPE_EXPENSE = "expense";

    static final int KEEP_DAYS = 30;

    private static final long DAY_MS = 24L * 60L * 60L * 1000L;
    private static final String KEY = "trash_v1";
    /** Ids deleted on this phone. A sync must not bring them back from another device. */
    private static final String KEY_TOMB = "tombstones_v1";
    private static final long TOMB_DAYS = 180L;

    private Trash() {
    }

    static final class Item {
        final String type;
        final long deletedAt;
        final JSONObject data;

        Item(String type, long deletedAt, JSONObject data) {
            this.type = type;
            this.deletedAt = deletedAt;
            this.data = data;
        }

        String id() {
            return data.optString("id", "");
        }

        /** Whole days left before this row is dropped, never below zero. */
        int daysLeft() {
            long age = System.currentTimeMillis() - deletedAt;
            int used = (int) (Math.max(age, 0L) / DAY_MS);
            return Math.max(KEEP_DAYS - used, 0);
        }
    }

    static void addTask(Context context, Task task) {
        if (task != null) {
            put(context, TYPE_TASK, Store.taskJson(task));
        }
    }

    static void addNote(Context context, Note note) {
        if (note == null) {
            return;
        }
        try {
            put(context, TYPE_NOTE, Store.noteJson(note));
        } catch (JSONException failure) {
            Warn.log("Trash.addNote", failure);
        }
    }

    static void addKhata(Context context, KhataEntry entry) {
        if (entry != null) {
            put(context, TYPE_KHATA, entry.toJson());
        }
    }

    static void addExpiry(Context context, Expiry expiry) {
        if (expiry != null) {
            put(context, TYPE_EXPIRY, expiry.toJson());
        }
    }

    static void addExpense(Context context, Expense expense) {
        if (expense != null) {
            put(context, TYPE_EXPENSE, expense.toJson());
        }
    }

    /** True when this record was deleted here and must stay gone through a restore. */
    static boolean isDeleted(Context context, String id) {
        if (id == null || id.isEmpty()) {
            return false;
        }
        return readTombstones(context).optLong(id, 0L) > 0L;
    }

    private static void markDeleted(Context context, String id) {
        if (id == null || id.isEmpty()) {
            return;
        }
        try {
            JSONObject tombs = readTombstones(context);
            tombs.put(id, System.currentTimeMillis());
            purgeTombstones(tombs);
            Store.prefs(context).edit()
                    .putString(KEY_TOMB, VaultCrypto.encrypt(context, tombs.toString()))
                    .apply();
        } catch (JSONException failure) {
            Warn.log("Trash.markDeleted", failure);
        }
    }

    static void clearDeleted(Context context, String id) {
        if (id == null || id.isEmpty()) {
            return;
        }
        try {
            JSONObject tombs = readTombstones(context);
            if (!tombs.has(id)) {
                return;
            }
            tombs.remove(id);
            Store.prefs(context).edit()
                    .putString(KEY_TOMB, VaultCrypto.encrypt(context, tombs.toString()))
                    .apply();
        } catch (RuntimeException failure) {
            Warn.log("Trash.clearDeleted", failure);
        }
    }

    private static JSONObject readTombstones(Context context) {
        try {
            String raw = Store.prefs(context).getString(KEY_TOMB, "{}");
            return new JSONObject(VaultCrypto.decrypt(context, raw));
        } catch (JSONException failure) {
            Warn.log("Trash.readTombstones", failure);
        } catch (RuntimeException failure) {
            Warn.log("Trash.readTombstones", failure);
        }
        return new JSONObject();
    }

    /** Six months is longer than any real sync gap, so old entries never pile up. */
    private static void purgeTombstones(JSONObject tombs) {
        long cutoff = System.currentTimeMillis() - TOMB_DAYS * DAY_MS;
        java.util.ArrayList<String> stale = new java.util.ArrayList<>();
        java.util.Iterator<String> keys = tombs.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (tombs.optLong(key, 0L) < cutoff) {
                stale.add(key);
            }
        }
        for (String key : stale) {
            tombs.remove(key);
        }
    }

    /** Reads the bin, dropping anything older than the 30 days on the way. */
    static ArrayList<Item> load(Context context) {
        ArrayList<Item> items = read(context);
        long now = System.currentTimeMillis();
        ArrayList<Item> kept = new ArrayList<>();
        for (Item item : items) {
            if (now - item.deletedAt <= KEEP_DAYS * DAY_MS) {
                kept.add(item);
            }
        }
        if (kept.size() != items.size()) {
            write(context, kept);
        }
        return kept;
    }

    /** Puts one record back where it lived and re-arms its reminder. */
    static boolean restore(Context context, Item item) {
        if (item == null) {
            return false;
        }
        String id = item.id();
        clearDeleted(context, id);
        if (TYPE_TASK.equals(item.type)) {
            ArrayList<Task> tasks = Store.loadTasks(context);
            for (Task task : tasks) {
                if (task.id.equals(id)) {
                    remove(context, item);
                    return true;
                }
            }
            Task task = Store.parseTaskJson(item.data);
            tasks.add(task);
            Store.saveTasks(context, tasks);
            if (!task.done) {
                Reminders.scheduleTask(context, task);
            }
        } else if (TYPE_NOTE.equals(item.type)) {
            ArrayList<Note> notes = Store.loadNotes(context);
            for (Note note : notes) {
                if (note.id.equals(id)) {
                    remove(context, item);
                    return true;
                }
            }
            notes.add(Store.parseNoteJson(item.data));
            Store.saveNotes(context, notes);
        } else if (TYPE_KHATA.equals(item.type)) {
            ArrayList<KhataEntry> entries = Store.loadKhata(context);
            for (KhataEntry entry : entries) {
                if (entry.id.equals(id)) {
                    remove(context, item);
                    return true;
                }
            }
            entries.add(KhataEntry.fromJson(item.data));
            Store.saveKhata(context, entries);
            KhataDue.schedule(context);
        } else if (TYPE_EXPIRY.equals(item.type)) {
            ArrayList<Expiry> expiries = Store.loadExpiries(context);
            for (Expiry expiry : expiries) {
                if (expiry.id.equals(id)) {
                    remove(context, item);
                    return true;
                }
            }
            Expiry restored = Expiry.fromJson(item.data);
            expiries.add(restored);
            Store.saveExpiries(context, expiries);
            Reminders.scheduleExpiry(context, restored);
        } else if (TYPE_EXPENSE.equals(item.type)) {
            ArrayList<Expense> items = Expenses.load(context);
            for (Expense expense : items) {
                if (expense.id.equals(id)) {
                    remove(context, item);
                    return true;
                }
            }
            Expense restored = Expense.fromJson(item.data);
            if (restored != null) {
                items.add(restored);
                Expenses.save(context, items);
            }
        } else {
            return false;
        }
        remove(context, item);
        return true;
    }

    /** Drops one row without restoring it. */
    static void deleteForever(Context context, Item item) {
        if (item != null) {
            remove(context, item);
        }
    }

    /** Wipes the whole bin. */
    static void empty(Context context) {
        Store.prefs(context).edit().remove(KEY).apply();
    }

    /** The line at the top of a row: what the record was called. */
    static String title(Context context, Item item) {
        if (TYPE_TASK.equals(item.type)) {
            return item.data.optString("text", "");
        }
        if (TYPE_NOTE.equals(item.type)) {
            String text = item.data.optString("text", "").trim();
            int newline = text.indexOf('\n');
            return newline > 0 ? text.substring(0, newline) : text;
        }
        if (TYPE_KHATA.equals(item.type)) {
            KhataEntry entry = KhataEntry.fromJson(item.data);
            return (entry.person + " · " + entry.kindLabel()).trim();
        }
        if (TYPE_EXPENSE.equals(item.type)) {
            String note = item.data.optString("note", "").trim();
            return note.isEmpty() ? item.data.optString("category", "") : note;
        }
        return item.data.optString("name", "");
    }

    static int typeLabel(Item item) {
        if (TYPE_TASK.equals(item.type)) {
            return R.string.trash_type_task;
        }
        if (TYPE_NOTE.equals(item.type)) {
            return R.string.trash_type_note;
        }
        if (TYPE_KHATA.equals(item.type)) {
            return R.string.trash_type_khata;
        }
        if (TYPE_EXPENSE.equals(item.type)) {
            return R.string.trash_type_expense;
        }
        return R.string.trash_type_expiry;
    }

    private static void put(Context context, String type, JSONObject data) {
        if (data == null) {
            return;
        }
        String id = data.optString("id", "");
        ArrayList<Item> items = load(context);
        for (int i = items.size() - 1; i >= 0; i--) {
            Item old = items.get(i);
            if (old.type.equals(type) && old.id().equals(id)) {
                items.remove(i);
            }
        }
        items.add(0, new Item(type, System.currentTimeMillis(), data));
        write(context, items);
        markDeleted(context, id);
    }

    private static void remove(Context context, Item item) {
        ArrayList<Item> items = load(context);
        for (int i = items.size() - 1; i >= 0; i--) {
            Item old = items.get(i);
            if (old.type.equals(item.type) && old.id().equals(item.id())) {
                items.remove(i);
            }
        }
        write(context, items);
    }

    private static ArrayList<Item> read(Context context) {
        ArrayList<Item> items = new ArrayList<>();
        try {
            String raw = Store.prefs(context).getString(KEY, "[]");
            JSONArray array = new JSONArray(VaultCrypto.decrypt(context, raw));
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.optJSONObject(i);
                JSONObject data = row == null ? null : row.optJSONObject("data");
                if (data != null) {
                    items.add(new Item(row.optString("type", ""), row.optLong("at", 0L), data));
                }
            }
        } catch (JSONException failure) {
            Warn.log("Trash.read", failure);
        } catch (RuntimeException failure) {
            Warn.log("Trash.read", failure);
        }
        return items;
    }

    private static void write(Context context, ArrayList<Item> items) {
        JSONArray array = new JSONArray();
        for (Item item : items) {
            JSONObject row = new JSONObject();
            try {
                row.put("type", item.type);
                row.put("at", item.deletedAt);
                row.put("data", item.data);
            } catch (JSONException failure) {
                Warn.log("Trash.write", failure);
            }
            array.put(row);
        }
        Store.prefs(context).edit()
                .putString(KEY, VaultCrypto.encrypt(context, array.toString()))
                .apply();
    }
}
