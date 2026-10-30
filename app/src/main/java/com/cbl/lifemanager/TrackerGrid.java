package com.cbl.lifemanager;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Month grid with the name column frozen on the left and real calendar weeks
 * scrolling horizontally. Columns are chunked into rows of seven starting at
 * day 1, so every cell keeps the weekday its date really falls on.
 */
final class TrackerGrid {
    static final int STATE_EMPTY = 0;
    static final int STATE_DONE = 1;
    static final int STATE_MISSED = 2;
    static final int STATE_OFF = 3;

    private static final int ROW_HEIGHT_DP = 46;
    private static final int HEADER_HEIGHT_DP = 46;
    private static final int NAME_COLUMN_DP = 88;

    static final class Column {
        final String key;
        final String top;
        final String sub;
        final boolean today;
        final boolean weekend;

        Column(String key, String top, String sub, boolean today, boolean weekend) {
            this.key = key;
            this.top = top;
            this.sub = sub;
            this.today = today;
            this.weekend = weekend;
        }
    }

    interface Callbacks {
        int stateOf(int line, Column column);

        void toggle(int line, Column column);

        /** Long-press on a name cell: fill or clear the whole row. */
        default void toggleRow(int line) {
        }

        /** Long-press on a day header: fill or clear the whole column. */
        default void toggleColumn(Column column) {
        }

        View nameCell(int line);

        /** Spoken by TalkBack on the column header; only day keys are real dates. */
        default String columnLabel(Column column) {
            return Dates.full(column.key);
        }
    }

    private final Activity activity;
    private final LinearLayout names;
    private final LinearLayout headerRow;
    private final LinearLayout rows;
    private final HorizontalScrollView scroller;
    private final Callbacks callbacks;
    private final ArrayList<Column> columns = new ArrayList<>();
    private final int dayWidth;

    private int lineCount;
    private String selectedKey = "";

    TrackerGrid(Activity activity, LinearLayout names, LinearLayout headerRow,
                LinearLayout rows, HorizontalScrollView scroller, Callbacks callbacks) {
        this.activity = activity;
        this.dayWidth = computeDayWidth();
        this.names = names;
        this.headerRow = headerRow;
        this.rows = rows;
        this.scroller = scroller;
        this.callbacks = callbacks;
    }

    /** One column per day of the month, padded so the last row stays aligned. */
    static ArrayList<Column> dayColumns(int year, int month) {
        ArrayList<Column> out = new ArrayList<>();
        String today = Dates.today();
        int days = Dates.daysInMonth(year, month);
        for (int day = 1; day <= days; day++) {
            Calendar date = Calendar.getInstance();
            date.set(year, month, day, 12, 0, 0);
            date.set(Calendar.MILLISECOND, 0);
            int dow = date.get(Calendar.DAY_OF_WEEK);
            out.add(new Column(Dates.key(date.getTime()), String.valueOf(day),
                    Dates.weekdayShort(dow), today.equals(Dates.key(date.getTime())),
                    dow == Calendar.SATURDAY || dow == Calendar.SUNDAY));
        }
        pad(out);
        return out;
    }

    static Column blankColumn() {
        return new Column(null, null, null, false, false);
    }

    private static void pad(ArrayList<Column> columns) {
        int pad = (7 - (columns.size() % 7)) % 7;
        for (int i = 0; i < pad; i++) {
            columns.add(blankColumn());
        }
    }

    void setColumns(List<Column> newColumns) {
        columns.clear();
        columns.addAll(newColumns);
        pad(columns);
    }

    void setSelectedKey(String key) {
        selectedKey = key == null ? "" : key;
    }

    void setLineCount(int count) {
        lineCount = count;
    }

    /** The rendered columns without the alignment spacers. */
    ArrayList<Column> realColumns() {
        ArrayList<Column> out = new ArrayList<>();
        for (Column column : columns) {
            if (column.key != null) {
                out.add(column);
            }
        }
        return out;
    }

