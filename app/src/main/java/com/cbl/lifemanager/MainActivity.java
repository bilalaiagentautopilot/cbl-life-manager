package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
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
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;

public class MainActivity extends Activity {
    public static final String EXTRA_QUICK_ADD = "com.cbl.lifemanager.QUICK_ADD";

    private TextView homeDate;
    private TextView homeGreeting;
    private TextView homeMonthLabel;
    private ProgressRing heroRing;
    private LinearLayout heroStats;
    private LinearLayout weekDaysRow;
    private LinearLayout selectedDetails;
    private LinearLayout workList;
    private TextView workProgress;
    private TextView workEmpty;
    private TextView filterDaily;
    private TextView filterWeekly;
    private TextView filterMonthly;
    int homePeriodFilter = 0; // 0=Daily, 1=Weekly, 2=Monthly
    int selectedCategoryIndex = 0; // 0=Task, 1=Habit, 2=Routine, 3=Event, 4=Expiry, 5=Khata, 6=Note, 7=Health

    private View[] catCards = new View[8];
    private TextView txtCatCountTask;
    private TextView txtCatCountHabit;
    private TextView txtCatCountRoutine;
    private TextView txtCatCountEvent;
    private TextView txtCatCountExpiry;
    private TextView txtCatCountKhata;
    private TextView txtCatCountNote;
    private TextView txtCatCountHealth;

    TextView categoryPanelTitle;
    TextView categoryPanelAction;
    LinearLayout categoryItemsList;
    TextView categoryEmptyView;

    private TextView workModeDaily;
    private TextView workModeWeekly;
    private TextView workModeMonthly;
    private LinearLayout habitMiniRow;
    private TextView habitMiniSummary;
    private TextView habitMiniEmpty;
    private View expiryBanner;
    private TextView expiryBannerText;
    private TextView backupStatus;

