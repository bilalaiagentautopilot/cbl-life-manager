package com.cbl.lifemanager;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Locale;

/** Routine checklist drawn with the same grid the habit tracker uses. */
final class RoutineGrid implements TrackerGrid.Callbacks {
    private final Activity activity;
    private final TrackerGrid grid;
    private final LinearLayout namesColumn;
    private final ArrayList<WorkItem> items = new ArrayList<>();
    private final Runnable onChanged;

    private String type = WorkItem.DAILY;
    private int year;
    private int month;
    private String selectedDate = Dates.today();
    private ArrayList<TrackerGrid.Column> columns = new ArrayList<>();

    RoutineGrid(Activity activity, LinearLayout names, LinearLayout headerRow,
                LinearLayout rows, HorizontalScrollView scroller, Runnable onChanged) {
        this.activity = activity;
        this.namesColumn = names;
        this.onChanged = onChanged;
        this.grid = new TrackerGrid(activity, names, headerRow, rows, scroller, this);
    }

    void setType(String newType) {
        type = newType == null ? WorkItem.DAILY : newType;
    }

    void setMonth(int newYear, int newMonth) {
        year = newYear;
        month = newMonth;
    }

    void setSelectedDate(String dateKey) {
        selectedDate = dateKey == null ? Dates.today() : dateKey;
    }

    void render(boolean jumpToSelection) {
        items.clear();
        for (WorkItem item : Store.loadWorkItems(activity)) {
            if (type.equals(item.type)) {
                items.add(item);
            }
        }
        columns = buildColumns();
        grid.setColumns(columns);
        grid.setSelectedKey(selectedColumnKey());
        grid.setLineCount(items.size());
        grid.render(jumpToSelection);
    }

    int doneCount() {
        int done = 0;
        for (WorkItem item : items) {
            for (TrackerGrid.Column column : columns) {
                if (column.key != null && item.isChecked(column.key)) {
                    done++;
                }
            }
        }
        return done;
    }

    int boxCount() {
        int total = 0;
        for (WorkItem item : items) {
            for (TrackerGrid.Column column : columns) {
                if (column.key == null || !isScheduled(item, column.key)) {
                    continue;
                }
                total++;
            }
        }
        return total;
    }

    ArrayList<WorkItem> items() {
        return items;
    }

    private String selectedColumnKey() {
        if (WorkItem.MONTHLY.equals(type)) {
            return Dates.monthKey(year, month);
        }
        if (WorkItem.WEEKLY.equals(type)) {
            return Dates.weekSlotKey(selectedDate);
        }
        return selectedDate;
    }

    private ArrayList<TrackerGrid.Column> buildColumns() {
        String today = Dates.today();
        ArrayList<TrackerGrid.Column> out = new ArrayList<>();
        if (WorkItem.MONTHLY.equals(type)) {
            for (int m = 0; m < 12; m++) {
                String key = Dates.monthKey(year, m);
                out.add(new TrackerGrid.Column(key, monthLabel(m), "M" + (m + 1),
                        key.equals(today.substring(0, 7)), false));
            }
            return out;
        }
        if (WorkItem.WEEKLY.equals(type)) {
            String slotToday = Dates.weekSlotKey(today);
            for (WorkViews.WeekBox box : WorkViews.weekBoxes(year, month)) {
                out.add(new TrackerGrid.Column(box.key, box.label, box.range,
                        box.key.equals(slotToday), false));
            }
            return out;
        }
        return TrackerGrid.dayColumns(year, month);
    }

    private String monthLabel(int monthZeroBased) {
        return new SimpleDateFormat("MMM", Locale.ENGLISH).format(
                Dates.calendar(Dates.monthKey(year, monthZeroBased) + "-01").getTime());
    }

    private boolean isScheduled(WorkItem item, String columnKey) {
        return !WorkItem.DAILY.equals(type) || item.occursOn(columnKey);
    }

    @Override
    public String columnLabel(TrackerGrid.Column column) {
        if (WorkItem.MONTHLY.equals(type)) {
            return Dates.monthYear(year, Integer.parseInt(column.key.substring(5, 7)) - 1);
        }
        if (WorkItem.WEEKLY.equals(type)) {
            return column.top + " (" + column.sub + ")";
        }
        return Dates.full(column.key);
    }

    @Override
    public int stateOf(int line, TrackerGrid.Column column) {
        WorkItem item = items.get(line);
        if (!isScheduled(item, column.key)) {
            return TrackerGrid.STATE_OFF;
        }
        int mark = item.mark(column.key);
        if (mark == WorkItem.MARK_DONE) {
            return TrackerGrid.STATE_DONE;
        }
        if (mark == WorkItem.MARK_MISSED) {
            return TrackerGrid.STATE_MISSED;
        }
        return TrackerGrid.STATE_EMPTY;
    }

