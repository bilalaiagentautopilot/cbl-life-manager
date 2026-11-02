package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;

public class CalendarActivity extends Activity {
    public static final String EXTRA_DATE = "extra_date";

    private TextView calendarMonth;
    private TextView selectedDateLabel;
    private TextView eventCountLabel;
    private LinearLayout calendarWeekHeader;
    private LinearLayout calendarGrid;
    private LinearLayout eventsList;
    private TextView eventsEmpty;
    private TextView allEventsButton;
    private LinearLayout allEventsPanel;
    private EditText allEventsSearch;
    private LinearLayout allEventsList;
    private TextView allEventsEmpty;

    private int year;
    private int month;
    private String selectedDate;
    private boolean allEventsOpen = false;
    private ArrayList<Event> events = new ArrayList<>();

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Theme.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar);

        calendarMonth = findViewById(R.id.calendarMonth);
        selectedDateLabel = findViewById(R.id.selectedDateLabel);
        eventCountLabel = findViewById(R.id.eventCountLabel);
        calendarWeekHeader = findViewById(R.id.calendarWeekHeader);
        calendarGrid = findViewById(R.id.calendarGrid);
        eventsList = findViewById(R.id.eventsList);
        eventsEmpty = findViewById(R.id.eventsEmpty);
        allEventsButton = findViewById(R.id.allEventsButton);
        allEventsPanel = findViewById(R.id.allEventsPanel);
        allEventsSearch = findViewById(R.id.allEventsSearch);
        allEventsList = findViewById(R.id.allEventsList);
        allEventsEmpty = findViewById(R.id.allEventsEmpty);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.events_title);
        subtitle.setText(R.string.events_subtitle);

        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH);
        selectedDate = Dates.today();
        applyIntentDate();
        Rows.clearEventExpansion();

        Nav.setup(this, Nav.TAB_EVENTS);
        Nav.setupProfile(this);

        buildWeekHeader();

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
        findViewById(R.id.addEventButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(CalendarActivity.this,
                        EventEditorActivity.class);
                intent.putExtra(EventEditorActivity.EXTRA_DATE, selectedDate);
                startActivity(intent);
            }
        });
        findViewById(R.id.eventsAlertsButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(CalendarActivity.this,
                        EventAlertsActivity.class));
            }
        });
        allEventsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleAllEvents();
            }
        });
        allEventsSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                buildAllEvents();
            }
        });
    }

    private void toggleAllEvents() {
        allEventsOpen = !allEventsOpen;
        allEventsPanel.setVisibility(allEventsOpen ? View.VISIBLE : View.GONE);
        allEventsButton.setText(allEventsOpen ? R.string.events_all_hide : R.string.events_all);
        if (allEventsOpen) {
            Rows.clearEventExpansion();
            buildAllEvents();
        }
    }

    private void applyIntentDate() {
        String extra = getIntent().getStringExtra(EXTRA_DATE);
        if (extra != null && !extra.isEmpty()) {
            selectedDate = extra;
            Calendar chosen = Dates.calendar(extra);
            year = chosen.get(Calendar.YEAR);
            month = chosen.get(Calendar.MONTH);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyIntentDate();
        Rows.clearEventExpansion();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Nav.refreshBadges(this);
        refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Rows.stopEventAudio();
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

        Calendar now = Calendar.getInstance();
        if (year == now.get(Calendar.YEAR) && month == now.get(Calendar.MONTH)) {
            selectedDate = Dates.today();
        } else {
            Calendar first = Calendar.getInstance();
            first.set(year, month, 1, 12, 0, 0);
            first.set(Calendar.MILLISECOND, 0);
            selectedDate = Dates.key(first.getTime());
        }
        Rows.clearEventExpansion();
        refresh();
    }

    private void refresh() {
        events = Store.loadEvents(this);
        calendarMonth.setText(Dates.monthYear(year, month));
        buildCalendar();
        buildSelectedEvents();
        buildAllEvents();
    }

    private void buildWeekHeader() {
        calendarWeekHeader.removeAllViews();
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
            calendarWeekHeader.addView(cell);
        }
    }

    private void buildCalendar() {
        calendarGrid.removeAllViews();
        HashSet<String> eventDates = new HashSet<>();
        int daysInMonth = Dates.daysInMonth(year, month);
        for (int d = 1; d <= daysInMonth; d++) {
            String key = Dates.monthKey(year, month)
                    + String.format(Locale.ENGLISH, "-%02d", d);
            for (Event event : events) {
                if (event.occursOn(key)) {
                    eventDates.add(key);
                    break;
                }
            }
        }

        int days = Dates.daysInMonth(year, month);
        int offset = Dates.firstDayOffset(year, month);

        int slot = 0;
        LinearLayout row = newWeekRow();
        for (int i = 0; i < offset; i++) {
            row.addView(blankCell());
            slot++;
        }
        for (int day = 1; day <= days; day++) {
            if (slot == 7) {
                calendarGrid.addView(row);
                row = newWeekRow();
                slot = 0;
            }
            row.addView(dayCell(day, eventDates));
            slot++;
        }
        while (slot < 7) {
            row.addView(blankCell());
            slot++;
        }
        calendarGrid.addView(row);
    }

    private LinearLayout newWeekRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private View blankCell() {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                0, dp(50), 1f));
        return view;
    }

    private View dayCell(final int day, HashSet<String> eventDates) {
        Calendar date = Calendar.getInstance();
        date.set(year, month, day, 12, 0, 0);
        date.set(Calendar.MILLISECOND, 0);
        final String key = Dates.key(date.getTime());
        boolean isToday = key.equals(Dates.today());
        boolean isSelected = key.equals(selectedDate);
        boolean hasEvent = eventDates.contains(key);

        View cell = LayoutInflater.from(this).inflate(
                R.layout.item_calendar_day, calendarGrid, false);
        cell.setLayoutParams(new LinearLayout.LayoutParams(
                0, dp(50), 1f));

        TextView number = cell.findViewById(R.id.calendarDayNumber);
        View dot = cell.findViewById(R.id.calendarDayDot);

        number.setText(String.valueOf(day));
        DayCells.applyNumber(this, number, isSelected, isToday, hasEvent);
        dot.setVisibility(DayCells.showDot(isToday, hasEvent)
                ? View.VISIBLE : View.INVISIBLE);

        cell.setContentDescription(Dates.full(key)
                + (hasEvent ? ", has events" : "")
                + (isSelected ? ", selected" : ""));
        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!selectedDate.equals(key)) {
                    selectedDate = key;
                    Rows.clearEventExpansion();
                }
                refresh();
            }
        });
        return cell;
    }

    private void buildSelectedEvents() {
        selectedDateLabel.setText(Dates.medium(selectedDate));

        ArrayList<Event> dayEvents = new ArrayList<>();
        for (Event event : events) {
            if (event.occursOn(selectedDate)) {
                dayEvents.add(event);
            }
        }

        if (dayEvents.isEmpty()) {
            eventCountLabel.setText(R.string.events_count_zero);
        } else {
            eventCountLabel.setText(getResources().getQuantityString(R.plurals.events_count,
                    dayEvents.size(), dayEvents.size()));
        }

        eventsList.removeAllViews();
        eventsEmpty.setVisibility(dayEvents.isEmpty() ? View.VISIBLE : View.GONE);
        for (Event event : dayEvents) {
            eventsList.addView(Rows.event(this, event, true, new Runnable() {
                @Override
                public void run() {
                    refresh();
                }
            }));
        }
    }

    private void buildAllEvents() {
        if (!allEventsOpen) {
            return;
        }
        allEventsList.removeAllViews();
        allEventsEmpty.setVisibility(View.GONE);

        String query = allEventsSearch.getText().toString().trim()
                .toLowerCase(Locale.ENGLISH);
        final String today = Dates.today();
        final HashMap<String, String> occurrence = new HashMap<>();
        ArrayList<Event> upcoming = new ArrayList<>();
        for (Event event : events) {
            String key = event.occurrenceOnOrAfter(today);
            if (key.isEmpty()) {
                continue;
            }
            if (!query.isEmpty()) {
                String haystack = (event.title + " " + event.notes + " "
                        + key + " " + Dates.medium(key))
                        .toLowerCase(Locale.ENGLISH);
                if (!haystack.contains(query)) {
                    continue;
                }
            }
            occurrence.put(event.id, key);
            upcoming.add(event);
        }

        Collections.sort(upcoming, new Comparator<Event>() {
            @Override
            public int compare(Event a, Event b) {
                String dateA = occurrence.get(a.id);
                String dateB = occurrence.get(b.id);
                int byDate = dateA.compareTo(dateB);
                if (byDate != 0) {
                    return byDate;
                }
                String timeA = a.time == null ? "" : a.time;
                String timeB = b.time == null ? "" : b.time;
                int byTime = timeA.compareTo(timeB);
                if (byTime != 0) {
                    return byTime;
                }
                return a.title.compareToIgnoreCase(b.title);
            }
        });

        if (upcoming.isEmpty()) {
            allEventsEmpty.setVisibility(View.VISIBLE);
            return;
        }

        String monthKey = "";
        for (Event event : upcoming) {
            String when = occurrence.get(event.id);
            String key = when.substring(0, 7);
            if (!key.equals(monthKey)) {
                monthKey = key;
                allEventsList.addView(monthHeader(when));
            }
            allEventsList.addView(Rows.event(this, event, false, true,
                    dateLabel(when), new Runnable() {
                        @Override
                        public void run() {
                            refresh();
                        }
                    }));
        }
    }

    private TextView monthHeader(String dateKey) {
        Calendar chosen = Dates.calendar(dateKey);
        TextView header = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        params.bottomMargin = dp(2);
        header.setLayoutParams(params);
        header.setPadding(dp(4), 0, 0, 0);
        header.setText(Dates.monthYear(chosen.get(Calendar.YEAR),
                chosen.get(Calendar.MONTH)));
        header.setTextColor(getColor(R.color.text_secondary));
        header.setTextSize(12f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        return header;
    }

    private String dateLabel(String dateKey) {
        if (Dates.today().equals(dateKey)) {
            return getString(R.string.today);
        }
        return Dates.medium(dateKey);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