    int nameColumnWidth() {
        return dp(NAME_COLUMN_DP);
    }

    int headerHeight() {
        return dp(HEADER_HEIGHT_DP);
    }

    int rowHeight() {
        return dp(ROW_HEIGHT_DP);
    }

    void render(boolean jumpToSelection) {
        buildHeader();
        buildRows();
        if (jumpToSelection) {
            final int target = selectionScrollX();
            scroller.post(new Runnable() {
                @Override
                public void run() {
                    scroller.scrollTo(target, 0);
                }
            });
        }
    }

    /** Reload without losing the place the user scrolled to. */
    void rebuildInPlace() {
        final int scrollX = scroller.getScrollX();
        buildHeader();
        buildRows();
        scroller.post(new Runnable() {
            @Override
            public void run() {
                scroller.scrollTo(scrollX, 0);
            }
        });
    }

    private int selectionScrollX() {
        int index = 0;
        for (int i = 0; i < columns.size(); i++) {
            Column column = columns.get(i);
            if (column.key == null) {
                continue;
            }
            if (!selectedKey.isEmpty() ? selectedKey.equals(column.key) : column.today) {
                index = i;
                break;
            }
        }
        return (index / 7) * 7 * dayWidth;
    }

    private void buildHeader() {
        headerRow.removeAllViews();
        for (Column column : columns) {
            if (column.key == null) {
                headerRow.addView(spacer(dp(HEADER_HEIGHT_DP)));
                continue;
            }
            headerRow.addView(buildCell(column, -1, true));
        }
    }

    private void buildRows() {
        rows.removeAllViews();
        names.removeAllViews();
        for (int line = 0; line < lineCount; line++) {
            names.addView(wrapNameCell(line));

            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(ROW_HEIGHT_DP)));
            for (Column column : columns) {
                if (column.key == null) {
                    row.addView(spacer(dp(ROW_HEIGHT_DP)));
                    continue;
                }
                row.addView(buildCell(column, line, false));
            }
            rows.addView(row);

