package com.cbl.lifemanager;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.os.Build;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;

final class Reminders {
    static final String CHANNEL_ID = "cbl_reminders";
    static final String CHANNEL_POPUP_SOUND = "cbl_notify_popup_sound";
    static final String CHANNEL_POPUP_SILENT = "cbl_notify_popup";
    static final String CHANNEL_SOUND = "cbl_notify_sound";
    static final String CHANNEL_STICKY = "cbl_notify_sticky";
    static final String CHANNEL_TASKS = "cbl_task_reminders";
    static final String CHANNEL_EXPIRY = "cbl_expiry_reminders";
    static final String CHANNEL_LETTERS = "cbl_letters";
    static final String CHANNEL_MEDICAL = "cbl_medical_card_v2";
    private static final String CHANNEL_MEDICAL_QUIET = "cbl_medical_card";
    static final String CHANNEL_ROUTINE = "cbl_routine_nudge";

    static final String EXTRA_EVENT_ID = "event_id";
    static final String EXTRA_EVENT_TITLE = "event_title";
    static final String EXTRA_EVENT_DATE = "event_date";
    static final String EXTRA_TASK_ID = "task_id";
    static final String EXTRA_EXPIRY_ID = "expiry_id";
    static final String EXTRA_LETTER_ID = "letter_id";

    static final String ACTION_RULE_PREFIX = "com.cbl.lifemanager.RULE_";
    static final String ACTION_TASK_PREFIX = "com.cbl.lifemanager.TASK_";
    static final String ACTION_EXPIRY_PREFIX = "com.cbl.lifemanager.EXPIRY_";
    static final String ACTION_LETTER_PREFIX = "com.cbl.lifemanager.LETTER_";
    static final String ACTION_SNOOZE_PREFIX = "com.cbl.lifemanager.SNOOZE_";
    static final String ACTION_SNOOZE_FIRE_PREFIX = "com.cbl.lifemanager.SNOOZE_FIRE_";
    static final String ACTION_DISMISS_STICKY_PREFIX =
            "com.cbl.lifemanager.DISMISS_STICKY_";
    static final String ACTION_ROUTINE_PREFIX = "com.cbl.lifemanager.ROUTINE_";
    static final String ACTION_CALL_PREFIX = "com.cbl.lifemanager.CALL_";
    static final String ACTION_KHATA_DUE = "com.cbl.lifemanager.KHATA_DUE";
    static final String EXTRA_CALL_ID = "call_id";

    /** Same ids the old CallMe and KhataDue alarms used, so old alarms can be cleared. */
    private static final String CHANNEL_CALL = "cbl_scheduled_reminder_v1";
    private static final int CALL_NOTIFICATION_ID = 9911;
    private static final int KHATA_ALARM_CODE = 910003;

    private static final String ROUTINE_KEY = "routine-nudge";
    /** Evening, so a day that was going to be missed has clearly been missed. */
    private static final int ROUTINE_HOUR = 20;
    private static final int ROUTINE_NOTIFICATION_ID = 800002;

    private static final int TEST_NOTIFICATION_ID = 900001;
    private static final int MEDICAL_NOTIFICATION_ID = 800001;

    private Reminders() {
    }

    static void ensureChannel(Context context) {
        ensureChannels(context);
    }

