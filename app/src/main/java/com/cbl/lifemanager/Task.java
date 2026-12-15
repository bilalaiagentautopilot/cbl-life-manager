package com.cbl.lifemanager;

import android.text.TextUtils;

import java.util.Calendar;

public class Task {
    public static final String PRIORITY_HIGH = "high";
    public static final String PRIORITY_MEDIUM = "medium";
    public static final String PRIORITY_LOW = "low";

    public static final String REPEAT_NONE = "";
    public static final String REPEAT_DAILY = "daily";
    public static final String REPEAT_WEEKLY = "weekly";
    public static final String REPEAT_MONTHLY = "monthly";
    public static final String REPEAT_YEARLY = "yearly";

    public String id;
    public String text;
    public boolean done;
    public String category;
    public String date;
    public String time;
    public String priority;
    public String repeat;
    /** Minutes before the task time that it should ring, or -1 for no reminder. */
    public int reminderMinutes = -1;

    public Task(String id, String text, String category, String date, boolean done) {
        this(id, text, category, date, done, "", "");
    }

    public Task(String id, String text, String category, String date, boolean done,
                String time, String priority) {
        this(id, text, category, date, done, time, priority, REPEAT_NONE);
    }

    public Task(String id, String text, String category, String date, boolean done,
                String time, String priority, String repeat) {
        this.id = id;
        this.text = text;
        this.category = category;
        this.date = date == null ? "" : date;
        this.done = done;
        this.time = time == null ? "" : time;
        this.priority = priority == null ? "" : priority;
        this.repeat = isKnownRepeat(repeat) ? repeat : REPEAT_NONE;
    }

    private static boolean isKnownRepeat(String value) {
        return REPEAT_DAILY.equals(value) || REPEAT_WEEKLY.equals(value)
                || REPEAT_MONTHLY.equals(value) || REPEAT_YEARLY.equals(value);
    }

    public boolean isRepeating() {
        return !REPEAT_NONE.equals(repeat);
    }

    public String repeatLabel() {
        if (REPEAT_DAILY.equals(repeat)) {
            return "Daily";
        }
        if (REPEAT_WEEKLY.equals(repeat)) {
            return "Weekly";
        }
        if (REPEAT_MONTHLY.equals(repeat)) {
            return "Monthly";
        }
        if (REPEAT_YEARLY.equals(repeat)) {
            return "Yearly";
        }
        return "";
    }

    /**
     * The date this task should land on once it has been ticked off. A task whose stored
     * date already slipped into the past restarts from today so one missed week does not
     * mean seven catch-up entries.
     */
    public String nextDate() {
        if (!isRepeating()) {
            return date;
        }
        String today = Dates.today();
        String base = TextUtils.isEmpty(date) || date.compareTo(today) < 0 ? today : date;
        Calendar day = Dates.calendar(base);
        day.set(Calendar.HOUR_OF_DAY, 12);
        int wantedDayOfMonth = day.get(Calendar.DAY_OF_MONTH);
        if (REPEAT_DAILY.equals(repeat)) {
            day.add(Calendar.DAY_OF_MONTH, 1);
        } else if (REPEAT_WEEKLY.equals(repeat)) {
            day.add(Calendar.DAY_OF_MONTH, 7);
        } else if (REPEAT_MONTHLY.equals(repeat)) {
            day.add(Calendar.MONTH, 1);
            // Without this a task set to the 31st creeps backwards month after month.
            day.set(Calendar.DAY_OF_MONTH,
                    Math.min(wantedDayOfMonth, day.getActualMaximum(Calendar.DAY_OF_MONTH)));
        } else {
            day.add(Calendar.YEAR, 1);
        }
        return Dates.key(day.getTime());
    }

    /** Past this many days unticked, a task stops looking new and starts looking stuck. */
    public static final int AGED_DAYS = 3;

    /** Whole days the due date has slipped by, or 0 when there is no date or it is still ahead. */
    public int daysOverdue() {
        if (TextUtils.isEmpty(date)) {
            return 0;
        }
        Calendar due = Dates.calendar(date);
        Calendar today = Dates.calendar(Dates.today());
        due.set(Calendar.HOUR_OF_DAY, 12);
        today.set(Calendar.HOUR_OF_DAY, 12);
        long delta = today.getTimeInMillis() - due.getTimeInMillis();
        int days = (int) Math.round(delta / (24D * 60 * 60 * 1000));
        return days < 0 ? 0 : days;
    }

    /**
     * When this task should ring. A repeating task steps forward to its next occurrence so
     * the reminder keeps coming even while the row stays unticked.
     */
    public long reminderAt() {
        if (reminderMinutes < 0) {
            return 0;
        }
        long start = Dates.millis(date, time);
        if (start <= 0) {
            if (date == null || date.isEmpty()) {
                return 0;
            }
            // A date-only task has no hour to ring against, so it would silently never remind.
            // 09:00 matches the daily khata digest alarm.
            Calendar morning = Dates.calendar(date);
            morning.set(Calendar.HOUR_OF_DAY, 9);
            morning.set(Calendar.MINUTE, 0);
            morning.set(Calendar.SECOND, 0);
            start = morning.getTimeInMillis();
        }
        long at = start - reminderMinutes * 60000L;
        if (!isRepeating()) {
            return at;
        }
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(start);
        int wantedDay = day.get(Calendar.DAY_OF_MONTH);
        long now = System.currentTimeMillis();
        for (int guard = 0; guard < 400 && at <= now; guard++) {
            if (REPEAT_DAILY.equals(repeat)) {
                day.add(Calendar.DAY_OF_MONTH, 1);
            } else if (REPEAT_WEEKLY.equals(repeat)) {
                day.add(Calendar.DAY_OF_MONTH, 7);
            } else if (REPEAT_MONTHLY.equals(repeat)) {
                day.add(Calendar.MONTH, 1);
                day.set(Calendar.DAY_OF_MONTH,
                        Math.min(wantedDay, day.getActualMaximum(Calendar.DAY_OF_MONTH)));
            } else {
                day.add(Calendar.YEAR, 1);
            }
            at = day.getTimeInMillis() - reminderMinutes * 60000L;
        }
        return at;
    }

    public int priorityRank() {
        if (PRIORITY_HIGH.equals(priority)) {
            return 0;
        }
        if (PRIORITY_MEDIUM.equals(priority)) {
            return 1;
        }
        if (PRIORITY_LOW.equals(priority)) {
            return 2;
        }
        return 3;
    }

    public String priorityLabel() {
        if (PRIORITY_HIGH.equals(priority)) {
            return "High";
        }
        if (PRIORITY_MEDIUM.equals(priority)) {
            return "Medium";
        }
        if (PRIORITY_LOW.equals(priority)) {
            return "Low";
        }
        return "";
    }
}
