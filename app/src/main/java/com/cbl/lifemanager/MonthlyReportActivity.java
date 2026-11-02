package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;

/** Everything the app tracked in one month: habits, routines, tasks, events and khata. */
public class MonthlyReportActivity extends Activity {
    private TextView reportMonth;
    private TextView reportRange;
    private TextView reportRate;
    private TextView reportTrend;
    private TextView reportBestStreak;
    private TextView reportMeterCaption;
    private TextView reportTasksValue;
    private TextView reportEventsValue;
    private TextView reportKhataValue;
    private TextView reportEmpty;
    private TextView shareReport;
    private View reportTrack;
    private View reportFill;
    private LinearLayout reportSections;

    private int year;
    private int month;

    /** One month of numbers, computed from the store. Also used for the previous month. */
    private static final class Report {
        String monthKey = "";
        int countedDays;
        int habitCount;
        int habitDone;
        int habitPossible;
        int routineCount;
        int routineDone;
        int routinePossible;
        int bestStreak;
        int taskDue;
        int taskDone;
        int taskOpen;
        int taskOverdue;
        int eventCount;
        int khataEntries;
        long khataOut;
        long khataIn;
        final ArrayList<String[]> habitRows = new ArrayList<>();
        final ArrayList<String[]> routineRows = new ArrayList<>();
        final ArrayList<Task> openTasks = new ArrayList<>();
        final ArrayList<Event> events = new ArrayList<>();

        /** The day a listed event actually lands on in this month, keyed by event id. */
        final HashMap<String, String> eventDates = new HashMap<>();

        String eventDate(Event event) {
            String when = eventDates.get(event.id);
            return when == null ? event.date : when;
        }

        int checksDone() {
            return habitDone + routineDone;
        }

        int checksPossible() {
            return habitPossible + routinePossible;
        }

        int rate() {
            int possible = checksPossible();
            return possible == 0 ? 0 : Math.round(checksDone() * 100f / possible);
        }

        boolean isEmpty() {
            return checksPossible() == 0 && taskDue == 0 && eventCount == 0
                    && khataEntries == 0;
        }
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_monthly_report);

