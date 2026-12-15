package com.cbl.lifemanager;

import org.json.JSONException;
import org.json.JSONObject;

/** The Google account this phone is signed in with — an identity and sync channel. */
public class Account {
    public String id;
    public String email;
    public String name;
    public String photo;
    public String refreshToken;
    public String accessToken;
    public long tokenExpiry;

    public Account(String id, String email, String name, String photo,
                   String refreshToken, String accessToken, long tokenExpiry) {
        this.id = id;
        this.email = email;
        this.name = name;
        this.photo = photo;
        this.refreshToken = refreshToken == null ? "" : refreshToken;
        this.accessToken = accessToken == null ? "" : accessToken;
        this.tokenExpiry = tokenExpiry;
    }

    public Account(String id, String email, String name, String photo) {
        this(id, email, name, photo, "", "", 0);
    }

    /** First letter of the name, or of the email, for the avatar circle. */
    public String initial() {
        String source = name != null && !name.isEmpty() ? name : email;
        if (source == null || source.isEmpty()) {
            return "?";
        }
        return source.substring(0, 1).toUpperCase();
    }

    public JSONObject toJson() throws JSONException {
        JSONObject item = new JSONObject();
        item.put("id", id);
        item.put("email", email);
        item.put("name", name);
        item.put("photo", photo);
        item.put("refreshToken", refreshToken);
        item.put("accessToken", accessToken);
        item.put("tokenExpiry", tokenExpiry);
        return item;
    }

    public static Account fromJson(JSONObject item) {
        String id = item.optString("id", "");
        if (id.isEmpty()) {
            return null;
        }
        return new Account(id,
                item.optString("email", ""),
                item.optString("name", ""),
                item.optString("photo", ""),
                item.optString("refreshToken", ""),
                item.optString("accessToken", ""),
                item.optLong("tokenExpiry", 0));
    }
}
