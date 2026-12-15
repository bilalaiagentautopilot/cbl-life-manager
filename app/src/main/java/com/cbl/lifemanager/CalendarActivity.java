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
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;

public class CalendarActivity extends Activity {
    public static final String EXTRA_DATE = "extra_date";

    /** Compact row height for the whole grid to keep the calendar neat and balanced. */
    private static final int CELL_HEIGHT_DP = 22;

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

    private TextView tabEventsView;
    private TextView tabPastLifeView;
    private LinearLayout panelEventsMain;
    private LinearLayout panelPastLifeMain;
    private TextView txtPastLifeBlackCount;

    private TextView txtUnifiedDateTitle;
    private TextView badgeUnifiedDateBlack;
    private TextView txtUnifiedDateSubtitle;
    private LinearLayout containerUnifiedItems;
    private TextView txtUnifiedEmpty;

    private TextView btnBlackDay;
    private TextView btnMultiBlackMode;
    private TextView todayScheduleTitle;
    private TextView quickAddTodayEvent;
    private LinearLayout todayEventsList;
    private TextView todayEventsEmpty;
    private TextView tabYear2025;
    private TextView tabYear2026;
    private LinearLayout heatmapContainer;
    private TextView heatmapDetailText;
    private int heatmapYear = 2026;
    private boolean multiBlackDayMode = false;
    private static final String[] MONTH_NAMES_SHORT = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    private int year;
    private int month;
    private String selectedDate;
    private boolean showAllEvents = true;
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

        tabEventsView = findViewById(R.id.tabEventsView);
        tabPastLifeView = findViewById(R.id.tabPastLifeView);
        panelEventsMain = findViewById(R.id.panelEventsMain);
        panelPastLifeMain = findViewById(R.id.panelPastLifeMain);
        txtPastLifeBlackCount = findViewById(R.id.txtPastLifeBlackCount);

