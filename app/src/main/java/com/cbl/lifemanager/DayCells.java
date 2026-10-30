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
        applyNumber(activity, number, selected, today, hasEvent, false);
    }

    static void applyNumber(Activity activity, TextView number, boolean selected,
                            boolean today, boolean hasEvent, boolean compact) {
        if (today) {
            number.setBackgroundResource(selected
                    ? R.drawable.day_today_selected
                    : R.drawable.day_today);
            number.setTextColor(activity.getColor(R.color.primary_dark));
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

    static boolean showDot(boolean today, boolean hasEvent) {
        return today && hasEvent;
    }
}
