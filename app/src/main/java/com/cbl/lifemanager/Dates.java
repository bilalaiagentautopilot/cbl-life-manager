package com.cbl.lifemanager;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

final class Dates {
    private Dates() {
    }

    static String key(Date date) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(date);
    }

    static String today() {
        return key(new Date());
    }

    static Date parse(String key) {
        try {
            return new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).parse(key);
        } catch (Exception e) {
            return new Date();
        }
    }

    static Calendar calendar(String key) {
        Calendar c = Calendar.getInstance();
        if (key != null && !key.isEmpty()) {
            c.setTime(parse(key));
        }
        return c;
    }

    /** Milliseconds for a date key plus a "10:30 AM"-style time; 0 when either is unusable. */
    static long millis(String key, String time) {
        if (key == null || key.isEmpty() || time == null || time.trim().isEmpty()) {
            return 0;
        }
        try {
            return new SimpleDateFormat("yyyy-MM-dd h:mm a", Locale.ENGLISH)
                    .parse(key + " " + time.trim()).getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    static String full(String key) {
        return new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.ENGLISH).format(parse(key));
    }

    static String display(String key) {
        if (today().equals(key)) {
            return "Today, " + new SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH).format(parse(key));
        }
        return full(key);
    }

    static String shortDate(String key) {
        if (today().equals(key)) {
            return "Today";
        }
        return new SimpleDateFormat("MMM d", Locale.ENGLISH).format(parse(key));
    }

    static String medium(String key) {
        return new SimpleDateFormat("EEE, MMM d, yyyy", Locale.ENGLISH).format(parse(key));
    }

    static String monthYear(int year, int monthZeroBased) {
        Calendar c = Calendar.getInstance();
        c.set(year, monthZeroBased, 1);
        return new SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(c.getTime());
    }

    static String monthKey(int year, int monthZeroBased) {
        return new SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(
                new GregorianDate(year, monthZeroBased, 1).toDate());
    }

    static int daysInMonth(int year, int monthZeroBased) {
        Calendar c = Calendar.getInstance();
        c.set(year, monthZeroBased, 1);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    /** Number of blank cells before the 1st when the week starts on Monday. */
    static int firstDayOffset(int year, int monthZeroBased) {
        Calendar c = Calendar.getInstance();
        c.set(year, monthZeroBased, 1);
        int dow = c.get(Calendar.DAY_OF_WEEK);
        return (dow + 5) % 7;
    }

    static String weekdayName(String key) {
        return new SimpleDateFormat("EEEE", Locale.ENGLISH).format(parse(key));
    }

    static String weekdayLetter(int dayOfWeek) {
        switch (dayOfWeek) {
            case Calendar.SUNDAY: return "S";
            case Calendar.MONDAY: return "M";
            case Calendar.TUESDAY: return "T";
            case Calendar.WEDNESDAY: return "W";
            case Calendar.THURSDAY: return "T";
            case Calendar.FRIDAY: return "F";
            default: return "S";
        }
    }

    static String weekdayShort(int dayOfWeek) {
        switch (dayOfWeek) {
            case Calendar.SUNDAY: return "Su";
            case Calendar.MONDAY: return "Mo";
            case Calendar.TUESDAY: return "Tu";
            case Calendar.WEDNESDAY: return "We";
            case Calendar.THURSDAY: return "Th";
            case Calendar.FRIDAY: return "Fr";
            default: return "Sa";
        }
    }

    static Calendar weekStart(String key) {
        Calendar c = calendar(key);
        int dow = c.get(Calendar.DAY_OF_WEEK);
        c.add(Calendar.DAY_OF_MONTH, -((dow + 5) % 7));
        return c;
    }

    static String weekRange(String anyDayKey) {
        Calendar start = weekStart(anyDayKey);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DAY_OF_MONTH, 6);
        boolean sameYear = start.get(Calendar.YEAR) == end.get(Calendar.YEAR);
        SimpleDateFormat startFormat = new SimpleDateFormat(
                sameYear ? "MMM d" : "MMM d, yyyy", Locale.ENGLISH);
        SimpleDateFormat endFormat = new SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH);
        return startFormat.format(start.getTime()) + " – " + endFormat.format(end.getTime());
    }

    static String time(long millis) {
        return new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(new Date(millis));
    }

    static String dateTime(long millis) {
        return new SimpleDateFormat("EEE, MMM d • h:mm a", Locale.ENGLISH)
                .format(new Date(millis));
    }

    static String monthDayShort(String key) {
        return new SimpleDateFormat("MMM d", Locale.ENGLISH).format(parse(key));
    }

    /** Monthly week bucket key, e.g. 2026-10-W2. Months use four or five buckets. */
    static String weekSlotKey(String dateKey) {
        Calendar day = calendar(dateKey);
        int year = day.get(Calendar.YEAR);
        int month = day.get(Calendar.MONTH);
        int dayOfMonth = day.get(Calendar.DAY_OF_MONTH);
        return monthKey(year, month) + "-W" + (((dayOfMonth - 1) / 7) + 1);
    }

    static int weekSlotCount(int year, int monthZeroBased) {
        return (daysInMonth(year, monthZeroBased) + 6) / 7;
    }

    private static final class GregorianDate {
        private final Calendar c;

        GregorianDate(int year, int month, int day) {
            c = Calendar.getInstance();
            c.set(year, month, day, 12, 0, 0);
            c.set(Calendar.MILLISECOND, 0);
        }

        Date toDate() {
            return c.getTime();
        }
    }
}
