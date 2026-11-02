package com.cbl.lifemanager;

import org.json.JSONException;
import org.json.JSONObject;

public class MyProfile {
    public String name = "";
    public String dob = "";
    public String bloodGroup = "";
    public String phone = "";
    public String email = "";
    public String address = "";
    public String profession = "";
    public String education = "";
    public String allergies = "";
    public String medicines = "";
    public String doctorName = "";
    public String doctorPhone = "";
    public String emergencyName = "";
    public String emergencyPhone = "";

    public boolean isEmpty() {
        return name.isEmpty() && dob.isEmpty() && bloodGroup.isEmpty()
                && phone.isEmpty() && email.isEmpty() && address.isEmpty()
                && profession.isEmpty() && education.isEmpty()
                && allergies.isEmpty() && medicines.isEmpty()
                && doctorName.isEmpty() && doctorPhone.isEmpty()
                && emergencyName.isEmpty() && emergencyPhone.isEmpty();
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("name", name);
            json.put("dob", dob);
            json.put("bloodGroup", bloodGroup);
            json.put("phone", phone);
            json.put("email", email);
            json.put("address", address);
            json.put("profession", profession);
            json.put("education", education);
            json.put("allergies", allergies);
            json.put("medicines", medicines);
            json.put("doctorName", doctorName);
            json.put("doctorPhone", doctorPhone);
            json.put("emergencyName", emergencyName);
            json.put("emergencyPhone", emergencyPhone);
        } catch (JSONException failure) {
            Warn.log("MyProfile.toJson", failure);
        }
        return json;
    }

    public static MyProfile fromJson(JSONObject json) {
        MyProfile profile = new MyProfile();
        if (json == null) {
            return profile;
        }
        profile.name = json.optString("name", "");
        profile.dob = json.optString("dob", "");
        profile.bloodGroup = json.optString("bloodGroup", "");
        profile.phone = json.optString("phone", "");
        profile.email = json.optString("email", "");
        profile.address = json.optString("address", "");
        profile.profession = json.optString("profession", "");
        profile.education = json.optString("education", "");
        profile.allergies = json.optString("allergies", "");
        profile.medicines = json.optString("medicines", "");
        profile.doctorName = json.optString("doctorName", "");
        profile.doctorPhone = json.optString("doctorPhone", "");
        profile.emergencyName = json.optString("emergencyName", "");
        profile.emergencyPhone = json.optString("emergencyPhone", "");
        return profile;
    }
}
