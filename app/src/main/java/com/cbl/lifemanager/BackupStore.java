package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Backup export, import and merge. Split out of Store so that file stays
 * about loading and saving on this phone.
 */
final class BackupStore {
    /** One file larger than this is left out of the backup, so one photo cannot break it. */
    private static final long MAX_ATTACHMENT_BYTES = 5L * 1024L * 1024L;

    /**
     * Largest backup the app will write, upload or open again, in bytes (40 MB).
     * Photo and voice files are stored as Base64 inside the backup, so a few of them grow
     * the file quickly. Export, Drive sync and both import paths share this one limit and
     * refuse an oversized backup with a clear message, so the app never makes a backup
     * that it cannot restore on a phone later.
     */
    static final long MAX_BACKUP_BYTES = 40L * 1024L * 1024L;

    /** Size of the text written as UTF-8, the same bytes the export or Drive upload would carry. */
    static long utf8Bytes(String text) {
        return text == null ? 0
                : text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    }

    /** True when the text, once written as UTF-8, stays inside the backup size limit. */
    static boolean fitsLimit(String text) {
        return text != null && utf8Bytes(text) <= MAX_BACKUP_BYTES;
    }

    /**
     * Expected size of the locked text for a plain backup of this many UTF-8 bytes.
     * Locking adds the Base64 overhead and the short header, so a plain backup that fits
     * can grow past the limit once locked. Export and Drive sync check this before
     * encrypting, so an oversized backup is refused with a clear message and does not
     * spend 40+ MB of memory on encryption it cannot save.
     */
    static long lockedSize(long jsonBytes) {
        long cipherBytes = jsonBytes + 16L; // GCM tag
        return 4L * ((cipherBytes + 2L) / 3L) + 128L;
    }

