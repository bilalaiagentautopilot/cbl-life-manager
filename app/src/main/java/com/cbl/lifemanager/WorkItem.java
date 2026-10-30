package com.cbl.lifemanager;

import java.util.Calendar;
import java.util.HashMap;

public class WorkItem {
    public static final String DAILY = "daily";
    public static final String WEEKLY = "weekly";
    public static final String MONTHLY = "monthly";

    public static final int ALL_DAYS = 0x7F;
    public static final String[] DAY_NAMES = {
            "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"
    };
    public static final String[] DAY_FULL_NAMES = {
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    };

    public String id;
    public String text;
    public String type;
    public int days;
    public HashMap<String, Boolean> checks;

    public WorkItem(String id, String text, String type) {
        this(id, text, type, new HashMap<String, Boolean>(), ALL_DAYS);
    }

    public WorkItem(String id, String text, String type, HashMap<String, Boolean> checks) {
        this(id, text, type, checks, ALL_DAYS);
    }

    public WorkItem(String id, String text, String type, HashMap<String, Boolean> checks,
                    int days) {
        this.id = id;
        this.text = text;
        this.type = type;
        this.checks = checks == null ? new HashMap<String, Boolean>() : checks;
        this.days = days <= 0 ? ALL_DAYS : (days & ALL_DAYS);
        if (this.days == 0) {
            this.days = ALL_DAYS;
        }
    }

    public boolean isChecked(String periodKey) {
        Boolean value = checks.get(periodKey);
        return value != null && value;
    }

    public void setChecked(String periodKey, boolean checked) {
        if (checked) {
            checks.put(periodKey, true);
        } else {
            checks.remove(periodKey);
        }
    }

    public boolean occursOn(String dateKey) {
        if (!DAILY.equals(type)) {
            return true;
        }
        int index = dayIndex(dateKey);
        return index >= 0 && (days & (1 << index)) != 0;
    }

    public boolean hasDay(int index) {
        return index >= 0 && index < 7 && (days & (1 << index)) != 0;
    }

    public void setDay(int index, boolean on) {
        if (index < 0 || index > 6) {
            return;
        }
        if (on) {
            days |= 1 << index;
        } else {
            days &= ~(1 << index);
        }
    }

    public boolean isEveryDay() {
        return days == ALL_DAYS;
    }

    public String daysLabel() {
        if (isEveryDay()) {
            return "Every day";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if (hasDay(i)) {
                if (out.length() > 0) {
                    out.append(" · ");
                }
                out.append(DAY_NAMES[i]);
            }
        }
        return out.length() == 0 ? "No days" : out.toString();
    }

    public static int dayIndex(String dateKey) {
        Calendar day = Dates.calendar(dateKey);
        return (day.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    public static String dayName(int index) {
        if (index < 0 || index > 6) {
            index = 0;
        }
        return DAY_NAMES[index];
    }

    public static String dayFullName(int index) {
        if (index < 0 || index > 6) {
            index = 0;
        }
        return DAY_FULL_NAMES[index];
    }

    public static String typeLabel(String type) {
        if (DAILY.equals(type)) {
            return "Daily Routine";
        }
        if (WEEKLY.equals(type)) {
            return "Weekly Routine";
        }
        return "Monthly Routine";
    }
}
