package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Handles seamless, background Google Drive appDataFolder backup sync and restore.
 * Supports auto-sync, retry on network reconnection, and transparent token refresh.
 */
public final class DriveSync {

    private static final String PREFS = "cbl_store";
    private static final String KEY_DRIVE_AUTO_SYNC = "drive_auto_sync_enabled";
    private static final String KEY_DRIVE_LAST_SYNC = "drive_last_sync_time";
    private static final String KEY_DRIVE_LAST_STATUS = "drive_last_status";
    private static final String KEY_DRIVE_PENDING_RETRY = "drive_pending_retry";

    private static final String BACKUP_FILE_NAME = "cbl_life_manager_backup.json";
    private static final String DRIVE_FILES_URL =
            "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=name+%3D+%27"
                    + BACKUP_FILE_NAME + "%27+and+trashed+%3D+false&fields=files(id,name,modifiedTime)";
    private static final String DRIVE_UPLOAD_URL =
            "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler UI_HANDLER = new Handler(Looper.getMainLooper());

    public interface SyncCallback {
        void onComplete(boolean success, String message);
    }

    public interface RestoreCallback {
        void onComplete(boolean success, String message);
    }

    private DriveSync() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isAutoSyncEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DRIVE_AUTO_SYNC, true);
    }

    public static void setAutoSyncEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_DRIVE_AUTO_SYNC, enabled).apply();
    }

    public static long getLastSyncTime(Context context) {
        return prefs(context).getLong(KEY_DRIVE_LAST_SYNC, 0);
    }

    public static String getLastStatus(Context context) {
        return prefs(context).getString(KEY_DRIVE_LAST_STATUS, "");
    }

    public static boolean isPendingRetry(Context context) {
        return prefs(context).getBoolean(KEY_DRIVE_PENDING_RETRY, false);
    }

    private static void setPendingRetry(Context context, boolean pending) {
        prefs(context).edit().putBoolean(KEY_DRIVE_PENDING_RETRY, pending).apply();
    }

    /**
     * Checks if a pending sync needs to be executed when network is reconnected or app opens.
     */
    public static void checkPendingRetry(final Context context) {
        if (!isPendingRetry(context) || !isAutoSyncEnabled(context)) {
            return;
        }
        if (Store.loadAccount(context) == null || !Google.isOnline(context)) {
            return;
        }
        syncNow(context, null);
    }

    private static final Handler SYNC_HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable debouncedSyncRunnable = null;

    /**
     * Schedules a debounced background cloud sync (1.5s delay) whenever tasks or records change.
     */
    public static synchronized void scheduleAutoSync(final Context context) {
        if (!isAutoSyncEnabled(context) || Store.loadAccount(context) == null) {
            return;
        }
        if (debouncedSyncRunnable != null) {
            SYNC_HANDLER.removeCallbacks(debouncedSyncRunnable);
        }
        final Context appContext = context.getApplicationContext();
        debouncedSyncRunnable = new Runnable() {
            @Override
            public void run() {
                maybeAutoSync(appContext);
            }
        };
        SYNC_HANDLER.postDelayed(debouncedSyncRunnable, 1500L);
    }

    /**
     * Triggered after local snapshot or change. Checks conditions and auto-syncs.
     */
    public static void maybeAutoSync(final Context context) {
        if (!isAutoSyncEnabled(context) || Store.loadAccount(context) == null) {
            return;
        }
        if (!Google.isOnline(context)) {
            setPendingRetry(context, true);
            prefs(context).edit()
                    .putString(KEY_DRIVE_LAST_STATUS, "Offline — pending sync when connected")
                    .apply();
            return;
        }
        syncNow(context, null);
    }

    /**
     * Called immediately after user signs in.
     * Retrieves previous tasks from Google Drive if available, restoring their account state!
     */
    public static void syncOnLogin(final Context context, final SyncCallback callback) {
        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String token = Google.getValidAccessToken(appContext);
                    if (TextUtils.isEmpty(token)) {
                        notifySync(callback, false, "Could not acquire Google token");
                        return;
                    }

                    // Check if file already exists in appDataFolder
                    String searchResponse = Google.get(DRIVE_FILES_URL, token);
                    JSONObject searchResult = new JSONObject(searchResponse);
                    JSONArray files = searchResult.optJSONArray("files");

                    if (files != null && files.length() > 0) {
                        // Cloud backup exists! Download and restore user's tasks and data.
                        String fileId = files.getJSONObject(0).getString("id");
                        String downloadUrl = "https://www.googleapis.com/drive/v3/files/"
                                + fileId + "?alt=media";
                        String downloaded = Google.get(downloadUrl, token);
                        if (!BackupStore.fitsLimit(downloaded)) {
                            // Do not try to open a huge file on a phone; say why instead.
                            String message = tooLargeToOpenMessage();
                            prefs(appContext).edit()
                                    .putString(KEY_DRIVE_LAST_STATUS, message)
                                    .apply();
                            notifySync(callback, false, message);
                            return;
                        }
                        String downloadedJson = decryptCloud(appContext, downloaded);
                        if (downloadedJson == null) {
                            // Locked cloud file and no working password on this phone.
                            // Never overwrite it with the (possibly empty) local store.
                            prefs(appContext).edit()
                                    .putString(KEY_DRIVE_LAST_STATUS, "Drive backup is locked. Enter your Drive password in Settings.")
                                    .apply();
                            notifySync(callback, false, "Drive backup is locked. Enter your Drive password in Settings.");
                            return;
                        }

                        if (Store.isBackupJson(downloadedJson)) {
                            Store.mergeBackupJson(appContext, downloadedJson);
                            scheduleAutoSync(appContext);
                            long now = System.currentTimeMillis();
                            prefs(appContext).edit()
                                    .putLong(KEY_DRIVE_LAST_SYNC, now)
                                    .putString(KEY_DRIVE_LAST_STATUS, "Restored and merged with Google Drive")
                                    .putBoolean(KEY_DRIVE_PENDING_RETRY, false)
                                    .apply();
                            notifySync(callback, true, "Account data intelligently merged with Google Drive");
                            return;
                        }
                    }

                    // No existing backup in Drive; push current local data to initialize cloud
                    syncNow(appContext, callback);
                } catch (Exception e) {
                    Warn.log("DriveSync.syncOnLogin", e);
                    notifySync(callback, false, cleanErrorMessage(e));
                }
            }
        });
    }

    /**
     * Syncs the current local database backup to Google Drive appDataFolder.
     */
    public static void syncNow(final Context context, final SyncCallback callback) {
        syncNow(context, callback, null);
    }

    /**
     * Saves the typed password on this phone, then syncs. The password is saved only
     * after it opened the cloud file that is already there, so a wrong password never
     * replaces a good one and never overwrites a backup it cannot read.
     */
    public static void syncNow(final Context context, final SyncCallback callback, final char[] password) {
        syncNowInternal(context, callback, password);
    }

    private static void syncNowInternal(final Context context, final SyncCallback callback, final char[] typedPassword) {
        final Context appContext = context.getApplicationContext();
        final char[] typed = typedPassword != null && typedPassword.length > 0
                ? typedPassword.clone() : null;
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    if (Store.loadAccount(appContext) == null) {
                        notifySync(callback, false, "Not signed in to Google");
                        return;
                    }
                    if (!Google.isOnline(appContext)) {
                        setPendingRetry(appContext, true);
                        prefs(appContext).edit()
                                .putString(KEY_DRIVE_LAST_STATUS, "Offline — will sync when connected")
                                .apply();
                        notifySync(callback, false, "Device offline. Will sync when connected.");
                        return;
                    }

                    String token = Google.getValidAccessToken(appContext);
                    if (TextUtils.isEmpty(token)) {
                        notifySync(callback, false, "Could not refresh Google token");
                        return;
                    }

                    char[] drivePassword = typed != null ? typed : DrivePassword.load(appContext);
                    if (drivePassword == null || drivePassword.length == 0) {
                        failSync(appContext, callback, "Set a Drive backup password in Settings first");
                        return;
                    }

                    // Check if file already exists in appDataFolder.
                    String searchResponse = Google.get(DRIVE_FILES_URL, token);
                    JSONObject searchResult = new JSONObject(searchResponse);
                    JSONArray files = searchResult.optJSONArray("files");
                    String existingId = null;
                    if (files != null && files.length() > 0) {
                        existingId = files.getJSONObject(0).getString("id");
                        String downloaded = Google.get("https://www.googleapis.com/drive/v3/files/"
                                + existingId + "?alt=media", token);
                        if (EncryptedBackup.isEncrypted(downloaded == null ? "" : downloaded.trim())) {
                            try {
                                EncryptedBackup.decrypt(downloaded.trim(), drivePassword);
                            } catch (Exception wrongPassword) {
                                Warn.log("DriveSync.syncNow.locked", wrongPassword);
                                failSync(appContext, callback,
                                        "Drive backup is locked with a different password. Enter the password used for that backup.");
                                return;
                            }
                        }
                    }

                    if (typed != null) {
                        DrivePassword.save(appContext, typed);
                    }

                    String json = Store.exportJson(appContext);
                    if (!BackupStore.fitsLimit(json)
                            || BackupStore.lockedSize(BackupStore.utf8Bytes(json))
                                    > BackupStore.MAX_BACKUP_BYTES) {
                        // Same limit as import: never upload a backup the app cannot open.
                        // Checked before encrypting so 40+ MB is not copied in memory for nothing.
                        Arrays.fill(drivePassword, '\0');
                        failSync(appContext, callback, tooLargeForDriveMessage());
                        return;
                    }
                    String locked;
                    try {
                        locked = EncryptedBackup.encrypt(json, drivePassword);
                    } finally {
                        Arrays.fill(drivePassword, '\0');
                    }
                    if (!BackupStore.fitsLimit(locked)) {
                        // Safety net in case the estimate and the locked size ever differ.
                        failSync(appContext, callback, tooLargeForDriveMessage());
                        return;
                    }
                    byte[] payload = locked.getBytes(StandardCharsets.UTF_8);

                    if (existingId != null) {
                        // Update existing file
                        String updateUrl = "https://www.googleapis.com/upload/drive/v3/files/"
                                + existingId + "?uploadType=media";
                        Google.patchMedia(updateUrl, payload, token);
                    } else {
                        // Create new file in appDataFolder
                        JSONObject meta = new JSONObject();
                        meta.put("name", BACKUP_FILE_NAME);
                        JSONArray parents = new JSONArray();
                        parents.put("appDataFolder");
                        meta.put("parents", parents);
                        Google.postMultipart(DRIVE_UPLOAD_URL, meta.toString(), payload, token);
                    }

                    long now = System.currentTimeMillis();
                    prefs(appContext).edit()
                            .putLong(KEY_DRIVE_LAST_SYNC, now)
                            .putString(KEY_DRIVE_LAST_STATUS, "Synced successfully")
                            .putBoolean(KEY_DRIVE_PENDING_RETRY, false)
                            .apply();

                    notifySync(callback, true, "Synced successfully to Google Drive");
                } catch (Exception e) {
                    Warn.log("DriveSync.syncNow", e);
                    setPendingRetry(appContext, true);
                    String clean = cleanErrorMessage(e);
                    prefs(appContext).edit()
                            .putString(KEY_DRIVE_LAST_STATUS, "Sync failed: " + clean)
                            .apply();
                    notifySync(callback, false, "Sync failed: " + clean);
                }
            }
        });
    }

    /**
     * Downloads latest backup from Google Drive appDataFolder and restores it locally.
     */
    public static void restoreNow(final Context context, final RestoreCallback callback) {
        restoreNow(context, callback, null);
    }

    public static void restoreNow(final Context context, final RestoreCallback callback, final char[] password) {
        restoreNowInternal(context, callback,
                password != null && password.length > 0 ? password.clone() : null);
    }

    private static void restoreNowInternal(final Context context, final RestoreCallback callback,
                                           final char[] typedPassword) {
        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                if (Store.loadAccount(appContext) == null) {
                    notifyRestore(callback, false, "Not signed in to Google");
                    return;
                }
                if (!Google.isOnline(appContext)) {
                    notifyRestore(callback, false, "Internet connection required to restore");
                    return;
                }

                try {
                    String token = Google.getValidAccessToken(appContext);
                    if (TextUtils.isEmpty(token)) {
                        notifyRestore(callback, false, "Could not refresh Google token");
                        return;
                    }

                    String searchResponse = Google.get(DRIVE_FILES_URL, token);
                    JSONObject searchResult = new JSONObject(searchResponse);
                    JSONArray files = searchResult.optJSONArray("files");

                    if (files == null || files.length() == 0) {
                        notifyRestore(callback, false, "No backup file found in Google Drive");
                        return;
                    }

                    String fileId = files.getJSONObject(0).getString("id");
                    String downloadUrl = "https://www.googleapis.com/drive/v3/files/"
                            + fileId + "?alt=media";
                    String downloaded = Google.get(downloadUrl, token);
                    if (!BackupStore.fitsLimit(downloaded)) {
                        notifyRestore(callback, false, tooLargeToOpenMessage());
                        return;
                    }
                    char[] drivePassword = typedPassword != null ? typedPassword : DrivePassword.load(appContext);
                    String downloadedJson = decryptCloud(downloaded, drivePassword);
                    if (downloadedJson == null) {
                        notifyRestore(callback, false, "Drive backup is locked. Enter your Drive backup password.");
                        return;
                    }
                    // The password opened the backup, so it is safe to keep it as the shortcut.
                    if (typedPassword != null) {
                        DrivePassword.save(appContext, typedPassword);
                    }

                    if (!Store.isBackupJson(downloadedJson)) {
                        notifyRestore(callback, false, "Downloaded backup file is invalid");
                        return;
                    }

                    boolean ok = Store.importJson(appContext, downloadedJson);
                    if (ok) {
                        notifyRestore(callback, true, "Restored successfully from Google Drive");
                    } else {
                        notifyRestore(callback, false, "Could not apply backup to store");
                    }
                } catch (Exception e) {
                    Warn.log("DriveSync.restoreNow", e);
                    String clean = cleanErrorMessage(e);
                    notifyRestore(callback, false, "Restore failed: " + clean);
                }
            }
        });
    }

    /**
     * Plain old cloud files pass through. Locked files open with the password saved
     * on this phone. Returns null when locked and the saved password is missing or wrong.
     */
    private static String decryptCloud(Context context, String downloaded) {
        char[] password = DrivePassword.load(context);
        try {
            return decryptCloud(downloaded, password);
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }

    /** Same as above with a password the caller already has. */
    private static String decryptCloud(String downloaded, char[] password) {
        if (downloaded == null || !EncryptedBackup.isEncrypted(downloaded.trim())) {
            return downloaded;
        }
        if (password == null || password.length == 0) {
            return null;
        }
        try {
            return EncryptedBackup.decrypt(downloaded.trim(), password);
        } catch (Exception e) {
            Warn.log("DriveSync.decryptCloud", e);
            return null;
        }
    }

    /** Clear message when the backup grew past the shared BackupStore size limit. */
    private static String tooLargeForDriveMessage() {
        return "Backup is too large for Drive sync. Limit is "
                + (BackupStore.MAX_BACKUP_BYTES / (1024L * 1024L))
                + " MB. Remove some attachments.";
    }

    private static String tooLargeToOpenMessage() {
        return "Drive backup is too large to open. Limit is "
                + (BackupStore.MAX_BACKUP_BYTES / (1024L * 1024L)) + " MB.";
    }

    private static void failSync(Context appContext, SyncCallback callback, String message) {
        prefs(appContext).edit()
                .putString(KEY_DRIVE_LAST_STATUS, message)
                .apply();
        notifySync(callback, false, message);
    }

    public static String cleanErrorMessage(Throwable t) {
        if (t == null) {
            return "Unknown error";
        }
        String msg = t.getMessage();
        if (msg == null) {
            msg = t.toString();
        }
        if (msg.contains("drive.googleapis.com") || msg.contains("Google Drive API has not been used")
                || msg.contains("SERVICE_DISABLED") || msg.contains("accessNotConfigured") || msg.contains("code\": 403")) {
            return "Google Drive API is disabled in Google Cloud Console. Please enable it.";
        }
        if (msg.contains("401") || msg.contains("invalid_token") || msg.contains("UNAUTHENTICATED")) {
            return "Google sign-in session expired. Please sign out and sign in again.";
        }
        if (msg.contains("Unable to resolve host") || msg.contains("connect timed out") || msg.contains("timeout")) {
            return "Internet connection problem. Please check your network.";
        }
        try {
            if (msg.contains("{") && msg.contains("\"message\"")) {
                int jsonStart = msg.indexOf("{");
                int jsonEnd = msg.lastIndexOf("}");
                if (jsonStart >= 0 && jsonEnd > jsonStart) {
                    JSONObject obj = new JSONObject(msg.substring(jsonStart, jsonEnd + 1));
                    JSONObject err = obj.optJSONObject("error");
                    if (err != null) {
                        String m = err.optString("message", "");
                        if (!m.isEmpty()) {
                            if (m.contains("Google Drive API has not been used")) {
                                return "Google Drive API is disabled in Google Cloud Console. Please enable it.";
                            }
                            return m;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return msg.length() > 80 ? msg.substring(0, 80) + "..." : msg;
    }

    private static void notifySync(final SyncCallback callback, final boolean success, final String message) {
        if (callback == null) {
            return;
        }
        UI_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                callback.onComplete(success, message);
            }
        });
    }

    private static void notifyRestore(final RestoreCallback callback, final boolean success, final String message) {
        if (callback == null) {
            return;
        }
        UI_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                callback.onComplete(success, message);
            }
        });
    }
}