    @Override
    public void toggle(int line, TrackerGrid.Column column) {
        final WorkItem item = items.get(line);
        if (!isScheduled(item, column.key)) {
            return;
        }
        // Same walk the habit grid uses: blank, done, missed, blank.
        write(item, column.key, item.nextMark(column.key));
    }

    @Override
    public void toggleRow(int line) {
        WorkItem item = items.get(line);
        ArrayList<String> keys = new ArrayList<>();
        for (TrackerGrid.Column column : columns) {
            if (column.key != null && isScheduled(item, column.key)) {
                keys.add(column.key);
            }
        }
        if (keys.isEmpty()) {
            return;
        }
        boolean allDone = true;
        for (String key : keys) {
            if (item.mark(key) != WorkItem.MARK_DONE) {
                allDone = false;
                break;
            }
        }
        ArrayList<String> ids = new ArrayList<>();
        ids.add(item.id);
        applyMarks(ids, keys, allDone ? WorkItem.MARK_NONE : WorkItem.MARK_DONE);
    }

    @Override
    public void toggleColumn(TrackerGrid.Column column) {
        ArrayList<String> ids = new ArrayList<>();
        boolean allDone = true;
        for (WorkItem item : items) {
            if (!isScheduled(item, column.key)) {
                continue;
            }
            ids.add(item.id);
            if (item.mark(column.key) != WorkItem.MARK_DONE) {
                allDone = false;
            }
        }
        if (ids.isEmpty()) {
            return;
        }
        ArrayList<String> keys = new ArrayList<>();
        keys.add(column.key);
        applyMarks(ids, keys, allDone ? WorkItem.MARK_NONE : WorkItem.MARK_DONE);
    }

    /** One cell, written to storage and to the copy the grid is drawing. */
    private void write(WorkItem item, String key, int mark) {
        ArrayList<String> ids = new ArrayList<>();
        ids.add(item.id);
        ArrayList<String> keys = new ArrayList<>();
        keys.add(key);
        applyMarks(ids, keys, mark);
    }

    private void applyMarks(ArrayList<String> ids, ArrayList<String> keys, int mark) {
        ArrayList<WorkItem> all = Store.loadWorkItems(activity);
        for (WorkItem current : all) {
            if (ids.contains(current.id)) {
                for (String key : keys) {
                    current.setMark(key, mark);
                }
            }
        }
        Store.saveWorkItems(activity, all);
        for (WorkItem item : items) {
            if (ids.contains(item.id)) {
                for (String key : keys) {
                    item.setMark(key, mark);
                }
            }
        }
        grid.rebuildInPlace();
        if (onChanged != null) {
            onChanged.run();
        }
    }

    @Override
    public View nameCell(final int line) {
        final WorkItem item = items.get(line);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, grid.rowHeight()));

        TextView serial = new TextView(activity);
        serial.setLayoutParams(new LinearLayout.LayoutParams(dp(14),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        serial.setGravity(Gravity.CENTER);
        serial.setText(String.valueOf(line + 1));
        serial.setTextColor(activity.getColor(R.color.primary));
        serial.setTextSize(11f);
        serial.setTypeface(null, Typeface.BOLD);
        row.addView(serial);

        TextView name = new TextView(activity);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        name.setLayoutParams(nameParams);
        name.setText(item.text);
        name.setTextColor(activity.getColor(R.color.text));
        name.setTextSize(12f);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setContentDescription("Edit " + item.text);
        View.OnClickListener editWork = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.work(activity, type, item, selectedDate, onChanged);
            }
        };
        row.setClickable(true);
        row.setOnClickListener(editWork);
        row.addView(name);

        TextView delete = new TextView(activity);
        delete.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        delete.setGravity(Gravity.CENTER);
        delete.setText("\u00d7");
        delete.setTextColor(activity.getColor(R.color.text_tertiary));
        delete.setTextSize(15f);
        delete.setContentDescription("Delete " + item.text);
        delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete(item, line);
            }
        });
        row.addView(delete);
        return row;
    }

    private void confirmDelete(final WorkItem item, final int position) {
        Dialogs.confirm(activity, "Delete routine", item.text,
                activity.getString(R.string.delete), new Runnable() {
                    @Override
                    public void run() {
                        ArrayList<WorkItem> all = Store.loadWorkItems(activity);
                        for (int i = all.size() - 1; i >= 0; i--) {
                            if (all.get(i).id.equals(item.id)) {
                                all.remove(i);
                            }
                        }
                        Store.saveWorkItems(activity, all);
                        render(false);
                        if (onChanged != null) {
                            onChanged.run();
                        }
                        UndoBar.show(activity, "Routine deleted", new Runnable() {
                            @Override
                            public void run() {
                                ArrayList<WorkItem> current = Store.loadWorkItems(activity);
                                int at = Math.min(position, current.size());
                                current.add(at, item);
                                Store.saveWorkItems(activity, current);
                                render(false);
                                if (onChanged != null) {
                                    onChanged.run();
                                }
                            }
                        });
                    }
                });
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
