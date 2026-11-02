package com.cbl.lifemanager;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class Widgets extends AppWidgetProvider {
    private static final String ACTION_REFRESH = "com.cbl.lifemanager.WIDGET_REFRESH";

    public static void refresh(Context context) {
        context.sendBroadcast(new Intent(context, Widgets.class).setAction(ACTION_REFRESH));
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        updateAll(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (ACTION_REFRESH.equals(intent.getAction())) {
            updateAll(context);
            return;
        }
        super.onReceive(context, intent);
    }

    private static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) {
            return;
        }
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, Widgets.class));
        if (ids == null || ids.length == 0) {
            return;
        }
        RemoteViews views = build(context);
        for (int id : ids) {
            manager.updateAppWidget(id, views);
        }
    }

    private static RemoteViews build(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_today);
        String today = Dates.today();
        views.setTextViewText(R.id.widgetDate, Dates.medium(today));
        views.setOnClickPendingIntent(R.id.widgetRoot, openApp(context));
        if (Vault.isLocked(context)) {
            hide(views, R.id.widgetEmpty, R.id.widgetEventsHeader, R.id.widgetTasksHeader);
            hide(views, R.id.widgetEvent1, R.id.widgetEvent2, R.id.widgetEvent3);
            hide(views, R.id.widgetTask1, R.id.widgetTask2, R.id.widgetTask3);
            views.setViewVisibility(R.id.widgetLocked, View.VISIBLE);
            return views;
        }
        views.setViewVisibility(R.id.widgetLocked, View.GONE);
        ArrayList<Event> todayEvents = new ArrayList<>();
        for (Event event : Store.loadEvents(context)) {
            if (today.equals(event.date)) {
                todayEvents.add(event);
            }
        }

        ArrayList<Task> pending = new ArrayList<>();
        ArrayList<Task> todayTasks = new ArrayList<>();
        for (Task task : Store.loadTasks(context)) {
            if (task.done) {
                continue;
            }
            pending.add(task);
            if (today.equals(task.date)) {
                todayTasks.add(task);
            }
        }
        Collections.sort(pending, new Comparator<Task>() {
            @Override
            public int compare(Task a, Task b) {
                return a.priorityRank() - b.priorityRank();
            }
        });
        Collections.sort(todayTasks, new Comparator<Task>() {
            @Override
            public int compare(Task a, Task b) {
                return a.priorityRank() - b.priorityRank();
            }
        });
        ArrayList<Task> shownTasks = new ArrayList<>();
        for (Task task : todayTasks) {
            if (shownTasks.size() < 3) {
                shownTasks.add(task);
            }
        }
        for (Task task : pending) {
            if (shownTasks.size() >= 3) {
                break;
            }
            if (!shownTasks.contains(task)) {
                shownTasks.add(task);
            }
        }

        int[] eventIds = {R.id.widgetEvent1, R.id.widgetEvent2, R.id.widgetEvent3};
        for (int i = 0; i < eventIds.length; i++) {
            if (i < todayEvents.size()) {
                Event event = todayEvents.get(i);
                String label = event.title;
                if (event.time != null && !event.time.isEmpty()) {
                    label = event.time + "  ·  " + event.title;
                }
                views.setTextViewText(eventIds[i], label);
                views.setViewVisibility(eventIds[i], View.VISIBLE);
            } else {
                views.setViewVisibility(eventIds[i], View.GONE);
            }
        }

        int[] taskIds = {R.id.widgetTask1, R.id.widgetTask2, R.id.widgetTask3};
        for (int i = 0; i < taskIds.length; i++) {
            if (i < shownTasks.size()) {
                Task task = shownTasks.get(i);
                String prefix = today.equals(task.date) ? "Today · " : "";
                views.setTextViewText(taskIds[i], prefix + task.text);
                views.setViewVisibility(taskIds[i], View.VISIBLE);
            } else {
                views.setViewVisibility(taskIds[i], View.GONE);
            }
        }

        views.setViewVisibility(R.id.widgetEventsHeader,
                todayEvents.isEmpty() ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.widgetTasksHeader,
                shownTasks.isEmpty() ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.widgetEmpty,
                todayEvents.isEmpty() && shownTasks.isEmpty() ? View.VISIBLE : View.GONE);

        return views;
    }

    private static void hide(RemoteViews views, int... ids) {
        for (int id : ids) {
            views.setViewVisibility(id, View.GONE);
        }
    }

    /** Tapping a locked widget still opens the app, where the PIN screen is already waiting. */
    private static PendingIntent openApp(Context context) {
        Intent open = new Intent(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getActivity(context, 8801, open, flags);
    }
}
