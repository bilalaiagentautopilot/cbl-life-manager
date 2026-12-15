package com.cbl.lifemanager;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Reminders.ensureChannels(context);
        String action = intent.getAction();
        String eventId = intent.getStringExtra(Reminders.EXTRA_EVENT_ID);

        if (action != null && action.startsWith(Reminders.ACTION_TASK_PREFIX)) {
            handleTask(context, intent.getStringExtra(Reminders.EXTRA_TASK_ID));
            return;
        }
        if (action != null && action.startsWith(Reminders.ACTION_EXPIRY_PREFIX)) {
            Reminders.fireExpiry(context, intent.getStringExtra(Reminders.EXTRA_EXPIRY_ID));
            return;
        }
        if (action != null && action.startsWith(Reminders.ACTION_LETTER_PREFIX)) {
            Reminders.fireLetter(context, intent.getStringExtra(Reminders.EXTRA_LETTER_ID));
            return;
        }
        if (action != null && action.startsWith(Reminders.ACTION_ROUTINE_PREFIX)) {
            Reminders.fireRoutineNudge(context);
            return;
        }
        if (action != null && action.startsWith(Reminders.ACTION_CALL_PREFIX)) {
            Reminders.fireCall(context, intent.getStringExtra(Reminders.EXTRA_CALL_ID));
            return;
        }
        if (Reminders.ACTION_KHATA_DUE.equals(action)) {
            KhataDue.check(context);
            Reminders.scheduleKhataDue(context);
            return;
        }
        if (action != null && action.startsWith(Reminders.ACTION_SNOOZE_FIRE_PREFIX)) {
            Event event = Reminders.findEvent(context, eventId);
            Reminders.postSnooze(context, event);
            return;
        }
        if (action != null && action.startsWith(Reminders.ACTION_SNOOZE_PREFIX)) {
            int minutes = intent.getIntExtra("snooze_minutes", 10);
            Reminders.scheduleSnooze(context, eventId, minutes);
            Reminders.dismissTransient(context, eventId);
            return;
        }
        if (action != null && action.startsWith(Reminders.ACTION_DISMISS_STICKY_PREFIX)) {
            Reminders.dismissSticky(context, eventId);
            return;
        }
        if (action != null && action.startsWith(Reminders.ACTION_RULE_PREFIX)) {
            Event event = Reminders.findEvent(context, eventId);
            if (event == null) {
                return;
            }
            Reminders.postRule(context, event);
            Reminders.scheduleRule(context, event);
            return;
        }

        showLegacyReminder(context, intent, eventId);
    }

    /** A repeating task rings again at its next step; a one-off task has said its piece. */
    private void handleTask(Context context, String taskId) {
        Task task = Reminders.findTask(context, taskId);
        if (task == null || task.done) {
            return;
        }
        Reminders.postTask(context, task);
        // Re-reading the reminder lands on the next occurrence for a repeating task,
        // and on a time already past for a one-off, which scheduleTask then ignores.
        Reminders.scheduleTask(context, task);
    }

    private void showLegacyReminder(Context context, Intent intent, String eventId) {
        // A repeating event has another occurrence ahead, so arm the next ring first. Whether
        // this one can be shown is a separate question, and a denied notification permission
        // must not end the chain.
        Event event = Reminders.findEvent(context, eventId);
        if (event != null && event.isRepeating()) {
            Reminders.schedule(context, event);
        }
        if (!Reminders.canPost(context)) {
            return;
        }

        String title = intent.getStringExtra(Reminders.EXTRA_EVENT_TITLE);
        if (title == null || title.isEmpty()) {
            title = context.getString(R.string.reminder_event_title);
        }
        String date = intent.getStringExtra(Reminders.EXTRA_EVENT_DATE);

        Intent open = new Intent(context, CalendarActivity.class);
        open.putExtra(CalendarActivity.EXTRA_DATE, date);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent contentIntent = PendingIntent.getActivity(context,
                Reminders.requestCode(eventId), open, flags);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(context, Reminders.CHANNEL_ID);
        } else {
            builder = new Notification.Builder(context);
            builder.setPriority(Notification.PRIORITY_HIGH);
        }
        builder.setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(date == null || date.isEmpty()
                        ? context.getString(R.string.reminder_event_body)
                        : Dates.medium(date))
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .setColor(context.getColor(R.color.primary));

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(Reminders.requestCode(eventId), builder.build());
        }
    }
}
