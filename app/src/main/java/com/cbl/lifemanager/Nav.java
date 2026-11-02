package com.cbl.lifemanager;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

final class Nav {
    static final int TAB_HOME = 0;
    static final int TAB_TRACKER = 1;
    static final int TAB_EVENTS = 2;
    static final int TAB_TASKS = 3;
    static final int TAB_NOTES = 4;
    static final int TAB_SELF = 5;

    private static final int[] ITEMS = {
            R.id.navHome, R.id.navTracker, R.id.navEvents,
            R.id.navTasks, R.id.navNotes, R.id.navSelf
    };
    private static final int[] ICONS = {
            R.id.navHomeIcon, R.id.navTrackerIcon, R.id.navEventsIcon,
            R.id.navTasksIcon, R.id.navNotesIcon, R.id.navSelfIcon
    };
    private static final int[] LABELS = {
            R.id.navHomeLabel, R.id.navTrackerLabel, R.id.navEventsLabel,
            R.id.navTasksLabel, R.id.navNotesLabel, R.id.navSelfLabel
    };

    private Nav() {
    }

    static void setup(final Activity activity, final int currentTab) {
        int selectedColor = activity.getColor(R.color.primary);
        int normalColor = activity.getColor(R.color.text_tertiary);

        for (int i = 0; i < ITEMS.length; i++) {
            final int tab = i;
            View item = activity.findViewById(ITEMS[i]);
            ImageView icon = activity.findViewById(ICONS[i]);
            TextView label = activity.findViewById(LABELS[i]);
            boolean selected = i == currentTab;

            if (icon != null) {
                icon.setColorFilter(selected ? selectedColor : normalColor);
            }
            if (label != null) {
                label.setTextColor(selected ? selectedColor : normalColor);
                label.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
            }
            if (item != null) {
                item.setSelected(selected);
                item.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (tab != currentTab) {
                            open(activity, tab);
                        }
                    }
                });
            }
        }

        refreshBadges(activity);
    }

    /** A red dot on My Self while any khata person has a due date that has arrived. */
    static void refreshBadges(Activity activity) {
        View dot = activity.findViewById(R.id.navSelfDot);
        if (dot == null) {
            return;
        }
        dot.setVisibility(KhataDue.overdueCount(activity) > 0 ? View.VISIBLE : View.GONE);
    }

    /** The shared back bar keeps search hidden until a screen asks for it. */
    static void showSearch(Activity activity) {
        View search = activity.findViewById(R.id.searchButton);
        if (search != null) {
            search.setVisibility(View.VISIBLE);
        }
    }

    static void setupProfile(final Activity activity) {
        View profile = activity.findViewById(R.id.profileButton);
        if (profile != null) {
            profile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activity.startActivity(new Intent(activity, SettingsActivity.class));
                }
            });
        }
        View search = activity.findViewById(R.id.searchButton);
        if (search != null) {
            search.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activity.startActivity(new Intent(activity, SearchActivity.class));
                }
            });
        }
    }

    static void open(Activity activity, int tab) {
        Class<?> target;
        switch (tab) {
            case TAB_TRACKER:
                target = DailyTrackerActivity.class;
                break;
            case TAB_EVENTS:
                target = CalendarActivity.class;
                break;
            case TAB_TASKS:
                target = TasksActivity.class;
                break;
            case TAB_NOTES:
                target = NotesActivity.class;
                break;
            case TAB_SELF:
                target = MySelfActivity.class;
                break;
            default:
                target = MainActivity.class;
                break;
        }
        Intent intent = new Intent(activity, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        activity.startActivity(intent);
    }
}
