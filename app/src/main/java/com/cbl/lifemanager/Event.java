package com.cbl.lifemanager;

import java.util.ArrayList;

public class Event {
    public String id;
    public String title;
    public String date;
    public String time;
    public String voicePath;
    public String imagePath;
    public long reminderAt;
    public String notes;
    public ArrayList<Attachment> attachments;
    public NotificationRule rule;

    public Event(String id, String title, String date, String time) {
        this(id, title, date, time, "", "", 0L);
    }

    public Event(String id, String title, String date, String time,
                 String voicePath, String imagePath, long reminderAt) {
        this.id = id;
        this.title = title;
        this.date = date == null ? "" : date;
        this.time = time == null ? "" : time;
        this.voicePath = voicePath == null ? "" : voicePath;
        this.imagePath = imagePath == null ? "" : imagePath;
        this.reminderAt = reminderAt;
        this.notes = "";
        this.attachments = new ArrayList<>();
        this.rule = new NotificationRule();
        if (!this.voicePath.isEmpty()) {
            attachments.add(new Attachment(Store.newId(), Attachment.AUDIO,
                    this.voicePath, "Voice note", "audio/mp4", 0L));
        }
        if (!this.imagePath.isEmpty()) {
            attachments.add(new Attachment(Store.newId(), Attachment.IMAGE,
                    this.imagePath, "Photo", "image/jpeg", 0L));
        }
    }

    public void syncLegacyPaths() {
        voicePath = firstPath(Attachment.AUDIO);
        imagePath = firstPath(Attachment.IMAGE);
    }

    public String firstPath(String type) {
        Attachment attachment = firstAttachment(type);
        return attachment == null ? "" : attachment.path;
    }

    public Attachment firstAttachment(String type) {
        for (Attachment attachment : attachments) {
            if (type.equals(attachment.type) && attachment.path != null
                    && !attachment.path.isEmpty()) {
                return attachment;
            }
        }
        return null;
    }

    public boolean hasAttachments() {
        return attachments != null && !attachments.isEmpty();
    }
}
