package com.cbl.lifemanager;

import org.json.JSONException;
import org.json.JSONObject;

public class Attachment {
    public static final String IMAGE = "image";
    public static final String AUDIO = "audio";
    public static final String FILE = "file";

    public String id;
    public String type;
    public String path;
    public String name;
    public String mime;
    public long size;

    public Attachment(String id, String type, String path, String name, String mime, long size) {
        this.id = id;
        this.type = type;
        this.path = path == null ? "" : path;
        this.name = name == null ? "" : name;
        this.mime = mime == null ? "" : mime;
        this.size = size;
    }

    public boolean isImage() {
        return IMAGE.equals(type);
    }

    public boolean isAudio() {
        return AUDIO.equals(type);
    }

    public static String typeForMime(String mime) {
        if (mime == null) {
            return FILE;
        }
        if (mime.startsWith("image/")) {
            return IMAGE;
        }
        if (mime.startsWith("audio/")) {
            return AUDIO;
        }
        return FILE;
    }

    public JSONObject toJson() {
        JSONObject item = new JSONObject();
        try {
            item.put("id", id);
            item.put("type", type);
            item.put("path", path);
            item.put("name", name);
            item.put("mime", mime);
            item.put("size", size);
        } catch (JSONException failure) {
            Warn.log("Attachment.toJson", failure);
        }
        return item;
    }

    public static Attachment fromJson(JSONObject item) {
        return new Attachment(
                item.optString("id", Store.newId()),
                item.optString("type", FILE),
                item.optString("path", ""),
                item.optString("name", ""),
                item.optString("mime", ""),
                item.optLong("size", 0L));
    }
}
