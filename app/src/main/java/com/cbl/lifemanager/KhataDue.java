package com.cbl.lifemanager;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;

/**
 * The daily khata due digest. The alarm itself is armed by {@link Reminders}, with every
 * other reminder, and the check runs from {@link ReminderReceiver}. This class only works
 * out who is due and posts the digest.
 */
final class KhataDue {
    private static final int NOTIFICATION_ID = 910002;

    private KhataDue() {
    }

    static void schedule(Context context) {
        Reminders.scheduleKhataDue(context);
    }

    static void cancel(Context context) {
        Reminders.cancelKhataDue(context);
    }

    /** Posts a digest if anyone is due today or already overdue. */
    static void check(Context context) {
        if (!Reminders.canPost(context)) {
            return;
        }
        ArrayList<String> lines = dueLines(context);
        if (lines.isEmpty()) {
            return;
        }

        Reminders.ensureChannel(context);
        Intent open = new Intent(context, MySelfActivity.class)
                .putExtra(MySelfActivity.EXTRA_VIEW, MySelfActivity.VIEW_KHATA_NAME);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        Notification.Builder builder = new Notification.Builder(context, Reminders.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.khata_due_title))
                .setContentText(context.getString(R.string.khata_due_body, lines.size()))
                .setStyle(new Notification.BigTextStyle().bigText(TextUtils.join("\n", lines)))
                .setContentIntent(PendingIntent.getActivity(context, NOTIFICATION_ID, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true);
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(NOTIFICATION_ID, builder.build());
        }
    }

    /** How many people owe or are owed with a due date that has arrived. */
    static int overdueCount(Context context) {
        return dueLines(context).size();
    }

    private static ArrayList<String> dueLines(Context context) {
        LinkedHashMap<String, Long> balances = new LinkedHashMap<>();
        LinkedHashMap<String, String> names = new LinkedHashMap<>();
        LinkedHashMap<String, KhataEntry> lastDue = new LinkedHashMap<>();
        for (KhataEntry entry : Store.loadKhata(context)) {
            String person = entry.person.trim();
            if (person.isEmpty()) {
                continue;
            }
            String id = person.toLowerCase(Locale.ENGLISH);
            Long current = balances.get(id);
            balances.put(id, (current == null ? 0L : current) + entry.signedAmount());
            names.put(id, person);
            if (entry.due != null && !entry.due.isEmpty()) {
                KhataEntry previous = lastDue.get(id);
                if (previous == null || entry.date.compareTo(previous.date) > 0) {
                    lastDue.put(id, entry);
                }
            }
        }

        String today = Dates.today();
        ArrayList<String> lines = new ArrayList<>();
        for (String id : balances.keySet()) {
            long amount = balances.get(id);
            KhataEntry due = lastDue.get(id);
            if (amount == 0 || due == null || due.due.compareTo(today) > 0) {
                continue;
            }
            lines.add(names.get(id) + " · " + (amount > 0 ? "you get " : "you give ")
                    + Money.format(context, Math.abs(amount))
                    + " · due " + Dates.shortDate(due.due));
        }
        return lines;
    }
}
