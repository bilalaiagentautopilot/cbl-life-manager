package com.cbl.lifemanager;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;

/**
 * One dated thing that runs out: a paper, a course of medicine, a card, a subscription.
 * Only the date matters — the app works out how close it is and when to say something.
 */
public class Expiry {
    public static final String KIND_DOCUMENT = "document";
    public static final String KIND_MEDICINE = "medicine";
    public static final String KIND_CARD = "card";
    public static final String KIND_SUBSCRIPTION = "subscription";

    static final String[] KINDS = {KIND_DOCUMENT, KIND_MEDICINE, KIND_CARD, KIND_SUBSCRIPTION};

    /** The three days before the date that get an alert, then the quieter one at a fortnight. */
    static final int[] ALERT_DAYS = {30, 7, 1};
    static final int SOFT_DAYS = 15;

    public String id = Store.newId();
    public String name = "";
    public String kind = KIND_DOCUMENT;
    public String dateKey = "";
    public String note = "";
    /** Which of ALERT_DAYS has already rung, so one expiry is never alerted twice a day. */
    public int rungDays = 0;
    public boolean softRung = false;

    JSONObject toJson() {
        JSONObject item = new JSONObject();
        try {
            item.put("id", id);
            item.put("name", name);
            item.put("kind", kind);
            item.put("date", dateKey);
            if (!note.isEmpty()) {
                item.put("note", note);
            }
            if (rungDays != 0) {
                item.put("rung", rungDays);
            }
            if (softRung) {
                item.put("soft", true);
            }
        } catch (JSONException failure) {
            Warn.log("Expiry.toJson", failure);
        }
        return item;
    }

    static Expiry fromJson(JSONObject item) {
        Expiry expiry = new Expiry();
        expiry.id = item.optString("id", expiry.id);
        expiry.name = item.optString("name", "");
        expiry.kind = item.optString("kind", KIND_DOCUMENT);
        expiry.dateKey = item.optString("date", "");
        expiry.note = item.optString("note", "");
        expiry.rungDays = item.optInt("rung", 0);
        expiry.softRung = item.optBoolean("soft", false);
        return expiry;
    }

    boolean valid() {
        return name != null && !name.trim().isEmpty() && isDay(dateKey);
    }

    /** A day key is the ten characters yyyy-MM-dd; nothing else is worth trusting. */
    static boolean isDay(String key) {
        if (key == null || key.length() != 10 || key.charAt(4) != '-' || key.charAt(7) != '-') {
            return false;
        }
        for (int i = 0; i < 10; i++) {
            if (i != 4 && i != 7 && (key.charAt(i) < '0' || key.charAt(i) > '9')) {
                return false;
            }
        }
        return true;
    }

    long timeMillis() {
        if (!isDay(dateKey)) {
            return 0;
        }
        Calendar day = Dates.calendar(dateKey);
        day.set(Calendar.HOUR_OF_DAY, 9);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        return day.getTimeInMillis();
    }

    /** Whole days from today to the date: negative means it already ran out. */
    int daysAway() {
        if (!isDay(dateKey)) {
            return Integer.MAX_VALUE;
        }
        Calendar today = Dates.calendar(Dates.today());
        Calendar target = Dates.calendar(dateKey);
        long delta = target.getTimeInMillis() - today.getTimeInMillis();
        return (int) Math.round(delta / (24D * 60 * 60 * 1000));
    }

    static String kindLabel(Context context, String kind) {
        if (KIND_MEDICINE.equals(kind)) {
            return context.getString(R.string.expiry_kind_medicine);
        }
        if (KIND_CARD.equals(kind)) {
            return context.getString(R.string.expiry_kind_card);
        }
        if (KIND_SUBSCRIPTION.equals(kind)) {
            return context.getString(R.string.expiry_kind_subscription);
        }
        return context.getString(R.string.expiry_kind_document);
    }

    String label(Context context) {
        return name + " · " + kindLabel(context, kind);
    }

    /**
     * The line under the name: how far off it is, in the words a person would use.
     */
    String whenText(Context context) {
        int away = daysAway();
        if (away == 0) {
            return context.getString(R.string.expiry_today);
        }
        if (away == 1) {
            return context.getString(R.string.expiry_tomorrow);
        }
        if (away == -1) {
            return context.getString(R.string.expiry_yesterday);
        }
        if (away < 0) {
            return context.getString(R.string.expiry_expired_ago, -away);
        }
        return context.getString(R.string.expiry_in_days, away);
    }

    /**
     * Which lead is due right now, or -1. Read from the calendar rather than from the alarm's
     * own timestamp: a late alarm, a clock change or a missed boot all shift that by hours,
     * and the day the item is on has not moved.
     */
    static int leadDueNow(Expiry expiry) {
        int away = expiry.daysAway();
        if (away < 0) {
            return -1;
        }
        for (int lead : ALERT_DAYS) {
            if (away == lead && expiry.rungDays != lead) {
                return lead;
            }
        }
        if (away == SOFT_DAYS && !expiry.softRung) {
            return SOFT_DAYS;
        }
        return -1;
    }

    void markRung(int lead) {
        if (lead == SOFT_DAYS) {
            softRung = true;
        } else {
            rungDays = lead;
        }
    }

    /**
     * The next morning this item still has something to say. The leads are measured backwards
     * from the date, so the fourteen-day wait comes between the thirty and the seven — the
     * earliest future time wins, not the first one tried.
     */
    long nextAlarmAt() {
        long now = System.currentTimeMillis();
        long next = 0;
        for (int lead : ALERT_DAYS) {
            next = earlier(next, available(ringAt(lead), rungDays != lead, now));
        }
        next = earlier(next, available(ringAt(SOFT_DAYS), !softRung, now));
        return next;
    }

    private static long available(long at, boolean unwritten, long now) {
        return unwritten && at > now ? at : 0;
    }

    private static long earlier(long current, long candidate) {
        if (candidate == 0) {
            return current;
        }
        return current == 0 || candidate < current ? candidate : current;
    }

    private long ringAt(int lead) {
        if (!isDay(dateKey)) {
            return 0;
        }
        Calendar day = Dates.calendar(dateKey);
        day.add(Calendar.DAY_OF_YEAR, -lead);
        day.set(Calendar.HOUR_OF_DAY, 9);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        return day.getTimeInMillis();
    }

    static String summary(Context context, int soon, int gone) {
        if (gone > 0) {
            return context.getString(R.string.expiry_summary_gone, gone, soon);
        }
        if (soon == 1) {
            return context.getString(R.string.expiry_summary_one);
        }
        if (soon > 1) {
            return context.getString(R.string.expiry_summary_soon, soon);
        }
        return context.getString(R.string.expiry_summary_none);
    }

    static int[] countUp(ArrayList<Expiry> items) {
        int soon = 0;
        int gone = 0;
        for (Expiry item : items) {
            int away = item.daysAway();
            if (away < 0) {
                gone++;
            } else if (away <= 30) {
                soon++;
            }
        }
        return new int[]{soon, gone};
    }
}