        reportMonth = findViewById(R.id.reportMonth);
        reportRange = findViewById(R.id.reportRange);
        reportRate = findViewById(R.id.reportRate);
        reportTrend = findViewById(R.id.reportTrend);
        reportBestStreak = findViewById(R.id.reportBestStreak);
        reportMeterCaption = findViewById(R.id.reportMeterCaption);
        reportTasksValue = findViewById(R.id.reportTasksValue);
        reportEventsValue = findViewById(R.id.reportEventsValue);
        reportKhataValue = findViewById(R.id.reportKhataValue);
        reportEmpty = findViewById(R.id.reportEmpty);
        shareReport = findViewById(R.id.shareReport);
        reportTrack = findViewById(R.id.reportTrack);
        reportFill = findViewById(R.id.reportFill);
        reportSections = findViewById(R.id.reportSections);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.report_title);
        subtitle.setText(R.string.report_subtitle);
        findViewById(R.id.profileButton).setVisibility(View.GONE);
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH);

        findViewById(R.id.prevMonth).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(-1);
            }
        });
        findViewById(R.id.nextMonth).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shiftMonth(1);
            }
        });
        shareReport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareReport();
            }
        });

        render();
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
        render();
    }

    private void render() {
        final Report report = collect(year, month);
        Calendar now = Calendar.getInstance();
        boolean thisMonth = year == now.get(Calendar.YEAR) && month == now.get(Calendar.MONTH);

        reportMonth.setText(Dates.monthYear(year, month));
        if (report.countedDays == 0) {
            reportRange.setText(R.string.report_days_future);
        } else if (thisMonth) {
            reportRange.setText(quantity(R.plurals.report_days_up_to,
                    Dates.daysInMonth(year, month),
                    report.countedDays, Dates.daysInMonth(year, month)));
        } else {
            reportRange.setText(quantity(R.plurals.report_days_full,
                    Dates.daysInMonth(year, month), Dates.daysInMonth(year, month)));
        }

        reportRate.setText(getString(R.string.report_row_percent, report.rate()));
        styleTrend(report);

        reportBestStreak.setText(quantity(R.plurals.report_streak_badge, report.bestStreak,
                report.bestStreak));
        reportBestStreak.setVisibility(report.bestStreak > 1 ? View.VISIBLE : View.GONE);

        if (report.checksPossible() == 0) {
            reportMeterCaption.setText(R.string.report_meter_none);
        } else {
            reportMeterCaption.setText(quantity(R.plurals.report_meter, report.checksPossible(),
                    report.checksDone(), report.checksPossible()));
        }

        reportTasksValue.setText(report.taskDue == 0
                ? "—"
                : getString(R.string.report_tasks_value, report.taskDone, report.taskDue));
        reportEventsValue.setText(report.eventCount == 0
                ? "—"
                : String.valueOf(report.eventCount));
        long net = report.khataIn - report.khataOut;
        reportKhataValue.setText(report.khataEntries == 0
                ? "—"
                : (net >= 0 ? "+" : "−") + moneyShort(Math.abs(net)));
        reportKhataValue.setTextColor(getColor(net > 0 ? R.color.success
                : net < 0 ? R.color.danger : R.color.text));

        int nothing = report.isEmpty() ? View.VISIBLE : View.GONE;
        reportEmpty.setVisibility(nothing);
        shareReport.setAlpha(report.isEmpty() ? 0.4f : 1f);
        shareReport.setEnabled(!report.isEmpty());

        reportSections.removeAllViews();
        if (report.isEmpty()) {
            reportTrack.post(new Runnable() {
                @Override
                public void run() {
                    setMeter(0f);
                }
            });
            return;
        }

        reportSections.addView(sectionHeader(R.string.report_section_habits));
        if (report.habitCount == 0) {
            reportSections.addView(mutedRow(getString(R.string.report_habits_none)));
        } else {
            for (String[] row : report.habitRows) {
                reportSections.addView(summaryRow(row[0], row[1], row[2]));
            }
            if (report.habitRows.isEmpty() && report.countedDays == 0) {
                reportSections.addView(mutedRow(getString(R.string.report_days_future)));
            }
        }

        reportSections.addView(sectionHeader(R.string.report_section_routines));
        if (report.routineCount == 0) {
            reportSections.addView(mutedRow(getString(R.string.report_routines_none)));
        } else if (report.routineRows.isEmpty()) {
            reportSections.addView(mutedRow(getString(report.countedDays == 0
                    ? R.string.report_days_future
                    : R.string.report_routines_unscheduled)));
        } else {
            for (String[] row : report.routineRows) {
                reportSections.addView(summaryRow(row[0], row[1], row[2]));
            }
        }

        reportSections.addView(sectionHeader(R.string.report_section_tasks));
        if (report.taskDue == 0) {
            reportSections.addView(mutedRow(getString(R.string.report_tasks_none)));
        } else {
            reportSections.addView(summaryRow(
                    getString(R.string.report_tasks_summary, report.taskDone, report.taskOpen,
                            report.taskOverdue),
                    getString(R.string.report_tasks_due, report.taskDue), ""));
            for (Task task : report.openTasks) {
                String note = TextUtils.isEmpty(task.category) ? task.text
                        : task.text + " · " + task.category;
                reportSections.addView(summaryRow(note, Dates.medium(task.date),
                        getString(R.string.report_task_open)));
            }
        }

        reportSections.addView(sectionHeader(R.string.report_section_events));
        if (report.eventCount == 0) {
            reportSections.addView(mutedRow(getString(R.string.report_events_none)));
        } else {
            for (Event event : report.events) {
                String place = TextUtils.isEmpty(event.time) ? "" : " · " + event.time;
                reportSections.addView(summaryRow(event.title + place,
                        Dates.medium(report.eventDate(event)), ""));
            }
        }

        reportSections.addView(sectionHeader(R.string.report_section_khata));
        if (report.khataEntries == 0) {
            reportSections.addView(mutedRow(getString(R.string.report_khata_none)));
        } else {
            String entries = quantity(R.plurals.report_khata_entries, report.khataEntries,
                    report.khataEntries);
            reportSections.addView(summaryRow(getString(R.string.khata_money_out),
                    entries, money(report.khataOut), R.color.danger));
            reportSections.addView(summaryRow(getString(R.string.khata_money_in),
                    entries, money(report.khataIn), R.color.success));
            reportSections.addView(summaryRow(
                    net == 0 ? getString(R.string.khata_net_even)
                            : net > 0 ? getString(R.string.khata_net_in, money(net))
                            : getString(R.string.khata_net_out, money(-net)),
                    "", "", R.color.text));
        }

        reportTrack.post(new Runnable() {
            @Override
            public void run() {
                setMeter(report.rate() / 100f);
            }
        });
    }

    private void styleTrend(Report report) {
        if (report.checksPossible() == 0) {
            reportTrend.setVisibility(View.GONE);
            return;
        }
        reportTrend.setVisibility(View.VISIBLE);
        int previousYear = month == 0 ? year - 1 : year;
        int previousMonth = month == 0 ? 11 : month - 1;
        Report previous = collect(previousYear, previousMonth);
        if (previous.checksPossible() == 0) {
            reportTrend.setText(R.string.report_trend_none);
            reportTrend.setTextColor(getColor(R.color.text_secondary));
            return;
        }
        int delta = report.rate() - previous.rate();
        if (delta > 0) {
            reportTrend.setText(getString(R.string.report_trend_up, delta));
        } else if (delta < 0) {
            reportTrend.setText(getString(R.string.report_trend_down, -delta));
        } else {
            reportTrend.setText(R.string.report_trend_even);
        }
        reportTrend.setTextColor(getColor(delta >= 0 ? R.color.success : R.color.danger));
    }

    private void setMeter(float fraction) {
        int width = Math.round(reportTrack.getWidth() * Math.max(0f, Math.min(1f, fraction)));
        android.view.ViewGroup.LayoutParams params = reportFill.getLayoutParams();
        params.width = width;
        reportFill.setLayoutParams(params);
    }

    /**
     * Days that count: every day of a finished month, only the days up to today for this
     * month, and none at all for a month that has not started.
     */
    private int countedDays(int year, int month) {
        Calendar now = Calendar.getInstance();
        int cursor = year * 12 + month;
        int todayIndex = now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH);
        if (cursor > todayIndex) {
            return 0;
        }
        if (cursor == todayIndex) {
            return now.get(Calendar.DAY_OF_MONTH);
        }
        return Dates.daysInMonth(year, month);
    }

    private Report collect(int year, int month) {
        Report report = new Report();
        report.monthKey = Dates.monthKey(year, month);
        report.countedDays = countedDays(year, month);
        String today = Dates.today();

        HashMap<String, HashSet<Integer>> checks = Store.loadMonthChecks(this, report.monthKey);
        ArrayList<Habit> habits = Store.loadHabits(this);
        report.habitCount = habits.size();
        for (Habit habit : habits) {
            HashSet<Integer> done = checks.get(habit.id);
            int count = 0;
            int run = 0;
            int best = 0;
            for (int day = 1; day <= report.countedDays; day++) {
                if (done != null && done.contains(day)) {
                    count++;
                    run++;
                    best = Math.max(best, run);
                } else {
                    run = 0;
                }
            }
            report.habitDone += count;
            report.habitPossible += report.countedDays;
            report.bestStreak = Math.max(report.bestStreak, best);
            if (report.countedDays > 0) {
                String meta = quantity(R.plurals.report_row_days, report.countedDays,
                        count, report.countedDays);
                if (best > 1) {
                    meta += " · " + quantity(R.plurals.report_streak_row, best, best);
                }
                report.habitRows.add(new String[]{habit.name, meta,
                        getString(R.string.report_row_percent,
                                percent(count, report.countedDays))});
            }
        }

        ArrayList<WorkItem> items = Store.loadWorkItems(this);
        report.routineCount = items.size();
        for (WorkItem item : items) {
            int done = 0;
            int possible = 0;
            String unit;
            if (WorkItem.DAILY.equals(item.type)) {
                for (int day = 1; day <= report.countedDays; day++) {
                    String key = dayKey(report.monthKey, day);
                    if (!item.occursOn(key)) {
                        continue;
                    }
                    possible++;
                    if (item.isChecked(key)) {
                        done++;
                    }
                }
                unit = quantity(R.plurals.report_row_days, possible, done, possible);
            } else if (WorkItem.WEEKLY.equals(item.type)) {
                ArrayList<WorkViews.WeekBox> boxes = WorkViews.weekBoxes(year, month);
                for (int i = 0; i < boxes.size(); i++) {
                    if (i * 7 + 1 > report.countedDays) {
                        break;
                    }
                    possible++;
                    if (item.isChecked(boxes.get(i).key)) {
                        done++;
                    }
                }
                unit = quantity(R.plurals.report_row_weeks, possible, done, possible);
            } else {
                possible = report.countedDays > 0 ? 1 : 0;
                if (possible == 1 && item.isChecked(report.monthKey)) {
                    done = 1;
                }
                unit = getString(R.string.report_row_months, done, possible);
            }
            if (possible == 0) {
                continue;
            }
            report.routineDone += done;
            report.routinePossible += possible;
            String meta = WorkItem.DAILY.equals(item.type)
                    ? item.daysLabel()
                    : WorkItem.typeLabel(item.type);
            report.routineRows.add(new String[]{item.text, meta, unit});
        }

        for (Task task : Store.loadTasks(this)) {
            if (task.date == null || !task.date.startsWith(report.monthKey)) {
                continue;
            }
            report.taskDue++;
            if (task.done) {
                report.taskDone++;
            } else {
                report.taskOpen++;
                if (task.date.compareTo(today) < 0) {
                    report.taskOverdue++;
                }
                report.openTasks.add(task);
            }
        }
        Collections.sort(report.openTasks, new Comparator<Task>() {
            @Override
            public int compare(Task a, Task b) {
                return a.date.compareTo(b.date);
            }
        });

        String firstDay = report.monthKey + "-01";
        for (Event event : Store.loadEvents(this)) {
            if (event.date == null) {
                continue;
            }
            String when = event.occurrenceOnOrAfter(firstDay);
            if (when.isEmpty() || !when.startsWith(report.monthKey)) {
                continue;
            }
            report.eventDates.put(event.id, when);
            report.eventCount++;
            report.events.add(event);
        }
        Collections.sort(report.events, new Comparator<Event>() {
            @Override
            public int compare(Event a, Event b) {
                int byDate = report.eventDate(a).compareTo(report.eventDate(b));
                if (byDate != 0) {
                    return byDate;
                }
                return a.time.compareTo(b.time);
            }
        });

        for (KhataEntry entry : Store.loadKhata(this)) {
            if (entry.date == null || !entry.date.startsWith(report.monthKey)) {
                continue;
            }
            report.khataEntries++;
            if (KhataEntry.GAVE.equals(entry.kind) || KhataEntry.PAID.equals(entry.kind)) {
                report.khataOut += entry.amount;
            } else {
                report.khataIn += entry.amount;
            }
        }
        return report;
    }

    private static String dayKey(String monthKey, int day) {
        return monthKey + "-" + String.format(Locale.ENGLISH, "%02d", day);
    }

    private static int percent(int done, int possible) {
        return possible == 0 ? 0 : Math.round(done * 100f / possible);
    }

    private String quantity(int pluralRes, int quantity, Object... args) {
        return getResources().getQuantityString(pluralRes, quantity, args);
    }

    private TextView sectionHeader(int labelRes) {
        TextView header = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(14);
        params.bottomMargin = dp(6);
        header.setLayoutParams(params);
        header.setText(labelRes);
        header.setTextColor(getColor(R.color.text_secondary));
        header.setTextSize(11f);
        header.setTypeface(null, Typeface.BOLD);
        header.setLetterSpacing(0.08f);
        return header;
    }

    /** Title, a smaller line under it, and an optional value on the right. */
    private View summaryRow(String title, String meta, String value) {
        return summaryRow(title, meta, value, R.color.primary);
    }

    private View summaryRow(String title, String meta, String value, int valueColorRes) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.row_card_bg);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(6);
        row.setLayoutParams(params);
        row.setContentDescription(meta.isEmpty() ? title : title + ", " + meta);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView main = new TextView(this);
        main.setText(title);
        main.setTextColor(getColor(R.color.text));
        main.setTextSize(13f);
        main.setTypeface(null, Typeface.BOLD);
        left.addView(main);

        if (!meta.isEmpty()) {
            TextView sub = new TextView(this);
            sub.setText(meta);
            sub.setTextColor(getColor(R.color.text_secondary));
            sub.setTextSize(11.5f);
            sub.setMaxLines(2);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            left.addView(sub);
        }
        row.addView(left);

        if (!value.isEmpty()) {
            TextView amount = new TextView(this);
            amount.setText(value);
            amount.setTextColor(getColor(valueColorRes));
            amount.setTextSize(13f);
            amount.setTypeface(null, Typeface.BOLD);
            row.addView(amount);
        }
        return row;
    }

    /** A one-line note for a section that has nothing to show. */
    private TextView mutedRow(String text) {
        TextView row = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(6);
        row.setLayoutParams(params);
        row.setText(text);
        row.setTextColor(getColor(R.color.text_tertiary));
        row.setTextSize(12f);
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        return row;
    }

    private void shareReport() {
        Report report = collect(year, month);
        if (report.isEmpty()) {
            return;
        }
        String fileName = "report-" + report.monthKey + ".txt";
        Uri uri = Share.stage(this, fileName, toText(report).getBytes(StandardCharsets.UTF_8));
        boolean sent = Share.send(this, uri, "text/plain",
                getString(R.string.report_title) + " — " + Dates.monthYear(year, month),
                getString(R.string.report_title));
        Toast.makeText(this, sent ? R.string.report_shared_ready : R.string.report_shared_failed,
                Toast.LENGTH_SHORT).show();
    }

    private String toText(Report report) {
        StringBuilder text = new StringBuilder();
        text.append(getString(R.string.report_title)).append('\n');
        text.append(Dates.monthYear(year, month)).append('\n');
        text.append(quantity(R.plurals.report_days_up_to, Dates.daysInMonth(year, month),
                report.countedDays, Dates.daysInMonth(year, month))).append("\n\n");

        text.append(getString(R.string.report_completion)).append(": ")
                .append(report.rate()).append("% (")
                .append(report.checksDone()).append('/').append(report.checksPossible())
                .append(")\n");
        if (report.bestStreak > 1) {
            text.append(quantity(R.plurals.report_streak_badge, report.bestStreak,
                    report.bestStreak)).append('\n');
        }

        appendRows(text, R.string.report_section_habits, report.habitRows);
        appendRows(text, R.string.report_section_routines, report.routineRows);

        if (report.taskDue > 0) {
            text.append('\n').append(getString(R.string.report_section_tasks)).append('\n');
            text.append(getString(R.string.report_tasks_summary, report.taskDone,
                    report.taskOpen, report.taskOverdue)).append('\n');
            for (Task task : report.openTasks) {
                text.append("  - ").append(task.text).append(" (")
                        .append(Dates.shortDate(task.date)).append(")\n");
            }
        }
        if (!report.events.isEmpty()) {
            text.append('\n').append(getString(R.string.report_section_events)).append('\n');
            for (Event event : report.events) {
                text.append("  - ").append(Dates.shortDate(report.eventDate(event)))
                        .append(" — ")
                        .append(event.title).append('\n');
            }
        }
        if (report.khataEntries > 0) {
            long net = report.khataIn - report.khataOut;
            text.append('\n').append(getString(R.string.report_section_khata)).append('\n');
            text.append(getString(R.string.khata_money_out)).append(": ")
                    .append(money(report.khataOut)).append('\n');
            text.append(getString(R.string.khata_money_in)).append(": ")
                    .append(money(report.khataIn)).append('\n');
            text.append(getString(R.string.khata_statement)).append(": ")
                    .append(net == 0 ? getString(R.string.khata_net_even)
                            : net > 0 ? getString(R.string.khata_net_in, money(net))
                                    : getString(R.string.khata_net_out, money(-net)))
                    .append('\n');
        }
        return text.toString();
    }

    private void appendRows(StringBuilder text, int labelRes, ArrayList<String[]> rows) {
        if (rows.isEmpty()) {
            return;
        }
        text.append('\n').append(getString(labelRes)).append('\n');
        for (String[] row : rows) {
            text.append("  - ").append(row[0]);
            if (row[2] != null && !row[2].isEmpty()) {
                text.append(" — ").append(row[2]);
            }
            text.append(" (").append(row[1]).append(")\n");
        }
    }

    private String money(long value) {
        return Money.format(this, value);
    }

    /** The stat strip is one third of the screen wide, so big balances get rounded there. */
    private String moneyShort(long value) {
        return Money.compact(this, value);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
