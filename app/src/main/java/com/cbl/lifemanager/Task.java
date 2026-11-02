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
