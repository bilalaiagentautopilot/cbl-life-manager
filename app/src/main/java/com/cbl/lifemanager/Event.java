package com.cbl.lifemanager;

import java.util.ArrayList;
import java.util.Calendar;

public class Event {
    public String id;
    public String title;
    public String date;
    public String time;
    public String voicePath;
    public String imagePath;
    public long reminderAt;
    public String notes;
    public ArrayList<Attachment> attachments;
    public NotificationRule rule;
    /** Shares the task repeat vocabulary so both lists say "daily" the same way. */
    public String repeat = Task.REPEAT_NONE;

    public Event(String id, String title, String date, String time) {
        this(id, title, date, time, "", "", 0L);
    }

    public Event(String id, String title, String date, String time,
                 String voicePath, String imagePath, long reminderAt) {
        this.id = id;
        this.title = title;
        this.date = date == null ? "" : date;
        this.time = time == null ? "" : time;
        this.voicePath = voicePath == null ? "" : voicePath;
        this.imagePath = imagePath == null ? "" : imagePath;
        this.reminderAt = reminderAt;
        this.notes = "";
        this.attachments = new ArrayList<>();
        this.rule = new NotificationRule();
        if (!this.voicePath.isEmpty()) {
            attachments.add(new Attachment(Store.newId(), Attachment.AUDIO,
                    this.voicePath, "Voice note", "audio/mp4", 0L));
        }
        if (!this.imagePath.isEmpty()) {
            attachments.add(new Attachment(Store.newId(), Attachment.IMAGE,
                    this.imagePath, "Photo", "image/jpeg", 0L));
        }
    }

    public void syncLegacyPaths() {
        voicePath = firstPath(Attachment.AUDIO);
        imagePath = firstPath(Attachment.IMAGE);
    }

    public String firstPath(String type) {
        Attachment attachment = firstAttachment(type);
        return attachment == null ? "" : attachment.path;
    }

    public Attachment firstAttachment(String type) {
        for (Attachment attachment : attachments) {
            if (type.equals(attachment.type) && attachment.path != null
                    && !attachment.path.isEmpty()) {
                return attachment;
            }
        }
        return null;
    }

    public boolean hasAttachments() {
        return attachments != null && !attachments.isEmpty();
    }

    public boolean isRepeating() {
        return !Task.REPEAT_NONE.equals(repeat);
    }

    /** Keeps a bad stored value from silently turning into a repeat. */
    static String safeRepeat(String value) {
        return Task.REPEAT_DAILY.equals(value) || Task.REPEAT_WEEKLY.equals(value)
                || Task.REPEAT_MONTHLY.equals(value) || Task.REPEAT_YEARLY.equals(value)
                ? value : Task.REPEAT_NONE;
    }

    public String repeatLabel() {
        if (Task.REPEAT_DAILY.equals(repeat)) {
            return "Daily";
        }
        if (Task.REPEAT_WEEKLY.equals(repeat)) {
            return "Weekly";
        }
        if (Task.REPEAT_MONTHLY.equals(repeat)) {
            return "Monthly";
        }
        if (Task.REPEAT_YEARLY.equals(repeat)) {
            return "Yearly";
        }
        return "";
    }

    /** Whether this event lands on the given calendar day, counting its repeats. */
    public boolean occursOn(String dayKey) {
        if (dayKey == null || dayKey.length() < 10 || date == null || date.length() < 10) {
            return false;
        }
        if (dayKey.equals(date)) {
            return true;
        }
        if (!isRepeating() || dayKey.compareTo(date) < 0) {
            return false;
        }
        Calendar anchor = Dates.calendar(date);
        Calendar day = Dates.calendar(dayKey);
        if (Task.REPEAT_DAILY.equals(repeat)) {
            return true;
        }
        if (Task.REPEAT_WEEKLY.equals(repeat)) {
            return anchor.get(Calendar.DAY_OF_WEEK) == day.get(Calendar.DAY_OF_WEEK);
        }
        // A 31st anchored event falls on the last day of a shorter month, not on nothing.
        int wanted = anchor.get(Calendar.DAY_OF_MONTH);
        int on = Math.min(wanted, day.getActualMaximum(Calendar.DAY_OF_MONTH));
        if (Task.REPEAT_MONTHLY.equals(repeat)) {
            return day.get(Calendar.DAY_OF_MONTH) == on;
        }
        return Task.REPEAT_YEARLY.equals(repeat)
                && day.get(Calendar.MONTH) == anchor.get(Calendar.MONTH)
                && day.get(Calendar.DAY_OF_MONTH) == on;
    }

    /** The first day at or after fromDay that this event lands on; empty when it never does. */
    public String occurrenceOnOrAfter(String fromDay) {
        if (date == null || date.length() < 10 || fromDay == null || fromDay.length() < 10) {
            return "";
        }
        if (!isRepeating()) {
            return date.compareTo(fromDay) >= 0 ? date : "";
        }
        if (occursOn(fromDay)) {
            return fromDay;
        }
        Calendar day = Dates.calendar(fromDay);
        for (int guard = 0; guard < 400; guard++) {
            day.add(Calendar.DAY_OF_MONTH, 1);
            String key = Dates.key(day.getTime());
            if (occursOn(key)) {
                return key;
            }
        }
        return "";
    }

    /** The day an alert rule measures from, which moves with a repeating event. */
    public String alertDate() {
        if (!isRepeating()) {
            return date;
        }
        String next = occurrenceOnOrAfter(Dates.today());
        return next.isEmpty() ? date : next;
    }

    /** The next ring time for a repeating event, or 0 when nothing is due again. */
    public long nextReminderAt() {
        if (!isRepeating() || reminderAt <= 0) {
            return 0;
        }
        Calendar at = Calendar.getInstance();
        at.setTimeInMillis(reminderAt);
        int wantedDay = at.get(Calendar.DAY_OF_MONTH);
        long now = System.currentTimeMillis();
        for (int guard = 0; guard < 400; guard++) {
            if (at.getTimeInMillis() > now) {
                return at.getTimeInMillis();
            }
            if (Task.REPEAT_DAILY.equals(repeat)) {
                at.add(Calendar.DAY_OF_MONTH, 1);
            } else if (Task.REPEAT_WEEKLY.equals(repeat)) {
                at.add(Calendar.DAY_OF_MONTH, 7);
            } else if (Task.REPEAT_MONTHLY.equals(repeat)) {
                at.add(Calendar.MONTH, 1);
                at.set(Calendar.DAY_OF_MONTH,
                        Math.min(wantedDay, at.getActualMaximum(Calendar.DAY_OF_MONTH)));
            } else {
                at.add(Calendar.YEAR, 1);
            }
        }
        return 0;
    }
}
