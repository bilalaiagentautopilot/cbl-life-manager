package com.cbl.lifemanager;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class KhataEntry {
    public static final String GAVE = "gave";
    public static final String TOOK = "took";
    public static final String GOT = "got";
    public static final String PAID = "paid";

    public String id;
    public String person;
    public String kind;
    public long amount;
    public String date;
    public String note;
    /** Optional promise date: when this person said they would settle. */
    public String due;
    public long createdAt;

    public KhataEntry(String id, String person, String kind, long amount,
                      String date, String note, long createdAt) {
        this.id = id;
        this.person = person == null ? "" : person;
        this.kind = kind == null ? GAVE : kind;
        this.amount = amount;
        this.date = date == null ? "" : date;
        this.note = note == null ? "" : note;
        this.createdAt = createdAt;
    }

    /** Positive means this person owes you, negative means you owe them. */
    public long signedAmount() {
        if (GAVE.equals(kind) || PAID.equals(kind)) {
            return amount;
        }
        return -amount;
    }

    public String kindLabel() {
        if (GAVE.equals(kind)) {
            return "You gave";
        }
        if (TOOK.equals(kind)) {
            return "You took";
        }
        if (GOT.equals(kind)) {
            return "You got";
        }
        return "You paid";
    }

    public static long balance(List<KhataEntry> entries) {
        long total = 0;
        for (KhataEntry entry : entries) {
            total += entry.signedAmount();
        }
        return total;
    }

    public static ArrayList<KhataEntry> forPerson(List<KhataEntry> entries, String person) {
        ArrayList<KhataEntry> out = new ArrayList<>();
        for (KhataEntry entry : entries) {
            if (samePerson(entry.person, person)) {
                out.add(entry);
            }
        }
        return out;
    }

    public static boolean samePerson(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("id", id);
            json.put("person", person);
            json.put("kind", kind);
            json.put("amount", amount);
            json.put("date", date);
            json.put("note", note);
            json.put("due", due == null ? "" : due);
            json.put("createdAt", createdAt);
        } catch (JSONException failure) {
            Warn.log("KhataEntry.toJson", failure);
        }
        return json;
    }

    public static KhataEntry fromJson(JSONObject json) {
        KhataEntry entry = new KhataEntry(
                json.optString("id", Store.newId()),
                json.optString("person", ""),
                json.optString("kind", GAVE),
                json.optLong("amount", 0L),
                json.optString("date", ""),
                json.optString("note", ""),
                json.optLong("createdAt", 0L));
        entry.due = json.optString("due", "");
        return entry;
    }
}
