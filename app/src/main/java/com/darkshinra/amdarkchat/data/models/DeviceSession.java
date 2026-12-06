package com.darkshinra.amdarkchat.data.models;

import org.json.JSONObject;

public class DeviceSession {
    public String id;
    public String deviceName;
    public String deviceModel;
    public String platform;
    public String appVersion;
    public boolean isPrimary;
    public String lastActiveAt;

    public static DeviceSession fromJson(JSONObject o) {
        DeviceSession d = new DeviceSession();
        d.id = o.optString("id");
        d.deviceName = o.optString("device_name", "Android Device");
        d.deviceModel = o.optString("device_model", "");
        d.platform = o.optString("platform", "android");
        d.appVersion = o.optString("app_version", "1.0.0");
        d.isPrimary = o.optBoolean("is_primary", false);
        d.lastActiveAt = o.optString("last_active_at", "");
        return d;
    }
}