            if (line < lineCount - 1) {
                View nameDivider = new View(activity);
                nameDivider.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
                nameDivider.setBackgroundColor(activity.getColor(R.color.divider));
                names.addView(nameDivider);

                View dayDivider = new View(activity);
                dayDivider.setLayoutParams(new LinearLayout.LayoutParams(
                        dayWidth * columns.size(), dp(1)));
                dayDivider.setBackgroundColor(activity.getColor(R.color.divider));
                rows.addView(dayDivider);
            }
        }
    }

    private View wrapNameCell(final int line) {
        View cell = callbacks.nameCell(line);
        View.OnLongClickListener bulk = new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                callbacks.toggleRow(line);
                return true;
            }
        };
        cell.setLongClickable(true);
        cell.setOnLongClickListener(bulk);
        // A clickable child consumes the DOWN event, so the row itself never sees
        // the long-press unless every child carries the same handler.
        if (cell instanceof LinearLayout) {
            LinearLayout row = (LinearLayout) cell;
            for (int i = 0; i < row.getChildCount(); i++) {
                View child = row.getChildAt(i);
                child.setLongClickable(true);
                child.setOnLongClickListener(bulk);
            }
        }
        return cell;
    }

    private View buildCell(Column column, final int line, boolean header) {
        boolean selected = column.key.equals(selectedKey);

        LinearLayout cell = new LinearLayout(activity);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setLayoutParams(new LinearLayout.LayoutParams(dayWidth,
                dp(header ? HEADER_HEIGHT_DP : ROW_HEIGHT_DP)));
        cell.setClickable(true);
        cell.setFocusable(true);
        if (selected) {
            cell.setBackgroundResource(R.drawable.selected_col_bg);
        } else if (column.weekend) {
            cell.setBackgroundResource(R.drawable.sunday_col_bg);
        }

        if (header) {
            cell.addView(headerLetter(column));
            cell.addView(headerNumber(column, selected));
            cell.setContentDescription(TextUtils.concat(callbacks.columnLabel(column),
                    selected ? ", selected" : "", ", long-press to fill this column"));
            cell.setLongClickable(true);
            final Column headerColumn = column;
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    callbacks.toggleColumn(headerColumn);
                    return true;
                }
            });
            return cell;
        }

        int state = callbacks.stateOf(line, column);
        TextView box = new TextView(activity);
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(23), dp(23)));
        box.setGravity(Gravity.CENTER);
        box.setTextSize(10.5f);
        applyState(box, state);
        cell.addView(box);
        cell.setContentDescription(TextUtils.concat(column.sub, " ", column.top, ", ",
                stateLabel(state)));
        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.toggle(line, column);
            }
        });
        return cell;
    }

    private TextView headerLetter(Column column) {
        TextView letter = new TextView(activity);
        letter.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        letter.setGravity(Gravity.CENTER);
        letter.setText(column.sub);
        letter.setTextSize(8.5f);
        letter.setTextColor(activity.getColor(column.today
                ? R.color.primary_dark : R.color.text_tertiary));
        letter.setTypeface(null, column.today ? Typeface.BOLD : Typeface.NORMAL);
        return letter;
    }

    private TextView headerNumber(Column column, boolean selected) {
        TextView number = new TextView(activity);
        number.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
        number.setGravity(Gravity.CENTER);
        number.setText(column.top);
        number.setTextSize(10.5f);
        if (column.today) {
            number.setBackgroundResource(selected
                    ? R.drawable.day_today_selected
                    : R.drawable.day_today);
            number.setTextColor(activity.getColor(R.color.primary_dark));
            number.setTypeface(null, Typeface.BOLD);
        } else {
            number.setBackgroundResource(selected
                    ? R.drawable.day_selected_small
                    : R.drawable.check_cell_unchecked);
            number.setTextColor(activity.getColor(selected
                    ? R.color.primary_dark : R.color.text));
            number.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
        return number;
    }

    static void applyState(Activity activity, TextView box, int state) {
        if (state == STATE_DONE) {
            box.setBackgroundResource(R.drawable.check_cell_checked);
            box.setText("\u2713");
            box.setTextColor(activity.getColor(R.color.white));
            return;
        }
        if (state == STATE_MISSED) {
            box.setBackgroundResource(R.drawable.habit_missed_cell);
            box.setText("\u2715");
            box.setTextColor(activity.getColor(R.color.danger));
            return;
        }
        if (state == STATE_OFF) {
            box.setBackgroundResource(0);
            box.setText("\u00b7");
            box.setTextColor(activity.getColor(R.color.text_tertiary));
            return;
        }
        box.setBackgroundResource(R.drawable.check_cell_unchecked);
        box.setText("");
        box.setTextColor(activity.getColor(R.color.white));
    }

    private void applyState(TextView box, int state) {
        applyState(activity, box, state);
    }

    private static String stateLabel(int state) {
        if (state == STATE_DONE) {
            return "done";
        }
        if (state == STATE_MISSED) {
            return "missed";
        }
        if (state == STATE_OFF) {
            return "not scheduled";
        }
        return "not marked";
    }

    private View spacer(int height) {
        View view = new View(activity);
        view.setLayoutParams(new LinearLayout.LayoutParams(dayWidth, height));
        return view;
    }

    private int computeDayWidth() {
        float density = activity.getResources().getDisplayMetrics().density;
        int screenDp = Math.round(activity.getResources().getDisplayMetrics().widthPixels
                / density);
        int available = screenDp - 40 - NAME_COLUMN_DP;
        int width = available / 7;
        if (width < 32) {
            width = 32;
        }
        if (width > 46) {
            width = 46;
        }
        return Math.round(width * density);
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
