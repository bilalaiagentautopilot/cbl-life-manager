package com.cbl.lifemanager;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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

    /** A name cell narrower than this turns into an ellipsis on every row. */
    private static final int MIN_NAME_COLUMN_DP = 84;
    private static final int MAX_NAME_COLUMN_DP = 136;
    /** Below this a cell is hard to hit with a thumb; above it the month looks sparse. */
    private static final int MIN_DAY_DP = 26;
    private static final int MAX_DAY_DP = 46;
    /** Screen and card padding the grid never gets to use, until it is measured. */
    private static final int ESTIMATED_CHROME_DP = 48;
    private static final int DAYS_VISIBLE = 7;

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
        void toggleRow(int line);

        /** Long-press on a day header: fill or clear the whole column. */
        void toggleColumn(Column column);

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
    private int nameWidth;
    private int dayWidth;
    private int fittedRowWidth;

    private int lineCount;
    private String selectedKey = "";

    TrackerGrid(Activity activity, LinearLayout names, LinearLayout headerRow,
                LinearLayout rows, HorizontalScrollView scroller, Callbacks callbacks) {
        this.activity = activity;
        this.names = names;
        this.headerRow = headerRow;
        this.rows = rows;
        this.scroller = scroller;
        this.callbacks = callbacks;
        this.fittedRowWidth = activity.getResources().getDisplayMetrics().widthPixels
                - dp(ESTIMATED_CHROME_DP);
        fit(fittedRowWidth);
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
        return nameWidth;
    }

    int headerHeight() {
        return dp(HEADER_HEIGHT_DP);
    }

    int rowHeight() {
        return dp(ROW_HEIGHT_DP);
    }

    void render(boolean jumpToSelection) {
        refitToMeasuredWidth();
        applyNameColumnWidth();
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
        box.setTextSize(12f);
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
        letter.setTextSize(10f);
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
        number.setTextSize(12f);
        if (column.today) {
            number.setBackgroundResource(selected
                    ? R.drawable.day_today_selected
                    : R.drawable.day_today);
            // The fill is the dark primary, so the number has to be the button's own
            // on-primary colour or it reads as a blank circle.
            number.setTextColor(activity.getColor(R.color.on_primary));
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
            box.setTextColor(activity.getColor(R.color.on_primary));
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
        box.setTextColor(activity.getColor(R.color.on_primary));
    }

    private void applyState(TextView box, int state) {
        applyState(activity, box, state);
    }

    private String stateLabel(int state) {
        if (state == STATE_DONE) {
            return activity.getString(R.string.state_done);
        }
        if (state == STATE_MISSED) {
            return activity.getString(R.string.state_missed);
        }
        if (state == STATE_OFF) {
            return activity.getString(R.string.state_not_scheduled);
        }
        return activity.getString(R.string.state_not_marked);
    }

    private View spacer(int height) {
        View view = new View(activity);
        view.setLayoutParams(new LinearLayout.LayoutParams(dayWidth, height));
        return view;
    }

    /**
     * Seven columns have to be visible without a horizontal scroll, so the day cells
     * and the frozen name column split whatever width the card actually offers.
     */
    private void fit(int rowWidth) {
        int name = Math.round(rowWidth * 0.38f);
        name = Math.max(dp(MIN_NAME_COLUMN_DP), Math.min(dp(MAX_NAME_COLUMN_DP), name));
        int day = (rowWidth - name) / DAYS_VISIBLE;
        day = Math.max(dp(MIN_DAY_DP), Math.min(dp(MAX_DAY_DP), day));
        name = Math.max(dp(MIN_NAME_COLUMN_DP), Math.min(dp(MAX_NAME_COLUMN_DP),
                rowWidth - day * DAYS_VISIBLE));
        nameWidth = name;
        dayWidth = day;
    }

    /** The XML ships a fixed 136dp column; this is what actually decides its width. */
    private void applyNameColumnWidth() {
        View holder = (View) names.getParent();
        ViewGroup.LayoutParams params = holder.getLayoutParams();
        if (params.width != nameWidth) {
            params.width = nameWidth;
            holder.setLayoutParams(params);
        }
    }

    /**
     * The constructor only knows the screen width. Once the row has been measured,
     * redo the split with the real number so no card gets a sixth-and-a-half column.
     */
    private void refitToMeasuredWidth() {
        scroller.post(new Runnable() {
            @Override
            public void run() {
                int measured = names.getWidth() + scroller.getWidth();
                if (measured <= 0 || measured == fittedRowWidth) {
                    return;
                }
                fittedRowWidth = measured;
                fit(measured);
                applyNameColumnWidth();
                buildHeader();
                buildRows();
            }
        });
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
