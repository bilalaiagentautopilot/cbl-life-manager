package com.cbl.lifemanager;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

final class Store {
    static final String PREFS = "cbl_store";
    static final String KEY_TASKS = "tasks_v2";
    static final String KEY_NOTES = "notes_v2";
    static final String KEY_EVENTS = "events_v2";
    static final String KEY_HABITS = "habits_v2";
    static final String KEY_HABIT_CHECKS = "habit_checks_v2";
    static final String KEY_HABIT_MISSED = "habit_missed_v2";
    static final String KEY_CATEGORIES = "categories_v3";
    static final String KEY_WORK = "work_items_v3";
    static final String KEY_PROFILE_NAME = "profile_name";
    static final String KEY_SEARCH_RECENT = "search_recent";
    static final String KEY_MY_PROFILE = "myself_profile_v1";
    static final String KEY_ACCOUNT = "google_account_v1";
    static final String KEY_KHATA = "khata_v1";
    static final String KEY_DOC_FAVS = "docs_fav_v1";
    static final String KEY_EXPIRIES = "expiry_v1";
    static final String KEY_RESCUE = "family_v1";
    static final String KEY_LETTERS = "letters_v1";
    static final String KEY_MEDICAL = "medical_card_v1";
    static final String KEY_BLACK_DAYS = "black_days_v1";
    static final String KEY_VOICE_NOTES = "cbl_voice_notes_v1";
    static final String KEY_AVATAR_PATH = "cbl_avatar_path_v1";
    static final String KEY_AUTH_COMPLETED = "auth_completed_v2";
    static final String KEY_GUEST_MODE = "is_guest_mode_v2";
    static final String KEY_ROUTINE_NUDGE = "routine_nudge_day_v1";
    static final String KEY_MIGRATED = "migrated_v2";
    static final String KEY_MIGRATED_V3 = "migrated_v3";
    static final String KEY_MIGRATED_V4 = "migrated_v4";
    static final String KEY_MIGRATED_V5 = "migrated_v5";
    static final String KEY_MIGRATED_V6 = "migrated_v6";
    static final String KEY_MIGRATED_V7 = "migrated_v7_enc_at_rest";

    /** Colour older builds stored for the first category; the app is teal now. */
    static final String LEGACY_PURPLE = "#7C5CFC";

    /** Bumped whenever the backup shape changes; restores refuse newer files. */
    static final int BACKUP_VERSION = 8;


