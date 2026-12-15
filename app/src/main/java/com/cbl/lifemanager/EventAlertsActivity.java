package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class EventAlertsActivity extends Activity {
    private LinearLayout alertsList;
    private TextView alertsEmpty;
    private TextView alertsCountLabel;
    private TextView hubStatusLine;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_event_alert_hub);

        alertsList = findViewById(R.id.alertsList);
        alertsEmpty = findViewById(R.id.alertsEmpty);
        alertsCountLabel = findViewById(R.id.alertsCountLabel);
        hubStatusLine = findViewById(R.id.hubStatusLine);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.event_alert_hub_title);
        subtitle.setText(R.string.event_alert_hub_subtitle);
        findViewById(R.id.profileButton).setVisibility(View.GONE);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.hubNotificationSettings).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            Intent intent;
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                                intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                            } else {
                                intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                                intent.setData(Uri.parse("package:" + getPackageName()));
                            }
                            startActivity(intent);
                        } catch (Exception failure) {
                            Warn.log("EventAlertsActivity.appNotificationSettings", failure);
                            Toast.makeText(EventAlertsActivity.this, R.string.event_alert_no_screen,
                                           Toast.LENGTH_SHORT).show();
                        }
                    }
                });
        findViewById(R.id.hubExactAlarm).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    return;
                }
                try {
                    Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                } catch (Exception failure) {
                    Warn.log("EventAlertsActivity.exactAlarmSettings", failure);
                    Toast.makeText(EventAlertsActivity.this, R.string.event_alert_no_screen,
                                   Toast.LENGTH_SHORT).show();
                }
            }
        });
        findViewById(R.id.hubBatterySettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(
                            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                } catch (Exception failure) {
                    Warn.log("EventAlertsActivity.batterySettings", failure);
                    Toast.makeText(EventAlertsActivity.this, R.string.event_alert_no_screen,
                                   Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        refreshStatus();

        String today = Dates.today();
        ArrayList<Event> events = Store.loadEvents(this);
        Collections.sort(events, new Comparator<Event>() {
            @Override
            public int compare(Event a, Event b) {
                boolean aFuture = a.date.compareTo(today) >= 0;
                boolean bFuture = b.date.compareTo(today) >= 0;
                if (aFuture != bFuture) {
                    return aFuture ? -1 : 1;
                }
                int dateCompare = a.date.compareTo(b.date);
                if (!aFuture) {
                    dateCompare = -dateCompare;
                }
                if (dateCompare != 0) {
                    return dateCompare;
                }
                return a.title.compareToIgnoreCase(b.title);
            }
        });

        int active = 0;
        for (Event event : events) {
            if (event.rule != null && event.rule.enabled) {
                active++;
            }
        }
        if (events.isEmpty()) {
            alertsCountLabel.setVisibility(View.GONE);
        } else {
            alertsCountLabel.setVisibility(View.VISIBLE);
            alertsCountLabel.setText(getString(R.string.event_alert_hub_count,
                    events.size(), active));
        }

        alertsList.removeAllViews();
        alertsEmpty.setVisibility(events.isEmpty() ? View.VISIBLE : View.GONE);
        for (Event event : events) {
            alertsList.addView(buildRow(event));
        }
    }

    /** Read straight from Android, because a blocked permission means no alerts at all. */
    private void refreshStatus() {
        NotificationManager manager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean posted = manager != null && manager.areNotificationsEnabled();
        String onOff = getString(posted ? R.string.settings_alerts_on : R.string.settings_alerts_off);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager alarms = (AlarmManager) getSystemService(ALARM_SERVICE);
            boolean exact = alarms != null && alarms.canScheduleExactAlarms();
            hubStatusLine.setText(getString(R.string.event_alert_status, onOff,
                    getString(exact ? R.string.event_alert_exact_allowed
                            : R.string.event_alert_exact_blocked)));
        } else {
            hubStatusLine.setText(getString(R.string.event_alert_status_simple, onOff));
        }
        hubStatusLine.setTextColor(getColor(posted ? R.color.primary : R.color.danger));
    }

    private View buildRow(final Event event) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.row_card_bg);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(8);
        card.setLayoutParams(cardParams);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = new TextView(this);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        name.setLayoutParams(nameParams);
        name.setText(event.title);
        name.setTextColor(getColor(R.color.text));
        name.setTextSize(14f);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setMaxLines(2);
        top.addView(name);

        boolean enabled = event.rule != null && event.rule.enabled;
        TextView status = new TextView(this);
        status.setText(enabled ? R.string.event_alert_on : R.string.event_alert_off);
        status.setTextSize(11f);
        status.setTypeface(null, android.graphics.Typeface.BOLD);
        status.setPadding(dp(8), dp(4), dp(8), dp(4));
        status.setBackgroundResource(enabled
                ? R.drawable.badge_bg
                : R.drawable.input_bg_v2);
        status.setTextColor(getColor(enabled
                ? R.color.primary
                : R.color.text_tertiary));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        statusParams.leftMargin = dp(8);
        status.setLayoutParams(statusParams);
        top.addView(status);
        card.addView(top);

        TextView meta = new TextView(this);
        StringBuilder metaText = new StringBuilder(Dates.medium(event.date));
        if (event.time != null && !event.time.isEmpty()) {
            metaText.append(" · ").append(event.time);
        }
        if (event.isRepeating()) {
            metaText.append(" · ")
                    .append(getString(R.string.event_repeats, event.repeatLabel()));
        }
        meta.setText(metaText);
        meta.setTextColor(getColor(R.color.text_secondary));
        meta.setTextSize(12f);
        meta.setPadding(0, dp(4), 0, 0);
        card.addView(meta);

        TextView summary = new TextView(this);
        if (event.rule == null) {
            summary.setText(R.string.event_alert_no_rule);
        } else if (!event.rule.enabled) {
            summary.setText(R.string.event_alert_off);
        } else {
            summary.setText(event.rule.summary());
        }
        summary.setTextColor(getColor(enabled ? R.color.primary : R.color.text_tertiary));
        summary.setTextSize(13f);
        summary.setPadding(0, dp(3), 0, 0);
        card.addView(summary);

        if (enabled) {
            long next = event.rule.nextTrigger(event.alertDate(), System.currentTimeMillis());
            if (next > 0) {
                TextView nextView = new TextView(this);
                nextView.setText(getString(R.string.event_alert_next, Dates.dateTime(next)));
                nextView.setTextColor(getColor(R.color.text_secondary));
                nextView.setTextSize(11f);
                nextView.setPadding(0, dp(3), 0, 0);
                card.addView(nextView);
            }
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(9);
        actions.setLayoutParams(actionsParams);

        TextView edit = new TextView(this);
        edit.setText(R.string.event_alert_edit);
        edit.setTextColor(getColor(R.color.primary));
        edit.setTextSize(12f);
        edit.setTypeface(null, android.graphics.Typeface.BOLD);
        edit.setGravity(Gravity.CENTER);
        edit.setBackgroundResource(R.drawable.btn_soft);
        edit.setPadding(dp(14), 0, dp(14), 0);
        edit.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(44)));
        edit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openRule(event);
            }
        });
        actions.addView(edit);

        TextView open = new TextView(this);
        open.setText(R.string.event_alert_open_event);
        open.setTextColor(getColor(R.color.text_secondary));
        open.setTextSize(12f);
        open.setGravity(Gravity.CENTER);
        open.setPadding(dp(14), 0, dp(14), 0);
        open.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(44)));
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(EventAlertsActivity.this,
                        EventEditorActivity.class);
                intent.putExtra(EventEditorActivity.EXTRA_EVENT_ID, event.id);
                startActivity(intent);
            }
        });
        actions.addView(open);
        card.addView(actions);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openRule(event);
            }
        });
        return card;
    }

    private void openRule(Event event) {
        Intent intent = new Intent(this, AlertRuleActivity.class);
        intent.putExtra(AlertRuleActivity.EXTRA_EVENT_ID, event.id);
        startActivity(intent);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
