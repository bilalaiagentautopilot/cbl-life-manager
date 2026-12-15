package com.cbl.lifemanager;

import org.json.JSONException;
import org.json.JSONObject;

/** One money amount that left the pocket: what, how much, which category, when. */
public class Expense {
    public String id;
    public long amount;
    public String category;
    public String note;
    /** YYYY-MM-DD, the day the money was spent. */
    public String date;
    public long createdAt;

    public Expense(String id, long amount, String category, String note, String date,
                   long createdAt) {
        this.id = id == null || id.isEmpty() ? Store.newId() : id;
        this.amount = amount;
        this.category = category == null || category.isEmpty()
                ? Expenses.CATEGORIES[0] : category;
        this.note = note == null ? "" : note;
        this.date = date == null ? "" : date;
        this.createdAt = createdAt;
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("id", id);
            json.put("amount", amount);
            json.put("category", category);
            json.put("note", note);
            json.put("date", date);
            json.put("createdAt", createdAt);
        } catch (JSONException failure) {
            Warn.log("Expense.toJson", failure);
        }
        return json;
    }

    public static Expense fromJson(JSONObject json) {
        if (json == null) {
            return null;
        }
        return new Expense(
                json.optString("id", ""),
                json.optLong("amount", 0L),
                json.optString("category", ""),
                json.optString("note", ""),
                json.optString("date", ""),
                json.optLong("createdAt", 0L));
    }
}
