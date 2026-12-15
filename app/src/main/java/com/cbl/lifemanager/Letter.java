package com.cbl.lifemanager;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Date;

/**
 * A note to yourself that stays shut until a date you pick. Reading it months later is the
 * whole feature, so the only two fields that matter are when it was written and when it opens.
 */
public class Letter {
    /** The three choices on offer, plus a date of your own. */
    static final int[] OPEN_MONTHS = {3, 6, 12};

    public String id = Store.newId();
    public String body = "";
    public long writtenAt;
    public long openAt;
    /** So the "your letter is open" notification is posted once, not on every relaunch. */
    public boolean announced;

    JSONObject toJson() {
        JSONObject item = new JSONObject();
        try {
            item.put("id", id);
            item.put("body", body);
            item.put("written", writtenAt);
            item.put("openAt", openAt);
            if (announced) {
                item.put("announced", true);
            }
        } catch (JSONException failure) {
            Warn.log("Letter.toJson", failure);
        }
        return item;
    }

    static Letter fromJson(JSONObject item) {
        Letter letter = new Letter();
        letter.id = item.optString("id", letter.id);
        letter.body = item.optString("body", "");
        letter.writtenAt = item.optLong("written", 0L);
        letter.openAt = item.optLong("openAt", 0L);
        letter.announced = item.optBoolean("announced", false);
        return letter;
    }

    boolean valid() {
        return body != null && !body.trim().isEmpty() && openAt > writtenAt;
    }

    boolean isOpen(long now) {
        return openAt <= now;
    }

    /** The morning of the opening day — a letter should not land at three in the afternoon. */
    static long openingMorning(Calendar written, int months) {
        Calendar day = (Calendar) written.clone();
        day.add(Calendar.MONTH, months);
        return nineOn(day);
    }

    static long nineOn(Calendar day) {
        day.set(Calendar.HOUR_OF_DAY, 9);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        return day.getTimeInMillis();
    }

    String openDateKey() {
        return Dates.key(new Date(openAt));
    }

    int daysUntil(long now) {
        Calendar today = Dates.calendar(Dates.today());
        Calendar opens = Dates.calendar(Dates.key(new Date(openAt)));
        long delta = opens.getTimeInMillis() - today.getTimeInMillis();
        return (int) Math.round(delta / (24D * 60 * 60 * 1000));
    }

    /** The line on the row: how long the seal holds, or that it is over. */
    String statusText(Context context, long now) {
        if (isOpen(now)) {
            return context.getString(R.string.letter_ready);
        }
        int days = daysUntil(now);
        if (days == 1) {
            return context.getString(R.string.letter_in_tomorrow);
        }
        return context.getString(R.string.letter_in_days, Math.max(1, days));
    }

    String writtenText(Context context) {
        return context.getString(R.string.letter_written_on, Dates.medium(
                Dates.key(new Date(writtenAt))));
    }

    /**
     * "4 months ago you wrote this…" once it is open — the words the feature is really for.
     */
    String agoText(Context context) {
        long ms = System.currentTimeMillis() - writtenAt;
        int days = (int) Math.round(ms / (24D * 60 * 60 * 1000));
        int months = days / 30;
        if (months >= 1) {
            return context.getString(R.string.letter_ago_months, months);
        }
        return context.getString(R.string.letter_ago_days, Math.max(0, days));
    }
}
