package com.cbl.lifemanager;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;

/**
 * Daily / Weekly / Monthly pill switch. Both routine screens carry an identical
 * triple of segments, so the on/off styling lives here instead of twice over.
 */
final class RoutineModeSwitch {
    interface Listener {
        void onPick(String workType);
    }

    private final Activity activity;
    private final TextView daily;
    private final TextView weekly;
    private final TextView monthly;

    RoutineModeSwitch(Activity activity, Listener listener) {
        this.activity = activity;
        daily = bind(R.id.routineSegDaily, WorkItem.DAILY, listener);
        weekly = bind(R.id.routineSegWeekly, WorkItem.WEEKLY, listener);
        monthly = bind(R.id.routineSegMonthly, WorkItem.MONTHLY, listener);
    }

    void show(String workType) {
        style(daily, WorkItem.DAILY.equals(workType));
        style(weekly, WorkItem.WEEKLY.equals(workType));
        style(monthly, WorkItem.MONTHLY.equals(workType));
    }

    private TextView bind(int id, final String workType, final Listener listener) {
        TextView segment = (TextView) activity.findViewById(id);
        segment.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onPick(workType);
            }
        });
        return segment;
    }

    private void style(TextView segment, boolean on) {
        segment.setBackgroundResource(on ? R.drawable.segment_on : 0);
        segment.setTextColor(activity.getColor(on ? R.color.on_primary : R.color.text_secondary));
    }
}
