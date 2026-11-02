package com.cbl.lifemanager;

import android.content.Context;
import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;

public class HabitInsightsActivity extends Activity {
    private TextView insightsWeek;
    private TextView insightsMonth;
    private LinearLayout summaryCard;
    private LinearLayout insightsList;
    private TextView insightsEmpty;
    private TextView summaryCaption;
    private TextView rateValue;
    private TextView doneValue;
    private TextView missedValue;
    private TextView longestValue;

    private boolean monthMode = false;
    private ArrayList<Habit> habits = new ArrayList<>();

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_habit_insights);

        insightsWeek = findViewById(R.id.insightsWeek);
        insightsMonth = findViewById(R.id.insightsMonth);
        summaryCard = findViewById(R.id.insightsSummaryCard);
        insightsList = findViewById(R.id.insightsList);
        insightsEmpty = findViewById(R.id.insightsEmpty);
        summaryCaption = findViewById(R.id.insightsSummaryCaption);
        rateValue = findViewById(R.id.insightsRate);
        doneValue = findViewById(R.id.insightsDoneValue);
        missedValue = findViewById(R.id.insightsMissedValue);
        longestValue = findViewById(R.id.insightsLongestValue);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.insights_title);
        subtitle.setText(R.string.insights_subtitle);

        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        Nav.setupProfile(this);

        insightsWeek.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                monthMode = false;
                refresh();
            }
        });
        insightsMonth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                monthMode = true;
                refresh();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        habits = Store.loadHabits(this);
        styleChip(insightsWeek, !monthMode);
        styleChip(insightsMonth, monthMode);

        if (habits.isEmpty()) {
            summaryCard.setVisibility(View.GONE);
            insightsList.setVisibility(View.GONE);
            insightsEmpty.setVisibility(View.VISIBLE);
            return;
        }
        summaryCard.setVisibility(View.VISIBLE);
        insightsList.setVisibility(View.VISIBLE);
        insightsEmpty.setVisibility(View.GONE);

        String todayKey = Dates.today();
        Calendar today = Dates.calendar(todayKey);
        Calendar start;
        if (monthMode) {
            start = Dates.calendar(todayKey);
            start.set(Calendar.DAY_OF_MONTH, 1);
        } else {
            start = Dates.weekStart(todayKey);
        }
        start.set(Calendar.HOUR_OF_DAY, 12);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        today.set(Calendar.HOUR_OF_DAY, 12);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        int elapsed = 0;
        Calendar cursor = (Calendar) start.clone();
        while (!cursor.after(today)) {
            elapsed++;
            cursor.add(Calendar.DAY_OF_MONTH, 1);
        }

        String periodName = getString(monthMode ? R.string.insights_month : R.string.insights_week);
        summaryCaption.setText(getString(R.string.insights_summary, periodName + " · "
                + getResources().getQuantityString(R.plurals.insights_days, elapsed, elapsed)));

        HashMap<String, HashSet<String>> doneDates = loadDoneDates();
        Calendar historyStart = Dates.calendar(Store.earliestHabitCheckMonth(this) + "-01");
        historyStart.set(Calendar.HOUR_OF_DAY, 12);
        historyStart.set(Calendar.MINUTE, 0);
        historyStart.set(Calendar.SECOND, 0);
        historyStart.set(Calendar.MILLISECOND, 0);

        insightsList.removeAllViews();
        int totalDone = 0;
        int bestOverall = 0;
        for (Habit habit : habits) {
            HashSet<String> done = doneDates.get(habit.id);
            if (done == null) {
                done = new HashSet<>();
            }
            int doneDays = 0;
            Calendar day = (Calendar) start.clone();
            while (!day.after(today)) {
                if (done.contains(Dates.key(day.getTime()))) {
                    doneDays++;
                }
                day.add(Calendar.DAY_OF_MONTH, 1);
            }
            int missedDays = elapsed - doneDays;
            int percent = elapsed == 0 ? 0 : Math.round(doneDays * 100f / elapsed);
            int current = currentStreak(done, today);
            int longest = longestStreak(done, historyStart, today);
            totalDone += doneDays;
            bestOverall = Math.max(bestOverall, longest);
            insightsList.addView(habitCard(habit, doneDays, missedDays, percent,
                    current, longest));
        }

        int totalPossible = habits.size() * elapsed;
        int totalRate = totalPossible == 0 ? 0 : Math.round(totalDone * 100f / totalPossible);
        rateValue.setText(getString(R.string.insights_rate_value, totalRate));
        doneValue.setText(String.valueOf(totalDone));
        missedValue.setText(String.valueOf(totalPossible - totalDone));
        longestValue.setText(getResources().getQuantityString(R.plurals.insights_days,
                bestOverall, bestOverall));
    }

    private HashMap<String, HashSet<String>> loadDoneDates() {
        HashMap<String, HashSet<String>> result = new HashMap<>();
        Calendar cursor = Dates.calendar(Store.earliestHabitCheckMonth(this) + "-01");
        Calendar today = Dates.calendar(Dates.today());
        cursor.set(Calendar.HOUR_OF_DAY, 12);
        while (!cursor.after(today)) {
            String monthKey = Dates.key(cursor.getTime()).substring(0, 7);
            HashMap<String, HashSet<Integer>> month = Store.loadMonthChecks(this, monthKey);
            for (String habitId : month.keySet()) {
                HashSet<Integer> days = month.get(habitId);
                if (days == null) {
                    continue;
                }
                HashSet<String> dates = result.get(habitId);
                if (dates == null) {
                    dates = new HashSet<>();
                    result.put(habitId, dates);
                }
                for (Integer day : days) {
                    Calendar date = (Calendar) cursor.clone();
                    date.set(Calendar.DAY_OF_MONTH, day);
                    dates.add(Dates.key(date.getTime()));
                }
            }
            cursor.add(Calendar.MONTH, 1);
        }
        return result;
    }

    private int currentStreak(HashSet<String> done, Calendar today) {
        Calendar cursor = (Calendar) today.clone();
        if (!done.contains(Dates.key(cursor.getTime()))) {
            cursor.add(Calendar.DAY_OF_MONTH, -1);
        }
        int streak = 0;
        while (done.contains(Dates.key(cursor.getTime()))) {
            streak++;
            cursor.add(Calendar.DAY_OF_MONTH, -1);
        }
        return streak;
    }

    private int longestStreak(HashSet<String> done, Calendar from, Calendar today) {
        int best = 0;
        int run = 0;
        Calendar cursor = (Calendar) from.clone();
        while (!cursor.after(today)) {
            if (done.contains(Dates.key(cursor.getTime()))) {
                run++;
                best = Math.max(best, run);
            } else {
                run = 0;
            }
            cursor.add(Calendar.DAY_OF_MONTH, 1);
        }
        return best;
    }

    private View habitCard(Habit habit, int done, int missed, int percent,
                           int current, int longest) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.row_card_bg);
        card.setPadding(dp(13), dp(11), dp(13), dp(11));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(8);
        card.setLayoutParams(params);

        TextView name = new TextView(this);
        name.setText(habit.name);
        name.setTextColor(getColor(R.color.text));
        name.setTextSize(13f);
        name.setTypeface(null, Typeface.BOLD);
        card.addView(name);

        TextView stats = new TextView(this);
        stats.setText(getString(R.string.insights_habit_stats, done, missed, percent));
        stats.setTextColor(getColor(R.color.text_secondary));
        stats.setTextSize(12f);
        stats.setPadding(0, dp(3), 0, dp(9));
        card.addView(stats);

        LinearLayout streaks = new LinearLayout(this);
        streaks.setOrientation(LinearLayout.HORIZONTAL);
        streaks.setGravity(Gravity.CENTER_VERTICAL);
        streaks.addView(streakBlock(R.string.insights_current, current),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        streaks.addView(streakBlock(R.string.insights_longest, longest),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(streaks);
        return card;
    }

    private View streakBlock(int labelRes, int days) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);

        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextColor(getColor(R.color.text_tertiary));
        label.setTextSize(11f);
        block.addView(label);

        TextView value = new TextView(this);
        value.setText(getResources().getQuantityString(R.plurals.insights_days, days, days));
        value.setTextColor(getColor(R.color.primary));
        value.setTextSize(13f);
        value.setTypeface(null, Typeface.BOLD);
        value.setPadding(0, dp(1), 0, 0);
        block.addView(value);
        return block;
    }

    private void styleChip(TextView view, boolean selected) {
        view.setBackgroundResource(selected
                ? R.drawable.chip_selected
                : R.drawable.chip_unselected);
        view.setTextColor(getColor(selected ? R.color.on_primary : R.color.primary));
        view.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
