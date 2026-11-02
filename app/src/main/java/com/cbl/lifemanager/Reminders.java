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

final class Reminders {
    static final String CHANNEL_ID = "cbl_reminders";
    static final String CHANNEL_POPUP_SOUND = "cbl_notify_popup_sound";
    static final String CHANNEL_POPUP_SILENT = "cbl_notify_popup";
    static final String CHANNEL_SOUND = "cbl_notify_sound";
    static final String CHANNEL_STICKY = "cbl_notify_sticky";
    static final String CHANNEL_TASKS = "cbl_task_reminders";

    static final String EXTRA_EVENT_ID = "event_id";
    static final String EXTRA_EVENT_TITLE = "event_title";
    static final String EXTRA_EVENT_DATE = "event_date";
    static final String EXTRA_TASK_ID = "task_id";

    static final String ACTION_RULE_PREFIX = "com.cbl.lifemanager.RULE_";
    static final String ACTION_TASK_PREFIX = "com.cbl.lifemanager.TASK_";
    static final String ACTION_SNOOZE_PREFIX = "com.cbl.lifemanager.SNOOZE_";
    static final String ACTION_SNOOZE_FIRE_PREFIX = "com.cbl.lifemanager.SNOOZE_FIRE_";
    static final String ACTION_DISMISS_STICKY_PREFIX =
            "com.cbl.lifemanager.DISMISS_STICKY_";

    private static final int TEST_NOTIFICATION_ID = 900001;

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
            builder.addAction(R.drawable.ic_notification, "Dismiss",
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
                "Snooze " + rule.snoozeMinutes + " min", pending);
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

    static void rescheduleAll(Context context) {
        ensureChannels(context);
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
}
