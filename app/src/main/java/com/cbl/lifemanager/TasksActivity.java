package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;

public class TasksActivity extends Activity {
    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_MODE = "extra_mode";
    public static final String EXTRA_DATE = "extra_date";

    private LinearLayout categoryChips;
    private LinearLayout taskList;
    private LinearLayout completedList;
    private TextView completedHeader;
    private ImageView categoryHeader;
    private TextView taskPageTitle;
    private TextView taskPageCount;
    private TextView tasksEmpty;
    private TextView modeTasks;
    private TextView modeRoutine;
    private TextView routineModeButton;
    private LinearLayout tasksSection;
    private LinearLayout workSection;
    private LinearLayout routinePanel;
    private TextView routinePanelTitle;
    private TextView routinePanelProgress;
    private TextView routineWorkEmpty;
    private TextView workMonthLabel;

    private RoutineGrid routineGrid;

    private String selectedCategory = Categories.HOME;
    private String selectedDate = Dates.today();
    private String workType = WorkItem.DAILY;
    private boolean routineMode = false;
    private int workYear;
    private int workMonth;
    private boolean completedOpen = false;
    private boolean scrollPending = true;
    private ArrayList<Task> tasks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tasks);

        categoryChips = findViewById(R.id.categoryChips);
        taskList = findViewById(R.id.taskList);
        completedList = findViewById(R.id.completedList);
        completedHeader = findViewById(R.id.completedHeader);
        categoryHeader = findViewById(R.id.categoryHeaderIcon);
        taskPageTitle = findViewById(R.id.taskPageTitle);
        taskPageCount = findViewById(R.id.taskPageCount);
        tasksEmpty = findViewById(R.id.tasksEmpty);
        modeTasks = findViewById(R.id.modeTasks);
        modeRoutine = findViewById(R.id.modeRoutine);
        routineModeButton = findViewById(R.id.routineModeButton);
        tasksSection = findViewById(R.id.tasksSection);
        workSection = findViewById(R.id.workSection);
        routinePanel = findViewById(R.id.routinePanel);
        routinePanelTitle = findViewById(R.id.routinePanelTitle);
        routinePanelProgress = findViewById(R.id.routinePanelProgress);
        routineWorkEmpty = findViewById(R.id.routineWorkEmpty);
        workMonthLabel = findViewById(R.id.workMonthLabel);

        routineGrid = new RoutineGrid(this,
                findViewById(R.id.routineNamesColumn),
                findViewById(R.id.routineHeaderRow),
                findViewById(R.id.routineRows),
                findViewById(R.id.routineScroll),
                new Runnable() {
                    @Override
                    public void run() {
                        buildWork();
                    }
                });

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.tasks_title);
        subtitle.setText(R.string.tasks_subtitle);

        Calendar now = Calendar.getInstance();
        workYear = now.get(Calendar.YEAR);
        workMonth = now.get(Calendar.MONTH);

        applyIntent();
        Nav.setup(this, Nav.TAB_TASKS);
        Nav.setupProfile(this);

        findViewById(R.id.addTaskButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.task(TasksActivity.this, selectedCategory, new Runnable() {
                    @Override
                    public void run() {
                        refresh();
                    }
                });
            }
        });
        findViewById(R.id.addRoutineButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.work(TasksActivity.this, workType, null, selectedDate,
                        new Runnable() {
                            @Override
                            public void run() {
                                refresh();
                            }
                        });
            }
        });
        findViewById(R.id.prevWorkMonth).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                moveWorkMonth(-1);
            }
        });
        findViewById(R.id.nextWorkMonth).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                moveWorkMonth(1);
            }
        });
        workMonthLabel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Calendar now = Calendar.getInstance();
                workYear = now.get(Calendar.YEAR);
                workMonth = now.get(Calendar.MONTH);
                selectedDate = Dates.today();
                scrollPending = true;
                refresh();
            }
        });
        findViewById(R.id.routineSettingsButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TasksActivity.this, RoutineSettingsActivity.class);
                intent.putExtra(RoutineSettingsActivity.EXTRA_DAY,
                        WorkItem.dayIndex(selectedDate));
                startActivity(intent);
            }
        });
        findViewById(R.id.lifetimeBanner).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(TasksActivity.this, LifetimeGoalsActivity.class));
            }
        });
        completedHeader.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                completedOpen = !completedOpen;
                refresh();
            }
        });

        modeTasks.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                routineMode = false;
                refresh();
            }
        });
        modeRoutine.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                routineMode = true;
                scrollPending = true;
                refresh();
            }
        });
        routineModeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                RoutineModeMenu.show(TasksActivity.this, routineModeButton,
                        workType, selectedDate, null, new RoutineModeMenu.Listener() {
                            @Override
                            public void onPick(String type) {
                                routineMode = true;
                                workType = type;
                                scrollPending = true;
                                refresh();
                            }
                        });
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyIntent();
        refresh();
    }

    private void applyIntent() {
        Intent intent = getIntent();
        String date = intent.getStringExtra(EXTRA_DATE);
        if (date != null && !date.isEmpty()) {
            selectedDate = date;
            Calendar chosen = Dates.calendar(date);
            workYear = chosen.get(Calendar.YEAR);
            workMonth = chosen.get(Calendar.MONTH);
        }
        String mode = intent.getStringExtra(EXTRA_MODE);
        if (WorkItem.DAILY.equals(mode) || WorkItem.WEEKLY.equals(mode)
                || WorkItem.MONTHLY.equals(mode)) {
            workType = mode;
            routineMode = true;
        }
        String extra = intent.getStringExtra(EXTRA_CATEGORY);
        if (extra != null && !extra.isEmpty() && hasCategory(extra)) {
            selectedCategory = extra;
            routineMode = false;
        }
    }

    private boolean hasCategory(String name) {
        for (Category category : Store.loadCategories(this)) {
            if (category.name.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private void moveWorkMonth(int delta) {
        workMonth += delta;
        if (workMonth < 0) {
            workMonth = 11;
            workYear--;
        } else if (workMonth > 11) {
            workMonth = 0;
            workYear++;
        }
        Calendar now = Calendar.getInstance();
        if (workYear == now.get(Calendar.YEAR) && workMonth == now.get(Calendar.MONTH)) {
            selectedDate = Dates.today();
        } else {
            Calendar first = Calendar.getInstance();
            first.set(workYear, workMonth, 1, 12, 0, 0);
            first.set(Calendar.MILLISECOND, 0);
            selectedDate = Dates.key(first.getTime());
        }
        scrollPending = true;
        refresh();
    }

    private void refresh() {
        tasks = Store.loadTasks(this);
        styleMode(modeTasks, !routineMode);
        styleMode(modeRoutine, routineMode);
        routineModeButton.setText(RoutineModeMenu.label(this, workType, selectedDate));
        routineModeButton.setContentDescription(getString(R.string.routine_mode_menu));

        tasksSection.setVisibility(routineMode ? View.GONE : View.VISIBLE);
        workSection.setVisibility(routineMode ? View.VISIBLE : View.GONE);

        if (!routineMode) {
            buildChips();
            buildTasks();
        } else {
            buildWork();
        }
        scrollPending = false;
    }

    private void buildChips() {
        categoryChips.removeAllViews();
        ArrayList<Category> categories = Store.loadCategories(this);
        boolean found = false;
        for (Category category : categories) {
            if (category.name.equals(selectedCategory)) {
                found = true;
                break;
            }
        }
        if (!found && !categories.isEmpty()) {
            selectedCategory = categories.get(0).name;
        }

        for (final Category category : categories) {
            boolean selected = category.name.equals(selectedCategory);

            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(11), 0, dp(12), 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
            params.rightMargin = dp(6);
            chip.setLayoutParams(params);
            chip.setBackgroundResource(selected
                    ? R.drawable.chip_selected
                    : R.drawable.chip_unselected);
            chip.setClickable(true);
            chip.setFocusable(true);
            chip.setContentDescription(category.name);

            ImageView icon = new ImageView(this);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                    dp(15), dp(15));
            iconParams.rightMargin = dp(6);
            icon.setLayoutParams(iconParams);
            icon.setImageResource(Categories.iconRes(category.icon));
            icon.setColorFilter(selected
                    ? getColor(R.color.white)
                    : Categories.colorInt(category.color, getColor(R.color.primary)));
            chip.addView(icon);

            TextView label = new TextView(this);
            label.setText(category.name);
            label.setTextSize(11.5f);
            label.setTextColor(getColor(selected ? R.color.white : R.color.text));
            label.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
            chip.addView(label);

            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedCategory = category.name;
                    completedOpen = false;
                    refresh();
                }
            });
            categoryChips.addView(chip);
        }

        TextView manage = new TextView(this);
        manage.setText("Manage");
        manage.setTextSize(11f);
        manage.setGravity(Gravity.CENTER);
        manage.setTypeface(null, Typeface.BOLD);
        manage.setTextColor(getColor(R.color.primary));
        manage.setBackgroundResource(R.drawable.btn_soft);
        manage.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams manageParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
        manage.setLayoutParams(manageParams);
        manage.setClickable(true);
        manage.setFocusable(true);
        manage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CategoryDialogs.manage(TasksActivity.this, new Runnable() {
                    @Override
                    public void run() {
                        refresh();
                    }
                });
            }
        });
        categoryChips.addView(manage);
    }

    private void buildTasks() {
        ArrayList<Task> pending = new ArrayList<>();
        ArrayList<Task> completed = new ArrayList<>();
        for (Task task : tasks) {
            if (!selectedCategory.equals(task.category)) {
                continue;
            }
            if (task.done) {
                completed.add(task);
            } else {
                pending.add(task);
            }
        }
        Collections.sort(pending, new Comparator<Task>() {
            @Override
            public int compare(Task a, Task b) {
                return a.priorityRank() - b.priorityRank();
            }
        });

        Category category = findCategory(selectedCategory);
        if (category != null) {
            categoryHeader.setImageResource(Categories.iconRes(category.icon));
            categoryHeader.setColorFilter(Categories.colorInt(category.color,
                    getColor(R.color.primary)));
        }
        taskPageTitle.setText(selectedCategory);
        if (pending.isEmpty() && completed.isEmpty()) {
            taskPageCount.setText("Nothing here yet");
        } else {
            taskPageCount.setText(pending.size() + " pending \u00b7 "
                    + completed.size() + " done");
        }

        taskList.removeAllViews();
        for (int i = 0; i < pending.size(); i++) {
            taskList.addView(Rows.task(this, pending.get(i), true, i + 1, new Runnable() {
                @Override
                public void run() {
                    refresh();
                }
            }));
        }

        if (completed.isEmpty()) {
            completedHeader.setVisibility(View.GONE);
            completedList.setVisibility(View.GONE);
        } else {
            completedHeader.setVisibility(View.VISIBLE);
            completedHeader.setText((completedOpen ? "\u25be  " : "\u25b8  ")
                    + "Completed (" + completed.size() + ")");
            completedList.setVisibility(completedOpen ? View.VISIBLE : View.GONE);
            completedList.removeAllViews();
            if (completedOpen) {
                for (Task task : completed) {
                    completedList.addView(Rows.task(this, task, false, new Runnable() {
                        @Override
                        public void run() {
                            refresh();
                        }
                    }));
                }
            }
        }

        tasksEmpty.setVisibility(pending.isEmpty() && completed.isEmpty()
                ? View.VISIBLE : View.GONE);
    }

    private Category findCategory(String name) {
        for (Category category : Store.loadCategories(this)) {
            if (category.name.equals(name)) {
                return category;
            }
        }
        return null;
    }

    private void buildWork() {
        workMonthLabel.setText(Dates.monthYear(workYear, workMonth));

        routinePanel.setVisibility(View.VISIBLE);
        routineGrid.setType(workType);
        routineGrid.setMonth(workYear, workMonth);
        routineGrid.setSelectedDate(selectedDate);
        routineGrid.render(scrollPending);

        ArrayList<WorkItem> items = routineGrid.items();
        routinePanelTitle.setText(getString(R.string.routine_grid_title,
                WorkItem.typeLabel(workType), Dates.monthYear(workYear, workMonth)));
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

    private void styleMode(TextView view, boolean selected) {
        view.setBackgroundResource(selected
                ? R.drawable.chip_selected
                : R.drawable.chip_unselected);
        view.setTextColor(getColor(selected ? R.color.white : R.color.primary));
        view.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
