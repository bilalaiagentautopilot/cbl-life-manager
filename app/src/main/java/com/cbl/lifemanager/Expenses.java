package com.cbl.lifemanager;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Daily spending: the amount, the category, and an optional monthly limit. The list is encrypted
 * with the same vault cipher the notes and khata use, so the amounts stay private.
 */
final class Expenses {
    static final String[] CATEGORIES = {
            "Food", "Fuel", "Bills", "Shopping", "Health", "Home", "Travel", "Other"
    };

    private static final String KEY = "expenses_v1";
    private static final String KEY_BUDGET = "expense_budget_v1";

    private Expenses() {
    }

    static String storeKey() {
        return KEY;
    }

    static ArrayList<Expense> load(Context context) {
        ArrayList<Expense> items = new ArrayList<>();
        try {
            String raw = Store.prefs(context).getString(KEY, "[]");
            JSONArray array = new JSONArray(VaultCrypto.decrypt(context, raw));
            for (int i = 0; i < array.length(); i++) {
                Expense item = Expense.fromJson(array.optJSONObject(i));
                if (item != null) {
                    items.add(item);
                }
            }
        } catch (JSONException failure) {
            Warn.log("Expenses.load", failure);
        } catch (RuntimeException failure) {
            Warn.log("Expenses.load", failure);
        }
        Collections.sort(items, new Comparator<Expense>() {
            @Override
            public int compare(Expense a, Expense b) {
                int byDate = b.date.compareTo(a.date);
                if (byDate != 0) {
                    return byDate;
                }
                return Long.compare(b.createdAt, a.createdAt);
            }
        });
        return items;
    }

    static void save(Context context, List<Expense> items) {
        JSONArray array = new JSONArray();
        for (Expense item : items) {
            array.put(item.toJson());
        }
        Store.prefs(context).edit()
                .putString(KEY, VaultCrypto.encrypt(context, array.toString()))
                .apply();
        DriveSync.scheduleAutoSync(context);
    }

    static void add(Context context, Expense expense) {
        if (expense == null) {
            return;
        }
        ArrayList<Expense> items = load(context);
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id.equals(expense.id)) {
                items.set(i, expense);
                save(context, items);
                return;
            }
        }
        items.add(expense);
        save(context, items);
    }

    static void remove(Context context, String id) {
        ArrayList<Expense> items = load(context);
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).id.equals(id)) {
                items.remove(i);
            }
        }
        save(context, items);
    }

    /** The monthly limit in the chosen currency; 0 means the owner set no limit. */
    static long budget(Context context) {
        SharedPreferences prefs = Store.prefs(context);
        return prefs.getLong(KEY_BUDGET, 0L);
    }

    static void setBudget(Context context, long value) {
        Store.prefs(context).edit().putLong(KEY_BUDGET, Math.max(value, 0L)).apply();
    }

    /** Everything spent in one month, keyed like "2026-12". */
    static long monthTotal(Context context, String monthKey) {
        long total = 0;
        for (Expense item : load(context)) {
            if (item.date != null && item.date.startsWith(monthKey)) {
                total += item.amount;
            }
        }
        return total;
    }

    static long categoryTotal(Context context, String monthKey, String category) {
        long total = 0;
        for (Expense item : load(context)) {
            if (item.date != null && item.date.startsWith(monthKey)
                    && item.category.equalsIgnoreCase(category)) {
                total += item.amount;
            }
        }
        return total;
    }

    /** Newest month first split of every category that has at least one entry this month. */
    static ArrayList<String> categoriesUsed(Context context, String monthKey) {
        ArrayList<String> out = new ArrayList<>();
        for (String category : CATEGORIES) {
            if (categoryTotal(context, monthKey, category) > 0) {
                out.add(category);
            }
        }
        return out;
    }
}
