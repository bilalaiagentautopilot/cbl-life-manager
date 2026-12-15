package com.cbl.lifemanager;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Builds the home category panel and the schedule-reminder dialog.
 * Split out of MainActivity so that file stays about the home screen itself.
 */
final class CategoryPanel {
    private final MainActivity host;

    CategoryPanel(MainActivity host) {
        this.host = host;
    }

    void buildInTabCategory() {
        if (host.categoryItemsList == null) return;
        host.categoryItemsList.removeAllViews();
        String periodLabel = (host.homePeriodFilter == 0 ? "Daily" : (host.homePeriodFilter == 1 ? "Weekly" : "Monthly"));

        Calendar selCal = Dates.calendar(host.selectedDate);
        int selMonth = selCal.get(Calendar.MONTH);
        int selYear = selCal.get(Calendar.YEAR);
        final String selMonthKey = Dates.monthKey(selYear, selMonth);
        final int selDayNum = selCal.get(Calendar.DAY_OF_MONTH);

        switch (host.selectedCategoryIndex) {
            case 0: // Tasks
                host.categoryPanelTitle.setText(periodLabel + " Tasks");
                host.categoryPanelAction.setText("+ Add Task");
                host.categoryPanelAction.setVisibility(View.VISIBLE);
                ArrayList<Task> filteredTasks = new ArrayList<>();
                for (Task t : host.tasks) {
                    if (host.homePeriodFilter == 0 && host.selectedDate.equals(t.date)) filteredTasks.add(t);
                    else if (host.homePeriodFilter == 1 && !t.date.isEmpty() && Dates.weekSlotKey(t.date).equals(Dates.weekSlotKey(host.selectedDate))) filteredTasks.add(t);
                    else if (host.homePeriodFilter == 2) {
                        Calendar c = Dates.calendar(t.date);
                        if (c != null && c.get(Calendar.MONTH) == selMonth && c.get(Calendar.YEAR) == selYear) filteredTasks.add(t);
                    }
                }
                if (filteredTasks.isEmpty()) {
                    host.categoryEmptyView.setText("No tasks for " + periodLabel.toLowerCase() + " view. Tap + Add Task to create one.");
                    host.categoryEmptyView.setVisibility(View.VISIBLE);
                } else {
                    host.categoryEmptyView.setVisibility(View.GONE);
                    for (final Task task : filteredTasks) {
                        LinearLayout row = new LinearLayout(host);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, 10, 0, 10);

                        final TextView check = new TextView(host);
                        check.setLayoutParams(new LinearLayout.LayoutParams(host.dp(26), host.dp(26)));
                        check.setBackgroundResource(task.done ? R.drawable.btn_primary : R.drawable.pill_outline);
                        check.setGravity(Gravity.CENTER);
                        check.setText(task.done ? "✓" : "");
                        check.setTextColor(host.getColor(R.color.on_primary));
                        check.setTextSize(12);
                        check.setClickable(true);
                        check.setFocusable(true);
                        check.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                task.done = !task.done;
                                Store.saveTasks(host, host.tasks);
                                DriveSync.scheduleAutoSync(host);
                                host.refreshLight();
                            }
                        });
                        row.addView(check);

