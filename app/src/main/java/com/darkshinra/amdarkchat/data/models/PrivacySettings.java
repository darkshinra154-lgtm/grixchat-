package com.darkshinra.amdarkchat.data.models;

import org.json.JSONObject;

public class PrivacySettings {
    public String lastSeenVisibility = "everyone";
    public String avatarVisibility = "everyone";
    public String bioVisibility = "everyone";
    public String statusVisibility = "contacts";
    public String groupAddPermission = "everyone";
    public String callPermission = "everyone";
    public boolean readReceiptsEnabled = true;
    public boolean muteUnknownCallers = false;
    public boolean twoFactorEnabled = false;

    public static PrivacySettings fromJson(JSONObject o) {
        PrivacySettings p = new PrivacySettings();
        p.lastSeenVisibility = o.optString("last_seen_visibility", "everyone");
        p.avatarVisibility = o.optString("avatar_visibility", "everyone");
        p.bioVisibility = o.optString("bio_visibility", "everyone");
        p.statusVisibility = o.optString("status_visibility", "contacts");
        p.groupAddPermission = o.optString("group_add_permission", "everyone");
        p.callPermission = o.optString("call_permission", "everyone");
        p.readReceiptsEnabled = o.optBoolean("read_receipts_enabled", true);
        p.muteUnknownCallers = o.optBoolean("mute_unknown_callers", false);
        p.twoFactorEnabled = o.optBoolean("two_factor_enabled", false);
        return p;
    }
}
