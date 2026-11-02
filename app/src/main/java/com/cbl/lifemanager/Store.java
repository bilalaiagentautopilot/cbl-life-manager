package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

final class Store {
    private static final String PREFS = "cbl_store";
    private static final String KEY_TASKS = "tasks_v2";
    private static final String KEY_NOTES = "notes_v2";
    private static final String KEY_EVENTS = "events_v2";
    private static final String KEY_HABITS = "habits_v2";
    private static final String KEY_HABIT_CHECKS = "habit_checks_v2";
    private static final String KEY_HABIT_MISSED = "habit_missed_v2";
    private static final String KEY_CATEGORIES = "categories_v3";
    private static final String KEY_WORK = "work_items_v3";
    private static final String KEY_PROFILE_NAME = "profile_name";
    private static final String KEY_SEARCH_RECENT = "search_recent";
    private static final String KEY_MY_PROFILE = "myself_profile_v1";
    private static final String KEY_ACCOUNT = "google_account_v1";
    private static final String KEY_KHATA = "khata_v1";
    private static final String KEY_MIGRATED = "migrated_v2";
    private static final String KEY_MIGRATED_V3 = "migrated_v3";
    private static final String KEY_MIGRATED_V4 = "migrated_v4";
    private static final String KEY_MIGRATED_V5 = "migrated_v5";
    private static final String KEY_MIGRATED_V6 = "migrated_v6";

    /** Colour older builds stored for the first category; the app is teal now. */
    private static final String LEGACY_PURPLE = "#7C5CFC";

    /** Bumped whenever the backup shape changes; restores refuse newer files. */
    static final int BACKUP_VERSION = 5;

    private Store() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String newId() {
        return UUID.randomUUID().toString();
    }

    private static synchronized void ensureMigrated(Context context) {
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
        Snapshots.maybeDaily(context);
    }

