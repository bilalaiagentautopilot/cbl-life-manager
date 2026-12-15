package com.cbl.lifemanager;

import android.app.Activity;
import android.graphics.Typeface;
import android.widget.TextView;

/** One place for date-number styling so Home, month popup, Events and Tracker agree. */
final class DayCells {
    private DayCells() {
    }

    static void applyNumber(Activity activity, TextView number, boolean selected,
                            boolean today, boolean hasEvent) {
        applyNumber(activity, number, selected, today, hasEvent, false, false);
    }

    static void applyNumber(Activity activity, TextView number, boolean selected,
                            boolean today, boolean hasEvent, boolean compact) {
        applyNumber(activity, number, selected, today, hasEvent, compact, false);
    }

    static void applyNumber(Activity activity, TextView number, boolean selected,
                            boolean today, boolean hasEvent, boolean compact, boolean isBlackDay) {
        if (isBlackDay) {
            int background;
            if (selected) {
                background = R.drawable.day_black_selected;
            } else if (today) {
                background = R.drawable.day_black_today;
            } else {
                background = R.drawable.day_black;
            }
            number.setBackgroundResource(background);
            number.setTextColor(0xFFFFFFFF);
            number.setTypeface(null, Typeface.BOLD);
            return;
        }
        if (today) {
            if (selected) {
                number.setBackgroundResource(R.drawable.day_today_selected);
                number.setTextColor(activity.getColor(R.color.on_primary));
            } else {
                number.setBackgroundResource(R.drawable.day_today);
                number.setTextColor(activity.getColor(R.color.primary));
            }
            number.setTypeface(null, Typeface.BOLD);
        } else if (selected) {
            int background;
            if (compact) {
                background = R.drawable.day_selected_small;
            } else {
                background = hasEvent ? R.drawable.day_selected_event : R.drawable.day_selected;
            }
            number.setBackgroundResource(background);
            number.setTextColor(activity.getColor(R.color.primary_dark));
            number.setTypeface(null, Typeface.BOLD);
        } else if (hasEvent) {
            number.setBackgroundResource(R.drawable.day_event_bg);
            number.setTextColor(activity.getColor(R.color.primary_dark));
            number.setTypeface(null, Typeface.BOLD);
        } else {
            number.setBackgroundColor(activity.getColor(R.color.transparent));
            number.setTextColor(activity.getColor(R.color.text));
            number.setTypeface(null, Typeface.NORMAL);
        }
    }

    /** Every date that carries an event gets the dot, not only today. */
    static boolean showDot(boolean hasEvent) {
        return hasEvent;
    }

    static boolean showDot(boolean hasEvent, boolean isToday) {
        return hasEvent || isToday;
    }
}