                        TextView label = new TextView(host);
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                        lp.leftMargin = host.dp(10);
                        label.setLayoutParams(lp);
                        label.setText(task.text);
                        label.setTextColor(host.getColor(task.done ? R.color.text_tertiary : R.color.text));
                        label.setTextSize(13);
                        if (task.done) label.setPaintFlags(label.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                        row.addView(label);

                        host.categoryItemsList.addView(row);
                    }
                }
                break;

            case 1: // Habits
                host.categoryPanelTitle.setText("Daily Habits & Streaks");
                host.categoryPanelAction.setText("Insights ›");
                host.categoryPanelAction.setVisibility(View.VISIBLE);
                final ArrayList<Habit> habitList = Store.loadHabits(host);
                if (habitList.isEmpty()) {
                    host.categoryEmptyView.setText("No habits tracked yet. Tap Insights to add habits.");
                    host.categoryEmptyView.setVisibility(View.VISIBLE);
                } else {
                    host.categoryEmptyView.setVisibility(View.GONE);
                    for (final Habit habit : habitList) {
                        final boolean completed = Store.isHabitChecked(host, selMonthKey, habit.id, selDayNum);
                        LinearLayout row = new LinearLayout(host);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, 10, 0, 10);

                        TextView check = new TextView(host);
                        check.setLayoutParams(new LinearLayout.LayoutParams(host.dp(26), host.dp(26)));
                        check.setBackgroundResource(completed ? R.drawable.btn_primary : R.drawable.pill_outline);
                        check.setGravity(Gravity.CENTER);
                        check.setText(completed ? "✓" : "");
                        check.setTextColor(host.getColor(R.color.on_primary));
                        check.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                Store.setHabitChecked(host, selMonthKey, habit.id, selDayNum, !completed);
                                DriveSync.scheduleAutoSync(host);
                                host.refreshLight();
                            }
                        });
                        row.addView(check);

                        TextView label = new TextView(host);
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                        lp.leftMargin = host.dp(10);
                        label.setLayoutParams(lp);
                        label.setText(habit.name);
                        label.setTextColor(host.getColor(R.color.text));
                        label.setTextSize(13);
                        row.addView(label);

                        host.categoryItemsList.addView(row);
                    }
                }
                break;

            case 2: // Routines
                host.categoryPanelTitle.setText("Daily Routines");
                host.categoryPanelAction.setText("Settings ›");
                host.categoryPanelAction.setVisibility(View.VISIBLE);
                final String periodKey = WorkViews.currentPeriodKey(WorkItem.DAILY, host.selectedDate);
                ArrayList<WorkItem> dailyWork = new ArrayList<>();
                for (WorkItem item : host.workItems) {
                    if (WorkItem.DAILY.equals(item.type) && item.occursOn(host.selectedDate)) dailyWork.add(item);
                }
                if (dailyWork.isEmpty()) {
                    host.categoryEmptyView.setText("No routines for " + Dates.weekdayName(host.selectedDate) + ".");
                    host.categoryEmptyView.setVisibility(View.VISIBLE);
                } else {
                    host.categoryEmptyView.setVisibility(View.GONE);
                    for (final WorkItem item : dailyWork) {
                        final boolean done = item.isChecked(periodKey);
                        LinearLayout row = new LinearLayout(host);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, 10, 0, 10);

                        TextView check = new TextView(host);
                        check.setLayoutParams(new LinearLayout.LayoutParams(host.dp(26), host.dp(26)));
                        check.setBackgroundResource(done ? R.drawable.btn_primary : R.drawable.pill_outline);
                        check.setGravity(Gravity.CENTER);
                        check.setText(done ? "✓" : "");
                        check.setTextColor(host.getColor(R.color.on_primary));
                        check.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                item.setChecked(periodKey, !done);
                                Store.saveWorkItems(host, host.workItems);
                                DriveSync.scheduleAutoSync(host);
                                host.refreshLight();
                            }
                        });
                        row.addView(check);

                        TextView label = new TextView(host);
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                        lp.leftMargin = host.dp(10);
                        label.setLayoutParams(lp);
                        label.setText(item.text);
                        label.setTextColor(host.getColor(done ? R.color.text_tertiary : R.color.text));
                        label.setTextSize(13);
                        row.addView(label);

                        host.categoryItemsList.addView(row);
                    }
                }
                break;

            case 3: // Events
                host.categoryPanelTitle.setText(periodLabel + " Events");
                host.categoryPanelAction.setText("+ Add Event");
                host.categoryPanelAction.setVisibility(View.VISIBLE);
                ArrayList<Event> filteredEvents = new ArrayList<>();
                for (Event e : host.events) {
                    if (host.homePeriodFilter == 0 && e.occursOn(host.selectedDate)) filteredEvents.add(e);
                    else if (host.homePeriodFilter == 1 && !e.date.isEmpty() && Dates.weekSlotKey(e.date).equals(Dates.weekSlotKey(host.selectedDate))) filteredEvents.add(e);
                    else if (host.homePeriodFilter == 2) {
                        Calendar c = Dates.calendar(e.date);
                        if (c != null && c.get(Calendar.MONTH) == selMonth && c.get(Calendar.YEAR) == selYear) filteredEvents.add(e);
                    }
                }
                if (filteredEvents.isEmpty()) {
                    host.categoryEmptyView.setText("No events scheduled for " + periodLabel.toLowerCase() + " view.");
                    host.categoryEmptyView.setVisibility(View.VISIBLE);
                } else {
                    host.categoryEmptyView.setVisibility(View.GONE);
                    for (Event event : filteredEvents) {
                        LinearLayout row = new LinearLayout(host);
                        row.setOrientation(LinearLayout.VERTICAL);
                        row.setPadding(0, 8, 0, 8);

                        TextView title = new TextView(host);
                        title.setText("📅 " + event.title);
                        title.setTextColor(host.getColor(R.color.text));
                        title.setTextSize(13.5f);
                        title.setTypeface(null, android.graphics.Typeface.BOLD);
                        row.addView(title);

                        TextView details = new TextView(host);
                        details.setText((event.time.isEmpty() ? "All Day" : event.time) + " • " + Dates.display(event.date));
                        details.setTextColor(host.getColor(R.color.text_secondary));
                        details.setTextSize(11.5f);
                        row.addView(details);

                        host.categoryItemsList.addView(row);
                    }
                }
                break;

            case 4: // Expiry
                host.categoryPanelTitle.setText("Upcoming Expiries & Deadlines");
                host.categoryPanelAction.setText("Manage ›");
                host.categoryPanelAction.setVisibility(View.VISIBLE);
                ArrayList<Expiry> expiries = Store.loadExpiries(host);
                if (expiries.isEmpty()) {
                    host.categoryEmptyView.setText("No active expiry items recorded.");
                    host.categoryEmptyView.setVisibility(View.VISIBLE);
                } else {
                    host.categoryEmptyView.setVisibility(View.GONE);
                    for (Expiry ex : expiries) {
                        LinearLayout row = new LinearLayout(host);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, 8, 0, 8);

                        TextView badge = new TextView(host);
                        badge.setLayoutParams(new LinearLayout.LayoutParams(host.dp(28), host.dp(28)));
                        badge.setBackgroundResource(R.drawable.quick_tool_badge);
                        badge.setGravity(Gravity.CENTER);
                        badge.setText("⏱");
                        row.addView(badge);

                        LinearLayout textCol = new LinearLayout(host);
                        textCol.setOrientation(LinearLayout.VERTICAL);
                        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                        tlp.leftMargin = host.dp(10);
                        textCol.setLayoutParams(tlp);

                        TextView title = new TextView(host);
                        title.setText(ex.name);
                        title.setTextColor(host.getColor(R.color.text));
                        title.setTextSize(13);
                        title.setTypeface(null, android.graphics.Typeface.BOLD);
                        textCol.addView(title);

                        TextView sub = new TextView(host);
                        sub.setText(ex.daysAway() + " days remaining (" + ex.dateKey + ")");
                        sub.setTextColor(host.getColor(R.color.danger));
                        sub.setTextSize(11.5f);
                        textCol.addView(sub);

                        row.addView(textCol);
                        host.categoryItemsList.addView(row);
                    }
                }
                break;

            case 5: // Khata
                host.categoryPanelTitle.setText(host.getString(R.string.khata_home_subtitle));
                host.categoryPanelAction.setText("Open Khata ›");
                host.categoryPanelAction.setVisibility(View.VISIBLE);
                ArrayList<KhataEntry> khataList = Store.loadKhata(host);
                if (khataList.isEmpty()) {
                    host.categoryEmptyView.setText("No khata entries recorded yet.");
                    host.categoryEmptyView.setVisibility(View.VISIBLE);
                } else {
                    host.categoryEmptyView.setVisibility(View.GONE);
                    int count = 0;
                    for (KhataEntry k : khataList) {
                        if (count++ >= 5) break; // show top 5
                        boolean isGive = KhataEntry.GAVE.equals(k.kind) || KhataEntry.PAID.equals(k.kind);
                        LinearLayout row = new LinearLayout(host);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, 8, 0, 8);

                        TextView icon = new TextView(host);
                        icon.setLayoutParams(new LinearLayout.LayoutParams(host.dp(28), host.dp(28)));
                        icon.setBackgroundResource(isGive ? R.drawable.card_warning_soft : R.drawable.quick_tool_badge);
                        icon.setGravity(Gravity.CENTER);
                        icon.setText(isGive ? "↗" : "↙");
                        icon.setTextColor(host.getColor(isGive ? R.color.danger : R.color.primary));
                        row.addView(icon);

                        LinearLayout textCol = new LinearLayout(host);
                        textCol.setOrientation(LinearLayout.VERTICAL);
                        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                        tlp.leftMargin = host.dp(10);
                        textCol.setLayoutParams(tlp);

                        TextView name = new TextView(host);
                        name.setText(k.person);
                        name.setTextColor(host.getColor(R.color.text));
                        name.setTextSize(13);
                        name.setTypeface(null, android.graphics.Typeface.BOLD);
                        textCol.addView(name);

                        TextView note = new TextView(host);
                        note.setText(k.note.isEmpty() ? (isGive ? "You gave" : "You got") : k.note);
                        note.setTextColor(host.getColor(R.color.text_secondary));
                        note.setTextSize(11.5f);
                        textCol.addView(note);

                        row.addView(textCol);

                        TextView amt = new TextView(host);
                        amt.setText(Money.format(host, k.amount));
                        amt.setTextColor(host.getColor(isGive ? R.color.danger : R.color.primary));
                        amt.setTextSize(13);
                        amt.setTypeface(null, android.graphics.Typeface.BOLD);
                        row.addView(amt);

                        host.categoryItemsList.addView(row);
                    }
                }
                break;

            case 6: // Notes
                host.categoryPanelTitle.setText("Notes & Scratchpad");
                host.categoryPanelAction.setText("+ Add Note");
                host.categoryPanelAction.setVisibility(View.VISIBLE);
                ArrayList<Note> noteList = Store.loadNotes(host);
                if (noteList.isEmpty()) {
                    host.categoryEmptyView.setText("No notes recorded yet. Tap + Add Note.");
                    host.categoryEmptyView.setVisibility(View.VISIBLE);
                } else {
                    host.categoryEmptyView.setVisibility(View.GONE);
                    int count = 0;
                    for (final Note note : noteList) {
                        if (count++ >= 5) break;
                        LinearLayout row = new LinearLayout(host);
                        row.setOrientation(LinearLayout.VERTICAL);
                        row.setPadding(0, 8, 0, 8);
                        row.setClickable(true);
                        row.setFocusable(true);
                        row.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                Dialogs.note(host, note, host.refreshAfter());
                            }
                        });

                        TextView body = new TextView(host);
                        body.setText(note.text);
                        body.setTextColor(host.getColor(R.color.text));
                        body.setTextSize(13);
                        body.setMaxLines(2);
                        body.setEllipsize(TextUtils.TruncateAt.END);
                        row.addView(body);

                        TextView time = new TextView(host);
                        time.setText(Dates.display(Dates.key(new Date(note.updatedAt))));
                        time.setTextColor(host.getColor(R.color.text_secondary));
                        time.setTextSize(11);
                        row.addView(time);

                        host.categoryItemsList.addView(row);
                    }
                }
                break;

            case 7: // Scheduled reminders
                host.categoryPanelTitle.setText("Scheduled Reminders");
                host.categoryPanelAction.setText("+ Schedule");
                host.categoryPanelAction.setVisibility(View.VISIBLE);
                final ArrayList<ScheduledCalls.Item> callList = ScheduledCalls.load(host);

                // Add Quick "Test Call in 8s" action button
                LinearLayout quickTestRow = new LinearLayout(host);
                quickTestRow.setOrientation(LinearLayout.HORIZONTAL);
                quickTestRow.setGravity(Gravity.CENTER_VERTICAL);
                quickTestRow.setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8));
                quickTestRow.setBackgroundResource(R.drawable.pill_outline);
                quickTestRow.setClickable(true);
                quickTestRow.setFocusable(true);
                quickTestRow.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        ScheduledCalls.Item quick = new ScheduledCalls.Item(
                                Store.newId(), "Test reminder", "This is a scheduled reminder", System.currentTimeMillis() + 8000, false
                        );
                        callList.add(0, quick);
                        ScheduledCalls.save(host, callList);
                        Reminders.scheduleCall(host, quick);
                        Toast.makeText(host, "The test reminder arrives in 8 seconds.", Toast.LENGTH_LONG).show();
                        host.refresh();
                    }
                });

                TextView testIcon = new TextView(host);
                testIcon.setText("⚡");
                testIcon.setTextSize(16);
                quickTestRow.addView(testIcon);

                TextView testLbl = new TextView(host);
                testLbl.setText("  Send a test reminder (in 8 seconds)");
                testLbl.setTextColor(host.getColor(R.color.primary));
                testLbl.setTextSize(12.5f);
                testLbl.setTypeface(null, Typeface.BOLD);
                quickTestRow.addView(testLbl);

                host.categoryItemsList.addView(quickTestRow);

                if (callList.isEmpty()) {
                    host.categoryEmptyView.setText("No reminders yet. Tap + Schedule to set one for a date and time.");
                    host.categoryEmptyView.setVisibility(View.VISIBLE);
                } else {
                    host.categoryEmptyView.setVisibility(View.GONE);
                    for (int i = 0; i < callList.size(); i++) {
                        final ScheduledCalls.Item sc = callList.get(i);
                        final int pos = i;
                        LinearLayout row = new LinearLayout(host);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, 10, 0, 10);

                        TextView icon = new TextView(host);
                        icon.setLayoutParams(new LinearLayout.LayoutParams(host.dp(30), host.dp(30)));
                        icon.setBackgroundResource(R.drawable.quick_tool_badge);
                        icon.setGravity(Gravity.CENTER);
                        icon.setText("📞");
                        icon.setTextSize(14);
                        row.addView(icon);

                        LinearLayout textCol = new LinearLayout(host);
                        textCol.setOrientation(LinearLayout.VERTICAL);
                        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                        tlp.leftMargin = host.dp(10);
                        textCol.setLayoutParams(tlp);

                        TextView title = new TextView(host);
                        title.setText(sc.callerName);
                        title.setTextColor(host.getColor(R.color.text));
                        title.setTextSize(13);
                        title.setTypeface(null, Typeface.BOLD);
                        textCol.addView(title);

                        TextView sub = new TextView(host);
                        String timeStr = new java.text.SimpleDateFormat("MMM dd, hh:mm a", java.util.Locale.getDefault()).format(new Date(sc.triggerAt));
                        sub.setText(timeStr + " • " + (sc.triggerAt > System.currentTimeMillis() ? "Pending" : "Completed"));
                        sub.setTextColor(host.getColor(sc.triggerAt > System.currentTimeMillis() ? R.color.primary : R.color.text_secondary));
                        sub.setTextSize(11.5f);
                        textCol.addView(sub);

                        row.addView(textCol);

                        TextView del = new TextView(host);
                        del.setText("✕");
                        del.setTextColor(host.getColor(R.color.danger));
                        del.setTextSize(15);
                        del.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(4));
                        del.setClickable(true);
                        del.setFocusable(true);
                        del.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                callList.remove(pos);
                                ScheduledCalls.save(host, callList);
                                Reminders.cancelCall(host, sc.id);
                                host.refreshLight();
                            }
                        });
                        row.addView(del);

                        host.categoryItemsList.addView(row);
                    }
                }
                break;
        }
    }

    void showScheduleCallDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(host);
        b.setTitle("Schedule a reminder");

        LinearLayout layout = new LinearLayout(host);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(host.dp(20), host.dp(10), host.dp(20), host.dp(10));

        final android.widget.EditText inputName = new android.widget.EditText(host);
        inputName.setHint("Reminder title");
        inputName.setText("Reminder");
        layout.addView(inputName);

        final android.widget.EditText inputSubtitle = new android.widget.EditText(host);
        inputSubtitle.setHint("Details (optional)");
        inputSubtitle.setText("");
        layout.addView(inputSubtitle);

        final Calendar targetCal = Calendar.getInstance();
        targetCal.add(Calendar.MINUTE, 5); // default 5 mins ahead

        final TextView timeBtn = new TextView(host);
        timeBtn.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
        timeBtn.setBackgroundResource(R.drawable.pill_outline);
        timeBtn.setTextColor(host.getColor(R.color.primary));
        timeBtn.setText("Time: " + new java.text.SimpleDateFormat("hh:mm a (in 5 mins)", java.util.Locale.getDefault()).format(targetCal.getTime()));
        timeBtn.setClickable(true);
        timeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new android.app.TimePickerDialog(host, new android.app.TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(android.widget.TimePicker view, int hourOfDay, int minute) {
                        targetCal.set(Calendar.HOUR_OF_DAY, hourOfDay);
                        targetCal.set(Calendar.MINUTE, minute);
                        targetCal.set(Calendar.SECOND, 0);
                        timeBtn.setText("Time: " + new java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(targetCal.getTime()));
                    }
                }, targetCal.get(Calendar.HOUR_OF_DAY), targetCal.get(Calendar.MINUTE), false).show();
            }
        });
        layout.addView(timeBtn);

        b.setView(layout);
        b.setPositiveButton("Set reminder", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String cName = inputName.getText().toString().trim();
                String cSub = inputSubtitle.getText().toString().trim();
                if (cName.isEmpty()) cName = "Reminder";
                if (cSub.isEmpty()) cSub = "Scheduled reminder";

                if (targetCal.getTimeInMillis() <= System.currentTimeMillis()) {
                    targetCal.add(Calendar.DAY_OF_YEAR, 1);
                }

                ScheduledCalls.Item sc = new ScheduledCalls.Item(
                        Store.newId(), cName, cSub, targetCal.getTimeInMillis(), false
                );
                ArrayList<ScheduledCalls.Item> list = ScheduledCalls.load(host);
                list.add(0, sc);
                ScheduledCalls.save(host, list);
                Reminders.scheduleCall(host, sc);

                Toast.makeText(host, "Reminder set for " + new java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(targetCal.getTime()), Toast.LENGTH_LONG).show();
                host.refresh();
            }
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }
}
