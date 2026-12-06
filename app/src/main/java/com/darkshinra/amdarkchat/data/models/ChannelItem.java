package com.darkshinra.amdarkchat.data.models;

import org.json.JSONObject;

public class ChannelItem {
    public String id;
    public String conversationId;
    public String title;
    public String description;
    public String slug;
    public int followerCount;
    public boolean isVerified;
    public boolean isFollowing;

    public static ChannelItem fromJson(JSONObject o) {
        ChannelItem ch = new ChannelItem();
        ch.id = o.optString("id");
        ch.conversationId = o.optString("conversation_id");
        ch.slug = o.optString("slug", "");
        ch.followerCount = o.optInt("follower_count", 0);
        ch.isVerified = o.optBoolean("is_verified", false);
        JSONObject conv = o.optJSONObject("conversations");
        if (conv != null) {
            ch.title = conv.optString("title", "قناة");
            ch.description = conv.optString("description", "");
        } else {
            ch.title = o.optString("title", "قناة");
            ch.description = o.optString("description", "");
        }
        return ch;
    }
}
