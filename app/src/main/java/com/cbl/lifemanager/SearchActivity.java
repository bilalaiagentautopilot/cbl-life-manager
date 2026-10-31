package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;

public class SearchActivity extends Activity {
    /** Same order as {@link MySelfActivity#FIELD_KEYS}. */
    private static final int[] SELF_LABELS = {
            R.string.myself_field_name, R.string.myself_field_dob, R.string.myself_field_blood,
            R.string.myself_field_phone, R.string.myself_field_email,
            R.string.myself_field_address, R.string.myself_field_profession,
            R.string.myself_field_education, R.string.myself_field_allergies,
            R.string.myself_field_medicines, R.string.myself_field_doctor,
            R.string.myself_field_doctor_phone, R.string.myself_field_emergency_name,
            R.string.myself_field_emergency_phone
    };

    private EditText searchInput;
    private LinearLayout searchResults;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        searchInput = findViewById(R.id.searchInput);
        searchResults = findViewById(R.id.searchResults);

        TextView title = findViewById(R.id.topTitle);
        TextView subtitle = findViewById(R.id.topSubtitle);
        title.setText(R.string.search_title);
        subtitle.setText(R.string.search_subtitle);

        View profile = findViewById(R.id.profileButton);
        if (profile != null) {
            profile.setVisibility(View.GONE);
        }
        findViewById(R.id.backButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                render(s.toString().trim().toLowerCase(Locale.ENGLISH));
            }
        });

        render("");
        searchInput.requestFocus();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }

    private void render(String query) {
        searchResults.removeAllViews();
        if (query.isEmpty()) {
            addHint(getString(R.string.search_start));
            return;
        }

        ArrayList<Task> tasks = Store.loadTasks(this);
        boolean header = false;
        for (final Task task : tasks) {
            if (!matches(task.text, query) && !matches(task.category, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_tasks);
                header = true;
            }
            StringBuilder sub = new StringBuilder("Task · ").append(task.category);
            if (!TextUtils.isEmpty(task.date)) {
                sub.append(" · ").append(Dates.shortDate(task.date));
            }
            if (!TextUtils.isEmpty(task.time)) {
                sub.append(" · ").append(task.time);
            }
            if (task.done) {
                sub.append(" · Done");
            }
            addResult(task.text, sub.toString(), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(SearchActivity.this, TasksActivity.class);
                    intent.putExtra(TasksActivity.EXTRA_CATEGORY, task.category);
                    startActivity(intent);
                }
            });
        }

        header = false;
        for (final WorkItem item : Store.loadWorkItems(this)) {
            if (!matches(item.text, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_work);
                header = true;
            }
            addResult(item.text, WorkItem.typeLabel(item.type), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(SearchActivity.this, TasksActivity.class);
                    intent.putExtra(TasksActivity.EXTRA_MODE, item.type);
                    startActivity(intent);
                }
            });
        }

        header = false;
        for (final Event event : Store.loadEvents(this)) {
            if (!matches(event.title, query) && !matches(event.date, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_events);
                header = true;
            }
            StringBuilder sub = new StringBuilder("Event · ")
                    .append(Dates.medium(event.date));
            if (!TextUtils.isEmpty(event.time)) {
                sub.append(" · ").append(event.time);
            }
            addResult(event.title, sub.toString(), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(SearchActivity.this,
                            CalendarActivity.class);
                    intent.putExtra(CalendarActivity.EXTRA_DATE, event.date);
                    startActivity(intent);
                }
            });
        }

        header = false;
        for (final Note note : Store.loadNotes(this)) {
            if (!matches(note.text, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_notes);
                header = true;
            }
            addResult(note.text, "Note", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(SearchActivity.this, NotesActivity.class));
                }
            });
        }

        header = false;
        LinkedHashMap<String, String> khataPeople = new LinkedHashMap<>();
        LinkedHashMap<String, Long> khataBalances = new LinkedHashMap<>();
        for (KhataEntry entry : Store.loadKhata(this)) {
            String person = entry.person.trim();
            if (person.isEmpty()) {
                continue;
            }
            String id = person.toLowerCase(Locale.ENGLISH);
            if (!khataPeople.containsKey(id)) {
                khataPeople.put(id, person);
                khataBalances.put(id, 0L);
            }
            khataBalances.put(id, khataBalances.get(id) + entry.signedAmount());
        }
        for (final String id : khataPeople.keySet()) {
            final String person = khataPeople.get(id);
            if (!matches(person, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_khata);
                header = true;
            }
            long balance = khataBalances.get(id);
            addResult(person, balance == 0 ? "Khata · settled"
                            : balance > 0 ? "Khata · you get Rs "
                                    + String.format(Locale.ENGLISH, "%,d", balance)
                            : "Khata · you give Rs "
                                    + String.format(Locale.ENGLISH, "%,d", -balance),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            startActivity(new Intent(SearchActivity.this, MySelfActivity.class)
                                    .putExtra(MySelfActivity.EXTRA_VIEW,
                                            MySelfActivity.VIEW_KHATA_NAME));
                        }
                    });
        }

        header = false;
        MyProfile self = Store.loadMyProfile(this);
        String[] selfKeys = MySelfActivity.FIELD_KEYS;
        String[] selfValues = {
                self.name, self.dob, self.bloodGroup, self.phone, self.email, self.address,
                self.profession, self.education, self.allergies, self.medicines,
                self.doctorName, self.doctorPhone, self.emergencyName, self.emergencyPhone
        };
        for (int i = 0; i < selfKeys.length; i++) {
            if (TextUtils.isEmpty(selfValues[i])) {
                continue;
            }
            String label = getString(SELF_LABELS[i]);
            if (!matches(selfValues[i], query) && !matches(label, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_myself);
                header = true;
            }
            final String key = selfKeys[i];
            addResult(selfValues[i], "My Self · " + label, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(SearchActivity.this, MySelfActivity.class)
                            .putExtra(MySelfActivity.EXTRA_VIEW,
                                    MySelfActivity.VIEW_DETAILS_NAME)
                            .putExtra(MySelfActivity.EXTRA_FIELD, key));
                }
            });
        }

        header = false;
        for (final Habit habit : Store.loadHabits(this)) {
            if (!matches(habit.name, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_habits);
                header = true;
            }
            addResult(habit.name, "Habit · open the Tracker", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(SearchActivity.this,
                            DailyTrackerActivity.class));
                }
            });
        }

        header = false;
        for (final Goal goal : Store.loadGoals(this, "lifetime")) {
            if (!matches(goal.text, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_lifetime);
                header = true;
            }
            addResult(goal.text, goal.done ? "Lifetime goal · Done" : "Lifetime goal",
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            startActivity(new Intent(SearchActivity.this,
                                    LifetimeGoalsActivity.class));
                        }
                    });
        }

        header = false;
        for (final Category category : Store.loadCategories(this)) {
            if (!matches(category.name, query)) {
                continue;
            }
            if (!header) {
                addHeader(R.string.search_group_categories);
                header = true;
            }
            int count = 0;
            for (Task task : tasks) {
                if (category.name.equals(task.category)) {
                    count++;
                }
            }
            addResult(category.name, "Category · " + count
                    + (count == 1 ? " task" : " tasks"), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(SearchActivity.this, TasksActivity.class);
                    intent.putExtra(TasksActivity.EXTRA_CATEGORY, category.name);
                    startActivity(intent);
                }
            });
        }

        if (searchResults.getChildCount() == 0) {
            addHint(getString(R.string.search_no_results, query));
        }
    }

    private boolean matches(String value, String query) {
        return value != null && value.toLowerCase(Locale.ENGLISH).contains(query);
    }

    private void addHeader(int resId) {
        TextView header = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        params.bottomMargin = dp(6);
        header.setLayoutParams(params);
        header.setText(resId);
        header.setTextColor(getColor(R.color.text_secondary));
        header.setTextSize(11f);
        header.setTypeface(null, Typeface.BOLD);
        header.setLetterSpacing(0.08f);
        searchResults.addView(header);
    }

    private void addResult(String titleText, String subtitleText,
                           View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackgroundResource(R.drawable.row_card_bg);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(8);
        row.setLayoutParams(params);
        row.setClickable(true);
        row.setFocusable(true);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextColor(getColor(R.color.text));
        title.setTextSize(13f);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(subtitleText);
        subtitle.setTextColor(getColor(R.color.text_secondary));
        subtitle.setTextSize(13f);
        subtitle.setPadding(0, dp(2), 0, 0);
        row.addView(subtitle);

        row.setOnClickListener(click);
        searchResults.addView(row);
    }

    private void addHint(String text) {
        TextView hint = new TextView(this);
        hint.setText(text);
        hint.setTextColor(getColor(R.color.text_tertiary));
        hint.setTextSize(12.5f);
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(dp(3), 1f);
        hint.setPadding(dp(10), dp(30), dp(10), dp(10));
        searchResults.addView(hint);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