    static String exportJson(Context context) {
        Store.ensureMigrated(context);
        JSONObject root = new JSONObject();
        try {
            root.put("app", "CBL Life Manager");
            root.put("version", Store.BACKUP_VERSION);
            root.put("exportedAt", System.currentTimeMillis());
            root.put("profileName", Store.getProfileName(context));

            JSONArray categories = new JSONArray();
            for (Category category : Store.loadCategories(context)) {
                JSONObject item = new JSONObject();
                item.put("name", category.name);
                item.put("color", category.color);
                item.put("icon", category.icon);
                categories.put(item);
            }
            root.put("categories", categories);

            JSONArray tasks = new JSONArray();
            for (Task task : Store.loadTasks(context)) {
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
            for (Event event : Store.loadEvents(context)) {
                events.put(Store.eventJson(event));
            }
            root.put("events", events);
            // v8: photo and voice-note files travel inside the password-locked backup,
            // so a restore on a new phone brings the files back, not only their names.
            root.put("attachmentFiles", collectAttachmentFiles(context));

            JSONArray notes = new JSONArray();
            for (Note note : Store.loadNotes(context)) {
                notes.put(Store.noteJson(note));
            }
            root.put("notes", notes);

            JSONArray habits = new JSONArray();
            for (Habit habit : Store.loadHabits(context)) {
                JSONObject item = new JSONObject();
                item.put("id", habit.id);
                item.put("name", habit.name);
                habits.put(item);
            }
            root.put("habits", habits);

            JSONArray work = new JSONArray();
            for (WorkItem workItem : Store.loadWorkItems(context)) {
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
            for (Goal goal : Store.loadGoals(context, "lifetime")) {
                JSONObject item = new JSONObject();
                item.put("id", goal.id);
                item.put("text", goal.text);
                item.put("done", goal.done);
                lifetime.put(item);
            }
            root.put("lifetimeGoals", lifetime);

            root.put("habitChecks",
                    new JSONObject(Store.readPlain(context, Store.KEY_HABIT_CHECKS, "{}")));
            root.put("habitMissed",
                    new JSONObject(Store.readPlain(context, Store.KEY_HABIT_MISSED, "{}")));
            root.put("myProfile", Store.loadMyProfile(context).toJson());

            JSONArray khata = new JSONArray();
            for (KhataEntry entry : Store.loadKhata(context)) {
                khata.put(entry.toJson());
            }
            root.put("khata", khata);

            JSONArray rescue = new JSONArray();
            for (RescueItem item : Store.loadRescueItems(context)) {
                rescue.put(item.toJson());
            }
            root.put("rescue", rescue);

            JSONArray letters = new JSONArray();
            for (Letter item : Store.loadLetters(context)) {
                letters.put(item.toJson());
            }
            root.put("letters", letters);

            JSONArray blackDays = new JSONArray();
            for (String d : Store.loadBlackDays(context)) {
                blackDays.put(d);
            }
            root.put("blackDays", blackDays);

            // Everything below used to be missing, so a restore silently deleted it.
            JSONArray expiries = new JSONArray();
            for (Expiry expiry : Store.loadExpiries(context)) {
                expiries.put(expiry.toJson());
            }
            root.put("expiries", expiries);

            root.put("docFavourites", new JSONArray(Store.loadDocFavourites(context)));
            root.put("medicalCard", Store.isMedicalCardOn(context));
            root.put("profileAvatarPath", Store.getProfileAvatarPath(context));

            JSONArray scheduledCalls = new JSONArray();
            for (ScheduledCalls.Item call : ScheduledCalls.load(context)) {
                scheduledCalls.put(call.toJson());
            }
            root.put("scheduledCalls", scheduledCalls);

            // v7: daily spending and the monthly limit travel with the rest of the data.
            JSONArray expenses = new JSONArray();
            for (Expense expense : Expenses.load(context)) {
                expenses.put(expense.toJson());
            }
            root.put("expenses", expenses);
            root.put("expenseBudget", Expenses.budget(context));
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
                    || version < 1 || version > Store.BACKUP_VERSION) {
                return null;
            }
            return root;
        } catch (JSONException e) {
            return null;
        }
    }

    /**
     * Replaces everything stored with a backup written by exportJson. Attachment files
     * embedded in the backup come back with it (v8); older backups only carried paths.
     */
    static boolean importJson(Context context, String json) {
        JSONObject root = parseBackup(json);
        if (root == null) {
            return false;
        }
        Snapshots.beforeBulkChange(context);
        SharedPreferences.Editor editor = Store.prefs(context).edit();
        JSONArray categories = root.optJSONArray("categories");
        if (categories == null) {
            categories = new JSONArray();
        }
        Store.normalizeCategoryColors(categories);
        editor.putString(Store.KEY_CATEGORIES, VaultCrypto.encrypt(context, categories.toString()));
        putArray(context, editor, root, "tasks", Store.KEY_TASKS);
        putArray(context, editor, root, "notes", Store.KEY_NOTES);
        putArray(context, editor, root, "events", Store.KEY_EVENTS);
        putArray(context, editor, root, "habits", Store.KEY_HABITS);
        putArray(context, editor, root, "workItems", Store.KEY_WORK);
        putArray(context, editor, root, "lifetimeGoals", Store.goalKey("lifetime"));
        putArray(context, editor, root, "khata", Store.KEY_KHATA);
        putArray(context, editor, root, "rescue", Store.KEY_RESCUE);
        putArray(context, editor, root, "letters", Store.KEY_LETTERS);
        putArray(context, editor, root, "blackDays", Store.KEY_BLACK_DAYS);
        putObject(context, editor, root, "habitChecks", Store.KEY_HABIT_CHECKS);
        putObject(context, editor, root, "habitMissed", Store.KEY_HABIT_MISSED);
        putObject(context, editor, root, "myProfile", Store.KEY_MY_PROFILE);
        putArray(context, editor, root, "expiries", Store.KEY_EXPIRIES);
        putArray(context, editor, root, "scheduledCalls", ScheduledCalls.KEY);
        putArray(context, editor, root, "expenses", Expenses.storeKey());
        editor.putLong("expense_budget_v1", root.optLong("expenseBudget", 0L));
        JSONArray docFavourites = root.optJSONArray("docFavourites");
        editor.putString(Store.KEY_DOC_FAVS,
                docFavourites == null ? "[]" : docFavourites.toString());
        editor.putBoolean(Store.KEY_MEDICAL, root.optBoolean("medicalCard", false));
        editor.putString(Store.KEY_AVATAR_PATH, root.optString("profileAvatarPath", ""));
        editor.putString(Store.KEY_PROFILE_NAME, root.optString("profileName",
                context.getString(R.string.settings_default_name)));
        // A backup is already in the current shape, so no migration may run over it.
        editor.putBoolean(Store.KEY_MIGRATED, true);
        editor.putBoolean(Store.KEY_MIGRATED_V3, true);
        editor.putBoolean(Store.KEY_MIGRATED_V4, true);
        editor.putBoolean(Store.KEY_MIGRATED_V5, true);
        editor.putBoolean(Store.KEY_MIGRATED_V6, true);
        editor.putBoolean(Store.KEY_MIGRATED_V7, true);
        editor.apply();
        restoreAttachmentFiles(context, root);
        Widgets.refresh(context);
        return true;
    }

    /**
     * Intelligently merges a cloud backup with current local device records.
     * Union of IDs ensures neither local un-synced creations nor cloud records are lost.
     */
    static boolean mergeBackupJson(Context context, String json) {
        JSONObject root = parseBackup(json);
        if (root == null) {
            return false;
        }
        Snapshots.beforeBulkChange(context);

        // 1. Merge Tasks
        ArrayList<Task> localTasks = Store.loadTasks(context);
        HashSet<String> localTaskIds = new HashSet<>();
        for (Task t : localTasks) {
            localTaskIds.add(t.id);
        }
        JSONArray cloudTasks = root.optJSONArray("tasks");
        if (cloudTasks != null) {
            for (int i = 0; i < cloudTasks.length(); i++) {
                try {
                    JSONObject item = cloudTasks.getJSONObject(i);
                    Task ct = parseTaskJson(item);
                    // A record deleted here must not come back from the other device.
                    if (!Trash.isDeleted(context, ct.id) && !localTaskIds.contains(ct.id)) {
                        localTasks.add(ct);
                        localTaskIds.add(ct.id);
                    }
                } catch (JSONException ignored) {}
            }
            Store.saveTasks(context, localTasks);
        }

        // 2. Merge Notes
        ArrayList<Note> localNotes = Store.loadNotes(context);
        HashSet<String> localNoteIds = new HashSet<>();
        for (Note n : localNotes) {
            localNoteIds.add(n.id);
        }
        JSONArray cloudNotes = root.optJSONArray("notes");
        if (cloudNotes != null) {
            for (int i = 0; i < cloudNotes.length(); i++) {
                try {
                    JSONObject item = cloudNotes.getJSONObject(i);
                    Note cn = parseNoteJson(item);
                    if (!Trash.isDeleted(context, cn.id) && !localNoteIds.contains(cn.id)) {
                        localNotes.add(cn);
                        localNoteIds.add(cn.id);
                    }
                } catch (JSONException ignored) {}
            }
            Store.saveNotes(context, localNotes);
        }

        // 3. Merge Events
        ArrayList<Event> localEvents = Store.loadEvents(context);
        HashSet<String> localEventIds = new HashSet<>();
        for (Event e : localEvents) {
            localEventIds.add(e.id);
        }
        JSONArray cloudEvents = root.optJSONArray("events");
        if (cloudEvents != null) {
            for (int i = 0; i < cloudEvents.length(); i++) {
                try {
                    JSONObject item = cloudEvents.getJSONObject(i);
                    Event ce = parseEventJson(item);
                    if (!Trash.isDeleted(context, ce.id) && !localEventIds.contains(ce.id)) {
                        localEvents.add(ce);
                        localEventIds.add(ce.id);
                    }
                } catch (JSONException ignored) {}
            }
            Store.saveEvents(context, localEvents);
        }

        // 4. Merge Black Days
        HashSet<String> localBlackDays = Store.loadBlackDays(context);
        JSONArray cloudBlack = root.optJSONArray("blackDays");
        if (cloudBlack != null) {
            for (int i = 0; i < cloudBlack.length(); i++) {
                String d = cloudBlack.optString(i, "").trim();
                if (!d.isEmpty()) {
                    localBlackDays.add(d);
                }
            }
            Store.saveBlackDays(context, localBlackDays);
        }

        // 5. Merge Khata
        ArrayList<KhataEntry> localKhata = Store.loadKhata(context);
        HashSet<String> localKhataIds = new HashSet<>();
        for (KhataEntry k : localKhata) {
            localKhataIds.add(k.id);
        }
        JSONArray cloudKhata = root.optJSONArray("khata");
        if (cloudKhata != null) {
            for (int i = 0; i < cloudKhata.length(); i++) {
                try {
                    KhataEntry ck = KhataEntry.fromJson(cloudKhata.getJSONObject(i));
                    if (!Trash.isDeleted(context, ck.id) && !localKhataIds.contains(ck.id)) {
                        localKhata.add(ck);
                        localKhataIds.add(ck.id);
                    }
                } catch (JSONException ignored) {}
            }
            Store.saveKhata(context, localKhata);
        }

        // 6. Merge Expiries
        ArrayList<Expiry> localExpiries = Store.loadExpiries(context);
        HashSet<String> localExpIds = new HashSet<>();
        for (Expiry x : localExpiries) {
            localExpIds.add(x.id);
        }
        JSONArray cloudExp = root.optJSONArray("expiries");
        if (cloudExp != null) {
            for (int i = 0; i < cloudExp.length(); i++) {
                try {
                    Expiry cx = Expiry.fromJson(cloudExp.getJSONObject(i));
                    if (!Trash.isDeleted(context, cx.id) && !localExpIds.contains(cx.id)) {
                        localExpiries.add(cx);
                        localExpIds.add(cx.id);
                    }
                } catch (JSONException ignored) {}
            }
            Store.saveExpiries(context, localExpiries);
        }

        // 7. Merge Profile
        MyProfile localProfile = Store.loadMyProfile(context);
        JSONObject cloudProfJson = root.optJSONObject("myProfile");
        if (cloudProfJson != null) {
            MyProfile cloudProfile = MyProfile.fromJson(cloudProfJson);
            if (TextUtils.isEmpty(localProfile.name)) localProfile.name = cloudProfile.name;
            if (TextUtils.isEmpty(localProfile.dob)) localProfile.dob = cloudProfile.dob;
            if (TextUtils.isEmpty(localProfile.bloodGroup)) localProfile.bloodGroup = cloudProfile.bloodGroup;
            if (TextUtils.isEmpty(localProfile.phone)) localProfile.phone = cloudProfile.phone;
            if (TextUtils.isEmpty(localProfile.email)) localProfile.email = cloudProfile.email;
            if (TextUtils.isEmpty(localProfile.address)) localProfile.address = cloudProfile.address;
            if (TextUtils.isEmpty(localProfile.profession)) localProfile.profession = cloudProfile.profession;
            if (TextUtils.isEmpty(localProfile.education)) localProfile.education = cloudProfile.education;
            if (TextUtils.isEmpty(localProfile.allergies)) localProfile.allergies = cloudProfile.allergies;
            if (TextUtils.isEmpty(localProfile.medicines)) localProfile.medicines = cloudProfile.medicines;
            if (TextUtils.isEmpty(localProfile.doctorName)) localProfile.doctorName = cloudProfile.doctorName;
            if (TextUtils.isEmpty(localProfile.doctorPhone)) localProfile.doctorPhone = cloudProfile.doctorPhone;
            if (TextUtils.isEmpty(localProfile.emergencyName)) localProfile.emergencyName = cloudProfile.emergencyName;
            if (TextUtils.isEmpty(localProfile.emergencyPhone)) localProfile.emergencyPhone = cloudProfile.emergencyPhone;
            Store.saveMyProfile(context, localProfile);
        }

        // 8. Merge document favourites, the medical card switch, the avatar and reminders.
        // These were exported but never merged, so a Drive restore silently dropped them.
        JSONArray cloudFavourites = root.optJSONArray("docFavourites");
        if (cloudFavourites != null) {
            LinkedHashSet<String> favourites = new LinkedHashSet<>(Store.loadDocFavourites(context));
            for (int i = 0; i < cloudFavourites.length(); i++) {
                String path = cloudFavourites.optString(i, "");
                if (!path.isEmpty()) {
                    favourites.add(path);
                }
            }
            Store.prefs(context).edit()
                    .putString(Store.KEY_DOC_FAVS, new JSONArray(favourites).toString())
                    .apply();
        }
        if (root.has("medicalCard")) {
            // The card is on if either side had it on; a restore must not switch it off.
            Store.prefs(context).edit()
                    .putBoolean(Store.KEY_MEDICAL,
                            root.optBoolean("medicalCard", false) || Store.isMedicalCardOn(context))
                    .apply();
        }
        String cloudAvatar = root.optString("profileAvatarPath", "");
        if (TextUtils.isEmpty(Store.getProfileAvatarPath(context)) && !TextUtils.isEmpty(cloudAvatar)) {
            Store.prefs(context).edit().putString(Store.KEY_AVATAR_PATH, cloudAvatar).apply();
        }

        JSONArray cloudCalls = root.optJSONArray("scheduledCalls");
        if (cloudCalls != null) {
            ArrayList<ScheduledCalls.Item> localCalls = ScheduledCalls.load(context);
            HashSet<String> callIds = new HashSet<>();
            for (ScheduledCalls.Item call : localCalls) {
                callIds.add(call.id);
            }
            boolean added = false;
            for (int i = 0; i < cloudCalls.length(); i++) {
                try {
                    ScheduledCalls.Item call = ScheduledCalls.Item.fromJson(cloudCalls.getJSONObject(i));
                    if (call != null && !callIds.contains(call.id)) {
                        localCalls.add(call);
                        callIds.add(call.id);
                        added = true;
                    }
                } catch (JSONException ignored) {
                }
            }
            if (added) {
                ScheduledCalls.save(context, localCalls);
            }
        }

        // 9. Merge expenses and keep the larger monthly limit.
        JSONArray cloudExpenses = root.optJSONArray("expenses");
        if (cloudExpenses != null) {
            ArrayList<Expense> localExpenses = Expenses.load(context);
            HashSet<String> expenseIds = new HashSet<>();
            for (Expense expense : localExpenses) {
                expenseIds.add(expense.id);
            }
            boolean added = false;
            for (int i = 0; i < cloudExpenses.length(); i++) {
                Expense expense = Expense.fromJson(cloudExpenses.optJSONObject(i));
                if (expense != null && !Trash.isDeleted(context, expense.id)
                        && !expenseIds.contains(expense.id)) {
                    localExpenses.add(expense);
                    expenseIds.add(expense.id);
                    added = true;
                }
            }
            if (added) {
                Expenses.save(context, localExpenses);
            }
        }
        if (root.has("expenseBudget")) {
            long cloudBudget = root.optLong("expenseBudget", 0L);
            if (cloudBudget > Expenses.budget(context)) {
                Expenses.setBudget(context, cloudBudget);
            }
        }

        Widgets.refresh(context);
        restoreAttachmentFiles(context, root);
        return true;
    }

    static Task parseTaskJson(JSONObject item) {
        Task task = new Task(
                item.optString("id", Store.newId()),
                item.optString("text", ""),
                item.optString("category", Categories.HOME),
                item.optString("date", ""),
                item.optBoolean("done", false),
                item.optString("time", ""),
                item.optString("priority", ""),
                item.optString("repeat", ""));
        task.reminderMinutes = item.optInt("reminderMinutes", -1);
        return task;
    }

    static Note parseNoteJson(JSONObject item) {
        return new Note(
                item.optString("id", Store.newId()),
                item.optString("text", ""),
                item.optLong("created", 0),
                item.optLong("updated", 0),
                item.optBoolean("pinned", false));
    }

    static Event parseEventJson(JSONObject item) {
        Event event = new Event(
                item.optString("id", Store.newId()),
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
                for (int j = 0; j < attachments.length(); j++) {
                    JSONObject a = attachments.optJSONObject(j);
                    if (a != null) {
                        Attachment att = Attachment.fromJson(a);
                        if (att != null) event.attachments.add(att);
                    }
                }
            }
        }
        return event;
    }

