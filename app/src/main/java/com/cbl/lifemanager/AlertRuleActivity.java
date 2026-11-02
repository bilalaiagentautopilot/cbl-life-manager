package com.cbl.lifemanager;

import android.Manifest;
import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;

public class AlertRuleActivity extends Activity {
    public static final String EXTRA_EVENT_ID = "extra_event_id";
    public static final String EXTRA_EVENT_TITLE = "extra_event_title";
    public static final String EXTRA_EVENT_DATE = "extra_event_date";
    public static final String EXTRA_EVENT_TIME = "extra_event_time";
    public static final String EXTRA_RULE_JSON = "extra_rule_json";
    public static final String EXTRA_RETURN_ONLY = "extra_return_only";
    public static final String RESULT_RULE_JSON = "result_rule_json";

    private static final int REQ_NOTIFICATION_PERMISSION = 401;

    private String eventId = "";
    private String eventTitle = "Event";
    private String eventDate = "";
    private String eventTime = "";
    private boolean returnOnly = false;
    private Event original;
    private NotificationRule rule = new NotificationRule();

    private int rateChoice = 0;
    private boolean pendingSave = false;
    private boolean pendingTest = false;

    private CheckBox ruleEnabled;
    private CheckBox alertPopup;
    private CheckBox alertSound;
    private CheckBox alertSticky;
    private CheckBox quietEnabled;
    private TextView modeDate;
    private TextView modeRepeat;
    private TextView rate20;
    private TextView rate50;
    private TextView rateCustomCount;
    private TextView rate15;
    private TextView rateCustomInterval;
    private LinearLayout customCountWrap;
    private LinearLayout customIntervalWrap;
    private EditText customCountInput;
    private EditText customIntervalInput;
    private TextView windowStartValue;
    private TextView windowEndValue;
    private TextView daysLabel;
    private View daysScroll;
    private final TextView[] dayChips = new TextView[7];
    private TextView snoozeOff;
    private TextView snooze5;
    private TextView snooze10;
    private TextView snooze30;
    private LinearLayout quietWrap;
    private TextView quietStartValue;
    private TextView quietEndValue;
    private EditText customTitleInput;
    private EditText customMessageInput;
    private TextView ruleNextLabel;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_event_rule);

        eventId = getIntent().getStringExtra(EXTRA_EVENT_ID);
        if (eventId == null) {
            eventId = "";
        }
        returnOnly = getIntent().getBooleanExtra(EXTRA_RETURN_ONLY, false);
        eventTitle = getIntent().getStringExtra(EXTRA_EVENT_TITLE);
        eventDate = getIntent().getStringExtra(EXTRA_EVENT_DATE);
        eventTime = getIntent().getStringExtra(EXTRA_EVENT_TIME);
        if (eventTitle == null || eventTitle.isEmpty()) {
            eventTitle = "Event";
        }
        if (eventDate == null) {
            eventDate = "";
        }
        if (eventTime == null) {
            eventTime = "";
        }

        if (!eventId.isEmpty()) {
            for (Event event : Store.loadEvents(this)) {
                if (event.id.equals(eventId)) {
                    original = event;
                    break;
                }
            }
        }
        if (original != null) {
            eventTitle = original.title;
            eventDate = original.date;
            eventTime = original.time;
            rule = original.rule == null ? new NotificationRule() : original.rule.copy();
        } else {
            String json = getIntent().getStringExtra(EXTRA_RULE_JSON);
            if (!TextUtils.isEmpty(json)) {
                try {
                    rule = NotificationRule.fromJson(new JSONObject(json));
                } catch (Exception failure) {
                    Warn.log("AlertRuleActivity.onCreate", failure);
                }
            }
        }

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.event_rule_title);
        subtitle.setText(R.string.event_rule_subtitle);
        findViewById(R.id.profileButton).setVisibility(View.GONE);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        TextView eventLabel = findViewById(R.id.ruleEventLabel);
        String label = eventTitle + (eventDate.isEmpty() ? "" : " · " + Dates.medium(eventDate));
        if (!eventTime.isEmpty()) {
            label += " · " + eventTime;
        }
        eventLabel.setText(label);

        ruleEnabled = findViewById(R.id.ruleEnabled);
        alertPopup = findViewById(R.id.alertPopup);
        alertSound = findViewById(R.id.alertSound);
        alertSticky = findViewById(R.id.alertSticky);
        quietEnabled = findViewById(R.id.quietEnabled);
        modeDate = findViewById(R.id.ruleModeDate);
        modeRepeat = findViewById(R.id.ruleModeRepeat);
        rate20 = findViewById(R.id.rate20);
        rate50 = findViewById(R.id.rate50);
        rateCustomCount = findViewById(R.id.rateCustomCount);
        rate15 = findViewById(R.id.rate15);
        rateCustomInterval = findViewById(R.id.rateCustomInterval);
        customCountWrap = findViewById(R.id.customCountWrap);
        customIntervalWrap = findViewById(R.id.customIntervalWrap);
        customCountInput = findViewById(R.id.customCountInput);
        customIntervalInput = findViewById(R.id.customIntervalInput);
        windowStartValue = findViewById(R.id.windowStartValue);
        windowEndValue = findViewById(R.id.windowEndValue);
        daysLabel = findViewById(R.id.daysLabel);
        daysScroll = findViewById(R.id.daysScroll);
        dayChips[0] = findViewById(R.id.dayMon);
        dayChips[1] = findViewById(R.id.dayTue);
        dayChips[2] = findViewById(R.id.dayWed);
        dayChips[3] = findViewById(R.id.dayThu);
        dayChips[4] = findViewById(R.id.dayFri);
        dayChips[5] = findViewById(R.id.daySat);
        dayChips[6] = findViewById(R.id.daySun);
        snoozeOff = findViewById(R.id.snoozeOff);
        snooze5 = findViewById(R.id.snooze5);
        snooze10 = findViewById(R.id.snooze10);
        snooze30 = findViewById(R.id.snooze30);
        quietWrap = findViewById(R.id.quietWrap);
        quietStartValue = findViewById(R.id.quietStartValue);
        quietEndValue = findViewById(R.id.quietEndValue);
        customTitleInput = findViewById(R.id.customTitleInput);
        customMessageInput = findViewById(R.id.customMessageInput);
        ruleNextLabel = findViewById(R.id.ruleNextLabel);

        bindListeners();
        syncUiFromRule();
    }

    private void bindListeners() {
        ruleEnabled.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                rule.enabled = isChecked;
                updateNextLabel();
            }
        });
        alertPopup.setOnCheckedChangeListener(typeListener());
        alertSound.setOnCheckedChangeListener(typeListener());
        alertSticky.setOnCheckedChangeListener(typeListener());

        modeDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                rule.repeat = false;
                updateModeUi();
                updateNextLabel();
            }
        });
        modeRepeat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                rule.repeat = true;
                updateModeUi();
                updateNextLabel();
            }
        });

        rate20.setOnClickListener(rateClick(0));
        rate50.setOnClickListener(rateClick(1));
        rateCustomCount.setOnClickListener(rateClick(2));
        rate15.setOnClickListener(rateClick(3));
        rateCustomInterval.setOnClickListener(rateClick(4));

        findViewById(R.id.windowStartRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickMinute(rule.windowStart, new MinutePicked() {
                    @Override
                    public void onMinute(int minute) {
                        rule.windowStart = minute;
                        updateWindowUi();
                        updateNextLabel();
                    }
                });
            }
        });
        findViewById(R.id.windowEndRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickMinute(rule.windowEnd, new MinutePicked() {
                    @Override
                    public void onMinute(int minute) {
                        rule.windowEnd = minute;
                        updateWindowUi();
                        updateNextLabel();
                    }
                });
            }
        });

        for (int i = 0; i < dayChips.length; i++) {
            final int bit = i;
            dayChips[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    rule.daysMask ^= (1 << bit);
                    updateDaysUi();
                    updateNextLabel();
                }
            });
        }

        snoozeOff.setOnClickListener(snoozeClick(0));
        snooze5.setOnClickListener(snoozeClick(5));
        snooze10.setOnClickListener(snoozeClick(10));
        snooze30.setOnClickListener(snoozeClick(30));

        quietEnabled.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                rule.quietEnabled = isChecked;
                updateQuietUi();
                updateNextLabel();
            }
        });
        findViewById(R.id.quietStartRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickMinute(rule.quietStart, new MinutePicked() {
                    @Override
                    public void onMinute(int minute) {
                        rule.quietStart = minute;
                        updateQuietUi();
                        updateNextLabel();
                    }
                });
            }
        });
        findViewById(R.id.quietEndRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickMinute(rule.quietEnd, new MinutePicked() {
                    @Override
                    public void onMinute(int minute) {
                        rule.quietEnd = minute;
                        updateQuietUi();
                        updateNextLabel();
                    }
                });
            }
        });

        findViewById(R.id.testNotificationButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                testNotification();
            }
        });
        findViewById(R.id.saveRuleButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        findViewById(R.id.notificationSettingsButton).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openNotificationSettings();
                    }
                });
        View exactAlarm = findViewById(R.id.exactAlarmButton);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            exactAlarm.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openExactAlarmSettings();
                }
            });
        } else {
            exactAlarm.setVisibility(View.GONE);
        }
    }

    private CompoundButton.OnCheckedChangeListener typeListener() {
        return new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                rule.popup = alertPopup.isChecked();
                rule.sound = alertSound.isChecked();
                rule.sticky = alertSticky.isChecked();
                updateNextLabel();
            }
        };
    }

    private View.OnClickListener rateClick(final int choice) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                rateChoice = choice;
                if (choice == 0) {
                    rule.frequency = NotificationRule.FREQ_COUNT;
                    rule.count = 20;
                    customCountInput.setText("20");
                } else if (choice == 1) {
                    rule.frequency = NotificationRule.FREQ_COUNT;
                    rule.count = 50;
                    customCountInput.setText("50");
                } else if (choice == 2) {
                    rule.frequency = NotificationRule.FREQ_COUNT;
                    if (rule.count == 20 || rule.count == 50) {
                        rule.count = 30;
                    }
                    customCountInput.setText(String.valueOf(rule.count));
                } else if (choice == 3) {
                    rule.frequency = NotificationRule.FREQ_INTERVAL;
                    rule.intervalMinutes = 15;
                    customIntervalInput.setText("15");
                } else {
                    rule.frequency = NotificationRule.FREQ_INTERVAL;
                    if (rule.intervalMinutes == 15) {
                        rule.intervalMinutes = 30;
                    }
                    customIntervalInput.setText(String.valueOf(rule.intervalMinutes));
                }
                updateRateUi();
                updateNextLabel();
            }
        };
    }

    private View.OnClickListener snoozeClick(final int minutes) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                rule.snoozeMinutes = minutes;
                updateSnoozeUi();
            }
        };
    }

    private interface MinutePicked {
        void onMinute(int minute);
    }

    private void pickMinute(int current, final MinutePicked callback) {
        int hour = Math.min(23, Math.max(0, current / 60));
        int minute = Math.min(59, Math.max(0, current % 60));
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                callback.onMinute(hourOfDay * 60 + minute);
            }
        }, hour, minute, false).show();
    }

    private void syncUiFromRule() {
        ruleEnabled.setChecked(rule.enabled);
        alertPopup.setChecked(rule.popup);
        alertSound.setChecked(rule.sound);
        alertSticky.setChecked(rule.sticky);
        quietEnabled.setChecked(rule.quietEnabled);
        customTitleInput.setText(rule.customTitle);
        customMessageInput.setText(rule.customMessage);

        if (NotificationRule.FREQ_INTERVAL.equals(rule.frequency)) {
            rateChoice = rule.intervalMinutes == 15 ? 3 : 4;
        } else if (rule.count == 20) {
            rateChoice = 0;
        } else if (rule.count == 50) {
            rateChoice = 1;
        } else {
            rateChoice = 2;
        }
        customCountInput.setText(String.valueOf(rule.count));
        customIntervalInput.setText(String.valueOf(rule.intervalMinutes));

        updateModeUi();
        updateRateUi();
        updateWindowUi();
        updateDaysUi();
        updateSnoozeUi();
        updateQuietUi();
        updateNextLabel();
    }

    private void updateModeUi() {
        styleChip(modeDate, !rule.repeat);
        styleChip(modeRepeat, rule.repeat);
        int visibility = rule.repeat ? View.VISIBLE : View.GONE;
        daysLabel.setVisibility(visibility);
        daysScroll.setVisibility(visibility);
    }

    private void updateRateUi() {
        styleChip(rate20, rateChoice == 0);
        styleChip(rate50, rateChoice == 1);
        styleChip(rateCustomCount, rateChoice == 2);
        styleChip(rate15, rateChoice == 3);
        styleChip(rateCustomInterval, rateChoice == 4);
        customCountWrap.setVisibility(rateChoice == 2 ? View.VISIBLE : View.GONE);
        customIntervalWrap.setVisibility(rateChoice == 4 ? View.VISIBLE : View.GONE);
    }

    private void updateWindowUi() {
        windowStartValue.setText(NotificationRule.clockLabel(rule.windowStart));
        windowEndValue.setText(NotificationRule.clockLabel(rule.windowEnd));
    }

    private void updateDaysUi() {
        for (int i = 0; i < dayChips.length; i++) {
            styleChip(dayChips[i], (rule.daysMask & (1 << i)) != 0);
        }
    }

    private void updateSnoozeUi() {
        styleChip(snoozeOff, rule.snoozeMinutes == 0);
        styleChip(snooze5, rule.snoozeMinutes == 5);
        styleChip(snooze10, rule.snoozeMinutes == 10);
        styleChip(snooze30, rule.snoozeMinutes == 30);
    }

    private void updateQuietUi() {
        quietEnabled.setChecked(rule.quietEnabled);
        quietWrap.setVisibility(rule.quietEnabled ? View.VISIBLE : View.GONE);
        quietStartValue.setText(NotificationRule.clockLabel(rule.quietStart));
        quietEndValue.setText(NotificationRule.clockLabel(rule.quietEnd));
    }

    private void updateNextLabel() {
        if (!rule.enabled || !rule.hasType()) {
            ruleNextLabel.setText(R.string.event_alert_off);
            return;
        }
        long next = rule.nextTrigger(eventDate, System.currentTimeMillis());
        if (next > 0) {
            ruleNextLabel.setText(getString(R.string.event_rule_next, Dates.dateTime(next)));
        } else {
            ruleNextLabel.setText(R.string.event_rule_next_none);
        }
    }

    private void styleChip(TextView chip, boolean selected) {
        chip.setBackgroundResource(selected
                ? R.drawable.chip_selected
                : R.drawable.chip_unselected);
        chip.setTextColor(getColor(selected ? R.color.on_primary : R.color.primary));
        chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private boolean readRuleFromUi() {
        rule.enabled = ruleEnabled.isChecked();
        rule.popup = alertPopup.isChecked();
        rule.sound = alertSound.isChecked();
        rule.sticky = alertSticky.isChecked();
        rule.quietEnabled = quietEnabled.isChecked();
        rule.customTitle = customTitleInput.getText().toString().trim();
        rule.customMessage = customMessageInput.getText().toString().trim();

        if (rateChoice == 0) {
            rule.frequency = NotificationRule.FREQ_COUNT;
            rule.count = 20;
        } else if (rateChoice == 1) {
            rule.frequency = NotificationRule.FREQ_COUNT;
            rule.count = 50;
        } else if (rateChoice == 2) {
            rule.frequency = NotificationRule.FREQ_COUNT;
            try {
                rule.count = Integer.parseInt(customCountInput.getText().toString().trim());
            } catch (NumberFormatException e) {
                rule.count = 0;
            }
            if (rule.count < 1 || rule.count > 200) {
                customCountInput.setError(getString(R.string.event_rule_count_error));
                return false;
            }
        } else if (rateChoice == 3) {
            rule.frequency = NotificationRule.FREQ_INTERVAL;
            rule.intervalMinutes = 15;
        } else {
            rule.frequency = NotificationRule.FREQ_INTERVAL;
            try {
                rule.intervalMinutes = Integer.parseInt(
                        customIntervalInput.getText().toString().trim());
            } catch (NumberFormatException e) {
                rule.intervalMinutes = 0;
            }
            if (rule.intervalMinutes < 5 || rule.intervalMinutes > 1440) {
                customIntervalInput.setError(getString(R.string.event_rule_interval_error));
                return false;
            }
        }

        if (rule.enabled) {
            if (!rule.hasType()) {
                Toast.makeText(this, R.string.event_rule_no_type, Toast.LENGTH_SHORT).show();
                return false;
            }
            if (rule.windowEnd <= rule.windowStart) {
                Toast.makeText(this, R.string.event_rule_window_error, Toast.LENGTH_SHORT).show();
                return false;
            }
            if (rule.repeat && rule.daysMask == 0) {
                Toast.makeText(this, R.string.event_rule_no_days, Toast.LENGTH_SHORT).show();
                return false;
            }
        }
        return true;
    }

    private void save() {
        if (!readRuleFromUi()) {
            return;
        }
        if (rule.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingSave = true;
            pendingTest = false;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATION_PERMISSION);
            return;
        }
        commitSave();
    }

    private void commitSave() {
        if (returnOnly) {
            Intent result = new Intent();
            result.putExtra(RESULT_RULE_JSON, rule.toJson().toString());
            setResult(RESULT_OK, result);
            finish();
            return;
        }
        ArrayList<Event> events = Store.loadEvents(this);
        Event target = null;
        for (Event event : events) {
            if (event.id.equals(eventId)) {
                target = event;
                break;
            }
        }
        if (target == null) {
            finish();
            return;
        }
        Reminders.cancelRule(this, target);
        Reminders.clearEventNotifications(this, target.id);
        target.rule = rule;
        Store.saveEvents(this, events);
        Reminders.scheduleRule(this, target);
        Toast.makeText(this, R.string.event_rule_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void testNotification() {
        if (!readRuleFromUi()) {
            return;
        }
        if (!rule.hasType()) {
            Toast.makeText(this, R.string.event_rule_no_type, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingTest = true;
            pendingSave = false;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATION_PERMISSION);
            return;
        }
        postTest();
    }

    private void postTest() {
        String title = rule.customTitle.isEmpty() ? eventTitle : rule.customTitle;
        String message = rule.customMessage.isEmpty()
                ? "This is how your event alert will look."
                : rule.customMessage;
        boolean posted = Reminders.postTest(this, rule, title, message);
        Toast.makeText(this, posted ? R.string.event_rule_test_done
                : R.string.event_rule_test_fail, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_NOTIFICATION_PERMISSION) {
            return;
        }
        boolean granted = grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            Toast.makeText(this, R.string.event_rule_permission, Toast.LENGTH_SHORT).show();
        }
        if (pendingSave) {
            pendingSave = false;
            commitSave();
        } else if (pendingTest) {
            pendingTest = false;
            if (granted) {
                postTest();
            }
        }
    }

    private void openNotificationSettings() {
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
            Warn.log("AlertRuleActivity.openNotificationSettings", failure);
            Toast.makeText(this, R.string.event_alert_no_screen, Toast.LENGTH_SHORT).show();
        }
    }

    private void openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception failure) {
            Warn.log("AlertRuleActivity.openExactAlarmSettings", failure);
            Toast.makeText(this, R.string.event_alert_no_screen, Toast.LENGTH_SHORT).show();
        }
    }

}