        if (tabEventsView != null && tabPastLifeView != null) {
            tabEventsView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setCalendarMode(false);
                }
            });
            tabPastLifeView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setCalendarMode(true);
                }
            });
        }

        btnBlackDay = findViewById(R.id.btnBlackDay);
        btnMultiBlackMode = findViewById(R.id.btnMultiBlackMode);
        todayScheduleTitle = findViewById(R.id.todayScheduleTitle);
        quickAddTodayEvent = findViewById(R.id.quickAddTodayEvent);
        todayEventsList = findViewById(R.id.todayEventsList);
        todayEventsEmpty = findViewById(R.id.todayEventsEmpty);
        tabYear2025 = findViewById(R.id.tabYear2025);
        tabYear2026 = findViewById(R.id.tabYear2026);
        heatmapContainer = findViewById(R.id.heatmapContainer);
        heatmapDetailText = findViewById(R.id.heatmapDetailText);

        txtUnifiedDateTitle = findViewById(R.id.txtUnifiedDateTitle);
        badgeUnifiedDateBlack = findViewById(R.id.badgeUnifiedDateBlack);
        txtUnifiedDateSubtitle = findViewById(R.id.txtUnifiedDateSubtitle);
        containerUnifiedItems = findViewById(R.id.containerUnifiedItems);
        txtUnifiedEmpty = findViewById(R.id.txtUnifiedEmpty);

        btnBlackDay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Store.toggleBlackDay(CalendarActivity.this, selectedDate);
                refresh();
            }
        });
        btnMultiBlackMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                multiBlackDayMode = !multiBlackDayMode;
                btnMultiBlackMode.setBackgroundResource(multiBlackDayMode ? R.drawable.btn_primary : R.drawable.pill_outline);
                btnMultiBlackMode.setTextColor(multiBlackDayMode ? getColor(R.color.on_primary) : getColor(R.color.primary));
                android.widget.Toast.makeText(CalendarActivity.this,
                        multiBlackDayMode ? "Multi-select ON: Tap any dates to toggle Black Day" : "Multi-select OFF",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        quickAddTodayEvent.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(CalendarActivity.this, EventEditorActivity.class);
                intent.putExtra(EventEditorActivity.EXTRA_DATE, selectedDate);
                startActivity(intent);
            }
        });
        tabYear2025.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                heatmapYear = 2025;
                updateYearTabs();
                buildHeatmap();
            }
        });
        tabYear2026.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                heatmapYear = 2026;
                updateYearTabs();
                buildHeatmap();
            }
        });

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
                setShowAllEvents(!showAllEvents);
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

    /** The list under the calendar is either every upcoming event or just the selected date. */
    private void setShowAllEvents(boolean value) {
        if (showAllEvents == value) {
            return;
        }
        showAllEvents = value;
        Rows.clearEventExpansion();
        refresh();
    }

    private void applyIntentDate() {
        String extra = getIntent().getStringExtra(EXTRA_DATE);
        if (extra != null && !extra.isEmpty()) {
            selectedDate = extra;
            Calendar chosen = Dates.calendar(extra);
            year = chosen.get(Calendar.YEAR);
            month = chosen.get(Calendar.MONTH);
            // Arriving from another screen with a date means the user wants that date,
            // not the general upcoming list.
            showAllEvents = false;
        } else {
            showAllEvents = true;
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

    private void setCalendarMode(boolean pastLife) {
        if (panelEventsMain != null) panelEventsMain.setVisibility(pastLife ? View.GONE : View.VISIBLE);
        if (panelPastLifeMain != null) panelPastLifeMain.setVisibility(pastLife ? View.VISIBLE : View.GONE);
        if (tabEventsView != null) {
            tabEventsView.setBackgroundResource(pastLife ? 0 : R.drawable.segment_on);
            tabEventsView.setTextColor(pastLife ? getColor(R.color.text_secondary) : getColor(R.color.on_primary));
        }
        if (tabPastLifeView != null) {
            tabPastLifeView.setBackgroundResource(pastLife ? R.drawable.segment_on : 0);
            tabPastLifeView.setTextColor(pastLife ? getColor(R.color.on_primary) : getColor(R.color.text_secondary));
        }
        if (pastLife) {
            buildHeatmap();
        }
    }

    private void refresh() {
        events = Store.loadEvents(this);
        calendarMonth.setText(Dates.monthYear(year, month));
        if (allEventsButton != null) {
            allEventsButton.setText("All Events (" + events.size() + ")");
        }
        if (txtPastLifeBlackCount != null) {
            txtPastLifeBlackCount.setText(Store.loadBlackDays(this).size() + " Black Days Recorded");
        }
        allEventsPanel.setVisibility(showAllEvents ? View.VISIBLE : View.GONE);
        boolean isBlack = Store.isBlackDay(this, selectedDate);
        if (btnBlackDay != null) {
            btnBlackDay.setText(isBlack ? getString(R.string.black_day_unmark) : getString(R.string.black_day_mark));
            btnBlackDay.setTextColor(isBlack ? 0xFFFFFFFF : getColor(R.color.text));
            btnBlackDay.setBackgroundResource(isBlack ? R.drawable.day_black : R.drawable.pill_outline);
        }
        buildCalendar();
        buildTodaySchedule();
        buildHeatmap();
        buildSelectedEvents();
        buildAllEvents();
        buildUnifiedDaySummary();
    }

    private void buildUnifiedDaySummary() {
        if (containerUnifiedItems == null) return;
        containerUnifiedItems.removeAllViews();
        if (txtUnifiedDateTitle != null) {
            txtUnifiedDateTitle.setText("Activity on " + Dates.display(selectedDate));
        }
        boolean isBlack = Store.isBlackDay(this, selectedDate);
        if (badgeUnifiedDateBlack != null) {
            badgeUnifiedDateBlack.setVisibility(isBlack ? View.VISIBLE : View.GONE);
        }

        int totalCount = 0;

        // 1. Events on selectedDate
        for (Event e : events) {
            if (e.occursOn(selectedDate)) {
                totalCount++;
                addUnifiedItem("📅 Event", e.title + (e.time.isEmpty() ? "" : " at " + e.time), R.color.primary);
            }
        }

        // 2. Tasks on selectedDate
        ArrayList<Task> allTasks = Store.loadTasks(this);
        for (Task t : allTasks) {
            if (selectedDate.equals(t.date)) {
                totalCount++;
                addUnifiedItem("✅ Task (" + (t.done ? "Done" : "Pending") + ")", t.text, t.done ? R.color.success : R.color.waiting);
            }
        }

        // 3. Habits on selectedDate
        ArrayList<Habit> habits = Store.loadHabits(this);
        Calendar selCal = Dates.calendar(selectedDate);
        String mKey = Dates.monthKey(selCal.get(Calendar.YEAR), selCal.get(Calendar.MONTH));
        int dayNum = selCal.get(Calendar.DAY_OF_MONTH);
        for (Habit h : habits) {
            if (Store.isHabitChecked(this, mKey, h.id, dayNum)) {
                totalCount++;
                addUnifiedItem("🎯 Habit", h.name + " (Completed ✓)", R.color.primary);
            }
        }

        // 4. Routines on selectedDate
        ArrayList<WorkItem> work = Store.loadWorkItems(this);
        String pKey = WorkViews.currentPeriodKey(WorkItem.DAILY, selectedDate);
        for (WorkItem w : work) {
            if (WorkItem.DAILY.equals(w.type) && w.occursOn(selectedDate)) {
                totalCount++;
                boolean checked = w.isChecked(pKey);
                addUnifiedItem("⏱️ Routine", w.text + " (" + (checked ? "Done ✓" : "Pending") + ")", checked ? R.color.success : R.color.text_secondary);
            }
        }

        // 5. Notes on selectedDate
        ArrayList<Note> notes = Store.loadNotes(this);
        for (Note n : notes) {
            if (n.updatedAt > 0 && Dates.key(new Date(n.updatedAt)).equals(selectedDate)) {
                totalCount++;
                addUnifiedItem("📝 Note", n.text, R.color.primary);
            }
        }

        // 6. Expiries on selectedDate
        ArrayList<Expiry> expiries = Store.loadExpiries(this);
        for (Expiry ex : expiries) {
            if (selectedDate.equals(ex.dateKey)) {
                totalCount++;
                addUnifiedItem("⚠️ Expiry Deadline", ex.name + " (Expires today)", R.color.danger);
            }
        }

        if (txtUnifiedEmpty != null) {
            txtUnifiedEmpty.setVisibility(totalCount == 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void addUnifiedItem(String badgeText, String mainText, int colorRes) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));

        TextView badge = new TextView(this);
        badge.setText(badgeText);
        badge.setTextColor(getColor(colorRes));
        badge.setTextSize(11f);
        badge.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(badge);

        TextView label = new TextView(this);
        label.setText(mainText);
        label.setTextColor(getColor(R.color.text));
        label.setTextSize(12.5f);
        row.addView(label);

        containerUnifiedItems.addView(row);
    }

    private void buildWeekHeader() {
        calendarWeekHeader.removeAllViews();
        String[] letters = {"M", "T", "W", "T", "F", "S", "S"};
        for (String letter : letters) {
            TextView cell = new TextView(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            params.bottomMargin = dp(2);
            cell.setLayoutParams(params);
            cell.setGravity(Gravity.CENTER);
            cell.setText(letter);
            cell.setTextColor(getColor(R.color.text_secondary));
            cell.setTextSize(10f);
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
                0, dp(CELL_HEIGHT_DP), 1f));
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
        boolean isBlack = Store.isBlackDay(this, key);

        View cell = LayoutInflater.from(this).inflate(
                R.layout.item_calendar_day, calendarGrid, false);
        cell.setLayoutParams(new LinearLayout.LayoutParams(
                0, dp(CELL_HEIGHT_DP), 1f));

        TextView number = cell.findViewById(R.id.calendarDayNumber);
        View dot = cell.findViewById(R.id.calendarDayDot);

        LinearLayout.LayoutParams numberParams =
                (LinearLayout.LayoutParams) number.getLayoutParams();
        numberParams.width = dp(18);
        numberParams.height = dp(18);
        number.setLayoutParams(numberParams);
        number.setTextSize(10f);
        LinearLayout.LayoutParams dotParams =
                (LinearLayout.LayoutParams) dot.getLayoutParams();
        dotParams.width = dp(4);
        dotParams.height = dp(4);
        dot.setLayoutParams(dotParams);

        number.setText(String.valueOf(day));
        DayCells.applyNumber(this, number, isSelected, isToday, hasEvent, true, isBlack);
        dot.setVisibility(DayCells.showDot(hasEvent, isToday)
                ? View.VISIBLE : View.INVISIBLE);

        cell.setContentDescription(Dates.full(key)
                + (hasEvent ? ", has events" : "")
                + (isBlack ? ", black day" : "")
                + (isSelected ? ", selected" : ""));
        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (multiBlackDayMode) {
                    Store.toggleBlackDay(CalendarActivity.this, key);
                    refresh();
                    return;
                }
                if (selectedDate.equals(key) && !showAllEvents) {
                    setShowAllEvents(true);
                    return;
                }
                if (!selectedDate.equals(key)) {
                    selectedDate = key;
                    Rows.clearEventExpansion();
                }
                showAllEvents = false;
                refresh();
            }
        });
        return cell;
    }

    private void updateYearTabs() {
        if (tabYear2025 == null || tabYear2026 == null) return;
        boolean is2026 = (heatmapYear == 2026);
        tabYear2026.setBackgroundResource(is2026 ? R.drawable.btn_primary : R.drawable.pill_outline);
        tabYear2026.setTextColor(is2026 ? getColor(R.color.on_primary) : getColor(R.color.text_secondary));
        tabYear2025.setBackgroundResource(!is2026 ? R.drawable.btn_primary : R.drawable.pill_outline);
        tabYear2025.setTextColor(!is2026 ? getColor(R.color.on_primary) : getColor(R.color.text_secondary));
    }

    private void buildTodaySchedule() {
        if (todayScheduleTitle == null || todayEventsList == null || todayEventsEmpty == null) return;
        String targetDate = (selectedDate != null && !selectedDate.isEmpty()) ? selectedDate : Dates.today();
        boolean isToday = targetDate.equals(Dates.today());
        todayScheduleTitle.setText(isToday ? getString(R.string.today_schedule_title) : Dates.medium(targetDate));

        ArrayList<Event> dayEvents = new ArrayList<>();
        for (Event event : events) {
            if (event.occursOn(targetDate)) {
                dayEvents.add(event);
            }
        }

        todayEventsList.removeAllViews();
        if (dayEvents.isEmpty()) {
            todayEventsEmpty.setVisibility(View.VISIBLE);
            todayEventsEmpty.setText(isToday ? getString(R.string.today_no_events) : "No events scheduled for this day — You're free! ✨");
        } else {
            todayEventsEmpty.setVisibility(View.GONE);
            for (final Event event : dayEvents) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(4), 0, dp(4));

                View dot = new View(this);
                LinearLayout.LayoutParams dotP = new LinearLayout.LayoutParams(dp(7), dp(7));
                dot.setLayoutParams(dotP);
                dot.setBackgroundResource(R.drawable.dot_event_soft);

                TextView title = new TextView(this);
                LinearLayout.LayoutParams titleP = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                titleP.setMarginStart(dp(6));
                title.setLayoutParams(titleP);
                title.setText(event.title);
                title.setTextSize(11f);
                title.setTextColor(getColor(R.color.text));
                title.setMaxLines(1);
                title.setEllipsize(TextUtils.TruncateAt.END);

                TextView time = new TextView(this);
                time.setText(event.time);
                time.setTextSize(9.5f);
                time.setTextColor(getColor(R.color.text_secondary));

                row.addView(dot);
                row.addView(title);
                row.addView(time);
                todayEventsList.addView(row);
            }
        }
    }

    private void buildHeatmap() {
        if (heatmapContainer == null) return;
        heatmapContainer.removeAllViews();

        LinearLayout monthsRow = new LinearLayout(this);
        monthsRow.setOrientation(LinearLayout.HORIZONTAL);

        HashSet<String> blackDays = Store.loadBlackDays(this);

        for (int m = 0; m < 12; m++) {
            LinearLayout monthCol = new LinearLayout(this);
            monthCol.setOrientation(LinearLayout.VERTICAL);
            monthCol.setPadding(dp(4), dp(2), dp(4), dp(2));

            TextView mLabel = new TextView(this);
            mLabel.setText(MONTH_NAMES_SHORT[m]);
            mLabel.setTextSize(9.5f);
            mLabel.setTypeface(null, Typeface.BOLD);
            mLabel.setTextColor(getColor(R.color.text_secondary));
            mLabel.setGravity(Gravity.CENTER);
            monthCol.addView(mLabel);

            int daysInM = Dates.daysInMonth(heatmapYear, m);
            int offset = Dates.firstDayOffset(heatmapYear, m);

            LinearLayout weekRow = new LinearLayout(this);
            weekRow.setOrientation(LinearLayout.HORIZONTAL);
            weekRow.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            int slot = 0;
            for (int i = 0; i < offset; i++) {
                View blank = new View(this);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(11), dp(11));
                bp.setMargins(dp(1), dp(1), dp(1), dp(1));
                blank.setLayoutParams(bp);
                weekRow.addView(blank);
                slot++;
            }

            for (int d = 1; d <= daysInM; d++) {
                if (slot == 7) {
                    monthCol.addView(weekRow);
                    weekRow = new LinearLayout(this);
                    weekRow.setOrientation(LinearLayout.HORIZONTAL);
                    weekRow.setLayoutParams(new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                    slot = 0;
                }

                final String dKey = Dates.monthKey(heatmapYear, m)
                        + String.format(Locale.ENGLISH, "-%02d", d);
                int count = 0;
                for (Event e : events) {
                    if (e.occursOn(dKey)) {
                        count++;
                    }
                }
                final int fCount = count;
                final boolean isBlack = blackDays.contains(dKey);

                View dayBox = new View(this);
                LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(dp(11), dp(11));
                boxParams.setMargins(dp(1), dp(1), dp(1), dp(1));
                dayBox.setLayoutParams(boxParams);

                int bgRes;
                if (isBlack) {
                    bgRes = R.drawable.github_heat_black;
                } else if (count >= 3) {
                    bgRes = R.drawable.github_heat_3;
                } else if (count >= 2) {
                    bgRes = R.drawable.github_heat_2;
                } else if (count == 1) {
                    bgRes = R.drawable.github_heat_1;
                } else {
                    bgRes = R.drawable.github_heat_0;
                }
                dayBox.setBackgroundResource(bgRes);

                dayBox.setClickable(true);
                dayBox.setFocusable(true);
                dayBox.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        selectedDate = dKey;
                        year = Dates.calendar(dKey).get(Calendar.YEAR);
                        month = Dates.calendar(dKey).get(Calendar.MONTH);
                        if (heatmapDetailText != null) {
                            heatmapDetailText.setVisibility(View.VISIBLE);
                            String detail = Dates.full(dKey) + "\n"
                                    + (fCount > 0 ? "• " + fCount + " event(s) scheduled" : "• No events on this date")
                                    + (isBlack ? "\n🖤 Marked as Black Day" : "")
                                    + "\n[Tap here to toggle Black Day on this date]";
                            heatmapDetailText.setText(detail);
                            heatmapDetailText.setOnClickListener(new View.OnClickListener() {
                                @Override
                                public void onClick(View v2) {
                                    Store.toggleBlackDay(CalendarActivity.this, dKey);
                                    refresh();
                                }
                            });
                        }
                        refresh();
                    }
                });

                weekRow.addView(dayBox);
                slot++;
            }

            while (slot < 7) {
                View blank = new View(this);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(11), dp(11));
                bp.setMargins(dp(1), dp(1), dp(1), dp(1));
                blank.setLayoutParams(bp);
                weekRow.addView(blank);
                slot++;
            }
            monthCol.addView(weekRow);
            monthsRow.addView(monthCol);
        }

        heatmapContainer.addView(monthsRow);
    }

    private void buildSelectedEvents() {
        if (showAllEvents) {
            eventsList.removeAllViews();
            eventsEmpty.setVisibility(View.GONE);
            return;
        }
        selectedDateLabel.setText(dateLabel(selectedDate));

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
        if (!showAllEvents) {
            allEventsList.removeAllViews();
            allEventsEmpty.setVisibility(View.GONE);
            return;
        }
        selectedDateLabel.setText(getString(R.string.events_all));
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

        eventCountLabel.setText(upcoming.isEmpty()
                ? getString(R.string.events_count_zero)
                : getResources().getQuantityString(R.plurals.events_count,
                        upcoming.size(), upcoming.size()));

        if (upcoming.isEmpty()) {
            allEventsEmpty.setVisibility(View.VISIBLE);
            return;
        }

        String monthKey = "";
        boolean isFirst = true;
        for (Event event : upcoming) {
            String when = occurrence.get(event.id);
            String key = when.substring(0, 7);
            if (!key.equals(monthKey)) {
                monthKey = key;
                int count = 0;
                for (Event e : upcoming) {
                    String w = occurrence.get(e.id);
                    if (w != null && w.startsWith(key)) {
                        count++;
                    }
                }
                allEventsList.addView(monthHeader(when, count, isFirst));
                isFirst = false;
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

    private View monthHeader(String dateKey, int count, boolean isFirst) {
        Calendar chosen = Dates.calendar(dateKey);
        LinearLayout banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.HORIZONTAL);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setBackgroundResource(R.drawable.status_info_bg);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = isFirst ? dp(4) : dp(20);
        params.bottomMargin = dp(8);
        banner.setLayoutParams(params);
        banner.setPadding(dp(12), dp(8), dp(12), dp(8));

        View dot = new View(this);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotParams.rightMargin = dp(8);
        dot.setLayoutParams(dotParams);
        dot.setBackgroundResource(R.drawable.dot_event_soft);
        banner.addView(dot);

        TextView title = new TextView(this);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(titleParams);
        title.setText(Dates.monthYear(chosen.get(Calendar.YEAR), chosen.get(Calendar.MONTH)).toUpperCase(Locale.ENGLISH));
        title.setTextColor(getColor(R.color.primary));
        title.setTextSize(13f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.04f);
        banner.addView(title);

        TextView badge = new TextView(this);
        badge.setText(count + (count == 1 ? " Event" : " Events"));
        badge.setTextColor(getColor(R.color.text_secondary));
        badge.setTextSize(11f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        banner.addView(badge);

        return banner;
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
