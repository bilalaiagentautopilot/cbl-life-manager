package com.cbl.lifemanager;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One thing a person close to you would need if something happened to you: who to call,
 * where the money sits, where the papers are kept, or a small instruction to be carried out.
 */
public class RescueItem {
    public static final String KIND_CONTACT = "contact";
    public static final String KIND_ACCOUNT = "account";
    public static final String KIND_PAPERS = "papers";
    public static final String KIND_WISH = "wish";

    /** The order the groups are shown in, and the only order that matters. */
    static final String[] KINDS = {KIND_CONTACT, KIND_ACCOUNT, KIND_PAPERS, KIND_WISH};

    public String id = Store.newId();
    public String kind = KIND_CONTACT;
    public String name = "";
    public String detail = "";
    public String phone = "";
    public String link = "";

    JSONObject toJson() {
        JSONObject item = new JSONObject();
        try {
            item.put("id", id);
            item.put("kind", kind);
            item.put("name", name);
            if (!detail.isEmpty()) {
                item.put("detail", detail);
            }
            if (!phone.isEmpty()) {
                item.put("phone", phone);
            }
            if (!link.isEmpty()) {
                item.put("link", link);
            }
        } catch (JSONException failure) {
            Warn.log("RescueItem.toJson", failure);
        }
        return item;
    }

    static RescueItem fromJson(JSONObject item) {
        RescueItem entry = new RescueItem();
        entry.id = item.optString("id", entry.id);
        entry.kind = safeKind(item.optString("kind", KIND_CONTACT));
        entry.name = item.optString("name", "");
        entry.detail = item.optString("detail", "");
        entry.phone = item.optString("phone", "");
        entry.link = item.optString("link", "");
        return entry;
    }

    static String safeKind(String kind) {
        for (String known : KINDS) {
            if (known.equals(kind)) {
                return kind;
            }
        }
        return KIND_CONTACT;
    }

    boolean valid() {
        return name != null && !name.trim().isEmpty();
    }

    static String kindLabel(Context context, String kind) {
        if (KIND_ACCOUNT.equals(kind)) {
            return context.getString(R.string.family_kind_account);
        }
        if (KIND_PAPERS.equals(kind)) {
            return context.getString(R.string.family_kind_papers);
        }
        if (KIND_WISH.equals(kind)) {
            return context.getString(R.string.family_kind_wish);
        }
        return context.getString(R.string.family_kind_contact);
    }

    static int groupLabelRes(String kind) {
        if (KIND_ACCOUNT.equals(kind)) {
            return R.string.family_group_accounts;
        }
        if (KIND_PAPERS.equals(kind)) {
            return R.string.family_group_papers;
        }
        if (KIND_WISH.equals(kind)) {
            return R.string.family_group_wishes;
        }
        return R.string.family_group_contacts;
    }

    /** The second line: what is known beyond the name, in the order the person gave it. */
    String bodyText() {
        StringBuilder text = new StringBuilder();
        if (!detail.isEmpty()) {
            text.append(detail);
        }
        if (!phone.isEmpty()) {
            if (text.length() > 0) {
                text.append(" · ");
            }
            text.append(phone);
        }
        return text.toString();
    }
}