    private static boolean isSensitive(String storeKey) {
        return Store.isVaultKey(storeKey) || storeKey.startsWith("goals_")
                || Store.KEY_KHATA.equals(storeKey)
                || Store.KEY_ACCOUNT.equals(storeKey)
                || Store.KEY_NOTES.equals(storeKey)
                || Store.KEY_MY_PROFILE.equals(storeKey)
                || Store.KEY_RESCUE.equals(storeKey)
                || Store.KEY_LETTERS.equals(storeKey)
                || Store.KEY_BLACK_DAYS.equals(storeKey)
                || Expenses.storeKey().equals(storeKey);
    }

    private static void putArray(Context context, SharedPreferences.Editor editor, JSONObject root,
                                 String field, String storeKey) {
        JSONArray value = root.optJSONArray(field);
        String str = value == null ? "[]" : value.toString();
        if (isSensitive(storeKey)) {
            str = VaultCrypto.encrypt(context, str);
        }
        editor.putString(storeKey, str);
    }

    private static void putObject(Context context, SharedPreferences.Editor editor, JSONObject root,
                                  String field, String storeKey) {
        JSONObject value = root.optJSONObject(field);
        String str = value == null ? "{}" : value.toString();
        if (isSensitive(storeKey)) {
            str = VaultCrypto.encrypt(context, str);
        }
        editor.putString(storeKey, str);
    }