    String selectedDate;
    private String workMode = WorkItem.DAILY;
    ArrayList<Task> tasks = new ArrayList<>();
    ArrayList<Event> events = new ArrayList<>();
    ArrayList<WorkItem> workItems = new ArrayList<>();

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getIntent() != null && getIntent().getBooleanExtra("guest", false)) {
            Store.setGuestMode(this, true);
        }
        if (!Store.isAuthCompleted(this) && !Store.isGuestMode(this)) {
            startActivity(new Intent(this, SignInActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);

        selectedDate = Dates.today();
        homeDate = findViewById(R.id.homeDate);
        homeGreeting = findViewById(R.id.homeGreeting);
        homeMonthLabel = findViewById(R.id.homeMonthLabel);
        heroRing = findViewById(R.id.heroRing);
        heroStats = findViewById(R.id.heroStats);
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
        expiryBanner = findViewById(R.id.expiryBanner);
        expiryBannerText = findViewById(R.id.expiryBannerText);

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
        expiryBanner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent open = new Intent(MainActivity.this, MySelfActivity.class);
                open.putExtra(MySelfActivity.EXTRA_VIEW, MySelfActivity.VIEW_EXPIRY_NAME);
                startActivity(open);
            }
        });
        findViewById(R.id.lifetimeBanner).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, LifetimeGoalsActivity.class));
            }
        });
        findViewById(R.id.reportBanner).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, MonthlyReportActivity.class));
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
        filterDaily = findViewById(R.id.filterDaily);
        filterWeekly = findViewById(R.id.filterWeekly);
        filterMonthly = findViewById(R.id.filterMonthly);

        catCards[0] = findViewById(R.id.catCardTask);
        catCards[1] = findViewById(R.id.catCardHabit);
        catCards[2] = findViewById(R.id.catCardRoutine);
        catCards[3] = findViewById(R.id.catCardEvent);
        catCards[4] = findViewById(R.id.catCardExpiry);
        catCards[5] = findViewById(R.id.catCardKhata);
        catCards[6] = findViewById(R.id.catCardNote);
        catCards[7] = findViewById(R.id.catCardCallMe);

        txtCatCountTask = findViewById(R.id.txtCatCountTask);
        txtCatCountHabit = findViewById(R.id.txtCatCountHabit);
        txtCatCountRoutine = findViewById(R.id.txtCatCountRoutine);
        txtCatCountEvent = findViewById(R.id.txtCatCountEvent);
        txtCatCountExpiry = findViewById(R.id.txtCatCountExpiry);
        txtCatCountKhata = findViewById(R.id.txtCatCountKhata);
        txtCatCountNote = findViewById(R.id.txtCatCountNote);
        txtCatCountHealth = findViewById(R.id.txtCatCountCallMe);

        categoryPanelTitle = findViewById(R.id.categoryPanelTitle);
        categoryPanelAction = findViewById(R.id.categoryPanelAction);
        categoryItemsList = findViewById(R.id.categoryItemsList);
        categoryEmptyView = findViewById(R.id.categoryEmptyView);

        if (filterDaily != null) {
            filterDaily.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setHomePeriodFilter(0); }
            });
        }
        if (filterWeekly != null) {
            filterWeekly.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setHomePeriodFilter(1); }
            });
        }
        if (filterMonthly != null) {
            filterMonthly.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setHomePeriodFilter(2); }
            });
        }

        for (int i = 0; i < 8; i++) {
            final int catIdx = i;
            if (catCards[i] != null) {
                catCards[i].setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        selectCategory(catIdx);
                    }
                });
            }
        }

        if (categoryPanelAction != null) {
            categoryPanelAction.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onCategoryActionClick();
                }
            });
        }

        View qaT = findViewById(R.id.qaTask);
        if (qaT != null) qaT.setOnClickListener(quickAdd("task"));
        View qaE = findViewById(R.id.qaEvent);
        if (qaE != null) qaE.setOnClickListener(quickAdd("event"));
        View qaR = findViewById(R.id.qaRoutine);
        if (qaR != null) qaR.setOnClickListener(quickAdd("work"));
        View qaN = findViewById(R.id.qaNote);
        if (qaN != null) qaN.setOnClickListener(quickAdd("note"));

        workModeDaily.setOnClickListener(modeClick(WorkItem.DAILY));
        workModeWeekly.setOnClickListener(modeClick(WorkItem.WEEKLY));
        workModeMonthly.setOnClickListener(modeClick(WorkItem.MONTHLY));

        backupStatus = findViewById(R.id.backupStatus);
        findViewById(R.id.backupRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        handleQuickAdd(getIntent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        Nav.refreshBadges(this);
        DriveSync.checkPendingRetry(this);
        String newest = Snapshots.newestLabel(this);
        backupStatus.setText(newest.isEmpty()
                ? getString(R.string.home_backup_none)
                : getString(R.string.home_backup_status, newest));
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
        openQuickAdd(action);
    }

    private View.OnClickListener quickAdd(final String kind) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openQuickAdd(kind);
            }
        };
    }

    private void openQuickAdd(String kind) {
        if ("task".equals(kind)) {
            ArrayList<Category> categories = Store.loadCategories(this);
            String category = categories.isEmpty() ? Categories.HOME : categories.get(0).name;
            Dialogs.task(this, category, refreshAfter());
        } else if ("event".equals(kind)) {
            Intent editor = new Intent(this, EventEditorActivity.class);
            editor.putExtra(EventEditorActivity.EXTRA_DATE, selectedDate);
            startActivity(editor);
        } else if ("note".equals(kind)) {
            Dialogs.note(this, null, refreshAfter());
        } else if ("work".equals(kind)) {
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

    Runnable refreshAfter() {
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

    void refresh() {
        tasks = Store.loadTasks(this);
        events = Store.loadEvents(this);
        workItems = Store.loadWorkItems(this);

        String name = Store.getProfileName(this);
        homeGreeting.setText(TextUtils.isEmpty(name)
                ? getString(R.string.home_greeting)
                : getString(R.string.home_greeting_name, name));
        homeDate.setText(Dates.display(selectedDate));

        Calendar chosen = Dates.calendar(selectedDate);
        homeMonthLabel.setText(Dates.monthYear(chosen.get(Calendar.YEAR),
                chosen.get(Calendar.MONTH)));

        buildWeekStrip();
        refreshHomeBody();
    }

    /** Rebuilds the middle of home only. Use after a simple task tick. */
    private void refreshHomeBody() {
        buildSelectedDate();
        int[] habitStats = buildHabitMini();
        buildWork();
        buildHero(habitStats[0], habitStats[1]);
        refreshCategoriesAndPanel();
    }

    /** Light refresh: data is already in memory, so only the body rebuilds. */
    void refreshLight() {
        refreshHomeBody();
    }

    private void setHomePeriodFilter(int filter) {
        homePeriodFilter = filter;
        if (filterDaily != null) {
            filterDaily.setBackgroundResource(filter == 0 ? R.drawable.segment_on : 0);
            filterDaily.setTextColor(filter == 0 ? getColor(R.color.on_primary) : getColor(R.color.text_secondary));
        }
        if (filterWeekly != null) {
            filterWeekly.setBackgroundResource(filter == 1 ? R.drawable.segment_on : 0);
            filterWeekly.setTextColor(filter == 1 ? getColor(R.color.on_primary) : getColor(R.color.text_secondary));
        }
        if (filterMonthly != null) {
            filterMonthly.setBackgroundResource(filter == 2 ? R.drawable.segment_on : 0);
            filterMonthly.setTextColor(filter == 2 ? getColor(R.color.on_primary) : getColor(R.color.text_secondary));
        }
        refreshCategoriesAndPanel();
    }

    private void selectCategory(int index) {
        selectedCategoryIndex = index;
        for (int i = 0; i < 8; i++) {
            if (catCards[i] != null) {
                catCards[i].setBackgroundResource(i == index ? R.drawable.card_quick_access : R.drawable.card_bg_v2);
            }
        }
        buildInTabCategory();
    }

    private void onCategoryActionClick() {
        switch (selectedCategoryIndex) {
            case 0:
                ArrayList<Category> categories = Store.loadCategories(this);
                String cat = categories.isEmpty() ? Categories.HOME : categories.get(0).name;
                Dialogs.task(this, cat, refreshAfter());
                break;
            case 1:
                startActivity(new Intent(this, HabitInsightsActivity.class));
                break;
            case 2:
                Intent rIntent = new Intent(this, RoutineSettingsActivity.class);
                rIntent.putExtra(RoutineSettingsActivity.EXTRA_DAY, WorkItem.dayIndex(selectedDate));
                startActivity(rIntent);
                break;
            case 3:
                Intent eIntent = new Intent(this, EventEditorActivity.class);
                eIntent.putExtra(EventEditorActivity.EXTRA_DATE, selectedDate);
                startActivity(eIntent);
                break;
            case 4:
                Intent expiryIntent = new Intent(this, MySelfActivity.class);
                expiryIntent.putExtra(MySelfActivity.EXTRA_VIEW, MySelfActivity.VIEW_EXPIRY_NAME);
                startActivity(expiryIntent);
                break;
            case 5:
                Intent khataIntent = new Intent(this, MySelfActivity.class);
                khataIntent.putExtra(MySelfActivity.EXTRA_VIEW, MySelfActivity.VIEW_KHATA_NAME);
                startActivity(khataIntent);
                break;
            case 6:
                Dialogs.note(this, null, refreshAfter());
                break;
            case 7:
                showScheduleCallDialog();
                break;
        }
    }

    private void refreshCategoriesAndPanel() {
        // 1. Task counts
        int taskDone = 0;
        int taskTotal = 0;
        Calendar selCal = Dates.calendar(selectedDate);
        int selMonth = selCal.get(Calendar.MONTH);
        int selYear = selCal.get(Calendar.YEAR);
        String selMonthKey = Dates.monthKey(selYear, selMonth);
        int selDayNum = selCal.get(Calendar.DAY_OF_MONTH);

        for (Task t : tasks) {
            if (homePeriodFilter == 0) { // Daily
                if (selectedDate.equals(t.date)) {
                    taskTotal++;
                    if (t.done) taskDone++;
                }
            } else if (homePeriodFilter == 1) { // Weekly
                if (!t.date.isEmpty() && Dates.weekSlotKey(t.date).equals(Dates.weekSlotKey(selectedDate))) {
                    taskTotal++;
                    if (t.done) taskDone++;
                }
            } else { // Monthly
                Calendar c = Dates.calendar(t.date);
                if (c != null && c.get(Calendar.MONTH) == selMonth && c.get(Calendar.YEAR) == selYear) {
                    taskTotal++;
                    if (t.done) taskDone++;
                }
            }
        }
        if (txtCatCountTask != null) txtCatCountTask.setText(taskDone + "/" + taskTotal);

        // 2. Habit counts
        ArrayList<Habit> habits = Store.loadHabits(this);
        int habitDone = 0;
        for (Habit h : habits) {
            if (Store.isHabitChecked(this, selMonthKey, h.id, selDayNum)) habitDone++;
        }
        if (txtCatCountHabit != null) txtCatCountHabit.setText(habitDone + "/" + habits.size());

        // 3. Routine counts
        int routineDone = 0;
        int routineTotal = 0;
        String period = WorkViews.currentPeriodKey(WorkItem.DAILY, selectedDate);
        for (WorkItem item : workItems) {
            if (WorkItem.DAILY.equals(item.type) && item.occursOn(selectedDate)) {
                routineTotal++;
                if (item.isChecked(period)) routineDone++;
            }
        }
        if (txtCatCountRoutine != null) txtCatCountRoutine.setText(routineDone + "/" + routineTotal);

        // 4. Event counts
        int eventCount = 0;
        for (Event e : events) {
            if (homePeriodFilter == 0) {
                if (e.occursOn(selectedDate)) eventCount++;
            } else if (homePeriodFilter == 1) {
                if (!e.date.isEmpty() && Dates.weekSlotKey(e.date).equals(Dates.weekSlotKey(selectedDate))) eventCount++;
            } else {
                Calendar c = Dates.calendar(e.date);
                if (c != null && c.get(Calendar.MONTH) == selMonth && c.get(Calendar.YEAR) == selYear) {
                    eventCount++;
                }
            }
        }
        if (txtCatCountEvent != null) txtCatCountEvent.setText(String.valueOf(eventCount));

        // 5. Expiry counts
        ArrayList<Expiry> expiries = Store.loadExpiries(this);
        int[] expCounts = Expiry.countUp(expiries);
        if (txtCatCountExpiry != null) txtCatCountExpiry.setText(expCounts[0] + expCounts[1] + " active");

        // 6. Khata balance
        ArrayList<KhataEntry> khataList = Store.loadKhata(this);
        long balance = 0;
        for (KhataEntry k : khataList) {
            balance += k.signedAmount();
        }
        long balRs = Math.abs(balance);
        if (txtCatCountKhata != null) txtCatCountKhata.setText(Money.format(this, balRs));

        // 7. Notes count
        ArrayList<Note> notes = Store.loadNotes(this);
        if (txtCatCountNote != null) txtCatCountNote.setText(notes.size() + " notes");

        // 8. Call Me scheduled calls
        ArrayList<ScheduledCalls.Item> scheduledCalls = ScheduledCalls.load(this);
        int activeCalls = 0;
        long now = System.currentTimeMillis();
        for (ScheduledCalls.Item sc : scheduledCalls) {
            if (sc.triggerAt > now && !sc.isRung) activeCalls++;
        }
        if (txtCatCountHealth != null) txtCatCountHealth.setText(activeCalls > 0 ? activeCalls + " active" : "Ready");

        buildInTabCategory();
    }

    private void buildInTabCategory() {
        new CategoryPanel(this).buildInTabCategory();
    }

    private void showScheduleCallDialog() {
        new CategoryPanel(this).showScheduleCallDialog();
    }


    /**
     * The hero counts everything the user can actually tick off on the chosen day:
     * habits, the routines that fall on it and the tasks due on it.
     */
    private void buildHero(int habitDone, int habitTotal) {
        String period = WorkViews.currentPeriodKey(WorkItem.DAILY, selectedDate);
        int routineDone = 0;
        int routineTotal = 0;
        for (WorkItem item : workItems) {
            if (!WorkItem.DAILY.equals(item.type) || !item.occursOn(selectedDate)) {
                continue;
            }
            routineTotal++;
            if (item.isChecked(period)) {
                routineDone++;
            }
        }

        int taskDone = 0;
        int taskTotal = 0;
        int eventCount = 0;
        for (Task task : tasks) {
            if (selectedDate.equals(task.date)) {
                taskTotal++;
                if (task.done) {
                    taskDone++;
                }
            }
        }
        for (Event event : events) {
            if (event.occursOn(selectedDate)) {
                eventCount++;
            }
        }

        int done = habitDone + routineDone + taskDone;
        int total = habitTotal + routineTotal + taskTotal;
        if (total == 0) {
            heroRing.setProgress(0f, getString(R.string.home_ring_none), "");
            heroRing.setContentDescription(getString(R.string.home_no_selected));
        } else {
            heroRing.setProgress((float) done / total,
                    getString(R.string.home_ring_percent, Math.round(100f * done / total)),
                    getString(R.string.home_ring_today));
            heroRing.setContentDescription(getString(R.string.home_ring_done_of, done, total));
        }

        heroStats.removeAllViews();
        addStat(R.string.home_habits, getString(R.string.home_stat_count, habitDone, habitTotal));
        addStat(R.string.home_work,
                getString(R.string.home_stat_count, routineDone, routineTotal));
        addStat(R.string.nav_tasks, getString(R.string.home_stat_count, taskDone, taskTotal));
        addStat(R.string.nav_events, String.valueOf(eventCount));
        refreshExpiryBanner();
    }

    /**
     * The one Home line that is not about today: what is running out on this phone. It stays
     * away while nothing is close, so that when it appears it means something.
     */
    private void refreshExpiryBanner() {
        int[] counts = Expiry.countUp(Store.loadExpiries(this));
        if (counts[0] + counts[1] == 0) {
            expiryBanner.setVisibility(View.GONE);
            return;
        }
        expiryBannerText.setText(Expiry.summary(this, counts[0], counts[1]));
        expiryBanner.setVisibility(View.VISIBLE);
    }

    private void addStat(int labelRes, String value) {
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.VERTICAL);
        chip.setGravity(Gravity.CENTER);
        chip.setBackgroundResource(R.drawable.hero_chip_bg);
        chip.setPadding(dp(4), dp(6), dp(4), dp(7));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (heroStats.getChildCount() > 0) {
            params.leftMargin = dp(7);
        }
        chip.setLayoutParams(params);

        TextView number = new TextView(this);
        number.setText(value);
        number.setSingleLine(true);
        // Lime is the "there is activity here" colour, so an empty counter stays muted.
        number.setTextColor(getColor(
                value.startsWith("0") ? R.color.hero_text_dim : R.color.accent));
        number.setTextSize(14f);
        number.setTypeface(Typeface.DEFAULT_BOLD);

        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setTextColor(getColor(R.color.hero_text_dim));
        label.setTextSize(9.5f);

        chip.addView(number, wrapParams());
        chip.addView(label, wrapParams());
        heroStats.addView(chip);
    }

    /**
     * LinearLayout stretches children to the full width unless told otherwise, which
     * would push every hero stat back to the left edge of its chip.
     */
    private LinearLayout.LayoutParams wrapParams() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    /** Repeating events mark every day they land on, so a day is asked rather than looked up. */
    private boolean hasEventOn(String key) {
        for (Event event : events) {
            if (event.occursOn(key)) {
                return true;
            }
        }
        return false;
    }

    private void buildWeekStrip() {
        weekDaysRow.removeAllViews();
        Calendar start = Dates.weekStart(selectedDate);
        for (int i = 0; i < 7; i++) {
            Calendar day = (Calendar) start.clone();
            day.add(Calendar.DAY_OF_MONTH, i);
            final String key = Dates.key(day.getTime());
            boolean hasEvent = hasEventOn(key);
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
            dot.setVisibility(DayCells.showDot(hasEvent, isToday)
                    ? View.VISIBLE : View.INVISIBLE);
            boolean isBlack = Store.isBlackDay(this, key);
            DayCells.applyNumber(this, number, key.equals(selectedDate), isToday, hasEvent, false, isBlack);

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
            if (event.occursOn(selectedDate)) {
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

    private int[] buildHabitMini() {
        habitMiniRow.removeAllViews();
        ArrayList<Habit> habits = Store.loadHabits(this);
        boolean empty = habits.isEmpty();
        habitMiniEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        habitMiniSummary.setVisibility(empty ? View.GONE : View.VISIBLE);
        habitMiniRow.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            return new int[]{0, 0};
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
            pill.setTextSize(12f);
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
        return new int[]{done, habits.size()};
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
            workProgress.setText(getString(R.string.home_no_work_yet, labelFor(workMode)));
        } else {
            workProgress.setText(getString(R.string.home_work_counts, done, items.size(),
                    WorkViews.periodText(workMode, selectedDate)));
        }

        workList.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            workList.addView(WorkViews.homeRow(this, items.get(i), i, workMode,
                    selectedDate, refreshAfter()));
        }
        workEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        if (items.isEmpty()) {
            workEmpty.setText(getString(R.string.home_work_empty, labelFor(workMode)));
        }
    }

    private String labelFor(String type) {
        if (WorkItem.DAILY.equals(type)) {
            return getString(R.string.home_label_daily);
        }
        if (WorkItem.WEEKLY.equals(type)) {
            return getString(R.string.home_label_weekly);
        }
        return getString(R.string.home_label_monthly);
    }

    private void StyleMode(TextView view, boolean selected) {
        view.setBackgroundResource(selected
                ? R.drawable.chip_selected
                : R.drawable.chip_unselected);
        view.setTextColor(getColor(selected ? R.color.on_primary : R.color.primary));
        view.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void openWorkMode(String type) {
        Intent intent = new Intent(this, TasksActivity.class);
        intent.putExtra(TasksActivity.EXTRA_MODE, type);
        intent.putExtra(TasksActivity.EXTRA_DATE, selectedDate);
        startActivity(intent);
    }

    private void showQuickAdd() {
        String[] options = {getString(R.string.type_task), getString(R.string.type_event),
                WorkItem.typeLabel(workMode), getString(R.string.type_habit),
                getString(R.string.type_note)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.quick_add_title)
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

        content.findViewById(R.id.monthPrev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                month[0]--;
                if (month[0] < 0) {
                    month[0] = 11;
                    year[0]--;
                }
                fillPopupMonth(title, grid, year[0], month[0], dialog);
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
                fillPopupMonth(title, grid, year[0], month[0], dialog);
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

        fillPopupMonth(title, grid, year[0], month[0], dialog);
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
            cell.setTextSize(11f);
            header.addView(cell);
        }
    }

    private void fillPopupMonth(TextView title, LinearLayout grid, int year, int month,
                                final AlertDialog dialog) {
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
            boolean hasEvent = hasEventOn(key);

            View cell = LayoutInflater.from(this).inflate(
                    R.layout.item_calendar_day, grid, false);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1f));
            TextView number = cell.findViewById(R.id.calendarDayNumber);
            View dot = cell.findViewById(R.id.calendarDayDot);
            number.setText(String.valueOf(day));
            boolean isBlack = Store.isBlackDay(this, key);
            DayCells.applyNumber(this, number, isSelected, isToday, hasEvent, false, isBlack);
            dot.setVisibility(DayCells.showDot(hasEvent, isToday)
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

    int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
