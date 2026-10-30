package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;

public class MainActivity extends Activity {
    public static final String EXTRA_QUICK_ADD = "com.cbl.lifemanager.QUICK_ADD";

    private TextView homeDate;
    private TextView homeGreeting;
    private TextView homeMonthLabel;
    private LinearLayout weekDaysRow;
    private LinearLayout selectedDetails;
    private LinearLayout workList;
    private TextView workProgress;
    private TextView workEmpty;
    private TextView workModeDaily;
    private TextView workModeWeekly;
    private TextView workModeMonthly;
    private LinearLayout habitMiniRow;
    private TextView habitMiniSummary;
    private TextView habitMiniEmpty;

    private String selectedDate;
    private String workMode = WorkItem.DAILY;
    private ArrayList<Task> tasks = new ArrayList<>();
    private ArrayList<Event> events = new ArrayList<>();
    private ArrayList<WorkItem> workItems = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        selectedDate = Dates.today();
        homeDate = findViewById(R.id.homeDate);
        homeGreeting = findViewById(R.id.homeGreeting);
        homeMonthLabel = findViewById(R.id.homeMonthLabel);
        weekDaysRow = findViewById(R.id.weekDaysRow);
        selectedDetails = findViewById(R.id.selectedDetails);
        workList = findViewById(R.id.workList);
        workProgress = findViewById(R.id.workProgress);
        workEmpty = findViewById(R.id.workEmpty);
        workModeDaily = findViewById(R.id.workModeDaily);
        workModeWeekly = findViewById(R.id.workModeWeekly);
        workModeMonthly = findViewById(R.id.workModeMonthly);
        habitMiniRow = findViewById(R.id.habitMiniRow);
        habitMiniSummary = findViewById(R.id.habitMiniSummary);
        habitMiniEmpty = findViewById(R.id.habitMiniEmpty);

        Nav.setup(this, Nav.TAB_HOME);
        Nav.setupProfile(this);

