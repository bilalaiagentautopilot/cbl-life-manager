package com.cbl.lifemanager;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * The saved list of one-off scheduled reminders (the old "Call Me" list).
 * This file only holds the data. Alarms and notifications for these items
 * live in {@link Reminders} with every other reminder.
 */
final class ScheduledCalls {
    static final String KEY = "cbl_scheduled_calls_v1";

    private ScheduledCalls() {
    }

    static final class Item {
        final String id;
        final String callerName;
        final String callerSubtitle;
        final long triggerAt;
        boolean isRung;

        Item(String id, String callerName, String callerSubtitle, long triggerAt, boolean isRung) {
            this.id = id == null || id.isEmpty() ? Store.newId() : id;
            this.callerName = callerName == null || callerName.trim().isEmpty()
                    ? "Important Call" : callerName.trim();
            this.callerSubtitle = callerSubtitle == null || callerSubtitle.trim().isEmpty()
                    ? "Mobile • Scheduled Reminder" : callerSubtitle.trim();
            this.triggerAt = triggerAt;
            this.isRung = isRung;
        }

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("name", callerName);
                o.put("sub", callerSubtitle);
                o.put("time", triggerAt);
                o.put("rung", isRung);
            } catch (Exception ignored) {
            }
            return o;
        }

        static Item fromJson(JSONObject o) {
            if (o == null) {
                return null;
            }
            return new Item(
                    o.optString("id", Store.newId()),
                    o.optString("name", "Important Call"),
                    o.optString("sub", "Mobile • Scheduled Reminder"),
                    o.optLong("time", 0L),
                    o.optBoolean("rung", false));
        }
    }

    static ArrayList<Item> load(Context context) {
        ArrayList<Item> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(Store.readPlain(context, KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                Item item = Item.fromJson(arr.optJSONObject(i));
                if (item != null) {
                    list.add(item);
                }
            }
        } catch (Exception e) {
            Warn.log("ScheduledCalls.load", e);
        }
        return list;
    }

    static void save(Context context, ArrayList<Item> list) {
        try {
            JSONArray arr = new JSONArray();
            if (list != null) {
                for (Item item : list) {
                    if (item != null) {
                        arr.put(item.toJson());
                    }
                }
            }
            Store.writePlain(context, KEY, arr.toString());
        } catch (Exception e) {
            Warn.log("ScheduledCalls.save", e);
        }
    }
}
