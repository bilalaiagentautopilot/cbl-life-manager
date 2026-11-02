package com.cbl.lifemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;

public class RoutineSettingsActivity extends Activity {
    public static final String EXTRA_DAY = "extra_day";

    private LinearLayout dayTabs;
    private LinearLayout routineList;
    private TextView routineDayTitle;
    private TextView routineDayCount;
    private TextView routineEmpty;

    private int selectedDay;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_routine_settings);

        dayTabs = findViewById(R.id.dayTabs);
        routineList = findViewById(R.id.routineList);
        routineDayTitle = findViewById(R.id.routineDayTitle);
        routineDayCount = findViewById(R.id.routineDayCount);
        routineEmpty = findViewById(R.id.routineEmpty);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.routine_title);
        subtitle.setText(R.string.routine_subtitle);

        selectedDay = getIntent().getIntExtra(EXTRA_DAY, WorkItem.dayIndex(Dates.today()));
        if (selectedDay < 0 || selectedDay > 6) {
            selectedDay = WorkItem.dayIndex(Dates.today());
        }

        Nav.setup(this, Nav.TAB_TASKS);
        Nav.setupProfile(this);

        findViewById(R.id.addDayRoutineButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.work(RoutineSettingsActivity.this, WorkItem.DAILY, null,
                        dateForDay(selectedDay), refreshAfter());
            }
        });
        findViewById(R.id.copyDayButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyDay();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private Runnable refreshAfter() {
        return new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        };
    }

    private void refresh() {
        buildDayTabs();
        buildList();
    }

    private void buildDayTabs() {
        dayTabs.removeAllViews();
        ArrayList<WorkItem> items = Store.loadWorkItems(this);
        for (int i = 0; i < 7; i++) {
            final int day = i;
            int count = 0;
            for (WorkItem item : items) {
                if (WorkItem.DAILY.equals(item.type) && item.hasDay(i)) {
                    count++;
                }
            }

            TextView tab = new TextView(this);
            tab.setText(WorkItem.DAY_NAMES[i]);
            tab.setGravity(Gravity.CENTER);
            tab.setTextSize(12f);
            tab.setPadding(dp(14), 0, dp(14), 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(44));
            params.rightMargin = dp(6);
            tab.setLayoutParams(params);
            boolean selected = i == selectedDay;
            tab.setBackgroundResource(selected
                    ? R.drawable.chip_selected
                    : R.drawable.chip_unselected);
            tab.setTextColor(getColor(selected ? R.color.on_primary : R.color.primary));
            tab.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
            tab.setClickable(true);
            tab.setFocusable(true);
            tab.setContentDescription(WorkItem.dayFullName(i) + ", " + count + " routines");
            tab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedDay = day;
                    refresh();
                }
            });
            dayTabs.addView(tab);
        }
    }

    private void buildList() {
        ArrayList<WorkItem> all = Store.loadWorkItems(this);
        ArrayList<WorkItem> dayItems = new ArrayList<>();
        for (WorkItem item : all) {
            if (WorkItem.DAILY.equals(item.type) && item.hasDay(selectedDay)) {
                dayItems.add(item);
            }
        }

        routineDayTitle.setText(getString(R.string.routine_day_title,
                WorkItem.dayFullName(selectedDay)));
        routineDayCount.setText(getString(R.string.routine_day_count, dayItems.size()));
        boolean empty = dayItems.isEmpty();
        routineEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        routineEmpty.setText(getString(R.string.routine_empty_day,
                WorkItem.dayFullName(selectedDay)));

        routineList.removeAllViews();
        for (int i = 0; i < dayItems.size(); i++) {
            routineList.addView(dayRow(dayItems.get(i), i, dayItems.size()));
        }
    }

    private View dayRow(final WorkItem item, final int index, final int count) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.row_card_bg);
        row.setPadding(dp(10), dp(9), dp(6), dp(9));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(8);
        row.setLayoutParams(params);

        TextView number = new TextView(this);
        number.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
        number.setGravity(Gravity.CENTER);
        number.setBackgroundResource(R.drawable.badge_bg);
        number.setText(String.valueOf(index + 1));
        number.setTextColor(getColor(R.color.primary));
        number.setTextSize(11f);
        number.setTypeface(null, Typeface.BOLD);
        row.addView(number);

        LinearLayout textWrap = new LinearLayout(this);
        textWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wrapParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        wrapParams.leftMargin = dp(9);
        textWrap.setLayoutParams(wrapParams);

        TextView text = new TextView(this);
        text.setText(item.text);
        text.setTextColor(getColor(R.color.text));
        text.setTextSize(13f);
        text.setMaxLines(3);
        text.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.work(RoutineSettingsActivity.this, WorkItem.DAILY, item,
                        dateForDay(selectedDay), refreshAfter());
            }
        });
        textWrap.addView(text);

        TextView meta = new TextView(this);
        meta.setText(getString(R.string.routine_repeats_on, item.daysLabel()));
        meta.setTextColor(getColor(R.color.primary));
        meta.setTextSize(11f);
        meta.setPadding(0, dp(2), 0, 0);
        textWrap.addView(meta);
        row.addView(textWrap);

        TextView up = control("\u2191", count > 1 && index > 0);
        up.setContentDescription(getString(R.string.routine_move_up));
        up.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                move(item, -1);
            }
        });
        row.addView(up);

        TextView down = control("\u2193", count > 1 && index < count - 1);
        down.setContentDescription(getString(R.string.routine_move_down));
        down.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                move(item, 1);
            }
        });
        row.addView(down);

        TextView delete = control("\u00d7", true);
        delete.setTextSize(18f);
        delete.setContentDescription(getString(R.string.delete));
        delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete(item);
            }
        });
        row.addView(delete);
        return row;
    }

    private TextView control(String label, boolean enabled) {
        TextView view = new TextView(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(44)));
        view.setGravity(Gravity.CENTER);
        view.setText(label);
        view.setTextColor(getColor(enabled ? R.color.primary : R.color.text_tertiary));
        view.setTextSize(15f);
        view.setEnabled(enabled);
        view.setClickable(true);
        view.setFocusable(true);
        if (!enabled) {
            view.setAlpha(0.35f);
        }
        return view;
    }

    private void move(WorkItem item, int direction) {
        ArrayList<WorkItem> all = Store.loadWorkItems(this);
        ArrayList<WorkItem> visible = new ArrayList<>();
        for (WorkItem current : all) {
            if (WorkItem.DAILY.equals(current.type) && current.hasDay(selectedDay)) {
                visible.add(current);
            }
        }
        int shownIndex = -1;
        for (int i = 0; i < visible.size(); i++) {
            if (visible.get(i).id.equals(item.id)) {
                shownIndex = i;
                break;
            }
        }
        int targetShown = shownIndex + direction;
        if (shownIndex < 0 || targetShown < 0 || targetShown >= visible.size()) {
            return;
        }
        WorkItem other = visible.get(targetShown);
        int a = -1;
        int b = -1;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(item.id)) {
                a = i;
            }
            if (all.get(i).id.equals(other.id)) {
                b = i;
            }
        }
        if (a < 0 || b < 0) {
            return;
        }
        all.set(a, other);
        all.set(b, item);
        Store.saveWorkItems(this, all);
        refresh();
    }

    private void confirmDelete(final WorkItem item) {
        Dialogs.confirm(this, getString(R.string.routine_delete), item.text,
                getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        ArrayList<WorkItem> all = Store.loadWorkItems(RoutineSettingsActivity.this);
                        final int position = indexOf(all, item.id);
                        for (int i = all.size() - 1; i >= 0; i--) {
                            if (all.get(i).id.equals(item.id)) {
                                all.remove(i);
                            }
                        }
                        Store.saveWorkItems(RoutineSettingsActivity.this, all);
                        refresh();
                        UndoBar.show(RoutineSettingsActivity.this, "Routine deleted",
                                new Runnable() {
                                    @Override
                                    public void run() {
                                        ArrayList<WorkItem> current = Store.loadWorkItems(
                                                RoutineSettingsActivity.this);
                                        int at = position < 0 ? 0
                                                : Math.min(position, current.size());
                                        current.add(at, item);
                                        Store.saveWorkItems(RoutineSettingsActivity.this, current);
                                        refresh();
                                    }
                                });
                    }
                });
    }

    private int indexOf(ArrayList<WorkItem> items, String id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void copyDay() {
        final int source = selectedDay;
        ArrayList<WorkItem> all = Store.loadWorkItems(this);
        int visible = 0;
        for (WorkItem item : all) {
            if (WorkItem.DAILY.equals(item.type) && item.hasDay(source)) {
                visible++;
            }
        }
        if (visible == 0) {
            Toast.makeText(this, R.string.routine_nothing_to_copy, Toast.LENGTH_SHORT).show();
            return;
        }

        final ArrayList<Integer> targets = new ArrayList<>();
        final ArrayList<String> labels = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            if (i == source) {
                continue;
            }
            targets.add(i);
            labels.add(WorkItem.DAY_FULL_NAMES[i]);
        }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.routine_copy_to, WorkItem.DAY_NAMES[source]))
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        copyTo(source, targets.get(which));
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void copyTo(int source, int target) {
        ArrayList<WorkItem> all = Store.loadWorkItems(this);
        ArrayList<WorkItem> copies = new ArrayList<>();
        for (WorkItem item : all) {
            if (!WorkItem.DAILY.equals(item.type) || !item.hasDay(source)
                    || item.hasDay(target)) {
                continue;
            }
            copies.add(new WorkItem(Store.newId(), item.text, WorkItem.DAILY,
                    new HashMap<String, Boolean>(), 1 << target));
        }
        if (copies.isEmpty()) {
            Toast.makeText(this, R.string.routine_nothing_to_copy, Toast.LENGTH_SHORT).show();
            return;
        }
        all.addAll(0, copies);
        Store.saveWorkItems(this, all);
        selectedDay = target;
        refresh();
        Toast.makeText(this, getString(R.string.routine_copied,
                WorkItem.DAY_NAMES[source], WorkItem.DAY_NAMES[target]),
                Toast.LENGTH_SHORT).show();
    }

    private String dateForDay(int dayIndex) {
        Calendar date = Calendar.getInstance();
        int delta = dayIndex - WorkItem.dayIndex(Dates.today());
        date.add(Calendar.DAY_OF_MONTH, delta);
        return Dates.key(date.getTime());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
