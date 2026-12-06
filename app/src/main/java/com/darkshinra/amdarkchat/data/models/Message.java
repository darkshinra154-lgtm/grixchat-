package com.darkshinra.amdarkchat.data.models;

import org.json.JSONObject;

public class Message {
    public String id;
    public String conversationId;
    public String senderId;
    public String senderName;
    public String clientMsgId;
    public String messageType; // text, image, video, voice_note, file, location, poll, event, system, view_once_image
    public String body;
    public String replyToId;
    public String replyPreview;
    public String mediaPath;
    public String mediaMime;
    public long mediaSize;
    public int mediaDurationMs;
    public boolean isHd;
    public boolean isViewOnce;
    public boolean isPinned;
    public boolean isStarred;
    public String reactionsSummary;
    public String localSyncStatus; // pending, sent, delivered, read, failed
    public String editedAt;
    public String deletedForAllAt;
    public String expiresAt;
    public String createdAt;

    public static Message fromJson(JSONObject o) {
        Message m = new Message();
        m.id = o.optString("id");
        m.conversationId = o.optString("conversation_id");
        m.senderId = o.optString("sender_id");
        m.clientMsgId = o.optString("client_msg_id");
        m.messageType = o.optString("message_type", "text");
        m.body = o.optString("body", "");
        m.replyToId = o.optString("reply_to_id", "");
        m.mediaPath = o.optString("media_path", "");
        m.mediaMime = o.optString("media_mime", "");
        m.mediaSize = o.optLong("media_size", 0);
        m.mediaDurationMs = o.optInt("media_duration_ms", 0);
        m.isHd = o.optBoolean("is_hd", false);
        m.isViewOnce = o.optBoolean("is_view_once", false);
        m.isPinned = o.optBoolean("is_pinned", false);
        m.editedAt = o.optString("edited_at", "");
        m.deletedForAllAt = o.optString("deleted_for_all_at", "");
        m.expiresAt = o.optString("expires_at", "");
        m.createdAt = o.optString("created_at", "");
        m.localSyncStatus = "sent";
        return m;
    }
}