    /** Categories created before the teal re-theme still carry the old purple. */
    private static void migrateV6(SharedPreferences p) {
        try {
            JSONArray array = new JSONArray(p.getString(KEY_CATEGORIES, "[]"));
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
    private static boolean normalizeCategoryColors(JSONArray categories) {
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
    private static void migrateV5(SharedPreferences p) {
        try {
            JSONArray array = new JSONArray(p.getString(KEY_WORK, "[]"));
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

    private static boolean isLegacyWeekKey(String key) {
        return key != null && key.length() == 10
                && key.charAt(4) == '-' && key.charAt(7) == '-'
                && Character.isDigit(key.charAt(8));
    }

    /** Weekly work boxes used to be keyed by Sunday; move those keys to Monday. */
    private static void migrateV4(SharedPreferences p) {
        try {
            JSONArray array = new JSONArray(p.getString(KEY_WORK, "[]"));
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

    private static JSONArray migrateTasks(SharedPreferences p) {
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

    private static JSONArray migrateNotes(SharedPreferences p) {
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

    private static void migrateV3(SharedPreferences p) {
        if (!p.contains(KEY_CATEGORIES)) {
            p.edit().putString(KEY_CATEGORIES, buildCategories(p).toString()).commit();
        }
        if (!p.contains(KEY_WORK)) {
            p.edit().putString(KEY_WORK, migrateGoalsToWork(p).toString()).commit();
        }
        p.edit().putBoolean(KEY_MIGRATED_V3, true).commit();
    }

    private static JSONArray buildCategories(SharedPreferences p) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (String name : Categories.DEFAULT_NAMES) {
            names.add(name);
        }
        try {
            JSONArray tasks = new JSONArray(p.getString(KEY_TASKS, "[]"));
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

    private static JSONArray migrateGoalsToWork(SharedPreferences p) {
        JSONArray out = new JSONArray();
        java.util.Calendar now = java.util.Calendar.getInstance();
        String monthKey = Dates.monthKey(now.get(java.util.Calendar.YEAR),
                now.get(java.util.Calendar.MONTH));
        String weekKey = Dates.key(Dates.weekStart(Dates.today()).getTime());
        copyGoals(p, "monthly", WorkItem.MONTHLY, monthKey, out);
        copyGoals(p, "weekly", WorkItem.WEEKLY, weekKey, out);
        return out;
    }

    private static void copyGoals(SharedPreferences p, String bucket, String type,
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
            JSONArray array = new JSONArray(prefs(context).getString(KEY_TASKS, "[]"));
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

    static void saveTasks(Context context, List<Task> tasks) {
        JSONArray array = new JSONArray();
        for (Task task : tasks) {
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
                Warn.log("Store.saveTasks", failure);
            }
            array.put(item);
        }
        prefs(context).edit().putString(KEY_TASKS, array.toString()).apply();
        Widgets.refresh(context);
    }

    static ArrayList<Category> loadCategories(Context context) {
        ensureMigrated(context);
        ArrayList<Category> categories = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(context).getString(KEY_CATEGORIES, "[]"));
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
        prefs(context).edit().putString(KEY_CATEGORIES, array.toString()).apply();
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
            JSONArray array = new JSONArray(prefs(context).getString(KEY_NOTES, "[]"));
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
        prefs(context).edit().putString(KEY_NOTES, array.toString()).apply();
    }

    /** Notes are saved and exported with the same shape so a backup never loses stamps. */
    private static JSONObject noteJson(Note note) throws JSONException {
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

    static ArrayList<Event> loadEvents(Context context) {
        ensureMigrated(context);
        ArrayList<Event> events = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(context).getString(KEY_EVENTS, "[]"));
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
        prefs(context).edit().putString(KEY_EVENTS, array.toString()).apply();
        Widgets.refresh(context);
    }

    /** Events are saved and exported with the same shape so a backup never loses fields. */
    private static JSONObject eventJson(Event event) throws JSONException {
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
            JSONArray array = new JSONArray(prefs(context).getString(KEY_WORK, "[]"));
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
                items.add(new WorkItem(
                        item.optString("id", newId()),
                        item.optString("text", ""),
                        item.optString("type", WorkItem.DAILY),
                        checks,
                        days));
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
            } catch (JSONException failure) {
                Warn.log("Store.saveWorkItems", failure);
            }
            array.put(item);
        }
        prefs(context).edit().putString(KEY_WORK, array.toString()).apply();
    }

    static ArrayList<Goal> loadGoals(Context context, String bucket) {
        ensureMigrated(context);
        ArrayList<Goal> goals = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(context).getString(goalKey(bucket), "[]"));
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
        prefs(context).edit().putString(goalKey(bucket), array.toString()).apply();
    }

    private static String goalKey(String bucket) {
        return "goals_" + bucket;
    }

    static ArrayList<Habit> loadHabits(Context context) {
        ensureMigrated(context);
        ArrayList<Habit> habits = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(context).getString(KEY_HABITS, "[]"));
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
        prefs(context).edit().putString(KEY_HABITS, array.toString()).apply();
    }

    static HashMap<String, HashSet<Integer>> loadMonthChecks(Context context, String monthKey) {
        ensureMigrated(context);
        return loadMonthDays(context, KEY_HABIT_CHECKS, monthKey);
    }

    static HashMap<String, HashSet<Integer>> loadMonthMissed(Context context, String monthKey) {
        ensureMigrated(context);
        return loadMonthDays(context, KEY_HABIT_MISSED, monthKey);
    }

    private static HashMap<String, HashSet<Integer>> loadMonthDays(Context context,
                                                                   String storeKey,
                                                                   String monthKey) {
        HashMap<String, HashSet<Integer>> result = new HashMap<>();
        try {
            JSONObject root = new JSONObject(prefs(context).getString(storeKey, "{}"));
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

    private static void setMonthDay(Context context, String storeKey, String monthKey,
                                    String habitId, int day, boolean present) {
        try {
            JSONObject root = new JSONObject(prefs(context).getString(storeKey, "{}"));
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
            prefs(context).edit().putString(storeKey, root.toString()).apply();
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

    private static void removeHabitFromStore(Context context, String storeKey, String habitId) {
        try {
            JSONObject root = new JSONObject(prefs(context).getString(storeKey, "{}"));
            Iterator<String> months = root.keys();
            while (months.hasNext()) {
                String monthKey = months.next();
                JSONObject month = root.optJSONObject(monthKey);
                if (month != null) {
                    month.remove(habitId);
                }
            }
            prefs(context).edit().putString(storeKey, root.toString()).apply();
        } catch (JSONException failure) {
            Warn.log("Store.removeHabitFromStore", failure);
        }
    }

    static String earliestHabitCheckMonth(Context context) {
        ensureMigrated(context);
        String earliest = null;
        try {
            JSONObject root = new JSONObject(prefs(context).getString(KEY_HABIT_CHECKS, "{}"));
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
        return prefs(context).getString(KEY_HABIT_CHECKS, "{}");
    }

    static String rawHabitMissed(Context context) {
        ensureMigrated(context);
        return prefs(context).getString(KEY_HABIT_MISSED, "{}");
    }

    static void restoreHabitChecks(Context context, String json) {
        prefs(context).edit().putString(KEY_HABIT_CHECKS, json).apply();
    }

    static void restoreHabitMissed(Context context, String json) {
        prefs(context).edit().putString(KEY_HABIT_MISSED, json).apply();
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
            return MyProfile.fromJson(new JSONObject(
                    prefs(context).getString(KEY_MY_PROFILE, "{}")));
        } catch (JSONException e) {
            return new MyProfile();
        }
    }

    static void saveMyProfile(Context context, MyProfile profile) {
        prefs(context).edit().putString(KEY_MY_PROFILE, profile.toJson().toString()).apply();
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
            return Account.fromJson(new JSONObject(raw));
        } catch (JSONException e) {
            return null;
        }
    }

    static void saveAccount(Context context, Account account) {
        try {
            prefs(context).edit().putString(KEY_ACCOUNT, account.toJson().toString()).apply();
        } catch (JSONException e) {
            prefs(context).edit().remove(KEY_ACCOUNT).apply();
        }
    }

    static void clearAccount(Context context) {
        prefs(context).edit().remove(KEY_ACCOUNT).apply();
    }

    static ArrayList<KhataEntry> loadKhata(Context context) {
        ArrayList<KhataEntry> entries = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(context).getString(KEY_KHATA, "[]"));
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
        prefs(context).edit().putString(KEY_KHATA, array.toString()).apply();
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

    private static void deleteRecursive(File file) {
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

    static String exportJson(Context context) {
        ensureMigrated(context);
        JSONObject root = new JSONObject();
        try {
            root.put("app", "CBL Life Manager");
            root.put("version", BACKUP_VERSION);
            root.put("exportedAt", System.currentTimeMillis());
            root.put("profileName", getProfileName(context));

            JSONArray categories = new JSONArray();
            for (Category category : loadCategories(context)) {
                JSONObject item = new JSONObject();
                item.put("name", category.name);
                item.put("color", category.color);
                item.put("icon", category.icon);
                categories.put(item);
            }
            root.put("categories", categories);

            JSONArray tasks = new JSONArray();
            for (Task task : loadTasks(context)) {
                JSONObject item = new JSONObject();
                item.put("id", task.id);
                item.put("text", task.text);
                item.put("done", task.done);
                item.put("category", task.category);
                item.put("date", task.date);
                item.put("time", task.time);
                item.put("priority", task.priority);
                item.put("repeat", task.repeat);
                item.put("reminderMinutes", task.reminderMinutes);
                tasks.put(item);
            }
            root.put("tasks", tasks);

            JSONArray events = new JSONArray();
            for (Event event : loadEvents(context)) {
                events.put(eventJson(event));
            }
            root.put("events", events);

            JSONArray notes = new JSONArray();
            for (Note note : loadNotes(context)) {
                notes.put(noteJson(note));
            }
            root.put("notes", notes);

            JSONArray habits = new JSONArray();
            for (Habit habit : loadHabits(context)) {
                JSONObject item = new JSONObject();
                item.put("id", habit.id);
                item.put("name", habit.name);
                habits.put(item);
            }
            root.put("habits", habits);

            JSONArray work = new JSONArray();
            for (WorkItem workItem : loadWorkItems(context)) {
                JSONObject item = new JSONObject();
                item.put("id", workItem.id);
                item.put("text", workItem.text);
                item.put("type", workItem.type);
                item.put("days", workItem.days);
                JSONObject checks = new JSONObject();
                for (String key : workItem.checks.keySet()) {
                    checks.put(key, true);
                }
                item.put("checks", checks);
                work.put(item);
            }
            root.put("workItems", work);

            JSONArray lifetime = new JSONArray();
            for (Goal goal : loadGoals(context, "lifetime")) {
                JSONObject item = new JSONObject();
                item.put("id", goal.id);
                item.put("text", goal.text);
                item.put("done", goal.done);
                lifetime.put(item);
            }
            root.put("lifetimeGoals", lifetime);

            root.put("habitChecks",
                    new JSONObject(prefs(context).getString(KEY_HABIT_CHECKS, "{}")));
            root.put("habitMissed",
                    new JSONObject(prefs(context).getString(KEY_HABIT_MISSED, "{}")));
            root.put("myProfile",
                    new JSONObject(prefs(context).getString(KEY_MY_PROFILE, "{}")));

            JSONArray khata = new JSONArray();
            for (KhataEntry entry : loadKhata(context)) {
                khata.put(entry.toJson());
            }
            root.put("khata", khata);
        } catch (JSONException failure) {
            Warn.log("Store.exportJson", failure);
        }
        try {
            return root.toString(2);
        } catch (JSONException e) {
            return root.toString();
        }
    }

    static boolean isBackupJson(String json) {
        return parseBackup(json) != null;
    }

    private static JSONObject parseBackup(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(json);
            int version = root.optInt("version", 0);
            if (!"CBL Life Manager".equals(root.optString("app", ""))
                    || version < 1 || version > BACKUP_VERSION) {
                return null;
            }
            return root;
        } catch (JSONException e) {
            return null;
        }
    }

    /**
     * Replaces everything stored with a backup written by exportJson. Attachment files
     * stay on the phone because the JSON only carries their paths.
     */
    static boolean importJson(Context context, String json) {
        JSONObject root = parseBackup(json);
        if (root == null) {
            return false;
        }
        Snapshots.beforeBulkChange(context);
        SharedPreferences.Editor editor = prefs(context).edit();
        JSONArray categories = root.optJSONArray("categories");
        if (categories == null) {
            categories = new JSONArray();
        }
        normalizeCategoryColors(categories);
        editor.putString(KEY_CATEGORIES, categories.toString());
        putArray(editor, root, "tasks", KEY_TASKS);
        putArray(editor, root, "notes", KEY_NOTES);
        putArray(editor, root, "events", KEY_EVENTS);
        putArray(editor, root, "habits", KEY_HABITS);
        putArray(editor, root, "workItems", KEY_WORK);
        putArray(editor, root, "lifetimeGoals", goalKey("lifetime"));
        putArray(editor, root, "khata", KEY_KHATA);
        putObject(editor, root, "habitChecks", KEY_HABIT_CHECKS);
        putObject(editor, root, "habitMissed", KEY_HABIT_MISSED);
        putObject(editor, root, "myProfile", KEY_MY_PROFILE);
        editor.putString(KEY_PROFILE_NAME, root.optString("profileName",
                context.getString(R.string.settings_default_name)));
        // A backup is already in the current shape, so no migration may run over it.
        editor.putBoolean(KEY_MIGRATED, true);
        editor.putBoolean(KEY_MIGRATED_V3, true);
        editor.putBoolean(KEY_MIGRATED_V4, true);
        editor.putBoolean(KEY_MIGRATED_V5, true);
        editor.putBoolean(KEY_MIGRATED_V6, true);
        editor.apply();
        Widgets.refresh(context);
        return true;
    }

    private static void putArray(SharedPreferences.Editor editor, JSONObject root,
                                 String field, String storeKey) {
        JSONArray value = root.optJSONArray(field);
        editor.putString(storeKey, value == null ? "[]" : value.toString());
    }

    private static void putObject(SharedPreferences.Editor editor, JSONObject root,
                                  String field, String storeKey) {
        JSONObject value = root.optJSONObject(field);
        editor.putString(storeKey, value == null ? "{}" : value.toString());
    }
}