    private Store() {
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String newId() {
        return UUID.randomUUID().toString();
    }

    static synchronized void ensureMigrated(Context context) {
        SharedPreferences p = prefs(context);
        if (!p.getBoolean(KEY_MIGRATED, false)) {
            SharedPreferences.Editor editor = p.edit();
            if (!p.contains(KEY_TASKS)) {
                editor.putString(KEY_TASKS, migrateTasks(p).toString());
            }
            if (!p.contains(KEY_NOTES)) {
                editor.putString(KEY_NOTES, migrateNotes(p).toString());
            }
            editor.putBoolean(KEY_MIGRATED, true);
            editor.commit();
        }
        if (!p.getBoolean(KEY_MIGRATED_V3, false)) {
            migrateV3(p);
        }
        if (!p.getBoolean(KEY_MIGRATED_V4, false)) {
            migrateV4(p);
        }
        if (!p.getBoolean(KEY_MIGRATED_V5, false)) {
            migrateV5(p);
        }
        if (!p.getBoolean(KEY_MIGRATED_V6, false)) {
            migrateV6(p);
        }
        if (!p.getBoolean(KEY_MIGRATED_V7, false)) {
            migrateV7EncryptedAtRest(context, p);
        }
        Snapshots.maybeDaily(context);
    }

    static String readPlain(Context context, String key, String fallback) {
        return VaultCrypto.decrypt(context, prefs(context).getString(key, fallback));
    }

    static void writePlain(Context context, String key, String value) {
        if (isLockedAndUnreadable(context, key)) {
            return;
        }
        prefs(context).edit().putString(key, VaultCrypto.encrypt(context, value)).apply();
    }

    /**
     * True when the stored value is locked and will not open. A save then must not replace it
     * with an empty list that came from a failed load.
     */
    static boolean isLockedAndUnreadable(Context context, String key) {
        String old = prefs(context).getString(key, "");
        if (old == null || !old.startsWith("ENC_V1:")) {
            return false;
        }
        String plain = VaultCrypto.decrypt(context, old);
        if (plain != null && !plain.startsWith("ENC_V1:")) {
            return false;
        }
        Warn.log("Store.writePlain", new IllegalStateException("stored value for " + key + " did not open; save skipped"));
        return true;
    }

    /** v7 locks the remaining plain stores on this phone. Runs once; plain text becomes ENC_V1 text. */
    static void migrateV7EncryptedAtRest(Context context, SharedPreferences p) {
        try {
            SharedPreferences.Editor editor = p.edit();
            boolean changed = false;
            for (String key : p.getAll().keySet()) {
                if (!isVaultKey(key) && !key.startsWith("goals_")) {
                    continue;
                }
                Object value = p.getAll().get(key);
                if (value instanceof String) {
                    String raw = (String) value;
                    if (!raw.startsWith("ENC_V1:") && isPlainJson(raw)) {
                        editor.putString(key, VaultCrypto.encrypt(context, raw));
                        changed = true;
                    }
                }
            }
            if (changed) {
                editor.apply();
            }
        } catch (RuntimeException failure) {
            Warn.log("Store.migrateV7EncryptedAtRest", failure);
        }
        try {
            android.content.SharedPreferences sessions = context.getSharedPreferences(
                    "cbl_user_sessions", Context.MODE_PRIVATE);
            SharedPreferences.Editor sessionEditor = sessions.edit();
            boolean sessionChanged = false;
            for (String key : sessions.getAll().keySet()) {
                Object value = sessions.getAll().get(key);
                if (value instanceof String) {
                    String raw = (String) value;
                    if (!raw.isEmpty() && !raw.startsWith("ENC_V1:") && isPlainJson(raw)) {
                        sessionEditor.putString(key, VaultCrypto.encrypt(context, raw));
                        sessionChanged = true;
                    }
                }
            }
            if (sessionChanged) {
                sessionEditor.apply();
            }
        } catch (RuntimeException failure) {
            Warn.log("Store.migrateV7EncryptedAtRest.sessions", failure);
        }
        p.edit().putBoolean(KEY_MIGRATED_V7, true).commit();
    }

    static boolean isVaultKey(String key) {
        return KEY_TASKS.equals(key) || KEY_EVENTS.equals(key) || KEY_HABITS.equals(key)
                || KEY_HABIT_CHECKS.equals(key) || KEY_HABIT_MISSED.equals(key)
                || KEY_CATEGORIES.equals(key) || KEY_WORK.equals(key)
                || KEY_EXPIRIES.equals(key) || ScheduledCalls.KEY.equals(key)
                || KEY_NOTES.equals(key) || KEY_KHATA.equals(key)
                || KEY_MY_PROFILE.equals(key) || KEY_ACCOUNT.equals(key)
                || KEY_RESCUE.equals(key) || KEY_LETTERS.equals(key)
                || KEY_BLACK_DAYS.equals(key) || KEY_VOICE_NOTES.equals(key)
                || "trash_v1".equals(key) || "tombstones_v1".equals(key)
                || Expenses.storeKey().equals(key);
    }

    /** True for a plain JSON array or object, not for an ENC_V1 blob or a plain word. */
    static boolean isPlainJson(String value) {
        return value == null ? false
                : value.startsWith("[") || value.startsWith("{");
    }

    /** Categories created before the teal re-theme still carry the old purple. */
    static void migrateV6(SharedPreferences p) {
        try {
            JSONArray array = new JSONArray(VaultCrypto.decrypt(null, p.getString(KEY_CATEGORIES, "[]")));
            if (normalizeCategoryColors(array)) {
                p.edit().putString(KEY_CATEGORIES, array.toString()).commit();
            }
        } catch (JSONException failure) {
            Warn.log("Store.migrateV6", failure);
        } catch (RuntimeException failure) {
            Warn.log("Store.migrateV6", failure);
        }
        p.edit().putBoolean(KEY_MIGRATED_V6, true).commit();
    }

    /** Replaces the legacy purple with the teal each position uses today. */
    static boolean normalizeCategoryColors(JSONArray categories) {
        boolean changed = false;
        for (int i = 0; i < categories.length(); i++) {
            try {
                JSONObject item = categories.getJSONObject(i);
                if (LEGACY_PURPLE.equalsIgnoreCase(item.optString("color", ""))) {
                    item.put("color", Categories.defaultColor(i));
                    changed = true;
                }
            } catch (JSONException failure) {
                Warn.log("Store.normalizeCategoryColors", failure);
            }
        }
        return changed;
    }

    /**
     * v5 adds weekday masks for daily routines and replaces week-start check keys
     * with month week buckets (W1-W5). Existing checks are moved to the bucket
     * that owns the Thursday of their old week so no tick disappears.
     */
    static void migrateV5(SharedPreferences p) {
        try {
            JSONArray array = new JSONArray(VaultCrypto.decrypt(null, p.getString(KEY_WORK, "[]")));
            boolean changed = false;
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                if (!item.has("days")) {
                    item.put("days", WorkItem.ALL_DAYS);
                    changed = true;
                }
                if (!WorkItem.WEEKLY.equals(item.optString("type", ""))) {
                    continue;
                }
                JSONObject oldChecks = item.optJSONObject("checks");
                if (oldChecks == null) {
                    continue;
                }
                JSONObject moved = new JSONObject();
                boolean converted = false;
                Iterator<String> keys = oldChecks.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    if (isLegacyWeekKey(key)) {
                        Calendar week = Dates.calendar(key);
                        week.add(Calendar.DAY_OF_MONTH, 3);
                        moved.put(Dates.weekSlotKey(Dates.key(week.getTime())), true);
                        converted = true;
                    } else {
                        moved.put(key, true);
                    }
                }
                if (converted) {
                    item.put("checks", moved);
                    changed = true;
                }
            }
            if (changed) {
                p.edit().putString(KEY_WORK, array.toString()).commit();
            }
        } catch (JSONException failure) {
            Warn.log("Store.migrateV5", failure);
        } catch (RuntimeException failure) {
            Warn.log("Store.migrateV5", failure);
        }
        p.edit().putBoolean(KEY_MIGRATED_V5, true).commit();
    }

    static boolean isLegacyWeekKey(String key) {
        return key != null && key.length() == 10
                && key.charAt(4) == '-' && key.charAt(7) == '-'
                && Character.isDigit(key.charAt(8));
    }

    /** Weekly work boxes used to be keyed by Sunday; move those keys to Monday. */
    static void migrateV4(SharedPreferences p) {
        try {
            JSONArray array = new JSONArray(VaultCrypto.decrypt(null, p.getString(KEY_WORK, "[]")));
            boolean changed = false;
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                if (!WorkItem.WEEKLY.equals(item.optString("type", ""))) {
                    continue;
                }
                JSONObject oldChecks = item.optJSONObject("checks");
                if (oldChecks == null) {
                    continue;
                }
                JSONObject moved = new JSONObject();
                Iterator<String> keys = oldChecks.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    if (key.length() == 10) {
                        java.util.Calendar day = Dates.calendar(key);
                        if (day.get(java.util.Calendar.DAY_OF_WEEK)
                                == java.util.Calendar.SUNDAY) {
                            day.add(java.util.Calendar.DAY_OF_MONTH, 1);
                            key = Dates.key(day.getTime());
                        }
                    }
                    moved.put(key, true);
                }
                item.put("checks", moved);
                changed = true;
            }
            if (changed) {
                p.edit().putString(KEY_WORK, array.toString()).commit();
            }
        } catch (JSONException failure) {
            Warn.log("Store.migrateV4", failure);
        }
        p.edit().putBoolean(KEY_MIGRATED_V4, true).commit();
    }

    static JSONArray migrateTasks(SharedPreferences p) {
        JSONArray out = new JSONArray();
        try {
            JSONArray old = new JSONArray(p.getString("tasks", "[]"));
            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.getJSONObject(i);
                JSONObject converted = new JSONObject();
                converted.put("id", "old-task-" + item.optLong("id", i));
                converted.put("text", item.optString("text", ""));
                converted.put("done", item.optBoolean("done", false));
                converted.put("category", Categories.HOME);
                converted.put("date", "");
                out.put(converted);
            }
        } catch (JSONException failure) {
            Warn.log("Store.migrateTasks", failure);
        }
        return out;
    }

    static JSONArray migrateNotes(SharedPreferences p) {
        JSONArray out = new JSONArray();
        try {
            JSONArray old = new JSONArray(p.getString("notes", "[]"));
            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.getJSONObject(i);
                JSONObject converted = new JSONObject();
                converted.put("id", "old-note-" + item.optLong("id", i));
                converted.put("text", item.optString("text", ""));
                out.put(converted);
            }
        } catch (JSONException failure) {
            Warn.log("Store.migrateNotes", failure);
        }
        return out;
    }

    static void migrateV3(SharedPreferences p) {
        if (!p.contains(KEY_CATEGORIES)) {
            p.edit().putString(KEY_CATEGORIES, buildCategories(p).toString()).commit();
        }
        if (!p.contains(KEY_WORK)) {
            p.edit().putString(KEY_WORK, migrateGoalsToWork(p).toString()).commit();
        }
        p.edit().putBoolean(KEY_MIGRATED_V3, true).commit();
    }

    static JSONArray buildCategories(SharedPreferences p) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (String name : Categories.DEFAULT_NAMES) {
            names.add(name);
        }
        try {
            JSONArray tasks = new JSONArray(VaultCrypto.decrypt(null, p.getString(KEY_TASKS, "[]")));
            for (int i = 0; i < tasks.length(); i++) {
                String name = tasks.getJSONObject(i).optString("category", "");
                if (!name.isEmpty()) {
                    names.add(name);
                }
            }
        } catch (JSONException failure) {
            Warn.log("Store.buildCategories", failure);
        }
        JSONArray out = new JSONArray();
        int index = 0;
        for (String name : names) {
            JSONObject item = new JSONObject();
            try {
                item.put("name", name);
                item.put("color", Categories.defaultColor(index));
                item.put("icon", Categories.defaultIcon(index));
            } catch (JSONException failure) {
                Warn.log("Store.buildCategories", failure);
            }
            out.put(item);
            index++;
        }
        return out;
    }

    static JSONArray migrateGoalsToWork(SharedPreferences p) {
        JSONArray out = new JSONArray();
        java.util.Calendar now = java.util.Calendar.getInstance();
        String monthKey = Dates.monthKey(now.get(java.util.Calendar.YEAR),
                now.get(java.util.Calendar.MONTH));
        String weekKey = Dates.key(Dates.weekStart(Dates.today()).getTime());
        copyGoals(p, "monthly", WorkItem.MONTHLY, monthKey, out);
        copyGoals(p, "weekly", WorkItem.WEEKLY, weekKey, out);
        return out;
    }

    static void copyGoals(SharedPreferences p, String bucket, String type,
                                  String periodKey, JSONArray out) {
        try {
            JSONArray goals = new JSONArray(p.getString("goals_" + bucket, "[]"));
            for (int i = 0; i < goals.length(); i++) {
                JSONObject goal = goals.getJSONObject(i);
                JSONObject item = new JSONObject();
                item.put("id", "work-" + goal.optString("id", String.valueOf(i)));
                item.put("text", goal.optString("text", ""));
                item.put("type", type);
                JSONObject checks = new JSONObject();
                if (goal.optBoolean("done", false)) {
                    checks.put(periodKey, true);
                }
                item.put("checks", checks);
                out.put(item);
            }
        } catch (JSONException failure) {
            Warn.log("Store.copyGoals", failure);
        }
    }

    static ArrayList<Task> loadTasks(Context context) {
        ensureMigrated(context);
        ArrayList<Task> tasks = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(readPlain(context, KEY_TASKS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                Task task = new Task(
                        item.optString("id", newId()),
                        item.optString("text", ""),
                        item.optString("category", Categories.HOME),
                        item.optString("date", ""),
                        item.optBoolean("done", false),
                        item.optString("time", ""),
                        item.optString("priority", ""),
                        item.optString("repeat", ""));
                task.reminderMinutes = item.optInt("reminderMinutes", -1);
                tasks.add(task);
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadTasks", failure);
        }
        return tasks;
    }

    /** The stored shape of one task, also used by the recycle bin to keep a deleted copy. */
    static JSONObject taskJson(Task task) {
        JSONObject item = new JSONObject();
        try {
            item.put("id", task.id);
            item.put("text", task.text);
            item.put("done", task.done);
            item.put("category", task.category);
            item.put("date", task.date);
            item.put("time", task.time);
            item.put("priority", task.priority);
            item.put("repeat", task.repeat);
            item.put("reminderMinutes", task.reminderMinutes);
        } catch (JSONException failure) {
            Warn.log("Store.taskJson", failure);
        }
        return item;
    }

    static void saveTasks(Context context, List<Task> tasks) {
        JSONArray array = new JSONArray();
        for (Task task : tasks) {
            array.put(taskJson(task));
        }
        writePlain(context, KEY_TASKS, array.toString());
        Widgets.refresh(context);
        DriveSync.scheduleAutoSync(context);
    }

    static ArrayList<Category> loadCategories(Context context) {
        ensureMigrated(context);
        ArrayList<Category> categories = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(readPlain(context, KEY_CATEGORIES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                categories.add(new Category(
                        item.optString("name", "Category " + (i + 1)),
                        item.optString("color", Categories.defaultColor(i)),
                        item.optString("icon", Categories.defaultIcon(i))));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadCategories", failure);
        }
        if (categories.isEmpty()) {
            for (int i = 0; i < Categories.DEFAULT_NAMES.length; i++) {
                categories.add(new Category(Categories.DEFAULT_NAMES[i],
                        Categories.defaultColor(i), Categories.defaultIcon(i)));
            }
        }
        return categories;
    }

    static void saveCategories(Context context, List<Category> categories) {
        JSONArray array = new JSONArray();
        for (Category category : categories) {
            JSONObject item = new JSONObject();
            try {
                item.put("name", category.name);
                item.put("color", category.color);
                item.put("icon", category.icon);
            } catch (JSONException failure) {
                Warn.log("Store.saveCategories", failure);
            }
            array.put(item);
        }
        writePlain(context, KEY_CATEGORIES, array.toString());
    }

    static void renameCategory(Context context, String oldName, String newName) {
        ArrayList<Category> categories = loadCategories(context);
        for (Category category : categories) {
            if (oldName.equals(category.name)) {
                category.name = newName;
            }
        }
        saveCategories(context, categories);

        ArrayList<Task> tasks = loadTasks(context);
        boolean changed = false;
        for (Task task : tasks) {
            if (oldName.equals(task.category)) {
                task.category = newName;
                changed = true;
            }
        }
        if (changed) {
            saveTasks(context, tasks);
        }
    }

    /** Deletes a category. Existing tasks must be moved first. Returns false if impossible. */
    static boolean deleteCategory(Context context, String name, String moveTo) {
        ArrayList<Category> categories = loadCategories(context);
        if (categories.size() <= 1) {
            return false;
        }
        ArrayList<Task> tasks = loadTasks(context);
        boolean hasTasks = false;
        for (Task task : tasks) {
            if (name.equals(task.category)) {
                hasTasks = true;
                break;
            }
        }
        if (hasTasks) {
            if (moveTo == null || moveTo.isEmpty() || moveTo.equals(name)) {
                return false;
            }
            for (Task task : tasks) {
                if (name.equals(task.category)) {
                    task.category = moveTo;
                }
            }
            saveTasks(context, tasks);
        }
        for (int i = categories.size() - 1; i >= 0; i--) {
            if (name.equals(categories.get(i).name)) {
                categories.remove(i);
            }
        }
        saveCategories(context, categories);
        return true;
    }

    static ArrayList<Note> loadNotes(Context context) {
        ensureMigrated(context);
        ArrayList<Note> notes = new ArrayList<>();
        try {
            String raw = prefs(context).getString(KEY_NOTES, "[]");
            String decrypted = VaultCrypto.decrypt(context, raw);
            JSONArray array = new JSONArray(decrypted);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                notes.add(new Note(item.optString("id", newId()), item.optString("text", ""),
                        item.optLong("created", 0), item.optLong("updated", 0),
                        item.optBoolean("pinned", false)));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadNotes", failure);
        }
        return notes;
    }

    static void saveNotes(Context context, List<Note> notes) {
        JSONArray array = new JSONArray();
        for (Note note : notes) {
            try {
                array.put(noteJson(note));
            } catch (JSONException failure) {
                Warn.log("Store.saveNotes", failure);
            }
        }
        if (!isLockedAndUnreadable(context, KEY_NOTES)) {
            prefs(context).edit().putString(KEY_NOTES,
                    VaultCrypto.encrypt(context, array.toString())).apply();
        }
        DriveSync.scheduleAutoSync(context);
    }

    /** Notes are saved and exported with the same shape so a backup never loses stamps. */
    static JSONObject noteJson(Note note) throws JSONException {
        JSONObject item = new JSONObject();
        item.put("id", note.id);
        item.put("text", note.text);
        if (note.createdAt > 0) {
            item.put("created", note.createdAt);
        }
        if (note.updatedAt > note.createdAt) {
            item.put("updated", note.updatedAt);
        }
        if (note.pinned) {
            item.put("pinned", true);
        }
        return item;
    }

    /** Starred documents, keyed by their path under files/documents. */
    static ArrayList<String> loadDocFavourites(Context context) {
        ArrayList<String> paths = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(context).getString(KEY_DOC_FAVS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                String path = array.optString(i);
                if (path != null && !path.isEmpty() && !paths.contains(path)) {
                    paths.add(path);
                }
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadDocFavourites", failure);
        }
        return paths;
    }

    static void setDocFavourite(Context context, String path, boolean favourite) {
        ArrayList<String> paths = loadDocFavourites(context);
        if (favourite) {
            if (!paths.contains(path)) {
                paths.add(path);
            }
        } else {
            paths.remove(path);
        }
        prefs(context).edit().putString(KEY_DOC_FAVS, new JSONArray(paths).toString()).apply();
    }

    /** A rename or a move rewrites the path on disk, so the star has to follow it. */
    static void moveDocFavourite(Context context, String from, String to) {
        ArrayList<String> paths = loadDocFavourites(context);
        if (!paths.contains(from)) {
            return;
        }
        paths.remove(from);
        paths.add(to);
        prefs(context).edit().putString(KEY_DOC_FAVS, new JSONArray(paths).toString()).apply();
    }

    static void moveDocFavouriteTree(Context context, String fromFolder, String toFolder) {
        ArrayList<String> paths = loadDocFavourites(context);
        boolean changed = false;
        for (int i = 0; i < paths.size(); i++) {
            String path = paths.get(i);
            if (path.equals(fromFolder) || path.startsWith(fromFolder + "/")) {
                paths.set(i, toFolder + path.substring(fromFolder.length()));
                changed = true;
            }
        }
        if (changed) {
            prefs(context).edit().putString(KEY_DOC_FAVS, new JSONArray(paths).toString()).apply();
        }
    }

    /** Everything the Expiry Brain tracks; oldest date first so the urgent rows sit on top. */
    static ArrayList<Expiry> loadExpiries(Context context) {
        ArrayList<Expiry> expiries = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(readPlain(context, KEY_EXPIRIES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                expiries.add(Expiry.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadExpiries", failure);
        }
        Collections.sort(expiries, new Comparator<Expiry>() {
            @Override
            public int compare(Expiry a, Expiry b) {
                return a.dateKey.compareTo(b.dateKey);
            }
        });
        return expiries;
    }

    static void saveExpiries(Context context, List<Expiry> expiries) {
        JSONArray array = new JSONArray();
        for (Expiry expiry : expiries) {
            array.put(expiry.toJson());
        }
        writePlain(context, KEY_EXPIRIES, array.toString());
    }

    static void saveExpiry(Context context, Expiry expiry) {
        ArrayList<Expiry> expiries = loadExpiries(context);
        for (int i = 0; i < expiries.size(); i++) {
            if (expiries.get(i).id.equals(expiry.id)) {
                expiries.set(i, expiry);
                saveExpiries(context, expiries);
                return;
            }
        }
        expiries.add(expiry);
        saveExpiries(context, expiries);
    }

    static void removeExpiry(Context context, String expiryId) {
        ArrayList<Expiry> expiries = loadExpiries(context);
        for (int i = 0; i < expiries.size(); i++) {
            if (expiries.get(i).id.equals(expiryId)) {
                expiries.remove(i);
                saveExpiries(context, expiries);
                return;
            }
        }
    }

    static Expiry findExpiry(Context context, String expiryId) {
        if (expiryId == null) {
            return null;
        }
        for (Expiry expiry : loadExpiries(context)) {
            if (expiry.id.equals(expiryId)) {
                return expiry;
            }
        }
        return null;
    }

    /** Family rescue info, in the fixed group order rather than the order it was typed in. */
    static ArrayList<RescueItem> loadRescueItems(Context context) {
        ArrayList<RescueItem> items = new ArrayList<>();
        try {
            String raw = prefs(context).getString(KEY_RESCUE, "[]");
            String decrypted = VaultCrypto.decrypt(context, raw);
            JSONArray array = new JSONArray(decrypted);
            for (int i = 0; i < array.length(); i++) {
                items.add(RescueItem.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadRescueItems", failure);
        }
        Collections.sort(items, new Comparator<RescueItem>() {
            @Override
            public int compare(RescueItem a, RescueItem b) {
                int byKind = groupOf(a.kind) - groupOf(b.kind);
                return byKind != 0 ? byKind : a.name.compareToIgnoreCase(b.name);
            }
        });
        return items;
    }

    static int groupOf(String kind) {
        for (int i = 0; i < RescueItem.KINDS.length; i++) {
            if (RescueItem.KINDS[i].equals(kind)) {
                return i;
            }
        }
        return RescueItem.KINDS.length;
    }

    static void saveRescueItem(Context context, RescueItem item) {
        ArrayList<RescueItem> items = loadRescueItems(context);
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id.equals(item.id)) {
                items.set(i, item);
                saveRescueItems(context, items);
                return;
            }
        }
        items.add(item);
        saveRescueItems(context, items);
    }

    static void removeRescueItem(Context context, String itemId) {
        ArrayList<RescueItem> items = loadRescueItems(context);
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id.equals(itemId)) {
                items.remove(i);
                saveRescueItems(context, items);
                return;
            }
        }
    }

    static void saveRescueItems(Context context, List<RescueItem> items) {
        JSONArray array = new JSONArray();
        for (RescueItem item : items) {
            array.put(item.toJson());
        }
        if (!isLockedAndUnreadable(context, KEY_RESCUE)) {
            prefs(context).edit().putString(KEY_RESCUE,
                    VaultCrypto.encrypt(context, array.toString())).apply();
        }
    }

    /** Letters to future self, soonest to open first. */
    static ArrayList<Letter> loadLetters(Context context) {
        ArrayList<Letter> letters = new ArrayList<>();
        try {
            String raw = prefs(context).getString(KEY_LETTERS, "[]");
            String decrypted = VaultCrypto.decrypt(context, raw);
            JSONArray array = new JSONArray(decrypted);
            for (int i = 0; i < array.length(); i++) {
                letters.add(Letter.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadLetters", failure);
        }
        Collections.sort(letters, new Comparator<Letter>() {
            @Override
            public int compare(Letter a, Letter b) {
                return Long.compare(a.openAt, b.openAt);
            }
        });
        return letters;
    }

    static void saveLetter(Context context, Letter letter) {
        ArrayList<Letter> letters = loadLetters(context);
        for (int i = 0; i < letters.size(); i++) {
            if (letters.get(i).id.equals(letter.id)) {
                letters.set(i, letter);
                saveLetters(context, letters);
                return;
            }
        }
        letters.add(letter);
        saveLetters(context, letters);
    }

    static void removeLetter(Context context, String letterId) {
        ArrayList<Letter> letters = loadLetters(context);
        for (int i = 0; i < letters.size(); i++) {
            if (letters.get(i).id.equals(letterId)) {
                letters.remove(i);
                saveLetters(context, letters);
                return;
            }
        }
    }

    static void saveLetters(Context context, List<Letter> letters) {
        JSONArray array = new JSONArray();
        for (Letter letter : letters) {
            array.put(letter.toJson());
        }
        if (!isLockedAndUnreadable(context, KEY_LETTERS)) {
            prefs(context).edit().putString(KEY_LETTERS,
                    VaultCrypto.encrypt(context, array.toString())).apply();
        }
    }

    /** Off until the owner turns it on: a lock-screen card is only ever their choice. */
    static boolean isMedicalCardOn(Context context) {
        return prefs(context).getBoolean(KEY_MEDICAL, false);
    }

    static void setMedicalCardOn(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_MEDICAL, on).apply();
    }

    /** The day the routine nudge last spoke, so it never speaks twice in one day. */
    static String routineNudgeDay(Context context) {
        return prefs(context).getString(KEY_ROUTINE_NUDGE, "");
    }

    static void setRoutineNudgeDay(Context context, String dayKey) {
        prefs(context).edit().putString(KEY_ROUTINE_NUDGE, dayKey).apply();
    }

    static ArrayList<Event> loadEvents(Context context) {
        ensureMigrated(context);
        ArrayList<Event> events = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(readPlain(context, KEY_EVENTS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                Event event = new Event(
                        item.optString("id", newId()),
                        item.optString("title", ""),
                        item.optString("date", ""),
                        item.optString("time", ""),
                        item.optString("voicePath", ""),
                        item.optString("imagePath", ""),
                        item.optLong("reminderAt", 0L));
                event.notes = item.optString("notes", "");
                event.repeat = Event.safeRepeat(item.optString("repeat", ""));
                if (item.has("attachments")) {
                    event.attachments.clear();
                    JSONArray attachments = item.optJSONArray("attachments");
                    if (attachments != null) {
                        for (int a = 0; a < attachments.length(); a++) {
                            event.attachments.add(Attachment.fromJson(
                                    attachments.getJSONObject(a)));
                        }
                    }
                    if (event.attachments.isEmpty()) {
                        if (!event.voicePath.isEmpty()) {
                            event.attachments.add(new Attachment(newId(), Attachment.AUDIO,
                                    event.voicePath, "Voice note", "audio/mp4", 0L));
                        }
                        if (!event.imagePath.isEmpty()) {
                            event.attachments.add(new Attachment(newId(), Attachment.IMAGE,
                                    event.imagePath, "Photo", "image/jpeg", 0L));
                        }
                    }
                }
                event.rule = NotificationRule.fromJson(item.optJSONObject("rule"));
                events.add(event);
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadEvents", failure);
        }
        return events;
    }

    static void saveEvents(Context context, List<Event> events) {
        JSONArray array = new JSONArray();
        for (Event event : events) {
            try {
                array.put(eventJson(event));
            } catch (JSONException failure) {
                Warn.log("Store.saveEvents", failure);
            }
        }
        writePlain(context, KEY_EVENTS, array.toString());
        Widgets.refresh(context);
        DriveSync.scheduleAutoSync(context);
    }

    /** Events are saved and exported with the same shape so a backup never loses fields. */
    static JSONObject eventJson(Event event) throws JSONException {
        event.syncLegacyPaths();
        JSONObject item = new JSONObject();
        item.put("id", event.id);
        item.put("title", event.title);
        item.put("date", event.date);
        item.put("time", event.time);
        item.put("voicePath", event.voicePath);
        item.put("imagePath", event.imagePath);
        item.put("reminderAt", event.reminderAt);
        item.put("notes", event.notes == null ? "" : event.notes);
        item.put("repeat", event.repeat == null ? Task.REPEAT_NONE : event.repeat);
        JSONArray attachments = new JSONArray();
        if (event.attachments != null) {
            for (Attachment attachment : event.attachments) {
                attachments.put(attachment.toJson());
            }
        }
        item.put("attachments", attachments);
        item.put("rule", (event.rule == null ? new NotificationRule() : event.rule).toJson());
        return item;
    }

    static ArrayList<WorkItem> loadWorkItems(Context context) {
        ensureMigrated(context);
        ArrayList<WorkItem> items = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(readPlain(context, KEY_WORK, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                HashMap<String, Boolean> checks = new HashMap<>();
                JSONObject rawChecks = item.optJSONObject("checks");
                if (rawChecks != null) {
                    Iterator<String> keys = rawChecks.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        if (rawChecks.optBoolean(key, false)) {
                            checks.put(key, true);
                        }
                    }
                }
                int days = item.has("days")
                        ? item.optInt("days", WorkItem.ALL_DAYS) : WorkItem.ALL_DAYS;
                HashSet<String> missed = new HashSet<>();
                JSONArray rawMissed = item.optJSONArray("missed");
                if (rawMissed != null) {
                    for (int m = 0; m < rawMissed.length(); m++) {
                        String key = rawMissed.optString(m, "");
                        if (!key.isEmpty()) {
                            missed.add(key);
                        }
                    }
                }
                items.add(new WorkItem(
                        item.optString("id", newId()),
                        item.optString("text", ""),
                        item.optString("type", WorkItem.DAILY),
                        checks,
                        days,
                        missed));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadWorkItems", failure);
        }
        return items;
    }

    static void saveWorkItems(Context context, List<WorkItem> items) {
        JSONArray array = new JSONArray();
        for (WorkItem work : items) {
            JSONObject item = new JSONObject();
            try {
                item.put("id", work.id);
                item.put("text", work.text);
                item.put("type", work.type);
                item.put("days", work.days);
                JSONObject checks = new JSONObject();
                for (String key : work.checks.keySet()) {
                    checks.put(key, true);
                }
                item.put("checks", checks);
                JSONArray missed = new JSONArray();
                for (String key : work.missed) {
                    missed.put(key);
                }
                item.put("missed", missed);
            } catch (JSONException failure) {
                Warn.log("Store.saveWorkItems", failure);
            }
            array.put(item);
        }
        writePlain(context, KEY_WORK, array.toString());
        DriveSync.scheduleAutoSync(context);
    }

    static ArrayList<Goal> loadGoals(Context context, String bucket) {
        ensureMigrated(context);
        ArrayList<Goal> goals = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(readPlain(context, goalKey(bucket), "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                goals.add(new Goal(
                        item.optString("id", newId()),
                        item.optString("text", ""),
                        item.optBoolean("done", false)));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadGoals", failure);
        }
        return goals;
    }

    static void saveGoals(Context context, String bucket, List<Goal> goals) {
        JSONArray array = new JSONArray();
        for (Goal goal : goals) {
            JSONObject item = new JSONObject();
            try {
                item.put("id", goal.id);
                item.put("text", goal.text);
                item.put("done", goal.done);
            } catch (JSONException failure) {
                Warn.log("Store.saveGoals", failure);
            }
            array.put(item);
        }
        writePlain(context, goalKey(bucket), array.toString());
    }

    static String goalKey(String bucket) {
        return "goals_" + bucket;
    }

    static ArrayList<Habit> loadHabits(Context context) {
        ensureMigrated(context);
        ArrayList<Habit> habits = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(readPlain(context, KEY_HABITS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                habits.add(new Habit(item.optString("id", newId()), item.optString("name", "")));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadHabits", failure);
        }
        return habits;
    }

    static void saveHabits(Context context, List<Habit> habits) {
        JSONArray array = new JSONArray();
        for (Habit habit : habits) {
            JSONObject item = new JSONObject();
            try {
                item.put("id", habit.id);
                item.put("name", habit.name);
            } catch (JSONException failure) {
                Warn.log("Store.saveHabits", failure);
            }
            array.put(item);
        }
        writePlain(context, KEY_HABITS, array.toString());
    }

    static HashMap<String, HashSet<Integer>> loadMonthChecks(Context context, String monthKey) {
        ensureMigrated(context);
        return loadMonthDays(context, KEY_HABIT_CHECKS, monthKey);
    }

    static HashMap<String, HashSet<Integer>> loadMonthMissed(Context context, String monthKey) {
        ensureMigrated(context);
        return loadMonthDays(context, KEY_HABIT_MISSED, monthKey);
    }

    static HashMap<String, HashSet<Integer>> loadMonthDays(Context context,
                                                                   String storeKey,
                                                                   String monthKey) {
        HashMap<String, HashSet<Integer>> result = new HashMap<>();
        try {
            JSONObject root = new JSONObject(readPlain(context, storeKey, "{}"));
            JSONObject month = root.optJSONObject(monthKey);
            if (month == null) {
                return result;
            }
            Iterator<String> keys = month.keys();
            while (keys.hasNext()) {
                String habitId = keys.next();
                JSONArray days = month.optJSONArray(habitId);
                HashSet<Integer> set = new HashSet<>();
                if (days != null) {
                    for (int i = 0; i < days.length(); i++) {
                        set.add(days.optInt(i));
                    }
                }
                result.put(habitId, set);
            }
        } catch (JSONException failure) {
            Warn.log("Store.saveHabits", failure);
        }
        return result;
    }

    static boolean isHabitChecked(Context context, String monthKey, String habitId, int day) {
        HashSet<Integer> days = loadMonthChecks(context, monthKey).get(habitId);
        return days != null && days.contains(day);
    }

    static boolean isHabitMissed(Context context, String monthKey, String habitId, int day) {
        HashSet<Integer> days = loadMonthMissed(context, monthKey).get(habitId);
        return days != null && days.contains(day);
    }

    static void setHabitChecked(Context context, String monthKey, String habitId, int day, boolean checked) {
        setMonthDay(context, KEY_HABIT_CHECKS, monthKey, habitId, day, checked);
    }

    static void setHabitMissed(Context context, String monthKey, String habitId, int day, boolean missed) {
        setMonthDay(context, KEY_HABIT_MISSED, monthKey, habitId, day, missed);
    }

    static void setMonthDay(Context context, String storeKey, String monthKey,
                                    String habitId, int day, boolean present) {
        try {
            JSONObject root = new JSONObject(readPlain(context, storeKey, "{}"));
            JSONObject month = root.optJSONObject(monthKey);
            if (month == null) {
                month = new JSONObject();
                root.put(monthKey, month);
            }
            JSONArray oldDays = month.optJSONArray(habitId);
            HashSet<Integer> set = new HashSet<>();
            if (oldDays != null) {
                for (int i = 0; i < oldDays.length(); i++) {
                    set.add(oldDays.optInt(i));
                }
            }
            if (present) {
                set.add(day);
            } else {
                set.remove(day);
            }
            JSONArray newDays = new JSONArray();
            for (Integer value : set) {
                newDays.put(value);
            }
            month.put(habitId, newDays);
            writePlain(context, storeKey, root.toString());
        } catch (JSONException failure) {
            Warn.log("Store.setMonthDay", failure);
        }
    }

    static void removeHabit(Context context, String habitId) {
        ArrayList<Habit> habits = loadHabits(context);
        for (int i = habits.size() - 1; i >= 0; i--) {
            if (habitId.equals(habits.get(i).id)) {
                habits.remove(i);
            }
        }
        saveHabits(context, habits);
        removeHabitFromStore(context, KEY_HABIT_CHECKS, habitId);
        removeHabitFromStore(context, KEY_HABIT_MISSED, habitId);
    }

    static void removeHabitFromStore(Context context, String storeKey, String habitId) {
        try {
            JSONObject root = new JSONObject(readPlain(context, storeKey, "{}"));
            Iterator<String> months = root.keys();
            while (months.hasNext()) {
                String monthKey = months.next();
                JSONObject month = root.optJSONObject(monthKey);
                if (month != null) {
                    month.remove(habitId);
                }
            }
            writePlain(context, storeKey, root.toString());
        } catch (JSONException failure) {
            Warn.log("Store.removeHabitFromStore", failure);
        }
    }

    static String earliestHabitCheckMonth(Context context) {
        ensureMigrated(context);
        String earliest = null;
        try {
            JSONObject root = new JSONObject(readPlain(context, KEY_HABIT_CHECKS, "{}"));
            Iterator<String> months = root.keys();
            while (months.hasNext()) {
                String monthKey = months.next();
                if (monthKey.length() == 7 && (earliest == null || monthKey.compareTo(earliest) < 0)) {
                    earliest = monthKey;
                }
            }
        } catch (JSONException failure) {
            Warn.log("Store.earliestHabitCheckMonth", failure);
        }
        return earliest == null ? Dates.today().substring(0, 7) : earliest;
    }

    static String rawHabitChecks(Context context) {
        ensureMigrated(context);
        return readPlain(context, KEY_HABIT_CHECKS, "{}");
    }

    static String rawHabitMissed(Context context) {
        ensureMigrated(context);
        return readPlain(context, KEY_HABIT_MISSED, "{}");
    }

    static void restoreHabitChecks(Context context, String json) {
        writePlain(context, KEY_HABIT_CHECKS, json);
    }

    static void restoreHabitMissed(Context context, String json) {
        writePlain(context, KEY_HABIT_MISSED, json);
    }

    /** Newest first, capped so the search screen never becomes a list to scroll. */
    static ArrayList<String> loadRecentSearches(Context context) {
        ArrayList<String> out = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(
                    prefs(context).getString(KEY_SEARCH_RECENT, "[]"));
            for (int i = 0; i < array.length(); i++) {
                String term = array.optString(i, "").trim();
                if (!term.isEmpty()) {
                    out.add(term);
                }
            }
        } catch (JSONException e) {
            Warn.log("Store.loadRecentSearches", e);
            return new ArrayList<>();
        }
        return out;
    }

    static void addRecentSearch(Context context, String query) {
        String term = query == null ? "" : query.trim();
        if (term.isEmpty()) {
            return;
        }
        ArrayList<String> terms = loadRecentSearches(context);
        terms.remove(term);
        terms.add(0, term);
        while (terms.size() > 5) {
            terms.remove(terms.size() - 1);
        }
        JSONArray array = new JSONArray();
        for (String t : terms) {
            array.put(t);
        }
        prefs(context).edit().putString(KEY_SEARCH_RECENT, array.toString()).apply();
    }

    static void clearRecentSearches(Context context) {
        prefs(context).edit().remove(KEY_SEARCH_RECENT).apply();
    }

    static String getProfileName(Context context) {
        return prefs(context).getString(KEY_PROFILE_NAME,
                context.getString(R.string.settings_default_name));
    }

    static void setProfileName(Context context, String name) {
        prefs(context).edit().putString(KEY_PROFILE_NAME, name).apply();
    }

    static MyProfile loadMyProfile(Context context) {
        try {
            String raw = prefs(context).getString(KEY_MY_PROFILE, "{}");
            String decrypted = VaultCrypto.decrypt(context, raw);
            return MyProfile.fromJson(new JSONObject(decrypted));
        } catch (JSONException e) {
            // An empty profile is indistinguishable on screen from one the user cleared,
            // so the only trace of a broken blob is here.
            Warn.log("Store.loadMyProfile", e);
            return new MyProfile();
        }
    }

    static void saveMyProfile(Context context, MyProfile profile) {
        prefs(context).edit().putString(KEY_MY_PROFILE,
                VaultCrypto.encrypt(context, profile.toJson().toString())).apply();
        DriveSync.scheduleAutoSync(context);
    }

    /** Set of date strings (YYYY-MM-DD) marked by the user as tough, unlucky, or bad days. */
    static HashSet<String> loadBlackDays(Context context) {
        HashSet<String> set = new HashSet<>();
        String raw = prefs(context).getString(KEY_BLACK_DAYS, "[]");
        String plain = VaultCrypto.decrypt(context, raw);
        if (plain == null) {
            plain = raw;
        }
        try {
            JSONArray arr = new JSONArray(plain);
            for (int i = 0; i < arr.length(); i++) {
                String d = arr.optString(i, "").trim();
                if (!d.isEmpty()) {
                    set.add(d);
                }
            }
        } catch (JSONException e) {
            Warn.log("Store.loadBlackDays", e);
        }
        return set;
    }

    static void saveBlackDays(Context context, HashSet<String> days) {
        JSONArray arr = new JSONArray();
        if (days != null) {
            for (String d : days) {
                arr.put(d);
            }
        }
        prefs(context).edit().putString(KEY_BLACK_DAYS,
                VaultCrypto.encrypt(context, arr.toString())).apply();
        DriveSync.scheduleAutoSync(context);
    }

    static boolean isBlackDay(Context context, String dateKey) {
        if (dateKey == null) {
            return false;
        }
        return loadBlackDays(context).contains(dateKey);
    }

    static boolean toggleBlackDay(Context context, String dateKey) {
        if (dateKey == null || dateKey.trim().isEmpty()) {
            return false;
        }
        HashSet<String> days = loadBlackDays(context);
        boolean added;
        if (days.contains(dateKey)) {
            days.remove(dateKey);
            added = false;
        } else {
            days.add(dateKey);
            added = true;
        }
        saveBlackDays(context, days);
        return added;
    }

    static final String PREF_USER_BACKUP_PREFIX = "user_backup_";

    static void saveUserSession(Context context, String accountId) {
        if (TextUtils.isEmpty(accountId)) {
            return;
        }
        String json = exportJson(context);
        context.getSharedPreferences("cbl_user_sessions", Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_USER_BACKUP_PREFIX + accountId,
                        VaultCrypto.encrypt(context, json))
                .apply();
    }

    static boolean restoreUserSession(Context context, String accountId) {
        if (TextUtils.isEmpty(accountId)) {
            return false;
        }
        String json = VaultCrypto.decrypt(context,
                context.getSharedPreferences("cbl_user_sessions", Context.MODE_PRIVATE)
                        .getString(PREF_USER_BACKUP_PREFIX + accountId, ""));
        if (!TextUtils.isEmpty(json) && isBackupJson(json)) {
            return importJson(context, json);
        }
        return false;
    }

    /**
     * Deliberately left out of backups and snapshots: restoring a saved account would claim a
     * sign-in that never happened on this phone.
     */
    static Account loadAccount(Context context) {
        String raw = prefs(context).getString(KEY_ACCOUNT, "");
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            // The blob holds a long-lived refresh token, so it is encrypted at rest.
            return Account.fromJson(new JSONObject(VaultCrypto.decrypt(context, raw)));
        } catch (JSONException e) {
            Warn.log("Store.loadAccount", e);
            return null;
        }
    }

    static void saveAccount(Context context, Account account) {
        try {
            prefs(context).edit().putString(KEY_ACCOUNT,
                    VaultCrypto.encrypt(context, account.toJson().toString())).apply();
        } catch (JSONException e) {
            // Deleting the only copy of the account is the aggressive choice, so it says so.
            Warn.log("Store.saveAccount", e);
            prefs(context).edit().remove(KEY_ACCOUNT).apply();
        }
    }

    static boolean isAuthCompleted(Context context) {
        return prefs(context).getBoolean(KEY_AUTH_COMPLETED, false) || loadAccount(context) != null;
    }

    static void setAuthCompleted(Context context, boolean completed) {
        prefs(context).edit().putBoolean(KEY_AUTH_COMPLETED, completed).commit();
    }

    static boolean isGuestMode(Context context) {
        return prefs(context).getBoolean(KEY_GUEST_MODE, false);
    }

    static void setGuestMode(Context context, boolean guest) {
        prefs(context).edit().putBoolean(KEY_GUEST_MODE, guest).commit();
        if (guest) {
            setAuthCompleted(context, true);
        }
    }

    static void clearAccount(Context context) {
        Account account = loadAccount(context);
        if (account != null && !TextUtils.isEmpty(account.id)) {
            saveUserSession(context, account.id);
        }
        prefs(context).edit().remove(KEY_ACCOUNT).apply();
        setGuestMode(context, true);
        // We preserve local tasks, notes, khata and profile so user never loses un-synced work!
    }

    static ArrayList<KhataEntry> loadKhata(Context context) {
        ArrayList<KhataEntry> entries = new ArrayList<>();
        try {
            String raw = prefs(context).getString(KEY_KHATA, "[]");
            String decrypted = VaultCrypto.decrypt(context, raw);
            JSONArray array = new JSONArray(decrypted);
            for (int i = 0; i < array.length(); i++) {
                entries.add(KhataEntry.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException failure) {
            Warn.log("Store.loadKhata", failure);
        }
        return entries;
    }

    static void saveKhata(Context context, List<KhataEntry> entries) {
        JSONArray array = new JSONArray();
        for (KhataEntry entry : entries) {
            array.put(entry.toJson());
        }
        if (!isLockedAndUnreadable(context, KEY_KHATA)) {
            prefs(context).edit().putString(KEY_KHATA,
                    VaultCrypto.encrypt(context, array.toString())).apply();
        }
        DriveSync.scheduleAutoSync(context);
    }

    static File attachmentsDir(Context context) {
        File dir = new File(context.getFilesDir(), "attachments");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    static void deleteAttachment(String path) {
        if (path == null || path.isEmpty()) {
            return;
        }
        try {
            File file = new File(path);
            if (file.exists()) {
                file.delete();
            }
        } catch (Exception failure) {
            Warn.log("Store.deleteAttachment", failure);
        }
    }

    static void clearAll(Context context) {
        // Snapshots live in their own directory, so they outlive this and make the
        // wipe recoverable. Attachment files themselves do not survive it.
        Snapshots.beforeBulkChange(context);
        File dir = new File(context.getFilesDir(), "attachments");
        deleteRecursive(dir);
        prefs(context).edit().clear().apply();
        Widgets.refresh(context);
    }

    static void deleteRecursive(File file) {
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
    public static String getProfileAvatarPath(Context context) {
        return prefs(context).getString(Store.KEY_AVATAR_PATH, "");
    }

    public static void setProfileAvatarPath(Context context, String path) {
        prefs(context).edit().putString(Store.KEY_AVATAR_PATH, path == null ? "" : path).apply();
    }

    public static class VoiceNote {
        public final String id;
        public String title;
        public final String path;
        public final int durationSec;
        public final long createdAt;

        public VoiceNote(String id, String title, String path, int durationSec, long createdAt) {
            this.id = id;
            this.title = title;
            this.path = path;
            this.durationSec = durationSec;
            this.createdAt = createdAt;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("title", title);
            obj.put("path", path);
            obj.put("durationSec", durationSec);
            obj.put("createdAt", createdAt);
            return obj;
        }

        public static VoiceNote fromJson(JSONObject obj) {
            if (obj == null) return null;
            return new VoiceNote(
                    obj.optString("id", Store.newId()),
                    obj.optString("title", "Voice Note"),
                    obj.optString("path", ""),
                    obj.optInt("durationSec", 0),
                    obj.optLong("createdAt", System.currentTimeMillis())
            );
        }
    }

    public static ArrayList<VoiceNote> loadVoiceNotes(Context context) {
        ArrayList<VoiceNote> list = new ArrayList<>();
        try {
            String raw = Store.prefs(context).getString(Store.KEY_VOICE_NOTES, "[]");
            String decrypted = VaultCrypto.decrypt(context, raw);
            JSONArray arr = new JSONArray(decrypted);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) {
                    VoiceNote vn = VoiceNote.fromJson(o);
                    if (vn != null) list.add(vn);
                }
            }
        } catch (Exception e) {
            Warn.log("Store.loadVoiceNotes", e);
        }
        return list;
    }

    public static void saveVoiceNotes(Context context, ArrayList<VoiceNote> list) {
        try {
            JSONArray arr = new JSONArray();
            if (list != null) {
                for (VoiceNote vn : list) {
                    if (vn != null) arr.put(vn.toJson());
                }
            }
            prefs(context).edit().putString(Store.KEY_VOICE_NOTES, VaultCrypto.encrypt(context, arr.toString())).apply();
        } catch (Exception e) {
            Warn.log("Store.saveVoiceNotes", e);
        }
    }

    public static String getCustomQrUrl(Context context) {
        return prefs(context).getString("cbl_custom_qr_url", "");
    }

    public static void setCustomQrUrl(Context context, String url) {
        prefs(context).edit().putString("cbl_custom_qr_url", url == null ? "" : url.trim()).apply();
    }

    public static String getDefaultAppQrUrl() {
        return "https://cbl.app/download";
    }

    static String exportJson(Context context) { return BackupStore.exportJson(context); }

    static boolean isBackupJson(String json) { return BackupStore.isBackupJson(json); }

    static boolean importJson(Context context, String json) { return BackupStore.importJson(context, json); }

    static boolean mergeBackupJson(Context context, String json) { return BackupStore.mergeBackupJson(context, json); }

    static Task parseTaskJson(org.json.JSONObject item) { return BackupStore.parseTaskJson(item); }

    static Note parseNoteJson(org.json.JSONObject item) { return BackupStore.parseNoteJson(item); }

    static Event parseEventJson(org.json.JSONObject item) { return BackupStore.parseEventJson(item); }
}
