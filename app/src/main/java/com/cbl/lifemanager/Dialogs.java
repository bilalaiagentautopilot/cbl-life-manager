package com.cbl.lifemanager;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;

final class Dialogs {
    private static final int REQ_TASK_NOTIFICATION = 411;

    interface After {
        void run();
    }

    private interface SaveListener {
        boolean onSave();
    }

    private interface DatePicked {
        void onDate(String key);
    }

    private Dialogs() {
    }

    static void confirm(final Activity activity, String title, String message,
                        String positive, final Runnable action) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(positive, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        action.run();
                    }
                })
                .show();
    }

    static void task(final Activity activity, String category, final Runnable after) {
        task(activity, category, null, after);
    }

    static void task(final Activity activity, String category, final Task existing,
                     final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_task, null, false);
        final EditText input = view.findViewById(R.id.dialogInput);
        final TextView dateView = view.findViewById(R.id.dialogDate);
        final TextView clearDate = view.findViewById(R.id.dialogClearDate);
        final EditText timeInput = view.findViewById(R.id.dialogTaskTime);
        final TextView categoryView = view.findViewById(R.id.dialogCategory);
        final ImageView categoryIcon = view.findViewById(R.id.dialogCategoryIcon);
        final TextView high = view.findViewById(R.id.priorityHigh);
        final TextView medium = view.findViewById(R.id.priorityMedium);
        final TextView low = view.findViewById(R.id.priorityLow);
        final TextView none = view.findViewById(R.id.priorityNone);
        final TextView repeatNone = view.findViewById(R.id.repeatNone);
        final TextView repeatDaily = view.findViewById(R.id.repeatDaily);
        final TextView repeatWeekly = view.findViewById(R.id.repeatWeekly);
        final TextView repeatMonthly = view.findViewById(R.id.repeatMonthly);
        final TextView repeatYearly = view.findViewById(R.id.repeatYearly);

        final ArrayList<Category> categories = Store.loadCategories(activity);
        if (categories.isEmpty()) {
            categories.add(new Category(Categories.HOME, Categories.defaultColor(0),
                    Categories.defaultIcon(0)));
        }
        final String[] chosenCategory = {existing != null ? existing.category : category};
        boolean found = false;
        for (Category item : categories) {
            if (item.name.equals(chosenCategory[0])) {
                found = true;
                break;
            }
        }
        if (!found) {
            chosenCategory[0] = categories.get(0).name;
        }
        final String[] chosenPriority = {existing != null ? existing.priority : ""};
        final String[] chosenDate = {existing != null ? existing.date : ""};
        final String[] chosenRepeat = {existing != null ? existing.repeat : Task.REPEAT_NONE};

        if (existing != null) {
            input.setText(existing.text);
            input.setSelection(input.getText().length());
            timeInput.setText(existing.time);
        }
        bindCategory(activity, categoryView, categoryIcon, categories, chosenCategory[0]);
        refreshDateLabel(activity, dateView, clearDate, chosenDate[0]);
        applyPriorityChips(activity, high, medium, low, none, chosenPriority[0]);
        applyRepeatChips(activity, repeatNone, repeatDaily, repeatWeekly, repeatMonthly,
                repeatYearly, chosenRepeat[0]);

        view.findViewById(R.id.dialogCategoryRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String[] names = new String[categories.size()];
                int checked = 0;
                for (int i = 0; i < categories.size(); i++) {
                    names[i] = categories.get(i).name;
                    if (names[i].equals(chosenCategory[0])) {
                        checked = i;
                    }
                }
                new AlertDialog.Builder(activity)
                        .setTitle(R.string.dialog_choose_category)
                        .setSingleChoiceItems(names, checked, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                chosenCategory[0] = names[which];
                                bindCategory(activity, categoryView, categoryIcon,
                                        categories, chosenCategory[0]);
                                dialog.dismiss();
                            }
                        })
                        .show();
            }
        });

        dateView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate(activity, chosenDate[0], new DatePicked() {
                    @Override
                    public void onDate(String key) {
                        chosenDate[0] = key;
                        refreshDateLabel(activity, dateView, clearDate, chosenDate[0]);
                    }
                });
            }
        });
        clearDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chosenDate[0] = "";
                refreshDateLabel(activity, dateView, clearDate, chosenDate[0]);
            }
        });

        View.OnClickListener priorityClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (v.getId() == R.id.priorityHigh) {
                    chosenPriority[0] = Task.PRIORITY_HIGH;
                } else if (v.getId() == R.id.priorityMedium) {
                    chosenPriority[0] = Task.PRIORITY_MEDIUM;
                } else if (v.getId() == R.id.priorityLow) {
                    chosenPriority[0] = Task.PRIORITY_LOW;
                } else {
                    chosenPriority[0] = "";
                }
                applyPriorityChips(activity, high, medium, low, none, chosenPriority[0]);
            }
        };
        high.setOnClickListener(priorityClick);
        medium.setOnClickListener(priorityClick);
        low.setOnClickListener(priorityClick);
        none.setOnClickListener(priorityClick);

        View.OnClickListener repeatClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (v.getId() == R.id.repeatDaily) {
                    chosenRepeat[0] = Task.REPEAT_DAILY;
                } else if (v.getId() == R.id.repeatWeekly) {
                    chosenRepeat[0] = Task.REPEAT_WEEKLY;
                } else if (v.getId() == R.id.repeatMonthly) {
                    chosenRepeat[0] = Task.REPEAT_MONTHLY;
                } else if (v.getId() == R.id.repeatYearly) {
                    chosenRepeat[0] = Task.REPEAT_YEARLY;
                } else {
                    chosenRepeat[0] = Task.REPEAT_NONE;
                }
                applyRepeatChips(activity, repeatNone, repeatDaily, repeatWeekly, repeatMonthly,
                        repeatYearly, chosenRepeat[0]);
            }
        };
        repeatNone.setOnClickListener(repeatClick);
        repeatDaily.setOnClickListener(repeatClick);
        repeatWeekly.setOnClickListener(repeatClick);
        repeatMonthly.setOnClickListener(repeatClick);
        repeatYearly.setOnClickListener(repeatClick);

        final TextView reminderView = view.findViewById(R.id.dialogReminder);
        final int[] chosenReminder = {existing != null ? existing.reminderMinutes : -1};
        refreshReminderLabel(activity, reminderView, chosenReminder[0]);
        view.findViewById(R.id.dialogReminderRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTaskReminder(activity, reminderView, chosenReminder);
            }
        });

        String title = existing == null ? "Add task" : "Edit task";
        String positive = existing == null ? "Add" : "Save";

        showValidated(activity, view, title, positive, input, new SaveListener() {
            @Override
            public boolean onSave() {
                String text = input.getText().toString().trim();
                if (TextUtils.isEmpty(text)) {
                    input.setError(activity.getString(R.string.need_task));
                    return false;
                }
                String time = timeInput.getText().toString().trim();
                int minutes = chosenReminder[0];
                Task saved = null;
                ArrayList<Task> tasks = Store.loadTasks(activity);
                if (existing == null) {
                    saved = new Task(Store.newId(), text, chosenCategory[0],
                            chosenDate[0], false, time, chosenPriority[0], chosenRepeat[0]);
                    saved.reminderMinutes = minutes;
                    tasks.add(0, saved);
                } else {
                    for (Task task : tasks) {
                        if (task.id.equals(existing.id)) {
                            task.text = text;
                            task.category = chosenCategory[0];
                            task.date = chosenDate[0];
                            task.time = time;
                            task.priority = chosenPriority[0];
                            task.repeat = chosenRepeat[0];
                            task.reminderMinutes = minutes;
                            saved = task;
                        }
                    }
                }
                // A reminder that cannot ring is a silent lie, so the dialog stays open.
                if (saved != null && minutes >= 0) {
                    long ringAt = saved.reminderAt();
                    if (ringAt <= 0) {
                        Toast.makeText(activity, R.string.event_editor_reminder_needs_time,
                                Toast.LENGTH_LONG).show();
                        return false;
                    }
                    if (ringAt <= System.currentTimeMillis()) {
                        Toast.makeText(activity, R.string.task_reminder_passed,
                                Toast.LENGTH_LONG).show();
                        return false;
                    }
                }
                if (existing != null) {
                    Reminders.cancelTask(activity, existing);
                }
                Store.saveTasks(activity, tasks);
                if (saved != null && minutes >= 0) {
                    Reminders.ensureChannels(activity);
                    Reminders.scheduleTask(activity, saved);
                }
                after.run();
                return true;
            }
        });
    }

    private static final int[] REMINDER_OFFSETS = {-1, 0, 10, 60, 1440};
    private static final int[] REMINDER_LABELS = {
            R.string.event_editor_reminder_off,
            R.string.event_editor_reminder_at,
            R.string.event_editor_reminder_10,
            R.string.event_editor_reminder_60,
            R.string.event_editor_reminder_1440};

    /**
     * The choice is always accepted here: refusing it inside the list would leave the radio
     * button marked while nothing was stored. Saving is what checks the time.
     */
    private static void pickTaskReminder(final Activity activity, final TextView label,
                                         final int[] chosen) {
        String[] names = new String[REMINDER_LABELS.length];
        int checked = 0;
        for (int i = 0; i < REMINDER_LABELS.length; i++) {
            names[i] = activity.getString(REMINDER_LABELS[i]);
            if (REMINDER_OFFSETS[i] == chosen[0]) {
                checked = i;
            }
        }
        new AlertDialog.Builder(activity)
                .setTitle(R.string.dialog_reminder)
                .setSingleChoiceItems(names, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int offset = REMINDER_OFFSETS[which];
                        chosen[0] = offset;
                        refreshReminderLabel(activity, label, offset);
                        askNotificationPermission(activity);
                        dialog.dismiss();
                    }
                })
                .show();
    }

    private static void refreshReminderLabel(Activity activity, TextView label, int minutes) {
        if (minutes < 0) {
            label.setText(R.string.task_reminder_none);
            label.setTextColor(activity.getColor(R.color.text_secondary));
            return;
        }
        for (int i = 0; i < REMINDER_OFFSETS.length; i++) {
            if (REMINDER_OFFSETS[i] == minutes) {
                label.setText(REMINDER_LABELS[i]);
                break;
            }
        }
        label.setTextColor(activity.getColor(R.color.primary));
    }

    /**
     * Android 13 hides notifications until the user agrees, so the prompt is raised the
     * moment a reminder is actually asked for instead of at every save.
     */
    private static void askNotificationPermission(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_TASK_NOTIFICATION);
        }
    }

    static void work(final Activity activity, final String type, final WorkItem existing,
                     final Runnable after) {
        work(activity, type, existing, Dates.today(), after);
    }

    static void work(final Activity activity, final String type, final WorkItem existing,
                     final String contextDate, final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_input, null, false);
        final EditText input = view.findViewById(R.id.dialogInput);
        if (existing != null) {
            input.setText(existing.text);
            input.setSelection(input.getText().length());
        }
        final LinearLayout daysSection = view.findViewById(R.id.dialogDaysSection);
        final LinearLayout daysRow = view.findViewById(R.id.dialogDaysRow);
        final boolean daily = WorkItem.DAILY.equals(type);
        final int[] chosenDays = {existing != null ? existing.days : 0};
        if (!daily) {
            daysSection.setVisibility(View.GONE);
        } else {
            daysSection.setVisibility(View.VISIBLE);
            if (chosenDays[0] <= 0) {
                chosenDays[0] = 1 << WorkItem.dayIndex(
                        TextUtils.isEmpty(contextDate) ? Dates.today() : contextDate);
            }
            buildDayChips(activity, daysRow, chosenDays);
        }

        String bucket = WorkItem.typeLabel(type);
        String title = existing == null ? "Add " + bucket.toLowerCase()
                : "Edit " + bucket.toLowerCase();
        String positive = existing == null ? "Add" : "Save";

        showValidated(activity, view, title, positive, input, new SaveListener() {
            @Override
            public boolean onSave() {
                String text = input.getText().toString().trim();
                if (TextUtils.isEmpty(text)) {
                    input.setError(activity.getString(R.string.need_routine));
                    return false;
                }
                if (daily && chosenDays[0] == 0) {
                    Toast.makeText(activity, R.string.routine_pick_day,
                            Toast.LENGTH_SHORT).show();
                    return false;
                }
                ArrayList<WorkItem> items = Store.loadWorkItems(activity);
                if (existing == null) {
                    items.add(0, new WorkItem(Store.newId(), text, type,
                            null, daily ? chosenDays[0] : WorkItem.ALL_DAYS));
                } else {
                    for (WorkItem item : items) {
                        if (item.id.equals(existing.id)) {
                            item.text = text;
                            if (daily) {
                                item.days = chosenDays[0];
                            }
                        }
                    }
                }
                Store.saveWorkItems(activity, items);
                after.run();
                return true;
            }
        });
    }

    private static void buildDayChips(final Activity activity, LinearLayout row,
                                      final int[] chosenDays) {
        row.removeAllViews();
        final TextView[] dayViews = new TextView[7];
        final TextView allView = dayChip(activity, "All days");
        row.addView(allView);
        for (int i = 0; i < 7; i++) {
            final int day = i;
            TextView chip = dayChip(activity, WorkItem.DAY_NAMES[i]);
            dayViews[i] = chip;
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if ((chosenDays[0] & (1 << day)) != 0) {
                        chosenDays[0] &= ~(1 << day);
                    } else {
                        chosenDays[0] |= 1 << day;
                    }
                    styleDayChips(activity, allView, dayViews, chosenDays[0]);
                }
            });
            row.addView(chip);
        }
        allView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chosenDays[0] = WorkItem.ALL_DAYS;
                styleDayChips(activity, allView, dayViews, chosenDays[0]);
            }
        });
        styleDayChips(activity, allView, dayViews, chosenDays[0]);
    }

    private static TextView dayChip(Activity activity, String text) {
        TextView chip = new TextView(activity);
        chip.setText(text);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setTextSize(12f);
        chip.setPadding(dp(activity, 10), 0, dp(activity, 10), 0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(activity, 32));
        params.rightMargin = dp(activity, 5);
        chip.setLayoutParams(params);
        chip.setClickable(true);
        chip.setFocusable(true);
        return chip;
    }

    private static void styleDayChips(Activity activity, TextView allView,
                                      TextView[] dayViews, int days) {
        boolean all = days == WorkItem.ALL_DAYS;
        styleChip(activity, allView, all);
        for (int i = 0; i < dayViews.length; i++) {
            styleChip(activity, dayViews[i], (days & (1 << i)) != 0);
        }
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    static void note(final Activity activity, final Note existing, final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_note, null, false);
        final EditText input = view.findViewById(R.id.dialogInput);
        input.setHint(R.string.dialog_note_hint);
        if (existing != null) {
            input.setText(existing.text);
            input.setSelection(input.getText().length());
        }
        String title = existing == null ? "Add note" : "Edit note";
        String positive = existing == null ? "Add" : "Save";

        showValidated(activity, view, title, positive, input, new SaveListener() {
            @Override
            public boolean onSave() {
                String text = input.getText().toString().trim();
                if (TextUtils.isEmpty(text)) {
                    input.setError(activity.getString(R.string.need_note));
                    return false;
                }
                ArrayList<Note> notes = Store.loadNotes(activity);
                long now = System.currentTimeMillis();
                if (existing == null) {
                    notes.add(0, new Note(Store.newId(), text, now, now, false));
                } else {
                    for (Note note : notes) {
                        if (note.id.equals(existing.id)) {
                            note.text = text;
                            note.updatedAt = now;
                        }
                    }
                }
                Store.saveNotes(activity, notes);
                after.run();
                return true;
            }
        });
    }

    static void goal(final Activity activity, final String bucket, final Goal existing,
                     final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_input, null, false);
        final EditText input = view.findViewById(R.id.dialogInput);
        input.setHint(R.string.dialog_goal_hint);
        if (existing != null) {
            input.setText(existing.text);
            input.setSelection(input.getText().length());
        }
        String title;
        if (existing != null) {
            title = "Edit goal";
        } else if ("lifetime".equals(bucket)) {
            title = "Add lifetime goal";
        } else {
            title = "Add goal";
        }
        String positive = existing == null ? "Add" : "Save";

        showValidated(activity, view, title, positive, input, new SaveListener() {
            @Override
            public boolean onSave() {
                String text = input.getText().toString().trim();
                if (TextUtils.isEmpty(text)) {
                    input.setError(activity.getString(R.string.need_goal));
                    return false;
                }
                ArrayList<Goal> goals = Store.loadGoals(activity, bucket);
                if (existing == null) {
                    goals.add(0, new Goal(Store.newId(), text, false));
                } else {
                    for (Goal goal : goals) {
                        if (goal.id.equals(existing.id)) {
                            goal.text = text;
                        }
                    }
                }
                Store.saveGoals(activity, bucket, goals);
                after.run();
                return true;
            }
        });
    }

    static void habit(final Activity activity, final Habit existing, final Runnable after) {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_input, null, false);
        final EditText input = view.findViewById(R.id.dialogInput);
        input.setHint(R.string.dialog_habit_hint);
        if (existing != null) {
            input.setText(existing.name);
            input.setSelection(input.getText().length());
        }
        String title = existing == null ? "Add habit" : "Edit habit";
        String positive = existing == null ? "Add" : "Save";

        showValidated(activity, view, title, positive, input, new SaveListener() {
            @Override
            public boolean onSave() {
                String text = input.getText().toString().trim();
                if (TextUtils.isEmpty(text)) {
                    input.setError(activity.getString(R.string.need_habit));
                    return false;
                }
                ArrayList<Habit> habits = Store.loadHabits(activity);
                if (existing == null) {
                    habits.add(new Habit(Store.newId(), text));
                } else {
                    for (Habit habit : habits) {
                        if (habit.id.equals(existing.id)) {
                            habit.name = text;
                        }
                    }
                }
                Store.saveHabits(activity, habits);
                after.run();
                return true;
            }
        });
    }

    private static void bindCategory(Activity activity, TextView categoryView,
                                     ImageView categoryIcon, ArrayList<Category> categories,
                                     String name) {
        Category selected = categories.get(0);
        for (Category item : categories) {
            if (item.name.equals(name)) {
                selected = item;
                break;
            }
        }
        categoryView.setText(selected.name);
        int color = Categories.colorInt(selected.color, activity.getColor(R.color.primary));
        categoryView.setTextColor(color);
        categoryIcon.setImageResource(Categories.iconRes(selected.icon));
        categoryIcon.setColorFilter(color);
    }

    private static void applyPriorityChips(Activity activity, TextView high, TextView medium,
                                           TextView low, TextView none, String priority) {
        styleChip(activity, high, Task.PRIORITY_HIGH.equals(priority));
        styleChip(activity, medium, Task.PRIORITY_MEDIUM.equals(priority));
        styleChip(activity, low, Task.PRIORITY_LOW.equals(priority));
        styleChip(activity, none, priority == null || priority.isEmpty());
    }

    private static void applyRepeatChips(Activity activity, TextView none, TextView daily,
                                         TextView weekly, TextView monthly, TextView yearly,
                                         String repeat) {
        styleChip(activity, none, Task.REPEAT_NONE.equals(repeat));
        styleChip(activity, daily, Task.REPEAT_DAILY.equals(repeat));
        styleChip(activity, weekly, Task.REPEAT_WEEKLY.equals(repeat));
        styleChip(activity, monthly, Task.REPEAT_MONTHLY.equals(repeat));
        styleChip(activity, yearly, Task.REPEAT_YEARLY.equals(repeat));
    }

    private static void styleChip(Activity activity, TextView chip, boolean selected) {
        chip.setBackgroundResource(selected
                ? R.drawable.chip_selected
                : R.drawable.chip_unselected);
        chip.setTextColor(activity.getColor(selected ? R.color.on_primary : R.color.primary));
        chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private static void refreshDateLabel(Activity activity, TextView dateView, TextView clearDate,
                                         String key) {
        if (key == null || key.isEmpty()) {
            dateView.setText(R.string.dialog_no_date);
            dateView.setTextColor(activity.getColor(R.color.text_secondary));
            clearDate.setVisibility(View.GONE);
        } else {
            dateView.setText(Dates.medium(key));
            dateView.setTextColor(activity.getColor(R.color.text));
            clearDate.setVisibility(View.VISIBLE);
        }
    }

    private static void pickDate(Activity activity, String current, final DatePicked callback) {
        final Calendar currentCal = Dates.calendar(current);
        DatePickerDialog picker = new DatePickerDialog(activity,
                new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        Calendar chosen = Calendar.getInstance();
                        chosen.set(year, month, dayOfMonth, 12, 0, 0);
                        chosen.set(Calendar.MILLISECOND, 0);
                        callback.onDate(Dates.key(chosen.getTime()));
                    }
                },
                currentCal.get(Calendar.YEAR),
                currentCal.get(Calendar.MONTH),
                currentCal.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private static void showValidated(final Activity activity, View view, String title,
                                      String positive, final EditText focusInput,
                                      final SaveListener saveListener) {
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(positive, null)
                .create();

        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                if (saveListener.onSave()) {
                                    dialog.dismiss();
                                }
                            }
                        });
            }
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        focusInput.requestFocus();
    }
}