    /**
     * Every file an event attachment points at, plus the profile avatar and standalone
     * voice notes. Each entry keeps only the file's last path segment, because the full
     * path differs on every phone. A file that is missing, empty, too large or unreadable
     * is left out of the data and marked "skipped": true. The restore then knows there is
     * no real file behind that entry and must not invent one.
     */
    private static JSONArray collectAttachmentFiles(Context context) {
        JSONArray files = new JSONArray();
        HashSet<String> seen = new HashSet<>();
        ArrayList<String> paths = new ArrayList<>();
        try {
            for (Event event : Store.loadEvents(context)) {
                if (event.attachments != null) {
                    for (Attachment a : event.attachments) {
                        if (a != null && !a.path.isEmpty()) {
                            paths.add(a.path);
                        }
                    }
                }
                if (!event.voicePath.isEmpty()) {
                    paths.add(event.voicePath);
                }
                if (!event.imagePath.isEmpty()) {
                    paths.add(event.imagePath);
                }
            }
            String avatar = Store.getProfileAvatarPath(context);
            if (!avatar.isEmpty()) {
                paths.add(avatar);
            }
            for (Store.VoiceNote note : Store.loadVoiceNotes(context)) {
                if (note != null && !note.path.isEmpty()) {
                    paths.add(note.path);
                }
            }
        } catch (RuntimeException failure) {
            Warn.log("BackupStore.collectAttachmentFiles", failure);
        }
        for (String path : paths) {
            try {
                File file = new File(path);
                String name = file.getName();
                if (name.isEmpty() || !seen.add(name)) {
                    continue;
                }
                JSONObject item = new JSONObject();
                item.put("name", name);
                if (!file.isFile() || file.length() == 0 || file.length() > MAX_ATTACHMENT_BYTES) {
                    item.put("skipped", true);
                    files.put(item);
                    continue;
                }
                byte[] bytes = readAll(file);
                if (bytes.length == 0) {
                    // The file vanished or could not be read after the size check.
                    item.put("skipped", true);
                    files.put(item);
                    continue;
                }
                item.put("data", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP));
                files.put(item);
            } catch (JSONException | java.io.IOException | RuntimeException failure) {
                Warn.log("BackupStore.collectAttachmentFiles.item", failure);
            }
        }
        return files;
    }

    /**
     * Writes embedded attachment files back into this phone's attachments folder and
     * rewrites the matching paths in the stored events, avatar and voice notes, so a
     * restored backup never keeps another phone's absolute paths. Old backups without
     * embedded files keep their local paths untouched.
     *
     * A skipped entry was missing, empty or too large when the backup was made and holds
     * no file data. It is never replaced by an empty placeholder file: a 0-byte photo or
     * voice note would look real in the event list and then fail to open. Its path is
     * left alone, so the screen shows its normal "missing attachment" state instead.
     */
    private static void restoreAttachmentFiles(Context context, JSONObject root) {
        JSONArray files = root.optJSONArray("attachmentFiles");
        if (files == null || files.length() == 0) {
            return;
        }
        File dir = Store.attachmentsDir(context);
        HashMap<String, String> rewritten = new HashMap<>();
        for (int i = 0; i < files.length(); i++) {
            try {
                JSONObject item = files.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String name = item.optString("name", "");
                if (name.isEmpty()) {
                    continue;
                }
                if (item.optBoolean("skipped", false) || !item.has("data")) {
                    // No real file data in the backup: do not create anything on disk.
                    continue;
                }
                byte[] bytes = android.util.Base64.decode(
                        item.optString("data", ""), android.util.Base64.NO_WRAP);
                if (bytes.length == 0) {
                    // An empty file is not a photo or a voice note, so do not write one.
                    continue;
                }
                String safeName = name.replace('/', '_').replace('\\', '_');
                File out = new File(dir, safeName);
                FileOutputStream fos = new FileOutputStream(out);
                try {
                    fos.write(bytes);
                } finally {
                    fos.close();
                }
                rewritten.put(name, out.getAbsolutePath());
            } catch (RuntimeException | java.io.IOException failure) {
                Warn.log("BackupStore.restoreAttachmentFiles.item", failure);
            }
        }
        if (rewritten.isEmpty()) {
            return;
        }
        ArrayList<Event> events = Store.loadEvents(context);
        boolean eventsChanged = false;
        for (Event event : events) {
            if (event.attachments != null) {
                for (Attachment a : event.attachments) {
                    String target = a == null ? null : rewritten.get(new File(a.path).getName());
                    if (target != null) {
                        a.path = target;
                        eventsChanged = true;
                    }
                }
            }
            String voice = rewritten.get(new File(event.voicePath).getName());
            if (voice != null) {
                event.voicePath = voice;
                eventsChanged = true;
            }
            String image = rewritten.get(new File(event.imagePath).getName());
            if (image != null) {
                event.imagePath = image;
                eventsChanged = true;
            }
            event.syncLegacyPaths();
        }
        if (eventsChanged) {
            Store.saveEvents(context, events);
        }
        String avatar = Store.getProfileAvatarPath(context);
        String avatarTarget = rewritten.get(new File(avatar).getName());
        if (avatarTarget != null) {
            Store.setProfileAvatarPath(context, avatarTarget);
        }
        ArrayList<Store.VoiceNote> notes = Store.loadVoiceNotes(context);
        boolean notesChanged = false;
        for (Store.VoiceNote note : notes) {
            if (note == null) {
                continue;
            }
            String target = rewritten.get(new File(note.path).getName());
            if (target != null && !target.equals(note.path)) {
                notes.set(notes.indexOf(note), new Store.VoiceNote(
                        note.id, note.title, target, note.durationSec, note.createdAt));
                notesChanged = true;
            }
        }
        if (notesChanged) {
            Store.saveVoiceNotes(context, notes);
        }
    }

    /** Reads the whole file; throws so the caller can mark the entry skipped, not empty. */
    private static byte[] readAll(File file) throws java.io.IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }
}
