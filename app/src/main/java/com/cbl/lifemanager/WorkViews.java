package com.cbl.lifemanager;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;

final class WorkViews {
    static final class WeekBox {
        final String key;
        final String label;
        final String range;

        WeekBox(String key, String label, String range) {
            this.key = key;
            this.label = label;
            this.range = range;
        }
    }

    private WorkViews() {
    }

    static ArrayList<WeekBox> weekBoxes(int year, int month) {
        ArrayList<WeekBox> boxes = new ArrayList<>();
        int days = Dates.daysInMonth(year, month);
        int count = Dates.weekSlotCount(year, month);
        for (int i = 1; i <= count; i++) {
            int start = (i - 1) * 7 + 1;
            int end = Math.min(i * 7, days);
            boxes.add(new WeekBox(Dates.monthKey(year, month) + "-W" + i,
                    "W" + i, start + "–" + end));
        }
        return boxes;
    }

    static ArrayList<WeekBox> weekBoxesFor(String dateKey) {
        Calendar day = Dates.calendar(dateKey);
        return weekBoxes(day.get(Calendar.YEAR), day.get(Calendar.MONTH));
    }

    static WeekBox currentWeekBox(String dateKey) {
        Calendar day = Dates.calendar(dateKey);
        ArrayList<WeekBox> boxes = weekBoxes(day.get(Calendar.YEAR), day.get(Calendar.MONTH));
        int index = (day.get(Calendar.DAY_OF_MONTH) - 1) / 7;
        if (index < 0) {
            index = 0;
        }
        if (index >= boxes.size()) {
            index = boxes.size() - 1;
        }
        return boxes.get(index);
    }

    static String currentPeriodKey(String type) {
        return currentPeriodKey(type, Dates.today());
    }

    static String currentPeriodKey(String type, String dateKey) {
        if (WorkItem.DAILY.equals(type)) {
            return dateKey;
        }
        if (WorkItem.WEEKLY.equals(type)) {
            return currentWeekBox(dateKey).key;
        }
        return dateKey.length() >= 7 ? dateKey.substring(0, 7) : dateKey;
    }

    static String periodText(String type, String dateKey) {
        boolean isToday = Dates.today().equals(dateKey);
        if (WorkItem.DAILY.equals(type)) {
            return isToday ? "today" : "on " + Dates.medium(dateKey).split(",")[0];
        }
        if (WorkItem.WEEKLY.equals(type)) {
            Calendar day = Dates.calendar(dateKey);
            return "in " + Dates.monthYear(day.get(Calendar.YEAR), day.get(Calendar.MONTH));
        }
        Calendar day = Dates.calendar(dateKey);
        return isToday ? "this month"
                : "in " + Dates.monthYear(day.get(Calendar.YEAR), day.get(Calendar.MONTH));
    }

    static int checkedWeekBoxes(WorkItem item, int year, int month) {
        int done = 0;
        for (WeekBox box : weekBoxes(year, month)) {
            if (item.isChecked(box.key)) {
                done++;
            }
        }
        return done;
    }

