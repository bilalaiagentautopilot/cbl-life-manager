package com.cbl.lifemanager;

public class Note {
    public String id;
    public String text;

    /**
     * Wall-clock stamps. Both are zero for notes written before stamping existed, so the
     * row shows no date rather than inventing one.
     */
    public long createdAt;
    public long updatedAt;
    public boolean pinned;

    public Note(String id, String text, long createdAt, long updatedAt, boolean pinned) {
        this.id = id;
        this.text = text;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.pinned = pinned;
    }

    /** Newest first, with pinned notes held at the top. */
    public static int compareDisplayOrder(Note a, Note b) {
        if (a.pinned != b.pinned) {
            return a.pinned ? -1 : 1;
        }
        return Long.compare(b.lastTouched(), a.lastTouched());
    }

    public long lastTouched() {
        return Math.max(updatedAt, createdAt);
    }
}
