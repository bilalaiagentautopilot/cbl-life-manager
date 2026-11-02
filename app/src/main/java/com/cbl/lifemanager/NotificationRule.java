package com.cbl.lifemanager;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

public class NotificationRule {
    public static final String FREQ_COUNT = "count";
    public static final String FREQ_INTERVAL = "interval";

    public boolean enabled = false;
    public boolean repeat = false;
    public String frequency = FREQ_COUNT;
    public int count = 20;
    public int intervalMinutes = 15;
    public int windowStart = 8 * 60;
    public int windowEnd = 22 * 60;
    public int daysMask = 0x7F;
    public boolean popup = true;
    public boolean sound = true;
    public boolean sticky = false;
    public int snoozeMinutes = 10;
    public boolean quietEnabled = false;
    public int quietStart = 22 * 60;
    public int quietEnd = 7 * 60;
    public String customTitle = "";
    public String customMessage = "";

    public boolean hasType() {
        return popup || sound || sticky;
    }

    public boolean isDaySelected(int calendarDayOfWeek) {
        if (daysMask == 0) {
            return true;
        }
        int bit = (calendarDayOfWeek + 5) % 7;
        return (daysMask & (1 << bit)) != 0;
    }

    public void toggleDay(int bit) {
        daysMask ^= (1 << bit);
    }

    /** Minutes from midnight, with 1440 treated as the end of the day. */
    public static int clampMinute(int minute, boolean allowEndOfDay) {
        int max = allowEndOfDay ? 24 * 60 : 24 * 60 - 1;
        return Math.max(0, Math.min(max, minute));
    }

    public ArrayList<Integer> triggerMinutes() {
        ArrayList<Integer> out = new ArrayList<>();
        int start = clampMinute(windowStart, false);
        int end = clampMinute(windowEnd, true);
        if (end <= start) {
            end = Math.min(24 * 60, start + 60);
        }
        if (FREQ_INTERVAL.equals(frequency)) {
            int gap = Math.max(1, Math.min(24 * 60, intervalMinutes));
            for (int minute = start; minute < end && out.size() < 300; minute += gap) {
                out.add(minute);
            }
            return out;
        }
        int span = end - start;
        int times = Math.max(1, Math.min(200, Math.min(count, span)));
        long step = Math.max(1L, span / times);
        for (int i = 0; i < times; i++) {
            int minute = (int) (start + i * step);
            if (minute >= end) {
                break;
            }
            out.add(minute);
        }
        return out;
    }

    public boolean isQuiet(int minuteOfDay) {
        if (!quietEnabled) {
            return false;
        }
        int start = clampMinute(quietStart, false);
        int end = clampMinute(quietEnd, true);
        if (start == end) {
            return false;
        }
        if (start < end) {
            return minuteOfDay >= start && minuteOfDay < end;
        }
        return minuteOfDay >= start || minuteOfDay < end;
    }

    public long nextTrigger(String eventDate, long afterMillis) {
        if (!enabled || eventDate == null || eventDate.length() < 10) {
            return 0L;
        }
        Calendar after = Calendar.getInstance();
        after.setTimeInMillis(afterMillis);

        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        Calendar eventDay = Dates.calendar(eventDate);
        eventDay.set(Calendar.HOUR_OF_DAY, 0);
        eventDay.set(Calendar.MINUTE, 0);
        eventDay.set(Calendar.SECOND, 0);
        eventDay.set(Calendar.MILLISECOND, 0);

        Calendar day;
        if (repeat) {
            day = (Calendar) eventDay.clone();
            if (day.before(today)) {
                day = (Calendar) today.clone();
            }
        } else {
            day = (Calendar) eventDay.clone();
        }

        int limit = repeat ? 371 : 1;
        for (int i = 0; i < limit; i++) {
            String dayKey = Dates.key(day.getTime());
            if (dayKey.compareTo(eventDate) >= 0
                    && (!repeat || isDaySelected(day.get(Calendar.DAY_OF_WEEK)))) {
                for (Integer minute : triggerMinutes()) {
                    Calendar candidate = (Calendar) day.clone();
                    candidate.set(Calendar.HOUR_OF_DAY, minute / 60);
                    candidate.set(Calendar.MINUTE, minute % 60);
                    candidate.set(Calendar.SECOND, 0);
                    candidate.set(Calendar.MILLISECOND, 0);
                    if (candidate.getTimeInMillis() > afterMillis
                            && !isQuiet(minute)) {
                        return candidate.getTimeInMillis();
                    }
                }
            }
            if (!repeat) {
                break;
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        return 0L;
    }

    public String frequencyLabel() {
        if (FREQ_INTERVAL.equals(frequency)) {
            return "Every " + intervalMinutes + " min";
        }
        return count + "/day";
    }

    public String windowLabel() {
        return clockLabel(windowStart) + " – " + clockLabel(windowEnd);
    }

    public String daysLabel() {
        if (daysMask == 0x7F) {
            return "Every day";
        }
        String[] labels = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        StringBuilder text = new StringBuilder();
        int selected = 0;
        for (int i = 0; i < 7; i++) {
            if ((daysMask & (1 << i)) != 0) {
                selected++;
                if (text.length() > 0) {
                    text.append(", ");
                }
                text.append(labels[i]);
            }
        }
        return selected == 0 ? "No days" : text.toString();
    }

    public String typesLabel() {
        StringBuilder text = new StringBuilder();
        if (popup) {
            text.append("Popup");
        }
        if (sound) {
            if (text.length() > 0) {
                text.append(" + ");
            }
            text.append("Sound");
        }
        if (sticky) {
            if (text.length() > 0) {
                text.append(" + ");
            }
            text.append("Sticky");
        }
        return text.length() == 0 ? "No alert type" : text.toString();
    }

    public String summary() {
        if (!enabled) {
            return "Off";
        }
        return (repeat ? "Repeating" : "Event date") + " · " + frequencyLabel()
                + " · " + windowLabel();
    }

    public static String clockLabel(int minutes) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, (minutes / 60) % 24);
        calendar.set(Calendar.MINUTE, minutes % 60);
        calendar.set(Calendar.SECOND, 0);
        return new SimpleDateFormat("h:mm a", Locale.ENGLISH)
                .format(calendar.getTime());
    }

