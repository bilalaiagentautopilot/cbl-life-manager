package com.cbl.lifemanager;

import android.app.Activity;
import android.view.MenuItem;
import android.view.View;
import android.widget.PopupMenu;

/**
 * The routine type switch. Three chips used to sit side by side; they now live
 * behind one button so the habits grid gets the top of the screen.
 */
final class RoutineModeMenu {
    private static final int MENU_HABITS = 1;
    private static final int MENU_DAILY = 2;
    private static final int MENU_WEEKLY = 3;
    private static final int MENU_MONTHLY = 4;

    interface Listener {
        void onPick(String workType);
    }

    private RoutineModeMenu() {
    }

    static String label(Activity activity, String workType, String selectedDate) {
        if (WorkItem.WEEKLY.equals(workType)) {
            return activity.getString(R.string.routine_tasks_weekly);
        }
        if (WorkItem.MONTHLY.equals(workType)) {
            return activity.getString(R.string.routine_tasks_monthly);
        }
        return activity.getString(R.string.routine_tasks_weekday,
                Dates.weekdayName(selectedDate));
    }

    /** @param habitsAction null hides the "back to the habits grid" entry. */
    static void show(final Activity activity, View anchor, String workType,
                     String selectedDate, final Runnable habitsAction,
                     final Listener listener) {
        PopupMenu menu = new PopupMenu(activity, anchor);
        int order = 0;
        if (habitsAction != null) {
            menu.getMenu().add(0, MENU_HABITS, order++, R.string.routine_tasks_habits);
        }
        menu.getMenu().add(0, MENU_DAILY, order++, mark(WorkItem.DAILY.equals(workType),
                label(activity, WorkItem.DAILY, selectedDate)));
        menu.getMenu().add(0, MENU_WEEKLY, order++, mark(WorkItem.WEEKLY.equals(workType),
                label(activity, WorkItem.WEEKLY, selectedDate)));
        menu.getMenu().add(0, MENU_MONTHLY, order, mark(WorkItem.MONTHLY.equals(workType),
                label(activity, WorkItem.MONTHLY, selectedDate)));
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                int id = item.getItemId();
                if (id == MENU_HABITS) {
                    habitsAction.run();
                } else if (id == MENU_DAILY) {
                    listener.onPick(WorkItem.DAILY);
                } else if (id == MENU_WEEKLY) {
                    listener.onPick(WorkItem.WEEKLY);
                } else {
                    listener.onPick(WorkItem.MONTHLY);
                }
                return true;
            }
        });
        menu.show();
    }

    private static String mark(boolean selected, String text) {
        return selected ? "\u2713  " + text : text;
    }
}