        findViewById(R.id.viewCalendar).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CalendarActivity.class));
            }
        });
        findViewById(R.id.openMonth).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMonthPopup();
            }
        });
        findViewById(R.id.lifetimeBanner).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, LifetimeGoalsActivity.class));
            }
        });
        findViewById(R.id.quickAddButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQuickAdd();
            }
        });
        findViewById(R.id.addWorkButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.work(MainActivity.this, workMode, null, selectedDate, refreshAfter());
            }
        });
        findViewById(R.id.routineSettingsButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, RoutineSettingsActivity.class);
                intent.putExtra(RoutineSettingsActivity.EXTRA_DAY,
                        WorkItem.dayIndex(selectedDate));
                startActivity(intent);
            }
        });
        findViewById(R.id.seeAllWork).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWorkMode(workMode);
            }
        });
        findViewById(R.id.habitMiniCard).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, DailyTrackerActivity.class);
                intent.putExtra(DailyTrackerActivity.EXTRA_DATE, selectedDate);
                startActivity(intent);
            }
        });
        workModeDaily.setOnClickListener(modeClick(WorkItem.DAILY));
        workModeWeekly.setOnClickListener(modeClick(WorkItem.WEEKLY));
        workModeMonthly.setOnClickListener(modeClick(WorkItem.MONTHLY));

        handleQuickAdd(getIntent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (selectedDate == null || selectedDate.isEmpty()) {
            selectedDate = Dates.today();
        }
        refresh();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String date = intent.getStringExtra(CalendarActivity.EXTRA_DATE);
        if (date != null && !date.isEmpty()) {
            selectedDate = date;
        }
        handleQuickAdd(intent);
        refresh();
    }

    private void handleQuickAdd(Intent intent) {
        if (intent == null) {
            return;
        }
        String action = intent.getStringExtra(EXTRA_QUICK_ADD);
        if (TextUtils.isEmpty(action)) {
            return;
        }
        intent.removeExtra(EXTRA_QUICK_ADD);
        if ("task".equals(action)) {
            ArrayList<Category> categories = Store.loadCategories(this);
            String category = categories.isEmpty() ? Categories.HOME : categories.get(0).name;
            Dialogs.task(this, category, refreshAfter());
        } else if ("event".equals(action)) {
            Intent editor = new Intent(this, EventEditorActivity.class);
            editor.putExtra(EventEditorActivity.EXTRA_DATE, selectedDate);
            startActivity(editor);
        } else if ("note".equals(action)) {
            Dialogs.note(this, null, refreshAfter());
        } else if ("work".equals(action)) {
            Dialogs.work(this, workMode, null, selectedDate, refreshAfter());
        }
    }

    @Override
    public void onBackPressed() {
        if (!Dates.today().equals(selectedDate)) {
            selectedDate = Dates.today();
            refresh();
            return;
        }
        super.onBackPressed();
    }

    private Runnable refreshAfter() {
        return new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        };
    }

    private View.OnClickListener modeClick(final String type) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                workMode = type;
                buildWork();
            }
        };
    }

    private void refresh() {
        tasks = Store.loadTasks(this);
        events = Store.loadEvents(this);
        workItems = Store.loadWorkItems(this);

        String name = Store.getProfileName(this);
        homeGreeting.setText(TextUtils.isEmpty(name)
                ? "Assalam-o-Alaikum"
                : "Assalam-o-Alaikum, " + name);
        homeDate.setText(Dates.display(selectedDate));

        Calendar chosen = Dates.calendar(selectedDate);
        homeMonthLabel.setText(Dates.monthYear(chosen.get(Calendar.YEAR),
                chosen.get(Calendar.MONTH)));

        buildWeekStrip();
        buildSelectedDate();
        buildHabitMini();
        buildWork();
    }

    private void buildWeekStrip() {
        weekDaysRow.removeAllViews();
        HashSet<String> eventDates = new HashSet<>();
        for (Event event : events) {
            eventDates.add(event.date);
        }

        Calendar start = Dates.weekStart(selectedDate);
        for (int i = 0; i < 7; i++) {
            Calendar day = (Calendar) start.clone();
            day.add(Calendar.DAY_OF_MONTH, i);
            final String key = Dates.key(day.getTime());
            boolean hasEvent = eventDates.contains(key);
            boolean isToday = key.equals(Dates.today());

            final View cell = LayoutInflater.from(this).inflate(
                    R.layout.item_week_day, weekDaysRow, false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            cell.setLayoutParams(params);

            TextView letter = cell.findViewById(R.id.weekDayLetter);
            TextView number = cell.findViewById(R.id.weekDayNumber);
            View dot = cell.findViewById(R.id.weekDayDot);

            letter.setText(Dates.weekdayLetter(day.get(Calendar.DAY_OF_WEEK)));
            number.setText(String.valueOf(day.get(Calendar.DAY_OF_MONTH)));
            dot.setVisibility(DayCells.showDot(isToday, hasEvent)
                    ? View.VISIBLE : View.INVISIBLE);
            DayCells.applyNumber(this, number, key.equals(selectedDate), isToday, hasEvent);

            cell.setContentDescription(Dates.full(key)
                    + (hasEvent ? ", has events" : "")
                    + (key.equals(selectedDate) ? ", selected" : ""));
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedDate = key;
                    refresh();
                }
            });
            weekDaysRow.addView(cell);
        }
    }

    private void buildSelectedDate() {
        selectedDetails.removeAllViews();

        ArrayList<Event> dayEvents = new ArrayList<>();
        for (Event event : events) {
            if (selectedDate.equals(event.date)) {
                dayEvents.add(event);
            }
        }

        final ArrayList<Task> dueTasks = new ArrayList<>();
        for (Task task : tasks) {
            if (selectedDate.equals(task.date)) {
                dueTasks.add(task);
            }
        }
        Collections.sort(dueTasks, new Comparator<Task>() {
            @Override
            public int compare(Task a, Task b) {
                if (a.done != b.done) {
                    return a.done ? 1 : -1;
                }
                if (a.priorityRank() != b.priorityRank()) {
                    return a.priorityRank() - b.priorityRank();
                }
                return 0;
            }
        });

        if (dayEvents.isEmpty() && dueTasks.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.home_no_selected);
            empty.setTextColor(getColor(R.color.text_tertiary));
            empty.setTextSize(12f);
            empty.setPadding(0, dp(8), 0, dp(4));
            selectedDetails.addView(empty);
            return;
        }

        for (Event event : dayEvents) {
            selectedDetails.addView(Rows.event(this, event, false, true, refreshAfter()));
        }
        for (Task task : dueTasks) {
            selectedDetails.addView(Rows.task(this, task, false, refreshAfter()));
        }
    }

    private void buildHabitMini() {
        habitMiniRow.removeAllViews();
        ArrayList<Habit> habits = Store.loadHabits(this);
        boolean empty = habits.isEmpty();
        habitMiniEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        habitMiniSummary.setVisibility(empty ? View.GONE : View.VISIBLE);
        habitMiniRow.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            return;
        }

        String monthKey = selectedDate.substring(0, 7);
        int dayNumber = Dates.calendar(selectedDate).get(Calendar.DAY_OF_MONTH);
        HashMap<String, HashSet<Integer>> checks = Store.loadMonthChecks(this, monthKey);
        HashMap<String, HashSet<Integer>> missed = Store.loadMonthMissed(this, monthKey);

        int done = 0;
        int missedCount = 0;
        for (Habit habit : habits) {
            HashSet<Integer> days = checks.get(habit.id);
            boolean isDone = days != null && days.contains(dayNumber);
            HashSet<Integer> missedDays = missed.get(habit.id);
            boolean isMissed = !isDone && missedDays != null && missedDays.contains(dayNumber);
            if (isDone) {
                done++;
            } else if (isMissed) {
                missedCount++;
            }

            TextView pill = new TextView(this);
            String mark = isDone ? "✓ " : (isMissed ? "✕ " : "");
            pill.setText(mark + habit.name);
            pill.setTextSize(10.5f);
            pill.setSingleLine(true);
            pill.setEllipsize(TextUtils.TruncateAt.END);
            pill.setMaxWidth(dp(150));
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(10), dp(6), dp(10), dp(6));
            pill.setBackgroundResource(isDone ? R.drawable.habit_pill_done
                    : (isMissed ? R.drawable.habit_pill_missed
                    : R.drawable.habit_pill_neutral));
            pill.setTextColor(getColor(isDone ? R.color.success
                    : (isMissed ? R.color.danger : R.color.text_secondary)));
            pill.setTypeface(null, isDone ? Typeface.BOLD : Typeface.NORMAL);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.rightMargin = dp(6);
            pill.setLayoutParams(params);
            pill.setContentDescription(habit.name + ", "
                    + stateText(isDone, isMissed) + " on " + Dates.full(selectedDate));
            habitMiniRow.addView(pill);
        }

        String summary;
        if (Dates.today().equals(selectedDate)) {
            summary = getString(R.string.home_habits_summary_today, done, habits.size());
        } else {
            summary = getString(R.string.home_habits_summary, done, habits.size(),
                    Dates.shortDate(selectedDate));
        }
        if (missedCount > 0) {
            summary += getString(R.string.home_habits_missed, missedCount);
        }
        habitMiniSummary.setText(summary);
    }

    private String stateText(boolean done, boolean missed) {
        if (done) {
            return "done";
        }
        if (missed) {
            return "missed";
        }
        return "not marked";
    }

    private void buildWork() {
        boolean isToday = Dates.today().equals(selectedDate);
        workModeDaily.setText(getString(R.string.routine_daily_chip,
                isToday ? getString(R.string.routine_today)
                        : Dates.weekdayName(selectedDate)));
        workModeWeekly.setText(R.string.work_weekly);
        workModeMonthly.setText(R.string.work_monthly);
        StyleMode(workModeDaily, WorkItem.DAILY.equals(workMode));
        StyleMode(workModeWeekly, WorkItem.WEEKLY.equals(workMode));
        StyleMode(workModeMonthly, WorkItem.MONTHLY.equals(workMode));

        ArrayList<WorkItem> items = new ArrayList<>();
        for (WorkItem item : workItems) {
            if (!workMode.equals(item.type)) {
                continue;
            }
            if (WorkItem.DAILY.equals(workMode) && !item.occursOn(selectedDate)) {
                continue;
            }
            items.add(item);
        }

        String period = WorkViews.currentPeriodKey(workMode, selectedDate);
        int done = 0;
        for (WorkItem item : items) {
            if (item.isChecked(period)) {
                done++;
            }
        }
        if (items.isEmpty()) {
            workProgress.setText("No " + labelFor(workMode) + " yet");
        } else {
            workProgress.setText(done + " of " + items.size() + " done "
                    + WorkViews.periodText(workMode, selectedDate));
        }

        workList.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            workList.addView(WorkViews.homeRow(this, items.get(i), i, workMode,
                    selectedDate, refreshAfter()));
        }
        workEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        if (items.isEmpty()) {
            workEmpty.setText("Add your " + labelFor(workMode)
                    + " and tick it off from here.");
        }
    }

    private String labelFor(String type) {
        if (WorkItem.DAILY.equals(type)) {
            return "daily routine";
        }
        if (WorkItem.WEEKLY.equals(type)) {
            return "weekly routine";
        }
        return "monthly routine";
    }

    private void StyleMode(TextView view, boolean selected) {
        view.setBackgroundResource(selected
                ? R.drawable.chip_selected
                : R.drawable.chip_unselected);
        view.setTextColor(getColor(selected ? R.color.white : R.color.primary));
        view.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void openWorkMode(String type) {
        Intent intent = new Intent(this, TasksActivity.class);
        intent.putExtra(TasksActivity.EXTRA_MODE, type);
        intent.putExtra(TasksActivity.EXTRA_DATE, selectedDate);
        startActivity(intent);
    }

    private void showQuickAdd() {
        String[] options = {"Task", "Event", WorkItem.typeLabel(workMode), "Habit", "Note"};
        new AlertDialog.Builder(this)
                .setTitle("Quick add")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            ArrayList<Category> categories = Store.loadCategories(MainActivity.this);
                            String category = categories.isEmpty()
                                    ? Categories.HOME : categories.get(0).name;
                            Dialogs.task(MainActivity.this, category, refreshAfter());
                        } else if (which == 1) {
                            Intent intent = new Intent(MainActivity.this,
                                    EventEditorActivity.class);
                            intent.putExtra(EventEditorActivity.EXTRA_DATE, selectedDate);
                            startActivity(intent);
                        } else if (which == 2) {
                            Dialogs.work(MainActivity.this, workMode, null, selectedDate,
                                    refreshAfter());
                        } else if (which == 3) {
                            Dialogs.habit(MainActivity.this, null, refreshAfter());
                        } else {
                            Dialogs.note(MainActivity.this, null, refreshAfter());
                        }
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showMonthPopup() {
        View content = LayoutInflater.from(this).inflate(
                R.layout.dialog_month_calendar, null, false);
        final TextView title = content.findViewById(R.id.monthPopupTitle);
        final LinearLayout weekHeader = content.findViewById(R.id.monthWeekHeader);
        final LinearLayout grid = content.findViewById(R.id.monthGrid);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(content)
                .create();

        buildPopupWeekHeader(weekHeader);

        final Calendar base = Dates.calendar(selectedDate);
        final int[] year = {base.get(Calendar.YEAR)};
        final int[] month = {base.get(Calendar.MONTH)};
        final HashSet<String> eventDates = new HashSet<>();
        for (Event event : events) {
            eventDates.add(event.date);
        }

        content.findViewById(R.id.monthPrev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                month[0]--;
                if (month[0] < 0) {
                    month[0] = 11;
                    year[0]--;
                }
                fillPopupMonth(title, grid, year[0], month[0], eventDates, dialog);
            }
        });
        content.findViewById(R.id.monthNext).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                month[0]++;
                if (month[0] > 11) {
                    month[0] = 0;
                    year[0]++;
                }
                fillPopupMonth(title, grid, year[0], month[0], eventDates, dialog);
            }
        });
        content.findViewById(R.id.monthToday).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedDate = Dates.today();
                refresh();
                dialog.dismiss();
            }
        });

        fillPopupMonth(title, grid, year[0], month[0], eventDates, dialog);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
    }

    private void buildPopupWeekHeader(LinearLayout header) {
        header.removeAllViews();
        String[] letters = {"M", "T", "W", "T", "F", "S", "S"};
        for (String letter : letters) {
            TextView cell = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            params.bottomMargin = dp(4);
            cell.setLayoutParams(params);
            cell.setGravity(Gravity.CENTER);
            cell.setText(letter);
            cell.setTextColor(getColor(R.color.text_secondary));
            cell.setTextSize(10f);
            header.addView(cell);
        }
    }

    private void fillPopupMonth(TextView title, LinearLayout grid, int year, int month,
                                HashSet<String> eventDates, final AlertDialog dialog) {
        title.setText(Dates.monthYear(year, month));
        grid.removeAllViews();
        int days = Dates.daysInMonth(year, month);
        int offset = Dates.firstDayOffset(year, month);
        int slot = 0;
        LinearLayout row = newPopupWeekRow();
        for (int i = 0; i < offset; i++) {
            row.addView(blankPopupCell());
            slot++;
        }
        for (int day = 1; day <= days; day++) {
            if (slot == 7) {
                grid.addView(row);
                row = newPopupWeekRow();
                slot = 0;
            }
            Calendar date = Calendar.getInstance();
            date.set(year, month, day, 12, 0, 0);
            date.set(Calendar.MILLISECOND, 0);
            final String key = Dates.key(date.getTime());
            boolean isToday = key.equals(Dates.today());
            boolean isSelected = key.equals(selectedDate);
            boolean hasEvent = eventDates.contains(key);

            View cell = LayoutInflater.from(this).inflate(
                    R.layout.item_calendar_day, grid, false);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1f));
            TextView number = cell.findViewById(R.id.calendarDayNumber);
            View dot = cell.findViewById(R.id.calendarDayDot);
            number.setText(String.valueOf(day));
            DayCells.applyNumber(this, number, isSelected, isToday, hasEvent);
            dot.setVisibility(DayCells.showDot(isToday, hasEvent)
                    ? View.VISIBLE : View.INVISIBLE);
            cell.setContentDescription(Dates.full(key)
                    + (hasEvent ? ", has events" : ""));
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedDate = key;
                    refresh();
                    dialog.dismiss();
                }
            });
            row.addView(cell);
            slot++;
        }
        while (slot < 7) {
            row.addView(blankPopupCell());
            slot++;
        }
        grid.addView(row);
    }

    private LinearLayout newPopupWeekRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private View blankPopupCell() {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1f));
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
