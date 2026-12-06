package com.darkshinra.amdarkchat.data.models;

import org.json.JSONObject;

public class StoryItem {
    public String id;
    public String userId;
    public String authorName;
    public String mediaType; // text, image, video
    public String textContent;
    public String bgColor;
    public String mediaPath;
    public String caption;
    public String audienceMode;
    public String expiresAt;
    public String createdAt;
    public int viewCount;

    public static StoryItem fromJson(JSONObject o) {
        StoryItem s = new StoryItem();
        s.id = o.optString("id");
        s.userId = o.optString("user_id");
        s.mediaType = o.optString("media_type", "text");
        s.textContent = o.optString("text_content", "");
        s.bgColor = o.optString("bg_color", "#0F222D");
        s.mediaPath = o.optString("media_path", "");
        s.caption = o.optString("caption", "");
        s.audienceMode = o.optString("audience_mode", "contacts");
        s.expiresAt = o.optString("expires_at", "");
        s.createdAt = o.optString("created_at", "");
        return s;
    }
}
