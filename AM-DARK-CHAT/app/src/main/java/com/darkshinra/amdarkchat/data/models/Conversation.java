package com.darkshinra.amdarkchat.data.models;

import org.json.JSONObject;

public class Conversation {
    public String id;
    public String type; // direct, group, community_announcement, channel
    public String title;
    public String description;
    public String avatarPath;
    public String otherUserId;
    public String otherUsername;
    public boolean otherOnline;
    public String lastMessagePreview;
    public String lastMessageAt;
    public int unreadCount;
    public boolean isPinned;
    public boolean isArchived;
    public boolean isFavorite;
    public boolean isMuted;
    public boolean isLocked;
    public boolean onlyAdminsSend;
    public int disappearingSeconds;
    public String inviteCode;
    public String myRole;

    public static Conversation fromJson(JSONObject o) {
        Conversation c = new Conversation();
        c.id = o.optString("id");
        c.type = o.optString("type", "direct");
        c.title = o.optString("title", "محادثة");
        c.description = o.optString("description", "");
        c.avatarPath = o.optString("avatar_path", "");
        c.lastMessagePreview = o.optString("last_message_preview", "");
        c.lastMessageAt = o.optString("last_message_at", o.optString("created_at", ""));
        c.disappearingSeconds = o.optInt("disappearing_seconds", 0);
        c.onlyAdminsSend = o.optBoolean("only_admins_send", false);
        c.inviteCode = o.optString("invite_code", "");
        c.unreadCount = o.optInt("unread_count", 0);
        c.isPinned = o.optBoolean("is_pinned", false);
        c.isArchived = o.optBoolean("is_archived", false);
        c.isFavorite = o.optBoolean("is_favorite", false);
        c.isMuted = o.optBoolean("is_muted", false);
        c.isLocked = o.optBoolean("is_locked", false);
        c.myRole = o.optString("my_role", "member");
        return c;
    }
}