    public NotificationRule copy() {
        NotificationRule rule = new NotificationRule();
        rule.enabled = enabled;
        rule.repeat = repeat;
        rule.frequency = frequency;
        rule.count = count;
        rule.intervalMinutes = intervalMinutes;
        rule.windowStart = windowStart;
        rule.windowEnd = windowEnd;
        rule.daysMask = daysMask;
        rule.popup = popup;
        rule.sound = sound;
        rule.sticky = sticky;
        rule.snoozeMinutes = snoozeMinutes;
        rule.quietEnabled = quietEnabled;
        rule.quietStart = quietStart;
        rule.quietEnd = quietEnd;
        rule.customTitle = customTitle;
        rule.customMessage = customMessage;
        return rule;
    }

    public JSONObject toJson() {
        JSONObject item = new JSONObject();
        try {
            item.put("enabled", enabled);
            item.put("repeat", repeat);
            item.put("frequency", frequency);
            item.put("count", count);
            item.put("intervalMinutes", intervalMinutes);
            item.put("windowStart", windowStart);
            item.put("windowEnd", windowEnd);
            item.put("daysMask", daysMask);
            item.put("popup", popup);
            item.put("sound", sound);
            item.put("sticky", sticky);
            item.put("snoozeMinutes", snoozeMinutes);
            item.put("quietEnabled", quietEnabled);
            item.put("quietStart", quietStart);
            item.put("quietEnd", quietEnd);
            item.put("customTitle", customTitle);
            item.put("customMessage", customMessage);
        } catch (JSONException failure) {
            Warn.log("NotificationRule.toJson", failure);
        }
        return item;
    }

    public static NotificationRule fromJson(JSONObject item) {
        NotificationRule rule = new NotificationRule();
        if (item == null) {
            return rule;
        }
        rule.enabled = item.optBoolean("enabled", false);
        rule.repeat = item.optBoolean("repeat", false);
        rule.frequency = item.optString("frequency", FREQ_COUNT);
        if (!FREQ_INTERVAL.equals(rule.frequency)) {
            rule.frequency = FREQ_COUNT;
        }
        rule.count = Math.max(1, Math.min(200, item.optInt("count", 20)));
        rule.intervalMinutes = Math.max(5, Math.min(1440,
                item.optInt("intervalMinutes", 15)));
        rule.windowStart = clampMinute(item.optInt("windowStart", 8 * 60), false);
        rule.windowEnd = clampMinute(item.optInt("windowEnd", 22 * 60), true);
        rule.daysMask = item.optInt("daysMask", 0x7F) & 0x7F;
        rule.popup = item.optBoolean("popup", true);
        rule.sound = item.optBoolean("sound", true);
        rule.sticky = item.optBoolean("sticky", false);
        rule.snoozeMinutes = Math.max(0, Math.min(120,
                item.optInt("snoozeMinutes", 10)));
        rule.quietEnabled = item.optBoolean("quietEnabled", false);
        rule.quietStart = clampMinute(item.optInt("quietStart", 22 * 60), false);
        rule.quietEnd = clampMinute(item.optInt("quietEnd", 7 * 60), true);
        rule.customTitle = item.optString("customTitle", "");
        rule.customMessage = item.optString("customMessage", "");
        return rule;
    }
}