    static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        AudioAttributes audio = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .build();

        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "Event reminders", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Reminds you about upcoming events");
            channel.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, audio);
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_POPUP_SOUND) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_POPUP_SOUND,
                    "Event alerts with sound", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Event notification rules with popup and sound");
            channel.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, audio);
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_POPUP_SILENT) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_POPUP_SILENT,
                    "Event popups (silent)", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Event notification rules with popup only");
            channel.setSound(null, null);
            channel.enableVibration(false);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_SOUND) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_SOUND,
                    "Event sounds", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Event notification rules with sound only");
            channel.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, audio);
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_STICKY) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_STICKY,
                    "Sticky event alerts", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Ongoing event notifications until dismissed");
            channel.setSound(null, null);
            channel.enableVibration(false);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_TASKS) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_TASKS,
                    "Task reminders", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Reminds you about tasks you gave a time to");
            channel.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, audio);
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_EXPIRY) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_EXPIRY,
                    "Expiry reminders", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Licences, cards, medicine and subscriptions running out");
            channel.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, audio);
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_LETTERS) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_LETTERS,
                    "Letters from past you", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("The day a letter you sealed earlier opens");
            channel.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, audio);
            channel.enableVibration(false);
            manager.createNotificationChannel(channel);
        }
        // A silent channel is filed under "Silent" and Android keeps those off the lock screen,
        // which would defeat the whole point, so this one has to be alerting. The first build of
        // it used IMPORTANCE_LOW; that channel is dropped rather than left behind in Settings.
        if (manager.getNotificationChannel(CHANNEL_MEDICAL_QUIET) != null) {
            manager.deleteNotificationChannel(CHANNEL_MEDICAL_QUIET);
        }
        if (manager.getNotificationChannel(CHANNEL_MEDICAL) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_MEDICAL,
                    "Emergency medical card", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Stays in the shade so a locked phone can show it");
            channel.setSound(null, null);
            channel.enableVibration(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_CALL) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_CALL,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(context.getString(R.string.reminder_channel_desc));
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }
        if (manager.getNotificationChannel(CHANNEL_ROUTINE) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ROUTINE,
                    "Routine nudges", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("One quiet line a day when a routine slipped");
            channel.setSound(null, null);
            channel.enableVibration(false);
            manager.createNotificationChannel(channel);
        }
    }

    static void schedule(Context context, Event event) {
        long at = event.reminderAt;
        // The stored time is only the first ring; a repeating event steps to its next one.
        if (at <= System.currentTimeMillis()) {
            at = event.nextReminderAt();
        }
        if (at <= System.currentTimeMillis()) {
            return;
        }
        PendingIntent pending = legacyPending(context, event);
        setAlarm(context, at, pending);
    }

    static void cancel(Context context, Event event) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) {
            return;
        }
        PendingIntent pending = legacyPending(context, event);
        manager.cancel(pending);
        pending.cancel();
    }

    static void scheduleTask(Context context, Task task) {
        if (task == null) {
            return;
        }
        long at = task.reminderAt();
        if (at <= System.currentTimeMillis()) {
            return;
        }
        setAlarm(context, at, taskPending(context, task));
    }

    static void cancelTask(Context context, Task task) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null || task == null) {
            return;
        }
        PendingIntent pending = taskPending(context, task);
        manager.cancel(pending);
        pending.cancel();
    }

    /**
     * Posted from the alarm, so a task deleted or ticked off in the meantime has to be
     * checked against the store rather than trusted from the intent.
     */
    static void postTask(Context context, Task task) {
        if (task == null || task.done || !canPost(context)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        ensureChannels(context);
        String body = TextUtils.isEmpty(task.date)
                ? "You set a reminder for this task"
                : (TextUtils.isEmpty(task.time)
                        ? Dates.medium(task.date)
                        : task.time + " · " + Dates.medium(task.date));
        Intent open = new Intent(context, TasksActivity.class);
        open.putExtra(TasksActivity.EXTRA_DATE, task.date);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(context,
                requestCode(task.id) + 11, open, pendingFlags());
        Notification.Builder builder = new Notification.Builder(context, CHANNEL_TASKS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(task.text)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(task.text + "\n" + body))
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH)
                .setContentIntent(content)
                .setColor(context.getColor(R.color.primary))
                .setCategory(Notification.CATEGORY_REMINDER);
        manager.notify(taskNotificationId(task.id), builder.build());
    }

    static void dismissTask(Context context, String taskId) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(taskNotificationId(taskId));
        }
    }

    /**
     * An expiry has up to four mornings to speak, so only the next one is ever in the
     * AlarmManager; each ring arms the following one.
     */
    static void scheduleExpiry(Context context, Expiry expiry) {
        if (expiry == null) {
            return;
        }
        long at = expiry.nextAlarmAt();
        if (at <= 0) {
            return;
        }
        setAlarm(context, at, expiryPending(context, expiry));
    }

    static void cancelExpiry(Context context, Expiry expiry) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null || expiry == null) {
            return;
        }
        PendingIntent pending = expiryPending(context, expiry);
        manager.cancel(pending);
        pending.cancel();
    }

    /**
     * Fired by the alarm. Everything is re-read from the store, and the ring is written back
     * before the next one is armed, so a phone that wakes twice in one day says it once.
     */
    static void fireExpiry(Context context, String expiryId) {
        Expiry expiry = Store.findExpiry(context, expiryId);
        if (expiry == null) {
            return;
        }
        int lead = Expiry.leadDueNow(expiry);
        if (lead > 0) {
            postExpiry(context, expiry, lead);
            expiry.markRung(lead);
            Store.saveExpiry(context, expiry);
        }
        scheduleExpiry(context, expiry);
    }

    static void postExpiry(Context context, Expiry expiry, int lead) {
        if (expiry == null || !canPost(context)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        ensureChannels(context);
        String body = expiry.whenText(context) + " · " + Dates.medium(expiry.dateKey)
                + (expiry.note.isEmpty() ? "" : "\n" + expiry.note);
        Notification.Builder builder = new Notification.Builder(context, CHANNEL_EXPIRY)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(expiry.label(context))
                .setContentText(expiry.whenText(context))
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setPriority(lead == Expiry.SOFT_DAYS ? Notification.PRIORITY_DEFAULT
                        : Notification.PRIORITY_HIGH)
                .setContentIntent(myselfPending(context, MySelfActivity.VIEW_EXPIRY_NAME,
                        Reminders.requestCode(expiry.id) + 21))
                .setColor(context.getColor(R.color.primary))
                .setCategory(Notification.CATEGORY_REMINDER);
        manager.notify(expiryNotificationId(expiry.id), builder.build());
    }

    static void dismissExpiry(Context context, String expiryId) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(expiryNotificationId(expiryId));
        }
    }

    static void scheduleLetter(Context context, Letter letter) {
        if (letter == null || letter.openAt <= 0) {
            return;
        }
        setAlarm(context, letter.openAt, letterPending(context, letter));
    }

    static void cancelLetter(Context context, Letter letter) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null || letter == null) {
            return;
        }
        PendingIntent pending = letterPending(context, letter);
        manager.cancel(pending);
        pending.cancel();
    }

    /**
     * A letter can open while the app is shut, so this runs from the alarm and from boot-up
     * rescheduling: whichever arrives first posts, and "announced" keeps the other one quiet.
     */
    static void fireLetter(Context context, String letterId) {
        Letter found = null;
        ArrayList<Letter> letters = Store.loadLetters(context);
        for (Letter letter : letters) {
            if (letter.id.equals(letterId)) {
                found = letter;
            }
        }
        if (found == null || found.announced || !found.isOpen(System.currentTimeMillis())) {
            return;
        }
        postLetter(context, found);
        found.announced = true;
        Store.saveLetter(context, found);
    }

    /** Deleting a letter takes its unread notification with it. */
    static void dismissLetter(Context context, String letterId) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(letterNotificationId(letterId));
        }
    }

    static void postLetter(Context context, Letter letter) {
        if (letter == null || !canPost(context)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        ensureChannels(context);
        String body = letter.agoText(context);
        Notification.Builder builder = new Notification.Builder(context, CHANNEL_LETTERS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.letter_notification_title))
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body + "\n"
                        + context.getString(R.string.letter_notification_body)))
                .setAutoCancel(true)
                .setContentIntent(myselfPending(context, MySelfActivity.VIEW_LETTER_NAME,
                        Reminders.requestCode(letter.id) + 22))
                .setColor(context.getColor(R.color.primary))
                .setCategory(Notification.CATEGORY_REMINDER);
        manager.notify(letterNotificationId(letter.id), builder.build());
    }

    /**
     * The lines a stranger would read first, in the order they matter: what the blood is,
     * what to avoid, what is being taken, who to call.
     */
    static String medicalText(Context context, MyProfile profile) {
        ArrayList<String> lines = new ArrayList<>();
        if (!profile.bloodGroup.isEmpty()) {
            lines.add(context.getString(R.string.medical_line_blood, profile.bloodGroup));
        }
        if (!profile.allergies.isEmpty()) {
            lines.add(context.getString(R.string.medical_line_allergies, profile.allergies));
        }
        if (!profile.medicines.isEmpty()) {
            lines.add(context.getString(R.string.medical_line_medicine, profile.medicines));
        }
        if (!profile.emergencyName.isEmpty() || !profile.emergencyPhone.isEmpty()) {
            String who = profile.emergencyName;
            if (!who.isEmpty() && !profile.emergencyPhone.isEmpty()) {
                who = who + " · " + profile.emergencyPhone;
            } else if (who.isEmpty()) {
                who = profile.emergencyPhone;
            }
            if (!who.isEmpty()) {
                lines.add(context.getString(R.string.medical_line_contact, who));
            }
        }
        return TextUtils.join("\n", lines);
    }

    /**
     * An ongoing, public notification is the only way a first responder sees this without a
     * passcode; the system will not let an app draw on the lock screen itself.
     */
    static void showMedicalCard(Context context, MyProfile profile) {
        if (!canPost(context)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        ensureChannels(context);
        String body = medicalText(context, profile);
        if (body.isEmpty()) {
            clearMedicalCard(context);
            return;
        }
        String title = context.getString(R.string.medical_notify_title);
        Notification.Builder builder = new Notification.Builder(context, CHANNEL_MEDICAL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body.replace("\n", "  ·  "))
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setOngoing(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setPriority(Notification.PRIORITY_DEFAULT)
                .setContentIntent(myselfPending(context, MySelfActivity.VIEW_DETAILS_NAME,
                        MEDICAL_NOTIFICATION_ID))
                .setColor(context.getColor(R.color.primary))
                .setCategory(Notification.CATEGORY_REMINDER);
        manager.notify(MEDICAL_NOTIFICATION_ID, builder.build());
    }

    static void clearMedicalCard(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(MEDICAL_NOTIFICATION_ID);
        }
    }

    /** Whatever the switch says is what the shade shows, so a reboot cannot lose the card. */
    static void refreshMedicalCard(Context context) {
        if (Store.isMedicalCardOn(context)) {
            showMedicalCard(context, Store.loadMyProfile(context));
        } else {
            clearMedicalCard(context);
        }
    }

    // ------------------------------------------------------------- routine nudge

    static void scheduleRoutineNudge(Context context) {
        Calendar at = Dates.calendar(Dates.today());
        at.set(Calendar.HOUR_OF_DAY, ROUTINE_HOUR);
        at.set(Calendar.MINUTE, 0);
        at.set(Calendar.SECOND, 0);
        if (at.getTimeInMillis() <= System.currentTimeMillis()) {
            at.add(Calendar.DAY_OF_MONTH, 1);
        }
        setAlarm(context, at.getTimeInMillis(), routinePending(context));
    }

    /**
     * Runs from the alarm and from boot rescheduling. One day's memory is the whole rule: the
     * nudge says something at most once a day, and only when a routine really slipped.
     */
    static void fireRoutineNudge(Context context) {
        scheduleRoutineNudge(context);
        if (!canPost(context) || Dates.today().equals(Store.routineNudgeDay(context))) {
            return;
        }
        ArrayList<String> slipped = slippedRoutines(context);
        if (slipped.isEmpty()) {
            return;
        }
        Store.setRoutineNudgeDay(context, Dates.today());
        postRoutineNudge(context, slipped);
    }

    /** Kept earlier in the week but neither yesterday nor today — a break, not a failure. */
    static ArrayList<String> slippedRoutines(Context context) {
        ArrayList<String> names = new ArrayList<>();
        Calendar today = Dates.calendar(Dates.today());
        today.set(Calendar.HOUR_OF_DAY, 12);
        Calendar yesterday = (Calendar) today.clone();
        yesterday.add(Calendar.DAY_OF_MONTH, -1);
        String todayKey = Dates.key(today.getTime());
        String yesterdayKey = Dates.key(yesterday.getTime());
        for (Habit habit : Store.loadHabits(context)) {
            HashSet<String> done = recentChecks(context, habit.id);
            if (done.isEmpty() || done.contains(todayKey) || done.contains(yesterdayKey)) {
                continue;
            }
            names.add(habit.name);
        }
        return names;
    }

    /** The habit's tick days for the last week, with each month read from the store once. */
    private static HashSet<String> recentChecks(Context context, String habitId) {
        HashSet<String> result = new HashSet<>();
        HashMap<String, HashSet<Integer>> months = new HashMap<>();
        Calendar cursor = Dates.calendar(Dates.today());
        cursor.set(Calendar.HOUR_OF_DAY, 12);
        cursor.add(Calendar.DAY_OF_MONTH, -7);
        Calendar today = Dates.calendar(Dates.today());
        today.set(Calendar.HOUR_OF_DAY, 12);
        while (!cursor.after(today)) {
            String monthKey = Dates.key(cursor.getTime()).substring(0, 7);
            HashSet<Integer> days = months.get(monthKey);
            if (days == null) {
                days = Store.loadMonthChecks(context, monthKey).get(habitId);
                if (days == null) {
                    days = new HashSet<>();
                }
                months.put(monthKey, days);
            }
            if (days.contains(cursor.get(Calendar.DAY_OF_MONTH))) {
                result.add(Dates.key(cursor.getTime()));
            }
            cursor.add(Calendar.DAY_OF_MONTH, 1);
        }
        return result;
    }

    private static void postRoutineNudge(Context context, ArrayList<String> names) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        ensureChannels(context);
        String body = context.getString(R.string.routine_nudge_body, TextUtils.join(" · ", names));
        Intent open = new Intent(context, DailyTrackerActivity.class);
        open.putExtra(DailyTrackerActivity.EXTRA_DATE, Dates.today());
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        Notification.Builder builder = new Notification.Builder(context, CHANNEL_ROUTINE)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.routine_nudge_title))
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(context,
                        requestCode(ROUTINE_KEY) + 25, open, pendingFlags()))
                .setColor(context.getColor(R.color.primary))
                .setCategory(Notification.CATEGORY_REMINDER);
        manager.notify(ROUTINE_NOTIFICATION_ID, builder.build());
    }

    private static PendingIntent routinePending(Context context) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_ROUTINE_PREFIX + ROUTINE_KEY);
        return PendingIntent.getBroadcast(context, requestCode(ROUTINE_KEY) + 25, intent,
                pendingFlags());
    }

    static void scheduleRule(Context context, Event event) {
        if (event == null || event.rule == null || !event.rule.enabled
                || !event.rule.hasType()) {
            return;
        }
        long next = event.rule.nextTrigger(event.alertDate(), System.currentTimeMillis());
        if (next <= 0 && event.isRepeating()) {
            // Today's trigger has gone by, so measure from the next occurrence instead.
            Calendar tomorrow = Dates.calendar(Dates.today());
            tomorrow.add(Calendar.DAY_OF_MONTH, 1);
            String later = event.occurrenceOnOrAfter(Dates.key(tomorrow.getTime()));
            if (!later.isEmpty()) {
                next = event.rule.nextTrigger(later, System.currentTimeMillis());
            }
        }
        if (next <= 0) {
            return;
        }
        PendingIntent pending = rulePending(context, event);
        setAlarm(context, next, pending);
    }

    static void cancelRule(Context context, Event event) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) {
            return;
        }
        PendingIntent pending = rulePending(context, event);
        manager.cancel(pending);
        pending.cancel();
    }

    static void scheduleSnooze(Context context, String eventId, int minutes) {
        Event event = findEvent(context, eventId);
        if (event == null) {
            return;
        }
        int delay = Math.max(1, Math.min(120, minutes));
        long at = System.currentTimeMillis() + delay * 60000L;
        PendingIntent pending = snoozeFirePending(context, event);
        setAlarm(context, at, pending);
    }

    static void clearEventNotifications(Context context, String eventId) {
        dismissTransient(context, eventId);
        dismissSticky(context, eventId);
    }

    static void dismissTransient(Context context, String eventId) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(transientId(eventId));
        }
    }

    static void dismissSticky(Context context, String eventId) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(stickyId(eventId));
        }
    }

    static void postRule(Context context, Event event) {
        if (event == null || event.rule == null || !event.rule.enabled
                || !event.rule.hasType() || !canPost(context)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        ensureChannels(context);
        NotificationRule rule = event.rule;

        if (rule.popup || rule.sound) {
            String channel = rule.popup
                    ? (rule.sound ? CHANNEL_POPUP_SOUND : CHANNEL_POPUP_SILENT)
                    : CHANNEL_SOUND;
            Notification.Builder builder = baseBuilder(context, event, rule, channel);
            builder.setAutoCancel(true)
                    .setOngoing(false)
                    .setPriority(rule.popup ? Notification.PRIORITY_HIGH
                            : Notification.PRIORITY_DEFAULT);
            addSnoozeAction(context, builder, event, rule);
            manager.notify(transientId(event.id), builder.build());
        }

        if (rule.sticky) {
            Notification.Builder builder = baseBuilder(context, event, rule, CHANNEL_STICKY);
            builder.setAutoCancel(false)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setPriority(Notification.PRIORITY_LOW);
            addSnoozeAction(context, builder, event, rule);
            builder.addAction(R.drawable.ic_notification, context.getString(R.string.reminder_dismiss),
                    dismissStickyPending(context, event));
            manager.notify(stickyId(event.id), builder.build());
        }
    }

    static void postSnooze(Context context, Event event) {
        if (event == null || event.rule == null || !event.rule.enabled
                || !event.rule.hasType() || !canPost(context)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        ensureChannels(context);
        NotificationRule rule = event.rule;
        String channel = rule.popup
                ? (rule.sound ? CHANNEL_POPUP_SOUND : CHANNEL_POPUP_SILENT)
                : CHANNEL_SOUND;
        Notification.Builder builder = baseBuilder(context, event, rule, channel);
        builder.setAutoCancel(true)
                .setPriority(rule.popup ? Notification.PRIORITY_HIGH
                        : Notification.PRIORITY_DEFAULT);
        addSnoozeAction(context, builder, event, rule);
        manager.notify(transientId(event.id), builder.build());
    }

    static boolean postTest(Context context, NotificationRule rule, String title,
                            String message) {
        if (!canPost(context)) {
            return false;
        }
        ensureChannels(context);
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return false;
        }
        boolean loud = rule.popup || rule.sound;
        String channel = rule.popup
                ? (rule.sound ? CHANNEL_POPUP_SOUND : CHANNEL_POPUP_SILENT)
                : (loud ? CHANNEL_SOUND : CHANNEL_STICKY);
        Notification.Builder builder = new Notification.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title == null || title.isEmpty()
                        ? "Test notification" : title)
                .setContentText(message == null || message.isEmpty()
                        ? "Your event alert settings are working." : message)
                .setStyle(new Notification.BigTextStyle().bigText(
                        message == null || message.isEmpty()
                                ? "Your event alert settings are working." : message))
                .setColor(context.getColor(R.color.primary))
                .setAutoCancel(true)
                .setPriority(loud ? Notification.PRIORITY_HIGH
                        : Notification.PRIORITY_LOW);
        manager.notify(TEST_NOTIFICATION_ID, builder.build());
        return true;
    }

    private static Notification.Builder baseBuilder(Context context, Event event,
                                                     NotificationRule rule,
                                                     String channel) {
        String title = rule.customTitle == null ? "" : rule.customTitle.trim();
        if (title.isEmpty()) {
            title = event.title;
        }
        String body = rule.customMessage == null ? "" : rule.customMessage.trim();
        if (body.isEmpty()) {
            if (event.time == null || event.time.isEmpty()) {
                body = "Event on " + Dates.medium(event.date);
            } else {
                body = "Event at " + event.time + " · " + Dates.medium(event.date);
            }
        }
        Intent open = new Intent(context, EventEditorActivity.class);
        open.putExtra(EventEditorActivity.EXTRA_EVENT_ID, event.id);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(context,
                requestCode(event.id) + 6, open, pendingFlags());
        return new Notification.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(content)
                .setColor(context.getColor(R.color.primary))
                .setCategory(Notification.CATEGORY_EVENT);
    }

    private static void addSnoozeAction(Context context, Notification.Builder builder,
                                        Event event, NotificationRule rule) {
        if (rule.snoozeMinutes <= 0) {
            return;
        }
        Intent snooze = new Intent(context, ReminderReceiver.class);
        snooze.setAction(ACTION_SNOOZE_PREFIX + event.id);
        snooze.putExtra(EXTRA_EVENT_ID, event.id);
        snooze.putExtra("snooze_minutes", rule.snoozeMinutes);
        PendingIntent pending = PendingIntent.getBroadcast(context,
                requestCode(event.id) + 7, snooze, pendingFlags());
        builder.addAction(R.drawable.ic_notification,
                context.getString(R.string.reminder_snooze_action, rule.snoozeMinutes), pending);
    }

    private static PendingIntent dismissStickyPending(Context context, Event event) {
        Intent dismiss = new Intent(context, ReminderReceiver.class);
        dismiss.setAction(ACTION_DISMISS_STICKY_PREFIX + event.id);
        dismiss.putExtra(EXTRA_EVENT_ID, event.id);
        return PendingIntent.getBroadcast(context, requestCode(event.id) + 8,
                dismiss, pendingFlags());
    }

    static boolean canPost(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private static void setAlarm(Context context, long at, PendingIntent pending) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
            }
        } else {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
        }
    }

    static Event findEvent(Context context, String eventId) {
        if (eventId == null) {
            return null;
        }
        for (Event event : Store.loadEvents(context)) {
            if (event.id.equals(eventId)) {
                return event;
            }
        }
        return null;
    }

    // ------------------------------------------------- scheduled reminders and khata due

    /** Arms one scheduled reminder. This is the only alarm path for these items. */
    static void scheduleCall(Context context, ScheduledCalls.Item call) {
        if (call == null || call.isRung || call.triggerAt <= System.currentTimeMillis()) {
            return;
        }
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_CALL_PREFIX + call.id);
        intent.putExtra(EXTRA_CALL_ID, call.id);
        setAlarm(context, call.triggerAt, PendingIntent.getBroadcast(context,
                requestCode(call.id) + 30, intent, pendingFlags()));
    }

    static void cancelCall(Context context, String callId) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null || callId == null) {
            return;
        }
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_CALL_PREFIX + callId);
        PendingIntent pending = PendingIntent.getBroadcast(context,
                requestCode(callId) + 30, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.cancel(pending);
        pending.cancel();
    }

    /** Fired by the alarm. Reads the list fresh so deleted or moved items are respected. */
    static void fireCall(Context context, String callId) {
        ArrayList<ScheduledCalls.Item> calls = ScheduledCalls.load(context);
        ScheduledCalls.Item found = null;
        boolean changed = false;
        long now = System.currentTimeMillis();
        for (ScheduledCalls.Item call : calls) {
            if (callId != null && callId.equals(call.id)) {
                found = call;
            }
            if (!call.isRung && call.triggerAt <= now + 1000L) {
                call.isRung = true;
                changed = true;
            }
        }
        if (changed) {
            ScheduledCalls.save(context, calls);
        }
        if (found == null || !canPost(context)) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        ensureChannels(context);
        String title = TextUtils.isEmpty(found.callerName)
                ? context.getString(R.string.reminder_default_title) : found.callerName;
        String text = TextUtils.isEmpty(found.callerSubtitle)
                ? context.getString(R.string.reminder_default_text) : found.callerSubtitle;
        Intent open = new Intent(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(context, CALL_NOTIFICATION_ID, open,
                pendingFlags());
        Notification.Builder builder = new Notification.Builder(context, CHANNEL_CALL)
                .setSmallIcon(R.drawable.ic_call)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setPriority(Notification.PRIORITY_MAX)
                .setDefaults(Notification.DEFAULT_VIBRATE)
                .setAutoCancel(true)
                .setContentIntent(content)
                .setColor(context.getColor(R.color.primary));
        manager.notify(CALL_NOTIFICATION_ID, builder.build());
    }

    /** One soft daily alarm at 09:00 for the khata due digest. */
    static void scheduleKhataDue(Context context) {
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, 9);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) {
            next.add(Calendar.DAY_OF_MONTH, 1);
        }
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_KHATA_DUE);
        PendingIntent pending = PendingIntent.getBroadcast(context, KHATA_ALARM_CODE,
                intent, pendingFlags());
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                        next.getTimeInMillis(), pending);
            } else {
                manager.set(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pending);
            }
        }
    }

    static void cancelKhataDue(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) {
            return;
        }
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_KHATA_DUE);
        PendingIntent pending = PendingIntent.getBroadcast(context, KHATA_ALARM_CODE,
                intent, pendingFlags());
        manager.cancel(pending);
        pending.cancel();
    }

    /** Clears alarms left behind by the two old receivers that no longer exist. */
    private static void cancelLegacyAlarms(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) {
            return;
        }
        int flags = PendingIntent.FLAG_NO_CREATE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        Intent khata = new Intent().setClassName(context.getPackageName(),
                "com.cbl.lifemanager.KhataDueReceiver");
        khata.setAction(ACTION_KHATA_DUE);
        PendingIntent oldKhata = PendingIntent.getBroadcast(context, 910001, khata, flags);
        if (oldKhata != null) {
            manager.cancel(oldKhata);
            oldKhata.cancel();
        }
        for (ScheduledCalls.Item call : ScheduledCalls.load(context)) {
            Intent oldCall = new Intent().setClassName(context.getPackageName(),
                    "com.cbl.lifemanager.CallMeReceiver");
            PendingIntent pc = PendingIntent.getBroadcast(context, call.id.hashCode(), oldCall, flags);
            if (pc != null) {
                manager.cancel(pc);
                pc.cancel();
            }
        }
    }

    static void rescheduleAll(Context context) {
        ensureChannels(context);
        cancelLegacyAlarms(context);
        ArrayList<Event> events = Store.loadEvents(context);
        for (Event event : events) {
            if (event.reminderAt > 0) {
                schedule(context, event);
            }
            cancelRule(context, event);
            scheduleRule(context, event);
        }
        for (Task task : Store.loadTasks(context)) {
            if (task.reminderMinutes >= 0) {
                scheduleTask(context, task);
            }
        }
        for (Expiry expiry : Store.loadExpiries(context)) {
            scheduleExpiry(context, expiry);
        }
        for (Letter letter : Store.loadLetters(context)) {
            if (letter.isOpen(System.currentTimeMillis())) {
                // The alarm was missed — a reboot, an app update, a killed process — so the
                // letter is already due. Say it now, once, rather than arming a past time.
                fireLetter(context, letter.id);
            } else {
                scheduleLetter(context, letter);
            }
        }
        for (ScheduledCalls.Item call : ScheduledCalls.load(context)) {
            if (!call.isRung) {
                scheduleCall(context, call);
            }
        }
        refreshMedicalCard(context);
        scheduleRoutineNudge(context);
        scheduleKhataDue(context);
    }

    static void cancelAll(Context context) {
        for (Event event : Store.loadEvents(context)) {
            cancel(context, event);
            cancelRule(context, event);
            clearEventNotifications(context, event.id);
        }
        for (Task task : Store.loadTasks(context)) {
            cancelTask(context, task);
            dismissTask(context, task.id);
        }
        for (Expiry expiry : Store.loadExpiries(context)) {
            cancelExpiry(context, expiry);
            dismissExpiry(context, expiry.id);
        }
        for (Letter letter : Store.loadLetters(context)) {
            cancelLetter(context, letter);
            dismissLetter(context, letter.id);
        }
        for (ScheduledCalls.Item call : ScheduledCalls.load(context)) {
            cancelCall(context, call.id);
        }
        NotificationManager nm =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(CALL_NOTIFICATION_ID);
        }
        cancelKhataDue(context);
        cancelLegacyAlarms(context);
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms != null) {
            PendingIntent nudge = routinePending(context);
            alarms.cancel(nudge);
            nudge.cancel();
        }
    }

    static Task findTask(Context context, String taskId) {
        if (taskId == null) {
            return null;
        }
        for (Task task : Store.loadTasks(context)) {
            if (task.id.equals(taskId)) {
                return task;
            }
        }
        return null;
    }

    private static PendingIntent legacyPending(Context context, Event event) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction("com.cbl.lifemanager.REMINDER_" + event.id);
        intent.putExtra(EXTRA_EVENT_ID, event.id);
        intent.putExtra(EXTRA_EVENT_TITLE, event.title);
        intent.putExtra(EXTRA_EVENT_DATE, event.date);
        return PendingIntent.getBroadcast(context, requestCode(event.id), intent,
                pendingFlags());
    }

    private static PendingIntent taskPending(Context context, Task task) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_TASK_PREFIX + task.id);
        intent.putExtra(EXTRA_TASK_ID, task.id);
        return PendingIntent.getBroadcast(context, requestCode(task.id) + 12, intent,
                pendingFlags());
    }

    private static PendingIntent expiryPending(Context context, Expiry expiry) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_EXPIRY_PREFIX + expiry.id);
        intent.putExtra(EXTRA_EXPIRY_ID, expiry.id);
        return PendingIntent.getBroadcast(context, requestCode(expiry.id) + 13, intent,
                pendingFlags());
    }

    private static PendingIntent letterPending(Context context, Letter letter) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_LETTER_PREFIX + letter.id);
        intent.putExtra(EXTRA_LETTER_ID, letter.id);
        return PendingIntent.getBroadcast(context, requestCode(letter.id) + 14, intent,
                pendingFlags());
    }

    /** Both land on the section of My Self that holds the thing being announced. */
    private static PendingIntent myselfPending(Context context, String view, int code) {
        Intent open = new Intent(context, MySelfActivity.class);
        open.putExtra(MySelfActivity.EXTRA_VIEW, view);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, code, open, pendingFlags());
    }

    private static PendingIntent rulePending(Context context, Event event) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_RULE_PREFIX + event.id);
        intent.putExtra(EXTRA_EVENT_ID, event.id);
        return PendingIntent.getBroadcast(context, requestCode(event.id) + 9, intent,
                pendingFlags());
    }

    private static PendingIntent snoozeFirePending(Context context, Event event) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_SNOOZE_FIRE_PREFIX + event.id);
        intent.putExtra(EXTRA_EVENT_ID, event.id);
        return PendingIntent.getBroadcast(context, requestCode(event.id) + 10, intent,
                pendingFlags());
    }

    private static int pendingFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return flags;
    }

    static int requestCode(String eventId) {
        return eventId == null ? 0 : (eventId.hashCode() & 0x7fffffff);
    }

    static int transientId(String eventId) {
        return 300000 + (requestCode(eventId) % 100000);
    }

    static int stickyId(String eventId) {
        return 500000 + (requestCode(eventId) % 100000);
    }

    static int taskNotificationId(String taskId) {
        return 700000 + (requestCode(taskId) % 100000);
    }

    static int expiryNotificationId(String expiryId) {
        return 760000 + (requestCode(expiryId) % 100000);
    }

    static int letterNotificationId(String letterId) {
        return 780000 + (requestCode(letterId) % 100000);
    }
}
