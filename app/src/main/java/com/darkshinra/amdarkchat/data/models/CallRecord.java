package com.darkshinra.amdarkchat.data.models;

import org.json.JSONObject;

public class CallRecord {
    public String id;
    public String conversationId;
    public String callerId;
    public String peerName;
    public String callType; // audio, video
    public String mode; // p2p_webrtc, sfu_livekit
    public String status; // ringing, active, ended, missed, declined, busy
    public String inviteCode;
    public String createdAt;

    public static CallRecord fromJson(JSONObject o) {
        CallRecord c = new CallRecord();
        c.id = o.optString("id");
        c.conversationId = o.optString("conversation_id");
        c.callerId = o.optString("caller_id");
        c.callType = o.optString("call_type", "audio");
        c.mode = o.optString("mode", "p2p_webrtc");
        c.status = o.optString("status", "ended");
        c.inviteCode = o.optString("invite_code", "");
        c.createdAt = o.optString("created_at", "");
        return c;
    }
}
