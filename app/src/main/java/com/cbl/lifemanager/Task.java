package com.cbl.lifemanager;

public class Task {
    public static final String PRIORITY_HIGH = "high";
    public static final String PRIORITY_MEDIUM = "medium";
    public static final String PRIORITY_LOW = "low";

    public String id;
    public String text;
    public boolean done;
    public String category;
    public String date;
    public String time;
    public String priority;

    public Task(String id, String text, String category, String date, boolean done) {
        this(id, text, category, date, done, "", "");
    }

    public Task(String id, String text, String category, String date, boolean done,
                String time, String priority) {
        this.id = id;
        this.text = text;
        this.category = category;
        this.date = date == null ? "" : date;
        this.done = done;
        this.time = time == null ? "" : time;
        this.priority = priority == null ? "" : priority;
    }

    public int priorityRank() {
        if (PRIORITY_HIGH.equals(priority)) {
            return 0;
        }
        if (PRIORITY_MEDIUM.equals(priority)) {
            return 1;
        }
        if (PRIORITY_LOW.equals(priority)) {
            return 2;
        }
        return 3;
    }

    public String priorityLabel() {
        if (PRIORITY_HIGH.equals(priority)) {
            return "High";
        }
        if (PRIORITY_MEDIUM.equals(priority)) {
            return "Medium";
        }
        if (PRIORITY_LOW.equals(priority)) {
            return "Low";
        }
        return "";
    }
}