    static View homeRow(final Activity activity, final WorkItem item, int index,
                        final String type, final String dateKey, final Runnable after) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(activity, 5), 0, dp(activity, 5));
        row.setClickable(true);
        row.setFocusable(true);

        TextView number = new TextView(activity);
        number.setLayoutParams(new LinearLayout.LayoutParams(dp(activity, 22),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        number.setGravity(Gravity.CENTER);
        number.setText(String.valueOf(index + 1));
        number.setTextColor(activity.getColor(R.color.text_tertiary));
        number.setTextSize(11f);
        number.setTypeface(null, Typeface.BOLD);
        row.addView(number);

        TextView text = new TextView(activity);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        textParams.leftMargin = dp(activity, 4);
        text.setLayoutParams(textParams);
        text.setText(item.text);
        text.setTextColor(activity.getColor(R.color.text));
        text.setTextSize(12.5f);
        text.setMaxLines(2);
        row.addView(text);

        if (WorkItem.WEEKLY.equals(type)) {
            final ArrayList<WeekBox> boxes = weekBoxesFor(dateKey);
            final WeekBox current = currentWeekBox(dateKey);
            for (WeekBox week : boxes) {
                final TextView box = new TextView(activity);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        dp(activity, 23), dp(activity, 25));
                params.leftMargin = dp(activity, 3);
                box.setLayoutParams(params);
                box.setGravity(Gravity.CENTER);
                box.setTextSize(10f);
                box.setText(week.label);
                applyMark(activity, box, item.mark(week.key));
                box.setContentDescription(item.text + ", " + week.label + " "
                        + week.range + ", " + markLabel(activity, item.mark(week.key)));
                box.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        cycleBox(activity, item, week.key, box, null, null, null, after);
                    }
                });
                row.addView(box);
            }
            row.setContentDescription(item.text + ", "
                    + markLabel(activity, item.mark(current.key)) + " this week");
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cycleBox(activity, item, current.key, null, null, null, null, after);
                }
            });
            return row;
        }

        final String period = currentPeriodKey(type, dateKey);
        final TextView box = new TextView(activity);
        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(
                dp(activity, 24), dp(activity, 24));
        boxParams.leftMargin = dp(activity, 8);
        box.setLayoutParams(boxParams);
        box.setGravity(Gravity.CENTER);
        box.setTextSize(12f);
        applyMark(activity, box, item.mark(period));
        box.setText(markGlyph(item.mark(period)));
        row.addView(box);

        row.setContentDescription(item.text + ", " + markLabel(activity, item.mark(period))
                + " " + periodText(type, dateKey));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleBox(activity, item, period, box,
                        "\u2713", "\u2715", "", after);
            }
        });
        return row;
    }

    private static String markGlyph(int mark) {
        if (mark == WorkItem.MARK_DONE) {
            return "\u2713";
        }
        return mark == WorkItem.MARK_MISSED ? "\u2715" : "";
    }

    static View detailRow(final Activity activity, final WorkItem item, final String type,
                          final int year, final int month, int index, final Runnable after) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.row_card_bg);
        card.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 8), dp(activity, 10));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(activity, 8);
        card.setLayoutParams(cardParams);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(header);

        TextView number = new TextView(activity);
        LinearLayout.LayoutParams numberParams = new LinearLayout.LayoutParams(
                dp(activity, 24), dp(activity, 24));
        number.setLayoutParams(numberParams);
        number.setGravity(Gravity.CENTER);
        number.setText(String.valueOf(index + 1));
        number.setTextColor(activity.getColor(R.color.primary));
        number.setTextSize(11f);
        number.setTypeface(null, Typeface.BOLD);
        number.setBackgroundResource(R.drawable.badge_bg);
        header.addView(number);

        LinearLayout textWrap = new LinearLayout(activity);
        textWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wrapParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        wrapParams.leftMargin = dp(activity, 8);
        textWrap.setLayoutParams(wrapParams);

        TextView text = new TextView(activity);
        text.setText(item.text);
        text.setTextColor(activity.getColor(R.color.text));
        text.setTextSize(13f);
        text.setMaxLines(3);
        text.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.work(activity, type, item, after);
            }
        });
        textWrap.addView(text);

        if (WorkItem.DAILY.equals(type)) {
            TextView days = new TextView(activity);
            days.setText(item.daysLabel());
            days.setTextColor(activity.getColor(R.color.primary));
            days.setTextSize(12f);
            days.setPadding(0, dp(activity, 2), 0, 0);
            textWrap.addView(days);
        }
        header.addView(textWrap);

        TextView delete = new TextView(activity);
        delete.setLayoutParams(new LinearLayout.LayoutParams(dp(activity, 44), dp(activity, 44)));
        delete.setGravity(Gravity.CENTER);
        delete.setText("×");
        delete.setContentDescription(activity.getString(R.string.delete));
        delete.setTextColor(activity.getColor(R.color.text_tertiary));
        delete.setTextSize(18f);
        delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ArrayList<WorkItem> items = Store.loadWorkItems(activity);
                final WorkItem removed = item;
                final int position = items.indexOf(item);
                for (int i = items.size() - 1; i >= 0; i--) {
                    if (items.get(i).id.equals(item.id)) {
                        items.remove(i);
                    }
                }
                Store.saveWorkItems(activity, items);
                after.run();
                UndoBar.show(activity, "Routine deleted", new Runnable() {
                    @Override
                    public void run() {
                        ArrayList<WorkItem> current = Store.loadWorkItems(activity);
                        int at = position < 0 ? 0 : Math.min(position, current.size());
                        current.add(at, removed);
                        Store.saveWorkItems(activity, current);
                        after.run();
                    }
                });
            }
        });
        header.addView(delete);

        HorizontalScrollView scroll = new HorizontalScrollView(activity);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scrollParams.topMargin = dp(activity, 8);
        scroll.setLayoutParams(scrollParams);

        LinearLayout boxes = new LinearLayout(activity);
        boxes.setOrientation(LinearLayout.HORIZONTAL);
        scroll.addView(boxes);

        if (WorkItem.DAILY.equals(type)) {
            int days = Dates.daysInMonth(year, month);
            for (int day = 1; day <= days; day++) {
                Calendar date = Calendar.getInstance();
                date.set(year, month, day, 12, 0, 0);
                String key = Dates.key(date.getTime());
                if (!item.occursOn(key)) {
                    continue;
                }
                String dayOfWeek = Dates.weekdayLetter(date.get(Calendar.DAY_OF_WEEK));
                addBox(activity, boxes, item, key, String.valueOf(day), dayOfWeek,
                        26, 32, after);
            }
        } else if (WorkItem.WEEKLY.equals(type)) {
            for (WeekBox week : weekBoxes(year, month)) {
                addBox(activity, boxes, item, week.key, week.label, week.range,
                        48, 38, after);
            }
        } else {
            String key = Dates.monthKey(year, month);
            int mark = item.mark(key);
            final TextView box = new TextView(activity);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dp(activity, 130), dp(activity, 34));
            box.setLayoutParams(params);
            box.setGravity(Gravity.CENTER);
            box.setTextSize(11f);
            box.setPadding(dp(activity, 8), 0, dp(activity, 8), 0);
            box.setText(monthMarkLabel(activity, mark));
            applyMark(activity, box, mark);
            box.setContentDescription(item.text + ", " + markLabel(activity, mark)
                    + " this month");
            box.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cycleBox(activity, item, key, box,
                            monthMarkLabel(activity, WorkItem.MARK_DONE),
                            monthMarkLabel(activity, WorkItem.MARK_MISSED),
                            monthMarkLabel(activity, WorkItem.MARK_NONE), after);
                }
            });
            boxes.addView(box);
        }

        card.addView(scroll);
        return card;
    }

    private static String monthMarkLabel(Activity activity, int mark) {
        if (mark == WorkItem.MARK_DONE) {
            return activity.getString(R.string.routine_mark_done);
        }
        if (mark == WorkItem.MARK_MISSED) {
            return activity.getString(R.string.routine_mark_missed);
        }
        return activity.getString(R.string.routine_mark_none);
    }

    private static void addBox(final Activity activity, LinearLayout parent,
                               final WorkItem item, final String key, final String main,
                               final String sub, int widthDp, int heightDp,
                               final Runnable after) {
        final int mark = item.mark(key);
        final TextView box = new TextView(activity);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                dp(activity, widthDp), dp(activity, heightDp));
        params.rightMargin = dp(activity, 4);
        box.setLayoutParams(params);
        box.setGravity(Gravity.CENTER);
        box.setTextSize(10f);
        box.setText(main + "\n" + (mark == WorkItem.MARK_NONE ? sub : markGlyph(mark)));
        applyMark(activity, box, mark);
        box.setContentDescription(item.text + ", " + main + " " + sub
                + ", " + markLabel(activity, mark));
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleBox(activity, item, key, box,
                        main + "\n" + markGlyph(WorkItem.MARK_DONE),
                        main + "\n" + markGlyph(WorkItem.MARK_MISSED),
                        main + "\n" + sub, after);
            }
        });
        parent.addView(box);
    }

    /**
     * Walk one cell through blank, done, missed. Pass null labels for boxes whose
     * text never changes, only its colour.
     */
    private static void cycleBox(final Activity activity, final WorkItem item, final String key,
                                 final TextView box, final String doneText,
                                 final String missedText, final String emptyText,
                                 final Runnable after) {
        ArrayList<WorkItem> items = Store.loadWorkItems(activity);
        int mark = item.nextMark(key);
        for (WorkItem current : items) {
            if (current.id.equals(item.id)) {
                current.setMark(key, mark);
            }
        }
        Store.saveWorkItems(activity, items);
        item.setMark(key, mark);
        if (box != null) {
            applyMark(activity, box, mark);
            if (doneText != null || missedText != null || emptyText != null) {
                box.setText(mark == WorkItem.MARK_DONE ? doneText
                        : mark == WorkItem.MARK_MISSED ? missedText : emptyText);
                box.setTypeface(null, mark == WorkItem.MARK_DONE ? Typeface.BOLD
                        : Typeface.NORMAL);
            }
        }
        after.run();
    }

    private static void applyMark(Activity activity, TextView box, int mark) {
        if (mark == WorkItem.MARK_DONE) {
            box.setBackgroundResource(R.drawable.check_cell_checked);
            box.setTextColor(activity.getColor(R.color.on_primary));
        } else if (mark == WorkItem.MARK_MISSED) {
            box.setBackgroundResource(R.drawable.habit_missed_cell);
            box.setTextColor(activity.getColor(R.color.danger));
        } else {
            box.setBackgroundResource(R.drawable.check_cell_unchecked);
            box.setTextColor(activity.getColor(R.color.text_secondary));
        }
        box.setTypeface(null, mark == WorkItem.MARK_DONE ? Typeface.BOLD : Typeface.NORMAL);
    }

    /** Spoken state for a routine cell, matching the tracker grid's own wording. */
    private static String markLabel(Activity activity, int mark) {
        if (mark == WorkItem.MARK_DONE) {
            return activity.getString(R.string.state_done);
        }
        if (mark == WorkItem.MARK_MISSED) {
            return activity.getString(R.string.state_missed);
        }
        return activity.getString(R.string.state_not_marked);
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
