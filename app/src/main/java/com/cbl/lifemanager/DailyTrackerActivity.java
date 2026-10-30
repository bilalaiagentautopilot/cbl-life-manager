package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;

public class DailyTrackerActivity extends Activity implements TrackerGrid.Callbacks {
    public static final String EXTRA_DATE = "extra_date";

    private TextView trackerWeek;
    private TextView trackerProgress;
    private TextView trackerEmpty;
    private LinearLayout trackerCard;
    private TextView trackerToday;
    private TextView routineModeButton;
    private View routineCard;
    private ScrollView trackerScroll;
    private LinearLayout routinePanel;
    private TextView routinePanelTitle;
    private TextView routinePanelProgress;
    private TextView routineWorkEmpty;

    private TrackerGrid habitGrid;
    private RoutineGrid routineGrid;

    private ArrayList<Habit> habits = new ArrayList<>();
    private HashMap<String, HashSet<Integer>> checks =
            new HashMap<String, HashSet<Integer>>();
    private HashMap<String, HashSet<Integer>> missed =
            new HashMap<String, HashSet<Integer>>();

    private String selectedDate;
    private String workType = WorkItem.DAILY;
    private int year;
    private int month;
    private boolean scrollPending = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_daily_tracker);

        trackerWeek = findViewById(R.id.trackerWeek);
        trackerProgress = findViewById(R.id.trackerProgress);
        trackerEmpty = findViewById(R.id.trackerEmpty);
        trackerCard = findViewById(R.id.trackerCard);
        trackerToday = findViewById(R.id.trackerToday);
        routineModeButton = findViewById(R.id.routineModeButton);
        routineCard = findViewById(R.id.routineCard);
        trackerScroll = findViewById(R.id.trackerScroll);
        routinePanel = findViewById(R.id.routinePanel);
        routinePanelTitle = findViewById(R.id.routinePanelTitle);
        routinePanelProgress = findViewById(R.id.routinePanelProgress);
        routineWorkEmpty = findViewById(R.id.routineWorkEmpty);

        habitGrid = new TrackerGrid(this,
                findViewById(R.id.habitNamesColumn),
                findViewById(R.id.weekHeaderRow),
                findViewById(R.id.trackerRows),
                findViewById(R.id.dayScroll),
                this);
        routineGrid = new RoutineGrid(this,
                findViewById(R.id.routineNamesColumn),
                findViewById(R.id.routineHeaderRow),
                findViewById(R.id.routineRows),
                findViewById(R.id.routineScroll),
                new Runnable() {
                    @Override
                    public void run() {
                        updateRoutinePanel();
                    }
                });

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.tracker_title);
        subtitle.setText(R.string.tracker_subtitle);

        String extra = getIntent().getStringExtra(EXTRA_DATE);
        selectedDate = TextUtils.isEmpty(extra) ? Dates.today() : extra;
        Calendar chosen = Dates.calendar(selectedDate);
        year = chosen.get(Calendar.YEAR);
        month = chosen.get(Calendar.MONTH);

        Nav.setup(this, Nav.TAB_TRACKER);
        Nav.setupProfile(this);

        findViewById(R.id.prevWeek).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(-1);
            }
        });
        findViewById(R.id.nextWeek).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(1);
            }
        });
        trackerToday.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                jumpToToday();
            }
        });
        findViewById(R.id.addHabitButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.habit(DailyTrackerActivity.this, null, new Runnable() {
                    @Override
                    public void run() {
                        refresh();
                    }
                });
            }
        });
        findViewById(R.id.habitInsightsButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DailyTrackerActivity.this,
                        HabitInsightsActivity.class));
            }
        });
        findViewById(R.id.addRoutineButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.work(DailyTrackerActivity.this, workType, null, selectedDate,
                        new Runnable() {
                            @Override
                            public void run() {
                                refresh();
                            }
                        });
            }
        });
        findViewById(R.id.routineSettingsButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(DailyTrackerActivity.this,
                        RoutineSettingsActivity.class);
                intent.putExtra(RoutineSettingsActivity.EXTRA_DAY,
                        WorkItem.dayIndex(selectedDate));
                startActivity(intent);
            }
        });
        routineModeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                RoutineModeMenu.show(DailyTrackerActivity.this, routineModeButton,
                        workType, selectedDate, scrollToHabits, modeListener);
            }
        });
    }

    private final Runnable scrollToHabits = new Runnable() {
        @Override
        public void run() {
            trackerScroll.smoothScrollTo(0, 0);
        }
    };

    private final RoutineModeMenu.Listener modeListener = new RoutineModeMenu.Listener() {
        @Override
        public void onPick(String type) {
            workType = type;
            scrollPending = true;
            refresh();
            scrollToRoutine();
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String extra = intent.getStringExtra(EXTRA_DATE);
        if (!TextUtils.isEmpty(extra)) {
            selectedDate = extra;
            Calendar chosen = Dates.calendar(extra);
            year = chosen.get(Calendar.YEAR);
            month = chosen.get(Calendar.MONTH);
            scrollPending = true;
        }
        refresh();
    }

    private void scrollToRoutine() {
        trackerScroll.post(new Runnable() {
            @Override
            public void run() {
                trackerScroll.smoothScrollTo(0, routineCard.getTop() - dp(10));
            }
        });
    }

    private void shiftMonth(int delta) {
        month += delta;
        if (month < 0) {
            month = 11;
            year--;
        } else if (month > 11) {
            month = 0;
            year++;
        }

        Calendar now = Calendar.getInstance();
        if (year == now.get(Calendar.YEAR) && month == now.get(Calendar.MONTH)) {
            selectedDate = Dates.today();
        } else {
            Calendar first = Calendar.getInstance();
            first.set(year, month, 1, 12, 0, 0);
            first.set(Calendar.MILLISECOND, 0);
            selectedDate = Dates.key(first.getTime());
        }
        scrollPending = true;
        refresh();
    }

    private void jumpToToday() {
        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH);
        selectedDate = Dates.today();
        scrollPending = true;
        refresh();
    }

    private void refresh() {
        habits = Store.loadHabits(this);
        String monthKey = Dates.monthKey(year, month);
        checks = Store.loadMonthChecks(this, monthKey);
        missed = Store.loadMonthMissed(this, monthKey);

        trackerWeek.setText(Dates.monthYear(year, month));

        habitGrid.setColumns(TrackerGrid.dayColumns(year, month));
        habitGrid.setSelectedKey(selectedDate);
        habitGrid.setLineCount(habits.size());
        habitGrid.render(scrollPending);

        routineGrid.setType(workType);
        routineGrid.setMonth(year, month);
        routineGrid.setSelectedDate(selectedDate);
        routineGrid.render(scrollPending);
        updateRoutinePanel();

        boolean empty = habits.isEmpty();
        trackerCard.setVisibility(empty ? View.GONE : View.VISIBLE);
        trackerEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);

        updateHabitProgress();
        scrollPending = false;
    }

    @Override
    public int stateOf(int line, TrackerGrid.Column column) {
        Habit habit = habits.get(line);
        int day = Dates.calendar(column.key).get(Calendar.DAY_OF_MONTH);
        HashSet<Integer> done = checks.get(habit.id);
        if (done != null && done.contains(day)) {
            return TrackerGrid.STATE_DONE;
        }
        HashSet<Integer> notDone = missed.get(habit.id);
        if (notDone != null && notDone.contains(day)) {
            return TrackerGrid.STATE_MISSED;
        }
        return TrackerGrid.STATE_EMPTY;
    }

    @Override
    public void toggle(int line, TrackerGrid.Column column) {
        Habit habit = habits.get(line);
        int next = (stateOf(line, column) + 1) % 3;
        write(habit, column, next);
        commitHabits();
    }

    @Override
    public void toggleRow(int line) {
        Habit habit = habits.get(line);
        ArrayList<TrackerGrid.Column> days = habitGrid.realColumns();
        int next = rowAllDone(line, days)
                ? TrackerGrid.STATE_EMPTY : TrackerGrid.STATE_DONE;
        for (TrackerGrid.Column day : days) {
            write(habit, day, next);
        }
        commitHabits();
    }

    @Override
    public void toggleColumn(TrackerGrid.Column column) {
        int next = columnAllDone(column)
                ? TrackerGrid.STATE_EMPTY : TrackerGrid.STATE_DONE;
        for (Habit habit : habits) {
            write(habit, column, next);
        }
        commitHabits();
    }

    private boolean rowAllDone(int line, ArrayList<TrackerGrid.Column> days) {
        if (days.isEmpty()) {
            return false;
        }
        for (TrackerGrid.Column day : days) {
            if (stateOf(line, day) != TrackerGrid.STATE_DONE) {
                return false;
            }
        }
        return true;
    }

    private boolean columnAllDone(TrackerGrid.Column column) {
        if (habits.isEmpty()) {
            return false;
        }
        for (int line = 0; line < habits.size(); line++) {
            if (stateOf(line, column) != TrackerGrid.STATE_DONE) {
                return false;
            }
        }
        return true;
    }

    private void write(Habit habit, TrackerGrid.Column column, int state) {
        int day = Dates.calendar(column.key).get(Calendar.DAY_OF_MONTH);
        String monthKey = Dates.monthKey(year, month);
        Store.setHabitChecked(this, monthKey, habit.id, day, state == TrackerGrid.STATE_DONE);
        Store.setHabitMissed(this, monthKey, habit.id, day, state == TrackerGrid.STATE_MISSED);
    }

    private void commitHabits() {
        String monthKey = Dates.monthKey(year, month);
        checks = Store.loadMonthChecks(this, monthKey);
        missed = Store.loadMonthMissed(this, monthKey);
        habitGrid.rebuildInPlace();
        updateHabitProgress();
    }

    @Override
    public View nameCell(final int line) {
        final Habit habit = habits.get(line);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, habitGrid.rowHeight()));

        TextView serial = new TextView(this);
        serial.setLayoutParams(new LinearLayout.LayoutParams(dp(20),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        serial.setGravity(Gravity.CENTER);
        serial.setText(String.valueOf(line + 1));
        serial.setTextColor(getColor(R.color.primary));
        serial.setTextSize(11f);
        serial.setTypeface(null, Typeface.BOLD);
        row.addView(serial);

        TextView name = new TextView(this);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        name.setLayoutParams(nameParams);
        name.setText(habit.name);
        name.setTextColor(getColor(R.color.text));
        name.setTextSize(12f);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setContentDescription("Rename " + habit.name);
        View.OnClickListener editHabit = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.habit(DailyTrackerActivity.this, habit, new Runnable() {
                    @Override
                    public void run() {
                        refresh();
                    }
                });
            }
        };
        row.setClickable(true);
        row.setOnClickListener(editHabit);
        row.addView(name);

        TextView delete = new TextView(this);
        delete.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        delete.setGravity(Gravity.CENTER);
        delete.setText("\u00d7");
        delete.setTextColor(getColor(R.color.text_tertiary));
        delete.setTextSize(15f);
        delete.setContentDescription("Delete " + habit.name);
        delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete(habit, line);
            }
        });
        row.addView(delete);
        return row;
    }

    private void confirmDelete(final Habit habit, final int position) {
        Dialogs.confirm(this, getString(R.string.delete_habit), habit.name,
                getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        final String checksSnapshot = Store.rawHabitChecks(
                                DailyTrackerActivity.this);
                        final String missedSnapshot = Store.rawHabitMissed(
                                DailyTrackerActivity.this);
                        Store.removeHabit(DailyTrackerActivity.this, habit.id);
                        refresh();
                        UndoBar.show(DailyTrackerActivity.this, "Habit deleted", new Runnable() {
                            @Override
                            public void run() {
                                ArrayList<Habit> current = Store.loadHabits(
                                        DailyTrackerActivity.this);
                                int at = Math.min(position, current.size());
                                current.add(at, habit);
                                Store.saveHabits(DailyTrackerActivity.this, current);
                                Store.restoreHabitChecks(DailyTrackerActivity.this,
                                        checksSnapshot);
                                Store.restoreHabitMissed(DailyTrackerActivity.this,
                                        missedSnapshot);
                                refresh();
                            }
                        });
                    }
                });
    }

    private void updateHabitProgress() {
        if (habits.isEmpty()) {
            trackerProgress.setText("No habits yet");
            return;
        }
        int days = Dates.daysInMonth(year, month);
        String today = Dates.today();
        String monthKey = Dates.monthKey(year, month);
        int elapsed;
        if (monthKey.compareTo(today.substring(0, 7)) > 0) {
            elapsed = 0;
        } else if (monthKey.equals(today.substring(0, 7))) {
            elapsed = Dates.calendar(today).get(Calendar.DAY_OF_MONTH);
        } else {
            elapsed = days;
        }
        if (elapsed == 0) {
            trackerProgress.setText("This month has not started yet");
            return;
        }
        int checked = 0;
        int missedCount = 0;
        for (int day = 1; day <= elapsed; day++) {
            for (Habit habit : habits) {
                HashSet<Integer> done = checks.get(habit.id);
                if (done != null && done.contains(day)) {
                    checked++;
                }
                HashSet<Integer> notDone = missed.get(habit.id);
                if (notDone != null && notDone.contains(day)) {
                    missedCount++;
                }
            }
        }
        String text = checked + " of " + (habits.size() * elapsed) + " boxes ticked";
        if (missedCount > 0) {
            text += " · " + missedCount + " missed";
        }
        trackerProgress.setText(text);
    }

    private void updateRoutinePanel() {
        routineModeButton.setText(RoutineModeMenu.label(this, workType, selectedDate));
        routineModeButton.setContentDescription(getString(R.string.routine_mode_menu));

        routinePanel.setVisibility(View.VISIBLE);

        ArrayList<WorkItem> items = routineGrid.items();
        routinePanelTitle.setText(getString(R.string.routine_grid_title,
                WorkItem.typeLabel(workType), Dates.monthYear(year, month)));
        if (items.isEmpty()) {
            routinePanelProgress.setText("");
            routineWorkEmpty.setText(WorkItem.DAILY.equals(workType)
                    ? R.string.routine_daily_empty
                    : WorkItem.WEEKLY.equals(workType)
                    ? R.string.routine_weekly_empty
                    : R.string.routine_monthly_empty);
            routineWorkEmpty.setVisibility(View.VISIBLE);
            return;
        }
        routineWorkEmpty.setVisibility(View.GONE);
        routinePanelProgress.setText(getString(R.string.routine_grid_progress,
                routineGrid.doneCount(), routineGrid.boxCount()));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
