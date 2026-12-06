package com.darkshinra.amdarkchat.data.models;

import org.json.JSONObject;

public class UserProfile {
    public String id;
    public String username;
    public String fullName;
    public String bio;
    public String phoneE164;
    public String avatarPath;
    public boolean isOnline;
    public String lastSeenAt;

    public static UserProfile fromJson(JSONObject o) {
        UserProfile p = new UserProfile();
        p.id = o.optString("id");
        p.username = o.optString("username");
        p.fullName = o.optString("full_name", p.username);
        p.bio = o.optString("bio", "");
        p.phoneE164 = o.optString("phone_e164", "");
        p.avatarPath = o.optString("avatar_path", "");
        p.isOnline = o.optBoolean("is_online", false);
        p.lastSeenAt = o.optString("last_seen_at", "");
        return p;
    }
}
